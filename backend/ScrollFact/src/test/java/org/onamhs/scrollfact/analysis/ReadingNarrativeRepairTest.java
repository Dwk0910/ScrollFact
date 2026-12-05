package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReadingNarrative.*;
class ReadingNarrativeRepairTest {
    final List<Passage> body=List.of(new Passage("s1","#one","도입"),new Passage("s2","#two","관찰"),new Passage("s3","#three","조건"));
    final Draft good=new Draft("s1","원래 제목",List.of(new Paragraph(List.of("s1"),"정상 해설은 그대로 남아요.")));
    final Draft bad=new Draft("s3","관찰과 조건",List.of(new Paragraph(List.of("s2"),"조건을 빠뜨렸어요.")));
    @Test void actualB547CoverageRepairCannotFixPreservedInventedYears() throws Exception {
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
        com.fasterxml.jackson.databind.JsonNode fixture;
        try(var stream=getClass().getResourceAsStream("/research-regressions/b547-structural-not-semantic.json")) {
            fixture=mapper.readTree(stream);
        }
        var passages=Arrays.asList(mapper.treeToValue(fixture.path("passages"),Passage[].class));
        var drafts=Arrays.asList(mapper.treeToValue(fixture.path("draft"),Draft[].class));
        var plan=ReadingNarrativeRepair.prepare(drafts,passages);
        var target=plan.targets().get(0);
        assertThat(target.editableParagraphIndexes()).isEmpty();
        assertThat(target.uncoveredSourceIds()).containsExactly("section-7","section-8","section-9");
        // Manual source copies isolate structural behavior without spending an API call.
        var additions=passages.stream().filter(p->target.uncoveredSourceIds().contains(p.id()))
            .map(p->new Paragraph(List.of(p.id()),p.text())).toList();
        var repaired=plan.apply(List.of(new ReadingNarrativeRepair.Replacement(target.unitId(),List.of(),additions)),passages);
        assertThat(repaired.get(0).paragraphs().subList(0,4)).isEqualTo(drafts.get(0).paragraphs());
        assertThat(repaired.get(0).text()).contains("2024년 1월부터 2월까지","2023년 11월 24일");
        assertThat(passages.stream().map(Passage::text).toList()).noneMatch(t->t.contains("2023년"));
    }
    @Test void missingSourceAddsContentWithoutRewritingAnyExistingParagraphOrTitle() {
        var plan=ReadingNarrativeRepair.prepare(List.of(good,bad),body);
        assertThat(plan.targets()).extracting(ReadingNarrativeRepair.Target::unitId).containsExactly("reading-unit-2");
        assertThat(plan.targets().get(0).editableParagraphIndexes()).isEmpty();
        assertThat(plan.targets().get(0).uncoveredSourceIds()).containsExactly("s3");
        var result=plan.apply(List.of(new ReadingNarrativeRepair.Replacement("reading-unit-2",List.of(),List.of(new Paragraph(List.of("s3"),"조건도 살펴봐요.")))),body);
        assertThat(result.get(0).paragraphs()).isEqualTo(good.paragraphs());
        assertThat(result.get(1).title()).isEqualTo(bad.title());
        assertThat(result.get(1).paragraphs().get(0)).isEqualTo(bad.paragraphs().get(0));
        assertThat(result.get(1).sourceIds()).containsExactly("s2","s3");
        assertThatThrownBy(()->plan.apply(List.of(),body)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->plan.apply(List.of(new ReadingNarrativeRepair.Replacement("reading-unit-2",List.of(new ReadingNarrativeRepair.ParagraphEdit(0,List.of())),List.of())),body)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void editsOnlyInvalidParagraphAndRejectsCrossUnitAndDuplicateEdits() {
        var local=new Paragraph(List.of("s2"),"수치 82.3%와 조건은 그대로 남아요.");
        var invalid=new Paragraph(List.of("s1","s3"),"단위를 넘은 설명이에요.");
        var draft=new Draft("s3","기존 제목",List.of(local,invalid));
        var plan=ReadingNarrativeRepair.prepare(List.of(good,draft),body);
        assertThat(plan.targets().get(0).editableParagraphIndexes()).containsExactly(1);
        var edit=new ReadingNarrativeRepair.ParagraphEdit(1,List.of(new Paragraph(List.of("s3"),"이 단위의 조건이에요.")));
        var result=plan.apply(List.of(new ReadingNarrativeRepair.Replacement("reading-unit-2",List.of(edit),List.of())),body);
        assertThat(result.get(1).paragraphs().get(0)).isEqualTo(local);
        assertThat(result.get(1).paragraphs().get(1).text()).isEqualTo("이 단위의 조건이에요.");
        assertThatThrownBy(()->plan.apply(List.of(new ReadingNarrativeRepair.Replacement("reading-unit-2",List.of(edit,edit),List.of())),body)).isInstanceOf(ReaderValidationFailure.class);
        var outside=new ReadingNarrativeRepair.ParagraphEdit(1,List.of(invalid));
        assertThatThrownBy(()->plan.apply(List.of(new ReadingNarrativeRepair.Replacement("reading-unit-2",List.of(outside),List.of())),body)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void deletingAnInvalidParagraphMustStillCoverEverySource() {
        var draft=new Draft("s3","제목",List.of(new Paragraph(List.of("unknown"),"잘못된 참조")));
        var plan=ReadingNarrativeRepair.prepare(List.of(good,draft),body);
        var deletion=new ReadingNarrativeRepair.ParagraphEdit(0,List.of());
        assertThatThrownBy(()->plan.apply(List.of(new ReadingNarrativeRepair.Replacement("reading-unit-2",List.of(deletion),List.of())),body)).isInstanceOf(ReaderValidationFailure.class);
        var result=plan.apply(List.of(new ReadingNarrativeRepair.Replacement("reading-unit-2",List.of(deletion),List.of(new Paragraph(List.of("s2","s3"),"관찰과 조건이에요.")))),body);
        assertThat(result.get(1).paragraphs()).hasSize(1);
    }
    @Test void wireSchemaCannotSelectProtectedParagraphIndexes() {
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
        var missing=ReadingNarrativeRepair.prepare(List.of(good,bad),body);
        var schema=mapper.valueToTree(ReadingNarrativeRepair.schema(missing));
        assertThat(schema.at("/properties/repairs/items/properties/edits/maxItems").asInt(-1)).isZero();
        assertThat(schema.at("/properties/repairs/items/properties/additions/minItems").asInt(-1)).isEqualTo(1);
        var invalid=new Draft("s3","제목",List.of(new Paragraph(List.of("s2"),"보존"),new Paragraph(List.of("unknown"),"수정")));
        var plan=ReadingNarrativeRepair.prepare(List.of(good,invalid),body);
        var indices=mapper.valueToTree(ReadingNarrativeRepair.schema(plan)).at("/properties/repairs/items/properties/edits/items/properties/paragraphIndex/enum");
        assertThat(indices.toString()).isEqualTo("[1]");
    }
    @Test void invalidBoundariesAreNeverRepairedByGuessingAnOriginalLocation() {
        assertThatThrownBy(()->ReadingNarrativeRepair.prepare(List.of(good),body)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->ReadingNarrativeRepair.prepare(List.of(new Draft("unknown","제목",good.paragraphs())),body)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void repairEchoBeforeProtectedParagraphDoesNotDuplicateOrMoveOriginal() {
        var protectedParagraph=new Paragraph(List.of("s3"),"원래 조건을 그대로 남겨요.");
        var draft=new Draft("s3","제목",List.of(new Paragraph(List.of("unknown"),"수정 대상"),protectedParagraph));
        var plan=ReadingNarrativeRepair.prepare(List.of(good,draft),body);
        var repaired=new Paragraph(List.of("s2"),"새로 보완한 관찰이에요.");
        var edit=new ReadingNarrativeRepair.ParagraphEdit(0,List.of(repaired,protectedParagraph));
        var result=plan.apply(List.of(new ReadingNarrativeRepair.Replacement("reading-unit-2",List.of(edit),List.of(repaired,protectedParagraph))),body);
        assertThat(result.get(1).paragraphs()).containsExactly(repaired,protectedParagraph);
        assertThat(result.get(1).title()).isEqualTo(draft.title());
    }
    @Test void equalTextWithDifferentReferencesAndDifferentTextWithEqualReferencesRemain() {
        var existing=new Paragraph(List.of("s2"),"조건을 확인해요.");
        var draft=new Draft("s3","제목",List.of(existing));
        var sameText=new Paragraph(List.of("s3"),existing.text());
        var otherText=new Paragraph(List.of("s2"),"같은 원문에 대한 다른 설명이에요.");
        var plan=ReadingNarrativeRepair.prepare(List.of(good,draft),body);
        var result=plan.apply(List.of(new ReadingNarrativeRepair.Replacement("reading-unit-2",List.of(),List.of(sameText,otherText))),body);
        assertThat(result.get(1).paragraphs()).containsExactly(existing,sameText,otherText);
    }
    @Test void savedNasaRepairKeepsProtectedTextAndRemovesOnlyExactGeneratedEcho() throws Exception {
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
        com.fasterxml.jackson.databind.JsonNode fixture;
        try(var stream=getClass().getResourceAsStream("/research-regressions/nasa-repair-echo.json")) {
            fixture=mapper.readTree(stream);
        }
        var passages=Arrays.asList(mapper.treeToValue(fixture.get("passages"),Passage[].class));
        var drafts=Arrays.asList(mapper.treeToValue(fixture.get("drafts"),Draft[].class));
        var plan=ReadingNarrativeRepair.prepare(drafts,passages);
        for(var model:List.of("31","35")) {
            var repairs=Arrays.asList(mapper.treeToValue(fixture.get("repairs"+model),ReadingNarrativeRepair.Replacement[].class));
            var result=plan.apply(repairs,passages);
            assertThat(result.get(1).paragraphs()).hasSize(2);
            assertThat(result.get(1).paragraphs().get(1)).isEqualTo(drafts.get(1).paragraphs().get(1));
            assertThat(result.get(0).paragraphs().subList(0,2)).isEqualTo(drafts.get(0).paragraphs());
            assertThat(result.get(0).paragraphs().get(2).sourceIds()).contains("section-4");
            assertThat(result).extracting(Unit::title).containsExactlyElementsOf(drafts.stream().map(Draft::title).toList());
            assertThat(result.stream().flatMap(u->u.sourceIds().stream()).toList())
                .containsExactlyElementsOf(passages.stream().map(Passage::id).toList());
        }
    }
}
