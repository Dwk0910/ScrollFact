package org.onamhs.scrollfact.analysis;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class CommentLayoutTest {
    @Test void browserXmlSnapshotKeepsTheSameParagraphBoundariesAsHtml() {
        String html="<html><body><article><p>본문</p></article><div data-comment-id='a'><div data-comment-body=''>"
            +"<p>공개는 찬성해요.</p><p>날짜 공개는 반대해요.</p></div></div></body></html>";
        var parser=new HtmlParser();
        var standard=parser.parseOriginal(html,"https://example.org");
        var snapshot=parser.parseOriginal("<!--scrollfact-dom-v1-->"+html,"https://example.org");
        assertThat(snapshot.comments().get(0).text()).isEqualTo("공개는 찬성해요.\n\n날짜 공개는 반대해요.");
        assertThat(snapshot.comments().get(0).text()).isEqualTo(standard.comments().get(0).text());
    }
    @Test void inlineFormattingDoesNotInventParagraphsOrJoinSeparateWords() {
        var element=Jsoup.parse("<div>앞 <strong> 말</strong>과 <q>인용</q> 뒤<br><br>다음 <em>문단</em></div>").selectFirst("div");
        assertThat(CommentExtractor.text(element)).isEqualTo("앞 말과 인용 뒤\n\n다음 문단");
    }
    @Test void paragraphAndListBoundariesStayInsideOneComment() {
        var doc=Jsoup.parse("""
            <div data-comment-id='a'><div data-comment-body id='c'>
              <p>공개는 <strong>찬성</strong>해요.</p>
              <p>다만 다음 조건이 필요해요.</p>
              <ul><li>동의한 자료만</li><li>날짜를 지운 경우만</li></ul>
              <p>개인 보관은 반대하지 않아요.<br>외부 공개와 구별해 주세요.</p>
            </div></div>
            """);
        var comments=CommentExtractor.extract(doc);
        assertThat(comments).hasSize(1);
        var text=comments.get(0).text();
        assertThat(text).contains("공개는 찬성해요.","\n","동의한 자료만\n","개인 보관은 반대하지 않아요.\n외부 공개와 구별해 주세요.");
        assertThat(text.replaceAll("[\\s\\u00a0]+"," ").trim()).isEqualTo(doc.selectFirst("#c").text());
        assertThat(doc.selectFirst(comments.get(0).selector()).id()).isEqualTo("c");
    }

    @Test void multilineQuotationAndNestedReplyKeepTheirOwnBoundaries() {
        var doc=Jsoup.parse("""
            <div data-comment-id='a'><div data-comment-body>
              <blockquote><p>모두 공개하자.</p><p>날짜도 남기자.</p></blockquote>
              <p>이 중 날짜 공개에는 반대해요.</p>
              <div data-comment-id='b'><div data-comment-body>날짜를 빼도 동의는 받아야 해요.</div></div>
            </div></div>
            """);
        var comments=CommentExtractor.extract(doc);
        assertThat(comments).hasSize(2);
        assertThat(comments.get(0).text()).doesNotContain("동의는 받아야");
        var quotes=QuotedTextContext.extract(doc,List.of(),comments);
        assertThat(quotes).hasSize(1);
        assertThat(quotes.get(0).sourceId()).isEqualTo("comment-1");
        assertThat(quotes.get(0).text()).contains("\n");
        assertThat(comments.get(0).text()).contains(quotes.get(0).text());
    }
}
