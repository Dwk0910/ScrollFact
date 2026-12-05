package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class CommentCoverageResearchTest {
    @Test void requiresEverySegmentAndARealPositionForRepresentedContent() throws Exception {
        var mapper=new ObjectMapper();
        var input=new EvaluationInput(new DocumentInfo("https://example.com","의견"),List.of(new Passage("comment-1","#c","감사합니다. 연장에 찬성합니다.")),List.of());
        var output=mapper.readTree("""
          {"commentPositions":{"comment-1":[{"target":"연장","position":"찬성","reason":"","qualification":"","kind":"assessment","positionQuoteRefs":["s2"],"reasonQuoteRefs":[]}]},
           "coverage":{"comment-1":{"s1":{"treatment":"acknowledgement","positionIndexes":[]},"s2":{"treatment":"represented","positionIndexes":[0]}}}}
          """);
        assertThat(CommentCoverageResearch.validate(output,input,mapper)).isEqualTo(output);
        var compact=mapper.createObjectNode();compact.set("commentPositions",output.path("commentPositions"));
        var rows=compact.putArray("coverage");
        output.at("/coverage/comment-1").fields().forEachRemaining(entry -> {
            var row=rows.addObject().put("commentId","comment-1").put("quoteRef",entry.getKey());
            row.setAll((ObjectNode)entry.getValue());
        });
        assertThat(CommentCoverageResearch.validateCompact(compact,input,mapper)).isEqualTo(output);
        var duplicate=compact.deepCopy();((ArrayNode)duplicate.path("coverage")).add(rows.get(0).deepCopy());
        assertThatThrownBy(()->CommentCoverageResearch.validateCompact(duplicate,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
        var omitted=output.deepCopy();((ObjectNode)omitted.at("/coverage/comment-1")).remove("s2");
        assertThatThrownBy(()->CommentCoverageResearch.validate(omitted,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
        var invented=output.deepCopy();((ObjectNode)invented.at("/coverage/comment-1/s2")).set("positionIndexes",mapper.valueToTree(List.of(1)));
        assertThatThrownBy(()->CommentCoverageResearch.validate(invented,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
        var fakeCovered=output.deepCopy();((ObjectNode)fakeCovered.at("/coverage/comment-1/s2")).set("positionIndexes",mapper.createArrayNode());
        assertThatThrownBy(()->CommentCoverageResearch.validate(fakeCovered,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
    }
}
