package org.onamhs.scrollfact.analysis;
import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class SemanticGroupResearchTest {
    @Test void separatesSemanticOrderFromOriginalOwnershipWithoutDroppingOrDuplicatingSources() throws Exception {
        var mapper=new ObjectMapper();
        var input=new EvaluationInput(new DocumentInfo("https://example.com","계획"),List.of(
            new Passage("s1","#p1","내년 계획을 예고했다."),new Passage("s2","#p2","현재 이용자는 10명이다."),new Passage("s3","#p3","계획은 예산 승인이 필요하다."),new Passage("comment-1","#c1","좋아요.")),List.of());
        var output=mapper.readTree("""
        {"readingUnits":[{"sourceIds":["s1","s3"],"title":"조건부 계획","paragraphs":[{"sourceIds":["s3","s1"],"text":"예산 승인 후 내년 시행할 계획이에요."}]},{"sourceIds":["s2"],"title":"현재 현황","paragraphs":[{"sourceIds":["s2"],"text":"현재 이용자는 10명이에요."}]}]}
        """);
        var units=SemanticGroupResearch.validate(output,input,mapper);
        assertThat(units.get(0).sourceIds()).containsExactly("s1","s3");
        assertThat(units.get(0).paragraphs().get(0).sourceIds()).containsExactly("s1","s3");
        assertThat(input.passages().get(2).selector()).isEqualTo("#p3");
        var omitted=output.deepCopy();((ArrayNode)omitted.path("readingUnits")).remove(1);
        assertThatThrownBy(()->SemanticGroupResearch.validate(omitted,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
        var duplicate=output.deepCopy();((ArrayNode)duplicate.path("readingUnits")).add(output.path("readingUnits").get(0));
        assertThatThrownBy(()->SemanticGroupResearch.validate(duplicate,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
        var comment=output.deepCopy();((ArrayNode)comment.at("/readingUnits/0/sourceIds")).add("comment-1");
        assertThatThrownBy(()->SemanticGroupResearch.validate(comment,input,mapper)).isInstanceOf(ReaderValidationFailure.class);
    }
}
