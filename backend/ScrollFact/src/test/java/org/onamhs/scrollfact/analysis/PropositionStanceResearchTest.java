package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class PropositionStanceResearchTest {
    @Test void preservesNestedNonAssertionAndRejectsInventedQuoteOrFlattenedShape() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"expected":"not_asserting","passages":[{"id":"comment-1","text":"의무화하자는 뜻은 아니다.","hidden":"정답"}]}
        """);
        var clean=PropositionStanceResearch.input(input,m);assertThat(clean.toString()).doesNotContain("expected","hidden","정답");
        var output=m.readTree("""
        {"statements":[{"sourceId":"comment-1","sourceQuote":"의무화하자는 뜻은 아니다.","speaker":"작성자","attitude":"not_asserting","proposition":{"actor":"","action":"기록","modality":"required"},"conditions":[]}]}
        """);
        assertThat(PropositionStanceResearch.validate(output,input)).isEqualTo(output);
        for(var bad:new String[]{output.toString().replace("의무화하자는 뜻은 아니다.","의무화에 반대한다."),output.toString().replace("not_asserting","not_required"),output.toString().replace("required","opposes")})
            assertThatThrownBy(()->PropositionStanceResearch.validate(m.readTree(bad),input)).isInstanceOf(ReaderValidationFailure.class);
        ((com.fasterxml.jackson.databind.node.ObjectNode)output.at("/statements/0")).put("modality","required");
        assertThatThrownBy(()->PropositionStanceResearch.validate(output,input)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void sourceMetadataIsScopedToOriginalTextWithoutLeakingAnalysis() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"p1","text":"인용: 공개하자. 나는 반대한다."}],"sourceAuthors":{"p1":"writer","unrelated":"hidden"},"context":{"quotations":[{"sourceId":"p1","text":"공개하자."},{"sourceId":"other","text":"숨김"}],"analysis":"정답"}}
        """);
        var clean=PropositionStanceResearch.input(input,m);
        assertThat(clean.at("/passages/0/author").asText()).isEqualTo("writer");
        assertThat(clean.at("/passages/0/quotedTexts/0").asText()).isEqualTo("공개하자.");
        assertThat(clean.toString()).doesNotContain("hidden","숨김","정답","analysis");
        ((com.fasterxml.jackson.databind.node.ObjectNode)input.at("/context/quotations/0")).put("text","존재하지 않는 인용");
        assertThatThrownBy(()->PropositionStanceResearch.input(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
}
