package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class SvgMetadataContextTest {
 @Test void iconLabelsDoNotBecomeUnlinkableParagraphs() {
  var page=new HtmlParser().parseOriginal("""
   <main><div><svg><title>warning icon</title><desc>triangle</desc><metadata>asset attribution</metadata><path d="M0 0"/></svg><p>온라인 전용 파일에는 적용되지 않습니다.</p></div>
   <p>시작 <svg><title>person icon</title><path d="M0 0"/></svg> 끝</p></main>
   ""","https://example.test/article");
  assertThat(page.passages()).extracting(AnalysisModels.Passage::text).containsExactly("온라인 전용 파일에는 적용되지 않습니다.","시작 끝");
  assertThat(page.passages()).allSatisfy(p->assertThat(p.selector()).doesNotContain("::sf-paragraph"));
 }
 @Test void visibleCaptionsAndOrdinaryUsesOfTheWordIconRemain() {
  var page=new HtmlParser().parseOriginal("""
   <main><p>The warning icon means a restriction applies.</p><figure><svg><title>chart description</title></svg><figcaption>실제 도표의 제한 조건입니다.</figcaption></figure></main>
   ""","https://example.test/article");
  assertThat(page.passages()).extracting(AnalysisModels.Passage::text).containsExactly("The warning icon means a restriction applies.","실제 도표의 제한 조건입니다.");
 }
}
