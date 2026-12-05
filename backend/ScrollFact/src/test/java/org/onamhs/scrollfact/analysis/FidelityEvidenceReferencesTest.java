package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class FidelityEvidenceReferencesTest {
    @Test void restoresFullOriginalAndCandidateWithoutChangingInputs() throws Exception {
        var m=new ObjectMapper();var input=m.readTree(getClass().getResourceAsStream("/quality/r2-b174-condition-fidelity.json"));
        var output=m.readTree("{\"assessments\":[]}");
        for(var c:input.path("candidates")) {
            var row=((ArrayNode)output.path("assessments")).addObject().put("candidateId",c.path("id").asText()).put("verdict","needs_review").put("reason","검토 필요");
            row.putArray("evidence").addObject().put("sourceId",c.at("/sourceIds/0").asText());
        }
        var before=output.deepCopy();var restored=FidelityEvidenceReferences.restore(output,input,m);
        assertThat(output).isEqualTo(before);
        for(int i=0;i<input.path("candidates").size();i++) {
            assertThat(restored.at("/assessments/"+i+"/evidence/0/candidateQuote")).isEqualTo(input.at("/candidates/"+i+"/text"));
            assertThat(restored.at("/assessments/"+i+"/evidence/0/sourceQuote")).isEqualTo(input.at("/passages/"+i+"/text"));
        }
        assertThat(restored.at("/assessments/8/evidence/0/sourceQuote").asText()).contains("\n");
        for(String id:new String[]{"missing","s2"}) {
            var invalid=output.deepCopy();((ObjectNode)invalid.at("/assessments/0/evidence/0")).put("sourceId",id);
            assertThatThrownBy(()->FidelityEvidenceReferences.restore(invalid,input,m)).isInstanceOf(ReaderValidationFailure.class);
        }
        var invented=output.deepCopy();((ObjectNode)invented.at("/assessments/0/evidence/0")).put("sourceQuote","모델이 고친 인용");
        assertThatThrownBy(()->FidelityEvidenceReferences.restore(invented,input,m)).isInstanceOf(ReaderValidationFailure.class);
        var duplicate=output.deepCopy();((ArrayNode)duplicate.at("/assessments/0/evidence")).add(duplicate.at("/assessments/0/evidence/0").deepCopy());
        assertThatThrownBy(()->FidelityEvidenceReferences.restore(duplicate,input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
}
