package org.onamhs.scrollfact.analysis;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class QuotedTextContextTest {
    @Test void keepsCommentQuotationSeparateFromWritersOwnPositionWithoutChangingText() {
        var page = new HtmlParser().parse("""
            <article><p>예약 취소 논의</p></article>
            <div class='comment'><div class='comment-body'>
              <blockquote>취소 규칙을 없애야 한다.</blockquote>
              <p>이 주장에는 동의하지 않습니다. 이번 취소는 실수지만 규칙은 필요합니다.</p>
              <blockquote hidden>감춘 내용</blockquote>
            </div></div>
            """, "https://example.com/discussion");
        assertThat(page.comments()).hasSize(1);
        assertThat(page.comments().get(0).text()).isEqualTo("취소 규칙을 없애야 한다.\n\n이 주장에는 동의하지 않습니다. 이번 취소는 실수지만 규칙은 필요합니다.");
        assertThat(page.context().quotations()).containsExactly(new SourceQuotation("comment-1", "취소 규칙을 없애야 한다."));
        assertThat(page.comments().get(0).selector()).contains("div");
    }

    @Test void handlesBodyFragmentsInlineQuotesAndNestedQuotesUsingOnlyExtractedText() {
        var page = new HtmlParser().parse("""
            <article><p>안내</p><blockquote>첫 인용<br><br>둘째 인용</blockquote>
              <p>담당자는 <q>다시 확인하겠다</q>고 말했다.</p>
              <p>인용 영역 밖의 설명.</p>
            </article>
            """, "https://example.com/article");
        var byId = new HashMap<String, String>();
        page.passages().forEach(p -> byId.put(p.id(), p.text()));
        assertThat(page.context().quotations()).extracting(SourceQuotation::text)
            .contains("첫 인용", "둘째 인용", "다시 확인하겠다")
            .doesNotContain("안내", "인용 영역 밖의 설명.");
        page.context().quotations().forEach(q -> assertThat(byId.get(q.sourceId())).contains(q.text()));
        assertThatThrownBy(() -> page.context().quotations().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test void hiddenAndUnextractedTextDoesNotBecomeQuotationEvidence() {
        var page = new HtmlParser().parse("""
            <article><p>본문</p><p>보이는 <q>인용<span style='display:none'>감춘 말</span></q></p></article>
            <aside><blockquote>광고</blockquote></aside>
            """, "https://example.com/article");
        assertThat(page.context().quotations()).extracting(SourceQuotation::text)
            .doesNotContain("광고", "감춘 말");
    }
}
