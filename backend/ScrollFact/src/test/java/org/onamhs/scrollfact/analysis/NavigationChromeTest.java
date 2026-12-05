package org.onamhs.scrollfact.analysis;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.jsoup.Jsoup;

class NavigationChromeTest {
    @Test void excludesExplicitRolesAndMenuActionsButKeepsShortSeparateSections() {
        String html="""
            <div role='navigation'><p>사이트 이동</p><img src='/menu.png'></div>
            <div class='tab_menu_box'><ul><li><a href='/notice'>공지</a></li><li onclick="location.href='/info'">안내</li></ul></div>
            <section><h2>신청</h2><p>회원만 가능.</p></section>
            <section><h2>예외</h2><p>예약 시 연장 불가.</p></section>
            <div role='contentinfo'><p>계정 정보</p></div>
            """;
        for(String url:new String[]{"https://one.example/guide","https://two.example/help"}) {
            var result=new HtmlParser().parseOriginal(html,url);
            assertThat(result.passages()).extracting(p->p.text()).containsExactly("회원만 가능.","예약 시 연장 불가.");
            assertThat(result.images()).isEmpty();assertThat(result.sourceUrls()).isEmpty();
            var dom=Jsoup.parse(html);
            result.passages().forEach(p->assertThat(dom.select(p.selector()).text()).isEqualTo(p.text()));
        }
    }
    @Test void keepsLinkedReferencesAndMenuNamedExplanatoryContent() {
        String html="""
            <section><p>참고 자료</p><ul><li><a href='/a'>자료 A</a></li><li><a href='/b'>자료 B</a></li></ul></section>
            <div class='menu'><p>식단 안내</p><ul><li>채식</li><li>일반식</li></ul></div>
            <div class='menu'><ul><li><a href='/c'>설정</a>에서 조건을 확인하세요.</li><li><a href='/d'>결과</a>는 별도로 확인하세요.</li></ul></div>
            """;
        var page=new HtmlParser().parseOriginal(html,"https://example.org");
        assertThat(page.passages()).hasSize(8);
        assertThat(page.sourceUrls()).hasSize(4);
    }
    @Test void doesNotInferNavigationFromArbitraryHandlersOrPartialClassWords() {
        String html="""
            <div class='menu'><ul><li onclick='explain()'>조건 A</li><li onclick='explain()'>조건 B</li></ul></div>
            <div class='submenuArticle'><ul><li><a href='/a'>근거 A</a></li><li><a href='/b'>근거 B</a></li></ul></div>
            """;
        assertThat(new HtmlParser().parseOriginal(html,"https://example.org").passages()).hasSize(4);
    }
}
