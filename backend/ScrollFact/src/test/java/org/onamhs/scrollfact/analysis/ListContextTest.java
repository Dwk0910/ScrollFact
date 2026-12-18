package org.onamhs.scrollfact.analysis;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ListContextTest {
    @Test void multiParagraphItemsKeepTheirOwnOutcomeAndNestedItemsStaySeparate() {
        var page=new HtmlParser().parseOriginal("""
            <article><ol><li><p>Borrower cancels.</p><p>Borrower receives a credit.</p>
            <ul><li><p>Special plan.</p><p>No credit.</p></li></ul></li>
            <li><p>Host cancels.</p><p>Guest receives a refund.</p></li></ol></article>
            ""","https://example.org/items");
        var lists=page.context().lists();
        assertThat(lists.get(0).items()).containsExactly(java.util.List.of("section-1","section-2"),java.util.List.of("section-5","section-6"));
        assertThat(lists.get(1).items()).containsExactly(java.util.List.of("section-3","section-4"));
        assertThat(page.context().forSourceIds(java.util.Set.of("section-2","section-5","section-6")).lists().get(0).items())
            .containsExactly(java.util.List.of("section-2"),java.util.List.of("section-5","section-6"));
        assertThatThrownBy(()->lists.get(0).items().get(0).clear()).isInstanceOf(UnsupportedOperationException.class);
    }
    @Test void nestedListRelationshipsSurviveNarrativeProjectionWithoutInventingMissingParents() throws Exception {
        var page=new HtmlParser().parseOriginal("""
          <article><ol><li>대여 조건<ul><li>신청 후 승인<ol><li>추가 확인</li></ol></li></ul></li></ol>
          <ul><li>독립 안내</li></ul></article>
          ""","https://example.org/nested");
        var lists=page.context().lists();
        assertThat(lists).extracting(AnalysisModels.SourceList::parentListId).containsExactly("","list-1","list-2","");
        assertThat(page.context().forSourceIds(java.util.Set.of("section-1","section-3")).lists())
            .extracting(AnalysisModels.SourceList::parentListId).containsExactly("","");
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
        var old=mapper.readValue("{\"id\":\"a\",\"kind\":\"ul\",\"sourceIds\":[\"s1\"],\"precedingSourceId\":\"\"}",AnalysisModels.SourceList.class);
        assertThat(old.parentListId()).isEmpty();
        assertThat(old.items()).isEmpty();
        assertThat(mapper.valueToTree(old).has("items")).isFalse();
        assertThat(mapper.valueToTree(old).has("parentListId")).isFalse();
        var input=new AnalysisModels.EvaluationInput(new AnalysisModels.DocumentInfo("https://example.org/nested","목록"),page.passages(),java.util.List.of(),java.util.List.of(),p->{},page.context());
        var reader=new GeminiNarrativeReader("test","gemini-3-test",GeminiReader.endpoint("gemini-3-test"),mapper,
            new GeminiCaller(new GeminiCallPolicy(2,4,1000,2000,1000,0,100000,1)));
        var request=mapper.readTree(reader.request(input));
        var data=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        assertThat(data.at("/context/lists/2/parentListId").asText()).isEqualTo("list-2");
        assertThat(page.passages()).extracting(AnalysisModels.Passage::text).containsExactly("대여 조건","신청 후 승인","추가 확인","독립 안내");
    }
    @Test void retainsDistinctListMembershipAndPrecedingTextWithoutChangingSourceBlocks() {
        var page=new HtmlParser().parse("""
            <article><h2>서비스 안내</h2><p>기본 제공 항목</p><ul><li>열람</li><li>검색</li></ul>
            <p>다음 항목은 신청이 필요합니다.</p><ul><li>대출</li><li>보관</li></ul><p>끝</p></article>
            ""","https://example.org/policy");
        assertThat(page.passages()).extracting(AnalysisModels.Passage::text).containsExactly("기본 제공 항목","열람","검색","다음 항목은 신청이 필요합니다.","대출","보관","끝");
        assertThat(page.context().lists()).hasSize(2);
        assertThat(page.context().lists().get(0).sourceIds()).containsExactly("section-2","section-3");
        assertThat(page.context().lists().get(0).precedingSourceId()).isEqualTo("section-1");
        assertThat(page.context().lists().get(1).sourceIds()).containsExactly("section-5","section-6");
        assertThat(page.context().lists().get(1).precedingSourceId()).isEqualTo("section-4");
        assertThatThrownBy(()->page.context().lists().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
    @Test void listWithoutDirectTextPredecessorDoesNotInventOne() {
        var page=new HtmlParser().parse("<article><h2>항목</h2><ol><li>A</li><li>B<ul><li>C</li></ul></li></ol></article>","https://example.org/list");
        assertThat(page.context().lists()).hasSize(2);
        assertThat(page.context().lists().get(0).precedingSourceId()).isEmpty();
        assertThat(page.context().lists().get(0).kind()).isEqualTo("ol");
        assertThat(page.context().lists().get(1).sourceIds()).containsExactly("section-3");
    }
}
