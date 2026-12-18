package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import javax.net.ssl.SSLException;
import org.slf4j.LoggerFactory;
import static org.onamhs.scrollfact.analysis.AnalysisModels.AiProgress;

/** Native HTTP only. K2 validation/repair stays in GeminiReader. No model fallback. */
final class GeminiCaller {
    private static class Holder { static final GeminiCaller INSTANCE = new GeminiCaller(GeminiCallPolicy.production()); }
    static GeminiCaller shared() { return Holder.INSTANCE; }
    private static class GroqHolder { static final GeminiCaller INSTANCE = new GeminiCaller(new GeminiCallPolicy(2, 12, 30_000, 120_000, 30, 0, 8_000, 1), true); }
    static GeminiCaller groq() { return GroqHolder.INSTANCE; }
    private static class NvidiaHolder { static final GeminiCaller INSTANCE = new GeminiCaller(new GeminiCallPolicy(1, 4, 16_000, 48_000, 10, 0, 100_000, 2), true, "NVIDIA"); }
    static GeminiCaller nvidia() { return NvidiaHolder.INSTANCE; }
    private final boolean groq;
    private final String provider;
    private final GeminiCallPolicy policy;
    private final ConcurrentMap<String, GeminiRateGate> gates = new ConcurrentHashMap<>();
    private volatile boolean paymentBlocked;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    GeminiCaller(GeminiCallPolicy policy) { this(policy, false); }
    GeminiCaller(GeminiCallPolicy policy, boolean groq) { this(policy,groq,groq?"Groq":"Gemini"); }
    GeminiCaller(GeminiCallPolicy policy, boolean groq,String provider) { this.policy = policy; this.groq=groq; this.provider=provider; }
    boolean isGroq() { return groq; }
    record Limits(int rpm,long tpm) {}
    private GeminiRateGate gate(String model) {
        synchronized (gates) {
            if (!gates.containsKey(model) && gates.size() >= 64) throw new ApiFailure(429,"gemini_model_capacity","서버의 모델별 제한 상태가 가득 찼습니다.");
            return gates.computeIfAbsent(model,k -> new GeminiRateGate(policy,groq));
        }
    }
    Limits limits(String model) { return gate(model).limits(); }
    void setLimits(String model,int rpm,long tpm) { GeminiLimitsService.validate(model,rpm,tpm); gate(model).setLimits(rpm,tpm); }
    record Attempt(int number,String model,int http,String classification,long elapsedMs,
                   Long inputTokens,Long outputTokens,Long thinkingTokens) {}
    static final class Budget {
        final String id = UUID.randomUUID().toString();
        final long started = System.nanoTime(), deadline;
        int calls;
        private final List<Attempt> attempts=new ArrayList<>();
        List<Attempt> attempts() {return List.copyOf(attempts);}
        long rateWaitMs, retryWaitMs;
        Budget(long millis) { deadline = started + TimeUnit.MILLISECONDS.toNanos(millis); }
        long remainingMs() { return TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime()); }
    }
    Budget budget() { return new Budget(policy.budgetMs()); }
    void check(Budget budget) {
        if (budget.remainingMs() <= 0) throw failure(budget, "deadline_exceeded", "Gemini 분석의 전체 대기 시간 한도를 초과했습니다.");
    }
    private ApiFailure failure(Budget b, String code, String detail) {
        event(b, "local_failure", "none", 0, code, 0);
        return new ApiFailure(504, code, detail + " (오류 번호 " + b.id + ")");
    }
    private void event(Budget b, String kind, String model, int http, String classification, long elapsed) {
        LoggerFactory.getLogger(GeminiCaller.class).info(
            "AI caller job={} requestId={} event={} model={} attempt={} http={} classification={} elapsedMs={} rateWaitMs={} retryWaitMs={}",
            org.slf4j.MDC.get("analysisId"), b.id, kind, model, b.calls, http, classification, elapsed, b.rateWaitMs, b.retryWaitMs);
    }
    private void waitFor(Budget b, long delay, String model, String kind, Consumer<AiProgress> progress) throws InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        check(b);
        if (delay >= b.remainingMs()) throw failure(b, "deadline_exceeded", "제공자 또는 호출 제한의 대기 시간이 남은 분석 시간을 초과합니다.");
        if (kind.equals("rate_wait")) b.rateWaitMs += delay; else b.retryWaitMs += delay;
        // Rate queue publishes its full estimated wait; retry publishes backoff separately.
        if (!kind.equals("rate_wait")) progress.accept(new AiProgress("retry_wait", b.calls, policy.maxCalls(), System.currentTimeMillis() + delay));
        Thread.sleep(delay);
    }
    JsonNode callWithLessons(String model, String key, URI endpoint, byte[] payload, Budget b, Consumer<AiProgress> progress) throws Exception {
        return callWithLessons(model,key,endpoint,payload,b,progress,null);
    }
    JsonNode callWithLessons(String model, String key, URI endpoint, byte[] payload, Budget b, Consumer<AiProgress> progress, Consumer<String> stream) throws Exception {
        var digest = FailureLessons.verifyPayload(payload);
        LoggerFactory.getLogger(GeminiCaller.class).info("AI prompt verified requestId={} payloadSha256={} lessons=complete", b.id, digest);
        return call(model,key,endpoint,payload,b,progress,stream);
    }
    JsonNode call(String model, String key, URI endpoint, byte[] payload, Budget b, Consumer<AiProgress> progress) throws Exception {
        return call(model,key,endpoint,payload,b,progress,null);
    }
    JsonNode call(String model, String key, URI endpoint, byte[] payload, Budget b, Consumer<AiProgress> progress, Consumer<String> stream) throws Exception {
        if(groq) {
            var request=GroqProtocol.request(mapper.readTree(payload),model,stream!=null,mapper);
            if(provider.equals("NVIDIA")) {
                request.set("max_tokens",request.remove("max_completion_tokens"));
                request.remove("reasoning_effort");
                request.putObject("chat_template_kwargs").put("enable_thinking",false);
            }
            payload=mapper.writeValueAsBytes(request);
        }
        if (payload.length > 20 * 1024 * 1024) throw new ApiFailure(422,"gemini_request_limit","Gemini 요청 크기 상한을 초과했습니다. 입력을 자르지 않았습니다.");
        GeminiRateGate gate = gate(model);
        long estimate = groq ? Math.max(1,(payload.length+3L)/4)+Math.min(768,mapper.readTree(payload).path("max_completion_tokens").asLong(768)) : GeminiTokenReservation.estimate(payload, imageReservation());
        LoggerFactory.getLogger(GeminiCaller.class).info("AI reservation job={} requestId={} payloadBytes={} reservedTokens={}",
            org.slf4j.MDC.get("analysisId"), b.id, payload.length, estimate);
        for (int attempt = 1; attempt <= policy.maxAttempts(); attempt++) {
            check(b);
            if (paymentBlocked) throw new ApiFailure(402,"gemini_payment","Gemini 결제 제한을 확인한 후 서버를 재시작해 주세요.");
            if (b.calls >= policy.maxCalls()) throw failure(b,"gemini_budget_exhausted","최초 분석과 부분 수정의 전체 호출 횟수 한도를 소진했습니다.");
            GeminiRateGate.Permit permit;
            boolean loggedWait = false;
            while (true) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                check(b);
                permit = gate.reserve(monotonicMs(), estimate);
                if (permit != null) break;
                if (!loggedWait) { event(b,"rate_wait",model,0,"LOCAL_RATE_LIMIT",0); loggedWait = true; }
                long wait = Math.max(1, gate.waitMs(monotonicMs(), estimate));
                if (wait >= b.remainingMs()) throw new ApiFailure(429,"provider_quota_wait","API 사용량 한도 회복까지 약 "+((wait+999)/1000)+"초가 필요합니다. 완료된 내용은 유지합니다.",429);
                progress.accept(new AiProgress("rate_wait", b.calls, policy.maxCalls(), System.currentTimeMillis() + wait));
                waitFor(b, Math.min(wait, 100), model, "rate_wait", progress);
            }
            Long actualTokens = null, outputTokens=null, thinkingTokens=null;
            boolean requestStarted=false;
            HttpHeaders observedHeaders=null;
            byte[] errorBody=new byte[0];
            int http = 0;
            long serverWait = 0, started = System.nanoTime();
            String classification = "UNKNOWN";
            boolean retry = false;
            try {
                check(b);
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                b.calls++;requestStarted=true;
                long timeout = Math.min(policy.attemptMs(), b.remainingMs());
                progress.accept(new AiProgress("requesting", b.calls, policy.maxCalls(), 0));
                event(b,"attempt_start",model,0,"START",0);
                if(stream!=null)stream.accept(""); // Replace, never append to a failed attempt.
                var response = exchange(endpoint, key, model, payload, timeout, stream);
                http = response.statusCode();observedHeaders=response.headers();
                JsonNode envelope;
                try { envelope = mapper.readTree(response.body()); if(groq && http==200 && stream==null) envelope=GroqProtocol.response(envelope,mapper); }
                catch (IOException e) { envelope = null; }
                check(b);
                if (http == 200 && elapsedMs(started) >= timeout) throw new HttpTimeoutException("Gemini attempt deadline exceeded");
                if (http == 200) {
                    classification = "HTTP_200";
                    if (envelope == null || !envelope.isObject()) throw new ApiFailure(502,"gemini_response_json","Gemini HTTP 200 응답의 JSON 형식이 잘못됐습니다. (오류 번호 " + b.id + ")");
                    var usage = envelope.path("usageMetadata");
                    actualTokens=reportedTokens(usage.path("promptTokenCount"));
                    outputTokens=reportedTokens(usage.path("candidatesTokenCount"));
                    thinkingTokens=reportedTokens(usage.path("thoughtsTokenCount"));
                    classification = "PROTOCOL_RECEIVED";
                    return envelope; // STOP and K2 application checks remain mandatory in caller's consumer.
                }
                errorBody=response.body();
                classification = classification(http, envelope);
                serverWait = retryDelay(response.headers(), envelope, System.currentTimeMillis());
                if (http == 429 || http == 402) {
                    gate.defer(monotonicMs(), serverWait, groq&&serverWait>0?"RATE_LIMIT":classification,groq);
                    if (http == 402) paymentBlocked = true;
                }
                retry = Set.of(502,503,504).contains(http) || (groq && http==429 && !classification.equals("DAILY_QUOTA") && serverWait>0);
                if (!retry || attempt == policy.maxAttempts() || b.calls >= policy.maxCalls())
                    throw ProviderFailure.response(provider, model, http, response.body(), attempt, b.id);
            } catch (HeaderFailure e) {
                http = e.status;
                observedHeaders = e.headers;
                classification = classification(http, null);
                serverWait = retryDelay(e.headers, null, System.currentTimeMillis());
                if (http == 429 || http == 402) {
                    gate.defer(monotonicMs(), serverWait, groq&&serverWait>0?"RATE_LIMIT":classification,groq);
                    if (http == 402) paymentBlocked = true;
                }
                throw ProviderFailure.response(provider, model, http, new byte[0], attempt, b.id);
            } catch (InterruptedException e) {
                classification = "CANCELLED"; throw e;
            } catch (ApiFailure e) {
                classification = e.code; throw e;
            } catch (IOException e) {
                classification = e instanceof HttpTimeoutException ? "CLIENT_TIMEOUT" : permanent(e) ? "PERMANENT_NETWORK_ERROR" : "NETWORK_ERROR";
                retry = !permanent(e);
                if (!retry || attempt == policy.maxAttempts() || b.calls >= policy.maxCalls()) throw ProviderFailure.transport(provider, model, e, b.id);
            } finally {
                if(requestStarted) b.attempts.add(new Attempt(b.calls,model,http,classification,elapsedMs(started),actualTokens,outputTokens,thinkingTokens));
                Long chargedTokens=actualTokens;
                if(groq&&actualTokens!=null)chargedTokens=actualTokens+(outputTokens==null?0:outputTokens);
                // A rejected request has no generated usage. Undo its local reservation
                // before applying the provider's authoritative remaining-token header.
                // The RPM record and Retry-After cooldown still remain in force.
                if(groq&&http==429&&observedHeaders!=null
                    &&headerLong(observedHeaders,"x-ratelimit-remaining-tokens")>=0)chargedTokens=0L;
                gate.release(permit,chargedTokens);
                if(groq&&observedHeaders!=null){
                    long limit=headerLong(observedHeaders,"x-ratelimit-limit-tokens"),remaining=headerLong(observedHeaders,"x-ratelimit-remaining-tokens");
                    gate.observe(monotonicMs(),limit,remaining);
                    LoggerFactory.getLogger(GeminiCaller.class).info("Groq quota requestId={} tpm={} remainingTokens={} retryAfterMs={}",b.id,limit,remaining,serverWait);
                }
                event(b,"attempt_end",model,http,classification,elapsedMs(started));
            }
            if (retry) {
                if(groq&&http==429&&serverWait>=b.remainingMs())throw ProviderFailure.response(provider,model,http,errorBody,attempt,b.id);
                if(stream!=null)stream.accept("");
                long backoff = Math.min(60_000, 1000L << Math.min(attempt - 1, 10));
                long delay = Math.max(serverWait, ThreadLocalRandom.current().nextLong(backoff / 2, backoff + 1));
                event(b,"retry_wait",model,http,classification,elapsedMs(started));
                waitFor(b, delay, model, "retry_wait", progress);
            }
        }
        throw failure(b,"gemini_budget_exhausted","Gemini 호출 횟수 한도를 소진했습니다.");
    }
    private static long headerLong(HttpHeaders headers,String name){try{return Long.parseLong(headers.firstValue(name).orElse("-1"));}catch(NumberFormatException e){return -1;}}
    private static Long reportedTokens(JsonNode value) {
        return value.isIntegralNumber()&&value.canConvertToLong()&&value.asLong()>=0?value.asLong():null;
    }
    private HttpResponse<byte[]> exchange(URI endpoint, String key, String model, byte[] body, long timeout, Consumer<String> stream) throws Exception {
        if (timeout <= 0) throw new HttpTimeoutException("Gemini attempt deadline exceeded");
        var activeStream = new java.util.concurrent.atomic.AtomicBoolean(true);
        var streamLock = new Object();
        var observed = new AtomicInteger();
        var observedHeaders = new java.util.concurrent.atomic.AtomicReference<HttpHeaders>();
        if(stream!=null && !groq) {
            String path=endpoint.getPath().replace(":generateContent",":streamGenerateContent");
            endpoint=new URI(endpoint.getScheme(),endpoint.getAuthority(),path,"alt=sse",null);
        }
        var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofMillis(timeout))
            .header(groq?"Authorization":"x-goog-api-key",groq?"Bearer "+key:key).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
        var future = client.sendAsync(request, info -> { observed.set(info.statusCode()); observedHeaders.set(info.headers()); return stream!=null && info.statusCode()==200 ? new GeminiStreamSubscriber(text -> {synchronized(streamLock){if(activeStream.get())stream.accept(text);}},groq) : new LimitedBodySubscriber(4 * 1024 * 1024); });
        try { return future.get(timeout, TimeUnit.MILLISECONDS); }
        catch (InterruptedException e) { future.cancel(true); throw e; }
        catch (TimeoutException | ExecutionException e) {
            future.cancel(true);
            if (Set.of(400,401,402,403,404,429).contains(observed.get()))
                throw new HeaderFailure(observed.get(), observedHeaders.get());
            Throwable cause = e instanceof ExecutionException ? e.getCause() : new HttpTimeoutException("Gemini attempt deadline exceeded");
            for (Throwable t = cause; t != null; t = t.getCause()) if (t instanceof ApiFailure a) throw a;
            if (cause instanceof IOException io) throw io;
            throw new IOException("Gemini transport failure");
        } finally {synchronized(streamLock){activeStream.set(false);}}
    }
    private static final class HeaderFailure extends IOException {
        final int status;
        final HttpHeaders headers;
        HeaderFailure(int status, HttpHeaders headers) { this.status = status; this.headers = headers; }
    }
    static boolean permanent(Throwable e) {
        for (Throwable t=e;t!=null;t=t.getCause()) if (t instanceof SSLException || t instanceof UnknownHostException
            || t instanceof java.nio.channels.UnresolvedAddressException) return true;
        return false;
    }
    static String classification(int status, JsonNode envelope) {
        if (status == 402) return "PAYMENT_REQUIRED";
        if (status == 429) {
            String text = envelope == null ? "" : envelope.path("error").toString().toLowerCase(Locale.ROOT);
            return text.contains("perday") || text.contains("per_day") || text.contains("per day") || text.contains("(tpd)") || text.contains("(rpd)") || text.contains("daily") ? "DAILY_QUOTA" : "RATE_LIMIT";
        }
        return "HTTP_" + status;
    }
    static long retryDelay(HttpHeaders headers, JsonNode envelope, long now) {
        long wait = 0;
        String header = headers.firstValue("Retry-After").orElse("");
        try { wait = millis(Double.parseDouble(header)); }
        catch (NumberFormatException e) {
            try { wait = Math.max(0, ZonedDateTime.parse(header,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()-now); }
            catch (RuntimeException ignored) { }
        }
        if (envelope != null) for (var d : envelope.path("error").path("details")) {
            if (!d.path("@type").asText().endsWith("google.rpc.RetryInfo")) continue;
            var delay = d.path("retryDelay");
            try {
                double seconds = delay.isTextual() ? Double.parseDouble(delay.asText().replaceFirst("s$", ""))
                    : delay.path("seconds").asDouble() + delay.path("nanos").asDouble()/1_000_000_000d;
                wait = Math.max(wait, millis(seconds));
            } catch (RuntimeException ignored) { }
        }
        return wait;
    }
    private static long imageReservation() {
        String configured = System.getenv("SCROLLFACT_GEMINI_IMAGE_TOKEN_RESERVATION");
        long value = configured == null || configured.isBlank() ? 8192 : Long.parseLong(configured);
        if (value < 1 || value > 1_000_000) throw new IllegalArgumentException("Invalid image token reservation");
        return value; // Safety allowance, model/resolution dependent; settled from usageMetadata.
    }
    private static long millis(double seconds) { return Double.isFinite(seconds) && seconds > 0 ? (long)Math.min(86_400_000,Math.ceil(seconds*1000)) : 0; }
    private static long monotonicMs() { return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()); }
    private static long elapsedMs(long start) { return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start); }
}
