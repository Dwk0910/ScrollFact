package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

class ReaderValidationDiagnosticsTest {
    private final EvaluationInput input = new EvaluationInput(new DocumentInfo("https://private.example/secret", "PRIVATE_TITLE"),
        List.of(new Passage("p1", "p", "PRIVATE_ARTICLE")), List.of(new SourceDocument("https://source.example", "", "", "PRIVATE_EVIDENCE", null)));
    private Output output(String id, String quote, String status, List<Evidence> evidence) {
        return new Output(List.of(new Block(id, "body", "제목", "설명", List.of(new Check(quote,status,"이유",evidence)))), List.of());
    }
    private void check(Output output, String reason, String path) {
        assertThatThrownBy(() -> ReaderContract.validate(output, input)).isInstanceOfSatisfying(ReaderValidationFailure.class, e -> {
            assertThat(e.reason).isEqualTo(reason);
            assertThat(e.location).isEqualTo(path);
            assertThat(e.errorId).matches("[0-9a-f-]{36}");
            assertThat(e.getMessage()).contains(reason, path, e.errorId).doesNotContain("PRIVATE", "https://", "secret");
            assertThat(e.code).isEqualTo("invalid_reader_output");
        });
    }
    @Test void distinguishesMissingBlocksUnknownIdsAndEvidenceFailuresWithoutLeakingValues() {
        check(new Output(List.of(),List.of()),"MISSING_BLOCK","/input/blocks/0");
        check(output("PRIVATE_ID", "PRIVATE_ARTICLE", "opinion", List.of()),"UNKNOWN_BLOCK","/blocks/0/id");
        check(output("p1", "PRIVATE_WRONG_QUOTE", "opinion", List.of()),"QUOTE_MISMATCH","/blocks/0/checks/0/quote");
        check(output("p1", "PRIVATE_ARTICLE", "supported", List.of()),"EVIDENCE_REQUIRED","/blocks/0/checks/0");
        check(output("p1", "PRIVATE_ARTICLE", "supported", List.of(new Evidence("https://private.example/secret", "PRIVATE_EVIDENCE"))),"UNKNOWN_EVIDENCE","/blocks/0/checks/0/evidence/0/url");
        check(output("p1", "PRIVATE_ARTICLE", "supported", List.of(new Evidence("https://source.example", "PRIVATE_WRONG_EVIDENCE"))),"EVIDENCE_MISMATCH","/blocks/0/checks/0/evidence/0/quote");
    }
    @Test void reportsExactReferencePositionWithoutLoggingUntrustedReference() throws Exception {
        var json = new ObjectMapper().readTree("{\"blocks\":[{\"id\":\"p1\",\"checks\":[{\"quoteRef\":\"PRIVATE_KEY\\nFAKE_LOG\"}]}],\"perspectives\":[]}");
        assertThatThrownBy(() -> new GeminiQuoteReferences(input).restore(json)).isInstanceOfSatisfying(ReaderValidationFailure.class, e -> {
            assertThat(e.reason).isEqualTo("UNKNOWN_QUOTE_REF");
            assertThat(e.location).isEqualTo("/blocks/0/checks/0/quoteRef");
            assertThat(e.getMessage()).doesNotContain("PRIVATE", "FAKE_LOG", "\n");
        });
    }
}
