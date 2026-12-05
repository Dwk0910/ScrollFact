package org.onamhs.scrollfact.analysis;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class CommentOwnershipTest {
    @Test void standaloneCodePreservesLeadingSpacesTabsAndExplicitBreaks() {
        var doc=Jsoup.parse("<div class='comment'><pre class='comment-body'>  first\n\tsecond<br>  third</pre></div>");
        assertThat(CommentExtractor.extract(doc)).extracting(Passage::text)
            .containsExactly("  first\n\tsecond\n  third");
        assertThat(CommentExtractor.extract(Jsoup.parse("<div class='comment'><pre class='comment-body'>  \n\t</pre></div>"))).isEmpty();
    }

    @Test void codeInCommentsKeepsLineBreaksAndIndentation() {
        for (var parser : List.of(org.jsoup.parser.Parser.htmlParser(), org.jsoup.parser.Parser.xmlParser())) {
            var doc=Jsoup.parse("<div class='comment'><div class='comment-body' id='body'><p>이 설정을 확인하세요.</p><pre><code>jobs:\n  test:\n    steps:\n      - run: echo  ok\n</code></pre><p>수동 실행은 유지하세요.</p></div></div>", "", parser);
            var comments=CommentExtractor.extract(doc);
            assertThat(comments).hasSize(1);
            assertThat(comments.get(0).text()).contains("jobs:\n  test:\n    steps:\n      - run: echo  ok\n");
            assertThat(comments.get(0).text()).startsWith("이 설정을 확인하세요.").endsWith("수동 실행은 유지하세요.");
            assertThat(doc.selectFirst(comments.get(0).selector()).id()).isEqualTo("body");
        }
    }

    @Test void nestedBodyWrappersDoNotDuplicateVotesOrSeparateQuotedViews() {
        var doc=Jsoup.parse("""
            <div class=comment><a rel=author>A</a>
              <div class=comment-content id=outer>
                <div class=comment-body>조건이 충족되면 찬성해요.</div>
                <blockquote><div data-comment-body>무조건 반대해요.</div></blockquote>
                그 인용에는 동의하지 않아요.
                <div class=comment><a rel=author>B</a>
                  <div class=comment-content id=reply><div itemprop=text>조건이 충족되면 찬성해요.</div></div>
                </div>
              </div>
            </div>
            <div class=comment><a rel=author>C</a><div class=comment-body id=independent>조건이 충족되면 찬성해요.</div></div>
            """);
        var comments=CommentExtractor.extract(doc);
        assertThat(comments).hasSize(3);
        assertThat(comments).extracting(p -> doc.selectFirst(p.selector()).id())
            .containsExactly("outer","reply","independent");
        assertThat(comments.get(0).text()).contains("무조건 반대해요.","그 인용에는 동의하지 않아요.");
        assertThat(SourceAuthorContext.extract(doc,List.of(),comments))
            .containsExactlyInAnyOrderEntriesOf(Map.of("comment-1","A","comment-2","B","comment-3","C"));
        assertThat(CommentParentContext.extract(doc,comments)).containsExactlyEntriesOf(Map.of("comment-2","comment-1"));
        assertThat(QuotedTextContext.extract(doc,List.of(),comments))
            .containsExactly(new SourceQuotation("comment-1","무조건 반대해요."));
    }

    @Test void nestedRepliesDoNotBecomeTheirParentsOpinionOrQuotation() {
        var doc=Jsoup.parse("""
            <div data-comment-id='parent'><a rel='author'>Parent</a>
              <div data-comment-body id='parent-body'>공개에 찬성해요.
                <div data-comment-id='reply'><a rel='author'>Reply</a>
                  <div data-comment-body id='reply-body'><blockquote>공개에 찬성해요.</blockquote>저는 반대해요.</div>
                </div>
              </div>
            </div>
            """);
        var comments=CommentExtractor.extract(doc);
        assertThat(comments).extracting(Passage::text).containsExactly("공개에 찬성해요.","공개에 찬성해요.\n저는 반대해요.");
        assertThat(SourceAuthorContext.extract(doc,List.of(),comments)).containsExactlyInAnyOrderEntriesOf(Map.of("comment-1","Parent","comment-2","Reply"));
        assertThat(QuotedTextContext.extract(doc,List.of(),comments)).containsExactly(new SourceQuotation("comment-2","공개에 찬성해요."));
        assertThat(doc.selectFirst(comments.get(0).selector()).id()).isEqualTo("parent-body");
        assertThat(doc.selectFirst(comments.get(1).selector()).id()).isEqualTo("reply-body");
        assertThat(doc.selectFirst("#parent-body").text()).contains("저는 반대해요.");
    }

    @Test void quotedCommentMarkupIsContextNotAnotherParticipant() {
        var doc=Jsoup.parse("""
            <div class='comment' data-comment-body id='outer'><a rel='author'>Current</a>
              <blockquote><div class='comment'><div class='comment-body'>공개에 찬성해요.</div></div></blockquote>
              그 주장에는 반대해요.
            </div>
            """);
        var comments=CommentExtractor.extract(doc);
        assertThat(comments).hasSize(1);
        assertThat(comments.get(0).text()).contains("공개에 찬성해요.","그 주장에는 반대해요.");
        assertThat(QuotedTextContext.extract(doc,List.of(),comments)).containsExactly(new SourceQuotation("comment-1","공개에 찬성해요."));
    }
}
