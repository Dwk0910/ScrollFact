package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class CommentActionsResearchTest {
    @Test void rejectsInventedOrOtherCommentQuoteWithoutClaimingSemanticValidation() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"comment-1","text":"Screenshots are optional."},{"id":"comment-2","text":"Do not include private messages."}]}
        """);var output=m.readTree("""
        {"commentActions":{"comment-1":[{"actor":"user","action":"attach screenshot","modality":"optional","condition":"","exception":"","sourceQuote":"Screenshots are optional."}],"comment-2":[]}}
        """);
        assertThat(CommentActionsResearch.validate(output,input)).isEqualTo(output);
        var bad=output.toString().replace("Screenshots are optional.","Do not include private messages.");
        assertThatThrownBy(()->CommentActionsResearch.validate(m.readTree(bad),input)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->CommentActionsResearch.validate(m.readTree(output.toString().replace("Screenshots are optional.","Screenshots are required.")),input)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->CommentActionsResearch.validate(m.readTree("{\"commentActions\":{}}"),input)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void restrictedActionNeedsAnExplicitPrerequisiteButDoesNotCertifyItsMeaning() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("{\"passages\":[{\"id\":\"comment-1\",\"text\":\"Only start after approval.\"}]}");
        var output=m.readTree("""
        {"commentActions":{"comment-1":[{"actor":"","action":"시작","modality":"restricted","condition":"승인 후","conditionRole":"prerequisite","exception":"","sourceQuote":"Only start after approval."}]}}
        """);
        assertThat(CommentActionsResearch.validate(output,input,true)).isEqualTo(output);
        assertThatThrownBy(()->CommentActionsResearch.validate(output,input,false)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->CommentActionsResearch.validate(m.readTree(output.toString().replace("prerequisite","trigger")),input,true)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->CommentActionsResearch.validate(m.readTree(output.toString().replace("승인 후","")),input,true)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void savedActualFailureReportsRestrictionFieldWithoutOriginalText() throws Exception {
        var m=new ObjectMapper();var input=m.readTree(getClass().getResourceAsStream("/quality/r2-b184-draft.json"));
        var output=m.readTree(getClass().getResourceAsStream("/quality/r2-b184-draft-invalid-actions.json"));
        var before=output.deepCopy();
        assertThatThrownBy(()->CommentActionsResearch.validate(output,input,true))
            .isInstanceOfSatisfying(ReaderValidationFailure.class,e->{
                assertThat(e.reason).isEqualTo("ACTION_RESTRICTION_PREREQUISITE");
                assertThat(e.location).isEqualTo("/commentActions/1/1/conditionRole");
                assertThat(e.getMessage()).doesNotContain("오른쪽 작성자","런타임","문서나 주석");
            });
        assertThat(output).isEqualTo(before);
    }
    @Test void optInStanceScopePreservesUnknownActorAndRejectsInconsistentScope() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("{\"passages\":[{\"id\":\"comment-1\",\"text\":\"익명일 때만 찬성한다.\"}]}");
        var output=m.readTree("""
        {"commentActions":{"comment-1":[{"actor":"","action":"기록 실행","modality":"unclear","condition":"익명 보장","exception":"","sourceQuote":"익명일 때만 찬성한다.","conditionRole":"prerequisite","stanceHolder":"작성자","stance":"support","conditionAppliesTo":"stance"}]}}
        """);
        var before=output.deepCopy();assertThat(CommentActionsResearch.validate(output,input,true,true)).isEqualTo(output);assertThat(output).isEqualTo(before);
        assertThatThrownBy(()->CommentActionsResearch.validate(output,input,true,false)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->CommentActionsResearch.schema(input,false,true)).isInstanceOf(ReaderValidationFailure.class);
        for(String replacement:new String[]{"none","unknown"}) {
            var bad=m.readTree(output.toString().replace("\"conditionAppliesTo\":\"stance\"","\"conditionAppliesTo\":\""+replacement+"\""));
            assertThatThrownBy(()->CommentActionsResearch.validate(bad,input,true,true)).isInstanceOf(ReaderValidationFailure.class);
        }
        var noStance=m.readTree(output.toString().replace("\"support\"","\"unspecified\""));
        assertThatThrownBy(()->CommentActionsResearch.validate(noStance,input,true,true)).isInstanceOf(ReaderValidationFailure.class);
    }
}
