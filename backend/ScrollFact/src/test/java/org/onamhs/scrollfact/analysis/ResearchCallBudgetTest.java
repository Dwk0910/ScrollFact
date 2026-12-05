package org.onamhs.scrollfact.analysis;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.Passage;

class ResearchCallBudgetTest {
    private final Passage body = new Passage("section-1", "#body", "본문");
    private final Passage comment = new Passage("comment-1", "#comment", "댓글");

    @Test void combinedAnalysisHasFourNormalCallsAndExplicitRetryRoom() {
        var input = List.of(body, comment);
        assertThat(ResearchCallBudget.originalMinimum(input)).isEqualTo(4);
        assertThat(ResearchCallBudget.remainingAfterNormalStages(4, input)).isZero();
        assertThat(ResearchCallBudget.remainingAfterNormalStages(6, input)).isEqualTo(2);
        assertThatThrownBy(() -> ResearchCallBudget.remainingAfterNormalStages(3, input))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void absentStagesDoNotConsumeThePlannedMinimum() {
        assertThat(ResearchCallBudget.originalMinimum(List.of(body))).isEqualTo(2);
        assertThat(ResearchCallBudget.originalMinimum(List.of(comment))).isEqualTo(3);
    }

    @Test void callerMustExplicitlyAuthorizeTheEntireAllowance() {
        assertThatCode(() -> ResearchCallBudget.validate(6, 6)).doesNotThrowAnyException();
        for (int[] pair : List.of(new int[]{4,6}, new int[]{31,6}, new int[]{8,9}, new int[]{6,0}))
            assertThatThrownBy(() -> ResearchCallBudget.validate(pair[0], pair[1]))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
