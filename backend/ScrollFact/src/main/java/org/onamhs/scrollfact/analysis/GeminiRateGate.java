package org.onamhs.scrollfact.analysis;

import java.util.*;

/** One server-wide gate per model, shared across profile keys (conservative project aggregation). */
final class GeminiRateGate {
    static final long WINDOW_MS = 60_000;
    static final class Permit {
        final long started;
        long tokens;
        boolean released;
        Permit(long started, long tokens) { this.started = started; this.tokens = tokens; }
    }
    private final GeminiCallPolicy policy;
    private final Deque<Permit> starts = new ArrayDeque<>();
    private int inFlight;
    private int rpm;
    private long tpm;
    private long cooldownUntil;
    private boolean dailyBlocked, paymentBlocked;
    GeminiRateGate(GeminiCallPolicy policy) { this.policy = policy; this.rpm=policy.rpm(); this.tpm=policy.tpm(); }
    synchronized void setLimits(int rpm,long tpm) { this.rpm=rpm;this.tpm=tpm; }
    synchronized GeminiCaller.Limits limits() { return new GeminiCaller.Limits(rpm,tpm); }
    synchronized long waitMs(long now, long estimate) {
        if (dailyBlocked) throw new ApiFailure(429, "gemini_daily_quota", "Gemini 일일 한도가 소진됐습니다. 프로젝트 한도를 확인하고 한도 복구 후 서버를 재시작해 주세요.");
        if (paymentBlocked) throw new ApiFailure(402, "gemini_payment", "Gemini 결제 제한을 확인한 후 서버를 재시작해 주세요.");
        if (estimate > tpm) throw new ApiFailure(422, "gemini_token_capacity", "요청의 추정 토큰이 서버의 분당 처리 한도를 넘습니다. 입력을 자르지 않았습니다. 서버 TPM 설정을 확인해 주세요.");
        while (!starts.isEmpty() && starts.peekFirst().started + WINDOW_MS <= now) starts.removeFirst();
        long next = cooldownUntil;
        if (inFlight >= policy.concurrency()) next = Math.max(next, now + 100);
        if (!starts.isEmpty()) next = Math.max(next, starts.peekLast().started + policy.spacingMs());
        if (starts.size() >= rpm) next = Math.max(next, new ArrayList<>(starts).get(starts.size()-rpm).started + WINDOW_MS);
        long total = starts.stream().mapToLong(p -> p.tokens).sum();
        for (var p : starts) {
            if (total + estimate <= tpm) break;
            next = Math.max(next, p.started + WINDOW_MS); total -= p.tokens;
        }
        return Math.max(0, next - now);
    }
    synchronized Permit reserve(long now, long estimate) {
        if (waitMs(now, estimate) > 0) return null;
        var permit = new Permit(now, estimate); starts.addLast(permit); inFlight++; return permit;
    }
    synchronized void release(Permit p, Long actualTokens) {
        if (p.released) return;
        p.released = true; inFlight--;
        if (actualTokens != null && actualTokens >= 0) p.tokens = actualTokens;
    }
    synchronized void defer(long now, long delay, String classification) {
        if (classification.equals("DAILY_QUOTA")) dailyBlocked = true;
        else if (classification.equals("PAYMENT_REQUIRED")) paymentBlocked = true;
        else cooldownUntil = Math.max(cooldownUntil, now + Math.max(60_000, delay));
    }
}
