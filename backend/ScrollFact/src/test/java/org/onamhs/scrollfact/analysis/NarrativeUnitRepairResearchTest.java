package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class NarrativeUnitRepairResearchTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","#one","주장"),new Passage("section-2","#two","조건"),new Passage("section-3","#three","계획"));
    Map<String,Object> unit(List<String> ids,String text) {return Map.of("title","제목","paragraphs",List.of(Map.of("sourceIds",ids,"text",text)));}
    JsonNode input() {return mapper.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId","section-2"),Map.of("endSourceId","section-3")),
        "draft",Map.of("reading-unit-1",unit(List.of("section-1"),"조건 누락"),"reading-unit-2",unit(List.of("section-3"),"계획 보존"))));}
    @Test void findsMissingCoverageAndRepairsOnlyThatUnit() {
        var input=input();assertThat(NarrativeUnitRepairResearch.targets(input,passages)).containsExactly("reading-unit-1");
        var schema=NarrativeUnitRepairResearch.schema(input,passages);
        assertThat(schema.at("/properties/readingUnits/properties").size()).isEqualTo(1);
        var result=NarrativeUnitRepairResearch.apply(mapper.valueToTree(Map.of("readingUnits",Map.of("reading-unit-1",unit(List.of("section-1","section-2"),"주장과 조건")))),input,passages);
        assertThat(result.path("reading-unit-2")).isEqualTo(input.at("/draft/reading-unit-2"));
        assertThat(input.at("/draft/reading-unit-1/paragraphs/0/text").asText()).isEqualTo("조건 누락");
    }
    @Test void rejectsMissingTargetChangedNeighborAndStillIncompleteReplacement() {
        var input=input();
        for(var replacements:List.of(Map.of("reading-unit-2",unit(List.of("section-3"),"변경")),
            Map.of("reading-unit-1",unit(List.of("section-1"),"여전히 조건 누락")),
            Map.of("reading-unit-1",unit(List.of("section-1","section-2"),"수정"),"reading-unit-2",unit(List.of("section-3"),"변경"))))
            assertThatThrownBy(()->NarrativeUnitRepairResearch.apply(mapper.valueToTree(Map.of("readingUnits",replacements)),input,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
