package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class PositionTargetResearchTest {
    private final ObjectMapper m=new ObjectMapper();
    private JsonNode input() throws Exception {return m.readTree("""
        {"positions":[{"id":"a","commentId":"c1","position":"찬성","qualification":"직원 있을 때","positionQuoteRefs":["s1"]},
        {"id":"b","commentId":"c2","position":"반대","reason":"운영 부담"}]}
        """);}
    @Test void sharedTargetDoesNotClaimSameStanceAndKeepsAllFields() throws Exception {
        var input=input();var before=input.deepCopy();
        var output=m.readTree("{\"targets\":[{\"label\":\"야간 개방\",\"positionIds\":[\"a\",\"b\"]}]}");
        var targets=PositionTargetResearch.validate(output,input,m);
        assertThat(targets.at("/0/positions")).isEqualTo(input.path("positions"));
        assertThat(targets.at("/0/stanceGroupingComplete").asBoolean()).isFalse();
        assertThat(targets.at("/0/targetId").asText()).isEqualTo("target-1");
        assertThat(targets.at("/0/groups").isMissingNode()).isTrue();
        assertThat(input).isEqualTo(before);
    }
    @Test void rejectsMissingDuplicateAndUnknownPositions() throws Exception {
        for(String ids:new String[]{"[\"a\"]","[\"a\",\"a\"]","[\"a\",\"unknown\"]"}) {
            var output=m.readTree("{\"targets\":[{\"label\":\"대상\",\"positionIds\":"+ids+"}]}");
            assertThatThrownBy(()->PositionTargetResearch.validate(output,input(),m)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
}
