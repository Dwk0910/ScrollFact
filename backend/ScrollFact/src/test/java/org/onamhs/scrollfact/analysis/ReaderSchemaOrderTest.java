package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ReaderSchemaOrderTest {
    private List<String> names(JsonNode node) {
        var names=new ArrayList<String>();node.fieldNames().forEachRemaining(names::add);return names;
    }
    @Test void quoteReferenceReplacementPreservesReproducibleDecisionOrderAndConstraints() {
        var mapper=new ObjectMapper();
        var input=new EvaluationInput(new DocumentInfo("https://example.org","제목"),List.of(new Passage("section-1","p","원문이에요.")),List.of());
        var original=mapper.valueToTree(ReaderContract.schema());
        assertThat(names(original.at("/properties"))).containsExactly("blocks","perspectives");
        assertThat(names(original.at("/properties/blocks/items/properties/checks/items/properties"))).containsExactly("quote","evidence","reason","status");
        var schema=new GeminiQuoteReferences(input).schema(mapper,input);
        var check=schema.at("/properties/blocks/items/properties/checks/items");
        assertThat(names(check.path("properties"))).containsExactly("quoteRef","evidence","reason","status");
        assertThat(mapper.convertValue(check.path("required"),List.class)).containsExactly("quoteRef","evidence","reason","status");
        assertThat(check.at("/properties/status/enum").toString()).isEqualTo("[\"needs_verification\",\"opinion\"]");
        assertThat(names(schema.at("/properties/perspectives/items/properties/entries/items/properties"))).containsExactly("blockId","quoteRef","reason");
    }
}
