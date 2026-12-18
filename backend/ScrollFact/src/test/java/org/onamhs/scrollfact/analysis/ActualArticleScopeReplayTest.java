package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.jsoup.Jsoup;
import java.nio.file.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
class ActualArticleScopeReplayTest {
 @Test void publicNaverAndSportsBodiesExcludeRecommendationsAndKeepEverySourceParagraph() throws Exception {
  var root=Path.of("../../tmp/analysis-deadline");
  Assumptions.assumeTrue(Files.exists(root.resolve("naver.html")),"Local public article replay files unavailable");
  var results=new ArrayList<Map<String,Object>>();
  for(var name:List.of("naver","sports")) {
   String html=Files.readString(root.resolve(name+".html"));
   var dom=Jsoup.parse(html,"https://example.org");
   var authored=dom.selectFirst("._article_content");assertThat(authored).isNotNull();
   var parser=new HtmlParser();
   var expected=parser.parseOriginal("<article>"+authored.html()+"</article>","https://example.org");
   for(boolean snapshot:List.of(false,true)) {
    dom.select("script,style").forEach(e->e.empty());
    String source=snapshot?"<!--scrollfact-dom-v1-->"+dom.outputSettings(new org.jsoup.nodes.Document.OutputSettings().syntax(org.jsoup.nodes.Document.OutputSettings.Syntax.xml)).outerHtml():html;
    var page=parser.parseOriginal(source,"https://example.org");
    assertThat(page.passages()).extracting(p->p.text()).containsExactlyElementsOf(expected.passages().stream().map(p->p.text()).toList());
    assertThat(page.images()).extracting(i->i.url()).containsExactlyElementsOf(expected.images().stream().map(i->i.url()).toList());
    results.add(Map.of("article",name,"snapshot",snapshot,"passages",page.passages().size(),"images",page.images().size(),"bodyChars",page.passages().stream().mapToInt(p->p.text().length()).sum()));
   }
  }
  Files.writeString(root.resolve("extraction-result.json"),new com.fasterxml.jackson.databind.ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(results));
 }
}
