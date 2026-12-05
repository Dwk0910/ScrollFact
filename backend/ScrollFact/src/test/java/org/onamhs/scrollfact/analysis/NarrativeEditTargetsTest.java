package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class NarrativeEditTargetsTest {
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","p","원인은 미정이에요. 1.8도예요."));
    JsonNode input(String text) {return mapper.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId","section-1")),"draft",Map.of("reading-unit-1",Map.of("title","제목","paragraphs",List.of(Map.of("sourceIds",List.of("section-1"),"text",text))))));}
    Map<String,Object> edit(String id) {return new HashMap<>(Map.of("paragraphId","reading-unit-1-paragraph-1","sourceId","section-1","sourceQuote","원인은 미정이에요.","issue","확정으로 바뀜","targetId",id,"newText","원인은 미정이에요."));}
    JsonNode output(Map<String,Object> e){return mapper.valueToTree(Map.of("edits",List.of(e)));}
    @Test void restoresExactSentenceAndPreservesOtherTextAndWhitespace() {
        var in=input("원인은 확정됐어요.  1.8도예요.\n마지막 문장은 그대로예요.");var before=in.deepCopy();
        var targets=NarrativeEditTargets.targets(in,passages);String id=targets.keySet().iterator().next();
        assertThat(targets.values()).anySatisfy(t->assertThat(t.text()).isEqualTo("1.8도예요."));
        var wire=output(edit(id));var restored=NarrativeEditTargets.restore(wire,in,passages);
        var result=NarrativeEditResearch.apply(restored,in,passages);
        assertThat(result.at("/reading-unit-1/paragraphs/0/text").asText()).isEqualTo("원인은 미정이에요.  1.8도예요.\n마지막 문장은 그대로예요.");
        assertThat(in).isEqualTo(before);assertThat(wire.at("/edits/0").has("oldText")).isFalse();
        assertThat(NarrativeEditTargets.schema(in,passages,mapper).at("/properties/edits/items/properties").has("oldText")).isFalse();
    }
    @Test void rejectsUnknownMismatchedDuplicateAndFabricatedOldText() {
        var in=input("원인은 확정됐어요.");String id=NarrativeEditTargets.targets(in,passages).keySet().iterator().next();
        assertThatThrownBy(()->NarrativeEditTargets.restore(output(edit("missing")),in,passages)).isInstanceOf(ReaderValidationFailure.class);
        var e=edit(id);e.put("paragraphId","other");assertThatThrownBy(()->NarrativeEditTargets.restore(output(e),in,passages)).isInstanceOf(ReaderValidationFailure.class);
        var duplicated=mapper.valueToTree(Map.of("edits",List.of(edit(id),edit(id))));
        assertThatThrownBy(()->NarrativeEditTargets.restore(duplicated,in,passages)).isInstanceOf(ReaderValidationFailure.class);
        var extra=edit(id);extra.put("oldText","모델이 다시 쓴 문장");assertThatThrownBy(()->NarrativeEditTargets.restore(output(extra),in,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void stillRejectsWrongSourceAndAmbiguousRepeatedText() {
        var in=input("원인은 확정됐어요. 원인은 확정됐어요.");String id=NarrativeEditTargets.targets(in,passages).keySet().iterator().next();
        var restored=NarrativeEditTargets.restore(output(edit(id)),in,passages);
        assertThatThrownBy(()->NarrativeEditResearch.apply(restored,in,passages)).isInstanceOf(ReaderValidationFailure.class);
        var single=input("원인은 확정됐어요.");var bad=edit(id);bad.put("sourceId","other-source");
        assertThatThrownBy(()->NarrativeEditResearch.apply(NarrativeEditTargets.restore(output(bad),single,passages),single,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void combinesSourceAndTargetReferencesWithoutTrustingModelQuotedText() {
        var in=input("원인은 확정됐어요.  1.8도예요.");var before=in.deepCopy();
        String id=NarrativeEditTargets.targets(in,passages).keySet().iterator().next();var e=edit(id);e.remove("sourceQuote");
        var wire=output(e);var referenced=NarrativeEditReferences.restore(wire,passages,true,false);
        assertThat(referenced.at("/edits/0/sourceQuote").asText()).isEqualTo(passages.get(0).text());
        var restored=NarrativeEditTargets.restore(referenced,in,passages);
        var result=NarrativeEditResearch.apply(restored,in,passages);
        assertThat(result.at("/reading-unit-1/paragraphs/0/text").asText()).isEqualTo("원인은 미정이에요.  1.8도예요.");
        assertThat(in).isEqualTo(before);assertThat(wire.at("/edits/0").has("sourceQuote")).isFalse();
        var schema=NarrativeEditReferences.withoutSourceQuote(NarrativeEditTargets.schema(in,passages,mapper));
        assertThat(schema.at("/properties/edits/items/properties").has("sourceQuote")).isFalse();
        assertThat(schema.at("/properties/edits/items/properties").has("oldText")).isFalse();
        e.put("sourceQuote","해설을 원문으로 오인한 인용");
        assertThatThrownBy(()->NarrativeEditReferences.restore(output(e),passages,true,false)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void combinedReferencesStillRejectUnownedSourceAndUnknownTarget() {
        var in=input("원인은 확정됐어요.");
        ((com.fasterxml.jackson.databind.node.ArrayNode)in.path("preparedUnits")).addObject().put("endSourceId","other");
        ((com.fasterxml.jackson.databind.node.ObjectNode)in.path("draft")).set("reading-unit-2",mapper.valueToTree(Map.of("title","다른 문단","paragraphs",List.of(Map.of("sourceIds",List.of("other"),"text","다른 해설이에요.")))));
        var all=List.of(passages.get(0),new Passage("other","q","다른 원문"));
        String id=NarrativeEditTargets.targets(in,all).keySet().iterator().next();
        var e=edit(id);e.remove("sourceQuote");e.put("sourceId","other");
        var referenced=NarrativeEditReferences.restore(output(e),all,true,false);
        var restored=NarrativeEditTargets.restore(referenced,in,all);
        assertThatThrownBy(()->NarrativeEditResearch.apply(restored,in,all)).isInstanceOfSatisfying(ReaderValidationFailure.class,
            failure->assertThat(failure.reason).isEqualTo("NARRATIVE_REFERENCE_OUTSIDE_UNIT"));
        e.put("sourceId","section-1");e.put("targetId","unknown");
        var unknown=NarrativeEditReferences.restore(output(e),all,true,false);
        assertThatThrownBy(()->NarrativeEditTargets.restore(unknown,in,all)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void emptyEditsLeaveDraftExactlyUnchanged() {
        var in=input("원인은 미정이에요.");var wire=mapper.valueToTree(Map.of("edits",List.of()));
        assertThat(NarrativeEditResearch.apply(NarrativeEditTargets.restore(wire,in,passages),in,passages)).isEqualTo(in.path("draft"));
    }
    @Test void diagnosesExactQuoteFailureAtEditWithoutLeakingTextOrMutatingDraft() {
        var in=input("원인은 확정됐어요.");var before=in.deepCopy();
        String id=NarrativeEditTargets.targets(in,passages).keySet().iterator().next();
        var e=edit(id);e.put("sourceQuote","원인은...미정이에요.");
        var restored=NarrativeEditTargets.restore(output(e),in,passages);
        assertThatThrownBy(()->NarrativeEditResearch.apply(restored,in,passages))
            .isInstanceOfSatisfying(ReaderValidationFailure.class,f->{
                assertThat(f.reason).isEqualTo("QUOTE_MISMATCH");
                assertThat(f.location).isEqualTo("/edits/0/sourceQuote");
                assertThat(f.getMessage()).doesNotContain("원인은...미정이에요.");
            });
        assertThat(in).isEqualTo(before);
        e.put("sourceId","unknown");
        var unknown=NarrativeEditTargets.restore(output(e),in,passages);
        assertThatThrownBy(()->NarrativeEditResearch.apply(unknown,in,passages))
            .isInstanceOfSatisfying(ReaderValidationFailure.class,f->{
                assertThat(f.reason).isEqualTo("UNKNOWN_BLOCK");
                assertThat(f.location).isEqualTo("/edits/0/sourceId");
            });
    }
    @Test void appendOnlyPreservesEveryOriginalCharacterAndRejectsReplacementPayload() {
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input("설계 온도는 2,600도예요.  장비는 실온이에요.");in.put("appendOnlyEdits",true);
        String id=NarrativeEditTargets.targets(in,passages).keySet().iterator().next();var e=edit(id);e.remove("newText");e.put("addition","예상 온도는 별도예요.");
        var result=NarrativeEditResearch.apply(NarrativeEditTargets.restore(output(e),in,passages),in,passages);
        assertThat(result.at("/reading-unit-1/paragraphs/0/text").asText()).isEqualTo("설계 온도는 2,600도예요. 예상 온도는 별도예요.  장비는 실온이에요.");
        assertThatThrownBy(()->NarrativeEditTargets.restore(output(edit(id)),in,passages)).isInstanceOf(ReaderValidationFailure.class);
        e.put("addition"," ");assertThatThrownBy(()->NarrativeEditTargets.restore(output(e),in,passages)).isInstanceOf(ReaderValidationFailure.class);
        assertThat(NarrativeEditTargets.schema(in,passages,mapper).at("/properties/edits/items/properties").has("newText")).isFalse();
    }
}
