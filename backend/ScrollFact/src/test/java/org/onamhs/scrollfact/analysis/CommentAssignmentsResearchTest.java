package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class CommentAssignmentsResearchTest {
    @Test void restoresOneEntryPerCommentAndGroupsMatchingLabelsInSourceOrder() throws Exception {
        var m=new ObjectMapper();var input=new EvaluationInput(new DocumentInfo("https://example.org/thread","토론"),List.of(new Passage("section-1","p","본문"),new Passage("comment-1","c1","시간이 궁금해요"),new Passage("comment-2","c2","언제 하나요")),List.of());
        var schema=CommentAssignmentsResearch.schema(new GeminiQuoteReferences(input).schema(m,input),input,m);
        assertThat(schema.at("/properties").has("perspectives")).isFalse();
        assertThat(schema.at("/properties/commentAssignments/required").toString()).isEqualTo("[\"comment-1\",\"comment-2\"]");
        var wire=m.readTree("{\"blocks\":[],\"commentAssignments\":{\"comment-2\":{\"label\":\"시기 질문\",\"quoteRef\":\"all\",\"reason\":\"이유가 명시되지 않았습니다.\"},\"comment-1\":{\"label\":\"시기 질문\",\"quoteRef\":\"all\",\"reason\":\"이유가 명시되지 않았습니다.\"}}}");
        var restored=CommentAssignmentsResearch.restore(wire,input,m);
        assertThat(restored.path("perspectives").size()).isEqualTo(1);
        assertThat(restored.at("/perspectives/0/entries/0/blockId").asText()).isEqualTo("comment-1");
        assertThat(restored.at("/perspectives/0/entries/1/blockId").asText()).isEqualTo("comment-2");
        assertThat(wire.has("commentAssignments")).isTrue();
        ((ObjectNode)wire.path("commentAssignments")).remove("comment-1");
        assertThatThrownBy(()->CommentAssignmentsResearch.restore(wire,input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
}
