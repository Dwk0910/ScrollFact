package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class TableContextTest {
    @Test void projectionAndNarrativeRequestKeepOnlyCompleteTables() throws Exception {
        var page=new HtmlParser().parseOriginal("<!--scrollfact-dom-v1--><article><table><tr><th rowspan='2' colspan='1'>대상</th><td>등록 필요</td></tr><tr><td>주말 제외</td></tr></table><p>별도 안내</p></article>","https://example.org/table");
        var mapper=new ObjectMapper();
        assertThat(page.context().tables()).hasSize(1);
        assertThat(page.context().tables().get(0).rows().get(0).get(0).rowSpan()).isEqualTo("2");
        assertThat(page.context().forSourceIds(java.util.Set.of("section-1","section-2")).tables()).isEmpty();
        assertThat(page.context().forSourceIds(java.util.Set.of("section-1","section-2","section-3")).tables()).hasSize(1);
        var old=mapper.readValue("{}",AnalysisModels.DocumentContext.class);
        assertThat(old.tables()).isEmpty();
        assertThat(mapper.valueToTree(old).has("tables")).isFalse();
        var input=new AnalysisModels.EvaluationInput(new AnalysisModels.DocumentInfo("https://example.org/table","표"),page.passages(),java.util.List.of(),java.util.List.of(),p->{},page.context());
        var reader=new GeminiNarrativeReader("test","gemini-3-test",GeminiReader.endpoint("gemini-3-test"),mapper,
            new GeminiCaller(new GeminiCallPolicy(2,4,1000,2000,1000,0,100000,1)));
        var request=mapper.readTree(reader.request(input));
        var data=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        assertThat(data.path("context").path("tables")).hasSize(1);
        assertThat(data.at("/context/tables/0/rows/0/0/header").asBoolean()).isTrue();
        assertThatThrownBy(()->page.context().tables().get(0).rows().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test void nestedAndHiddenTablesDoNotMixCellOwnership() {
        var page=new HtmlParser().parseOriginal("<article><table><tr><td>바깥<table><tr><th>안쪽</th><td>조건</td></tr></table></td><td hidden>숨김</td></tr></table></article>","https://example.org/table");
        assertThat(page.context().tables()).hasSize(2);
        var outer=page.context().tables().get(0);var inner=page.context().tables().get(1);
        assertThat(outer.sourceIds()).containsExactly("section-1");
        assertThat(outer.rows().get(0)).hasSize(1);
        assertThat(outer.rows().get(0).get(0).sourceIds()).containsExactly("section-1");
        assertThat(inner.sourceIds()).containsExactly("section-2","section-3");
    }
    @Test void tableKeepsHeaderAndCellOwnershipWithoutChangingPassages() {
        var page=new HtmlParser().parseOriginal("<article><table><thead><tr><th>대상</th><th>조건</th></tr></thead><tbody><tr><th scope='row'>학생</th><td><p>등록 필요</p><p>주말 제외</p></td></tr><tr><th>주민</th><td></td></tr></tbody></table></article>","https://example.org/table");
        var data=new ObjectMapper().valueToTree(page.context());
        assertThat(data.path("tables")).hasSize(1);
        assertThat(data.at("/tables/0/rows/1/1/sourceIds")).hasSize(2);
        assertThat(data.at("/tables/0/rows/1/0/scope").asText()).isEqualTo("row");
        assertThat(data.at("/tables/0/rows/2/1/sourceIds")).isEmpty();
        assertThat(page.passages()).extracting(AnalysisModels.Passage::text).containsExactly("대상","조건","학생","등록 필요","주말 제외","주민");
    }
}
