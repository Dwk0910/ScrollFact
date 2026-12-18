package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardConnectionGraphTest {
 final ContextGuardConditionLinkerTest f=new ContextGuardConditionLinkerTest();
 final ObjectMapper json=f.json;
 ObjectNode reference(String source){return json.createObjectNode().put("sourceId",source).put("startPart",0).put("endPart",0);}
 ObjectNode output() {
  var output=json.createObjectNode();var row=output.putArray("resolutions").addObject().put("candidateId","exception:condition-1").put("status","proposed");
  row.putArray("targets").add(reference("claim"));row.putArray("considered");return output;
 }
 JsonNode validate(JsonNode output){return ContextGuardConnectionGraph.validate(output,f.data(),f.f.input,json);}
 @Test void restoresActualSourceWithoutInventingSemanticAuditOrCards() {
  var result=validate(output());
  assertEquals("graph_proposed_not_quality_proof",result.path("status").asText());
  assertEquals("All files are private.",result.at("/proposedLinks/0/claimQuote").asText());
  assertEquals(f.f.input.passages().get(2).text(),result.at("/proposedLinks/0/qualifierQuote").asText());
  assertFalse(result.at("/proposedLinks/0").has("assessment"));assertFalse(result.has("cards"));
  assertTrue(result.path("unreviewedCandidateIds").isEmpty());assertEquals(1,result.path("unverifiedCandidateIds").size());
 }
 @Test void negativeProposalRequiresOtherSourceButDoesNotCertifyNoApplicableClaim() {
  var output=output();var row=(ObjectNode)output.at("/resolutions/0");row.put("status","no_target_proposed");row.putArray("targets");
  assertEquals("partial",validate(output).path("status").asText());
  row.withArray("considered").add(reference("other"));var result=validate(output);
  assertEquals(1,result.path("noTargetProposedCandidateIds").size());assertEquals(1,result.path("unverifiedCandidateIds").size());
  assertFalse(result.has("noApplicableClaimCandidateIds"));assertTrue(result.path("proposedLinks").isEmpty());
 }
 @Test void malformedReferenceCannotEraseValidSiblingOrResolveCandidate() {
  var output=output();((ArrayNode)output.at("/resolutions/0/targets")).add(reference("invented"));var result=validate(output);
  assertEquals(1,result.path("proposedLinks").size());assertEquals(1,result.path("rejectedReferences").size());
  assertEquals(1,result.path("unreviewedCandidateIds").size());assertTrue(result.path("receivedCandidateIds").isEmpty());
 }
 @Test void selfDuplicateAndRewrittenOrOutOfRangeQuotesAreHeld() {
  var badReferences=List.of(reference("exception"),reference("claim").put("endPart",99),
   reference("claim").put("startPart",-1),reference("claim").put("quote","invented"),reference("claim").put("startPart",0.0));
  for(var bad:badReferences){var output=output();((ArrayNode)output.at("/resolutions/0/targets")).set(0,bad);var result=validate(output);assertTrue(result.path("proposedLinks").isEmpty());assertEquals(1,result.path("unreviewedCandidateIds").size());}
  var duplicate=output();((ArrayNode)duplicate.at("/resolutions/0/targets")).add(reference("claim"));
  assertEquals(1,validate(duplicate).path("proposedLinks").size());assertEquals(1,validate(duplicate).path("rejectedReferences").size());
 }
 @Test void mismatchedDispositionNeverLeaksTargets() {
  for(String status:List.of("uncertain","no_target_proposed","supported")) {
   var output=output();((ObjectNode)output.at("/resolutions/0")).put("status",status);var result=validate(output);
   assertTrue(result.path("proposedLinks").isEmpty());assertEquals(1,result.path("unreviewedCandidateIds").size());
  }
 }
 @Test void missingAndUncertainReceiptsRemainPending() {
  var empty=json.createObjectNode();empty.putArray("resolutions");assertEquals(1,validate(empty).path("unreviewedCandidateIds").size());
  var uncertain=output();var row=(ObjectNode)uncertain.at("/resolutions/0");row.put("status","uncertain");row.putArray("targets");
  var result=validate(uncertain);assertEquals(1,result.path("receivedCandidateIds").size());assertEquals(1,result.path("unreviewedCandidateIds").size());
 }
 @Test void rejectsForeignDuplicateAndUnrequestedCandidateIds() {
  var foreign=output();((ObjectNode)foreign.at("/resolutions/0")).put("candidateId","invented");assertThrows(ReaderValidationFailure.class,()->validate(foreign));
  var duplicate=output();duplicate.withArray("resolutions").add(duplicate.at("/resolutions/0"));assertThrows(ReaderValidationFailure.class,()->validate(duplicate));
  var data=twoCandidates();data.putArray("selectedCandidateIds").add("other:condition-1");
  assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.validate(output(),data,f.f.input,json));
  for(String id:List.of("invented","")){data.putArray("selectedCandidateIds").add(id);assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.request(data,f.f.input,json));}
  data.putArray("selectedCandidateIds").add("other:condition-1").add("other:condition-1");assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.request(data,f.f.input,json));
 }
 ObjectNode twoCandidates() {
  var data=f.data();var row=(ObjectNode)data.at("/conditionInventory/inspections/1");row.put("status","found");
  row.withArray("items").addObject().put("quote",f.f.input.passages().get(1).text()).put("kind","condition").put("reason","다른 조건 후보");return data;
 }
 @Test void batchScopeKeepsEveryOriginalCandidateAndEveryLessonInActualPayload()throws Exception {
  var data=twoCandidates();var baseline=data.deepCopy();data.putArray("selectedCandidateIds").add("exception:condition-1");
  var request=ContextGuardConnectionGraph.request(data,f.f.input,json);var body=json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals(3,body.path("passages").size());assertEquals(2,body.path("candidates").size());assertEquals(3,body.path("quoteParts").size());
  assertEquals(json.valueToTree(f.f.input.context()),body.path("context"));
  for(var candidate:body.path("candidates")){assertFalse(candidate.has("reason"));assertFalse(candidate.path("quote").asText().isBlank());}
  assertEquals(baseline.path("conditionInventory"),data.path("conditionInventory"));
  FailureLessons.verifyPayload(json.writeValueAsBytes(request));
  GroqResearchReplay.validateCaptured("context-connection-graph",data,request,f.f.input.passages(),json);
  var result=ContextGuardConnectionGraph.validate(output(),data,f.f.input,json);assertEquals("other:condition-1",result.at("/unreviewedCandidateIds/0").asText());
  ((ObjectNode)request.at("/systemInstruction/parts/0")).put("text","lessons removed");
  assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-connection-graph",data,request,f.f.input.passages(),json));
 }
 @Test void collectionGapsAreNotClearedByCompleteGraphReceipts() {
  var data=f.data();((ArrayNode)data.at("/conditionInventory/inspections")).remove(1);
  var result=ContextGuardConnectionGraph.validate(output(),data,f.f.input,json);
  assertEquals("partial",result.path("status").asText());assertEquals("other",result.at("/collectionUnreviewedSourceIds/0").asText());
 }
 @Test void largeInventoryBatchesPreserveAll183CandidatesAndPartialMerge()throws Exception {
  var passages=new ArrayList<Passage>();passages.add(new Passage("claim","p","You can export the project."));
  for(int i=0;i<183;i++)passages.add(new Passage("condition-"+i,"p","Export qualification number "+i+" applies to this project."));
  var input=new EvaluationInput(new DocumentInfo("https://example.org/long",""),passages,List.of());
  ObjectNode data=json.valueToTree(input);var rows=data.putObject("conditionInventory").putArray("inspections");
  for(var p:passages){var row=rows.addObject().put("sourceId",p.id()).put("status",p.id().equals("claim")?"none":"found").put("reason","조건 수집");var items=row.putArray("items");if(!p.id().equals("claim"))items.addObject().put("quote",p.text()).put("kind","condition").put("reason","수집 단계 후보");}
  var batches=ContextGuardConnectionGraph.batches(data,input,32,json);assertEquals(6,batches.size());assertEquals(23,batches.get(5).path("selectedCandidateIds").size());
  var outputs=new ArrayList<JsonNode>();var all=new HashSet<String>();
  for(var batch:batches) {
   assertEquals(data.path("passages"),batch.path("passages"));assertEquals(data.path("conditionInventory"),batch.path("conditionInventory"));
   var output=json.createObjectNode();var resolutions=output.putArray("resolutions");
   for(var id:batch.path("selectedCandidateIds")){assertTrue(all.add(id.asText()));var row=resolutions.addObject().put("candidateId",id.asText()).put("status","no_target_proposed");row.putArray("targets");row.putArray("considered").add(reference("claim"));}
   outputs.add(output);
  }
  assertEquals(183,all.size());var merged=ContextGuardConnectionGraph.merge(data,batches,outputs,input,json);
  assertEquals(183,merged.path("receivedCandidateIds").size());assertEquals(183,merged.path("unverifiedCandidateIds").size());assertTrue(merged.path("unreviewedCandidateIds").isEmpty());
  var partial=ContextGuardConnectionGraph.merge(data,batches.subList(0,1),outputs.subList(0,1),input,json);assertEquals(151,partial.path("unreviewedCandidateIds").size());
  assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.merge(data,List.of(batches.get(0),batches.get(0)),List.of(outputs.get(0),outputs.get(0)),input,json));
  var altered=(ObjectNode)batches.get(0).deepCopy();altered.put("changed","input");assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.merge(data,List.of(altered),List.of(outputs.get(0)),input,json));
 }
 @Test void requestMismatchAndEmptyInventoryDoNotInventWork()throws Exception {
  var data=f.data();var request=ContextGuardConnectionGraph.request(data,f.f.input,json);var body=(ObjectNode)json.readTree(request.at("/contents/0/parts/0/text").asText());body.putArray("candidates");
  ((ObjectNode)request.at("/contents/0/parts/0")).put("text",json.writeValueAsString(body));
  assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-connection-graph",data,request,f.f.input.passages(),json));
  var row=(ObjectNode)data.at("/conditionInventory/inspections/2");row.put("status","none");row.putArray("items");
  assertTrue(ContextGuardConnectionGraph.batches(data,f.f.input,32,json).isEmpty());
  var empty=json.createObjectNode();empty.putArray("resolutions");assertTrue(ContextGuardConnectionGraph.validate(empty,data,f.f.input,json).path("unverifiedCandidateIds").isEmpty());
 }
}
