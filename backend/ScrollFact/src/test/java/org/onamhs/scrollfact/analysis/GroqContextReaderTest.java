package org.onamhs.scrollfact.analysis;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GroqContextReaderTest {
    @Test void successfulHttpWithUnfinishedReviewHasItsOwnDiagnostic() {
        var coverage=new ContextGuard.Coverage("model_review",List.of("p1"),List.of("p2"));
        var report=new ContextGuard.Report("partial",List.of(),1,coverage);
        var issue=GroqContextReader.reviewIssue(report);
        assertEquals("context_review_incomplete",issue.code());
        assertEquals("context",issue.stage());assertNull(issue.providerHttpStatus());
        assertTrue(issue.message().contains("1곳"));
        assertNull(GroqContextReader.reviewIssue(new ContextGuard.Report("completed",List.of(),0,
            new ContextGuard.Coverage("model_review",List.of("p1","p2"),List.of()))));
    }
}
