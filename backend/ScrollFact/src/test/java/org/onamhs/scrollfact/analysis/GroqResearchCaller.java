package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;

/** Research-only bounded caller. Gemini policy and account state are not touched. */
final class GroqResearchCaller {
    record Reply(int status,String body,Map<String,String> rateHeaders) {
        Reply(int status,String body){this(status,body,Map.of());}
    }
    interface Transport { Reply send(String key,byte[] body,long timeoutMs)throws IOException,InterruptedException; }
    interface Clock { long millis(); void sleep(long millis)throws InterruptedException; }
    static final class Failure extends Exception {
        final String code;
        Failure(String code){super("Groq research: "+code);this.code=code;}
    }
    private final Transport transport;
    private final Clock clock;
    private final ObjectMapper mapper;
    GroqResearchCaller(ObjectMapper mapper) {
        this(mapper,httpTransport(),new Clock(){
            public long millis(){return System.nanoTime()/1_000_000;}
            public void sleep(long millis)throws InterruptedException{Thread.sleep(millis);}
        });
    }
    GroqResearchCaller(ObjectMapper mapper,Transport transport,Clock clock){this.mapper=mapper;this.transport=transport;this.clock=clock;}
    private static Transport httpTransport() {
        var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
        return (key,body,timeout)->{
            var request=HttpRequest.newBuilder(URI.create("https://api.groq.com/openai/v1/chat/completions"))
                .timeout(Duration.ofMillis(timeout)).header("Authorization","Bearer "+key)
                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
            var response=client.send(request,HttpResponse.BodyHandlers.ofString());
            var headers=new LinkedHashMap<String,String>();
            for(String name:List.of("retry-after","x-ratelimit-limit-requests","x-ratelimit-limit-tokens",
                "x-ratelimit-remaining-requests","x-ratelimit-remaining-tokens","x-ratelimit-reset-requests","x-ratelimit-reset-tokens"))
                response.headers().firstValue(name).ifPresent(value->{
                    if(value.length()<=60&&value.matches("[0-9.dhms-]+"))headers.put(name,value);
                });
            return new Reply(response.statusCode(),response.body(),headers);
        };
    }
    JsonNode call(String key,JsonNode request,int maximum,long timeout,long budget,Consumer<ObjectNode> observer)throws Exception {
        if(key==null||key.isBlank()||key.contains("\n")||key.contains("\r"))throw new Failure("KEY_MISSING_OR_INVALID");
        if(maximum<1||maximum>4||timeout<1000||timeout>90000||budget<timeout||budget>210000)throw new Failure("INVALID_BUDGET");
        byte[] body=mapper.writeValueAsBytes(request);
        if(body.length>20*1024*1024)throw new Failure("REQUEST_TOO_LARGE");
        long deadline=clock.millis()+budget;
        for(int number=1;number<=maximum;number++) {
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            long remaining=deadline-clock.millis();if(remaining<=0)throw new Failure("DEADLINE");
            long started=clock.millis();var attempt=mapper.createObjectNode().put("number",number).put("provider","groq")
                .put("model",request.path("model").asText());
            boolean retry=false;
            long retryDelay=1500L*(1L<<(number-1));
            try {
                var reply=transport.send(key,body,Math.min(timeout,remaining));
                attempt.put("http",reply.status());
                if(!reply.rateHeaders().isEmpty())attempt.set("rateHeaders",mapper.valueToTree(reply.rateHeaders()));
                if(reply.status()==200) {
                    JsonNode envelope;
                    try {envelope=mapper.readTree(reply.body());}catch(IOException malformed){throw new Failure("INVALID_ENVELOPE");}
                    if(envelope==null||!envelope.isObject())throw new Failure("INVALID_ENVELOPE");
                    attempt.set("providerUsage",GroqResearchContract.usage(envelope,mapper));
                    attempt.put("classification","HTTP_200");
                    return envelope;
                }
                // Do not record provider error bodies, which may echo request data or credentials.
                try {
                    var error=mapper.readTree(reply.body());
                    String code=error==null?"":error.path("error").path("code").asText();
                    if(java.util.Set.of("json_validate_failed","rate_limit_exceeded","context_length_exceeded",
                        "invalid_api_key","model_not_found","tool_use_failed","insufficient_quota").contains(code))
                        attempt.put("providerErrorCode",code);
                    if(code.equals("rate_limit_exceeded")) {
                        String message=error.path("error").path("message").asText();
                        for(String kind:List.of("TPM","TPD","RPM","RPD","ITPM","OTPM"))
                            if(message.contains("("+kind+")"))attempt.put("rateLimitKind",kind);
                        for(String field:List.of("Limit","Used","Requested")) {
                            var match=java.util.regex.Pattern.compile("\\b"+field+"\\s*:?\\s*([0-9]{1,15})(?![0-9])",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(message);
                            if(match.find())attempt.put("rate"+field,Long.parseLong(match.group(1)));
                        }
                        if(message.toLowerCase(java.util.Locale.ROOT).contains("request too large"))attempt.put("rateRequestTooLarge",true);
                    }
                } catch(IOException ignored) { /* Unparseable error bodies are not persisted. */ }
                attempt.put("classification","HTTP_"+reply.status());
                retry=reply.status()==503||reply.status()==502||reply.status()==504;
                // A single request larger than the provider's limit cannot be fixed
                // by waiting, even when a generic Retry-After header is present.
                // Do not trim original text or silently lower output limits here.
                if(reply.status()==429 && attempt.path("rateRequestTooLarge").asBoolean()) {
                    attempt.put("retrySuppressedReason","SINGLE_REQUEST_EXCEEDS_LIMIT");
                } else if(reply.status()==429) {
                    String seconds=reply.rateHeaders().getOrDefault("retry-after","");
                    if(seconds.matches("[0-9]+(?:\\.[0-9]+)?")) {
                        double value=Double.parseDouble(seconds)*1000;
                        if(Double.isFinite(value)&&value>=0&&value<=210000) {
                            retryDelay=Math.max(1,(long)Math.ceil(value));retry=true;
                            attempt.put("retryAfterMs",retryDelay);
                        }
                    }
                }
                if(!retry||number==maximum)throw new Failure("HTTP_"+reply.status());
            }catch(InterruptedException interrupted){
                attempt.put("classification","INTERRUPTED");Thread.currentThread().interrupt();throw interrupted;
            }catch(IOException connection){
                attempt.put("classification",connection instanceof HttpTimeoutException?"CLIENT_TIMEOUT":"NETWORK_ERROR");
                retry=true;if(number==maximum)throw new Failure(attempt.path("classification").asText());
            }catch(Failure failure){
                if(!attempt.has("classification"))attempt.put("classification",failure.code);
                throw failure;
            }finally{
                attempt.put("elapsedMs",Math.max(0,clock.millis()-started));observer.accept(attempt);
            }
            if(retry) {
                long delay=retryDelay;
                if(delay>=deadline-clock.millis())throw new Failure("DEADLINE");
                clock.sleep(delay);
            }
        }
        throw new Failure("ATTEMPTS_EXHAUSTED");
    }
}
