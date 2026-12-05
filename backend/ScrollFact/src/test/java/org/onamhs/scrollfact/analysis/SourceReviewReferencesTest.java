package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class SourceReviewReferencesTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","p","3회 관찰했고 원인은 미정이에요."));
    JsonNode input(){return mapper.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId","section-1")),"draft",Map.of("reading-unit-1",Map.of("title","관찰","paragraphs",List.of(Map.of("sourceIds",List.of("section-1"),"text","**세 번** 관찰했어요. 원인은 미정이에요."))))));}
    ObjectNode output(String ref){return mapper.valueToTree(Map.of("judgments",Map.of("section-1",Map.of("decision","faithful","reason","횟수와 미정 보존","matches",List.of(Map.of("paragraphId","reading-unit-1-paragraph-1","quoteRef",ref)))),"edits",List.of()));}
    @Test void restoresMarkdownAndSpacingWithoutModelCopyingText() {
        assertThat(SourceReviewReferences.apply(output("all"),input(),passages)).isEqualTo(input().path("draft"));
        assertThat(SourceReviewReferences.references(input(),passages).get("reading-unit-1-paragraph-1").get("s1")).startsWith("**세 번**");
    }
    @Test void rejectsInventedReferencesAndDuplicateFreeText() {
        assertThatThrownBy(()->SourceReviewReferences.apply(output("s99"),input(),passages)).isInstanceOf(ReaderValidationFailure.class);
        var mixed=output("all");((ObjectNode)mixed.at("/judgments/section-1/matches/0")).put("quote","원문 변경");
        assertThatThrownBy(()->SourceReviewReferences.apply(mixed,input(),passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
