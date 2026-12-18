package org.onamhs.scrollfact.analysis;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class MainLandmarkScopeTest {
    private final HtmlParser parser=new HtmlParser();
    @Test void announcementOutsideMainCannotReplaceBodyAndNestedFootnotes() {
        String announcement="공지 내용입니다. ".repeat(50);
        var page=parser.parseOriginal("<article><p>"+announcement+"</p></article><main><h1>본문</h1><p>공유할 수 있지만 조건을 따라야 합니다.</p><ol><li>작성자를 표시합니다.</li><li>추가 제한을 걸지 않습니다.</li></ol><article><h2>각주</h2><p>제공된 작성자 정보가 있을 때 함께 기재합니다.</p></article></main>","https://example.org/read");
        assertThat(page.passages()).extracting(p->p.text()).containsExactly("공유할 수 있지만 조건을 따라야 합니다.","작성자를 표시합니다.","추가 제한을 걸지 않습니다.","제공된 작성자 정보가 있을 때 함께 기재합니다.");
        assertThat(page.passages()).allMatch(p->p.selector().contains("main"));
    }
    @Test void roleMainIsSupportedAndHiddenMainCannotStealScope() {
        var page=parser.parseOriginal("<main hidden><p>숨은 글입니다.</p></main><article><p>다른 안내입니다.</p></article><div role='main'><p>지금 읽는 글입니다.</p><article><p>이어지는 해설입니다.</p></article></div>","https://example.org/read");
        assertThat(page.passages()).extracting(p->p.text()).containsExactly("지금 읽는 글입니다.","이어지는 해설입니다.");
    }
    @Test void explicitAuthoredWrapperInsideMainRetainsPriority() {
        String body="작성자의 본문은 각자의 관점을 읽고 근거를 비교하는 방법을 설명합니다. ".repeat(4);
        var page=parser.parseOriginal("<div class='post-content'><p>밖의 홍보 글입니다. "+"홍보 ".repeat(40)+"</p></div><main><p>사이트 소개입니다.</p><div class='article-body'><p>"+body+"</p></div><p>다른 글 안내입니다.</p></main>","https://example.org/read");
        assertThat(page.passages()).hasSize(1);assertThat(page.passages().get(0).text()).isEqualTo(body.trim());
    }
    @Test void emptyMainDoesNotHideStandaloneArticle() {
        var page=parser.parseOriginal("<main><nav>메뉴</nav></main><article><p>별도의 본문이 여기 있습니다.</p></article>","https://example.org/read");
        assertThat(page.passages()).extracting(p->p.text()).containsExactly("별도의 본문이 여기 있습니다.");
    }
}
