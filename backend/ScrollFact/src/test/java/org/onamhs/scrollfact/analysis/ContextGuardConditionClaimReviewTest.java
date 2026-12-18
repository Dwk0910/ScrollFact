package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ContextGuardConditionClaimReviewTest {
 final ContextGuardConditionLinkerTest f=new ContextGuardConditionLinkerTest();
 ObjectNode output(){
  var out=f.json.createObjectNode();var rows=out.putArray("inspections");
  for(var p:f.f.input.passages()){
   var row=rows.addObject().put("sourceId",p.id()).put("status",p.id().equals("claim")?"linked":"no_link").put("reason","다른 구간의 조건과 비교함");
   var links=row.putArray("links");if(p.id().equals("claim")){
    var link=(ObjectNode)f.output().at("/resolutions/0/targets/0").deepCopy();link.put("candidateId","exception:condition-1");links.add(link);
   }
  }return out;
 }
 @Test void joinsConditionToReceivingClaimWithoutSelfContainedShortcut(){
  var r=ContextGuardConditionClaimReview.validate(output(),f.data(),f.f.input,f.json);
  assertEquals(1,r.path("proposedLinks").size());assertTrue(r.path("unreviewedClaimSourceIds").isEmpty());
  assertEquals("exception:condition-1",r.at("/proposedLinks/0/candidateId").asText());
 }
 @Test void missingClaimIsUnreviewedEvenWhenOtherClaimsHaveValidLinks(){
  var o=output();((ArrayNode)o.path("inspections")).remove(1);
  var r=ContextGuardConditionClaimReview.validate(o,f.data(),f.f.input,f.json);
  assertEquals(1,r.path("proposedLinks").size());assertEquals("other",r.at("/unreviewedClaimSourceIds/0").asText());assertEquals("partial",r.path("status").asText());
 }
 @Test void noLinkDoesNotProveCandidateSelfContained(){
  var o=output();((ObjectNode)o.at("/inspections/0")).put("status","no_link");((ArrayNode)o.at("/inspections/0/links")).removeAll();
  var r=ContextGuardConditionClaimReview.validate(o,f.data(),f.f.input,f.json);
  assertTrue(r.path("unreviewedClaimSourceIds").isEmpty());assertEquals(1,r.path("unlinkedCandidateIds").size());assertTrue(r.path("selfContainedCandidateIds").isEmpty());
 }
 @Test void rejectsForeignDuplicateAndMisassignedClaimReceipts(){
  for(String field:new String[]{"candidateId","claimSourceId"}){
   var o=output();((ObjectNode)o.at("/inspections/0/links/0")).put(field,"other");
   assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionClaimReview.validate(o,f.data(),f.f.input,f.json));
  }
  var o=output();((ArrayNode)o.path("inspections")).add(o.at("/inspections/0").deepCopy());
  assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionClaimReview.validate(o,f.data(),f.f.input,f.json));
 }
 @Test void uncertainSourceAndInvalidQuoteRemainPending(){
  var o=output();((ObjectNode)o.at("/inspections/1")).put("status","uncertain");((ObjectNode)o.at("/inspections/0/links/0")).put("claimQuote","invented");
  var r=ContextGuardConditionClaimReview.validate(o,f.data(),f.f.input,f.json);
  assertEquals(1,r.path("rejectedTargets").size());assertEquals("other",r.at("/unreviewedClaimSourceIds/0").asText());assertEquals(1,r.path("unlinkedCandidateIds").size());
 }
 @Test void batchesKeepFullOriginalAndMergeWithoutLosingCoverage()throws Exception{
  var batches=ContextGuardConditionClaimReview.batches(f.data(),f.f.input,2,f.json);
  assertEquals(2,batches.size());var outputs=new java.util.ArrayList<com.fasterxml.jackson.databind.JsonNode>();
  for(var batch:batches){
   assertEquals(f.data().path("passages"),batch.path("passages"));
   var out=f.json.createObjectNode();var rows=out.putArray("inspections");
   var ids=ContextGuardConditionClaimReview.requestedSources(batch,f.f.input);
   for(var row:output().path("inspections"))if(ids.contains(row.path("sourceId").asText()))rows.add(row);
   outputs.add(out);
   var req=ContextGuardConditionClaimReview.request(batch,f.f.input,f.json);
   GroqResearchReplay.validateCaptured("context-condition-claim-review",batch,req,f.f.input.passages(),f.json);
  }
  var result=ContextGuardConditionClaimReview.merge(f.data(),batches,outputs,f.f.input,f.json);
  assertEquals(1,result.path("proposedLinks").size());assertTrue(result.path("unreviewedClaimSourceIds").isEmpty());
  var partial=ContextGuardConditionClaimReview.merge(f.data(),batches.subList(0,1),outputs.subList(0,1),f.f.input,f.json);
  assertEquals(1,partial.path("unreviewedClaimSourceIds").size());
 }
 @Test void rejectsOverlappingBatchesAndUnrequestedClaims(){
  var batches=ContextGuardConditionClaimReview.batches(f.data(),f.f.input,2,f.json);
  assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionClaimReview.validate(output(),batches.get(0),f.f.input,f.json));
  var empty=f.json.createObjectNode();empty.putArray("inspections");
  assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionClaimReview.merge(f.data(),java.util.List.of(batches.get(0),batches.get(0)),java.util.List.of(empty,empty),f.f.input,f.json));
  var altered=(ObjectNode)batches.get(0).deepCopy();altered.put("extra","different original");
  assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionClaimReview.merge(f.data(),java.util.List.of(altered),java.util.List.of(empty),f.f.input,f.json));
 }
 @Test void capturedRequestPreservesWholeDocumentAndVerifiedInventory()throws Exception{
  var request=ContextGuardConditionClaimReview.request(f.data(),f.f.input,f.json);
  GroqResearchReplay.validateCaptured("context-condition-claim-review",f.data(),request,f.f.input.passages(),f.json);
  assertTrue(request.at("/generationConfig/responseJsonSchema/properties/inspections").isObject());
 }
}
