package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class NarrativeLiteralAuditTest {
    @Test void replaysActualArticleAndTechnicalIssueResponsesWithoutAnApiCall() throws Exception {
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
        for (var name : List.of("article","tui")) {
            try (var stream=getClass().getResourceAsStream("/narrative-literal/"+name+".json")) {
                var fixture=mapper.readTree(stream);
                var sources=Arrays.asList(mapper.treeToValue(fixture.path("passages"),Passage[].class));
                var units=Arrays.asList(mapper.treeToValue(fixture.path("readingUnits"),ReadingNarrative.Unit[].class));
                var hints=NarrativeLiteralAudit.missing(units,sources);
                if (name.equals("article")) assertThat(hints).anyMatch(h -> h.sourceId().equals("section-4")&&h.literal().equals("2일"));
                else assertThat(hints).extracting(NarrativeLiteralAudit.Hint::literal).contains("^18.2.0","^3.2.2");
            }
        }
    }
    private ReadingNarrative.Unit unit(ReadingNarrative.Paragraph... paragraphs) {
        return new ReadingNarrative.Unit("u1",List.of("p1","p2"),"제목",List.of(paragraphs));
    }
    @Test void findsDateAndVersionLossEvenWhenNumbersAppearInOtherSourceParagraph() {
        var sources=List.of(new Passage("p1","p","2일 기준, 버전 ^3.2.2 사용"),new Passage("p2","p","2일 발표"));
        var result=NarrativeLiteralAudit.missing(List.of(unit(
            new ReadingNarrative.Paragraph(List.of("p1"),"버전 3.2.2를 사용해요."),
            new ReadingNarrative.Paragraph(List.of("p2"),"2일 발표했고 ^3.2.2라고 해요."))),sources);
        assertThat(result).extracting(NarrativeLiteralAudit.Hint::literal).containsExactly("2일","^3.2.2");
        assertThat(result).allMatch(h -> h.sourceId().equals("p1"));
    }
    @Test void acceptsSplitLinkedExplanationsAndFormattingWithoutStrippingRangeOperators() {
        var sources=List.of(new Passage("p1","p","다음달 2일 버전 >=3.2.2 적용"));
        var result=NarrativeLiteralAudit.missing(List.of(unit(
            new ReadingNarrative.Paragraph(List.of("p1"),"**다음 달** 2일 적용해요."),
            new ReadingNarrative.Paragraph(List.of("p1"),"버전 `>=3.2.2`예요."))),sources);
        assertThat(result).isEmpty();
    }
    @Test void flagsMissingRelativeDayWithoutClaimingSemanticError() {
        var sources=List.of(new Passage("p1","p","연고점 다음날인 6월 23일"));
        var result=NarrativeLiteralAudit.missing(List.of(unit(
            new ReadingNarrative.Paragraph(List.of("p1"),"연고점을 기록한 6월 23일이에요."))),sources);
        assertThat(result).containsExactly(new NarrativeLiteralAudit.Hint("u1","p1","relative_day_surface","다음날"));
    }
    @Test void doesNotBorrowRelativeDayFromAnotherSourcesParagraph() {
        var sources=List.of(new Passage("p1","p","6월 23일부터 이날까지 집계했다."),new Passage("p2","p","이날까지 발표했다."));
        var result=NarrativeLiteralAudit.missing(List.of(unit(
            new ReadingNarrative.Paragraph(List.of("p1"),"6월 23일부터 집계했어요."),
            new ReadingNarrative.Paragraph(List.of("p2"),"이날까지 발표했어요."))),sources);
        assertThat(result).containsExactly(new NarrativeLiteralAudit.Hint("u1","p1","relative_day_surface","이날까지"));
    }
    @Test void relativeDayFormattingIsEquivalentButParaphrasesRemainReviewClues() {
        var sources=List.of(new Passage("p1","p","다음날인 6월 23일부터 이날까지 집계했다."));
        assertThat(NarrativeLiteralAudit.missing(List.of(unit(new ReadingNarrative.Paragraph(List.of("p1"),
            "**다음 날**인 6월 23일부터 `이날까지` 집계했어요."))),sources)).isEmpty();
        var paraphrase=NarrativeLiteralAudit.missing(List.of(unit(new ReadingNarrative.Paragraph(List.of("p1"),
            "이튿날인 6월 23일부터 이달 2일까지 집계했어요."))),sources);
        assertThat(paraphrase).extracting(NarrativeLiteralAudit.Hint::kind).containsOnly("relative_day_surface");
        assertThat(paraphrase).hasSize(2); // May be faithful: no semantic rejection is implied.
    }
    @Test void retainedSurfaceDoesNotProveCorrectEventOwnership() {
        var sources=List.of(new Passage("p1","p","접수 다음 날 발표했다."));
        assertThat(NarrativeLiteralAudit.missing(List.of(unit(new ReadingNarrative.Paragraph(List.of("p1"),
            "발표 다음 날 접수했어요."))),sources)).isEmpty(); // Same literal, reversed relation.
    }
}
