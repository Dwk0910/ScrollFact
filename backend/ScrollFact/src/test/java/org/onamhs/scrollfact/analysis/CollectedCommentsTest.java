package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import org.jsoup.Jsoup;
import org.jsoup.parser.Parser;
import static org.assertj.core.api.Assertions.*;
class CollectedCommentsTest {
 @Test void expandedSnapshotKeepsEveryCommentSeparateAndOutOfArticle(){
  var html=new StringBuilder("<!--scrollfact-dom-v1--><html xmlns='http://www.w3.org/1999/xhtml'><body><main><p>독립적인 기사 본문입니다.</p></main><div class='comments'><div class='comment'><p data-comment-body=''></p></div></div><sf-comments class='comments'>");
  for(int i=1;i<=42;i++)html.append("<div class='comment'><p data-comment-body=''>댓글 ").append(i).append("의 독립적인 이유입니다.</p></div>");
  html.append("</sf-comments></body></html>");
  var parsed=new HtmlParser().parseOriginal(html.toString(),"https://example.org/article");
  assertThat(parsed.comments()).hasSize(42);
  assertThat(parsed.passages()).extracting(p->p.text()).containsExactly("독립적인 기사 본문입니다.");
  var dom=Jsoup.parse(html.toString(),"https://example.org/article",Parser.xmlParser());
  for(var c:parsed.comments())assertThat(dom.select(c.selector()).text()).isEqualTo(c.text());
 }
}
