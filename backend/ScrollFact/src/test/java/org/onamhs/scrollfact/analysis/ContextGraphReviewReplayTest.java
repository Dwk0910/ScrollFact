package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGraphReviewReplayTest {
 final ContextGuardConditionLinkerTest f=new ContextGuardConditionLinkerTest();
 final ObjectMapper json=f.json;
 ObjectNode ref(String source){return json.createObjectNode().put("sourceId",source).put("startPart",0).put("endPart",0);}
 ObjectNode data(String... targets)throws Exception {
  var data=f.data();data.put("wholeParagraphAnchor",true);
  var graph=data.putObject("connectionGraphOutput");var row=graph.putArray("resolutions").addObject().put("candidateId","exception:condition-1").put("status",targets.length>0?"proposed":"no_target_proposed");
  var refs=row.putArray("targets");for(String id:targets)refs.add(ref(id));var compared=row.putArray("considered");if(targets.length==0)compared.add(ref("other"));
  data.set("connectionGraphRequest",ContextGuardConnectionGraph.request(data,f.f.input,json));return data;
 }
 ObjectNode target(String claim){
  var target=(ObjectNode)f.output().at("/resolutions/0/targets/0").deepCopy();target.put("claimSourceId",claim);
  target.put("claimQuote",ContextGuardQuoteReferences.sources(f.f.input).get(claim));return target;
 }
 ObjectNode comparison(String claim){
  return json.createObjectNode().put("claimSourceId",claim).put("claimQuote",ContextGuardQuoteReferences.sources(f.f.input).get(claim))
   .put("reason","다른 행위여서 이 조건의 적용 대상이 아닙니다.").put("claimMeaning","원문에 명시된 다른 행위입니다.").put("conditionEffectOnClaim","이 조건이 해당 행위의 범위를 제한하지 않는다고 판단했습니다.");
 }
 ObjectNode review(String... targets){
  var root=json.createObjectNode();var inspections=root.putArray("inspections");
  for(var p:f.f.input.passages())inspections.addObject().put("sourceId",p.id()).put("status","reviewed").put("finding","self_contained").put("reason","원문 비교 기록입니다.").putArray("relatedSourceIds");
  var decisions=root.putArray("decisions");var resolution=root.putArray("conditionResolutions").addObject().put("candidateId","exception:condition-1").put("status",targets.length>0?"linked":"no_applicable_claim").put("reason","적용 대상을 비교했습니다.");
  var resolved=resolution.putArray("targets");var considered=resolution.putArray("consideredClaims");
  for(String id:targets){resolved.add(target(id));decisions.add(card(id));}
  if(targets.length==0)considered.add(comparison("other"));return root;
 }
 ObjectNode card(String source){
  var decision=json.createObjectNode().put("verdict","supported").put("target","파일의 공개 범위").put("time","공개 링크 공유 상태").put("scope","링크를 가진 사람").put("relation","공개 범위의 예외를 함께 읽습니다.");
  var card=decision.putObject("card").put("kind","condition").put("heading","공개 링크의 범위").put("explanation","공개 링크로 공유된 파일은 링크를 가진 사람이 볼 수 있어요.").put("boundary","공개 링크로 공유된 파일에 관한 설명이에요.");
  card.putObject("anchor").put("sourceId",source);card.putArray("related").add(ref("exception"));return decision;
 }
 JsonNode result(JsonNode data,JsonNode output)throws Exception{return ContextGraphReviewReplay.result(data,output,f.f.input,json);}
 JsonNode inventory(JsonNode report){return report.path("conditionInventory");}
 @Test void requestUsesAllOriginalProposalsOnlyAsInputAndKeepsExistingContract()throws Exception {
  var data=data("claim","other");var before=data.deepCopy();var request=ContextGraphReviewReplay.request(data,f.f.input,json);
  var body=json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals(3,body.path("passages").size());assertEquals(1,body.path("conditionCandidates").size());assertEquals(2,body.path("connectionProposals").size());
  assertEquals(json.valueToTree(f.f.input.context()),body.path("context"));
  for(int i=0;i<f.f.input.passages().size();i++){assertEquals(f.f.input.passages().get(i).id(),body.path("passages").get(i).path("id").asText());assertEquals(f.f.input.passages().get(i).text(),body.path("passages").get(i).path("text").asText());}
  assertTrue(body.path("candidates").isEmpty());assertEquals(before,data);
  assertTrue(request.at("/generationConfig/responseJsonSchema/properties/inspections").isObject());
  assertTrue(request.at("/generationConfig/responseJsonSchema/properties/conditionResolutions").isObject());
  assertTrue(request.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties/card/properties/anchor/properties/startPart").isMissingNode());
  FailureLessons.verifyPayload(json.writeValueAsBytes(request));
 }
 @Test void lostSiblingIsPendingWithoutErasingAcceptedCard()throws Exception {
  var report=result(data("claim","other"),review("claim"));assertEquals("partial",report.path("status").asText());assertEquals(1,report.path("cards").size());
  assertEquals("other",inventory(report).at("/graphUnreviewedLinks/0/claimSourceId").asText());assertEquals(1,inventory(report).path("unlinkedCandidateIds").size());
 }
 @Test void linkedCandidateCanExplicitlyDeclineDifferentTarget()throws Exception {
  var output=review("claim");((ArrayNode)output.at("/conditionResolutions/0/consideredClaims")).add(comparison("other"));
  var report=result(data("claim","other"),output);assertEquals("completed",report.path("status").asText());assertEquals(1,report.path("cards").size());
  assertTrue(inventory(report).path("graphUnreviewedLinks").isEmpty());assertEquals(1,inventory(report).at("/graphProposalCoverage/declinedReceipts").asInt());
 }
 @Test void unrelatedComparisonCannotCloseOriginalPositiveProposal()throws Exception {
  var report=result(data("claim"),review());assertEquals("partial",report.path("status").asText());assertEquals("claim",inventory(report).at("/graphUnreviewedLinks/0/claimSourceId").asText());
  var output=review();((ArrayNode)output.at("/conditionResolutions/0/consideredClaims")).set(0,comparison("claim"));
  var declined=result(data("claim"),output);assertEquals("completed",declined.path("status").asText());assertTrue(declined.path("cards").isEmpty());
 }
 @Test void earlierNoTargetDoesNotPreventNewConnectionAndCannotHideMissingReceipt()throws Exception {
  var data=data();var positive=result(data,review("claim"));assertEquals(1,positive.path("cards").size());assertEquals("completed",positive.path("status").asText());
  var absent=review();absent.remove("conditionResolutions");var missing=result(data,absent);assertEquals("partial",missing.path("status").asText());assertEquals(1,inventory(missing).path("unlinkedCandidateIds").size());
 }
 @Test void acceptedReceiptWithoutFinalCardStillUsesExistingMissingLinkDetection()throws Exception {
  var output=review("claim");output.putArray("decisions");var report=result(data("claim"),output);
  assertEquals(1,inventory(report).at("/graphProposalCoverage/acceptedReceipts").asInt());assertTrue(inventory(report).path("graphUnreviewedLinks").isEmpty());
  assertEquals("partial",report.path("status").asText());assertEquals(1,inventory(report).path("unlinkedCandidateIds").size());assertTrue(report.path("cards").isEmpty());
 }
 @Test void sameSourceWithDifferentQuoteCannotCloseAProposal()throws Exception {
  var output=review("claim");((ObjectNode)output.at("/conditionResolutions/0/targets/0")).put("claimQuote","All files");
  var report=result(data("claim"),output);assertEquals("partial",report.path("status").asText());assertEquals(1,inventory(report).path("graphUnreviewedLinks").size());
 }
 @Test void linkedNegativeComparisonsMustBeWholeExactAndComplete()throws Exception {
  for(String field:List.of("claimMeaning","conditionEffectOnClaim","reason")) {
   var output=review("claim");var bad=comparison("other");bad.put(field,"");((ArrayNode)output.at("/conditionResolutions/0/consideredClaims")).add(bad);
   var report=result(data("claim","other"),output);assertEquals("partial",report.path("status").asText());assertEquals(1,report.path("cards").size());assertEquals(1,inventory(report).path("graphComparisonFailures").size());
  }
  for(String quote:List.of("You can edit","Invented words")) {
   var output=review("claim");((ArrayNode)output.at("/conditionResolutions/0/consideredClaims")).add(comparison("other").put("claimQuote",quote));
   assertEquals(1,inventory(result(data("claim","other"),output)).path("graphUnreviewedLinks").size());
  }
 }
 @Test void unresolvedReceiptIsNotTreatedAsExplicitRejection()throws Exception {
  var output=review();((ObjectNode)output.at("/conditionResolutions/0")).put("status","unresolved");((ArrayNode)output.at("/conditionResolutions/0/consideredClaims")).set(0,comparison("claim"));
  var report=result(data("claim"),output);assertEquals(1,inventory(report).path("graphUnreviewedLinks").size());assertEquals(0,inventory(report).at("/graphProposalCoverage/declinedReceipts").asInt());
 }
 @Test void conflictingAcceptanceAndRejectionCannotPublishThatCard()throws Exception {
  var output=review("claim");((ArrayNode)output.at("/conditionResolutions/0/consideredClaims")).add(comparison("claim"));
  var report=result(data("claim"),output);assertEquals("partial",report.path("status").asText());assertTrue(report.path("cards").isEmpty());
  assertEquals("conflicting_receipts",inventory(report).at("/graphUnreviewedLinks/0/disposition").asText());
 }
 @Test void declinedPairCannotSurviveAsSupportedCard()throws Exception {
  var output=review();((ArrayNode)output.at("/conditionResolutions/0/consideredClaims")).set(0,comparison("claim"));
  ((ArrayNode)output.path("decisions")).add(card("claim"));
  var report=result(data("claim"),output);
  assertEquals("partial",report.path("status").asText());assertTrue(report.path("cards").isEmpty());
  assertEquals("conflicting_card",inventory(report).at("/graphUnreviewedLinks/0/disposition").asText());
  assertEquals(0,inventory(report).at("/graphProposalCoverage/declinedReceipts").asInt());
  assertEquals(1,inventory(report).path("unlinkedCandidateIds").size());
 }
 @Test void missingReceiptCannotPublishThatPairButKeepsAcceptedSibling()throws Exception {
  var output=review("claim");((ArrayNode)output.path("decisions")).add(card("other"));
  var report=result(data("claim","other"),output);
  assertEquals("partial",report.path("status").asText());assertEquals(1,report.path("cards").size());
  assertEquals("claim",report.at("/cards/0/anchor/sourceId").asText());
  assertEquals("unreviewed",inventory(report).at("/graphUnreviewedLinks/0/disposition").asText());
  assertEquals("other",inventory(report).at("/graphUnreviewedLinks/0/claimSourceId").asText());
 }
 @Test void declinedSiblingCannotPublishButIndependentAcceptedCardRemains()throws Exception {
  var output=review("claim");((ArrayNode)output.path("decisions")).add(card("other"));
  ((ArrayNode)output.at("/conditionResolutions/0/consideredClaims")).add(comparison("other"));
  var report=result(data("claim","other"),output);
  assertEquals("partial",report.path("status").asText());assertEquals(1,report.path("cards").size());
  assertEquals("claim",report.at("/cards/0/anchor/sourceId").asText());
  assertEquals("conflicting_card",inventory(report).at("/graphUnreviewedLinks/0/disposition").asText());
  assertEquals(1,inventory(report).at("/graphProposalCoverage/acceptedReceipts").asInt());
 }
 @Test void entirelyMissingConditionReceiptsCannotPublishGraphPairs()throws Exception {
  var output=review("claim");output.remove("conditionResolutions");
  var report=result(data("claim"),output);
  assertEquals("partial",report.path("status").asText());assertTrue(report.path("cards").isEmpty());
  assertEquals("unreviewed",inventory(report).at("/graphUnreviewedLinks/0/disposition").asText());
 }
 @Test void invalidGraphOrFinalReferenceKeepsGoodSiblingAndPendingWork()throws Exception {
  var data=data("claim","invented");var request=ContextGraphReviewReplay.request(data,f.f.input,json);
  assertEquals(1,json.readTree(request.at("/contents/0/parts/0/text").asText()).path("connectionProposals").size());
  var report=result(data,review("claim"));assertEquals(1,report.path("cards").size());assertEquals("partial",report.path("status").asText());assertEquals(1,inventory(report).path("graphRejectedReferences").size());
  var output=review("claim","other");((ObjectNode)output.at("/decisions/1/card/related/0")).put("endPart",99);
  var badFinal=result(data("claim","other"),output);assertEquals(1,badFinal.path("cards").size());assertEquals("partial",badFinal.path("status").asText());assertEquals(1,inventory(badFinal).path("unlinkedCandidateIds").size());
 }
 @Test void savedRequestTamperingCannotBorrowAnotherInventoryOrPrompt()throws Exception {
  var data=data("claim");var request=(ObjectNode)data.path("connectionGraphRequest");((ObjectNode)request.at("/systemInstruction/parts/0")).put("text","different instructions");
  assertThrows(IllegalArgumentException.class,()->ContextGraphReviewReplay.request(data,f.f.input,json));
  var another=data("claim");var body=(ObjectNode)json.readTree(another.at("/connectionGraphRequest/contents/0/parts/0/text").asText());body.putArray("candidates");
  ((ObjectNode)another.at("/connectionGraphRequest/contents/0/parts/0")).put("text",json.writeValueAsString(body));
  assertThrows(IllegalArgumentException.class,()->ContextGraphReviewReplay.result(another,review("claim"),f.f.input,json));
 }
 @Test void duplicateForeignComparisonsCannotBeCountedAsDeclines()throws Exception {
  var output=review("claim");var comparisons=(ArrayNode)output.at("/conditionResolutions/0/consideredClaims");comparisons.add(comparison("other")).add(comparison("other"));
  assertEquals(1,inventory(result(data("claim","other"),output)).path("graphUnreviewedLinks").size());
  var foreign=review("claim");((ArrayNode)foreign.at("/conditionResolutions/0/consideredClaims")).add(comparison("other").put("claimSourceId","foreign"));
  assertEquals(1,inventory(result(data("claim","other"),foreign)).path("graphComparisonFailures").size());
 }
 @Test void omittedTitleInspectionRemainsPartialEvenWithCompleteCandidateReceipts()throws Exception {
  var input=new EvaluationInput(new DocumentInfo("https://example.org","파일 공유 안내"),f.f.input.passages(),List.of());
  var data=data("claim");((ObjectNode)data.path("document")).put("title",input.document().title());
  ((ArrayNode)data.at("/conditionInventory/inspections")).addObject().put("sourceId","$title").put("status","none").put("reason","조건이 없는 안내 제목입니다.").putArray("items");
  data.set("connectionGraphRequest",ContextGuardConnectionGraph.request(data,input,json));
  var request=ContextGraphReviewReplay.request(data,input,json);var body=json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals("$title",body.at("/passages/0/id").asText());assertEquals(4,body.path("passages").size());
  var report=ContextGraphReviewReplay.result(data,review("claim"),input,json);
  assertEquals("partial",report.path("status").asText());assertEquals("$title",report.at("/coverage/unreviewedSourceIds/0").asText());assertEquals(1,report.path("cards").size());
 }
}
