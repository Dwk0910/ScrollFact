package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class ReadingQuestionFocusTest {
    final ObjectMapper m=new ObjectMapper();
    ObjectNode input(){return m.valueToTree(Map.of("passages",List.of(Map.of("id","p1","text","먼저 밝힌 의견"),Map.of("id","p2","text","앞선 의견의 조건")),"focusSourceIds",List.of("p2"),"sourceAuthors",Map.of("p1","A","p2","B"),"expectedAnswer","비공개 평가용"));}
    @Test void keepsAllSourceContextAndAuthorsWithoutLeakingAnswerKey(){
        var raw=input();var before=raw.deepCopy();var clean=ReadingQuestionResearch.sourceOnlyPlanInput(raw,m);
        assertThat(clean.path("passages")).hasSize(2);assertThat(clean.at("/passages/0/text").asText()).isEqualTo("먼저 밝힌 의견");
        assertThat(clean.at("/passages/1/author").asText()).isEqualTo("B");assertThat(clean.path("focusSourceIds")).isEqualTo(m.valueToTree(List.of("p2")));
        assertThat(clean.has("expectedAnswer")).isFalse();assertThat(raw).isEqualTo(before);
    }
    @Test void rejectsUnknownDuplicateEmptyOrNonArrayFocus(){
        for(JsonNode focus:List.of(m.valueToTree(List.of("bad")),m.valueToTree(List.of("p2","p2")),m.createArrayNode(),m.getNodeFactory().textNode("p2"))){
            var raw=input();raw.set("focusSourceIds",focus);assertThatThrownBy(()->ReadingQuestionResearch.sourceOnlyPlanInput(raw,m)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
    @Test void separatesTargetFromContextWithoutChangingOwnedSourceData(){
        var raw=input();raw.put("separateFocusContext",true);var before=raw.deepCopy();
        var clean=ReadingQuestionResearch.sourceOnlyPlanInput(raw,m);
        assertThat(clean.has("passages")).isFalse();assertThat(clean.has("expectedAnswer")).isFalse();
        assertThat(clean.path("targetPassages")).hasSize(1);assertThat(clean.path("contextPassages")).hasSize(1);
        assertThat(clean.at("/targetPassages/0/id").asText()).isEqualTo("p2");
        assertThat(clean.at("/targetPassages/0/text").asText()).isEqualTo("앞선 의견의 조건");
        assertThat(clean.at("/contextPassages/0/author").asText()).isEqualTo("A");assertThat(raw).isEqualTo(before);
        raw.remove("focusSourceIds");assertThatThrownBy(()->ReadingQuestionResearch.sourceOnlyPlanInput(raw,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void requiresFocusedEvidenceButAllowsSupportingContext(){
        var q=m.valueToTree(Map.of("id","q1","text","어떤 조건인가?","sourceAnswer","모델 해석","excerpts",List.of(Map.of("blockId","p1","quote","먼저 밝힌 의견"))));
        var output=m.createObjectNode();output.putArray("questions").add(q);
        assertThatThrownBy(()->ReadingQuestionResearch.validatePlan(output,input())).isInstanceOf(ReaderValidationFailure.class);
        ((ArrayNode)q.path("excerpts")).addObject().put("blockId","p2").put("quote","앞선 의견의 조건");
        assertThat(ReadingQuestionResearch.validatePlan(output,input())).hasSize(1);
        // Anchoring certifies scope membership, never the correctness of "모델 해석".
    }
    @Test void identifiesExactOutOfFocusQuestionWithoutLoggingItsText(){
        var output=m.createObjectNode();var questions=output.putArray("questions");
        for(int i=0;i<2;i++) {
            var q=questions.addObject().put("id","q"+i).put("text","민감한 질문").put("sourceAnswer","민감한 답");
            q.putArray("excerpts").addObject().put("blockId",i==0?"p2":"p1").put("quote",i==0?"앞선 의견의 조건":"먼저 밝힌 의견");
        }
        assertThatThrownBy(()->ReadingQuestionResearch.validatePlan(output,input())).satisfies(e->{
            var failure=(ReaderValidationFailure)e;
            assertThat(failure.reason).isEqualTo("QUESTION_OUTSIDE_FOCUS");assertThat(failure.location).isEqualTo("/questions/1");
            assertThat(failure.getMessage()).doesNotContain("민감한");
        });
    }
}
