package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class PositionPairReferencesTest {
    private final ObjectMapper m=new ObjectMapper();
    private ObjectNode input() {
        var input=m.createObjectNode();var pair=input.putArray("pairs").addObject().put("id","p").put("expected","secret");
        for(String side:new String[]{"left","right"})pair.putObject(side).put("id",side).put("target","").put("stance","").put("reason","").put("qualification","").put("quote","첫 줄\r\n\n  둘째 줄\n끝");
        return input;
    }
    private ObjectNode output() {
        var out=m.createObjectNode();var row=out.putArray("decisions").addObject().put("pairId","p").put("decision","merge").put("reason","동일").put("commonPosition","동일");
        for(String side:new String[]{"left","right"})row.put(side+"StartRef","p/"+side+"/1").put(side+"EndRef","p/"+side+"/3");
        return out;
    }
    @Test void restoresExactWhitespaceAndOmitsExpectedAnswer() {
        var in=input();var clean=PositionPairReferences.input(in,m);
        assertThat(clean.toString()).doesNotContain("secret","expected","\"quote\"");
        assertThat(clean.at("/pairs/0/left/sourceSpans")).hasSize(3);
        var restored=PositionPairReferences.restore(output(),in,m);
        assertThat(restored.get(0).path("leftQuote").asText()).isEqualTo(in.at("/pairs/0/left/quote").asText());
        assertThat(restored.get(0).path("rightQuote").asText()).isEqualTo(in.at("/pairs/0/right/quote").asText());
    }
    @Test void rejectsCrossSideAndReversedReferences() {
        var wrong=output();((ObjectNode)wrong.at("/decisions/0")).put("leftStartRef","p/right/1");
        assertThatThrownBy(()->PositionPairReferences.restore(wrong,input(),m)).isInstanceOf(ReaderValidationFailure.class);
        var reversed=output();((ObjectNode)reversed.at("/decisions/0")).put("leftStartRef","p/left/3").put("leftEndRef","p/left/1");
        assertThatThrownBy(()->PositionPairReferences.restore(reversed,input(),m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void keepsSourceQuotationMarkersButRefusesUnanchoredMarkers() {
        var in=input();((ObjectNode)in.at("/pairs/0/left")).put("authorId","platform-user").putArray("quotedTexts").add("둘째 줄");
        assertThat(PositionPairReferences.input(in,m).at("/pairs/0/left/authorId").asText()).isEqualTo("platform-user");
        assertThat(PositionPairReferences.input(in,m).at("/pairs/0/left/quotedTexts/0").asText()).isEqualTo("둘째 줄");
        ((ArrayNode)in.at("/pairs/0/left/quotedTexts")).add("본문에 없는 인용");
        assertThatThrownBy(()->PositionPairReferences.input(in,m)).isInstanceOf(ReaderValidationFailure.class);
    }

}
