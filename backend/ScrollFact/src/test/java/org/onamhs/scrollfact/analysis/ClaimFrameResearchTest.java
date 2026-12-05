package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ClaimFrameResearchTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("s1","p","A가 B의 주식을 샀어요."));
    ObjectNode frames(){return mapper.valueToTree(Map.of("s1",List.of(Map.of("sourceQuote","A가 B의 주식을 샀어요.","actor","A","action","샀어요","target","B의 주식","qualifiers",List.of(),"attribution","글쓴이","kind","reported_event"))));}
    @Test void retainsQuotedFrameWithoutTreatingItsRoleAssignmentsAsProven() {
        assertThat(ClaimFrameResearch.validate(frames(),passages)).isEqualTo(frames());
    }
    @Test void guidanceRetainsRolesButDropsUnrelatedAnnotationsAndCopiesInput() {
        var in=frames();((ObjectNode)in.at("/s1/0")).put("expected","PRIVATE");var before=in.deepCopy();
        var data=ClaimFrameResearch.guidance(in,passages);
        assertThat(data.get("status")).isEqualTo("model_generated_unverified");
        var result=(JsonNode)data.get("frames");
        assertThat(result.toString()).doesNotContain("PRIVATE","expected","sourceQuote");
        assertThat(result.at("/s1/0/kind").asText()).isEqualTo("reported_event");
        ((ObjectNode)result).removeAll();assertThat(in).isEqualTo(before);
    }
    @Test void rejectsMissingSourceAndInventedQuotation() {
        assertThatThrownBy(()->ClaimFrameResearch.validate(mapper.createObjectNode(),passages)).isInstanceOf(ReaderValidationFailure.class);
        var forged=frames();((ObjectNode)forged.at("/s1/0")).put("sourceQuote","B가 A를 샀어요.");
        assertThatThrownBy(()->ClaimFrameResearch.validate(forged,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void restoresWholeSourceByIdWithoutModelCopyingCodeOrMarkdown() {
        var input=frames();((ObjectNode)input.at("/s1/0")).remove("sourceQuote");
        assertThat(ClaimFrameResearch.restoreSourceAnchors(input,passages).at("/s1/0/sourceQuote").asText()).isEqualTo(passages.get(0).text());
        assertThatThrownBy(()->ClaimFrameResearch.restoreSourceAnchors(frames(),passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
