package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGraphAnchorReviewReplayTest {
 final ContextGraphReviewReplayTest f=new ContextGraphReviewReplayTest();
 final ObjectMapper json=f.json;
 final EvaluationInput input=f.f.f.input;
 ObjectNode data(String... targets)throws Exception{return f.data(targets);}
 ObjectNode comparison(int index,String verdict){return json.createObjectNode().put("proposalIndex",index).put("verdict",verdict)
  .put("target","원문에 명시된 파일의 공개 범위를 대조했어요.").put("time","별도 시점 조건은 명시되어 있지 않아요.")
  .put("scope","링크를 가진 사람의 열람 범위예요.").put("reason","일반적인 비공개 설명과 공개 링크의 예외를 비교했어요.");}
 ObjectNode card(int... indexes){var card=json.createObjectNode().put("kind","condition").put("heading","공개 링크의 범위")
  .put("explanation","공개 링크로 공유된 파일은 링크를 가진 사람이 볼 수 있어요.").put("boundary","공개 링크로 공유된 파일에 관한 설명이에요.");
  var refs=card.putArray("relatedProposalIndexes");for(int index:indexes)refs.add(index);return card;}
 ObjectNode row(String anchor,String verdict,int... indexes){var row=json.createObjectNode().put("anchorSourceId",anchor).put("status","reviewed");
  var comparisons=row.putArray("comparisons");for(int index:indexes)comparisons.add(comparison(index,verdict));
  if(verdict.equals("applicable"))row.set("card",card(indexes));else row.putNull("card");return row;}
 ObjectNode output(JsonNode... rows){var output=json.createObjectNode();var array=output.putArray("rows");for(var row:rows)array.add(row);return output;}
 JsonNode result(JsonNode data,JsonNode output)throws Exception{return ContextGraphAnchorReviewReplay.result(data,output,input,json);}
 List<String> strings(JsonNode values){var result=new ArrayList<String>();values.forEach(value->result.add(value.asText()));return result;}

 @Test void requestKeepsEntireB829InputAndAllLessonsButOnlyNewOutputContract()throws Exception {
  var data=data("other","claim");data.putArray("selectedAnchorSourceIds").add("claim");var before=data.deepCopy();
  var baseline=ContextGraphReviewReplay.request(data,input,json);var request=ContextGraphAnchorReviewReplay.request(data,input,json);
  var old=json.readTree(baseline.at("/contents/0/parts/0/text").asText());var body=(ObjectNode)json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals(List.of("claim","other"),strings(body.path("allAnchorSourceIds")));
  assertEquals(List.of("claim"),strings(body.path("selectedAnchorSourceIds")));
  assertEquals(2,body.path("connectionProposals").size());assertEquals(3,body.path("passages").size());
  assertEquals(1,body.path("conditionCandidates").size());
  body.remove(List.of("allAnchorSourceIds","selectedAnchorSourceIds"));
  int index=0;for(var p:body.path("connectionProposals"))assertEquals(index++,((ObjectNode)p).remove("proposalIndex").asInt());
  assertEquals(old,body);assertEquals(before,data);
  assertEquals(FailureLessons.appendTo(ContextGraphAnchorReviewReplay.PROMPT),request.at("/systemInstruction/parts/0/text").asText());
  FailureLessons.verifyPayload(json.writeValueAsBytes(request));
  var schema=request.at("/generationConfig/responseJsonSchema");assertEquals(1,schema.path("properties").size());assertTrue(schema.path("properties").has("rows"));
  assertEquals(json.valueToTree(List.of("object","null")),schema.at("/properties/rows/items/properties/card/type"));
 }
 @Test void batchesUseOriginalSourceOrderWithoutDroppingAnyInput()throws Exception {
  var data=data("other","claim");var batches=ContextGraphAnchorReviewReplay.batches(data,input,1,json);
  assertEquals(2,batches.size());assertEquals(List.of("claim"),strings(batches.get(0).path("selectedAnchorSourceIds")));
  assertEquals(List.of("other"),strings(batches.get(1).path("selectedAnchorSourceIds")));
  for(var batch:batches){var copy=(ObjectNode)batch.deepCopy();copy.remove("selectedAnchorSourceIds");assertEquals(data,copy);
   var request=ContextGraphAnchorReviewReplay.request(batch,input,json);FailureLessons.verifyPayload(json.writeValueAsBytes(request));
   assertEquals(2,json.readTree(request.at("/contents/0/parts/0/text").asText()).path("connectionProposals").size());}
  assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.batches(data,input,0,json));
  assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.batches(batches.get(0),input,1,json));
 }
 @Test void invalidSelectedAnchorCannotSilentlyBroadenTheTask()throws Exception {
  for(List<String> ids:List.of(List.of("foreign"),List.of("exception"),List.of("claim","claim"),List.<String>of())){
   var data=data("claim");data.set("selectedAnchorSourceIds",json.valueToTree(ids));
   assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.request(data,input,json));}
 }
 @Test void acceptedAndDeclinedProposalsNeedNoInventedInspection()throws Exception {
  var report=result(data("claim","other"),output(row("claim","applicable",0),row("other","not_applicable",1)));
  assertEquals("graph_scope_reviewed_not_quality_proof",report.path("status").asText());assertEquals(1,report.path("cards").size());
  assertEquals(input.passages().get(0).text(),report.at("/cards/0/anchor/quote").asText());
  assertEquals(input.passages().get(2).text(),report.at("/cards/0/related/0/quote").asText());
  assertEquals(1,report.at("/graphScope/acceptedReceipts").asInt());assertEquals(1,report.at("/graphScope/declinedReceipts").asInt());
  assertFalse(report.has("inspections"));assertFalse(report.has("coverage"));assertTrue(report.path("graphUnreviewedLinks").isEmpty());
  for(String field:List.of("fullSourceCoverageVerified","outsideGraphRelationsReviewed","semanticAccuracyVerified"))assertFalse(report.path("graphScope").path(field).asBoolean(true));
 }
 @Test void nonselectedAnchorAlwaysRemainsPendingEvenIfModelReturnsIt()throws Exception {
  var data=data("claim","other");data.putArray("selectedAnchorSourceIds").add("claim");
  var report=result(data,output(row("claim","applicable",0),row("other","not_applicable",1)));
  assertEquals(1,report.path("cards").size());assertEquals("partial",report.path("status").asText());
  assertEquals("other",report.at("/graphUnreviewedLinks/0/claimSourceId").asText());
  assertEquals("unselected_anchor",report.at("/anchorReviewFailures/0/reason").asText());
 }
 @Test void foreignAndDuplicateProposalIndexesCannotApproveAnotherAnchor()throws Exception {
  var wrong=row("claim","applicable",1);var good=row("other","applicable",1);
  var report=result(data("claim","other"),output(wrong,good));assertEquals(1,report.path("cards").size());
  assertEquals("other",report.at("/cards/0/anchor/sourceId").asText());assertEquals(0,report.at("/graphUnreviewedLinks/0/proposalIndex").asInt());
  var duplicate=row("claim","applicable",0);((ArrayNode)duplicate.path("comparisons")).add(comparison(0,"not_applicable"));
  var duplicated=result(data("claim","other"),output(duplicate,good));assertEquals(1,duplicated.path("cards").size());assertEquals(1,duplicated.path("graphUnreviewedLinks").size());
 }
 @Test void duplicateOrMissingAnchorDoesNotEraseIndependentGoodCard()throws Exception {
  var data=data("claim","other");var good=row("other","applicable",1);
  for(var out:List.of(output(good),output(row("claim","applicable",0),row("claim","not_applicable",0),good))){
   var report=result(data,out);assertEquals(1,report.path("cards").size());assertEquals("other",report.at("/cards/0/anchor/sourceId").asText());assertEquals("partial",report.path("status").asText());}
 }
 @Test void applicableWithoutCardOrWithoutComparisonCannotPublish()throws Exception {
  var missing=row("claim","applicable",0);missing.putNull("card");
  var noComparison=row("claim","applicable",0);noComparison.putArray("comparisons");
  for(var row:List.of(missing,noComparison)){
   var report=result(data("claim"),output(row));assertTrue(report.path("cards").isEmpty());assertEquals(1,report.path("graphUnreviewedLinks").size());}
 }
 @Test void declinedOrUncertainComparisonCannotBeUsedByCard()throws Exception {
  for(String verdict:List.of("not_applicable","uncertain")){
   var bad=row("claim",verdict,0);bad.set("card",card(0));
   var report=result(data("claim","other"),output(bad,row("other","applicable",1)));
   assertEquals(1,report.path("cards").size());assertEquals("other",report.at("/cards/0/anchor/sourceId").asText());
   assertEquals(1,report.path("graphUnreviewedLinks").size());assertEquals(0,report.at("/graphScope/declinedReceipts").asInt());}
 }
 @Test void uncertainAnchorCannotUseApparentlyDefiniteComparisons()throws Exception {
  var uncertain=row("claim","applicable",0);uncertain.put("status","uncertain");
  var report=result(data("claim"),output(uncertain));assertTrue(report.path("cards").isEmpty());assertEquals(1,report.path("graphUnreviewedLinks").size());
 }
 @Test void malformedComparisonFieldsStayPending()throws Exception {
  for(String field:List.of("target","time","scope","reason")){
   var bad=row("claim","applicable",0);((ObjectNode)bad.at("/comparisons/0")).put(field,"");
   assertEquals(1,result(data("claim"),output(bad)).path("graphUnreviewedLinks").size());}
  var unknown=row("claim","applicable",0);((ObjectNode)unknown.at("/comparisons/0")).put("newSourceId","other");
  assertTrue(result(data("claim"),output(unknown)).path("cards").isEmpty());
  var numeric=row("claim","applicable",0);((ObjectNode)numeric.at("/comparisons/0")).put("proposalIndex","0");
  assertTrue(result(data("claim"),output(numeric)).path("cards").isEmpty());
 }
 @Test void malformedCardCannotResolveApprovedReceiptsOrEraseSibling()throws Exception {
  for(String field:List.of("heading","explanation","boundary")){
   var bad=row("claim","applicable",0);((ObjectNode)bad.path("card")).put(field,"");
   var report=result(data("claim","other"),output(bad,row("other","applicable",1)));
   assertEquals(1,report.path("cards").size());assertEquals("other",report.at("/cards/0/anchor/sourceId").asText());assertEquals(1,report.path("graphUnreviewedLinks").size());}
  var invented=row("claim","applicable",0);((ObjectNode)invented.path("card")).put("anchorQuote","made up");
  assertTrue(result(data("claim"),output(invented)).path("cards").isEmpty());
 }
 @Test void allApplicableConditionsForAnAnchorMustReachTheSingleCard()throws Exception {
  var data=data("claim");var second=((ArrayNode)data.at("/conditionInventory/inspections/1/items")).addObject();
  ((ObjectNode)data.at("/conditionInventory/inspections/1")).put("status","found");
  second.put("quote",input.passages().get(1).text()).put("kind","condition").put("reason","두 번째 조건 후보");
  var graph=((ArrayNode)data.at("/connectionGraphOutput/resolutions")).addObject().put("candidateId","other:condition-1").put("status","proposed");
  graph.putArray("targets").add(f.ref("claim"));graph.putArray("considered");
  data.set("connectionGraphRequest",ContextGuardConnectionGraph.request(data,input,json));
  var incomplete=row("claim","applicable",0,1);incomplete.set("card",card(0));
  var rejected=result(data,output(incomplete));assertTrue(rejected.path("cards").isEmpty());assertEquals(2,rejected.path("graphUnreviewedLinks").size());
  var accepted=result(data,output(row("claim","applicable",0,1)));assertEquals(1,accepted.path("cards").size());assertEquals(2,accepted.at("/cards/0/related").size());assertTrue(accepted.path("graphUnreviewedLinks").isEmpty());
 }
 @Test void invalidSavedGraphReferencesRemainVisibleWithoutDroppingValidProposal()throws Exception {
  var report=result(data("claim","foreign"),output(row("claim","applicable",0)));
  assertEquals(1,report.path("cards").size());assertEquals(1,report.path("graphRejectedReferences").size());assertEquals("partial",report.path("status").asText());
 }
 @Test void alteredSavedRequestIsRejectedBeforePreparingOrAcceptingCards()throws Exception {
  var data=data("claim");((ObjectNode)data.at("/connectionGraphRequest/systemInstruction/parts/0")).put("text","different instructions");
  assertThrows(IllegalArgumentException.class,()->ContextGraphAnchorReviewReplay.request(data,input,json));
  assertThrows(IllegalArgumentException.class,()->ContextGraphAnchorReviewReplay.result(data,output(row("claim","applicable",0)),input,json));
 }
 @Test void savedGraphCannotBeReboundToDifferentOriginalText()throws Exception {
  var passages=new ArrayList<>(input.passages());var old=passages.get(0);
  passages.set(0,new Passage(old.id(),old.selector(),"Only the current folder is private."));
  var changed=new EvaluationInput(input.document(),passages,List.of());var data=data("claim");
  assertThrows(IllegalArgumentException.class,()->ContextGraphAnchorReviewReplay.request(data,changed,json));
  assertThrows(IllegalArgumentException.class,()->ContextGraphAnchorReviewReplay.result(data,output(row("claim","applicable",0)),changed,json));
 }
 @Test void negativeDiscoveryDoesNotPretendFullDocumentCoverage()throws Exception {
  var report=result(data(),output());assertTrue(report.path("cards").isEmpty());
  assertEquals(0,report.at("/graphScope/expectedProposals").asInt());assertFalse(report.at("/graphScope/outsideGraphRelationsReviewed").asBoolean(true));
  assertFalse(report.path("conditionInventory").path("unlinkedCandidateIds").isEmpty());
 }
 @Test void wholeLongParagraphCannotBeSilentlyReplacedByShortDiscoveryQuote()throws Exception {
  var passages=new ArrayList<Passage>();
  for(var p:input.passages())passages.add(p.id().equals("claim")?new Passage(p.id(),p.selector(),p.text()+" This retains the rest of the paragraph.".repeat(40)):p);
  var longInput=new EvaluationInput(input.document(),passages,List.of());
  var data=data("claim");data.set("passages",json.valueToTree(passages));data.set("connectionGraphRequest",ContextGuardConnectionGraph.request(data,longInput,json));
  var report=ContextGraphAnchorReviewReplay.result(data,output(row("claim","applicable",0)),longInput,json);
  assertTrue(report.path("cards").isEmpty());assertEquals(1,report.path("graphUnreviewedLinks").size());
  assertTrue(report.path("anchorReviewFailures").toString().contains("whole_anchor_too_long"));
 }
 @Test void mergeCombinesOnlyAuthorizedBatchReceiptsAndReassignsCardIdsInSourceOrder()throws Exception {
  var data=data("other","claim");var before=data.deepCopy();var batches=ContextGraphAnchorReviewReplay.batches(data,input,1,json);
  var outputs=List.<JsonNode>of(output(row("claim","applicable",1)),output(row("other","applicable",0)));
  var copied=batches.stream().map(JsonNode::deepCopy).toList();var oldOutputs=outputs.stream().map(JsonNode::deepCopy).toList();
  var report=ContextGraphAnchorReviewReplay.merge(data,List.of(batches.get(1),batches.get(0)),List.of(outputs.get(1),outputs.get(0)),input,json);
  assertEquals("graph_scope_reviewed_not_quality_proof",report.path("status").asText());assertEquals(2,report.path("cards").size());
  assertEquals("claim",report.at("/cards/0/anchor/sourceId").asText());assertEquals("context-1",report.at("/cards/0/id").asText());
  assertEquals("other",report.at("/cards/1/anchor/sourceId").asText());assertEquals("context-2",report.at("/cards/1/id").asText());
  assertEquals(2,report.at("/graphScope/acceptedReceipts").asInt());assertTrue(report.path("graphUnreviewedLinks").isEmpty());
  assertEquals(before,data);assertEquals(copied,batches);assertEquals(oldOutputs,outputs);
  for(String field:List.of("fullSourceCoverageVerified","outsideGraphRelationsReviewed","semanticAccuracyVerified"))assertFalse(report.path("graphScope").path(field).asBoolean(true));
 }
 @Test void mergeCannotLaunderAnotherBatchAnchorFromRawRows()throws Exception {
  var data=data("claim","other");var batches=ContextGraphAnchorReviewReplay.batches(data,input,1,json);
  var misplaced=output(row("claim","applicable",0),row("other","applicable",1));
  var report=ContextGraphAnchorReviewReplay.merge(data,batches,List.of(misplaced,output()),input,json);
  assertEquals(1,report.path("cards").size());assertEquals("claim",report.at("/cards/0/anchor/sourceId").asText());
  assertEquals("other",report.at("/graphUnreviewedLinks/0/claimSourceId").asText());assertEquals("unreviewed",report.at("/graphUnreviewedLinks/0/disposition").asText());
  assertEquals("partial",report.path("status").asText());assertTrue(report.path("anchorReviewFailures").toString().contains("unselected_anchor"));
  var declined=ContextGraphAnchorReviewReplay.merge(data,batches,List.of(misplaced,output(row("other","not_applicable",1))),input,json);
  assertEquals(1,declined.path("cards").size());assertEquals("declined_receipt",declined.at("/graphProposalReceipts/1/disposition").asText());
 }
 @Test void mergePreservesGoodBatchWhenAnotherOutputFailsOrWasNotRun()throws Exception {
  var data=data("claim","other");var batches=ContextGraphAnchorReviewReplay.batches(data,input,1,json);var good=output(row("claim","applicable",0));
  for(JsonNode bad:List.of(NullNode.instance,json.createObjectNode().put("rows","invalid"))){
   var report=ContextGraphAnchorReviewReplay.merge(data,batches,List.of(good,bad),input,json);
   assertEquals(1,report.path("cards").size());assertEquals(1,report.path("graphUnreviewedLinks").size());assertEquals("other",report.at("/graphScope/unreviewedAnchorSourceIds/0").asText());
   assertEquals(1,report.at("/anchorReviewFailures/0/batchIndex").asInt());}
  var partial=ContextGraphAnchorReviewReplay.merge(data,List.of(batches.get(0)),List.of(good),input,json);
  assertEquals(1,partial.path("cards").size());assertEquals(1,partial.path("graphUnreviewedLinks").size());
  var empty=ContextGraphAnchorReviewReplay.merge(data,List.of(),List.of(),input,json);assertEquals(2,empty.path("graphUnreviewedLinks").size());
 }
 @Test void mergeRejectsOverlappingScopeOrMutatedOriginalBeforeAcceptingOutput()throws Exception {
  var data=data("claim","other");var batches=ContextGraphAnchorReviewReplay.batches(data,input,1,json);var good=output(row("claim","applicable",0));
  assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.merge(data,List.of(batches.get(0),batches.get(0)),List.of(good,good),input,json));
  var changed=(ObjectNode)batches.get(1).deepCopy();((ObjectNode)changed.path("document")).put("title","다른 원문");
  assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.merge(data,List.of(batches.get(0),changed),List.of(good,output()),input,json));
  assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.merge(data,List.of(data),List.of(good),input,json));
  assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.merge(data,batches,List.of(good),input,json));
  assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.merge(batches.get(0),List.of(),List.of(),input,json));
 }
 @Test void mergeKeepsRejectedGraphReferencesAndOriginalInputBinding()throws Exception {
  var data=data("claim","foreign");var batches=ContextGraphAnchorReviewReplay.batches(data,input,1,json);
  var report=ContextGraphAnchorReviewReplay.merge(data,batches,List.of(output(row("claim","applicable",0))),input,json);
  assertEquals(1,report.path("cards").size());assertEquals(1,report.path("graphRejectedReferences").size());assertEquals("partial",report.path("status").asText());
  var passages=new ArrayList<>(input.passages());passages.set(0,new Passage("claim","p","Only selected folders are private."));
  var changed=new EvaluationInput(input.document(),passages,List.of());
  assertThrows(IllegalArgumentException.class,()->ContextGraphAnchorReviewReplay.merge(data,batches,List.of(output(row("claim","applicable",0))),changed,json));
 }
 @Test void mergeAcceptsMoreThan24AnchorsOnlyAfterIndependentSmallBatchValidation()throws Exception {
  var passages=new ArrayList<Passage>();for(int i=0;i<25;i++)passages.add(new Passage("claim-"+i,"p","Item "+i+" can be exported."));
  passages.add(new Passage("condition","p","Only owners may export items."));
  var manyInput=new EvaluationInput(new DocumentInfo("https://example.org/many",""),passages,List.of());
  ObjectNode data=json.valueToTree(manyInput);data.put("wholeParagraphAnchor",true);var inspections=data.putObject("conditionInventory").putArray("inspections");
  for(var p:passages){boolean condition=p.id().equals("condition");var inspection=inspections.addObject().put("sourceId",p.id()).put("status",condition?"found":"none").put("reason","원문 검토");
   var items=inspection.putArray("items");if(condition)items.addObject().put("quote",p.text()).put("kind","condition").put("reason","소유자 권한 조건");}
  var graph=data.putObject("connectionGraphOutput").putArray("resolutions").addObject().put("candidateId","condition:condition-1").put("status","proposed");
  var targets=graph.putArray("targets");for(int i=0;i<25;i++)targets.add(f.ref("claim-"+i));graph.putArray("considered");
  data.set("connectionGraphRequest",ContextGuardConnectionGraph.request(data,manyInput,json));
  var batches=ContextGraphAnchorReviewReplay.batches(data,manyInput,3,json);assertEquals(9,batches.size());var outputs=new ArrayList<JsonNode>();
  for(var batch:batches){var output=output();var rows=(ArrayNode)output.path("rows");for(var anchor:batch.path("selectedAnchorSourceIds"))rows.add(row(anchor.asText(),"applicable",Integer.parseInt(anchor.asText().substring(6))));outputs.add(output);}
  assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.result(data,output(),manyInput,json));
  var report=ContextGraphAnchorReviewReplay.merge(data,batches,outputs,manyInput,json);
  assertEquals(25,report.path("cards").size());assertEquals(25,report.at("/graphScope/acceptedReceipts").asInt());assertTrue(report.path("graphUnreviewedLinks").isEmpty());
  assertEquals("context-25",report.at("/cards/24/id").asText());assertEquals("graph_scope_reviewed_not_quality_proof",report.path("status").asText());
 }
 @Test void presentationOptionDefaultsToUnchangedB831ContractAndFalseRemainsIdentical()throws Exception {
  var original=data("claim");var legacy=ContextGraphAnchorReviewReplay.request(original,input,json);
  assertEquals(FailureLessons.appendTo(ContextGraphAnchorReviewReplay.PROMPT),legacy.at("/systemInstruction/parts/0/text").asText());
  assertFalse(legacy.at("/systemInstruction/parts/0/text").asText().contains(ContextGraphAnchorReviewReplay.PRESENTATION_MARKER));
  var disabled=original.deepCopy();disabled.put("presentationFidelity",false);
  assertEquals(legacy,ContextGraphAnchorReviewReplay.request(disabled,input,json));
  GroqResearchReplay.validateCaptured("context-graph-anchor-review",original,legacy,input.passages(),json);
  GroqResearchReplay.validateCaptured("context-graph-anchor-review",disabled,legacy,input.passages(),json);
 }
 @Test void presentationModeChangesOnlyWritingInstructionsAndSendsAllFourLessonsAlongsideAll101()throws Exception {
  var data=data("claim");var base=ContextGraphAnchorReviewReplay.request(data,input,json);data.put("presentationFidelity",true);var before=data.deepCopy();
  var request=ContextGraphAnchorReviewReplay.request(data,input,json);String system=request.at("/systemInstruction/parts/0/text").asText();
  assertEquals(base.path("contents"),request.path("contents"));assertEquals(base.path("generationConfig"),request.path("generationConfig"));assertEquals(before,data);
  assertTrue(system.contains(ContextGraphAnchorReviewReplay.FIDELITY_WRITING_INSTRUCTIONS));assertFalse(system.contains(ContextGraphAnchorReviewReplay.ORIGINAL_WRITING_INSTRUCTIONS));
  String lessons=ContextGraphAnchorReviewReplay.presentationLessons(json);assertTrue(system.contains(lessons));assertEquals(4,json.readTree(lessons).path("examples").size());
  assertEquals(system.indexOf(ContextGraphAnchorReviewReplay.PRESENTATION_MARKER),system.lastIndexOf(ContextGraphAnchorReviewReplay.PRESENTATION_MARKER));
  FailureLessons.verifyPayload(json.writeValueAsBytes(request));
  GroqResearchReplay.validateCaptured("context-graph-anchor-review",data,request,input.passages(),json);
 }
 @Test void presentationFlagMustBeBooleanAtEveryEntryPoint()throws Exception {
  for(JsonNode value:List.of(NullNode.instance,json.getNodeFactory().textNode("true"),json.getNodeFactory().numberNode(1),json.createObjectNode())){
   var data=data("claim");data.set("presentationFidelity",value);
   assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.request(data,input,json));
   assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.batches(data,input,3,json));
   assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.result(data,output(row("claim","applicable",0)),input,json));
   assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.merge(data,List.of(),List.of(),input,json));
  }
 }
 @Test void capturedFidelityRequestCannotLoseOrAlterAnySupplementaryLesson()throws Exception {
  var data=data("claim");data.put("presentationFidelity",true);var captured=ContextGraphAnchorReviewReplay.request(data,input,json);
  String lessons=ContextGraphAnchorReviewReplay.presentationLessons(json);String system=captured.at("/systemInstruction/parts/0/text").asText();
  for(int index=0;index<4;index++){
   var missing=(ObjectNode)json.readTree(lessons);((ArrayNode)missing.path("examples")).remove(index);
   var changed=(ObjectNode)captured.deepCopy();((ObjectNode)changed.at("/systemInstruction/parts/0")).put("text",system.replace(lessons,json.writeValueAsString(missing)));
   assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-graph-anchor-review",data,changed,input.passages(),json));
  }
  var edited=(ObjectNode)json.readTree(lessons);((ObjectNode)edited.at("/examples/0")).put("good","변경된 모범 답안");
  var changed=(ObjectNode)captured.deepCopy();((ObjectNode)changed.at("/systemInstruction/parts/0")).put("text",system.replace(lessons,json.writeValueAsString(edited)));
  assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-graph-anchor-review",data,changed,input.passages(),json));
  var missing101=(ObjectNode)captured.deepCopy();((ObjectNode)missing101.at("/systemInstruction/parts/0")).put("text",ContextGraphAnchorReviewReplay.FIDELITY_WRITING_INSTRUCTIONS+lessons);
  assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-graph-anchor-review",data,missing101,input.passages(),json));
 }
 @Test void capturedRequestCannotBeReboundAcrossPresentationModes()throws Exception {
  var oldCase=data("claim");var newCase=oldCase.deepCopy();newCase.put("presentationFidelity",true);
  var oldRequest=ContextGraphAnchorReviewReplay.request(oldCase,input,json);var newRequest=ContextGraphAnchorReviewReplay.request(newCase,input,json);
  assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-graph-anchor-review",newCase,oldRequest,input.passages(),json));
  assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-graph-anchor-review",oldCase,newRequest,input.passages(),json));
 }
 ObjectNode lessonFixture(){var fixture=json.createObjectNode();var examples=fixture.putArray("examples");for(int i=0;i<4;i++){
  var example=examples.addObject().put("id","lesson-"+i);for(String field:List.of("title","source","bad","why","good","boundary"))example.put(field,"검사할 문자열");}return fixture;}
 String validatedLessons(JsonNode value)throws Exception{return ContextGraphAnchorReviewReplay.presentationLessons(new ByteArrayInputStream(json.writeValueAsBytes(value)),json);}
 @Test void missingMalformedOrIncompleteSupplementaryFileFailsBeforeARequestCanBeSent()throws Exception {
  assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.presentationLessons(null,json));
  assertThrows(ReaderValidationFailure.class,()->ContextGraphAnchorReviewReplay.presentationLessons(new ByteArrayInputStream("not json".getBytes(StandardCharsets.UTF_8)),json));
  assertThrows(ReaderValidationFailure.class,()->validatedLessons(json.createObjectNode()));
  var missing=lessonFixture();((ArrayNode)missing.path("examples")).remove(3);assertThrows(ReaderValidationFailure.class,()->validatedLessons(missing));
  var extra=lessonFixture();((ArrayNode)extra.path("examples")).add(extra.at("/examples/0").deepCopy());assertThrows(ReaderValidationFailure.class,()->validatedLessons(extra));
  assertEquals(json.writeValueAsString(lessonFixture()),validatedLessons(lessonFixture()));
 }
 @Test void eachSupplementaryFieldMustBePresentNonemptyAndTextualWithUniqueIds()throws Exception {
  for(String field:List.of("id","title","source","bad","why","good","boundary")){
   var missing=lessonFixture();((ObjectNode)missing.at("/examples/0")).remove(field);assertThrows(ReaderValidationFailure.class,()->validatedLessons(missing));
   var blank=lessonFixture();((ObjectNode)blank.at("/examples/0")).put(field," ");assertThrows(ReaderValidationFailure.class,()->validatedLessons(blank));
   var numeric=lessonFixture();((ObjectNode)numeric.at("/examples/0")).put(field,2);assertThrows(ReaderValidationFailure.class,()->validatedLessons(numeric));
  }
  var duplicate=lessonFixture();((ObjectNode)duplicate.at("/examples/1")).put("id","lesson-0");assertThrows(ReaderValidationFailure.class,()->validatedLessons(duplicate));
 }
}
