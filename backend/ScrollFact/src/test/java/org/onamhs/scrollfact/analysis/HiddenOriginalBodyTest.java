package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HiddenOriginalBodyTest {
 @Test void hiddenPrintCopyDoesNotDuplicateVisibleOriginalOrChangeSelector() {
  String html="<main><div style='DISPLAY: none !important'><p>숨긴 인쇄 복제 원문입니다.</p></div><div><p>실제로 보이는 원문입니다. <span style='visibility: hidden'>숨긴 부가 내용</span>뒤의 예외도 유지합니다.</p></div></main>";
  var page=new HtmlParser().parseOriginal(html,"https://example.org/post");
  assertEquals(1,page.passages().size());assertEquals("실제로 보이는 원문입니다. 뒤의 예외도 유지합니다.",page.passages().get(0).text());
  assertTrue(page.passages().get(0).selector().contains("div:nth-of-type(2)"));
 }
 @Test void visibleRepeatedParagraphsAreNotDeduplicatedByText() {
  var page=new HtmlParser().parseOriginal("<article><p>같은 문장입니다.</p><p>같은 문장입니다.</p></article>","https://example.org/post");
  assertEquals(2,page.passages().size());assertNotEquals(page.passages().get(0).selector(),page.passages().get(1).selector());
 }
}
