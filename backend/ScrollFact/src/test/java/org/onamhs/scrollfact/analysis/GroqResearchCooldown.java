package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;

/** Advisory single-runner cooldown, scoped to a research ledger and model; no keys stored. */
final class GroqResearchCooldown {
    record Hold(String previousLabel, long retryAtMs) {}
    static Hold pending(JsonNode ledger, String model, long nowMs) {
        Hold hold = null;
        for (var task : ledger) {
            if (!model.equals(task.path("model").asText()) || !task.path("finishedAt").canConvertToLong()) continue;
            var attempts = task.path("attempts");
            if (!attempts.isArray() || attempts.isEmpty()) continue;
            var last = attempts.get(attempts.size()-1);
            if (last.path("http").asInt() != 429) continue;
            long delay = delayMs(last);
            long finished = task.path("finishedAt").asLong();
            if (delay <= 0 || finished < 0) continue;
            long until = finished > Long.MAX_VALUE-delay ? Long.MAX_VALUE : finished+delay;
            if (until > nowMs && (hold == null || until > hold.retryAtMs()))
                hold = new Hold(task.path("label").asText(), until);
        }
        return hold;
    }
    private static long delayMs(JsonNode attempt) {
        long delay = attempt.path("retryAfterMs").canConvertToLong() ? attempt.path("retryAfterMs").asLong() : 0;
        String header = attempt.path("rateHeaders").path("retry-after").asText("");
        if (header.matches("[0-9]+(?:\\.[0-9]+)?")) {
            try {
                long parsed = new BigDecimal(header).multiply(BigDecimal.valueOf(1000))
                    .setScale(0, java.math.RoundingMode.CEILING).longValueExact();
                delay = Math.max(delay, parsed);
            } catch (ArithmeticException ignored) { /* Invalid header must not overflow into an early retry. */ }
        }
        return delay;
    }
}
