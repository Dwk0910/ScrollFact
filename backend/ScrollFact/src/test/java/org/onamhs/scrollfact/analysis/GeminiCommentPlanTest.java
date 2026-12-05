package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class GeminiCommentPlanTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final EvaluationInput input = new EvaluationInput(new DocumentInfo("https://example.org/thread", "질문"), List.of(
        new Passage("section-1", "p", "행사 안내"), new Passage("comment-1", "c1", "언제 하나요?"), new Passage("comment-2", "c2", "시작 시간이 궁금해요.")), List.of());
    private JsonNode wire() throws Exception {
        return mapper.readTree("""
            {"blocks":[],"perspectiveGroups":[{"groupId":"time","label":"시기 질문"}],
             "commentAssignments":{
              "comment-2":{"groupId":"time","quoteRef":"all","reasonKind":"not_stated","reason":"시간이 궁금하기 때문에"},
              "comment-1":{"groupId":"time","quoteRef":"all","reasonKind":"not_stated","reason":"언제인지 모르기 때문에"}}}
            """);
    }
    @Test void restoresGroupedCommentsInOriginalOrderWithoutInventingReasons() throws Exception {
        var schema = GeminiCommentPlan.schema(new GeminiQuoteReferences(input).schema(mapper, input), input, mapper);
        assertThat(schema.at("/properties/commentAssignments/required").toString()).isEqualTo("[\"comment-1\",\"comment-2\"]");
        assertThat(schema.path("properties").has("perspectives")).isFalse();
        var source = wire(); var restored = GeminiCommentPlan.restore(source, input, mapper);
        assertThat(restored.path("perspectives").size()).isEqualTo(1);
        assertThat(restored.at("/perspectives/0/entries/0/blockId").asText()).isEqualTo("comment-1");
        assertThat(restored.at("/perspectives/0/entries/1/blockId").asText()).isEqualTo("comment-2");
        assertThat(restored.at("/perspectives/0/entries/0/reason").asText()).isEqualTo("이유가 명시되지 않았습니다.");
        assertThat(source.has("commentAssignments")).isTrue();
    }
    @Test void rejectsMissingCommentUnknownGroupAndDuplicateGroupLabels() throws Exception {
        var missing=wire(); ((ObjectNode)missing.path("commentAssignments")).remove("comment-1");
        assertThatThrownBy(()->GeminiCommentPlan.restore(missing,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
        var unknown=wire(); ((ObjectNode)unknown.at("/commentAssignments/comment-1")).put("groupId","invented");
        assertThatThrownBy(()->GeminiCommentPlan.restore(unknown,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
        var duplicate=wire(); ((ArrayNode)duplicate.path("perspectiveGroups")).addObject().put("groupId","other").put("label","시기 질문");
        assertThatThrownBy(()->GeminiCommentPlan.restore(duplicate,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
    }
}
