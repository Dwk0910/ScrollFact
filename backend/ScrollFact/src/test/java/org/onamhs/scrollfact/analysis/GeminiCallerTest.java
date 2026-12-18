package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.*;

class GeminiCallerTest {
    @Test void groqRejectedReservationDoesNotChargeTheRetryTwice() throws Exception {
        var count=new AtomicInteger();
        try(var server=new Server(e->{
            e.getResponseHeaders().add("x-ratelimit-limit-tokens","2000");
            e.getResponseHeaders().add("x-ratelimit-remaining-tokens","1900");
            e.getResponseHeaders().add("Retry-After","0.1");
            reply(e,count.incrementAndGet()==1?429:200,count.get()==1
                ?"{\"error\":{\"message\":\"tokens per minute (TPM)\"}}"
                :"{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"OK\"}}],\"usage\":{\"prompt_tokens\":100,\"completion_tokens\":2}}");
        })) {
            var caller=new GeminiCaller(new GeminiCallPolicy(2,4,2000,5000,30,0,2000,1),true);
            byte[] payload=new ObjectMapper().writeValueAsBytes(Map.of("contents",List.of(Map.of("role","user","parts",List.of(Map.of("text","x".repeat(2500)))))));
            var budget=caller.budget();
            assertThat(caller.call("test","unused",server.uri(),payload,budget,p->{}).path("candidates").size()).isEqualTo(1);
            assertThat(server.calls.get()).isEqualTo(2);
            assertThat(budget.rateWaitMs).isLessThan(1000);
        }
    }
    private static final byte[] INPUT = "{}".getBytes(StandardCharsets.UTF_8);
    private static final String OK = "{\"candidates\":[{\"finishReason\":\"STOP\",\"content\":{\"parts\":[{\"text\":\"OK\"}]}}],\"usageMetadata\":{\"promptTokenCount\":5}}";
    private GeminiCallPolicy policy(long timeout, long budget) { return new GeminiCallPolicy(2,4,timeout,budget,1000,0,10_000_000,1); }
    private static final class Server implements AutoCloseable {
        final HttpServer server;
        final ExecutorService executor = Executors.newCachedThreadPool();
        final AtomicInteger calls = new AtomicInteger();
        Server(com.sun.net.httpserver.HttpHandler handler) throws Exception {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            server.setExecutor(executor);
            server.createContext("/", e -> { calls.incrementAndGet(); handler.handle(e); }); server.start();
        }
        URI uri() { return URI.create("http://127.0.0.1:" + server.getAddress().getPort()); }
        public void close() { server.stop(0); executor.shutdownNow(); }
    }
    private static void reply(com.sun.net.httpserver.HttpExchange e, int status, String body) throws java.io.IOException {
        e.getRequestBody().readAllBytes(); byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
        e.sendResponseHeaders(status,bytes.length); e.getResponseBody().write(bytes);e.close();
    }
    @Test void missingLessonsStopBeforeAnyHttpAttempt() throws Exception {
        try(var server=new Server(e->reply(e,200,OK))) {
            var caller=new GeminiCaller(policy(1000,3000));
            var budget=caller.budget();
            assertThatThrownBy(()->caller.callWithLessons("test","unused",server.uri(),INPUT,budget,p->{}))
                .isInstanceOfSatisfying(ApiFailure.class,e->assertThat(e.code).isEqualTo("prompt_material_missing"));
            assertThat(server.calls.get()).isZero();
            assertThat(budget.calls).isZero();
            assertThat(budget.attempts()).isEmpty();
        }
    }
    @Test void verifiedAnalysisPayloadReachesHttpUnchangedIncludingRetries() throws Exception {
        var mapper=new ObjectMapper();
        var input=new AnalysisModels.EvaluationInput(new AnalysisModels.DocumentInfo("https://example.org","Example"),
            List.of(new AnalysisModels.Passage("p1","p","Some devices require a network.")),List.of());
        var reviewer=new ContextGuardReviewer("unused","gemini-test",URI.create("https://example.invalid"),mapper,null,(s,n)->{}).withCrossSourceReview();
        byte[] payload=reviewer.request(input,ContextGuard.unavailable());
        var received=new java.util.concurrent.CopyOnWriteArrayList<byte[]>();
        try(var server=new Server(e->{received.add(e.getRequestBody().readAllBytes());reply(e,received.size()==1?503:200,OK);})) {
            var caller=new GeminiCaller(policy(2000,7000));
            caller.callWithLessons("test","unused",server.uri(),payload,caller.budget(),p->{});
            assertThat(received).hasSize(2);
            for(var body:received)assertThat(body).containsExactly(payload);
        }
    }
    @ParameterizedTest @ValueSource(ints={502,503,504})
    void retriesTransientHttpAndThenSucceeds(int status) throws Exception {
        var count = new AtomicInteger();
        try(var s=new Server(e->reply(e,count.incrementAndGet()==1?status:200,OK))) {
            var caller=new GeminiCaller(policy(2000,5000)); var b=caller.budget();
            assertThat(caller.call("test","fake",s.uri(),INPUT,b,p->{}).path("candidates").size()).isEqualTo(1);
            assertThat(s.calls.get()).isEqualTo(2); assertThat(b.calls).isEqualTo(2);
            assertThat(b.attempts()).extracting(GeminiCaller.Attempt::http).containsExactly(status,200);
            assertThat(b.attempts().get(0).inputTokens()).isNull();
            assertThat(b.attempts().get(1).inputTokens()).isEqualTo(5L);
            assertThat(b.attempts().get(1).outputTokens()).isNull();
            assertThat(new ObjectMapper().writeValueAsString(b.attempts())).doesNotContain("fake","candidates","parts");
            assertThatThrownBy(()->b.attempts().clear()).isInstanceOf(UnsupportedOperationException.class);
        }
    }
    @ParameterizedTest @ValueSource(ints={400,401,402,403,404,408,413,429,500})
    void doesNotRepeatPermanentHttp(int status) throws Exception {
        try(var s=new Server(e->reply(e,status,"{\"error\":{\"status\":\"INVALID_ARGUMENT\"}}"))) {
            var caller=new GeminiCaller(policy(2000,5000));
            assertThatThrownBy(()->caller.call("test","fake",s.uri(),INPUT,caller.budget(),p->{})).isInstanceOf(ApiFailure.class).hasMessageContaining("HTTP " + status);
            assertThat(s.calls.get()).isEqualTo(1);
        }
    }
    @Test void thirdResearchCallIsNotReportedAsThreeRetries() throws Exception {
        var count=new AtomicInteger();
        try(var server=new Server(e->reply(e,count.incrementAndGet()<3?200:413,OK))) {
            var caller=new GeminiCaller(policy(2000,5000));var budget=caller.budget();
            caller.call("test","fake",server.uri(),INPUT,budget,p->{});
            caller.call("test","fake",server.uri(),INPUT,budget,p->{});
            assertThatThrownBy(()->caller.call("test","fake",server.uri(),INPUT,budget,p->{}))
                .isInstanceOf(ApiFailure.class).hasMessageContaining("HTTP 413").hasMessageNotContaining("3회");
            assertThat(server.calls.get()).isEqualTo(3);
        }
    }
    @Test void usageSurvivesLaterApplicationValidationFailureAndRepairCalls() throws Exception {
        String response="{\"candidates\":[],\"usageMetadata\":{\"promptTokenCount\":9,\"candidatesTokenCount\":7,\"thoughtsTokenCount\":0}}";
        try(var server=new Server(e->reply(e,200,response))) {
            var caller=new GeminiCaller(policy(2000,5000));var budget=caller.budget();
            caller.call("test","private-key",server.uri(),INPUT,budget,p->{});
            // A consumer can reject this incomplete response; the received usage must still remain.
            caller.call("test","private-key",server.uri(),INPUT,budget,p->{});
            assertThat(budget.attempts()).hasSize(2);
            assertThat(budget.attempts()).extracting(GeminiCaller.Attempt::outputTokens).containsExactly(7L,7L);
            assertThat(budget.attempts().get(0).thinkingTokens()).isZero();
        }
    }
    @Test void stopsAtTwoHttpAttemptsAndKeepsErrorId() throws Exception {
        try(var s=new Server(e->reply(e,503,"{\"error\":{\"status\":\"UNAVAILABLE\"}}"))) {
            var caller=new GeminiCaller(policy(2000,5000)); var b=caller.budget();
            assertThatThrownBy(()->caller.call("test","fake",s.uri(),INPUT,b,p->{})).hasMessageContaining(b.id,"총 2회");
            assertThat(s.calls.get()).isEqualTo(2);
        }
    }
    @Test void retryAfterLongerThanDeadlineDoesNotSendAnotherRequest() throws Exception {
        try(var s=new Server(e->{e.getResponseHeaders().add("Retry-After","120");reply(e,503,"{}");})) {
            var caller=new GeminiCaller(policy(2000,3000));
            assertThatThrownBy(()->caller.call("test","fake",s.uri(),INPUT,caller.budget(),p->{})).isInstanceOfSatisfying(ApiFailure.class,e->assertThat(e.code).isEqualTo("deadline_exceeded"));
            assertThat(s.calls.get()).isEqualTo(1);
        }
    }
    @Test void parsesBothServerDelayFormatsAndUsesLargest() throws Exception {
        var mapper=new ObjectMapper();
        var info=mapper.readTree("{\"error\":{\"details\":[{\"@type\":\"type.googleapis.com/google.rpc.RetryInfo\",\"retryDelay\":{\"seconds\":\"3\",\"nanos\":500000000}}]}}");
        var h=HttpHeaders.of(Map.of("Retry-After",List.of("2")),(k,v)->true);
        assertThat(GeminiCaller.retryDelay(h,info,0)).isEqualTo(3500);
        var date=DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.ofInstant(Instant.ofEpochMilli(10_000),ZoneOffset.UTC));
        assertThat(GeminiCaller.retryDelay(HttpHeaders.of(Map.of("Retry-After",List.of(date)),(k,v)->true),info,0)).isEqualTo(10_000);
        assertThat(GeminiCaller.retryDelay(h,mapper.readTree("{\"error\":{\"details\":[{\"@type\":\"google.rpc.RetryInfo\",\"retryDelay\":\"4.25s\"}]}}"),0)).isEqualTo(4250);
    }
    @Test void bodyTimeoutCoversHeadersAndPermanentHeadersNeverRetry() throws Exception {
        for(int status: new int[]{200,403,429}) {
            try(var s=new Server(e->{
                e.getRequestBody().readAllBytes(); e.sendResponseHeaders(status,100);e.getResponseBody().write('{');e.getResponseBody().flush();
                try{Thread.sleep(4000);}catch(InterruptedException ignored){}finally{e.close();}
            })) {
                var caller=new GeminiCaller(policy(200,3000));long start=System.nanoTime();
                assertThatThrownBy(()->caller.call("test","fake",s.uri(),INPUT,caller.budget(),p->{})).isInstanceOf(ApiFailure.class);
                assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)).isLessThan(2500);
                assertThat(s.calls.get()).isEqualTo(status==200?2:1);
            }
        }
    }
    @Test void dailyQuotaAndPaymentPreventLaterCallsWithoutChangingKeys() throws Exception {
        for(int status:new int[]{429,402}) {
            try(var s=new Server(e->reply(e,status,"{\"error\":{\"message\":\"quota GenerateRequestsPerDay\"}}"))) {
                var caller=new GeminiCaller(policy(2000,5000));
                assertThatThrownBy(()->caller.call("test","key1",s.uri(),INPUT,caller.budget(),p->{})).isInstanceOf(ApiFailure.class);
                assertThatThrownBy(()->caller.call("test","key2",s.uri(),INPUT,caller.budget(),p->{})).isInstanceOf(ApiFailure.class);
                assertThat(s.calls.get()).isEqualTo(1);
            }
        }
    }
    @Test void sharedBudgetDoesNotResetForRepair() throws Exception {
        try(var s=new Server(e->reply(e,200,OK))) {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,2,2000,5000,1000,0,10_000_000,1));var b=caller.budget();
            caller.call("test","fake",s.uri(),INPUT,b,p->{});caller.call("test","fake",s.uri(),INPUT,b,p->{});
            assertThatThrownBy(()->caller.call("test","fake",s.uri(),INPUT,b,p->{})).isInstanceOf(ApiFailure.class).hasMessageContaining("전체");
            assertThat(s.calls.get()).isEqualTo(2);
            var expired=new GeminiCaller.Budget(1);Thread.sleep(5);
            assertThatThrownBy(()->caller.call("test","fake",s.uri(),INPUT,expired,p->{})).isInstanceOf(ApiFailure.class);
            assertThat(s.calls.get()).isEqualTo(2);
        }
    }
    @Test void malformedJsonAndOversizedResponseNeverRetry() throws Exception {
        for(String body:List.of("not-json", "x".repeat(4*1024*1024+1))) {
            try(var s=new Server(e->reply(e,200,body))) {
                var caller=new GeminiCaller(policy(3000,5000));
                assertThatThrownBy(()->caller.call("test","fake",s.uri(),INPUT,caller.budget(),p->{})).isInstanceOf(ApiFailure.class);
                assertThat(s.calls.get()).isEqualTo(1);
            }
        }
        assertThat(GeminiCaller.permanent(new javax.net.ssl.SSLException("secret"))).isTrue();
        assertThat(GeminiCaller.permanent(new java.io.IOException(new UnknownHostException()))).isTrue();
        assertThat(GeminiCaller.permanent(new HttpTimeoutException("timeout"))).isFalse();
    }
    @Test void rateWaitCancellationSendsNothingAndDoesNotConsumePermit() throws Exception {
        try(var s=new Server(e->reply(e,200,OK))) {
            var caller=new GeminiCaller(new GeminiCallPolicy(2,4,2000,5000,100,2000,10_000_000,1));
            caller.call("test","key1",s.uri(),INPUT,caller.budget(),p->{});
            var waiting=new CountDownLatch(1);var error=new AtomicReference<Throwable>();
            var thread=new Thread(()->{try{caller.call("test","key2",s.uri(),INPUT,caller.budget(),p->{if(p.stage().equals("rate_wait"))waiting.countDown();});}catch(Throwable e){error.set(e);}});
            thread.start();assertThat(waiting.await(1,TimeUnit.SECONDS)).isTrue();thread.interrupt();thread.join(1000);
            assertThat(error.get()).isInstanceOf(InterruptedException.class);assertThat(s.calls.get()).isEqualTo(1);
        }
    }

    @Test void groqDailyTokensAreDistinguishedFromMinuteLimits() throws Exception {
        var error=new ObjectMapper().readTree("{\"error\":{\"message\":\"Rate limit reached on tokens per day (TPD). Please try again in 21m59.76s.\"}}");
        assertThat(GeminiCaller.classification(429,error)).isEqualTo("DAILY_QUOTA");
        var failure=ProviderFailure.response("Groq","test",429,new ObjectMapper().writeValueAsBytes(error),1,"test-id");
        assertThat(failure.getMessage()).contains("일일 사용량","21m59.76s","DAILY_QUOTA");
        assertThat(GeminiCaller.classification(429,new ObjectMapper().readTree("{\"error\":{\"message\":\"tokens per minute (TPM)\"}}"))).isEqualTo("RATE_LIMIT");
    }
}
