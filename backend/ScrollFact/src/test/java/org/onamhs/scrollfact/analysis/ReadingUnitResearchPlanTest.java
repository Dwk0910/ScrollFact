package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ReadingUnitResearchPlanTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","#a","원인은 후보일 뿐이다."),new Passage("section-2","#b","아직 일정은 미정이다."));
    ArrayNode plan(String quote) {
        return mapper.valueToTree(List.of(Map.of("endSourceId","section-2","readerQuestion","원인과 일정이 정해졌나요?",
            "title","아직 확정되지 않은 원인과 일정","summary","원인은 후보일 뿐이며 일정도 정해지지 않았어요.",
            "sourceFacts",List.of(Map.of("sourceId","section-1","quote",quote),Map.of("sourceId","section-2","quote","일정은 미정이다.")))));
    }
    @Test void acceptsSourceSpansButRejectsInventedEvidenceAndOmittedPassage() {
        assertThat(ReadingUnitResearchPlan.validate(plan("후보일 뿐이다."),passages)).hasSize(1);
        assertThatThrownBy(()->ReadingUnitResearchPlan.validate(plan("원인이 확정됐다."),passages)).isInstanceOf(ReaderValidationFailure.class);
        var incomplete=plan("후보일 뿐이다.");((ArrayNode)incomplete.get(0).get("sourceFacts")).remove(1);
        assertThatThrownBy(()->ReadingUnitResearchPlan.validate(incomplete,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
