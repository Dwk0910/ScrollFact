package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
class ReadingQuestionResearchTest {
    @Test void scopedQuestionRejectsAnotherBlocksOtherwiseExactQuote() throws Exception {
        var m=new ObjectMapper();
        var input=m.readTree("""
            {"passages":[{"id":"p1","text":"한도는 5회다."},{"id":"p2","text":"하루 한도다."}],
             "questions":[{"id":"q","text":"기간 단위는?","blockIds":["p1"]}]}
            """);
        assertThat(ReadingQuestionResearch.probeInput(input,m).at("/questions/0/blockIds/0").asText()).isEqualTo("p1");
        var output=m.readTree("""
            {"answers":[{"questionId":"q","status":"answered","answer":"하루",
             "excerpts":[{"blockId":"p2","quote":"하루 한도다."}]}]}
            """);
        assertThatThrownBy(()->ReadingQuestionResearch.validate(output,input))
            .isInstanceOfSatisfying(ReaderValidationFailure.class,e->assertThat(e.location).isEqualTo("/answers/0/excerpts/0/blockId"));
        ((com.fasterxml.jackson.databind.node.ObjectNode)input.at("/questions/0")).remove("blockIds");
        assertThat(ReadingQuestionResearch.validate(output,input).size()).isEqualTo(1);
    }
    @Test void questionScopeRejectsEmptyDuplicateOrForeignIds() throws Exception {
        var m=new ObjectMapper();
        for(String ids:java.util.List.of("[]","[\"p\",\"p\"]","[\"foreign\"]")) {
            var input=m.readTree("{\"passages\":[{\"id\":\"p\",\"text\":\"본문\"}],\"questions\":[{\"id\":\"q\",\"text\":\"질문\",\"blockIds\":"+ids+"}]}");
            assertThatThrownBy(()->ReadingQuestionResearch.probeInput(input,m)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
    @Test void missingAnswersStillRequireAnExplanationInSchemaAndValidator() throws Exception {
        var m = new ObjectMapper();
        var input = m.readTree("""
            {"questions":[{"id":"q"}],"passages":[{"id":"p","text":"대출은 420건이다."}]}
            """);
        var schema = m.valueToTree(ReadingQuestionResearch.schema(input));
        assertThat(schema.at("/properties/answers/items/properties/answer/minLength").asInt()).isEqualTo(1);
        for (String value : java.util.List.of("", "   ")) {
            var output = m.createObjectNode();
            var row = output.putArray("answers").addObject().put("questionId", "q")
                .put("status", "not_stated").put("answer", value);
            row.putArray("excerpts");
            assertThatThrownBy(() -> ReadingQuestionResearch.validate(output, input))
                .isInstanceOf(ReaderValidationFailure.class);
            row.put("answer", "집계 기간은 명시되지 않았어요.");
            assertThat(ReadingQuestionResearch.validate(output, input).size()).isEqualTo(1);
        }
    }
    @Test void independentAnsweringKeepsSpeakerContextButNotSourceAnswers() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"p1","text":"A: 開示しよう。私は反対です。","expected":"SECRET"}],
         "sourceAuthors":{"p1":"B","foreign":"PRIVATE"},
         "context":{"quotations":[{"sourceId":"p1","text":"開示しよう。","answer":"SECRET"}]},
         "questions":[{"id":"q","text":"작성자는 어떤 입장인가?","sourceAnswer":"SECRET","excerpts":[{"quote":"SECRET"}]}],
         "draft":"SECRET"}
        """);
        var original=input.deepCopy();var clean=ReadingQuestionResearch.probeInput(input,m);
        assertThat(clean.toString()).doesNotContain("SECRET","PRIVATE","sourceAnswer","excerpts","draft");
        assertThat(clean.at("/passages/0/author").asText()).isEqualTo("B");
        assertThat(clean.at("/passages/0/quotedTexts/0").asText()).isEqualTo("開示しよう。");
        assertThat(clean.at("/questions/0/text").asText()).isEqualTo("작성자는 어떤 입장인가?");
        assertThat(input).isEqualTo(original);
        ((com.fasterxml.jackson.databind.node.ObjectNode)input.at("/context/quotations/0")).put("text","없는 구절");
        assertThatThrownBy(()->ReadingQuestionResearch.probeInput(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void initialPlanningExcludesDraftAnswersAndRejectsFollowupMode() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"p1","text":"A: 예약하자. 나는 반대한다.","expected":"SECRET"}],
         "sourceAuthors":{"p1":"B","unused":"PRIVATE"},
         "context":{"quotations":[{"sourceId":"p1","text":"예약하자."}],"expected":"SECRET"},
         "draft":"SECRET","questions":[{"sourceAnswer":"SECRET"}],"expected":"SECRET"}
        """);
        var before=input.deepCopy();var clean=ReadingQuestionResearch.sourceOnlyPlanInput(input,m);
        assertThat(clean.toString()).doesNotContain("SECRET","PRIVATE","draft","questions","expected");
        assertThat(clean.at("/passages/0/author").asText()).isEqualTo("B");
        assertThat(clean.at("/passages/0/quotedTexts/0").asText()).isEqualTo("예약하자.");
        assertThat(input).isEqualTo(before);
        ((com.fasterxml.jackson.databind.node.ObjectNode)input).putArray("previousQuestions");
        assertThatThrownBy(()->ReadingQuestionResearch.sourceOnlyPlanInput(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void requiresEveryQuestionAndVerbatimEvidenceButDoesNotClaimEntailment() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("{\"questions\":[{\"id\":\"q1\"}],\"passages\":[{\"id\":\"s1\",\"text\":\"다음 날인 3일부터\"}]}");
        var output=m.readTree("{\"answers\":[{\"questionId\":\"q1\",\"status\":\"answered\",\"answer\":\"다음 날\",\"excerpts\":[{\"blockId\":\"s1\",\"quote\":\"다음 날\"}]}]}");
        assertThat(ReadingQuestionResearch.validate(output,input).size()).isEqualTo(1);
        var altered=output.deepCopy();
        ((com.fasterxml.jackson.databind.node.ObjectNode)altered.path("answers").get(0).path("excerpts").get(0)).put("quote","당일");
        assertThatThrownBy(()->ReadingQuestionResearch.validate(altered,input)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void quoteFailuresIdentifyStructuralPositionWithoutLoggingContent() throws Exception {
        var m=new ObjectMapper();
        var input=m.readTree("""
        {"questions":[{"id":"q1"}],"passages":[{"id":"s1","text":"**민수**는 의무 가입에 반대했어요."}]}
        """);
        var output=m.readTree("""
        {"answers":[{"questionId":"q1","status":"answered","answer":"반대",
        "excerpts":[{"blockId":"s1","quote":"민수는 의무 가입에 반대했어요."}]}]}
        """);
        assertThatThrownBy(()->ReadingQuestionResearch.validate(output,input))
            .isInstanceOfSatisfying(ReaderValidationFailure.class,e->{
                assertThat(e.reason).isEqualTo("QUOTE_MISMATCH");
                assertThat(e.location).isEqualTo("/answers/0/excerpts/0/quote");
                assertThat(e.getMessage()).doesNotContain("민수","의무 가입");
            });
        ((com.fasterxml.jackson.databind.node.ObjectNode)output.at("/answers/0/excerpts/0")).put("blockId","missing");
        assertThatThrownBy(()->ReadingQuestionResearch.validate(output,input))
            .isInstanceOfSatisfying(ReaderValidationFailure.class,e->{
                assertThat(e.reason).isEqualTo("UNKNOWN_BLOCK");
                assertThat(e.location).isEqualTo("/answers/0/excerpts/0/blockId");
            });
    }
    @Test void questionPlansRequireUniqueIdsAndExactOriginalExcerpts() throws Exception {
        var m=new ObjectMapper();
        var input=m.readTree("{\"passages\":[{\"id\":\"s1\",\"text\":\"시행 다음 날부터 가능\"}]}");
        var output=m.readTree("{\"questions\":[{\"id\":\"q1\",\"text\":\"언제?\",\"sourceAnswer\":\"다음 날\",\"excerpts\":[{\"blockId\":\"s1\",\"quote\":\"다음 날\"}]}]}");
        assertThat(ReadingQuestionResearch.validatePlan(output,input).size()).isEqualTo(1);
        ((com.fasterxml.jackson.databind.node.ArrayNode)output.path("questions")).add(output.path("questions").get(0).deepCopy());
        assertThatThrownBy(()->ReadingQuestionResearch.validatePlan(output,input)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void independentProbeCannotReceiveExpectedAnswersOrAnotherVersionOfTheText() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"s1","text":"해설에는 날짜가 없습니다.","original":"정답은 2일"}],
        "questions":[{"id":"q1","text":"집계 종료일은?","sourceAnswer":"2일","excerpts":[{"quote":"2일"}]}],
        "expected":{"q1":"2일"},"sourcePassages":[{"text":"2일"}],"reviewCriteria":["2일"]}
        """);
        var probe=ReadingQuestionResearch.probeInput(input,m);
        assertThat(probe.toString()).doesNotContain("2일","sourceAnswer","expected","original","reviewCriteria");
        assertThat(probe.path("passages").get(0).path("text").asText()).isEqualTo("해설에는 날짜가 없습니다.");
        assertThat(probe.path("questions").get(0).path("text").asText()).isEqualTo("집계 종료일은?");
        ((com.fasterxml.jackson.databind.node.ArrayNode)input.path("questions")).add(input.path("questions").get(0).deepCopy());
        assertThatThrownBy(()->ReadingQuestionResearch.probeInput(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
}
