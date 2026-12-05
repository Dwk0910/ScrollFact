package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class NarrativeTemporalScopeResearchTest {
    @Test void actualOutputExposesCrossSourceDatesButNotSameDateWrongEvent() throws Exception {
        var m=new com.fasterxml.jackson.databind.ObjectMapper();
        try(var stream=getClass().getResourceAsStream("/narrative-literal/b517-scope.json")) {
            var f=m.readTree(stream);var ps=Arrays.asList(m.treeToValue(f.path("passages"),Passage[].class));
            var us=Arrays.asList(m.treeToValue(f.path("readingUnits"),ReadingNarrative.Unit[].class));
            var hints=NarrativeTemporalScopeResearch.audit(us,ps);
            assertThat(hints).anyMatch(h->h.unitId().equals("reading-unit-1")&&h.literal().equals("23일까지")&&h.otherSourceIds().contains("section-14"));
            assertThat(hints).anyMatch(h->h.unitId().equals("reading-unit-2")&&h.literal().equals("2024년")&&h.otherSourceIds().contains("section-8"));
            assertThat(hints).noneMatch(h->h.unitId().equals("reading-unit-4")); // Date retained, event shifted: deliberately NOT certified.
            String path=System.getenv("SCROLLFACT_TEMPORAL_AUDIT_OUTPUT");
            if(path!=null)java.nio.file.Files.writeString(java.nio.file.Path.of(path),m.writerWithDefaultPrettyPrinter().writeValueAsString(Map.of(
                "scopeHints",hints,"existingMissingHints",NarrativeLiteralAudit.missing(us,ps),"semanticAccuracyCertified",false)));
        }
    }
    @Test void unicodeSpacingAndMultipleReferencesAreHandledWithoutFalseCrossSourceClaim() {
        var ps=List.of(new Passage("a","p","2025년 발표"),new Passage("b","p","2월 23일까지"));
        var u=new ReadingNarrative.Unit("u",List.of("a","b"),"제목",List.of(new ReadingNarrative.Paragraph(List.of("a","b"),"2025년 2월\u202f23일까지")));
        assertThat(NarrativeTemporalScopeResearch.audit(List.of(u),ps)).isEmpty();
        var bad=new ReadingNarrative.Unit("u",List.of("a"),"제목",u.paragraphs());
        assertThatThrownBy(()->NarrativeTemporalScopeResearch.audit(List.of(bad),ps)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void validRelativeDateParaphraseRemainsAReviewHintNotAnError() {
        var ps=List.of(new Passage("a","p","내달 2일"));
        var u=new ReadingNarrative.Unit("u",List.of("a"),"제목",List.of(new ReadingNarrative.Paragraph(List.of("a"),"다음 달 2일")));
        assertThat(NarrativeTemporalScopeResearch.audit(List.of(u),ps)).singleElement().satisfies(h->{
            assertThat(h.kind()).isEqualTo("surface_not_found_requires_review");assertThat(h.otherSourceIds()).isEmpty();
        });
    }
}
