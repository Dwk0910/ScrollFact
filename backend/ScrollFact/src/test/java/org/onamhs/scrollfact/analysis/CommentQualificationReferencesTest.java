package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class CommentQualificationReferencesTest {
    final ObjectMapper mapper = new ObjectMapper();
    final EvaluationInput input = new EvaluationInput(new DocumentInfo("https://example.com", "토론"),
        List.of(new Passage("comment-1", "#c1", "저장에 찬성합니다. 허락받은 경우에만 가능합니다.")), List.of());

    JsonNode output() throws Exception {
        return mapper.readTree("""
            {"commentPositions":{"comment-1":[{"target":"저장","position":"허락받은 저장에 찬성",
            "reason":"","qualification":"허락받은 경우에만","kind":"assessment",
            "positionQuoteRefs":["s1"],"reasonQuoteRefs":[],"qualificationQuoteRefs":["s2"]}]}}
            """);
    }
    JsonNode restore(JsonNode output) {
        return CommentQualificationReferences.restore(output, input, new GeminiQuoteReferences(input), mapper, true, true);
    }
    @Test void retainsConditionAnchorWithoutChangingTextOrInput() throws Exception {
        var original = output();
        var restored = restore(original);
        assertThat(restored.at("/commentPositions/comment-1/0/positionQuoteRefs"))
            .isEqualTo(mapper.valueToTree(List.of("s1", "s2")));
        assertThat(restored.at("/commentPositions/comment-1/0/qualification")).isEqualTo(original.at("/commentPositions/comment-1/0/qualification"));
        assertThat(original.at("/commentPositions/comment-1/0/qualificationQuoteRefs")).hasSize(1);
        assertThat(CommentPositionsResearch.validate(restored, input)).isEqualTo(restored);
    }
    @Test void rejectsMissingForeignDuplicateOrUnnecessaryAnchors() throws Exception {
        for (var refs : List.<List<String>>of(List.of(), List.of("comment-2:s1"), List.of("s999"), List.of("s2", "s2"))) {
            var output = output();
            ((ObjectNode) output.at("/commentPositions/comment-1/0")).set("qualificationQuoteRefs", mapper.valueToTree(refs));
            assertThatThrownBy(() -> restore(output)).isInstanceOf(ReaderValidationFailure.class);
        }
        var output = output();
        ((ObjectNode) output.at("/commentPositions/comment-1/0")).put("qualification", "");
        assertThatThrownBy(() -> restore(output)).isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode) output.at("/commentPositions/comment-1/0")).putArray("qualificationQuoteRefs");
        assertThat(restore(output).at("/commentPositions/comment-1/0/positionQuoteRefs")).hasSize(1);
    }
    @Test void conditionCannotRescueQuotedOnlyPosition() throws Exception {
        var quoted = new EvaluationInput(input.document(), input.passages(), List.of(), List.of(), p -> {},
            new DocumentContext("", Map.of(), List.of(), List.of(new SourceQuotation("comment-1", "저장에 찬성합니다."))));
        assertThatThrownBy(() -> CommentQualificationReferences.restore(output(), quoted, new GeminiQuoteReferences(quoted), mapper, true, true))
            .isInstanceOf(ReaderValidationFailure.class).hasMessageContaining("QUOTED_ONLY_POSITION");
    }
    @Test void requiresConditionReferencesInTransportAndKeepsEmptyComments() throws Exception {
        var schema = CommentQualificationReferences.schema(CommentPositionRows.schema(CommentPositionsResearch.schema(input, mapper), mapper), mapper);
        assertThat(schema.at("/properties/commentPositions/items/properties/positions/items/required"))
            .isEqualTo(mapper.valueToTree(List.of("target", "position", "reason", "qualification", "kind", "positionQuoteRefs", "reasonQuoteRefs", "qualificationQuoteRefs")));
        assertThat(restore(mapper.readTree("{\"commentPositions\":{\"comment-1\":[]}}")))
            .isEqualTo(mapper.readTree("{\"commentPositions\":{\"comment-1\":[]}}"));
    }
}
