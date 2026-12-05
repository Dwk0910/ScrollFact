package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ReadingUnitAuditTest {
    @Test void doesNotAcceptNumericSubstringsAsPreservedValues() {
        for(var pair:List.of(new String[]{"3.3","13.3"},new String[]{"2일","12일"},
                new String[]{"82.3%","182.3%"},new String[]{"3","3.3"},
                new String[]{"3.3","3.3.1"},new String[]{"3","1.3"})) {
            var source=List.of(new Passage("section-1","#a",pair[0]));
            var unit=new ReadingUnitContract.Unit("reading-unit-1",List.of("section-1"),"값",pair[1]);
            assertThat(ReadingUnitAudit.missingLiterals(List.of(unit),source))
                .as("%s must not be found inside %s",pair[0],pair[1]).hasSize(1);
        }
    }
    @Test void allowsPunctuationAndKoreanSuffixesAroundExactNumber() {
        var source=List.of(new Passage("section-1","#a","3.3부터 2일 기준 82.3%다."));
        var unit=new ReadingUnitContract.Unit("reading-unit-1",List.of("section-1"),"값",
            "설명이에요. **3.3**부터 적용돼요. 2일 기준으로 82.3%예요.");
        assertThat(ReadingUnitAudit.missingLiterals(List.of(unit),source)).isEmpty();
    }
    @Test void flagsMissingDateWithoutTreatingFormattingAsOmission() {
        var source=List.of(new Passage("section-1","#a","2일 기준 79조7,470억원이며 82.3%다."));
        var unit=new ReadingUnitContract.Unit("reading-unit-1",List.of("section-1"),"통계","**79조 7,470억 원**이며 82.3%예요.");
        assertThat(ReadingUnitAudit.missingLiterals(List.of(unit),source)).extracting(ReadingUnitAudit.Hint::literal).containsExactly("2일");
    }
    @Test void hintsDoNotRejectValidMeaningPreservingNumberWords() {
        var source=List.of(new Passage("section-1","#a","3회 관찰했다."));
        var unit=new ReadingUnitContract.Unit("reading-unit-1",List.of("section-1"),"관찰","세 번 관찰했어요.");
        // A reviewer must allow this equivalence. The heuristic intentionally returns a hint, not an error.
        assertThat(ReadingUnitAudit.missingLiterals(List.of(unit),source)).hasSize(1);
    }
}
