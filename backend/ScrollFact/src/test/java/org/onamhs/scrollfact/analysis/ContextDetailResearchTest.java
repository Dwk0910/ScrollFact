package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ContextDetailResearchTest {
    @Test void requiresOneDetailPerSelectedSourceAndPreservesOriginals()throws Exception {
        var fixture=new ContextObservationResearchTest();var m=fixture.mapper;
        var input=fixture.original();var output=fixture.output();
        ((ObjectNode)output.at("/assessments/0")).putArray("contextDetails").addObject().put("sourceId","b").put("text","입장은 오후 1시부터예요.");
        var before=output.deepCopy();var result=ContextDetailResearch.restore(output,input,m);
        assertThat(result.at("/assessments/0/related/0/quote").asText()).isEqualTo("입장은 오후 1시부터다.");
        assertThat(result.at("/assessments/0/related/0/description").asText()).isEqualTo("입장은 오후 1시부터예요.");
        assertThat(result.path("verificationStatus").asText()).isEqualTo("not_requested");
        assertThat(result.path("semanticQuality").asText()).isEqualTo("not_assessed");
        assertThat(output).isEqualTo(before);
        assertThat(ContextDetailResearch.schema(input,m).at("/properties/assessments/items/properties/contextDetails/items/properties/sourceId/enum"))
            .isEqualTo(m.readTree("[\"b\"]"));
        for(String fault:java.util.List.of("missing","duplicate","unknown","empty","extra")) {
            var bad=output.deepCopy();var details=(ArrayNode)bad.at("/assessments/0/contextDetails");
            switch(fault) {
                case "missing" -> details.removeAll();
                case "duplicate" -> details.add(details.get(0).deepCopy());
                case "unknown" -> ((ObjectNode)details.get(0)).put("sourceId","a");
                case "empty" -> ((ObjectNode)details.get(0)).put("text","");
                case "extra" -> ((ObjectNode)details.get(0)).put("verified",true);
            }
            assertThatThrownBy(()->ContextDetailResearch.restore(bad,input,m)).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
