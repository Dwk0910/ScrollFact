package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextReadingResearchTest {
    @Test void combinedContractKeepsNarrativeBodyAndCommentScopeSeparate() throws Exception {
        var mapper=new ObjectMapper();
        var input=new EvaluationInput(new DocumentInfo("https://example.org/post","안내"),List.of(
            new Passage("section-1","p1","내년부터 시행할 계획이다."),new Passage("section-2","p2","예산 승인 시에만 가능하다."),
            new Passage("comment-1","c1","시행 시기를 알려 주세요.")),List.of());
        var output=mapper.readTree("""
            {"readingUnits":[{"endSourceId":"section-2","title":"시행 계획과 조건","paragraphs":[{"sourceIds":["section-1","section-2"],"text":"예산이 승인되면 내년부터 시행할 계획이에요."}]}],
            "blocks":[{"id":"section-1","checks":[{"quoteRef":"all","status":"needs_verification","reason":"외부 확인 전이에요.","evidence":[]}]},{"id":"section-2","checks":[]},{"id":"comment-1","checks":[]}],
            "perspectives":[{"label":"시행 시기 확인 요청","entries":[{"blockId":"comment-1","quoteRef":"all","reason":"이유가 명시되지 않았습니다."}]}]}
            """);
        var result=ContextReadingResearch.validate(output,input,mapper);
        assertThat(result.readingUnits()).hasSize(1);
        assertThat(result.readingUnits().get(0).sourceIds()).containsExactly("section-1","section-2");
        assertThat(result.sourceJudgments().get(0).checks().get(0).quote()).isEqualTo(input.passages().get(0).text());
        assertThat(output.at("/blocks/0/checks/0/quoteRef").asText()).isEqualTo("all");
        assertThat(mapper.valueToTree(result).at("/sourceJudgments/0").has("summary")).isFalse();
        ((ObjectNode)output.at("/perspectives/0/entries/0")).put("blockId","section-1");
        assertThatThrownBy(()->ContextReadingResearch.validate(output,input,mapper)).isInstanceOf(ReaderValidationFailure.class).hasMessageContaining("PERSPECTIVE_SCOPE");
    }
    @Test void discoursePlanningFieldsDoNotReplaceNarrativeValidation() throws Exception {
        var mapper=new ObjectMapper();var passages=List.of(new Passage("s1","p","원문"));
        var output=mapper.readTree("[{\"endSourceId\":\"s1\",\"readerQuestion\":\"무엇인가?\",\"connection\":\"도입\",\"title\":\"제목\",\"paragraphs\":[{\"sourceIds\":[\"s1\"],\"text\":\"해설\"}]}]");
        assertThat(JointNarrativeResearch.validate(JointNarrativeResearch.removeDiscourse(output),passages)).hasSize(1);
        assertThat(output.get(0).has("readerQuestion")).isTrue();
        ((ObjectNode)output.get(0)).put("readerQuestion","");
        assertThatThrownBy(()->JointNarrativeResearch.removeDiscourse(output)).isInstanceOf(ReaderValidationFailure.class);
    }
}
