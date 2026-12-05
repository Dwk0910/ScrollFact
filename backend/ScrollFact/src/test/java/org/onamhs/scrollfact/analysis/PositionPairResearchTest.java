package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class PositionPairResearchTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private JsonNode input() throws Exception {
        return mapper.readTree("""
        {"pairs":[{"id":"p1","expected":"secret-answer",
        "left":{"id":"a","target":"시간","stance":"연장","reason":"","qualification":"","quote":"22시까지 연장합시다."},
        "right":{"id":"b","target":"시간","stance":"연장","reason":"","qualification":"","quote":"밤 10시까지 문을 열어 주세요."}}],"notes":"secret-notes"}
        """);
    }
    private JsonNode output() throws Exception {
        return mapper.readTree("""
        {"decisions":[{"pairId":"p1","decision":"merge","reason":"같은 연장 시간","commonPosition":"22시까지 운영 연장","leftQuote":"22시까지 연장합시다.","rightQuote":"밤 10시까지 문을 열어 주세요."}]}
        """);
    }
    @Test void excludesAnswerAndRequiresCompleteUniquePairs() throws Exception {
        var in=input();assertThat(PositionPairResearch.input(in,mapper).toString()).doesNotContain("secret-answer","secret-notes","expected");
        assertThat(PositionPairResearch.validate(output(),in)).hasSize(1);
        var missing=output();((ArrayNode)missing.path("decisions")).removeAll();
        assertThatThrownBy(()->PositionPairResearch.validate(missing,in)).isInstanceOf(ReaderValidationFailure.class);
        var duplicate=output();((ArrayNode)duplicate.path("decisions")).add(duplicate.path("decisions").get(0).deepCopy());
        assertThatThrownBy(()->PositionPairResearch.validate(duplicate,in)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void requiresAnchoredQuotesAndCommonPositionOnlyForMerge() throws Exception {
        var in=input();var out=output();((ObjectNode)out.at("/decisions/0")).put("leftQuote","오전 10시까지");
        assertThatThrownBy(()->PositionPairResearch.validate(out,in)).isInstanceOf(ReaderValidationFailure.class);
        var noCommon=output();((ObjectNode)noCommon.at("/decisions/0")).put("commonPosition","");
        assertThatThrownBy(()->PositionPairResearch.validate(noCommon,in)).isInstanceOf(ReaderValidationFailure.class);
        var separate=output();((ObjectNode)separate.at("/decisions/0")).put("decision","separate");
        assertThatThrownBy(()->PositionPairResearch.validate(separate,in)).isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)separate.at("/decisions/0")).put("commonPosition","");
        assertThat(PositionPairResearch.validate(separate,in)).hasSize(1);
    }
}
