package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class SourceFidelityResearchTest {
    @Test void koreanSentenceBeforeInlineListHasSeparateLosslessReviewSpan() {
        var m=new ObjectMapper();String text="방법은 다음과 같아요. - 앱 열기 - 3.5 버전 선택하기 원래 기대되는 동작은 오류 안내예요.";
        var input=m.valueToTree(java.util.Map.of("passages",java.util.List.of(java.util.Map.of("id","s1","text","앱을 연다.")),
            "candidates",java.util.List.of(java.util.Map.of("id","c1","text",text,"sourceIds",java.util.List.of("s1")))));
        var parts=SourceFidelityResearch.sentenceInput(input,m).path("candidates");
        assertThat(parts.size()).isEqualTo(2);
        assertThat(parts.get(0).path("text").asText()).isEqualTo("방법은 다음과 같아요.");
        assertThat(parts.get(1).path("text").asText()).contains("3.5", "기대되는 동작");
        assertThat(parts.get(0).path("text").asText()+parts.get(1).path("text").asText()).isEqualTo(text);
        assertThat(parts.get(1).path("sourceIds")).isEqualTo(input.at("/candidates/0/sourceIds"));
    }
    @Test void sourceMetadataSurvivesSentenceProjectionWithoutLeakingOtherAnnotations() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"s1","text":"A: 접수를 막자. 나는 반대한다."},{"id":"s2","text":"미사용"}],
         "sourceAuthors":{"s1":"B","s2":"PRIVATE"},
         "context":{"expected":"SECRET","quotations":[{"sourceId":"s1","text":"접수를 막자.","expected":"SECRET"},
           {"sourceId":"s2","text":"미사용"}]},
         "candidates":[{"id":"c","text":"B는 반대해요. 이유는 밝히지 않았어요.","sourceIds":["s1"]}]}
        """);
        var before=input.deepCopy();var clean=SourceFidelityResearch.input(input,m);
        assertThat(clean.toString()).doesNotContain("PRIVATE","SECRET","s2");
        assertThat(clean.at("/sourceAuthors/s1").asText()).isEqualTo("B");
        assertThat(clean.at("/context/quotations/0/text").asText()).isEqualTo("접수를 막자.");
        assertThat(SourceFidelityResearch.input(clean,m)).isEqualTo(clean);
        var split=SourceFidelityResearch.sentenceInput(input,m);
        var projected=SourceFidelityResearch.input(split,m);
        assertThat(projected.path("sourceAuthors")).isEqualTo(clean.path("sourceAuthors"));
        assertThat(projected.path("context")).isEqualTo(clean.path("context"));
        assertThat(input).isEqualTo(before);
        ((com.fasterxml.jackson.databind.node.ObjectNode)input.at("/context/quotations/0")).put("text","존재하지 않는 인용");
        assertThatThrownBy(()->SourceFidelityResearch.input(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void duplicateCandidateReportsPositionWithoutLeakingItsText() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("{\"candidates\":[{\"id\":\"a\"},{\"id\":\"b\"}]}");
        var output=m.readTree("""
        {"assessments":[{"candidateId":"a","verdict":"consistent","reason":"개인 내용"},
        {"candidateId":"a","verdict":"consistent","reason":"개인 내용"}]}
        """);
        assertThatThrownBy(()->SourceFidelityResearch.validate(output,input))
            .isInstanceOfSatisfying(ReaderValidationFailure.class,e->{
                assertThat(e.location).isEqualTo("/assessments/1/candidateId");
                assertThat(e.getMessage()).doesNotContain("개인 내용");
            });
    }
    @Test void sentenceReviewPreservesEveryCharacterAndTheOwnedSources() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"s1","text":"자료 원문"}],
        "candidates":[{"id":"p1","text":"가능성이 있어요. 아직 확인되지 않았어요.\\n다음 계획은 3.5개월 뒤예요.  ","sourceIds":["s1"]}]}
        """);
        var split=SourceFidelityResearch.sentenceInput(input,m);var restored=new StringBuilder();
        assertThat(split.path("candidates").size()).isGreaterThan(1);
        for(var part:split.path("candidates")) {
            restored.append(part.path("text").asText());
            assertThat(part.path("sourceIds")).isEqualTo(input.at("/candidates/0/sourceIds"));
            assertThat(part.path("id").asText()).startsWith("p1/s");
        }
        assertThat(restored.toString()).isEqualTo(input.at("/candidates/0/text").asText());
        assertThat(input.path("candidates").size()).isEqualTo(1);
    }
    @Test void reviewerReceivesOnlyOwnedSourcesAndDraftTextWithoutExpectedVerdicts() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"expected":"meaning_changed","reviewCriteria":"관리 대상 오류",
         "passages":[{"id":"s1","text":"A는 B를 관리한다.","expected":"정답"},{"id":"unused","text":"관련 없는 다른 해설"}],
         "candidates":[{"id":"a","text":"A가 B를 관리해요.","sourceIds":["s1"],"verdict":"consistent"}]}
        """);
        var clean=SourceFidelityResearch.input(input,m);
        assertThat(clean.toString()).doesNotContain("expected","reviewCriteria","verdict","unused","정답","다른 해설");
        assertThat(clean.path("passages").size()).isEqualTo(1);
        assertThat(clean.at("/candidates/0/sourceIds/0").asText()).isEqualTo("s1");
        ((com.fasterxml.jackson.databind.node.ArrayNode)input.at("/candidates/0/sourceIds")).add("missing");
        assertThatThrownBy(()->SourceFidelityResearch.input(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void requiresEveryCandidateExactlyOnceWithoutTreatingTheVerdictAsExternalVerification() throws Exception {
        var mapper=new ObjectMapper();var input=mapper.readTree("{\"candidates\":[{\"id\":\"a\"},{\"id\":\"b\"}]}");
        String a="{\"candidateId\":\"a\",\"verdict\":\"consistent\",\"reason\":\"원문의 가능성 표현을 유지함\"}";
        String b="{\"candidateId\":\"b\",\"verdict\":\"needs_review\",\"reason\":\"관계가 모호함\"}";
        assertThat(SourceFidelityResearch.validate(mapper.readTree("{\"assessments\":["+a+","+b+"]}"),input)).hasSize(2);
        for(String rows:new String[]{a,a+","+a,a+","+b.replace("needs_review","supported"),a+","+b.replace("\"b\"","\"unknown\"")})
            assertThatThrownBy(()->SourceFidelityResearch.validate(mapper.readTree("{\"assessments\":["+rows+"]}"),input)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void quotedEvidenceMustBelongToBothOriginalTextsAndOwnedSources() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"s1","text":"비가 오면 실내로 옮겨도 된다."},{"id":"s2","text":"개인 자료"}],
        "candidates":[{"id":"c1","text":"비가 올 때만 실내로 옮겨도 된다.","sourceIds":["s1"]}]}
        """);
        var output=m.readTree("""
        {"assessments":[{"candidateId":"c1","verdict":"meaning_changed","reason":"필요조건 추가",
        "evidence":[{"sourceId":"s1","sourceQuote":"비가 오면","candidateQuote":"비가 올 때만"}]}]}
        """);
        var before=output.deepCopy();assertThat(SourceFidelityResearch.validate(output,input,true)).hasSize(1);
        assertThat(output).isEqualTo(before);
        for(String field:new String[]{"sourceQuote","candidateQuote","sourceId"}) {
            var changed=output.deepCopy();
            ((com.fasterxml.jackson.databind.node.ObjectNode)changed.at("/assessments/0/evidence/0")).put(field,field.equals("sourceId")?"s2":"개인 자료");
            assertThatThrownBy(()->SourceFidelityResearch.validate(changed,input,true))
                .isInstanceOfSatisfying(ReaderValidationFailure.class,e->{assertThat(e.getMessage()).doesNotContain("개인 자료");assertThat(e.location).startsWith("/assessments/0/evidence/0/");});
        }
        ((com.fasterxml.jackson.databind.node.ArrayNode)output.at("/assessments/0/evidence")).removeAll();
        assertThatThrownBy(()->SourceFidelityResearch.validate(output,input,true)).isInstanceOf(ReaderValidationFailure.class);
        assertThat(SourceFidelityResearch.validate(output,input,false)).hasSize(1);
    }
}
