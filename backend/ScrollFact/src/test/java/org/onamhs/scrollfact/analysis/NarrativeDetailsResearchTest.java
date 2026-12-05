package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class NarrativeDetailsResearchTest {
    final ObjectMapper m=new ObjectMapper();
    final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.com","안내"),List.of(new Passage("section-1","#a","이용 안내"),new Passage("section-2","#b","승인 후 이용 가능")),List.of());
    JsonNode draft()throws Exception{return m.readTree("""
    {"readingUnits":[{"endSourceId":"section-2","title":"이용 조건","paragraphs":[{"sourceIds":["section-1"],"text":"이용 안내예요.","details":[{"sourceIds":["section-2"],"text":"승인이 필요해요.\n승인 전에는 이용할 수 없어요."}]}]}]}
    """.replace("필요해요.\n승인","필요해요.\\n승인"));}
    @Test void rendersDetailsWithoutLosingIndependentSourceOwnership()throws Exception{
        var raw=draft();var restored=NarrativeDetailsResearch.restore(raw,m);
        var units=ListBoundaryNarrativeResearch.validate(restored,input,m,false);
        assertThat(units.get(0).paragraphs()).hasSize(2);
        assertThat(units.get(0).paragraphs().get(1).sourceIds()).containsExactly("section-2");
        assertThat(units.get(0).paragraphs().get(1).text()).isEqualTo("- 승인이 필요해요.\n  승인 전에는 이용할 수 없어요.");
        assertThat(raw.at("/readingUnits/0/paragraphs/0/details")).hasSize(1);
    }
    @Test void detailsCannotBypassExistingUnknownOrMissingSourceChecks()throws Exception{
        var unknown=draft();((ArrayNode)unknown.at("/readingUnits/0/paragraphs/0/details/0/sourceIds")).removeAll().add("section-9");
        assertThatThrownBy(()->ListBoundaryNarrativeResearch.validate(NarrativeDetailsResearch.restore(unknown,m),input,m,false)).isInstanceOf(ReaderValidationFailure.class);
        var raw=draft();((ArrayNode)raw.at("/readingUnits/0/paragraphs/0/details")).removeAll();
        var missing=raw;
        assertThatThrownBy(()->ListBoundaryNarrativeResearch.validate(NarrativeDetailsResearch.restore(missing,m),input,m,false)).isInstanceOf(ReaderValidationFailure.class);
    }
}
