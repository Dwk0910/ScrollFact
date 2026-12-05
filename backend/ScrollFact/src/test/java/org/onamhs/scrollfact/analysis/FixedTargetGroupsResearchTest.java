package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class FixedTargetGroupsResearchTest {
    private final ObjectMapper m=new ObjectMapper();
    private JsonNode input() throws Exception {
        var x=m.readTree("""
        {"positions":[{"id":"a","commentId":"c1","qualification":"조건","positionQuoteRefs":["s1"]},
        {"id":"b","commentId":"c2"}],"targetPlan":[{"targetId":"t1","label":"기록","positions":[]},{"targetId":"t2","label":"공개","positions":[]}]}
        """);
        ((ArrayNode)x.at("/targetPlan/0/positions")).add(x.at("/positions/0").deepCopy());
        ((ArrayNode)x.at("/targetPlan/1/positions")).add(x.at("/positions/1").deepCopy());return x;
    }
    private JsonNode output() throws Exception {return m.readTree("""
        {"targets":[{"targetId":"t2","groups":[{"label":"관점2","positionIds":["b"]}]},
        {"targetId":"t1","groups":[{"label":"관점1","positionIds":["a"]}]}]}
        """);}
    @Test void restoresFixedTargetOrderLabelsAndOriginalInterpretation() throws Exception {
        var input=input();var before=input.deepCopy();var result=FixedTargetGroupsResearch.validate(output(),input,m);
        assertThat(result.at("/0/targetId").asText()).isEqualTo("t1");
        assertThat(result.at("/0/label").asText()).isEqualTo("기록");
        assertThat(result.at("/0/groups/0/positions/0")).isEqualTo(input.at("/positions/0"));
        assertThat(input).isEqualTo(before);
    }
    @Test void rejectsMovedMissingUnknownOrDuplicateTargets() throws Exception {
        var base=output().toString();
        for(var text:new String[]{base.replace("\"b\"","\"a\""),base.replace("t2","unknown"),base.replace("t2","t1"),"{\"targets\":[]}"})
            assertThatThrownBy(()->FixedTargetGroupsResearch.validate(m.readTree(text),input(),m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void rejectsChangedInterpretationInsidePlan() throws Exception {
        var input=input();((ObjectNode)input.at("/targetPlan/0/positions/0")).put("qualification","변경");
        assertThatThrownBy(()->FixedTargetGroupsResearch.validate(output(),input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void revisionKeepsTargetIdentityAndValidatesPriorAssignments() throws Exception {
        var input=(ObjectNode)input();input.set("previousFixedGrouping",output());
        var revised=m.readTree(output().toString().replace("관점1","수정된 관점"));
        var trace=FixedTargetGroupsResearch.revision(input,revised,m);
        assertThat(trace.path("assignmentChanges")).hasSize(1);
        assertThat(trace.path("pairChanges")).isEmpty();
        assertThat(trace.at("/groups/0/targetId").asText()).isEqualTo("t1");
        assertThat(trace.at("/groups/0/groups/0/positions/0")).isEqualTo(input.at("/positions/0"));
        input.set("previousFixedGrouping",m.readTree("{\"targets\":[]}"));
        assertThatThrownBy(()->FixedTargetGroupsResearch.revision(input,revised,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void rejectsTargetLabelEchoWithoutAViewpoint() throws Exception {
        var echoed=m.readTree(output().toString().replace("관점1"," 기록 "));
        assertThatThrownBy(()->FixedTargetGroupsResearch.validate(echoed,input(),m))
            .isInstanceOf(ReaderValidationFailure.class).hasMessageContaining("NON_INFORMATIVE_GROUP");
    }
    @Test void optionalQuestionRoleGuardRejectsMixedGroupsButPreservesSeparateOnes() throws Exception {
        var input=(ObjectNode)input();input.put("preserveQuestionRole",true);
        ((ObjectNode)input.at("/positions/0")).put("kind","question");
        ((ObjectNode)input.at("/positions/1")).put("kind","proposal");
        var plan=input.putArray("targetPlan").addObject().put("targetId","t1").put("label","정책");
        plan.set("positions",input.path("positions").deepCopy());
        var mixed=m.readTree("{\"targets\":[{\"targetId\":\"t1\",\"groups\":[{\"label\":\"찬성\",\"positionIds\":[\"a\",\"b\"]}]}]}");
        assertThatThrownBy(()->FixedTargetGroupsResearch.validate(mixed,input,m))
            .isInstanceOf(ReaderValidationFailure.class).hasMessageContaining("MIXED_QUESTION_GROUP");
        var separate=m.readTree("{\"targets\":[{\"targetId\":\"t1\",\"groups\":[{\"label\":\"질문\",\"positionIds\":[\"a\"]},{\"label\":\"찬성\",\"positionIds\":[\"b\"]}]}]}");
        assertThat(FixedTargetGroupsResearch.validate(separate,input,m).at("/0/groups")).hasSize(2);
    }
    @Test void scopedRepairCopiesUnreviewedTargetsAndRejectsEscapes() throws Exception {
        var input=(ObjectNode)input();input.set("previousFixedGrouping",output());
        input.putArray("reviewTargetIds").add("t1");var before=input.deepCopy();
        var partial=m.createObjectNode();partial.putArray("targets").add(output().at("/targets/1").deepCopy());
        ((ObjectNode)partial.at("/targets/0/groups/0")).put("label","수정된 관점");
        var merged=FixedTargetGroupsResearch.mergeRepair(partial,input,m);
        assertThat(merged.at("/targets/0")).isEqualTo(output().at("/targets/0"));
        assertThat(merged.at("/targets/1/groups/0/label").asText()).isEqualTo("수정된 관점");
        assertThat(input).isEqualTo(before);
        assertThatThrownBy(()->FixedTargetGroupsResearch.mergeRepair(output(),input,m)).isInstanceOf(ReaderValidationFailure.class);
        var moved=m.readTree(partial.toString().replace("\"a\"","\"b\""));
        assertThatThrownBy(()->FixedTargetGroupsResearch.mergeRepair(moved,input,m)).isInstanceOf(ReaderValidationFailure.class);
        var missing=m.readTree("{\"targets\":[]}");
        assertThatThrownBy(()->FixedTargetGroupsResearch.mergeRepair(missing,input,m)).isInstanceOf(ReaderValidationFailure.class);
        input.putArray("reviewTargetIds");
        assertThat(FixedTargetGroupsResearch.mergeRepair(missing,input,m)).isEqualTo(output());
        input.putArray("reviewTargetIds").add("unknown");
        assertThatThrownBy(()->FixedTargetGroupsResearch.repairSchema(input,m)).isInstanceOf(ReaderValidationFailure.class);
        input.putArray("reviewTargetIds").add("t1").add("t1");
        assertThatThrownBy(()->FixedTargetGroupsResearch.repairSchema(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
}
