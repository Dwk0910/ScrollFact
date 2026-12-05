package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class ResearchQualityReviewsTest {
    @TempDir Path root;
    @Test void staleAnswerCannotInheritAPassingManualReview()throws Exception {
        var mapper=new ObjectMapper();Files.writeString(root.resolve("sample-response.json"),"original");
        String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest("original".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        var ledger=mapper.readTree("[{\"label\":\"sample\",\"model\":\"m\",\"contract\":\"narrative\",\"requestSha256\":\"req\",\"status\":\"validated\"}]");
        var reviews=mapper.valueToTree(List.of(Map.of("label","sample","rubric","fixed-v1","criterion","conditions","verdict","fail","requestSha256","req","responseSha256",hash,"reviewer","manual","evidence","The exception was omitted.")));
        ResearchMetrics.write(root,ledger,mapper);
        assertThat(Files.readString(root.resolve("metrics/quality-reviews.json"))).isEqualTo("[ ]");
        Files.writeString(root.resolve("quality-reviews.json"),mapper.writeValueAsString(reviews));
        ResearchMetrics.write(root,ledger,mapper);
        assertThat(Files.readString(root.resolve("metrics/quality-reviews.csv"))).contains("matched","fail","The exception was omitted.");
        // HTTP/schema validation never overrides an explicit semantic failure.
        assertThat(mapper.valueToTree(ResearchMetrics.report(ledger)).at("/models/0/semanticQuality").asText()).isEqualTo("not_scored");
        Files.writeString(root.resolve("sample-response.json"),"replacement");
        var stale=ResearchQualityReviews.rows(root,ledger,reviews).get(0);
        assertThat(stale.get("bindingStatus")).isEqualTo("response_changed");
        assertThat(stale.get("verdict")).isEqualTo("not_assessed");
        ((com.fasterxml.jackson.databind.node.ObjectNode)ledger.get(0)).put("requestSha256","new");
        assertThat(ResearchQualityReviews.rows(root,ledger,reviews).get(0).get("bindingStatus")).isEqualTo("request_changed");
        assertThatThrownBy(()->ResearchQualityReviews.rows(root,ledger,mapper.valueToTree(List.of(reviews.get(0),reviews.get(0)))))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
