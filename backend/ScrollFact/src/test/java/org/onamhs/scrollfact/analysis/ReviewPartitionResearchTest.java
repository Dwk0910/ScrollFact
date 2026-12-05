package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
class ReviewPartitionResearchTest {
    final ObjectMapper m=new ObjectMapper();
    JsonNode input(){return m.valueToTree(Map.of("expected","SECRET","passages",List.of(Map.of("id","s1","text","원문")),
        "candidates",List.of(Map.of("id","c","text","  먼저😀\t백업해요.\r\n복구는 별개예요.  ","sourceIds",List.of("s1")))));}
    JsonNode cuts(String... ids){return m.valueToTree(Map.of("cuts",Map.of("c",List.of(ids))));}
    @Test void restoresAllCharactersAndBindingsWithExactOffsets() {
        var in=input();var saved=in.deepCopy();var out=ReviewPartitionResearch.restore(cuts("w2","w4"),in,m);
        var children=out.at("/reviewInput/candidates");
        assertThat(children.size()).isEqualTo(2);
        assertThat(children.get(0).path("text").asText()+children.get(1).path("text").asText()).isEqualTo(in.at("/candidates/0/text").asText());
        for(int i=0;i<children.size();i++) {
            var range=out.path("mapping").get(i);var text=in.at("/candidates/0/text").asText();
            assertThat(text.substring(range.path("startUtf16").asInt(),range.path("endUtf16").asInt())).isEqualTo(children.get(i).path("text").asText());
            assertThat(children.get(i).path("sourceIds")).isEqualTo(in.at("/candidates/0/sourceIds"));
        }
        assertThat(in).isEqualTo(saved);
        assertThat(ReviewPartitionResearch.input(in,m).toString()).doesNotContain("SECRET","expected","원문","sourceIds");
    }
    @Test void rejectsMissingTailDuplicateReverseUnknownAndExtraCandidates() {
        for(var bad:List.of(cuts(),cuts("w2"),cuts("w2","w2","w4"),cuts("w3","w2","w4"),cuts("w99"),m.valueToTree(Map.of("cuts",Map.of("other",List.of("w4"))))))
            assertThatThrownBy(()->ReviewPartitionResearch.restore(bad,input(),m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void schemaUsesOnlyKnownCandidateAndBoundaryIds() {
        var s=m.valueToTree(ReviewPartitionResearch.schema(input(),m));
        assertThat(s.at("/properties/cuts/required")).isEqualTo(m.valueToTree(List.of("c")));
        assertThat(s.at("/properties/cuts/properties/c/items/enum")).isEqualTo(m.valueToTree(List.of("w1","w2","w3","w4")));
    }
}
