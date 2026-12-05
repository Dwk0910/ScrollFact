package org.onamhs.scrollfact.analysis;

import java.util.List;
import static org.onamhs.scrollfact.analysis.AnalysisModels.Passage;

/** Research-only accounting; never increases an explicitly configured allowance. */
final class ResearchCallBudget {
    static void validate(int total, int perTask) {
        if (total < 1 || total > 30 || perTask < 1 || perTask > 8 || perTask > total)
            throw new IllegalArgumentException("Research budget requires total 1..30 and per-task 1..8 within total");
    }

    static int originalMinimum(List<Passage> passages) {
        return 1 + (ReadingNarrative.body(passages).isEmpty() ? 0 : 1)
            + (passages.stream().anyMatch(p -> p.id().startsWith("comment-")) ? 2 : 0);
    }

    static int remainingAfterNormalStages(int allowance, List<Passage> passages) {
        int remaining = allowance - originalMinimum(passages);
        if (remaining < 0) throw new IllegalArgumentException("Original-analysis budget cannot cover its normal stages");
        return remaining;
    }
}
