package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class NarrativeHintReferencesTest {
    final ObjectMapper m=new ObjectMapper();
    final NarrativeHintReviewResearchTest fixture=new NarrativeHintReviewResearchTest();
    final String target="reading-unit-1-paragraph-1:sentence-1";
    ObjectNode output(String status,List<String> ids,boolean edited){
        var out=m.createObjectNode();
        out.set("edits",m.valueToTree(edited?List.of(Map.of("targetId",target,"paragraphId","reading-unit-1-paragraph-1","sourceId","s","sourceQuote","two more releases","issue","수량 누락","newText","두 릴리스를 더 기다려요.")):List.of()));
        out.set("hintReviews",m.valueToTree(Map.of("h1",Map.of("status",status,"targetIds",ids,"reason","원문 수량 확인"))));return out;
    }
    JsonNode apply(JsonNode out){var in=fixture.input();return NarrativeEditResearch.apply(NarrativeEditTargets.restore(NarrativeHintReferences.restore(out,in,fixture.ps),in,fixture.ps),in,fixture.ps);}
    @Test void derivesExactEvidenceWithoutMutatingWireOrDraft(){
        var in=fixture.input();var snapshot=in.deepCopy();var wire=output("repaired",List.of(target),true);var before=wire.deepCopy();
        var restored=NarrativeHintReferences.restore(wire,in,fixture.ps);
        assertThat(restored.at("/hintReviews/h1/draftQuote").asText()).isEqualTo("두 릴리스를 더 기다려요.");
        assertThat(apply(wire).at("/reading-unit-1/paragraphs/0/text").asText()).isEqualTo("두 릴리스를 더 기다려요.");
        assertThat(wire).isEqualTo(before);assertThat(in).isEqualTo(snapshot);
        var schema=NarrativeHintReferences.schema(NarrativeEditTargets.schema(in,fixture.ps,m),in,fixture.ps,m);
        assertThat(schema.at("/properties/hintReviews/properties/h1/properties").has("draftQuote")).isFalse();
    }
    @Test void rejectsFabricatedDuplicateMissingAndStatusMismatchedReferences(){
        for(var out:List.of(output("repaired",List.of(target),false),output("repaired",List.of(),true),output("repaired",List.of("foreign"),true),output("repaired",List.of(target,target),true),output("preserved",List.of(target),true),output("unresolved",List.of(target),false)))
            assertThatThrownBy(()->apply(out)).isInstanceOf(ReaderValidationFailure.class);
        var out=output("repaired",List.of(target),true);((ObjectNode)out.at("/hintReviews/h1")).put("draftQuote","fabricated");
        assertThatThrownBy(()->apply(out)).isInstanceOf(ReaderValidationFailure.class);
        var bad=output("repaired",List.of(target),true);((ObjectNode)bad.at("/edits/0")).put("sourceId","other");
        assertThatThrownBy(()->apply(bad)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void unresolvedAndPreservedRemainUnchangedButDoNotCertifyCompleteness(){
        assertThat(apply(output("unresolved",List.of(),false))).isEqualTo(fixture.input().path("draft"));
        // Exact reference still does not establish that the missing quantity is preserved.
        assertThat(apply(output("preserved",List.of(target),false))).isEqualTo(fixture.input().path("draft"));
    }
    @Test void stillRejectsFabricatedSourceQuoteAfterReferenceRestoration(){
        var out=output("repaired",List.of(target),true);((ObjectNode)out.at("/edits/0")).put("sourceQuote","not in source");
        assertThatThrownBy(()->apply(out)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void replaysActualFailedReceiptWithDeterministicallyMigratedReferences() throws Exception {
        JsonNode data;
        try(var stream=getClass().getResourceAsStream("/narrative-literal/b485-hint-references.json")){data=m.readTree(stream);}
        var in=data.path("input");var ps=new ArrayList<Passage>();
        for(var p:in.path("passages"))ps.add(new Passage(p.path("id").asText(),p.path("selector").asText(),p.path("text").asText()));
        var wire=data.path("wire");var snapshot=wire.deepCopy();
        var restored=NarrativeHintReferences.restore(wire,in,ps);
        var result=NarrativeEditResearch.apply(NarrativeEditTargets.restore(restored,in,ps),in,ps);
        assertThat(result).isEqualTo(data.path("expected"));
        assertThat(wire).isEqualTo(snapshot);
        // The existing possibility-to-certainty issue remains; this is location integrity only.
        assertThat(result.at("/reading-unit-3/paragraphs/0/text").asText()).contains("화씨 100만도를 넘는");
    }

}
