package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ReadingPlanTest {
    final List<Passage> passages=List.of(new Passage("section-1","#one","주장"),new Passage("section-2","#two","근거"),
        new Passage("section-3","#three","후속 계획"),new Passage("comment-1","#comment","댓글"));
    @Test void preservesAllOriginalIdsInContiguousRangesWithoutPublishingGeneratedSourceText() {
        var units=ReadingPlan.validate(List.of(new ReadingPlan.Boundary("section-2","주장과 근거를 함께 설명"),new ReadingPlan.Boundary("section-3","다음 계획의 확정 여부 설명")),passages);
        assertThat(units.get(0).sourceIds()).containsExactly("section-1","section-2");
        assertThat(units.get(1).sourceIds()).containsExactly("section-3");
        assertThat(passages.get(1).selector()).isEqualTo("#two");
    }
    @Test void rejectsOmissionsReversalAndMissingPurpose() {
        for(var plan:List.of(List.of(new ReadingPlan.Boundary("section-2","누락")),
            List.of(new ReadingPlan.Boundary("section-3","끝"),new ReadingPlan.Boundary("section-1","역순")),
            List.of(new ReadingPlan.Boundary("section-3",""))))
            assertThatThrownBy(()->ReadingPlan.validate(plan,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
