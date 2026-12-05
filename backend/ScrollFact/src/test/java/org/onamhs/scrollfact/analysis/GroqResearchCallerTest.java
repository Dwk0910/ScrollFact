package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class GroqResearchCallerTest {
    final ObjectMapper mapper=new ObjectMapper();
    @Test void rateDiagnosticsExtractOnlyScopeAndNumbersWithoutOrganizationOrKey()throws Exception {
        var traces=new ArrayList<ObjectNode>();
        String body="{\"error\":{\"code\":\"rate_limit_exceeded\",\"message\":\"SECRET-ORG Request too large tokens per minute (TPM): Limit 8000, Used 0, Requested 16000 KEY\"}}";
        var caller=new GroqResearchCaller(mapper,(k,b,t)->new GroqResearchCaller.Reply(429,body),new FakeClock());
        assertThatThrownBy(()->caller.call("KEY",mapper.createObjectNode(),4,1000,10000,traces::add)).hasMessageContaining("HTTP_429");
        assertThat(traces.get(0).path("rateLimitKind").asText()).isEqualTo("TPM");
        assertThat(traces.get(0).path("rateLimit").asLong()).isEqualTo(8000);
        assertThat(traces.get(0).path("rateRequested").asLong()).isEqualTo(16000);
        assertThat(traces.get(0).path("rateRequestTooLarge").asBoolean()).isTrue();
        assertThat(traces.toString()).doesNotContain("SECRET","KEY");
    }
    static final class FakeClock implements GroqResearchCaller.Clock {
        long now; public long millis(){return now;}public void sleep(long ms){now+=ms;}
    }
    @Test void oversizedSingleRequestNeverRetriesDespiteRetryAfter()throws Exception {
        var clock=new FakeClock();var traces=new ArrayList<ObjectNode>();var bodies=new ArrayList<byte[]>();
        String error="{\"error\":{\"code\":\"rate_limit_exceeded\",\"message\":\"Request too large (OTPM): Limit 1000, Requested 1623 PRIVATE\"}}";
        var caller=new GroqResearchCaller(mapper,(key,body,timeout)->{
            bodies.add(body.clone());
            return new GroqResearchCaller.Reply(429,error,Map.of("retry-after","1"));
        },clock);
        var request=mapper.createObjectNode().put("model","same-model").put("max_completion_tokens",2048);
        assertThatThrownBy(()->caller.call("KEY",request,4,1000,10000,traces::add)).hasMessageContaining("HTTP_429");
        assertThat(bodies).hasSize(1);assertThat(clock.now).isZero();
        assertThat(traces).hasSize(1);
        assertThat(traces.get(0).path("retrySuppressedReason").asText()).isEqualTo("SINGLE_REQUEST_EXCEEDS_LIMIT");
        assertThat(traces.toString()).doesNotContain("PRIVATE","KEY");
        assertThat(request.path("max_completion_tokens").asInt()).isEqualTo(2048);
    }
    @Test void rateLimitRetryHonorsServerDelayWithinBudgetAndKeepsPayload()throws Exception {
        var clock=new FakeClock();var bodies=new ArrayList<byte[]>();var traces=new ArrayList<ObjectNode>();
        var caller=new GroqResearchCaller(mapper,(k,b,t)->{
            bodies.add(b.clone());
            return bodies.size()==1?new GroqResearchCaller.Reply(429,"{}",Map.of("retry-after","2.5")):
                new GroqResearchCaller.Reply(200,"{}");
        },clock);
        caller.call("KEY",mapper.createObjectNode(),4,1000,10000,traces::add);
        assertThat(clock.now).isEqualTo(2500);assertThat(bodies).hasSize(2);
        assertThat(bodies.get(0)).isEqualTo(bodies.get(1));
        assertThat(traces.get(0).path("retryAfterMs").asLong()).isEqualTo(2500);
    }
    @Test void rateLimitNeverSleepsBeyondDeadlineOrRetriesWithoutValidDelay()throws Exception {
        for(String delay:List.of("120","invalid")) {
            var clock=new FakeClock();var traces=new ArrayList<ObjectNode>();
            var caller=new GroqResearchCaller(mapper,(k,b,t)->new GroqResearchCaller.Reply(429,"{}",Map.of("retry-after",delay)),clock);
            assertThatThrownBy(()->caller.call("KEY",mapper.createObjectNode(),4,1000,10000,traces::add)).isInstanceOf(GroqResearchCaller.Failure.class);
            assertThat(clock.now).isZero();assertThat(traces).hasSize(1);
        }
    }
    @Test void errorDiagnosticsAllowOnlyKnownCodesNeverMessagesOrGeneratedText()throws Exception {
        for(String code:List.of("json_validate_failed","SECRET")) {
            var traces=new ArrayList<ObjectNode>();
            String body="{\"error\":{\"code\":\""+code+"\",\"message\":\"PRIVATE\",\"failed_generation\":\"HIDDEN\"}}";
            var caller=new GroqResearchCaller(mapper,(k,b,t)->new GroqResearchCaller.Reply(400,body),new FakeClock());
            assertThatThrownBy(()->caller.call("KEY",mapper.createObjectNode(),4,1000,10000,traces::add)).hasMessageContaining("HTTP_400");
            assertThat(traces).hasSize(1);assertThat(traces.toString()).doesNotContain("PRIVATE","HIDDEN","SECRET");
            assertThat(traces.get(0).has("providerErrorCode")).isEqualTo(code.equals("json_validate_failed"));
        }
    }
    @Test void retries503WithIdenticalPayloadAndRecordsNativeUsageWithoutSecrets()throws Exception{
        var clock=new FakeClock();var traces=new ArrayList<ObjectNode>();var bodies=new ArrayList<byte[]>();
        var caller=new GroqResearchCaller(mapper,(key,body,timeout)->{
            assertThat(key).isEqualTo("SECRET");bodies.add(body.clone());clock.now+=10;
            return bodies.size()==1?new GroqResearchCaller.Reply(503,"SECRET reflected"):
                new GroqResearchCaller.Reply(200,"{\"usage\":{\"prompt_tokens\":7,\"completion_tokens\":9}}");
        },clock);
        caller.call("SECRET",mapper.createObjectNode().put("model","test-model"),4,1000,10000,traces::add);
        assertThat(bodies).hasSize(2);assertThat(bodies.get(0)).isEqualTo(bodies.get(1));
        assertThat(traces.get(0).path("classification").asText()).isEqualTo("HTTP_503");
        assertThat(traces.get(1).at("/providerUsage/completion_tokens").asInt()).isEqualTo(9);
        assertThat(traces.toString()).doesNotContain("SECRET","reflected");assertThat(clock.now).isEqualTo(1520);
    }
    @Test void paymentAuthQuotaAndUnsupportedModelDoNotRetry()throws Exception{
        for(int status:List.of(400,401,402,403,404,429)) {
            var traces=new ArrayList<ObjectNode>();
            var caller=new GroqResearchCaller(mapper,(k,b,t)->new GroqResearchCaller.Reply(status,"PRIVATE"),new FakeClock());
            assertThatThrownBy(()->caller.call("KEY",mapper.createObjectNode(),4,1000,10000,traces::add)).hasMessage("Groq research: HTTP_"+status);
            assertThat(traces).hasSize(1);assertThat(traces.toString()).doesNotContain("PRIVATE");
        }
    }
    @Test void deadlineStopsBeforeRetryAndMalformedSuccessIsStillRecorded()throws Exception{
        var traces=new ArrayList<ObjectNode>();var clock=new FakeClock();
        var caller=new GroqResearchCaller(mapper,(k,b,t)->new GroqResearchCaller.Reply(503,""),clock);
        assertThatThrownBy(()->caller.call("KEY",mapper.createObjectNode(),4,1000,1000,traces::add)).hasMessageContaining("DEADLINE");
        assertThat(traces).hasSize(1);
        var malformed=new GroqResearchCaller(mapper,(k,b,t)->new GroqResearchCaller.Reply(200,"not json SECRET"),clock);
        assertThatThrownBy(()->malformed.call("KEY",mapper.createObjectNode(),4,1000,10000,traces::add)).hasMessageContaining("INVALID_ENVELOPE");
        assertThat(traces.get(1).path("http").asInt()).isEqualTo(200);
        assertThat(traces.toString()).doesNotContain("SECRET");
    }
    @Test void interruptionAndMissingKeyMakeNoFurtherCalls()throws Exception{
        var traces=new ArrayList<ObjectNode>();var caller=new GroqResearchCaller(mapper,(k,b,t)->{throw new InterruptedException();},new FakeClock());
        assertThatThrownBy(()->caller.call("",mapper.createObjectNode(),4,1000,10000,traces::add)).hasMessageContaining("KEY_MISSING");
        assertThat(traces).isEmpty();
        try {
            assertThatThrownBy(()->caller.call("KEY",mapper.createObjectNode(),4,1000,10000,traces::add)).isInstanceOf(InterruptedException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();assertThat(traces).hasSize(1);
        }finally{Thread.interrupted();}
    }
    @Test void unavailableExhaustsExactlyFourAttemptsWithoutFallback()throws Exception{
        var traces=new ArrayList<ObjectNode>();var clock=new FakeClock();
        var caller=new GroqResearchCaller(mapper,(k,b,t)->new GroqResearchCaller.Reply(503,""),clock);
        assertThatThrownBy(()->caller.call("KEY",mapper.createObjectNode().put("model","same-model"),4,1000,20000,traces::add))
            .hasMessage("Groq research: HTTP_503");
        assertThat(traces).hasSize(4);
        assertThat(traces).allSatisfy(t->assertThat(t.path("model").asText()).isEqualTo("same-model"));
        assertThat(clock.now).isEqualTo(10500);
    }
    @Test void timeoutIsRecordedAndRetriedWithoutCopyingExceptionMessage()throws Exception{
        var traces=new ArrayList<ObjectNode>();var calls=new int[]{0};
        var caller=new GroqResearchCaller(mapper,(k,b,t)->{
            if(calls[0]++==0)throw new java.net.http.HttpTimeoutException("PRIVATE");
            return new GroqResearchCaller.Reply(200,"{}");
        },new FakeClock());
        caller.call("KEY",mapper.createObjectNode(),2,1000,10000,traces::add);
        assertThat(traces.get(0).path("classification").asText()).isEqualTo("CLIENT_TIMEOUT");
        assertThat(traces).hasSize(2);assertThat(traces.toString()).doesNotContain("PRIVATE");
    }
}
