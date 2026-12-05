package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class JointNarrativeResearchTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","#one","관찰"),new Passage("section-2","#two","조건"),new Passage("section-3","#three","계획"));
    ArrayNode draft() throws Exception {
        return (ArrayNode)mapper.readTree("""
          [{"endSourceId":"section-2","title":"관찰과 조건","paragraphs":[{"sourceIds":["section-1","section-2"],"text":"조건 아래 관찰했어요."}]},
           {"endSourceId":"section-3","title":"계획","paragraphs":[{"sourceIds":["section-3"],"text":"다음 계획이에요."}]}]
          """);
    }
    @Test void preservesExactContiguousSourceIdentity() throws Exception {
        var units=JointNarrativeResearch.validate(draft(),passages);
        assertThat(units.get(0).sourceIds()).containsExactly("section-1","section-2");
        assertThat(units.get(1).sourceIds()).containsExactly("section-3");
    }
    @Test void rejectsMissingEndAndMissingOrCrossUnitReferences() throws Exception {
        var missingEnd=draft();missingEnd.remove(1);
        assertThatThrownBy(()->JointNarrativeResearch.validate(missingEnd,passages)).isInstanceOf(ReaderValidationFailure.class);
        for(var refs:List.of(List.of("section-1"),List.of("section-1","section-3"))) {
            var d=draft();((ObjectNode)d.at("/0/paragraphs/0")).set("sourceIds",mapper.valueToTree(refs));
            assertThatThrownBy(()->JointNarrativeResearch.validate(d,passages)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
}
