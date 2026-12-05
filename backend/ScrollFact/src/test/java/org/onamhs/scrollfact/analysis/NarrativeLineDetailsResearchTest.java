package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class NarrativeLineDetailsResearchTest {
    final ObjectMapper m=new ObjectMapper();
    final List<Passage> ps=List.of(new Passage("p1","#a","- Browser [e.g. chrome]\r\n- Version latest\n```\n- code\n```"),new Passage("p2","#b","- 별도 조건"));
    JsonNode draft()throws Exception{return m.readTree("""
      {"readingUnits":[{"sourceIds":["p1"],"title":"환경 정보","paragraphs":[{"sourceIds":["p1"],"text":"환경 항목이 있어요.","lineRefs":["line-1","line-2"]}]},{"sourceIds":["p2"],"title":"조건","paragraphs":[{"sourceIds":["p2"],"text":"별도 조건이에요.","lineRefs":[]}]}]}
      """);}
    @Test void restoresExactItemContentWithOriginalOwnership()throws Exception{
        var raw=draft();var restored=NarrativeLineDetailsResearch.restore(raw,ps,m);
        assertThat(restored.at("/readingUnits/0/paragraphs/1/text").asText()).isEqualTo("- Browser [e.g. chrome]");
        assertThat(restored.at("/readingUnits/0/paragraphs/2/text").asText()).isEqualTo("- Version latest");
        assertThat(restored.at("/readingUnits/0/paragraphs/2/sourceIds/0").asText()).isEqualTo("p1");
        assertThat(raw.at("/readingUnits/0/paragraphs/0/lineRefs")).hasSize(2);
        assertThat(SemanticGroupResearch.validate(restored,new EvaluationInput(new DocumentInfo("https://example.com","test"),ps,List.of()),m)).hasSize(2);
    }
    @Test void rejectsUnknownRepeatedOrForeignSourceReferences()throws Exception{
        for(var ref:List.of("line-99","line-1","line-3")) {
            var raw=draft();((ArrayNode)raw.at("/readingUnits/0/paragraphs/0/lineRefs")).add(ref);
            assertThatThrownBy(()->NarrativeLineDetailsResearch.restore(raw,ps,m)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
    @Test void codeIsNotOfferedAndNoItemsCanUseEmptyRefsOnly() {
        assertThat(NarrativeLineDetailsResearch.catalog(ps)).hasSize(3);
        var schema=NarrativeLineDetailsResearch.schema(m.valueToTree(SemanticGroupResearch.schema()),List.of(new Passage("p","#p","plain")),m);
        assertThat(schema.at("/properties/readingUnits/items/properties/paragraphs/items/properties/lineRefs/maxItems").asInt()).isZero();
    }
}
