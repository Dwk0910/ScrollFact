package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class QuestionMicrodataTest {
 @Test void mainQuestionAndNestedAnswerHaveSeparateBodiesAndAuthors() {
  var page=new HtmlParser().parseOriginal("""
  <main itemscope itemtype='https://schema.org/QAPage'>
   <p itemprop='abstract'>다른 시스템이 만든 요약</p>
   <div itemprop='mainEntity' itemscope itemtype='https://schema.org/Question'>
    <span itemprop='author'>질문자</span><div itemprop='text'><p>관리자가 사용자를 확인할 수 있나요?</p></div>
    <div itemprop='suggestedAnswer' itemscope itemtype='https://schema.org/Answer'>
     <span itemprop='author'>답변자</span><div itemprop='text'><p>이 설정에서는 가능합니다.</p></div>
    </div>
   </div><aside>관련 토론</aside>
  </main>
  ""","https://example.org/topic");
  assertEquals(1,page.passages().size());assertEquals(1,page.comments().size());
  assertEquals("관리자가 사용자를 확인할 수 있나요?",page.passages().get(0).text());
  assertEquals("이 설정에서는 가능합니다.",page.comments().get(0).text());
  assertEquals("질문자",page.context().sourceAuthors().get("section-1"));assertEquals("답변자",page.context().sourceAuthors().get("comment-1"));
 }
}
