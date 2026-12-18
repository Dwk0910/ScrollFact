package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DeclaredBodyScopeTest {
 final String prose="새 기능에 대한 안내입니다. 이 기능은 직접 신청해서 사용할 수 있습니다. 발급 비용은 신청 방식에 따라 다릅니다. 최초 발급에만 무료 조건이 적용됩니다. 마지막 문장도 빠짐없이 포함합니다.";
 @Test void uniqueDeclaredBodyExcludesPagePoliciesWithoutTruncatingTail(){
  var p=new HtmlParser().parseOriginal("<main><p>상단 메뉴</p><div class='article_body'><p>"+prose+"</p><p>나중에 추가된 예외도 유지합니다.</p></div><section><p>게시물 운영 정책</p></section></main>","https://example.org/a");
  assertEquals(2,p.passages().size());assertEquals(prose,p.passages().get(0).text());assertEquals("나중에 추가된 예외도 유지합니다.",p.passages().get(1).text());
 }
 @Test void multipleBodiesCannotSelectArbitraryPost(){
  var p=new HtmlParser().parseOriginal("<main><div class='post-content'><p>"+prose+"</p></div><div class='post-content'><p>"+prose+"</p></div></main>","https://example.org/feed");
  assertEquals(2,p.passages().size());
 }
}
