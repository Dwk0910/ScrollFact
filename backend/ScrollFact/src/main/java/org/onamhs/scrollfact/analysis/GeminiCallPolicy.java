package org.onamhs.scrollfact.analysis;

/** Local operational limits, not Google's quotas. Environment is read once per server. */
record GeminiCallPolicy(int maxAttempts, int maxCalls, long attemptMs, long budgetMs,
                        int rpm, long spacingMs, long tpm, int concurrency) {
    GeminiCallPolicy {
        if (maxAttempts < 1 || maxCalls < maxAttempts || attemptMs < 1 || budgetMs < 1
            || rpm < 1 || spacingMs < 0 || tpm < 1 || concurrency < 1)
            throw new IllegalArgumentException("Invalid Gemini call policy");
    }
    static GeminiCallPolicy production() {
        return new GeminiCallPolicy(Math.toIntExact(env("MAX_ATTEMPTS", 2)), Math.toIntExact(env("MAX_CALLS", 4)),
            env("ATTEMPT_MS", 30_000), env("BUDGET_MS", 90_000), Math.toIntExact(env("RPM", 4)),
            env("SPACING_MS", 1500), env("TPM", 180_000), Math.toIntExact(env("CONCURRENCY", 1)));
    }
    private static long env(String suffix, long fallback) {
        String value = System.getenv("SCROLLFACT_GEMINI_" + suffix);
        return value == null || value.isBlank() ? fallback : Long.parseLong(value);
    }
}
