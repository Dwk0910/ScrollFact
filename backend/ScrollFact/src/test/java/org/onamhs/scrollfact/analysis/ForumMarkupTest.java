package org.onamhs.scrollfact.analysis;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ForumMarkupTest {
    private static String item(boolean main,int id,String author,String text) {
        return "<div class='Item "+(main?"ItemDiscussion":"ItemComment")+"' id='"+(main?"Discussion_":"Comment_")+id+"'><div class='"+(main?"Discussion":"Comment")+"'><div class='Item-Header "+(main?"DiscussionHeader":"CommentHeader")+"'><div class='AuthorWrap'><span class='Author'><a class='Username' href='/profile/"+author+"'>"+author+"</a></span></div></div><div class='Item-BodyWrap'><div class='Item-Body'><div class='Message'>"+text+"</div></div></div></div></div>";
    }
    @Test void separatesMainPostAndAllRepliesWithoutInventingBrowserNodes() {
        String html="<html><body>"+item(true,1,"민아","첫 질문입니다.<br/><br/>서버와 모바일에서 파일이 보이지 않습니다.")
            +item(false,2,"준호","개인 라이브러리만 가능합니다.")
            +item(false,3,"민아","그룹에서는 별도 저장소인가요?")+"<div class='Message'>로그인 안내</div></body></html>";
        for(String input:java.util.List.of(html,"<!--scrollfact-dom-v1-->"+html)) {
            var page=new HtmlParser().parseOriginal(input,"https://unrelated.example/thread");
            assertThat(page.passages()).hasSize(2);
            assertThat(page.comments()).extracting(p->p.text()).containsExactly("개인 라이브러리만 가능합니다.","그룹에서는 별도 저장소인가요?");
            assertThat(page.context().sourceAuthors()).containsEntry("comment-1","준호").containsEntry("comment-2","민아");
            for(var p:page.passages())assertThat(page.context().sourceAuthors()).containsEntry(p.id(),"민아");
            var original=org.jsoup.Jsoup.parse(html);
            for(var p:page.comments())assertThat(original.select(p.selector())).hasSize(1);
        }
    }
    @Test void ignoresQuotedHiddenAndUnqualifiedMessagesAndRetainsQuotedContext() {
        String quote="인용한 글입니다.<blockquote>"+item(false,4,"다른 사람","인용 내용")+"</blockquote>제 답변입니다.";
        var doc=org.jsoup.Jsoup.parse(item(true,1,"민아","충분히 긴 본문 질문입니다.")+item(false,2,"준호",quote)
            +"<div hidden>"+item(false,3,"숨김","비공개 내용")+"</div><div class='Comment'><div class='Message'>임의 메시지</div></div>");
        var primary=ForumMarkup.prepare(doc);
        var comments=CommentExtractor.extract(doc,primary);
        assertThat(comments).hasSize(1);
        assertThat(comments.get(0).text()).contains("인용 내용","제 답변입니다.").doesNotContain("비공개 내용","임의 메시지");
        assertThat(SourceAuthorContext.extract(doc,java.util.List.of(),comments)).containsExactlyEntriesOf(java.util.Map.of("comment-1","준호"));
    }
}
