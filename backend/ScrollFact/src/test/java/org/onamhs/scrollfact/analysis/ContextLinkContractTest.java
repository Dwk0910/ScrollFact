package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextLinkContractTest {
 final ObjectMapper j=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org/policy","자료실 이용 안내"),List.of(
  new Passage("p1","#p1","누구나 자료실을 이용할 수 있습니다."),
  new Passage("p2","#p2","외부인은 사전 신청을 해야 하며 자료 대출은 회원만 가능합니다.")),List.of());
 ObjectNode answer() throws Exception {return (ObjectNode)j.readTree("""
 {"cards":[{"kind":"condition","heading":"외부인은 사전 신청이 필요해요","explanation":"자료실 이용에는 외부인 사전 신청 조건이 있어요.","anchor":{"sourceId":"p1","quote":"누구나 자료실을 이용할 수 있습니다."},"related":[{"sourceId":"p2","quote":"외부인은 사전 신청을 해야 하며"}]}],"reviewedSourceIds":["$title","p1","p2"]}
 """);}
 @Test void compactRequestContainsEveryOriginalAndActualTeachingMaterial() throws Exception {
  var payload=ContextLinkContract.request(j,input,"medium");
  FailureLessons.verifyPayload(j.writeValueAsBytes(payload));
  var wire=GroqProtocol.request(payload,"openai/gpt-oss-20b",true,j);
  var system=wire.at("/messages/0/content").asText();
  assertTrue(system.contains("CG-BENEFIT-POSITIVE"));assertTrue(system.contains("CG-BENEFIT-NO-LINK"));assertTrue(system.contains("CG-BENEFIT-SAME-CONDITION"));
  assertTrue(system.contains("LOCAL READING"));assertTrue(system.contains("MATERIAL DIFFERENCE"));
  GroqLessons.verify(system,payload.at("/generationConfig/responseJsonSchema"));
  var data=j.readTree(wire.at("/messages/1/content").asText());
  assertEquals(3,data.path("passages").size());assertFalse(data.has("comparisonCandidates"));
  var props=payload.at("/generationConfig/responseJsonSchema/properties");
  assertEquals(Set.of("cards","reviewedSourceIds"),names(props));
  assertEquals(Set.of("kind","heading","explanation","anchor","related","layout"),names(props.at("/cards/items/properties")));
  assertEquals("medium",wire.path("reasoning_effort").asText());assertTrue(wire.path("stream").asBoolean());
 }
 static Set<String> names(JsonNode node){var result=new HashSet<String>();node.fieldNames().forEachRemaining(result::add);return result;}
 @Test void preservesPublicApiAndSourceChecks() throws Exception {
  var report=ContextLinkContract.read(answer(),input);
  assertEquals("completed",report.status());assertEquals(1,report.cards().size());
  assertEquals("context-1",report.cards().get(0).id());assertEquals("",report.cards().get(0).boundary());
  assertEquals("외부인은 사전 신청을 해야 하며",report.cards().get(0).related().get(0).quote());
 }
 @Test void emptyCompleteIsDistinctFromUnreviewedOrWrongShape() throws Exception {
  assertEquals("completed",ContextLinkContract.read(j.readTree("{\"cards\":[],\"reviewedSourceIds\":[\"$title\",\"p1\",\"p2\"]}"),input).status());
  for(String raw:List.of("{}","{\"cards\":[]}","{\"cards\":[],\"reviewedSourceIds\":[]}","{\"cards\":[],\"reviewedSourceIds\":[\"p1\",\"p1\",\"invented\"]}"))assertEquals("partial",ContextLinkContract.read(j.readTree(raw),input).status());
 }
 @Test void missingReceiptKeepsExactValidCardsButNeverClaimsComplete() throws Exception {
  var raw=answer();raw.remove("reviewedSourceIds");var report=ContextLinkContract.read(raw,input);
  assertEquals("partial",report.status());assertEquals(1,report.cards().size());assertEquals(3,report.coverage().unreviewedSourceIds().size());
 }
 @Test void rejectsInventedQuoteWrongSourceAndSelfLink() throws Exception {
  for(int mode=0;mode<3;mode++) {
   var raw=answer();var related=(ObjectNode)raw.at("/cards/0/related/0");
   if(mode==0)related.put("quote","외부인은 자유롭게 대출할 수 있어요.");
   if(mode==1)related.put("sourceId","p1");
   if(mode==2){related.put("sourceId","p1");related.put("quote",input.passages().get(0).text());}
   var result=ContextLinkContract.read(raw,input);assertEquals("partial",result.status());assertTrue(result.cards().isEmpty());assertTrue(result.rejected()>0);assertEquals(List.of("p1"),result.coverage().unreviewedSourceIds());assertFalse(result.coverage().reviewedSourceIds().contains("p1"));
  }
 }
 @Test void partialNewCardProseStreamsWithoutIdsOrQuotedData() {
  assertEquals("외부인 조건\n\n신청이 필요",ContextDraftText.extract("{\"cards\":[{\"kind\":\"condition\",\"heading\":\"외부인 조건\",\"anchor\":{\"sourceId\":\"PRIVATE\",\"quote\":\"PRIVATE_QUOTE\"},\"explanation\":\"신청이 필요"));
 }
 @Test void budgetScalesWithSourceLengthWithoutRemovingInput() {
  var large=new EvaluationInput(input.document(),List.of(new Passage("p1","p","글".repeat(25000))),List.of());
  assertEquals(2048,ContextLinkContract.outputBudget(input));assertEquals(4096,ContextLinkContract.outputBudget(large));
  assertThrows(IllegalArgumentException.class,()->ContextLinkContract.request(j,input,"invented"));
 }
 @Test void generatedReadingLayoutSurvivesValidationAndRecovery() throws Exception {
  var raw=answer();
  var layout=j.readTree("""
   {"comparison":[{"label":"이용 대상","text":"자료실 이용은 누구나 가능해요.","sourceId":"p1"},{"label":"외부인 조건","text":"외부인은 사전 신청이 필요해요.","sourceId":"p2"}],"conditions":[{"label":"사전 신청","text":"외부인에게 적용돼요.","sourceId":"p2"}]}
   """);
  ((ObjectNode)raw.path("cards").get(0)).set("layout",layout);
  var report=ContextLinkContract.read(raw,input);
  assertEquals("completed",report.status());assertEquals(2,report.cards().get(0).layout().comparison().size());
  var merged=OriginalContentAnalysis.mergeContext(new ContextGuard.Report("partial",List.of(),0),report,input);
  assertEquals(report.cards().get(0).layout(),merged.cards().get(0).layout());
  var bad=raw.deepCopy();((ObjectNode)bad.at("/cards/0/layout/comparison/0")).put("sourceId","invented");
  assertTrue(ContextLinkContract.read(bad,input).cards().isEmpty());
  bad=raw.deepCopy();((ObjectNode)bad.at("/cards/0/layout/conditions/0")).put("text","x".repeat(161));
  assertTrue(ContextLinkContract.read(bad,input).cards().isEmpty());
 }
}
