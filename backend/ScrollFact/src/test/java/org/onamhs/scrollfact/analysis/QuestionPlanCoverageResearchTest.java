package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class QuestionPlanCoverageResearchTest {
    final ObjectMapper m=new ObjectMapper();
    JsonNode input()throws Exception{return m.readTree("""
      {"passages":[{"id":"p1","text":"제목"},{"id":"p2","text":"조건이 있어요."}]}
      """);}
    JsonNode out()throws Exception{return m.readTree("""
      {"questions":[{"id":"q1","text":"어떤 조건?","sourceAnswer":"조건이 있어요.","sourceIds":["p2"]}],"coverage":{"p1":{"questionIds":[],"reason":"제목이며 별도 질문 없음"},"p2":{"questionIds":["q1"],"reason":"조건 질문"}}}
      """);}
    @Test void recordsUnquestionedSourceWithoutCertifyingCompleteness()throws Exception{
        var raw=out();var plan=QuestionPlanCoverageResearch.plan(raw,input(),m);
        assertThat(plan.has("coverage")).isFalse();assertThat(raw.at("/coverage/p1/questionIds")).isEmpty();
        assertThat(ReadingQuestionReferences.restore(plan,input(),true,m).path("questions")).hasSize(1);
    }
    @Test void rejectsMissingSourcesUnknownQuestionsAndBorrowedSources()throws Exception{
        var missing=out();((ObjectNode)missing.path("coverage")).remove("p1");
        assertThatThrownBy(()->QuestionPlanCoverageResearch.plan(missing,input(),m)).isInstanceOf(ReaderValidationFailure.class);
        for(var id:new String[]{"unknown","q1"}){var raw=out();((ArrayNode)raw.at("/coverage/p1/questionIds")).add(id);assertThatThrownBy(()->QuestionPlanCoverageResearch.plan(raw,input(),m)).isInstanceOf(ReaderValidationFailure.class);}
    }
    @Test void cannotHideReferencedSourceOrDuplicateQuestionLinks()throws Exception{
        var missing=out();((ArrayNode)missing.at("/coverage/p2/questionIds")).removeAll();
        assertThatThrownBy(()->QuestionPlanCoverageResearch.plan(missing,input(),m)).isInstanceOf(ReaderValidationFailure.class);
        var duplicate=out();((ArrayNode)duplicate.at("/coverage/p2/questionIds")).add("q1");
        assertThatThrownBy(()->QuestionPlanCoverageResearch.plan(duplicate,input(),m)).isInstanceOf(ReaderValidationFailure.class);
    }
}
