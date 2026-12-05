package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class SourceOnlyGroupInputTest {
    @Test void excludesPriorInterpretationAndReviewsButKeepsVerbatimSources() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"document":{"title":"원문","url":"https://example.com"},"passages":[{"id":"comment-1","selector":"#c1","text":"조건을 확인하세요."}],"sources":[],
        "positions":[{"id":"p1","commentId":"comment-1","position":"유출금지해석","qualification":"유출금지조건","positionQuoteRefs":["s1"],"reasonQuoteRefs":[]}],
        "targetPlan":[{"targetId":"t1","label":"정책","positions":[{"id":"p1","position":"유출금지해석"}]}],
        "previousFixedGrouping":{"label":"유출금지제목"},"pairReview":["유출금지검토"]}
        """);
        var before=input.deepCopy();var projected=SourceOnlyGroupInput.prepare(input,m);
        assertThat(projected.toString()).doesNotContain("유출금지");
        assertThat(projected.at("/positions/0/sourceQuotes/0/text").asText()).isEqualTo("조건을 확인하세요.");
        assertThat(projected.at("/targetPlan/0/positionIds/0").asText()).isEqualTo("p1");
        var withKind=(ObjectNode)input.deepCopy();withKind.put("preserveQuestionRole",true);
        ((ObjectNode)withKind.at("/positions/0")).put("kind","question");
        var roleProjection=SourceOnlyGroupInput.prepare(withKind,m,true);
        assertThat(roleProjection.at("/positions/0/kind").asText()).isEqualTo("question");
        assertThat(roleProjection.toString()).doesNotContain("유출금지");
        assertThat(input).isEqualTo(before);
        ((ArrayNode)input.at("/positions/0/positionQuoteRefs")).set(0,m.getNodeFactory().textNode("s999"));
        assertThatThrownBy(()->SourceOnlyGroupInput.prepare(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void optionalGroupReviewsAreBoundToActualMembershipAndLabels() throws Exception {
        var m=new ObjectMapper();var input=m.readTree(getClass().getResourceAsStream("/quality/r2-b168-group-review.json"));
        var before=input.deepCopy();var result=SourceOnlyGroupInput.prepare(input,m,true);
        assertThat(result.path("groupLabelReviews")).hasSize(4);
        assertThat(result.at("/previousFixedGrouping/targets")).hasSize(7);
        assertThat(result.at("/positions/0").has("position")).isFalse();
        assertThat(result.at("/positions/0").has("qualification")).isFalse();
        assertThat(input).isEqualTo(before);
        for(String field:new String[]{"positionId","groupLabel","verdict"}) {
            var bad=input.deepCopy();((ObjectNode)bad.at("/groupLabelReviews/0")).put(field,"unknown");
            assertThatThrownBy(()->SourceOnlyGroupInput.prepare(bad,m,true)).isInstanceOf(ReaderValidationFailure.class);
        }
        var duplicate=input.deepCopy();((ArrayNode)duplicate.path("groupLabelReviews")).add(duplicate.at("/groupLabelReviews/0").deepCopy());
        assertThatThrownBy(()->SourceOnlyGroupInput.prepare(duplicate,m,true)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void preservesRoleOverlapAndEmptyReasonWithoutPriorInterpretation() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"document":{"title":"원문","url":"https://example.com"},"passages":[{"id":"comment-1","selector":"#c1","text":"조건을 확인하세요."}],"sources":[],
        "positions":[{"id":"p1","commentId":"comment-1","positionQuoteRefs":["s1"],"reasonQuoteRefs":["s1"]},
        {"id":"p2","commentId":"comment-1","positionQuoteRefs":["s1"],"reasonQuoteRefs":[]}],"targetPlan":[]}
        """);
        var result=SourceOnlyGroupInput.prepare(input,m,true);
        assertThat(result.at("/positions/0/positionQuotes")).isEqualTo(result.at("/positions/0/reasonQuotes"));
        assertThat(result.at("/positions/0/positionQuotes")).hasSize(1);
        assertThat(result.at("/positions/1/reasonQuotes")).isEmpty();
        assertThat(result.at("/positions/0/sourceQuotes").isMissingNode()).isTrue();
    }
}
