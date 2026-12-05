package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class FidelityCommitmentResearchTest {
    @Test void recordsDisagreementWithoutTreatingEitherModelLabelAsTruth() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("{\"candidates\":[{\"id\":\"c\",\"sourceIds\":[\"s\"]}]}");
        var rows=m.readTree("""
        [{"candidateId":"c","verdict":"consistent","commitmentComparisons":[
        {"sourceId":"s","claim":"효과","sourceCommitment":"평가","candidateCommitment":"단정","change":"strengthened","reason":"평가 귀속 없음"}]}]
        """);
        var saved=rows.deepCopy();FidelityCommitmentResearch.validate(rows,input);assertThat(rows).isEqualTo(saved);
        ((ObjectNode)rows.at("/0/commitmentComparisons/0")).put("sourceId","other");
        assertThatThrownBy(()->FidelityCommitmentResearch.validate(rows,input)).isInstanceOf(ReaderValidationFailure.class);
        var finalRows=saved.deepCopy();((ArrayNode)input.at("/candidates/0/sourceIds")).add("uncovered");
        assertThatThrownBy(()->FidelityCommitmentResearch.validate(finalRows,input)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void schemaAddsRequiredComparisonWithoutChangingBase() {
        var m=new ObjectMapper();var base=FidelityEvidenceReferences.schema(m,false);var saved=base.deepCopy();
        var result=FidelityCommitmentResearch.schema(base,m);
        assertThat(base).isEqualTo(saved);
        assertThat(result.at("/properties/assessments/items/required").toString()).contains("commitmentComparisons");
        assertThat(result.at("/properties/assessments/items/properties/commitmentComparisons/minItems").asInt()).isEqualTo(1);
    }
}
