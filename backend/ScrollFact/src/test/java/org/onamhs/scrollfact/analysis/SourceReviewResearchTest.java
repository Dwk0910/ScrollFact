package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class SourceReviewResearchTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","p","원인은 몰라요."));
    JsonNode input(){return mapper.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId","section-1")),"draft",Map.of("reading-unit-1",Map.of("title","관찰","paragraphs",List.of(Map.of("sourceIds",List.of("section-1"),"text","원인은 아직 몰라요."))))));}
    ObjectNode response(){return mapper.valueToTree(Map.of("judgments",Map.of("section-1",Map.of("decision","faithful","reason","원인 미확정 보존","matches",List.of(Map.of("paragraphId","reading-unit-1-paragraph-1","quote","원인은 아직 몰라요.")))),"edits",List.of()));}
    @Test void preservesDraftWithFullyReferencedReview() {
        assertThat(SourceReviewResearch.apply(response(),input(),passages)).isEqualTo(input().path("draft"));
    }
    @Test void rejectsSkippedSourceFabricatedProofAndUnaddressedFailure() {
        var omitted=response();omitted.set("judgments",mapper.createObjectNode());
        assertThatThrownBy(()->SourceReviewResearch.apply(omitted,input(),passages)).isInstanceOf(ReaderValidationFailure.class);
        var forged=response();((ObjectNode)forged.at("/judgments/section-1/matches/0")).put("quote","없는 표현");
        assertThatThrownBy(()->SourceReviewResearch.apply(forged,input(),passages)).isInstanceOf(ReaderValidationFailure.class);
        var missing=response();((ObjectNode)missing.at("/judgments/section-1")).put("decision","needs_edit");
        assertThatThrownBy(()->SourceReviewResearch.apply(missing,input(),passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
