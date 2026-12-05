package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class SourceCoverageResearchTest {
    final ObjectMapper m=new ObjectMapper();
    JsonNode input() throws Exception {return m.readTree("{\"passages\":[{\"id\":\"s\",\"text\":\"승인 후 이용. 금요일까지 취소.\"},{\"id\":\"other\",\"text\":\"다른 규정\"}],\"candidates\":[{\"id\":\"c\",\"text\":\"승인 후 이용한다.\",\"sourceIds\":[\"s\"]}]}");}
    ObjectNode output() throws Exception {return (ObjectNode)m.readTree("{\"assessments\":[{\"candidateId\":\"c\",\"items\":[{\"sourceId\":\"s\",\"sourceQuote\":\"승인 후 이용\",\"draftQuote\":\"승인 후 이용\",\"coverage\":\"represented\",\"reason\":\"조건 보존\"},{\"sourceId\":\"s\",\"sourceQuote\":\"금요일까지 취소\",\"draftQuote\":\"\",\"coverage\":\"missing\",\"reason\":\"취소 기한 없음\"}]}]}");}
    @Test void revalidatesSavedResponseWithoutRegenerationOrChangingItsJudgments() throws Exception {
        var in=m.readTree(getClass().getResourceAsStream("/quality/r2-b149-answer-comparison.json")).path("input");
        var out=m.readTree(getClass().getResourceAsStream("/quality/r2-b149-raw-coverage.json"));
        var result=SourceCoverageResearch.validate(out,in,m);
        assertThat(result).isEqualTo(out.path("assessments"));
        assertThat(result.size()).isEqualTo(4);
    }
    @Test void retainsSeparateCoverageStatesWithoutTruthVerdict() throws Exception {
        var out=output();var before=out.deepCopy();assertThat(SourceCoverageResearch.validate(out,input(),m)).hasSize(1);assertThat(out).isEqualTo(before);
    }
    @Test void rejectsForeignOrInventedEvidenceAndInventedDraftQuote() throws Exception {
        var in=input();
        for(String field:new String[]{"sourceId","sourceQuote","draftQuote"}) {
            var out=output();((ObjectNode)out.at("/assessments/0/items/0")).put(field,field.equals("sourceId")?"other":"fabricated");
            assertThatThrownBy(()->SourceCoverageResearch.validate(out,in,m)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
    @Test void allowsExactPartialDraftEvidenceForMissingQualifier() throws Exception {
        var in=m.readTree("{\"passages\":[{\"id\":\"s\",\"text\":\"가능하다면 대체재를 제안한다.\"}],\"candidates\":[{\"id\":\"c\",\"text\":\"대체재를 제안한다.\",\"sourceIds\":[\"s\"]}]}");
        var out=output();var items=(ArrayNode)out.at("/assessments/0/items");items.removeAll();
        items.addObject().put("sourceId","s").put("sourceQuote","가능하다면 대체재를 제안한다.").put("draftQuote","대체재를 제안한다.").put("coverage","missing").put("reason","가능성 조건이 빠짐");
        var result=SourceCoverageResearch.validate(out,in,m);
        assertThat(result.at("/0/items/0/coverage").asText()).isEqualTo("missing");
        ((ObjectNode)items.get(0)).put("draftQuote","반드시 대체재를 제안한다.");
        assertThatThrownBy(()->SourceCoverageResearch.validate(out,in,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void rejectsMissingDecisionsAndInvalidStatusEvidence() throws Exception {
        var in=input();var missing=output();((ArrayNode)missing.at("/assessments/0/items")).removeAll();
        assertThatThrownBy(()->SourceCoverageResearch.validate(missing,in,m)).isInstanceOf(ReaderValidationFailure.class);
        var represented=output();((ObjectNode)represented.at("/assessments/0/items/0")).put("draftQuote","");
        assertThatThrownBy(()->SourceCoverageResearch.validate(represented,in,m)).isInstanceOf(ReaderValidationFailure.class);
        var invented=output();((ObjectNode)invented.at("/assessments/0/items/1")).put("draftQuote","금요일까지 취소한다");
        assertThatThrownBy(()->SourceCoverageResearch.validate(invented,in,m)).isInstanceOf(ReaderValidationFailure.class);
    }
}
