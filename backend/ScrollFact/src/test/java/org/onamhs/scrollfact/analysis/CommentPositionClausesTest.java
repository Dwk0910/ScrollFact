package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class CommentPositionClausesTest {
    final ObjectMapper m=new ObjectMapper();
    final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.com","토론"),List.of(new Passage("comment-1","#c","허락받으면 저장할 수 있다. 철회하면 중단해야 한다.")),List.of());
    JsonNode output() throws Exception {return m.readTree("""
    {"commentPositions":{"comment-1":[{"target":"저장 규칙","position":[{"text":"동의 시 저장할 수 있어요.","quoteRefs":["s1"]},{"text":"철회 시 중단해야 해요.","quoteRefs":["s2"]}],"reason":"","qualification":"","kind":"proposal","reasonQuoteRefs":[]}]}}
    """);}
    @Test void preservesBothClausesAndTheirOwnSourceReferences() throws Exception {
        var out=CommentPositionClauses.restore(output(),new GeminiQuoteReferences(input),m);
        assertThat(out.at("/commentPositions/comment-1/0/position").asText()).isEqualTo("동의 시 저장할 수 있어요.\n철회 시 중단해야 해요.");
        assertThat(out.at("/commentPositions/comment-1/0/positionQuoteRefs")).hasSize(2);
        assertThat(CommentPositionsResearch.validate(out,input)).isEqualTo(out);
    }
    @Test void refusesUnanchoredOrEmptyClausesBeforeExistingValidation() throws Exception {
        var wrong=output();((ObjectNode)wrong.at("/commentPositions/comment-1/0/position/1")).putArray("quoteRefs").add("comment-2:s1");
        assertThatThrownBy(()->CommentPositionClauses.restore(wrong,new GeminiQuoteReferences(input),m)).isInstanceOf(ReaderValidationFailure.class);
        var empty=output();((ArrayNode)empty.at("/commentPositions/comment-1/0/position")).removeAll();
        assertThatThrownBy(()->CommentPositionClauses.restore(empty,new GeminiQuoteReferences(input),m)).isInstanceOf(ReaderValidationFailure.class);
    }
}
