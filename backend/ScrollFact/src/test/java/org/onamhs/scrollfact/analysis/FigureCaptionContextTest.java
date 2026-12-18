package org.onamhs.scrollfact.analysis;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class FigureCaptionContextTest {
    @Test void preservesVisibleCaptionConditionsInDocumentOrderWithoutInventingImageText() {
        var page = new HtmlParser().parseOriginal("""
            <main><p>계정을 다시 사용할 수 있습니다.</p>
            <figure><a href="/image"><img src="/image.png" alt="그림의 대체 설명"></a>
            <figcaption><em>다만 이전 자료를 읽으려면</em> <a href="#key">복구 키</a>가 필요합니다.</figcaption></figure>
            <p id="key">복구 키는 미리 보관해야 합니다.</p></main>
            """, "https://example.test/article");
        assertThat(page.passages()).extracting(AnalysisModels.Passage::text).containsExactly(
            "계정을 다시 사용할 수 있습니다.", "다만 이전 자료를 읽으려면 복구 키가 필요합니다.", "복구 키는 미리 보관해야 합니다.");
        assertThat(page.passages().get(1).selector()).endsWith("figure > figcaption");
    }

    @Test void excludesHiddenAndNavigationCaptionsAndDoesNotDuplicateNestedProse() {
        var page = new HtmlParser().parseOriginal("""
            <nav><figure><figcaption>메뉴 그림</figcaption></figure></nav>
            <main><p>본문 시작입니다.</p>
            <figure hidden><figcaption>숨긴 설명</figcaption></figure>
            <figure><img src="/x.png"><figcaption><p>첫 조건입니다.</p><p>둘째 조건입니다.</p></figcaption></figure>
            <figure><figcaption aria-hidden="true">접근성 중복</figcaption></figure>
            <p>본문 끝입니다.</p></main>
            """, "https://example.test/article");
        assertThat(page.passages()).extracting(AnalysisModels.Passage::text).containsExactly(
            "본문 시작입니다.", "첫 조건입니다.", "둘째 조건입니다.", "본문 끝입니다.");
    }
}
