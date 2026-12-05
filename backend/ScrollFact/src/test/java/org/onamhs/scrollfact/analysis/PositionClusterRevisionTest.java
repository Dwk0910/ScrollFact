package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class PositionClusterRevisionTest {
    private final ObjectMapper m=new ObjectMapper();
    private JsonNode input() throws Exception {
        return m.readTree("""
        {"positions":[{"id":"a","commentId":"c1","qualification":"확인 뒤에만","positionQuoteRefs":["s2"]},
        {"id":"b","commentId":"c2","reason":"방문 기회"}],
        "previousGrouping":{"targets":[{"label":"예약","groups":[{"label":"기존","positionIds":["a","b"]}]}]}}
        """);
    }
    @Test void recordsSplitAndPreservesAllInterpretationFields() throws Exception {
        var input=input();var original=input.deepCopy();
        var output=m.readTree("""
        {"targets":[{"label":"예약","groups":[{"label":"조건부","positionIds":["a"]},{"label":"다른 이유","positionIds":["b"]}]}]}
        """);
        var trace=PositionClusterRevision.validate(input,output,m);
        assertThat(trace.path("pairChanges")).hasSize(1);
        assertThat(trace.at("/pairChanges/0/change").asText()).isEqualTo("separated");
        assertThat(trace.at("/groups/0/groups/0/positions/0")).isEqualTo(input.at("/positions/0"));
        assertThat(trace.at("/groups/0/groups/1/positions/0")).isEqualTo(input.at("/positions/1"));
        assertThat(input).isEqualTo(original);
        assertThat(trace.path("semanticVerified").asBoolean()).isFalse();
    }
    @Test void reorderingIsNotRevisionButRenameIsVisible() throws Exception {
        var input=input();
        var reordered=m.readTree(input.path("previousGrouping").toString().replace("[\"a\",\"b\"]","[\"b\",\"a\"]"));
        assertThat(PositionClusterRevision.validate(input,reordered,m).path("assignmentChanges")).isEmpty();
        var renamed=m.readTree(reordered.toString().replace("기존","새 제목"));
        var trace=PositionClusterRevision.validate(input,renamed,m);
        assertThat(trace.path("assignmentChanges")).hasSize(2);
        assertThat(trace.path("pairChanges")).isEmpty();
    }
    @Test void rejectsLostOrInventedPositions() throws Exception {
        var input=input();var output=input.path("previousGrouping").toString();
        for(String altered:new String[]{output.replace("\"a\",\"b\"","\"a\""),output.replace("\"b\"","\"unknown\"")}) {
            assertThatThrownBy(()->PositionClusterRevision.validate(input,m.readTree(altered),m)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
}
