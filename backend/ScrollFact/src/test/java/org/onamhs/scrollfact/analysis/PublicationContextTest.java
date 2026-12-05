package org.onamhs.scrollfact.analysis;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class PublicationContextTest {
    String date(String html){return new HtmlParser().parseOriginal(html+"<article><p>본문 내용입니다.</p></article>","https://example.org/post").context().publishedAt();}
    @Test void labelledMachineDatesWorkWithoutSiteClassesAndIgnoreModification() {
        assertThat(date("<header><div><em>입력</em><span data-date-time='2026-12-02 21:00:00'>표시 시간</span></div><div><em>수정</em><time datetime='2026-12-03T01:00:00'>수정 시간</time></div></header>"))
            .isEqualTo("2026-12-02 21:00:00");
        assertThat(date("<div><span>Published:</span><time datetime='2025-02-03T10:00:00Z'>Feb 3</time></div>"))
            .isEqualTo("2025-02-03T10:00:00Z");
    }
    @Test void commentsSidebarsAndUnlabelledDatesAreNotPublication() {
        assertThat(date("<div class='comments'><em>게시</em><time datetime='2026-01-01'>댓글</time></div><aside><em>발행</em><time datetime='2026-02-01'>관련글</time></aside><time datetime='2026-03-01'>임의 날짜</time>"))
            .isEmpty();
    }
    @Test void ambiguousPublicationDatesAndInvalidCalendarDatesStayUnknown() {
        assertThat(date("<div><em>입력</em><time datetime='2026-01-01'></time></div><div><em>게시</em><time datetime='2026-01-02'></time></div>" )).isEmpty();
        assertThat(date("<meta property='article:published_time' content='2026-02-30T10:00:00'><em>입력</em><time datetime='2026-99-99'></time>" )).isEmpty();
    }
    @Test void explicitMetadataHasPriorityButConflictingMetadataIsUnknown() {
        assertThat(date("<meta property='article:published_time' content='2026-01-01'><em>입력</em><time datetime='2026-01-02'></time>" )).isEqualTo("2026-01-01");
        assertThat(date("<meta property='article:published_time' content='2026-01-01'><meta itemprop='datePublished' content='2026-01-02'>" )).isEmpty();
    }
}
