package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class CodeContextTest {
    @Test void preservesCodeIndentationAndLinesWithoutInventingParagraphsOrChangingSelectors() {
        var page=new HtmlParser().parse("<article><h2>설정 예시</h2><p>설정 파일에 다음을 적습니다.</p><pre><code>[resolver]\nincompatible-rust-versions = \"fallback\"\n  # 들여쓰기 보존</code></pre><p>  적용 후  다시 실행합니다. </p></article>","https://example.org/post");
        assertThat(page.passages()).hasSize(3);
        assertThat(page.passages().get(1).text()).isEqualTo("[resolver]\nincompatible-rust-versions = \"fallback\"\n  # 들여쓰기 보존");
        assertThat(page.passages().get(1).selector()).isEqualTo("html > body > article > pre");
        assertThat(page.passages().get(2).text()).isEqualTo("적용 후 다시 실행합니다.");
        assertThat(page.context().headings().get("section-2")).containsExactly("설정 예시");
    }
    @Test void syntaxHighlightingDoesNotDuplicateOrNormalizeCode() {
        var page=new HtmlParser().parse("<article><pre><code><span>if ready:</span>\n    <span>run()</span>\n    done()</code></pre></article>","https://example.org/post");
        assertThat(page.passages()).hasSize(1);
        assertThat(page.passages().get(0).text()).isEqualTo("if ready:\n    run()\n    done()");
    }
}
