package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class PositionGroupPairAuditTest {
    @Test void pairwiseAgreementDoesNotTransitivelyCertifyAGroup() throws Exception {
        var m=new ObjectMapper();
        var groups=m.readTree("""
        [{"label":"대상","groups":[{"label":"관점","positions":[{"id":"a"},{"id":"b"},{"id":"c"}]}]}]
        """);
        var before=groups.deepCopy();
        var pairs=m.readTree("""
        {"pairs":[{"id":"ab","left":{"id":"a"},"right":{"id":"b"}},
        {"id":"bc","left":{"id":"b"},"right":{"id":"c"}}]}
        """);
        var decisions=m.readTree("""
        [{"pairId":"ab","decision":"merge"},{"pairId":"bc","decision":"merge"}]
        """);
        var issues=PositionGroupPairAudit.inspect(groups,pairs,decisions);
        assertThat(issues).hasSize(1);
        assertThat(issues.get(0).decision()).isEqualTo("not_checked");
        assertThat(issues.get(0).left()).isEqualTo("a");
        assertThat(issues.get(0).right()).isEqualTo("c");
        assertThat(groups).isEqualTo(before);
    }
    @Test void surfacesSeparateAndUncertainWithoutRewritingGroup() throws Exception {
        var m=new ObjectMapper();
        var groups=m.readTree("""
        [{"label":"대상","groups":[{"label":"관점","positions":[{"id":"a"},{"id":"b"}]}]}]
        """);
        var pairs=m.readTree("""
        {"pairs":[{"id":"ab","left":{"id":"b"},"right":{"id":"a"}}]}
        """);
        for(String decision:new String[]{"separate","uncertain"}) {
            var rows=m.readTree("[{\"pairId\":\"ab\",\"decision\":\""+decision+"\"}]");
            assertThat(PositionGroupPairAudit.inspect(groups,pairs,rows).get(0).decision()).isEqualTo(decision);
        }
    }
}
