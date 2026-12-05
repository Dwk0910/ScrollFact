package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
class SourceLineLayoutResearchTest {
    @Test void preservesEveryCharacterAndUtf16Offset() {
        String text="## 😀\r\n - Name: sample\n\n - Other value\rlast";var rows=SourceLineLayoutResearch.lines(text);
        assertThat(rows.stream().map(x->(String)x.get("raw")).reduce("",String::concat)).isEqualTo(text);
        int next=0;for(var row:rows){assertThat(row.get("startUtf16")).isEqualTo(next);next=(int)row.get("endUtf16");assertThat(text.substring((int)row.get("startUtf16"),next)).isEqualTo(row.get("raw"));}
        assertThat(next).isEqualTo(text.length());assertThat(SourceLineLayoutResearch.lines("")).isEmpty();
    }
    @Test void preservesSeparateItemsWithoutGuessingTheirSemanticOwnership() {
        var rows=SourceLineLayoutResearch.lines(" - Browser [e.g. chrome]\n - Version latest\n");
        assertThat(rows).hasSize(2);assertThat(rows).allSatisfy(x->assertThat(x.get("marker")).isEqualTo("list_marker"));
        assertThat(rows.get(0).get("raw")).isEqualTo(" - Browser [e.g. chrome]\n");
        assertThat(rows.get(1).get("raw")).isEqualTo(" - Version latest\n");
    }
    @Test void doesNotTreatCodeOrMismatchedFencesAsProseLists() {
        var rows=SourceLineLayoutResearch.lines("````js\n- code\n```\n~~~\n````\n- prose\n");
        assertThat(rows.stream().map(x->x.get("marker")).toList()).containsExactly("fence_start","code","code","code","fence_end","list_marker");
        assertThat(SourceLineLayoutResearch.lines("~~~\n# code").get(1).get("marker")).isEqualTo("code");
    }
    @Test void onlyAddsLayoutForOwnedCleanSources() {
        var m=new ObjectMapper();var input=m.valueToTree(Map.of("secretAnnotation","gold","passages",List.of(Map.of("id","p1","text","- a\n- b"),Map.of("id","p2","text","not owned")),"candidates",List.of(Map.of("id","a","text","a","sourceIds",List.of("p1")))));
        var clean=SourceLineLayoutResearch.input(input,m,true);
        assertThat(clean.has("secretAnnotation")).isFalse();assertThat(clean.at("/sourceLineLayout/sources").size()).isEqualTo(1);
        assertThat(clean.at("/sourceLineLayout/sources/p2").isMissingNode()).isTrue();
        assertThat(SourceLineLayoutResearch.input(input,m,false)).isEqualTo(SourceFidelityResearch.input(input,m));
    }
}
