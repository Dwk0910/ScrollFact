package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class NarrativeReadingResearchTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","#one","관찰"),new Passage("section-2","#two","제약"),new Passage("section-3","#three","다음 계획"));
    final JsonNode input=mapper.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId","section-2"),Map.of("endSourceId","section-3"))));
    JsonNode response(List<String> secondRefs) {
        return mapper.valueToTree(Map.of("reading-unit-1",Map.of("title","관찰과 제약","paragraphs",List.of(
            Map.of("sourceIds",List.of("section-1"),"text","관찰이에요."),Map.of("sourceIds",secondRefs,"text","단, 조건이 있어요."))),
            "reading-unit-2",Map.of("title","계획","paragraphs",List.of(Map.of("sourceIds",List.of("section-3"),"text","계획이에요.")))));
    }
    @Test void joinsReadableParagraphsAndPreservesOriginalRange() {
        var units=NarrativeReadingResearch.validate(response(List.of("section-2")),input,passages);
        assertThat(units.get(0).summary()).isEqualTo("관찰이에요.\n\n단, 조건이 있어요.");
        assertThat(units.get(0).sourceIds()).containsExactly("section-1","section-2");
    }
    @Test void rejectsOmittedSourcesCrossUnitReferencesAndDuplicateReferences() {
        for(var refs:List.of(List.of("section-1"),List.of("section-3"),List.of("section-2","section-2")))
            assertThatThrownBy(()->NarrativeReadingResearch.validate(response(refs),input,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
