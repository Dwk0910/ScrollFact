package org.onamhs.scrollfact.analysis;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.jsoup.Jsoup;

class NavigationChromeTest {
    String languageChoices="<li><a href='/en/guide' lang='en'>English</a></li><li><a href='/ko/guide' lang='ko'>한국어</a></li><li><span lang='fr'>français</span></li>";
    @Test void languageMenusAreExcludedWithoutSiteSelectorsAndSourceAnchorsStayExact() {
        for(String label:new String[]{"language-switcher","product-languages-list","locales"}) {
            String html="<main><ul class='"+label+"'>"+languageChoices+"</ul><p lang='ko'>계정 소유자만 변경할 수 있습니다.</p><p lang='en'>Guests cannot change it.</p></main>";
            var page=new HtmlParser().parseOriginal(html,"https://arbitrary.example/guide");
            assertThat(page.passages()).extracting(p->p.text()).containsExactly("계정 소유자만 변경할 수 있습니다.","Guests cannot change it.");
            var dom=Jsoup.parse(html);page.passages().forEach(p->assertThat(dom.select(p.selector()).text()).isEqualTo(p.text()));
        }
    }
    @Test void languageAttributesAndLabelsDoNotEraseAuthoredListsOrCitations() {
        for(String html:new String[]{
            "<ul>"+languageChoices+"</ul>",
            "<ul class='languages' role='doc-bibliography'>"+languageChoices+"</ul>",
            "<ul class='languages'>"+languageChoices.replace("</a></li>","</a> applies to adults.</li>")+"</ul>",
            "<ul class='languages'>"+languageChoices.replace("lang='ko'","lang='en'")+"</ul>",
            "<blockquote><ul class='languages'>"+languageChoices+"</ul></blockquote>",
            "<ul class='languages'>"+languageChoices.replace("href='/en/guide'","href='#evidence'")+"</ul>"}) {
            var dom=Jsoup.parse(html);assertThat(NavigationChrome.isChrome(dom.selectFirst("ul"))).isFalse();
            assertThat(new HtmlParser().parseOriginal(html,"https://arbitrary.example/guide").passages()).isNotEmpty();
        }
    }
    @Test void languageTaggedResourcesForDifferentPagesRemainAuthoredContent() {
        for(String alternative:new String[]{"/ko/eligibility","https://other.example/ko/guide","/ko/guide?topic=exceptions"}) {
            String html="<main><ul class='language-list'>"+languageChoices.replace("/ko/guide",alternative)+"</ul></main>";
            var page=new HtmlParser().parseOriginal(html,"https://arbitrary.example/guide");
            assertThat(page.passages()).extracting(p->p.text()).containsExactly("English","한국어","français");
        }
    }
    @Test void headingIndexIsNotProseButEvidenceLinksAndExplanationsRemain() {
        String html="""
            <main><ul><li><a href='#a'>Sharing</a><ul><li><a href='#b'>Limits</a></li></ul></li></ul>
            <h2 id='a'>Sharing</h2><p>Sharing is available.</p>
            <h3 id='b'>Limits</h3><p id='e'>Only owners can share.</p>
            <ul><li><a href='#a'>Sharing</a> requires approval.</li><li><a href='#b'>Limits</a></li></ul>
            <ul><li><a href='#e'>Evidence</a></li><li><a href='#b'>Limits</a></li></ul></main>
            """;
        var result=new HtmlParser().parseOriginal(html,"https://example.org");
        assertThat(result.passages()).extracting(p->p.text()).containsExactly("Sharing is available.","Only owners can share.","Sharing requires approval.","Limits","Evidence","Limits");
    }
    @Test void ambiguousHeadingDestinationsAndBibliographyAreNeverAssumedToBeIndex() {
        for(String extra:new String[]{"<h2 id='a'>A</h2>",""}) {
            var dom=Jsoup.parse("<ul role='doc-bibliography'><li><a href='#a'>A</a></li><li><a href='#b'>B</a></li></ul><h2 id='a'>A</h2><h2 id='b'>B</h2>"+extra);
            assertThat(NavigationChrome.isChrome(dom.selectFirst("ul"))).isFalse();
            if(!extra.isEmpty()){dom.selectFirst("ul").removeAttr("role");assertThat(NavigationChrome.isChrome(dom.selectFirst("ul"))).isFalse();}
        }
    }
    @Test void excludesDatedRecommendationPairsButRetainsAuthoredRelatedWork() {
        String cards="""
            <div><a href='/a'>Other A</a></div><div><time datetime='2025-01-01'>January 1, 2025</time> Summary A</div>
            <div><a href='/b'>Other B</a></div><div><span class='publication-date'>Feb. 2, 2025</span> Summary B</div>
            <div><a href='/c'>Other C</a></div><div><time datetime='2025-03-03'>March 3, 2025</time> Summary C</div>
            """;
        var dom=Jsoup.parse("<main><p>Only mice were tested.</p><div id='recommended-articles'>"+cards+"</div></main>");
        assertThat(NavigationChrome.isChrome(dom.getElementById("recommended-articles"))).isTrue();
        var page=new HtmlParser().parseOriginal(dom.outerHtml(),"https://arbitrary.example/research");
        assertThat(page.passages()).extracting(p->p.text()).containsExactly("Only mice were tested.");
        dom.getElementById("recommended-articles").append("<p>These studies have different populations.</p>");
        assertThat(NavigationChrome.isChrome(dom.getElementById("recommended-articles"))).isFalse();
        dom.getElementById("recommended-articles").append("<p><a href='/e'>Another headline</a></p><p><a href='/f'>Evidence</a> applies only to adults.</p>");
        var filtered=new HtmlParser().parseOriginal(dom.outerHtml(),"https://arbitrary.example/research");
        assertThat(filtered.passages()).extracting(p->p.text()).containsExactly("Only mice were tested.","These studies have different populations.","Evidence applies only to adults.");
        dom.getElementById("recommended-articles").attr("role","doc-bibliography");
        assertThat(NavigationChrome.isChrome(dom.getElementById("recommended-articles"))).isFalse();
        assertThat(new HtmlParser().parseOriginal(dom.outerHtml(),"https://arbitrary.example/research").passages()).hasSize(10);
    }
    @Test void navigationClassRequiresPureLinksAndKeepsExplanatoryListItems() {
        var page=new HtmlParser().parseOriginal("""
            <main><ul class='nav'><li><a href='/a'>A</a></li><li><a href='/b'>B</a></li></ul>
            <ul class='nav'><li><a href='/c'>C</a> applies only to mice.</li><li><a href='/d'>D</a> was not replicated.</li></ul></main>
            ""","https://other.example/research");
        assertThat(page.passages()).extracting(p->p.text()).containsExactly("C applies only to mice.","D was not replicated.");
    }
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
