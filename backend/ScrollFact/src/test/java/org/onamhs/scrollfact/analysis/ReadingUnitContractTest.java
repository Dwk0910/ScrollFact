package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ReadingUnitContractTest {
    final List<Passage> passages=List.of(new Passage("section-1","#a","첫 문장."),new Passage("section-2","#b","이어지는 근거."),new Passage("section-3","#c","다른 쟁점."),new Passage("comment-1","#d","반대 의견"),new Passage("image-1","img","사진"));
    ReadingUnitContract.Draft d(String... ids) { return new ReadingUnitContract.Draft(List.of(ids),"묶음","관계에 대한 해설"); }
    @Test void preservesOriginalMappingAndAssignsDeterministicUnitIds() {
        var units=ReadingUnitContract.validate(List.of(d("section-1","section-2"),d("section-3")),passages);
        assertThat(units.get(0).id()).isEqualTo("reading-unit-1");
        assertThat(units.get(0).sourceIds()).containsExactly("section-1","section-2");
        assertThat(passages.get(1).selector()).isEqualTo("#b");
    }
    @Test void rejectsMissingDuplicateReorderedForeignAndMixedSources() {
        for(var units:List.of(List.of(d("section-1")),List.of(d("section-1","section-3"),d("section-2")),List.of(d("section-1","section-1","section-2","section-3")),List.of(d("section-1","section-2","section-3","comment-1")),List.of(d("imagined"))))
            assertThatThrownBy(()->ReadingUnitContract.validate(units,passages)).isInstanceOf(ReaderValidationFailure.class).hasMessageContaining("UNIT_COVERAGE");
    }
    @Test void allowsSingleParagraphAndEmptyBodyButNotEmptyExplanation() {
        assertThat(ReadingUnitContract.validate(List.of(),List.of())).isEmpty();
        assertThat(ReadingUnitContract.validate(List.of(d("section-1")),passages.subList(0,1))).hasSize(1);
        assertThatThrownBy(()->ReadingUnitContract.validate(List.of(new ReadingUnitContract.Draft(List.of("section-1"),"제목","")),passages.subList(0,1))).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void boundaryExpansionPreventsReorderingAndRequiresLastPassage() {
        var units=ReadingUnitContract.fromBoundaries(List.of(new ReadingUnitContract.Boundary("section-2","묶음","해설"),new ReadingUnitContract.Boundary("section-3","다음","해설")),passages);
        assertThat(units.get(0).sourceIds()).containsExactly("section-1","section-2");
        assertThatThrownBy(()->ReadingUnitContract.fromBoundaries(List.of(new ReadingUnitContract.Boundary("section-2","묶음","해설")),passages)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->ReadingUnitContract.fromBoundaries(List.of(new ReadingUnitContract.Boundary("section-2","묶음","해설"),new ReadingUnitContract.Boundary("section-1","역순","해설")),passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
