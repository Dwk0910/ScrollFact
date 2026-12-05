package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class NarrativeHintScopeTest {
    final ObjectMapper m=new ObjectMapper();
    JsonNode fixture() throws Exception {try(var in=getClass().getResourceAsStream("/narrative-literal/b485-hint-references.json")){return m.readTree(in);}}
    List<Passage> passages(JsonNode in){var ps=new ArrayList<Passage>();for(var p:in.path("passages"))ps.add(new Passage(p.path("id").asText(),p.path("selector").asText(),p.path("text").asText()));return ps;}
    @Test void actualTemperatureEditsRemainValidInsideScope() throws Exception {
        var f=fixture();var in=(ObjectNode)f.path("input");in.put("restrictEditsToReviewHints",true);var ps=passages(in);
        var output=NarrativeEditTargets.restore(NarrativeHintReferences.restore(f.path("wire"),in,ps),in,ps);
        assertThat(NarrativeEditResearch.apply(output,in,ps)).isEqualTo(f.path("expected"));
        var schema=m.valueToTree(NarrativeEditResearch.schema(in,ps));
        assertThat(schema.at("/properties/edits/items/properties/sourceId/enum")).isEqualTo(m.valueToTree(List.of("section-10")));
    }
    @Test void ownedButUnrequestedSourceCannotBeEdited() throws Exception {
        var f=fixture();var in=(ObjectNode)f.path("input");in.put("restrictEditsToReviewHints",true);var ps=passages(in);
        var output=NarrativeEditTargets.restore(NarrativeHintReferences.restore(f.path("wire"),in,ps),in,ps);
        var edit=(ObjectNode)output.path("edits").get(0);edit.put("sourceId","section-8");edit.put("sourceQuote",ps.stream().filter(p->p.id().equals("section-8")).findFirst().orElseThrow().text());
        assertThatThrownBy(()->NarrativeEditResearch.apply(output,in,ps)).isInstanceOfSatisfying(ReaderValidationFailure.class,e->assertThat(e.reason).isEqualTo("EDIT_OUTSIDE_REVIEW_HINTS"));
    }
    @Test void scopeRequiresHintsAndLegacySchemaRemainsBroad() throws Exception {
        var in=(ObjectNode)fixture().path("input");var ps=passages(in);
        assertThat(m.valueToTree(NarrativeEditResearch.schema(in,ps)).at("/properties/edits/items/properties/sourceId/enum").size()).isEqualTo(23);
        in.put("restrictEditsToReviewHints",true);in.remove("reviewHints");
        assertThatThrownBy(()->NarrativeEditResearch.schema(in,ps)).isInstanceOf(IllegalArgumentException.class);
    }
}
