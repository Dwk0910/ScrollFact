package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
class SourceSupportResearchTest {
    final ObjectMapper m=new ObjectMapper();
    JsonNode input(){return m.valueToTree(Map.of("passages",List.of(Map.of("id","p1","text","기대 동작:"),Map.of("id","p2","text","정상 수신 또는 오류 안내")),
        "candidates",List.of(Map.of("id","a","text","오류가 안내돼요.","sourceIds",List.of("p1")))));}
    JsonNode out(String status,List<String> ids){return m.valueToTree(Map.of("sourceSupport",Map.of("a",Map.of("status",status,"sourceIds",ids,"reason","진단 이유"))));}
    @Test void missingSupportMayHaveNoEvidenceWithoutBecomingFalsehood() {
        for(var status:List.of("not_stated","unclear"))assertThat(SourceSupportResearch.validate(out(status,List.of()),input(),m).path("a").path("status").asText()).isEqualTo(status);
        for(var status:List.of("supported","contradicted"))assertThatThrownBy(()->SourceSupportResearch.validate(out(status,List.of()),input(),m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void rejectsBorrowedSourcesUnknownStatusesAndMissingCandidates() {
        for(var bad:List.of(out("supported",List.of("p2")),out("supported",List.of("p1","p1")),out("true",List.of("p1")),m.valueToTree(Map.of("sourceSupport",Map.of()))))
            assertThatThrownBy(()->SourceSupportResearch.validate(bad,input(),m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void structuralAcceptanceDoesNotCertifyEntailment() {
        assertThat(SourceSupportResearch.validate(out("supported",List.of("p1")),input(),m).path("a").path("status").asText()).isEqualTo("supported");
        var schema=m.valueToTree(SourceSupportResearch.schema(input(),m));
        assertThat(schema.at("/properties/sourceSupport/properties/a/properties/sourceIds/items/enum")).isEqualTo(m.valueToTree(List.of("p1")));
    }
    @Test void scopedComparisonRequiresOwnedExactQuotesButDoesNotCertifyInterpretation() {
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input();in.put("scopeComparison",true);
        var output=(com.fasterxml.jackson.databind.node.ObjectNode)out("not_stated",List.of());
        var row=(com.fasterxml.jackson.databind.node.ObjectNode)output.path("sourceSupport").path("a");
        row.set("comparison",m.valueToTree(Map.of("sourceId","p1","sourceQuote","기대 동작:","candidateQuote","오류가 안내돼요.",
            "sourceAction","동작 항목의 제목","candidateAction","오류 안내","sourceScope","구체적인 동작 미기재","candidateScope","오류 안내가 이루어짐")));
        var original=output.deepCopy();
        assertThat(SourceSupportResearch.validate(output,in,m).path("a").path("status").asText()).isEqualTo("not_stated");
        for(var field:List.of("sourceId","sourceQuote","candidateQuote")) {
            var bad=original.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)bad.at("/sourceSupport/a/comparison")).put(field,"없는 내용");
            assertThatThrownBy(()->SourceSupportResearch.validate(bad,in,m)).isInstanceOf(ReaderValidationFailure.class);
            if(!field.equals("sourceId")) {
                var failure=catchThrowableOfType(ReaderValidationFailure.class,()->SourceSupportResearch.validate(bad,in,m));
                assertThat(failure.reason).isEqualTo("SOURCE_SUPPORT_QUOTE_MISMATCH");
                assertThat(failure.location).isEqualTo("/sourceSupport/a/comparison/"+field);
            }
        }
        assertThatThrownBy(()->SourceSupportResearch.validate(out("not_stated",List.of()),in,m)).isInstanceOf(ReaderValidationFailure.class);
        assertThat(m.valueToTree(SourceSupportResearch.schema(in,m)).at("/properties/sourceSupport/properties/a/required").toString())
            .contains("comparison");
        assertThat(output).isEqualTo(original);
    }
}
