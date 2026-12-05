package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class LiteralReviewResearchTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","p","3회 확인했어요."));
    JsonNode input(){return mapper.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId","section-1")),"draft",Map.of("reading-unit-1",Map.of("title","관찰","paragraphs",List.of(Map.of("sourceIds",List.of("section-1"),"text","세 번 확인했어요."))))));}
    ObjectNode response(){return mapper.valueToTree(Map.of("decisions",Map.of("hint-1",Map.of("decision","equivalent","reason","한글 수사로 같은 횟수","matchedParagraphId","reading-unit-1-paragraph-1","matchedText","세 번")),"edits",List.of()));}
    @Test void allowsQuotedEquivalentExpressionWithoutRewriting() {
        assertThat(LiteralReviewResearch.apply(response(),input(),passages)).isEqualTo(input().path("draft"));
    }
    @Test void rejectsMissingReviewFabricatedMatchAndUnaddressedOmission() {
        var absent=response();absent.set("decisions",mapper.createObjectNode());
        assertThatThrownBy(()->LiteralReviewResearch.apply(absent,input(),passages)).isInstanceOf(ReaderValidationFailure.class);
        var forged=response();((ObjectNode)forged.at("/decisions/hint-1")).put("matchedText","3회");
        assertThatThrownBy(()->LiteralReviewResearch.apply(forged,input(),passages)).isInstanceOf(ReaderValidationFailure.class);
        var missing=response();((ObjectNode)missing.at("/decisions/hint-1")).put("decision","missing");
        assertThatThrownBy(()->LiteralReviewResearch.apply(missing,input(),passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
