package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class ReadingAnchorRelationsResearchTest {
    final ObjectMapper m=new ObjectMapper();
    JsonNode input() throws Exception {return m.readTree("{\"passages\":[{\"id\":\"p1\",\"text\":\"제한\\n조건\"},{\"id\":\"p2\",\"text\":\"예외\"}]}");}
    ObjectNode output() throws Exception {return (ObjectNode)m.readTree("{\"anchors\":[{\"sourceId\":\"p1\",\"related\":[{\"sourceId\":\"p2\",\"kind\":\"condition\"}]},{\"sourceId\":\"p2\",\"related\":[]}]}");}
    @Test void preservesExactTextAndExplicitEmptyDecisions() throws Exception {
        var in=input();var out=output();var before=out.deepCopy();
        var restored=ReadingAnchorRelationsResearch.restore(out,in,m);
        assertThat(restored).hasSize(1);assertThat(restored.at("/0/left/quote").asText()).isEqualTo(in.at("/passages/0/text").asText());assertThat(out).isEqualTo(before);
        ((ArrayNode)out.at("/anchors/0/related")).removeAll();
        assertThat(ReadingAnchorRelationsResearch.restore(out,in,m)).isEmpty();
    }
    @Test void rejectsMissingAndDuplicateAnchorDecisions() throws Exception {
        var in=input();var missing=output();((ArrayNode)missing.path("anchors")).remove(1);
        assertThatThrownBy(()->ReadingAnchorRelationsResearch.restore(missing,in,m)).isInstanceOf(ReaderValidationFailure.class);
        var duplicate=output();((ObjectNode)duplicate.at("/anchors/1")).put("sourceId","p1");
        assertThatThrownBy(()->ReadingAnchorRelationsResearch.restore(duplicate,in,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void rejectsUnknownSelfAndDuplicateTargets() throws Exception {
        var in=input();
        for(String target:List.of("missing","p1")) {
            var out=output();((ObjectNode)out.at("/anchors/0/related/0")).put("sourceId",target);
            assertThatThrownBy(()->ReadingAnchorRelationsResearch.restore(out,in,m)).isInstanceOf(ReaderValidationFailure.class);
        }
        var duplicate=output();((ArrayNode)duplicate.at("/anchors/0/related")).add(duplicate.at("/anchors/0/related/0").deepCopy());
        assertThatThrownBy(()->ReadingAnchorRelationsResearch.restore(duplicate,in,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void selectedAnchorsRetainFullContextAndAllowTargetsOutsideBatch() throws Exception {
        var in=(ObjectNode)input();in.putArray("anchorSourceIds").add("p1");in.put("expected","secret");
        var projected=ReadingAnchorRelationsResearch.input(in,m);
        assertThat(projected.path("passages")).hasSize(2);assertThat(projected.toString()).doesNotContain("secret","expected");
        var out=output();((ArrayNode)out.path("anchors")).remove(1);
        assertThat(ReadingAnchorRelationsResearch.restore(out,in,m)).hasSize(1);
        assertThatThrownBy(()->ReadingAnchorRelationsResearch.restore(output(),in,m)).isInstanceOf(ReaderValidationFailure.class);
        in.putArray("anchorSourceIds").add("missing");
        assertThatThrownBy(()->ReadingAnchorRelationsResearch.input(in,m)).isInstanceOf(ReaderValidationFailure.class);
        in.putArray("anchorSourceIds").add("p1").add("p1");
        assertThatThrownBy(()->ReadingAnchorRelationsResearch.input(in,m)).isInstanceOf(ReaderValidationFailure.class);
        in.putArray("anchorSourceIds");
        assertThatThrownBy(()->ReadingAnchorRelationsResearch.input(in,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void requestSchemaSeparatesSelectedDecisionsFromAllContextTargets() throws Exception {
        var in=(ObjectNode)input();in.putArray("anchorSourceIds").add("p1");var before=in.deepCopy();
        JsonNode schema=m.valueToTree(ReadingAnchorRelationsResearch.schema(in,m));
        assertThat(schema.at("/properties/anchors/minItems").asInt()).isEqualTo(1);
        assertThat(schema.at("/properties/anchors/maxItems").asInt()).isEqualTo(1);
        assertThat(schema.at("/properties/anchors/items/properties/sourceId/enum")).isEqualTo(m.readTree("[\"p1\"]"));
        assertThat(schema.at("/properties/anchors/items/properties/related/items/properties/sourceId/enum")).isEqualTo(m.readTree("[\"p1\",\"p2\"]"));
        assertThat(in).isEqualTo(before);
        in.remove("anchorSourceIds");
        JsonNode all=m.valueToTree(ReadingAnchorRelationsResearch.schema(in,m));
        assertThat(all.at("/properties/anchors/minItems").asInt()).isEqualTo(2);
        assertThat(all.at("/properties/anchors/items/properties/sourceId/enum")).hasSize(2);
        // Output validation still rejects extra decisions and self-links; schema is not semantic approval.
        in.putArray("anchorSourceIds").add("missing");
        assertThatThrownBy(()->ReadingAnchorRelationsResearch.schema(in,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void applicabilityIsExplicitUnverifiedMetadataWithoutChangingQuotesOrInputs() throws Exception {
        var in=input();var before=in.deepCopy();
        for(String label:ReadingAnchorRelationsResearch.APPLICABILITY) {
            var out=output();((ObjectNode)out.at("/anchors/0/related/0")).put("applicability",label);var original=out.deepCopy();
            var restored=ReadingAnchorRelationsResearch.restoreApplicability(out,in,m);
            assertThat(restored.at("/0/applicability").asText()).isEqualTo(label);
            assertThat(restored.at("/0/classificationBasis").asText()).isEqualTo("model_interpretation_not_verified");
            assertThat(restored.at("/0/right/quote").asText()).isEqualTo(in.at("/passages/1/text").asText());
            assertThat(out).isEqualTo(original);assertThat(in).isEqualTo(before);
            assertThatThrownBy(()->ReadingAnchorRelationsResearch.restore(out,in,m)).isInstanceOf(ReaderValidationFailure.class);
        }
        JsonNode plain=m.valueToTree(ReadingAnchorRelationsResearch.schema(in,m));
        JsonNode typed=m.valueToTree(ReadingAnchorRelationsResearch.schema(in,m,true));
        assertThat(plain.at("/properties/anchors/items/properties/related/items/properties/applicability").isMissingNode()).isTrue();
        assertThat(typed.at("/properties/anchors/items/properties/related/items/properties/applicability/enum")).hasSize(3);
    }
    @Test void applicabilityDoesNotExcuseInvalidReferencesAndStillAllowsNoLinks() throws Exception {
        var in=input();
        assertThatThrownBy(()->ReadingAnchorRelationsResearch.restoreApplicability(output(),in,m)).isInstanceOf(ReaderValidationFailure.class);
        for(String label:List.of("verified","")) {
            var bad=output();((ObjectNode)bad.at("/anchors/0/related/0")).put("applicability",label);
            assertThatThrownBy(()->ReadingAnchorRelationsResearch.restoreApplicability(bad,in,m)).isInstanceOf(ReaderValidationFailure.class);
        }
        var bad=output();((ObjectNode)bad.at("/anchors/0/related/0")).put("applicability","same_subject").put("sourceId","p1");
        assertThatThrownBy(()->ReadingAnchorRelationsResearch.restoreApplicability(bad,in,m)).isInstanceOf(ReaderValidationFailure.class);
        var empty=output();((ArrayNode)empty.at("/anchors/0/related")).removeAll();
        assertThat(ReadingAnchorRelationsResearch.restoreApplicability(empty,in,m)).isEmpty();
    }
}
