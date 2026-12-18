package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextGuardTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org","전화 전면 금지"),List.of(new Passage("p1","p","사용을 제한합니다."),new Passage("p8","p","정규 수업에만 적용하며 긴급 연락은 허용합니다.")),List.of());
 JsonNode cards()throws Exception{return json.readTree("""
 [{"kind":"scope","heading":"수업 중 제한이에요","anchor":{"sourceId":"$title","quote":"전면 금지"},"related":[{"sourceId":"p8","quote":"정규 수업에만 적용하며 긴급 연락은 허용합니다."}],"explanation":"제목과 달리 본문은 시간을 제한해요.","boundary":"쉬는 시간까지 금지한다는 뜻은 아니에요."}]
 """);}

 @Test void emptySupplementaryNotePreservesGuidanceButMissingOrWrongTypedNotesDoNot()throws Exception {
  var nodes=cards();var card=(com.fasterxml.jackson.databind.node.ObjectNode)nodes.get(0);card.put("boundary","");
  var result=ContextGuard.read(nodes,input);assertEquals(1,result.cards().size());
  assertEquals("",result.cards().get(0).boundary());assertEquals("p8",result.cards().get(0).related().get(0).sourceId());
  for(var bad:List.of(json.nullNode(),json.getNodeFactory().numberNode(1),json.getNodeFactory().textNode(" "),json.getNodeFactory().textNode("x".repeat(351)))) {
   card.set("boundary",bad);assertEquals(1,ContextGuard.read(nodes,input).rejected());
  }
  card.remove("boundary");assertEquals(1,ContextGuard.read(nodes,input).rejected());
 }
 @Test void reviewAndRepairKeepAllLessonsButDoNotRequireAnExtraFactualRetelling()throws Exception {
  var reviewer=new ContextGuardReviewer("test","gemini-test",java.net.URI.create("http://localhost/generateContent"),json,
      new GeminiCaller(new GeminiCallPolicy(1,1,10000,10000,1000,0,1000000,1)),(stage,data)->{});
  byte[] bytes=reviewer.request(input,ContextGuard.unavailable());var request=json.readTree(bytes);
  var repair=reviewer.repairRequest(bytes,review("supported"),input,Set.of("p1"));
  for(var value:List.of(request,repair)) {
   assertEquals(json.readTree("[\"\"]"),value.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties/card/properties/boundary/enum"));
   FailureLessons.verifyPayload(json.writeValueAsBytes(value));
   assertTrue(value.at("/systemInstruction/parts/0/text").asText().contains("Do not move an unsupported boundary claim"));
  }
 }
 @Test void sourceQuotesAreRestoredWithoutLosingDistantConditions()throws Exception {
  var r=ContextGuard.read(cards(),input);assertEquals("completed",r.status());assertEquals("p8",r.cards().get(0).related().get(0).sourceId());
 }
 @Test void unknownOrInventedQuotesNeverBecomeGuidance()throws Exception {
  var n=cards();((com.fasterxml.jackson.databind.node.ObjectNode)n.get(0).path("related").get(0)).put("quote","자율성은 중요하지 않다");
  var r=ContextGuard.read(n,input);assertEquals("partial",r.status());assertTrue(r.cards().isEmpty());assertEquals(1,r.rejected());
 }
 @Test void quietAndNotAnalyzedAreDifferent()throws Exception {
  assertEquals("completed",ContextGuard.read(json.readTree("[]"),input).status());
  assertEquals("not_analyzed",ContextGuard.read(null,input).status());
 }
 @Test void tableValuesAndFinalExceptionCanUseMoreThanSixCitations()throws Exception {
  var nodes=cards();var related=((com.fasterxml.jackson.databind.node.ObjectNode)nodes.get(0)).putArray("related");
  var passages=new ArrayList<Passage>();
  for(int i=0;i<8;i++) {
   String id="cell-"+i,text=i==7?"그 밖의 항목은 제외됩니다.":"표의 값 "+i;
   passages.add(new Passage(id,"td",text));related.addObject().put("sourceId",id).put("quote",text);
  }
  var tableInput=new EvaluationInput(input.document(),passages,List.of());
  var result=ContextGuard.read(nodes,tableInput);
  assertEquals("completed",result.status());assertEquals(8,result.cards().get(0).related().size());
  assertEquals("그 밖의 항목은 제외됩니다.",result.cards().get(0).related().get(7).quote());
  for(int i=0;i<8;i++) {
   String text="x".repeat(1200);passages.set(i,new Passage("cell-"+i,"td",text));
   ((com.fasterxml.jackson.databind.node.ObjectNode)related.get(i)).put("quote",text);
  }
  for(int i=8;i<11;i++) {passages.add(new Passage("cell-"+i,"td","x".repeat(1200)));related.addObject().put("sourceId","cell-"+i).put("quote","x".repeat(1200));}
  var oversized=ContextGuard.read(nodes,new EvaluationInput(input.document(),passages,List.of()));
  assertEquals("partial",oversized.status());assertTrue(oversized.cards().isEmpty()); // no silently truncated exception
 }
 @Test void validGuidanceSurvivesAnotherInvalidCard()throws Exception {
  var n=(com.fasterxml.jackson.databind.node.ArrayNode)cards();var wrong=n.get(0).deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)wrong).put("kind","lie");n.add(wrong);
  var r=ContextGuard.read(n,input);assertEquals(1,r.cards().size());assertEquals("partial",r.status());
 }
 @Test void generationUsesSeparateContextContractWithoutAnotherCall()throws Exception {
  var reader=new GeminiNarrativeReader("test","gemini-3-test",java.net.URI.create("http://localhost/generateContent"),json,new GeminiCaller(new GeminiCallPolicy(1,1,30000,30000,1000,0,1000000,1)));
  var payload=json.readTree(reader.request(input));assertTrue(payload.at("/generationConfig/responseJsonSchema/properties/contextGuard").isObject());
  assertTrue(payload.at("/systemInstruction/parts/0/text").asText().contains("같은 대상·행동·시점"));
 }

 JsonNode review(String verdict)throws Exception {
  var root=json.createObjectNode();var inspections=root.putArray("inspections");
  for(String id:List.of("$title","p1","p8"))inspections.addObject().put("sourceId",id).put("status","reviewed").put("finding","self_contained").put("reason","원문 전체와 비교함").putArray("relatedSourceIds");
  var d=root.putArray("decisions").addObject();d.set("card",cards().get(0));d.put("verdict",verdict);
  for(String dim:List.of("target","time","scope","relation"))d.put(dim,"같은 학교의 수업 중 제한과 예외");
  return root;
 }
 @Test void exactQuotesAboutUnrelatedSubjectsAreRejectedByReview()throws Exception {
  var r=ContextGuard.reviewed(review("unrelated"),input);
  assertTrue(r.cards().isEmpty());assertEquals(1,r.rejected());assertEquals("completed",r.status());
 }
 @Test void missingInspectionIsNotAnEmptyAllClear()throws Exception {
  var n=review("supported");((com.fasterxml.jackson.databind.node.ArrayNode)n.path("inspections")).remove(2);
  var r=ContextGuard.reviewed(n,input);assertEquals("partial",r.status());assertEquals(List.of("p8"),r.coverage().unreviewedSourceIds());assertTrue(r.cards().isEmpty());
 }
 @Test void reviewerCanRecoverAnOmittedConnection()throws Exception {
  var r=ContextGuard.reviewed(review("supported"),input);
  assertEquals(1,r.cards().size());assertTrue(r.coverage().unreviewedSourceIds().isEmpty());
 }
 @Test void duplicateOrForeignReviewIdsCannotPretendCoverage()throws Exception {
  var n=review("supported");((com.fasterxml.jackson.databind.node.ArrayNode)n.path("inspections")).addObject().put("sourceId","p8").put("status","reviewed").put("reason","중복");
  assertEquals(3,ContextGuard.reviewed(n,input).coverage().unreviewedSourceIds().size());
 }
 @Test void reviewFailureKeepsAllSourcesUnreviewed() {
  var r=ContextGuard.reviewUnavailable(input);assertEquals("partial",r.status());assertTrue(r.cards().isEmpty());assertEquals(3,r.coverage().unreviewedSourceIds().size());
 }

 @Test void identifiedConditionWithoutCardIsUnreviewedNotAllClear()throws Exception {
  var n=review("supported");var row=(com.fasterxml.jackson.databind.node.ObjectNode)n.path("inspections").get(0);
  row.put("finding","needs_link");row.putArray("relatedSourceIds").add("p8");
  ((com.fasterxml.jackson.databind.node.ArrayNode)n.path("decisions")).removeAll();
  var r=ContextGuard.reviewed(n,input);assertEquals("partial",r.status());assertTrue(r.coverage().unreviewedSourceIds().contains("$title"));
 }
 @Test void uncertaintyCannotBeReportedAsCompleted()throws Exception {
  var r=ContextGuard.reviewed(review("uncertain"),input);assertEquals("partial",r.status());assertTrue(r.coverage().unreviewedSourceIds().contains("p8"));
 }
 @Test void supportedConditionClosesItsInventoryEntry()throws Exception {
  var n=review("supported");var row=(com.fasterxml.jackson.databind.node.ObjectNode)n.path("inspections").get(0);
  row.put("finding","needs_link");row.putArray("relatedSourceIds").add("p8");
  assertEquals("completed",ContextGuard.reviewed(n,input).status());
 }
 @Test void missingOtherLinkDoesNotEraseSupportedRelationship()throws Exception {
  var n=review("supported");var rows=n.path("inspections");
  var title=(com.fasterxml.jackson.databind.node.ObjectNode)rows.get(0);
  title.put("finding","needs_link");title.putArray("relatedSourceIds").add("p8").add("p1");
  var r=ContextGuard.reviewed(n,input);
  assertEquals("partial",r.status());assertEquals(1,r.cards().size());
  assertEquals(List.of("$title"),r.coverage().unreviewedSourceIds());
  assertEquals(List.of(new ContextGuard.MissingLink("$title","p1")),ContextGuard.missingLinks(n,input));
 }
}
