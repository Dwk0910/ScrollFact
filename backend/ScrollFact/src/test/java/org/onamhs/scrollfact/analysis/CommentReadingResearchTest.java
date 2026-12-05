package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class CommentReadingResearchTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final EvaluationInput input = new EvaluationInput(new DocumentInfo("https://example.com", "토론"),
        List.of(new Passage("section-1", "#body", "도서관"), new Passage("comment-1", "#a", "시간이 부족해서 연장을 원해요."),
            new Passage("comment-2", "#b", "언제 시작하나요?")), List.of());

    private ObjectNode output() {
        var root = mapper.createObjectNode(); var readings = root.putObject("commentReadings");
        for (String id : List.of("comment-1", "comment-2")) readings.putObject(id)
            .put("target", "개방 시간").put("position", "원문의 입장 또는 질문")
            .put("reason", "").put("qualification", "").put("ownQuoteRef", "all");
        root.putArray("perspectiveGroups");
        return root;
    }

    @Test void validatesOnlyCommentCoverageAndReferenceLocationsWithoutCertifyingMeaning() {
        var output = output();
        var readings = CommentReadingResearch.validateAndRemove(output, input);
        assertThat(readings.size()).isEqualTo(2);
        assertThat(output.has("commentReadings")).isFalse();
        assertThat(output.has("perspectiveGroups")).isTrue();
        // The deliberate placeholder meanings are accepted: this is explicitly a structural checker.
    }

    @Test void rejectsMissingCommentsCrossCommentReferencesAndNonTextualInterpretations() {
        var missing = output(); ((ObjectNode) missing.path("commentReadings")).remove("comment-2");
        assertThatThrownBy(() -> CommentReadingResearch.validateAndRemove(missing, input)).isInstanceOf(ReaderValidationFailure.class);
        var crossed = output(); ((ObjectNode) crossed.at("/commentReadings/comment-1")).put("ownQuoteRef", "comment-2:all");
        assertThatThrownBy(() -> CommentReadingResearch.validateAndRemove(crossed, input)).isInstanceOf(ReaderValidationFailure.class);
        var number = output(); ((ObjectNode) number.at("/commentReadings/comment-1")).put("position", 1);
        assertThatThrownBy(() -> CommentReadingResearch.validateAndRemove(number, input)).isInstanceOf(ReaderValidationFailure.class);
    }
}
