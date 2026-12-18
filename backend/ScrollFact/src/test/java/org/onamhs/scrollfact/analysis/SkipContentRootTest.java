package org.onamhs.scrollfact.analysis;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class SkipContentRootTest {
    private final String url="https://unrelated.example/guide?view=full";
    private final HtmlParser parser=new HtmlParser();
    private String body(String id) {
        return "<div id='"+id+"'><h2>Visitor guidance</h2>"
            +"<p>Visits are free of charge, but an advance reservation is required for admission.</p>"
            +"<section><h3>Groups</h3><p>Groups can visit on weekdays only.</p>"
            +"<ul><li>Apply before the previous day.</li><li>Bring the reservation confirmation.</li></ul></section>"
            +"<section><h3>Adult research visits</h3><p>A separate approved application permits an adult research visit.</p></section>"
            +"<table><tr><th>Group size</th><td>Fewer than ten people</td></tr></table>"
            +"<figure><img src='/map.png'><figcaption>Use the east entrance for the reserved visit.</figcaption></figure></div>";
    }
    @Test void explicitSkipMenuSelectsWholeReadingRegionWithoutChangingDomSelectors() {
        String html="<ul class='skip_menu'><li><a href='#menu'>메뉴 바로가기</a></li>"
            +"<li><a href='#arbitrary-body'>본문 바로가기</a></li></ul>"
            +"<div class='site-header'><div id='menu'><a href='/home'>Site navigation</a></div></div>"+body("arbitrary-body")
            +"<div class='site-footer'><a href='/policy'>Site policy</a></div>";
        var dom=Jsoup.parse(html,url);String before=dom.outerHtml();
        assertThat(SkipContentRoot.find(dom)).isSameAs(dom.getElementById("arbitrary-body"));
        assertThat(dom.outerHtml()).isEqualTo(before);
        var page=parser.parseOriginal(html,url);
        assertThat(page.passages()).extracting(p->p.text()).containsExactly(
            "Visits are free of charge, but an advance reservation is required for admission.",
            "Groups can visit on weekdays only.","Apply before the previous day.","Bring the reservation confirmation.",
            "A separate approved application permits an adult research visit.","Group size","Fewer than ten people",
            "Use the east entrance for the reserved visit.");
        for(var passage:page.passages()) {
            assertThat(dom.select(passage.selector())).hasSize(1);
            assertThat(dom.selectFirst(passage.selector()).text()).isEqualTo(passage.text());
        }
        assertThat(page.images()).hasSize(1);
        assertThat(page.context().headings().get("section-5")).containsExactly("Visitor guidance","Adult research visits");
    }
    @Test void sameDocumentEncodedFragmentAndAccessibleLabelAreSupported() {
        String html="<a class='skip-link' aria-label='Skip to main content' href='"+url+"#reading%3Aregion'>Go</a>"+body("reading:region");
        assertThat(SkipContentRoot.find(Jsoup.parse(html,url)).id()).isEqualTo("reading:region");
    }
    @Test void ordinaryTableOfContentsCannotDeclareMainContent() {
        var doc=Jsoup.parse("<a href='#reading'>본문 바로가기</a>"+body("reading"),url);
        assertThat(SkipContentRoot.find(doc)).isNull();
    }
    @Test void ambiguousDisjointSkipTargetsPreserveBothBodies() {
        String html="<div class='skip-links'><a href='#first'>Skip to content</a><a href='#second'>Skip to content</a></div>"
            +body("first")+body("second");
        assertThat(SkipContentRoot.find(Jsoup.parse(html,url))).isNull();
        assertThat(parser.parseOriginal(html,url).passages().stream().filter(p->p.text().startsWith("Visits are free"))).hasSize(2);
    }
    @Test void remoteDifferentQueryEmptyMalformedAndDuplicateTargetsAreRejected() {
        for(String href:new String[]{"https://other.example/guide?view=full#reading","?view=short#reading","#","#%ZZ"})
            assertThat(SkipContentRoot.find(Jsoup.parse("<a class='skip-link' href='"+href+"'>Skip to content</a>"+body("reading"),url))).isNull();
        assertThat(SkipContentRoot.find(Jsoup.parse("<a class='skip-link' href='#reading'>Skip to content</a>"+body("reading")+"<div id='reading'>Duplicate</div>",url))).isNull();
    }
    @Test void hiddenTargetsAndSmallParagraphJumpsAreNotWholeReadingRegions() {
        assertThat(SkipContentRoot.find(Jsoup.parse("<a class='skip-link' href='#reading'>Skip to content</a><div hidden>"+body("reading")+"</div>",url))).isNull();
        assertThat(SkipContentRoot.find(Jsoup.parse("<a class='skip-link' href='#reading'>Skip to content</a><p id='reading'>A short jump.</p>",url))).isNull();
    }
    @Test void existingMainWinsAndPreservesProseOutsideSkipTarget() {
        String html="<a class='skip-link' href='#reading'>Skip to content</a><main>"+body("reading")+"<p>Another condition outside the jump target.</p></main>";
        assertThat(parser.parseOriginal(html,url).passages()).extracting(p->p.text()).contains("Another condition outside the jump target.");
    }
    @Test void anotherAuthoredSectionOrCitedNotePreventsNarrowing() {
        for(String sibling:new String[]{"<section><p>Another independently authored condition.</p></section>","<div role='doc-footnote'>An exception cited by the original.</div>"}) {
            String html="<a class='skip-link' href='#reading'>Skip to content</a>"+body("reading")+sibling;
            assertThat(SkipContentRoot.find(Jsoup.parse(html,url))).isNull();
            assertThat(parser.parseOriginal(html,url).passages()).extracting(p->p.text()).anyMatch(t->t.contains("authored condition")||t.contains("exception cited"));
        }
    }
    @Test void ordinaryOutsideParagraphAndDivConditionsPreventNarrowing() {
        for(String sibling:new String[]{"<p>예약 취소는 출발 전까지만 가능합니다.</p>","<div>추가 신청에는 보호자 동의가 필요합니다.</div>","<div><span>추가 신청에는 보호자 동의가 필요합니다.</span></div>"}) {
            String html="<a class='skip-link' href='#reading'>Skip to content</a>"+body("reading")+sibling;
            assertThat(SkipContentRoot.find(Jsoup.parse(html,url))).isNull();
            assertThat(parser.parseOriginal(html,url).passages()).extracting(p->p.text())
                .anyMatch(t->t.contains("예약 취소는")||t.contains("추가 신청에는"));
        }
        String ancestorText="<div>추가 신청에는 보호자 동의가 필요합니다.<a class='skip-link' href='#reading'>Skip to content</a>"+body("reading")+"</div>";
        assertThat(SkipContentRoot.find(Jsoup.parse(ancestorText,url))).isNull();
        assertThat(parser.parseOriginal(ancestorText,url).passages()).extracting(p->p.text()).anyMatch(t->t.contains("추가 신청에는"));
    }
    @Test void onlyExplicitSiteChromeIsExemptAndAuthoredNotesOverrideIt() {
        String start="<a class='skip-link' href='#reading'>Skip to content</a>"+body("reading");
        String chrome="<div class='site-header'><p>Official website</p></div><div class='footer_wrap'><p>Copyright information</p></div>";
        assertThat(SkipContentRoot.find(Jsoup.parse(start+chrome,url))).isNotNull();
        for(String authored:new String[]{"<div role='doc-footnote'>A cited exception.</div>","<div role='doc-bibliography'>Source list.</div>","<article>Another authored part.</article>"}) {
            assertThat(SkipContentRoot.find(Jsoup.parse(start+"<div class='footer_wrap'>"+authored+"</div>",url))).isNull();
        }
        assertThat(SkipContentRoot.find(Jsoup.parse(start+"<div class='decorative-banner'><p>Another rule without a semantic container.</p></div>",url))).isNull();
    }
}
