package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class NarrativeEditResearchTest {
    @Test void actualOmissionRepairKeepsTimeSpeakerAndOriginalLinksWithoutSendingManualAnswers() throws Exception {
        try(var stream=getClass().getResourceAsStream("/narrative-literal/actual-omission-edit.json")) {
            var fixture=mapper.readTree(stream);
            var input=fixture.path("input");
            var sources=Arrays.asList(mapper.treeToValue(input.path("passages"),Passage[].class));
            var bound=NarrativeReviewSnapshot.bind(input,sources);
            var before=bound.deepCopy();
            var payload=mapper.valueToTree(NarrativeEditResearch.input(bound,sources));
            assertThat(payload.has("manualEdits")).isFalse();
            assertThat(payload.has("questionGaps")).isFalse();
            assertThat(payload.path("draft").path("reading-unit-3").path("paragraphs").get(0).path("text"))
                .isEqualTo(input.at("/draft/reading-unit-3/paragraphs/0/text"));
            assertThat(payload.toString()).contains("일반 법인 간 지분 이동", "직접 취득할 경우"); // In original sources.
            var edited=NarrativeEditResearch.apply(fixture.path("manualEdits"),bound,sources);
            assertThat(edited.at("/reading-unit-3/paragraphs/0/text").asText()).contains("일반 법인 간 지분 이동");
            assertThat(edited.at("/reading-unit-5/paragraphs/1/text").asText()).contains("직접 취득할 경우");
            // The entire result must differ only at the two exact manually authored spans.
            var restored=edited.deepCopy();
            for(var change:fixture.path("manualEdits").path("edits")) {
                var target=NarrativeRevisionResearch.targets(bound,sources).get(change.path("paragraphId").asText());
                ((com.fasterxml.jackson.databind.node.ObjectNode)restored.path(target.unitId())
                    .path("paragraphs").get(target.index())).set("text",target.paragraph().path("text"));
            }
            assertThat(restored).isEqualTo(input.path("draft"));
            assertThat(bound).isEqualTo(before);
        }
    }
    final ObjectMapper mapper=new ObjectMapper();
    final List<Passage> passages=List.of(new Passage("section-1","p","관찰했지만 원인은 몰라요. 세 번 확인했어요."));
    JsonNode input(String text) {return mapper.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId","section-1")),"draft",Map.of("reading-unit-1",Map.of("title","제목 보존","paragraphs",List.of(Map.of("sourceIds",List.of("section-1"),"text",text))))));}
    Map<String,Object> edit(String old,String replacement) {return Map.of("paragraphId","reading-unit-1-paragraph-1","sourceId","section-1","sourceQuote","관찰했지만 원인은 몰라요. 세 번 확인했어요.","issue","원인 미확정","oldText",old,"newText",replacement);}
    @Test void optionalLiteralAuditIsComputedFromSourceAndCurrentDraft() {
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input("버전 3.2.2를 사용해요.");
        var ps=List.of(new Passage("section-1","p","2일 ^3.2.2를 사용했다."));
        assertThat(NarrativeEditResearch.input(in,ps)).doesNotContainKey("literalAuditReview");
        in.put("literalAuditReview",true);
        var saved=in.deepCopy();
        var data=mapper.valueToTree(NarrativeEditResearch.input(in,ps));
        assertThat(data.at("/literalAuditReview/assessment").asText()).isEqualTo("missing_literal_candidates_not_semantic_verdict");
        assertThat(data.at("/literalAuditReview/hints/0/literal").asText()).isEqualTo("2일");
        assertThat(data.at("/literalAuditReview/hints/1/literal").asText()).isEqualTo("^3.2.2");
        assertThat(in).isEqualTo(saved);
    }
    @Test void literalStringHintsCanBeDisabledIndependentlyOfAttributedAudit() {
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input("낮 12시 6분에 출발해요.");
        var ps=List.of(new Passage("section-1","p","Launch at 12:06 p.m."));
        assertThat(NarrativeEditResearch.input(in,ps)).containsKey("literalReviewHints");
        in.put("includeLiteralReviewHints",false);
        var before=in.deepCopy();
        assertThat(NarrativeEditResearch.input(in,ps)).doesNotContainKeys("literalReviewHints","literalAuditReview");
        assertThat(in).isEqualTo(before);
        in.put("literalAuditReview",true);
        assertThat(NarrativeEditResearch.input(in,ps)).containsKey("literalAuditReview").doesNotContainKey("literalReviewHints");
    }
    @Test void optionalEditHistoryProvidesComputedChangesWithoutMutatingDraft() {
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input("2일 관찰했어요.");
        assertThat(NarrativeEditResearch.input(in,passages)).doesNotContainKey("temporalEditChanges");
        in.set("beforeEditDraft",input("올해 관찰했어요.").path("draft"));
        var saved=in.deepCopy();var data=NarrativeEditResearch.input(in,passages);
        var diff=(JsonNode)data.get("temporalEditChanges");
        assertThat(diff.at("/paragraphChanges/0/removed/0").asText()).isEqualTo("올해");
        assertThat(diff.at("/paragraphChanges/0/added/0").asText()).isEqualTo("2일");
        ((com.fasterxml.jackson.databind.node.ObjectNode)data.get("beforeEditDraft")).removeAll();
        assertThat(in).isEqualTo(saved);
        ((com.fasterxml.jackson.databind.node.ArrayNode)in.at("/beforeEditDraft/reading-unit-1/paragraphs")).add(in.at("/draft/reading-unit-1/paragraphs/0").deepCopy());
        assertThatThrownBy(()->NarrativeEditResearch.input(in,passages)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void referenceTransportRestoresOriginalAndKeepsEditBounds() {
        var in=input("원인이 확정됐어요.");
        var e=new HashMap<>(edit("확정됐어요","미정이에요"));e.remove("sourceQuote");
        var out=mapper.valueToTree(Map.of("edits",List.of(e)));var restored=NarrativeEditReferences.restore(out,passages);
        assertThat(restored.at("/edits/0/sourceQuote").asText()).isEqualTo(passages.get(0).text());
        assertThat(out.at("/edits/0").has("sourceQuote")).isFalse();
        assertThat(NarrativeEditResearch.apply(restored,in,passages).at("/reading-unit-1/paragraphs/0/text").asText()).isEqualTo("원인이 미정이에요.");
        assertThat(NarrativeEditReferences.schema(in,passages,mapper).toString()).doesNotContain("sourceQuote");
        e.put("sourceId","missing");
        assertThatThrownBy(()->NarrativeEditReferences.restore(mapper.valueToTree(Map.of("edits",List.of(e))),passages)).isInstanceOf(ReaderValidationFailure.class);
        e.put("sourceId","section-1");e.put("paragraphId","unknown-target");
        assertThatThrownBy(()->NarrativeEditResearch.apply(NarrativeEditReferences.restore(mapper.valueToTree(Map.of("edits",List.of(e))),passages),in,passages)).isInstanceOf(ReaderValidationFailure.class);
        e.put("paragraphId","reading-unit-1-paragraph-1");e.put("sourceQuote","invented");
        assertThatThrownBy(()->NarrativeEditReferences.restore(mapper.valueToTree(Map.of("edits",List.of(e))),passages)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void questionGapSchemaOnlyOffersDiagnosedParagraphsAndSources() throws Exception {
        var in=mapper.readTree(getClass().getResourceAsStream("/quality/r2-b154-repair-scope.json"));
        var ps=new ArrayList<Passage>();for(var p:in.path("passages"))ps.add(mapper.treeToValue(p,Passage.class));
        var schema=mapper.valueToTree(NarrativeEditResearch.schema(in,ps));
        assertThat(schema.at("/properties/edits/items/properties/paragraphId/enum")).isEqualTo(mapper.valueToTree(List.of("reading-unit-5-paragraph-1","reading-unit-6-paragraph-2")));
        assertThat(schema.at("/properties/edits/items/properties/sourceId/enum")).isEqualTo(mapper.valueToTree(List.of("section-27","section-31")));
    }
    @Test void preservesUnchangedTextAndUsesOriginalOffsetsForSeveralEdits() {
        var input=input("관찰했어요. 원인이 확정됐어요. 반복해서 확인했어요.");
        var result=NarrativeEditResearch.apply(mapper.valueToTree(Map.of("edits",List.of(edit("원인이 확정됐어요.","원인은 아직 몰라요."),edit("반복해서","세 번")))),input,passages);
        assertThat(result.at("/reading-unit-1/paragraphs/0/text").asText()).isEqualTo("관찰했어요. 원인은 아직 몰라요. 세 번 확인했어요.");
        assertThat(result.at("/reading-unit-1/title").asText()).isEqualTo("제목 보존");
        assertThat(input.at("/draft/reading-unit-1/paragraphs/0/text").asText()).contains("확정됐어요");
    }
    @Test void distinguishesMissingAndAmbiguousDraftSpansWithoutLoggingContent() {
        var in=input("원인 원인 확정");
        for(var pair:List.of(List.of("없는 민감한 문구","EDIT_OLD_TEXT_MISSING"),List.of("원인","EDIT_OLD_TEXT_AMBIGUOUS"))) {
            var out=mapper.valueToTree(Map.of("edits",List.of(edit(pair.get(0),"대체"))));
            assertThatThrownBy(()->NarrativeEditResearch.apply(out,in,passages)).isInstanceOfSatisfying(ReaderValidationFailure.class,e->{
                assertThat(e.reason).isEqualTo(pair.get(1));assertThat(e.location).isEqualTo("/edits/0/oldText");
                assertThat(e.getMessage()).doesNotContain("민감한","원인 원인");
            });
        }
    }
    @Test void rejectsAmbiguousOverlappingMissingAndForgedEdits() {
        var input=input("원인 원인 확정");
        for(var list:List.of(List.of(edit("원인","몰라요")),List.of(edit("없음","몰라요")),List.of(edit("원인 원인","관찰"),edit("원인 확정","미정"))))
            assertThatThrownBy(()->NarrativeEditResearch.apply(mapper.valueToTree(Map.of("edits",list)),input,passages)).isInstanceOf(ReaderValidationFailure.class);
        var forged=new HashMap<>(edit("확정","미정"));forged.put("sourceQuote","없는 근거");
        assertThatThrownBy(()->NarrativeEditResearch.apply(mapper.valueToTree(Map.of("edits",List.of(forged))),input,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void questionGuidedRepairCannotEditWithoutADiagnosedTarget() {
        var input=(com.fasterxml.jackson.databind.node.ObjectNode)input("원인이 확정됐어요.");
        input.putArray("questionGaps");
        assertThat(mapper.valueToTree(NarrativeEditResearch.schema(input,passages)).at("/properties/edits/maxItems").asInt(-1)).isZero();
        var output=mapper.valueToTree(Map.of("edits",List.of(edit("확정됐어요","미정이에요"))));
        assertThatThrownBy(()->NarrativeEditResearch.apply(output,input,passages)).isInstanceOf(ReaderValidationFailure.class);
        assertThat(NarrativeEditResearch.apply(mapper.valueToTree(Map.of("edits",List.of())),input,passages)).isEqualTo(input.path("draft"));
        ((com.fasterxml.jackson.databind.node.ArrayNode)input.path("questionGaps")).add(mapper.valueToTree(Map.of(
            "questionId","cause","question","원인은 확인됐는가?","sourceAnswer","모름","paragraphId","reading-unit-1-paragraph-1",
            "sourceId","section-1","sourceQuote","관찰했지만 원인은 몰라요.")));
        assertThat(NarrativeEditResearch.apply(output,input,passages).at("/reading-unit-1/paragraphs/0/text").asText()).isEqualTo("원인이 미정이에요.");
        ((com.fasterxml.jackson.databind.node.ObjectNode)input.path("questionGaps").get(0)).put("sourceQuote","거짓 인용");
        assertThatThrownBy(()->NarrativeEditResearch.input(input,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void scopedReviewKeepsFullContextButRejectsEditsOutsideAssignedUnit() {
        var passages=List.of(new Passage("section-1","p","첫 내용"),new Passage("section-2","p","둘째 내용"));
        var input=mapper.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId","section-1"),Map.of("endSourceId","section-2")),
            "reviewUnitIds",List.of("reading-unit-2"),"draft",Map.of(
                "reading-unit-1",Map.of("title","첫째","paragraphs",List.of(Map.of("sourceIds",List.of("section-1"),"text","첫 내용"))),
                "reading-unit-2",Map.of("title","둘째","paragraphs",List.of(Map.of("sourceIds",List.of("section-2"),"text","둘째 오류"))))));
        var data=NarrativeEditResearch.input(input,passages);
        assertThat(((JsonNode)data.get("draft")).path("reading-unit-1").path("paragraphs").get(0).path("text").asText()).isEqualTo("첫 내용");
        assertThat(NarrativeRevisionResearch.targets(input,passages)).containsOnlyKeys("reading-unit-2-paragraph-1");
        assertThat(mapper.valueToTree(data.get("units")).size()).isEqualTo(2);
        assertThat(mapper.valueToTree(NarrativeEditResearch.schema(input,passages))
            .at("/properties/edits/items/properties/paragraphId/enum")).isEqualTo(mapper.valueToTree(List.of("reading-unit-2-paragraph-1")));
        assertThat(input.at("/draft/reading-unit-2/paragraphs/0").has("paragraphId")).isFalse();
        var edit=new HashMap<String,Object>(Map.of("paragraphId","reading-unit-2-paragraph-1","sourceId","section-2","sourceQuote","둘째 내용","issue","내용 불일치","oldText","오류","newText","내용"));
        var result=NarrativeEditResearch.apply(mapper.valueToTree(Map.of("edits",List.of(edit))),input,passages);
        assertThat(result.path("reading-unit-1")).isEqualTo(input.path("draft").path("reading-unit-1"));
        assertThat(result.at("/reading-unit-2/paragraphs/0/text").asText()).isEqualTo("둘째 내용");
        edit.put("paragraphId","reading-unit-1-paragraph-1");edit.put("sourceId","section-1");edit.put("sourceQuote","첫 내용");edit.put("oldText","첫");
        assertThatThrownBy(()->NarrativeEditResearch.apply(mapper.valueToTree(Map.of("edits",List.of(edit))),input,passages)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void rejectsEmptyUnknownDuplicateAndWrongShapeScope() {
        for(var scope:List.<JsonNode>of(mapper.valueToTree(List.of()),mapper.valueToTree(List.of("reading-unit-9")),mapper.valueToTree(List.of("reading-unit-1","reading-unit-1")),mapper.valueToTree("reading-unit-1"))) {
            var input=(com.fasterxml.jackson.databind.node.ObjectNode)input("원인은 몰라요.");input.set("reviewUnitIds",scope);
            assertThatThrownBy(()->NarrativeRevisionResearch.targets(input,passages)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
}
