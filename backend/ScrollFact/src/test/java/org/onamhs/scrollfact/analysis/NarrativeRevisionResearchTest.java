package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class NarrativeRevisionResearchTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","#a","2일 관찰했어요."),new Passage("section-2","#b","원인은 미정이에요."));
    final JsonNode input=mapper.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId","section-2")),"draft",Map.of(
        "reading-unit-1",Map.of("title","관찰","paragraphs",List.of(
            Map.of("sourceIds",List.of("section-1"),"text","2일 관찰했어요."),Map.of("sourceIds",List.of("section-2"),"text","원인이 확정됐어요."))))));
    JsonNode patch(String target,String source,String quote) {return mapper.valueToTree(Map.of("paragraphId",target,"sourceId",source,"sourceQuote",quote,"issue","원인 미정을 확정으로 바꿈","replacementText","원인은 아직 미정이에요."));}
    @Test void changesOnlyTargetTextAndNeverMutatesOriginal() {
        var result=NarrativeRevisionResearch.apply(mapper.valueToTree(Map.of("patches",List.of(patch("reading-unit-1-paragraph-2","section-2","원인은 미정이에요.")))),input,passages);
        assertThat(result.at("/reading-unit-1/paragraphs/0")).isEqualTo(input.at("/draft/reading-unit-1/paragraphs/0"));
        assertThat(result.at("/reading-unit-1/paragraphs/1/text").asText()).isEqualTo("원인은 아직 미정이에요.");
        assertThat(input.at("/draft/reading-unit-1/paragraphs/1/text").asText()).isEqualTo("원인이 확정됐어요.");
        assertThat(NarrativeRevisionResearch.apply(mapper.valueToTree(Map.of("patches",List.of())),input,passages)).isEqualTo(input.path("draft"));
    }
    @Test void rejectsDuplicateUnknownAndUnrelatedEvidenceTargets() {
        var good=patch("reading-unit-1-paragraph-2","section-2","원인은 미정이에요.");
        for(var patches:List.of(List.of(good,good),List.of(patch("absent","section-2","원인은 미정이에요.")),
            List.of(patch("reading-unit-1-paragraph-2","section-1","2일 관찰했어요.")),List.of(patch("reading-unit-1-paragraph-2","section-2","원인을 찾았어요."))))
            assertThatThrownBy(()->NarrativeRevisionResearch.apply(mapper.valueToTree(Map.of("patches",patches)),input,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
