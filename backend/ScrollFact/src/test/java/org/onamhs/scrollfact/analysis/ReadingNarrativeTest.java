package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReadingNarrative.*;

class ReadingNarrativeTest {
    final List<Passage> passages=List.of(new Passage("s1","#one","관찰"),new Passage("s2","#two","조건"),new Passage("s3","#three","계획"),new Passage("comment-1","#comment","댓글"));
    @Test void groupsWithoutReplacingOriginalAnchorsAndCopiesReferences() {
        var refs=new ArrayList<>(List.of("s2","s1"));
        var units=ReadingNarrative.validate(List.of(new Draft("s2","관찰과 조건",List.of(new Paragraph(refs,"조건 아래 관찰했어요."))),new Draft("s3","계획",List.of(new Paragraph(List.of("s3"),"다음 계획이에요.")))),passages);
        refs.clear();
        assertThat(units.get(0).sourceIds()).containsExactly("s1","s2");
        assertThat(units.get(0).paragraphs().get(0).sourceIds()).containsExactly("s1","s2");
        assertThat(passages.get(0).selector()).isEqualTo("#one");
        assertThat(units.get(1).text()).isEqualTo("다음 계획이에요.");
    }
    @Test void rejectsOmissionsForeignReferencesAndCommentsInBody() {
        for(var refs:List.of(List.of("s1"),List.of("s1","s2","comment-1"),List.of("s1","s2","s2")))
            assertThatThrownBy(()->ReadingNarrative.validate(List.of(new Draft("s3","제목",List.of(new Paragraph(refs,"설명")))),passages)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->ReadingNarrative.validate(List.of(new Draft("s2","제목",List.of(new Paragraph(List.of("s1","s2"),"설명")))),passages)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void emptyBodyAllowsNoUnitsAndNoInvalidEmptyEnum() {
        var onlyComments=List.of(passages.get(3));
        assertThat(ReadingNarrative.validate(List.of(),onlyComments)).isEmpty();
        assertThat(ReadingNarrative.schema(onlyComments)).containsEntry("maxItems",0);
        assertThat(ReadingNarrative.schema(onlyComments).toString()).doesNotContain("enum=[]");
    }
    @Test void wireGrammarDoesNotGrowWithDocumentLengthButLocalCoverageStillApplies() {
        var many=java.util.stream.IntStream.rangeClosed(1,200).mapToObj(i->new Passage("s"+i,"#p"+i,"원문 "+i)).toList();
        assertThat(ReadingNarrative.schema(many)).isEqualTo(ReadingNarrative.schema(List.of(passages.get(0))));
        assertThatThrownBy(()->ReadingNarrative.validate(List.of(new Draft("s200","제목",List.of(new Paragraph(List.of("s1","invented"),"설명")))),many)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void distinguishesReferenceFailuresWithoutLoggingSourceOrModelText() {
        var cases=List.of(
            new Paragraph(List.of("s1"),"민감한 모델 설명"),
            new Paragraph(List.of("s1","s2","s2"),"민감한 모델 설명"),
            new Paragraph(List.of("s1","s2","s3"),"민감한 모델 설명"),
            new Paragraph(List.of("s1","s2","private-token-unknown"),"민감한 모델 설명")
        );
        var reasons=List.of("NARRATIVE_MISSING_REFERENCE","NARRATIVE_DUPLICATE_REFERENCE","NARRATIVE_REFERENCE_OUTSIDE_UNIT","NARRATIVE_UNKNOWN_REFERENCE");
        for(int i=0;i<cases.size();i++) {
            var first=new Draft("s2","첫 단위",List.of(cases.get(i)));
            var second=new Draft("s3","다음 단위",List.of(new Paragraph(List.of("s3"),"계획")));
            final String reason=reasons.get(i);
            assertThatThrownBy(()->ReadingNarrative.validate(List.of(first,second),passages))
                .isInstanceOfSatisfying(ReaderValidationFailure.class,e->{
                    assertThat(e.reason).isEqualTo(reason);
                    assertThat(e.location).startsWith("/readingUnits/0/paragraphs");
                    assertThat(e.getMessage()).doesNotContain("민감한 모델 설명","private-token-unknown");
                });
        }
    }
    @Test void repairKeepsDocumentScopeWhenDiagnosingAnOutOfUnitReference() {
        var drafts=List.of(
            new Draft("s2","첫 단위",List.of(new Paragraph(List.of("s1","s2","s3"),"설명"))),
            new Draft("s3","다음 단위",List.of(new Paragraph(List.of("s3"),"계획")))
        );
        var repair=ReadingNarrativeRepair.prepare(drafts,passages);
        assertThat(repair.targets()).hasSize(1);
        assertThat(repair.targets().get(0).validationReason()).isEqualTo("NARRATIVE_REFERENCE_OUTSIDE_UNIT");
        assertThat(repair.targets().get(0).sourceIds()).containsExactly("s1","s2");
    }
}
