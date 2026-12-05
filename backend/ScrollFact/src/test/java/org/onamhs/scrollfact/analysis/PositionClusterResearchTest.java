package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class PositionClusterResearchTest {
    @Test void roleCountsPreserveQuestionsAndExplanationsWithoutCallingThemVotes() throws Exception {
        var m=new ObjectMapper();
        var input=m.readTree("""
        {"positions":[{"id":"p1","commentId":"c1","kind":"question"},{"id":"p2","commentId":"c1","kind":"explanation"},{"id":"p3","commentId":"c1","kind":"proposal"},{"id":"p4","commentId":"c2","kind":"assessment"},{"id":"p5","commentId":"c2"}]}
        """);
        var output=m.readTree("""
        {"targets":[{"label":"처리","groups":[{"label":"질문과 배경","positionIds":["p1","p2"]},{"label":"제안","positionIds":["p3","p4","p5"]}]}]}
        """);
        var restored=PositionClusterResearch.validate(output,input,m);
        var before=restored.deepCopy();var summary=PositionClusterResearch.summary(restored,m);
        assertThat(summary.path("entryKindCounts")).isEqualTo(m.readTree("{\"question\":1,\"explanation\":1,\"proposal\":1,\"assessment\":1,\"unclassified\":1}"));
        assertThat(summary.path("positionCount").asInt()).isEqualTo(5);
        assertThat(summary.path("uniqueCommentCount").asInt()).isEqualTo(2);
        assertThat(summary.path("isVoteCount").asBoolean()).isFalse();
        assertThat(summary.path("kindClassificationBasis").asText()).isEqualTo("model_interpretation_not_verified");
        assertThat(restored).isEqualTo(before);
    }
    @Test void globalCountsDoNotAddRepeatedCommentsAcrossTargetsOrGroups() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"positions":[{"id":"p1","commentId":"c1"},{"id":"p2","commentId":"c1"},{"id":"p3","commentId":"c2"},{"id":"p4","commentId":"c2"}]}
        """);
        var output=m.readTree("""
        {"targets":[{"label":"패키지","groups":[{"label":"대안 허용","positionIds":["p1"]},{"label":"통합 선호","positionIds":["p2"]}]},{"label":"규칙 A","groups":[{"label":"변경 제안","positionIds":["p3"]}]},{"label":"규칙 B","groups":[{"label":"변경 제안","positionIds":["p4"]}]}]}
        """);
        var restored=PositionClusterResearch.validate(output,input,m);
        var counts=PositionClusterResearch.summary(restored,m);
        assertThat(counts.path("positionCount").asInt()).isEqualTo(4);
        assertThat(counts.path("uniqueCommentCount").asInt()).isEqualTo(2);
        assertThat(counts.path("targetCommentMembershipCount").asInt()).isEqualTo(3);
        assertThat(counts.path("groupCommentMembershipCount").asInt()).isEqualTo(4);
        assertThat(counts.path("commentsAcrossMultipleTargets")).isEqualTo(m.readTree("[\"c2\"]"));
        assertThat(counts.path("commentsAcrossMultipleGroups")).isEqualTo(m.readTree("[\"c1\",\"c2\"]"));
        assertThat(counts.path("isPeopleCount").asBoolean()).isFalse();
        var duplicate=restored.deepCopy();((com.fasterxml.jackson.databind.node.ArrayNode)duplicate).add(restored.get(0));
        assertThatThrownBy(()->PositionClusterResearch.summary(duplicate,m)).isInstanceOf(ReaderValidationFailure.class);
        assertThat(PositionClusterResearch.summary(m.readTree("[]"),m).path("uniqueCommentCount").asInt()).isZero();
    }
    @Test void preservesTwoPositionsFromOneCommentWithoutDoubleCountingCommentsOrRewritingReasons() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"positions":[{"id":"p1","commentId":"c1","reason":"퇴근 후 이용","quote":"야간 찬성"},{"id":"p2","commentId":"c1","reason":"즉흥 방문","quote":"예약 반대"}]}
        """);
        var output=m.readTree("""
        {"targets":[{"label":"운영","groups":[{"label":"야간 확대","positionIds":["p1"]},{"label":"예약 반대","positionIds":["p2"]}]}]}
        """);
        var result=PositionClusterResearch.validate(output,input,m);
        assertThat(result.at("/0/commentCount").asInt()).isEqualTo(1);
        assertThat(result.at("/0/positionCount").asInt()).isEqualTo(2);
        assertThat(result.at("/0/groupCommentMembershipCount").asInt()).isEqualTo(2);
        assertThat(result.at("/0/commentGroupsDisjoint").asBoolean()).isFalse();
        assertThat(result.at("/0/overlappingCommentIds/0").asText()).isEqualTo("c1");
        assertThat(result.at("/0/groups/1/positions/0")).isEqualTo(input.at("/positions/1"));
        assertThatThrownBy(()->PositionClusterResearch.validate(m.readTree(output.toString().replace("\"p2\"","\"p1\"")),input,m)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->PositionClusterResearch.validate(m.readTree("{\"targets\":[]}"),input,m)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->PositionClusterResearch.validate(m.readTree(output.toString().replace("\"p2\"","\"unknown\"")),input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void clausesInOneGroupCountAsOneCommentMembership() throws Exception {
        var m=new ObjectMapper();
        var input=m.readTree("""
        {"positions":[{"id":"p1","commentId":"c1"},{"id":"p2","commentId":"c1"},{"id":"p3","commentId":"c2"}]}
        """);
        var output=m.readTree("""
        {"targets":[{"label":"신청 방식","groups":[{"label":"기본과 예외","positionIds":["p1","p2"]},{"label":"다른 방안","positionIds":["p3"]}]}]}
        """);
        var result=PositionClusterResearch.validate(output,input,m);
        assertThat(result.at("/0/positionCount").asInt()).isEqualTo(3);
        assertThat(result.at("/0/commentCount").asInt()).isEqualTo(2);
        assertThat(result.at("/0/groupCommentMembershipCount").asInt()).isEqualTo(2);
        assertThat(result.at("/0/commentGroupsDisjoint").asBoolean()).isTrue();
        assertThat(result.at("/0/overlappingCommentIds")).isEmpty();
        assertThat(result.at("/0/groups/0/commentCount").asInt()).isEqualTo(1);
    }
}
