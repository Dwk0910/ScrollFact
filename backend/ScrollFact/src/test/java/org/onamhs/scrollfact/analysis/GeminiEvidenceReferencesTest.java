package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class GeminiEvidenceReferencesTest {
    @Test void externalSegmentsPreserveTextAndRestoreExactQuoteAndUrl() throws Exception {
        var m=new ObjectMapper();String text="첫 문장입니다.\n두 번째 문장엔 **표현**이 있어요. 😀";
        var input=new EvaluationInput(new DocumentInfo("https://example.org/article","제목"),List.of(new Passage("section-1","p","원문")),List.of(new SourceDocument("https://example.org/report","자료 제목","발행자",text,null)));
        var refs=new GeminiEvidenceReferences(input);
        var data=m.valueToTree(refs.data());var joined=new StringBuilder();data.get(0).path("segments").forEach(s->joined.append(s.path("text").asText()));assertThat(joined.toString()).isEqualTo(text);
        assertThat(data.get(0).path("title").asText()).isEqualTo("자료 제목");
        var result=m.readTree("{\"blocks\":[{\"checks\":[{\"evidence\":[{\"sourceRef\":\"source-1:all\"}]}]}]}");
        refs.restore(result);assertThat(result.at("/blocks/0/checks/0/evidence/0/quote").asText()).isEqualTo(text);
        assertThat(result.at("/blocks/0/checks/0/evidence/0/url").asText()).isEqualTo("https://example.org/report");
        var schema=refs.schema(new GeminiQuoteReferences(input).schema(m,input),m);
        assertThat(schema.at("/properties/blocks/items/properties/checks/items/properties/evidence/items/properties/sourceRef/enum").toString()).contains("source-1:all");
    }
    @Test void rejectsInventedReferenceWithoutEchoingItAndNoSourceCannotInventEvidence() throws Exception {
        var m=new ObjectMapper();var input=new EvaluationInput(new DocumentInfo("https://example.org","제목"),List.of(),List.of());var refs=new GeminiEvidenceReferences(input);
        var output=m.readTree("{\"blocks\":[{\"checks\":[{\"evidence\":[{\"sourceRef\":\"private-text\"}]}]}]}");
        assertThatThrownBy(()->refs.restore(output)).isInstanceOf(ReaderValidationFailure.class).hasMessageContaining("UNKNOWN_SOURCE_REF").hasMessageNotContaining("private-text");
        var schema=refs.schema(new GeminiQuoteReferences(input).schema(m,input),m);
        assertThat(schema.at("/properties/blocks/items/properties/checks/items/properties/evidence/maxItems").asInt()).isZero();
    }
}
