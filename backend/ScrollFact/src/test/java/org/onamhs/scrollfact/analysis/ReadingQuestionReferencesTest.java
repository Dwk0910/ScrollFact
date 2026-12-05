package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class ReadingQuestionReferencesTest {
    @Test void sourceOnlyGroqPlanDoesNotTransmitKnownDraftErrorsOrAnswers()throws Exception {
        var input=input();
        ((ObjectNode)input).put("draft","PRIVATE_DRAFT").put("expected","PRIVATE_ANSWER");
        ((ObjectNode)input.at("/questions/0")).put("sourceAnswer","PRIVATE_ANSWER");
        var clean=ReadingQuestionResearch.sourceOnlyPlanInput(input,m);
        assertThat(clean.toString()).doesNotContain("PRIVATE_","questions","draft","expected");
        var request=m.createObjectNode();
        request.putArray("contents").addObject().putArray("parts").addObject().put("text",clean.toString());
        request.putObject("generationConfig").set("responseJsonSchema",ReadingQuestionReferences.schema(true,input,m));
        GroqResearchReplay.validateCaptured("qa-plan-refs",input,request,java.util.List.of(),m);
        var output=m.readTree("{\"questions\":[{\"id\":\"q1\",\"text\":\"조건은?\",\"sourceAnswer\":\"별도 검토 필요\",\"sourceIds\":[\"p\"]}]}");
        var result=GroqResearchReplay.validateOutput("qa-plan-refs",output,input,java.util.List.of(),m);
        assertThat(result.at("/0/excerpts/0/quote").asText()).isEqualTo(input.at("/passages/0/text").asText());
        ((ObjectNode)request.at("/contents/0/parts/0")).put("text",input.toString());
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("qa-plan-refs",input,request,java.util.List.of(),m))
            .isInstanceOf(IllegalArgumentException.class);
    }
    @Test void groqReferenceReplayPreservesScopeAndExactPunctuation()throws Exception {
        var input=input();
        ((ObjectNode)input.at("/questions/0")).putArray("blockIds").add("p");
        ((ArrayNode)input.path("passages")).addObject().put("id","other").put("text","다른 문단");
        var request=m.createObjectNode();
        request.putArray("contents").addObject().putArray("parts").addObject()
            .put("text",ReadingQuestionResearch.probeInput(input,m).toString());
        request.putObject("generationConfig").set("responseJsonSchema",ReadingQuestionReferences.schema(false,input,m));
        GroqResearchReplay.validateCaptured("qa-probe-refs",input,request,java.util.List.of(),m);
        var output=m.readTree("{\"answers\":[{\"questionId\":\"q\",\"status\":\"answered\",\"answer\":\"조건에 따라\",\"sourceIds\":[\"p\"]}]}");
        var result=GroqResearchReplay.validateOutput("qa-probe-refs",output,input,java.util.List.of(),m);
        assertThat(result.at("/0/excerpts/0/quote").asText()).isEqualTo("조건\n원문 **강조**");
        ((ArrayNode)output.at("/answers/0/sourceIds")).set(0,m.getNodeFactory().textNode("other"));
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("qa-probe-refs",output,input,java.util.List.of(),m))
            .isInstanceOf(ReaderValidationFailure.class);
    }
    private final ObjectMapper m=new ObjectMapper();
    private JsonNode input()throws Exception{return m.readTree("{\"passages\":[{\"id\":\"p\",\"text\":\"조건\\n원문 **강조**\"}],\"questions\":[{\"id\":\"q\",\"text\":\"언제?\"}]}");}
    @Test void restoresExactTextWithoutMutatingResponseOrCertifyingMeaning()throws Exception {
        var input=input();var out=m.readTree("{\"answers\":[{\"questionId\":\"q\",\"status\":\"answered\",\"answer\":\"의미는 별도로 검토해야 함\",\"sourceIds\":[\"p\"]}]}");
        var restored=ReadingQuestionReferences.restore(out,input,false,m);
        assertThat(restored.at("/answers/0/excerpts/0/quote").asText()).isEqualTo(input.at("/passages/0/text").asText());
        assertThat(out.at("/answers/0").has("excerpts")).isFalse();
        assertThat(ReadingQuestionResearch.validate(restored,input).size()).isEqualTo(1);
    }
    @Test void rejectsInventedDuplicateOrAdditionalReferences()throws Exception {
        for(String ids:new String[]{"[\"unknown\"]","[\"p\",\"p\"]","[]"}) {
            var out=m.readTree("{\"questions\":[{\"id\":\"q\",\"text\":\"언제?\",\"sourceAnswer\":\"조건에 따라\",\"sourceIds\":"+ids+"}]}");
            assertThatThrownBy(()->ReadingQuestionReferences.restore(out,input(),true,m)).isInstanceOf(ReaderValidationFailure.class);
        }
        var out=m.readTree("{\"questions\":[{\"id\":\"q\",\"text\":\"언제?\",\"sourceAnswer\":\"조건에 따라\",\"sourceIds\":[\"p\"],\"quote\":\"발명한 원문\"}]}");
        assertThatThrownBy(()->ReadingQuestionReferences.restore(out,input(),true,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void permitsAbstentionWithoutEvidenceButRequiresEvidenceForAnswers()throws Exception {
        var out=m.readTree("{\"answers\":[{\"questionId\":\"q\",\"status\":\"not_stated\",\"answer\":\"기재되지 않음\",\"sourceIds\":[]}]}");
        ReadingQuestionReferences.restore(out,input(),false,m);
        ((ObjectNode)out.at("/answers/0")).put("status","answered");
        assertThatThrownBy(()->ReadingQuestionReferences.restore(out,input(),false,m)).isInstanceOf(ReaderValidationFailure.class);
        assertThat(ReadingQuestionReferences.schema(true,input(),m).toString()).contains("sourceIds").doesNotContain("excerpts");
    }
}
