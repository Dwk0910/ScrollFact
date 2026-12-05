package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class CommentExplanationResearchTest {
    @Test void preservesCommentIdentityWithoutTurningBodyIntoAnotherComment()throws Exception {
        var m=new ObjectMapper();var input=new EvaluationInput(new DocumentInfo("https://example.org","토론"),List.of(new Passage("section-1","#body","본문"),new Passage("comment-1","#a","원문")),List.of());
        var schema=CommentExplanationResearch.schema(input,m);
        assertThat(schema.at("/properties/commentExplanations/properties").size()).isEqualTo(1);
        var output=m.readTree("{\"commentExplanations\":{\"comment-1\":\"작성자의 해설이에요.\"}}");var before=output.deepCopy();
        assertThat(CommentExplanationResearch.validate(output,input).path("comment-1").asText()).isEqualTo("작성자의 해설이에요.");
        assertThat(output).isEqualTo(before);
        for(String bad:List.of("{\"commentExplanations\":{}}","{\"commentExplanations\":{\"section-1\":\"해설\"}}","{\"commentExplanations\":{\"comment-1\":\" \"}}","{\"commentExplanations\":{\"comment-1\":\"해설\"},\"reason\":\"추가\"}"))
            assertThatThrownBy(()->CommentExplanationResearch.validate(m.readTree(bad),input)).isInstanceOf(IllegalArgumentException.class);
    }
}
