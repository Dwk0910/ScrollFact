package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class CommentPositionRowsTest {
    final ObjectMapper m=new ObjectMapper();
    EvaluationInput input(int count) {
        var p=new ArrayList<Passage>();for(int i=1;i<=count;i++)p.add(new Passage("comment-"+i,"#c"+i,"원문 하나. 원문 둘."));
        return new EvaluationInput(new DocumentInfo("https://example.com","토론"),p,List.of());
    }
    @Test void keepsTransportSchemaConstantWhilePreservingPositionShape() {
        var small=CommentPositionRows.schema(CommentPositionsResearch.schema(input(1),m),m);
        var large=CommentPositionRows.schema(CommentPositionsResearch.schema(input(50),m),m);
        assertThat(large).isEqualTo(small);
        assertThat(large.at("/properties/commentPositions/items/properties/positions/items/properties/kind/enum")).hasSize(4);
    }
    @Test void restoresRowsAndStillRejectsMissingDuplicateAndUnownedReferences() throws Exception {
        var source=input(1);var rows=m.readTree("""
        {"commentPositions":[{"commentId":"comment-1","positions":[{"target":"원문","position":"입장","reason":"","qualification":"","kind":"assessment","positionQuoteRefs":["s1"],"reasonQuoteRefs":[]}]}]}
        """);
        assertThat(CommentPositionsResearch.validate(CommentPositionRows.restore(rows,source.passages(),m),source).at("/commentPositions/comment-1")).hasSize(1);
        var missing=m.readTree("{\"commentPositions\":[]}");
        assertThatThrownBy(()->CommentPositionRows.restore(missing,source.passages(),m)).isInstanceOf(ReaderValidationFailure.class);
        var duplicate=rows.deepCopy();((ArrayNode)duplicate.path("commentPositions")).add(rows.path("commentPositions").get(0));
        assertThatThrownBy(()->CommentPositionRows.restore(duplicate,source.passages(),m)).isInstanceOf(ReaderValidationFailure.class);
        var foreign=rows.deepCopy();((ObjectNode)foreign.at("/commentPositions/0/positions/0")).putArray("positionQuoteRefs").add("comment-2:s1");
        assertThatThrownBy(()->CommentPositionsResearch.validate(CommentPositionRows.restore(foreign,source.passages(),m),source)).isInstanceOf(ReaderValidationFailure.class);
    }
}
