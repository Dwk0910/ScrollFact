package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Jsoup;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class StructuredContentRootTest {
 final ObjectMapper json=new ObjectMapper();
 final String text="This is the complete original question about a public project. The author asks whether a private copy can remain connected to its public origin, and explains the reason for the question.";
 String ld(String type,String field,Object body)throws Exception{return "<script type='application/ld+json'>"+json.writeValueAsString(Map.of("@type",type,field,body))+"</script>";}
 @Test void fullArticleMetadataSelectsActualDomWithoutMenusOrReplacingTheSource()throws Exception {
  String html=ld("NewsArticle","articleBody",text)+"<div><ul><li>Menu</li></ul><div id='post' class='post-content'><p>"+text+"</p></div><div>Other content</div></div>";
  var page=new HtmlParser().parseOriginal(html,"https://example.org/post");
  assertEquals(1,page.passages().size());assertEquals(text,page.passages().get(0).text());
  assertEquals(text,Jsoup.parse(html).selectFirst(page.passages().get(0).selector()).text());
 }
 @Test void questionIsBodyAndReplyRemainsComment()throws Exception {
  String question="<h3>Question</h3><p>"+text+"</p>";
  String html=ld("QAPage","mainEntity",Map.of("@type","Question","text",question))+"<main><div class='comment'><div class='comment-body'>"+question+"</div></div><div class='comment'><div class='comment-body'>The reply is independent.</div></div></main>";
  var page=new HtmlParser().parseOriginal(html,"https://example.org/thread");
  assertEquals(1,page.passages().size());assertEquals(text,page.passages().get(0).text());assertEquals(1,page.comments().size());assertEquals("The reply is independent.",page.comments().get(0).text());
 }
 @Test void truncatedMetadataCannotDropRemainingArticle()throws Exception {
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)+"<article><p>"+text+" Important extra condition.</p></article>");
  var root=StructuredContentRoot.find(doc);assertNotNull(root);assertTrue(root.text().endsWith("Important extra condition."));
 }
 @Test void duplicatedTextCannotChooseAnArbitrarySource()throws Exception {
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)+"<div class='post-content'><p>"+text+"</p></div><div class='post-content'><p>"+text+"</p></div>");assertNull(StructuredContentRoot.find(doc));
 }
 @Test void hiddenMetadataMatchIsNotVisibleArticle()throws Exception {
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)+"<div class='post-content' hidden><p>"+text+"</p></div><p>Other</p>");assertNull(StructuredContentRoot.find(doc));
 }

 @Test void metadataContainingOnlyFirstParagraphMustNotSelectThatParagraph()throws Exception {
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)+"<article><p>"+text+"</p><p>This additional condition must not be lost.</p></article>");
  var root=StructuredContentRoot.find(doc);assertNotNull(root);assertEquals("article",root.normalName());
  assertTrue(root.text().endsWith("This additional condition must not be lost."));
 }

 @Test void taggingLinksDoNotPreventMatchingAndActualDomIsStillPreserved()throws Exception {
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)+"<div class='post-content'><p>"+text+"</p><a rel='tag'>Topic</a></div>");
  var found=StructuredContentRoot.find(doc);assertNotNull(found);assertTrue(found.text().endsWith("Topic"));assertTrue(doc.selectFirst("a[rel=tag]")!=null);
 }

 @Test void metadataCanLocateDeclaredNewsBodyWithoutImportingSummaryOrRecommendations()throws Exception {
  String caption="This image shows the actual reading area.";
  String condition="The later access condition is stated here and must remain in the source.";
  String html=ld("NewsArticle","articleBody",text+" "+condition)
   +"<div class='page'><div class='ai-summary'><p>Generated summary with a different scope.</p><img src='/summary.png'></div>"
   +"<div class='news-detail-contents'><div class='illustration'><div><img src='/body.png' alt='"+caption+"'></div><div>"+caption+"</div></div>"
   +"<p>"+text+"</p><p>"+condition+"</p></div>"
   +"<div class='recommendations'><p>Read another story.</p><img src='/recommended.png'></div></div>";
  var doc=Jsoup.parse(html);var root=StructuredContentRoot.find(doc);
  assertNotNull(root);assertTrue(root.hasClass("news-detail-contents"));
  var page=new HtmlParser().parseOriginal(html,"https://example.org/news");
  assertEquals(List.of(caption,text,condition),page.passages().stream().map(AnalysisModels.Passage::text).toList());
  assertEquals(1,page.images().size());assertEquals("https://example.org/body.png",page.images().get(0).url());
  for(var passage:page.passages())assertEquals(passage.text(),doc.selectFirst(passage.selector()).text());
  assertEquals(3,doc.select("img").size(),"scope comparison must not mutate source DOM");
 }

 @Test void imageCaptionOmittedByMetadataStaysAvailableWithItsTable()throws Exception {
  String caption="Applies only to the shaded area, not every visitor.";
  String html=ld("NewsArticle","articleBody",text+" Day Program Friday Guided visit Saturday")
   +"<div class='entry-content'><figure><img src='/map.png' alt='"+caption+"'><figcaption>"+caption+"</figcaption></figure>"
   +"<p>"+text+"</p><table><tr><th>Day</th><th>Program</th></tr><tr><td>Friday</td><td rowspan='2'>Guided visit</td></tr><tr><td>Saturday</td></tr></table></div>";
  var doc=Jsoup.parse(html);var found=StructuredContentRoot.find(doc);
  assertNotNull(found);assertEquals(caption,found.selectFirst("figcaption").text());
  assertEquals("2",found.selectFirst("td[rowspan]").attr("rowspan"));
  var page=new HtmlParser().parseOriginal(html,"https://example.org/event");
  assertTrue(page.passages().stream().anyMatch(p->p.text().equals(caption)));
  assertTrue(page.passages().stream().anyMatch(p->p.text().equals("Saturday")));
  assertEquals(1,page.images().size());assertEquals(caption,page.images().get(0).caption());
 }

 @Test void metadataWhichAlreadyContainsCaptionUsesOriginalComparison()throws Exception {
  String caption="This is the caption already included by the publisher.";
  var doc=Jsoup.parse(ld("Article","articleBody",caption+" "+text)
   +"<div class='story-content'><figure><img alt='"+caption+"'><figcaption>"+caption+"</figcaption></figure><p>"+text+"</p></div>");
  var found=StructuredContentRoot.find(doc);assertNotNull(found);assertTrue(found.text().startsWith(caption));
 }

 @Test void aDifferentCaptionIsNotDiscardedMerelyBecauseAnImageIsNearby()throws Exception {
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)
   +"<div class='news-content'><figure><img alt='A neutral diagram'><figcaption>An additional substantive condition.</figcaption></figure><p>"+text+"</p></div>");
  assertNull(StructuredContentRoot.find(doc));
  assertEquals("An additional substantive condition.",doc.selectFirst("figcaption").text());
 }

 @Test void anUnrelatedParagraphMatchingImageAltIsNotTreatedAsItsCaption()throws Exception {
  String same="A sentence that also appears in an image description.";
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)
   +"<div class='news-body'><div><img alt='"+same+"'></div><p>"+same+"</p><p>"+text+"</p></div>");
  assertNull(StructuredContentRoot.find(doc));
 }

 @Test void multipleImagesDoNotMakeAnAmbiguousTextBlockDisposable()throws Exception {
  String caption="A gallery caption may describe more than one image.";
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)
   +"<div class='news-body'><div><img alt='"+caption+"'><img alt='Second image'><p>"+caption+"</p></div><p>"+text+"</p></div>");
  assertNull(StructuredContentRoot.find(doc));
 }

 @Test void expandedBodyNamesStillRequireMetadataEvidence()throws Exception {
  for(String name:List.of("news-content","post-detail-body","story-detail-cont","entry-contents","content-news")) {
   var withoutMetadata=Jsoup.parse("<div class='"+name+"'><p>"+text+"</p></div>");
   assertNull(StructuredContentRoot.find(withoutMetadata),name);
   var withMetadata=Jsoup.parse(ld("NewsArticle","articleBody",text)+withoutMetadata.body().html());
   assertNotNull(StructuredContentRoot.find(withMetadata),name);
  }
 }

 @Test void aMetadataExcerptKeepsLaterSiblingsInTheOutermostDeclaredBody()throws Exception {
  String later="This later condition is absent from the metadata excerpt but belongs to the article.";
  String caption="Image caption that is also outside the excerpt.";
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)
   +"<div class='news-detail-content'><div class='story-content'><p>"+text+"</p></div>"
   +"<p>"+later+"</p><figure><img alt='"+caption+"'><figcaption>"+caption+"</figcaption></figure></div>");
  var found=StructuredContentRoot.find(doc);assertNotNull(found);assertTrue(found.hasClass("news-detail-content"));
  assertTrue(found.text().contains(later));assertEquals(caption,found.selectFirst("figcaption").text());
 }

 @Test void aGenericContainerDoesNotBecomeAnArticleBecauseItsTextMatches()throws Exception {
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)+"<div class='content'><div><p>"+text+"</p></div><p>An additional authored section.</p></div>");
  assertNull(StructuredContentRoot.find(doc));
 }

 @Test void disjointExpandedBodyCandidatesRemainAmbiguous()throws Exception {
  var doc=Jsoup.parse(ld("NewsArticle","articleBody",text)
   +"<div class='news-content'><p>"+text+"</p></div><div class='story-detail-body'><p>"+text+"</p></div>");
  assertNull(StructuredContentRoot.find(doc));
 }
}
