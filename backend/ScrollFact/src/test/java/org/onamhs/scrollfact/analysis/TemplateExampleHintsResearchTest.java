package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class TemplateExampleHintsResearchTest {
    @Test void distinguishesMissingValueAndExplicitValueWithoutInterpretingOtherLinesOrCode() {
        var source=new Passage("s1","#one","- Browser [e.g. chrome, safari]\r\n- Version latest\r\n장치 [예: 카메라, 휴대전화]: 기록장치 X\n운영체제: Ubuntu 24.04\n```text\nBrowser [e.g. chrome] Firefox\n```\n- OS [e.g. macOS] Linux");
        var hints=TemplateExampleHintsResearch.collect(List.of(source));
        assertThat(hints).hasSize(3);
        assertThat(hints.get(0).noValueAfterExample()).isTrue();
        assertThat(hints.get(0).label()).isEqualTo("Browser");
        assertThat(hints.get(1).followingText()).isEqualTo("기록장치 X");
        assertThat(hints.get(1).noValueAfterExample()).isFalse();
        assertThat(hints.get(2).followingText()).isEqualTo("Linux");
        assertThat(hints).allMatch(h->h.sourceId().equals("s1"));
        assertThat(source.selector()).isEqualTo("#one");
    }
}
