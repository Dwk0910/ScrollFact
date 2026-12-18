package org.onamhs.scrollfact.analysis;

import static org.assertj.core.api.Assertions.*;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

class ArticleScopeTest {
    @Test void underscoreBodyMarkersExcludePageChromeAndRecommendationImagesOnAnyHost() {
        for(String marker:java.util.List.of("_article_body","_article_content","__post_body","entry-content")) {
            String html="<main><nav><p>서비스 메뉴</p></nav><section class='"+marker+"'><p>본문 첫 문단</p><figure><img src='/actual.jpg'><figcaption>본문 사진 설명</figcaption></figure><p>마지막 발언도 보존합니다.</p></section><aside><p>추천 뉴스</p><img src='/recommend.jpg'></aside></main>";
            for(String host:java.util.List.of("https://one.example/news","https://two.example/post")) {
                for(String source:java.util.List.of(html,"<!--scrollfact-dom-v1-->"+Jsoup.parse(html).outputSettings(new org.jsoup.nodes.Document.OutputSettings().syntax(org.jsoup.nodes.Document.OutputSettings.Syntax.xml)).outerHtml())) {
                    var result=parser.parseOriginal(source,host);
                    assertThat(result.passages()).extracting(p->p.text()).containsExactly("본문 첫 문단","본문 사진 설명","마지막 발언도 보존합니다.");
                    assertThat(result.images()).extracting(i->i.url()).containsExactly(java.net.URI.create(host).resolve("/actual.jpg").toString());
                }
            }
        }
    }

    @Test void discoversAllImagesWithoutRejectingOrTruncatingLongIllustratedGuides() {
        var html=new StringBuilder("<main><p>Before illustrations</p>");
        for(int i=0;i<25;i++)html.append("<figure><img src='/image-").append(i).append(".png' alt='Figure ").append(i).append("'><figcaption>Condition ").append(i).append("</figcaption></figure>");
        html.append("<p>Final exception must remain.</p></main>");
        for(var page:java.util.List.of(parser.parseOriginal(html.toString(),url),parser.parse(html.toString(),url))) {
            assertThat(page.images()).hasSize(25);
            assertThat(page.images().get(24).caption()).isEqualTo("Condition 24");
            assertThat(page.passages()).extracting(p->p.text()).contains("Condition 24","Final exception must remain.");
            var dom=Jsoup.parse(html.toString(),url);
            page.images().forEach(img->assertThat(dom.select(img.selector()).attr("abs:src")).isEqualTo(img.url()));
        }
    }
    private final HtmlParser parser = new HtmlParser();
    private final String url = "https://www.newspim.com/news/view/20261102000423";

    @Test void semanticBodyExcludesSurroundingMenusWithoutChangingSelectors() {
        String menus = "<li><a href='https://example.org/menu'>메뉴</a></li>".repeat(240);
        String html = "<body><div><ul>" + menus + "</ul></div><section itemprop='articleBody'>"
            + "<div><p>기사 첫 문단</p>"
            + "<p>기사 둘째 문단 <a href='https://example.org/evidence'>근거</a></p></div>"
            + "</section></body>";
        var result = parser.parse(html, url);
        assertThat(result.passages()).hasSize(2);
        assertThat(result.sourceUrls()).containsExactly("https://example.org/evidence");
        var original = Jsoup.parse(html);
        for (var passage : result.passages()) {
            assertThat(original.select(passage.selector())).hasSize(1);
            assertThat(original.select(passage.selector()).text()).isEqualTo(passage.text());
        }
    }

    @Test void relatedWidgetMovedInsideBodyBySiteScriptIsNotArticleContent() {
        String widget = "<div class='arbitrary-widget'><ul>"
            + java.util.stream.IntStream.range(0, 5).mapToObj(i -> "<li><a href='https://example.org/related/" + i + "'>충분히 긴 다른 기사 제목과 안내</a><span>2026.11.23</span></li>").collect(java.util.stream.Collectors.joining())
            + "</ul></div>";
        String html = "<div><p>원문 앞부분</p>" + widget + "<p>원문 뒷부분</p></div>";
        var result = parser.parse(html, url);
        assertThat(result.passages()).extracting(p -> p.text()).containsExactly("원문 앞부분", "원문 뒷부분");
        assertThat(result.sourceUrls()).isEmpty();
        var original = Jsoup.parse(html);
        for (var passage : result.passages())
            assertThat(original.select(passage.selector()).text()).isEqualTo(passage.text());
    }

    @Test void semanticArticleBodyWinsOverSurroundingPageAndHiddenContainers() {
        String html = "<div><li>사이트 메뉴</li>" + "<li>다른 글</li>".repeat(230) + "</div>"
            + "<article hidden><p>숨겨진 기사</p></article><main><article><div itemprop='articleBody'>"
            + "<p>본문 하나</p><blockquote><p>인용 본문</p></blockquote></div></article></main>";
        assertThat(parser.parse(html, "https://example.com/news").passages())
            .extracting(p -> p.text()).containsExactly("본문 하나", "인용 본문");
    }

    @Test void longActualArticleStillFailsRatherThanTruncating() {
        assertThatThrownBy(() -> parser.parse("<article>" + "<p>실제 본문</p>".repeat(201) + "</article>", url))
            .isInstanceOf(ApiFailure.class);
        assertThat(parser.parse("<article>" + "<p>실제 본문</p>".repeat(200) + "</article>", url).passages()).hasSize(200);
    }

    @Test void originalReadingPreservesLongListsAndTablesAsIndividuallyLinkedSources() {
        var html=new StringBuilder("<article><p>본문 시작</p><ol>");
        var expected=new java.util.ArrayList<String>();expected.add("본문 시작");
        for(int i=1;i<=210;i++) {String text="목록 조건 "+i;html.append("<li>").append(text).append("</li>");expected.add(text);}
        html.append("</ol><table>");
        for(int i=1;i<=60;i++) {String text="표 제한 "+i;html.append("<tr><td>").append(text).append("</td></tr>");expected.add(text);}
        html.append("</table><p>본문 끝</p></article>");expected.add("본문 끝");
        var page=parser.parseOriginal(html.toString(),url);var dom=Jsoup.parse(html.toString());
        assertThat(page.passages()).extracting(p->p.text()).containsExactlyElementsOf(expected);
        assertThat(page.passages()).extracting(p->p.id()).doesNotHaveDuplicates();
        for(var passage:page.passages())assertThat(dom.select(passage.selector()).text()).isEqualTo(passage.text());
        assertThat(page.context().lists()).hasSize(1);
        assertThat(page.context().lists().get(0).sourceIds()).hasSize(210);
    }
    @Test void originalReadingLimitsStillRejectWholeInputRatherThanDroppingSources() {
        assertThat(parser.parseOriginal("<article>"+"<p>원문</p>".repeat(1000)+"</article>",url).passages()).hasSize(1000);
        assertThatThrownBy(()->parser.parseOriginal("<article>"+"<p>원문</p>".repeat(1001)+"</article>",url)).isInstanceOf(ApiFailure.class);
        assertThatThrownBy(()->parser.parseOriginal("<article><p>"+"가".repeat(200001)+"</p></article>",url)).isInstanceOf(ApiFailure.class);
    }

    @Test void mainFallbackAndPlainDocumentRemainSupported() {
        assertThat(parser.parse("<div><li>메뉴</li></div><main><p>본문</p></main>", url).passages())
            .extracting(p -> p.text()).containsExactly("본문");
        assertThat(parser.parse("<p>본문</p><p>끝</p>", url).passages()).hasSize(2);
    }

    @Test void citationsListsAndShortParagraphsAreNotDiscardedForHavingLinks() {
        String rows = java.util.stream.IntStream.range(0, 4).mapToObj(i ->
            "<li><a href='https://example.org/paper/" + i + "'>근거 문헌 제목</a></li>")
            .collect(java.util.stream.Collectors.joining());
        String html = "<article><p>짧은 도입</p><ol>" + rows + "</ol><p>짧은 결론</p></article>";
        var result = parser.parse(html, "https://another.example/article");
        assertThat(result.passages()).hasSize(6);
        assertThat(result.sourceUrls()).hasSize(4);
    }

    @Test void identicalStructureWorksOnUnrelatedHostsAndWithoutSiteSpecificIds() {
        String html = "<main><article><section itemprop='articleBody'><p>첫 문단</p><p>둘째 문단</p></section></article></main>";
        var expected = parser.parse(html, "https://one.example/news").passages();
        assertThat(parser.parse(html, "https://two.example/story").passages()).isEqualTo(expected);
    }

    @Test void blankLineParagraphsKeepInlineTextAndStableParentAnchors() {
        String html = "<article><p>첫 <b>문단</b><br>한 줄<br> \n<br/>둘째 문단<br><br><br>셋째 문단</p></article>";
        for (String host : new String[]{"https://one.example", "https://two.example"}) {
            var passages = parser.parse(html, host).passages();
            assertThat(passages).extracting(p -> p.text()).containsExactly("첫 문단 한 줄", "둘째 문단", "셋째 문단");
            for (int i = 0; i < 3; i++) assertThat(passages.get(i).selector()).endsWith("::sf-paragraph(" + i + ")");
        }
        assertThat(parser.parse("<article><p>주소<br>다음 줄</p></article>", url).passages()).hasSize(1);
        assertThatThrownBy(() -> parser.parse("<article><p>" + "문단<br><br>".repeat(201) + "</p></article>", url)).isInstanceOf(ApiFailure.class);
    }

    @Test void onlyStandaloneContactMetadataIsRemoved() {
        var passages = parser.parse("<article><p>짧은 본문</p><p>신청은 help@example.org로 보내 달라고 말했다.</p><p>홍길동 기자 writer@example.org</p><p>writer@example.org</p></article>", url).passages();
        assertThat(passages).extracting(p -> p.text()).containsExactly("짧은 본문", "신청은 help@example.org로 보내 달라고 말했다.");
    }

    @Test void directTextArticleDoesNotFallBackToNavigationLinks() {
        String links = java.util.stream.IntStream.range(0, 70).mapToObj(i ->
            "<div><a href='https://example.org/menu/" + i + "'>탐색 메뉴</a></div>").collect(java.util.stream.Collectors.joining());
        String html = "<body>" + links + "<article>첫 <strong>본문</strong><br><br>둘째 문단<br><br>셋째 문단</article></body>";
        for (String host : new String[]{"https://one.example", "https://two.example"}) {
            var page = parser.parse(html, host);
            assertThat(page.passages()).extracting(p -> p.text()).containsExactly("첫 본문", "둘째 문단", "셋째 문단");
            assertThat(page.sourceUrls()).isEmpty();
        }
    }

    @Test void browserDomPreservesTextAfterScriptInsertedBlockInsideParagraph() {
        String xml = "<!--scrollfact-dom-v1--><html xmlns='http://www.w3.org/1999/xhtml'><body><article><p>앞 문단<br/><br/>"
            + "<span><div><p><a href='https://example.org/ad'>홍보 바로가기&gt;</a></p></div></span>"
            + "마지막 이사장은 “끝까지 지원하겠다”고 말했다.<br/><br/>writer@example.org</p></article></body></html>";
        var page = parser.parse(xml, "https://unrelated.example/story");
        assertThat(page.passages()).extracting(p -> p.text()).containsExactly("앞 문단", "마지막 이사장은 “끝까지 지원하겠다”고 말했다.");
        assertThat(page.sourceUrls()).isEmpty();
        assertThat(page.passages().get(1).selector()).contains("article > p::sf-paragraph");
    }

    @Test void actualSourceBudgetStillRejectsInsteadOfSilentlyDroppingEvidence() {
        String links = java.util.stream.IntStream.range(0, 41).mapToObj(i ->
            "<a href='https://example.org/evidence/" + i + "'>근거 " + i + "</a>").collect(java.util.stream.Collectors.joining());
        assertThatThrownBy(() -> parser.parse("<article><p>본문의 인용 자료 " + links + "</p></article>", url))
            .isInstanceOf(ApiFailure.class).hasMessageContaining("본문에 연결된 출처");
    }

    @Test void optionalEtnewsBlankLineRegression() throws Exception {
        String path = System.getenv("SCROLLFACT_ETNEWS_HTML");
        org.junit.jupiter.api.Assumptions.assumeTrue(path != null);
        var passages = parser.parse(java.nio.file.Files.readString(java.nio.file.Path.of(path)), "https://www.etnews.com/20261103000313").passages();
        assertThat(passages).hasSize(10);
        assertThat(passages.get(3).text()).contains("도전", "성장", "상상");
        assertThat(passages.get(8).text()).contains("3000만원");
        assertThat(passages.get(9).text()).contains("정우성");
    }

    @Test void optionalDownloadedRegressionPage() throws Exception {
        String path = System.getenv("SCROLLFACT_TEST_HTML");
        org.junit.jupiter.api.Assumptions.assumeTrue(path != null);
        String html = java.nio.file.Files.readString(java.nio.file.Path.of(path));
        var original = Jsoup.parse(html);
        var result = parser.parse(html, url);
        assertThat(result.passages()).isNotEmpty().hasSizeLessThan(200);
        assertThat(result.passages()).allSatisfy(p -> {
            var node = original.selectFirst(p.selector());
            assertThat(node).isNotNull();
            assertThat(node.closest("#stockNewsBox")).isNull();
            assertThat(node.text()).isEqualTo(p.text());
        });
        System.out.println("NEWS_SITE_REGRESSION pageCandidates=" + original.select("p, li, blockquote").size()
            + " bodyPassages=" + result.passages().size() + " bodyCharacters="
            + result.passages().stream().mapToInt(p -> p.text().length()).sum() + " sources=" + result.sourceUrls().size());
    }
}
