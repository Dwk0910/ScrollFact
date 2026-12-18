package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContextGuardConditionLinkerTest {
 final ObjectMapper json=new ObjectMapper();final ContextGuardQualificationAuditTest f=new ContextGuardQualificationAuditTest();
 ObjectNode data() {
  ObjectNode data=json.valueToTree(f.input);var rows=data.putObject("conditionInventory").putArray("inspections");
  for(var p:f.input.passages()) {
   var row=rows.addObject().put("sourceId",p.id()).put("reason","원문 검토").put("status",p.id().equals("exception")?"found":"none");var items=row.putArray("items");
   if(p.id().equals("exception"))items.addObject().put("quote",p.text()).put("kind","exception").put("reason","공개 링크의 열람 범위");
  }return data;
 }
 ObjectNode output() {
  var out=json.createObjectNode();out.putArray("resolutions").addObject().put("candidateId","exception:condition-1").put("status","linked").put("reason","일반적인 비공개 설명을 제한").putArray("targets").add(f.audit().at("/inspections/2/impacts/0").deepCopy());return out;
 }
 @Test void omittingGeneratedReasonsKeepsCandidatesOriginalAndLessonsUnchanged()throws Exception {
  var data=data();var before=data.deepCopy();var baseline=ContextGuardConditionLinker.request(data,f.input,json);
  data.put("omitCandidateReasons",true);var request=ContextGuardConditionLinker.request(data,f.input,json);
  var old=(ObjectNode)json.readTree(baseline.at("/contents/0/parts/0/text").asText());
  var now=json.readTree(request.at("/contents/0/parts/0/text").asText());
  for(var c:old.path("candidates"))((ObjectNode)c).remove("reason");assertEquals(old,now);
  assertEquals(baseline.path("systemInstruction"),request.path("systemInstruction"));
  assertEquals(baseline.path("generationConfig"),request.path("generationConfig"));
  assertEquals(before.path("conditionInventory"),data.path("conditionInventory"));
  FailureLessons.verifyPayload(json.writeValueAsBytes(request));
  assertEquals(ContextGuardConditionLinker.validate(output(),before,f.input,json),ContextGuardConditionLinker.validate(output(),data,f.input,json));
 }
 @Test void inconsistentStatusDoesNotAcceptItsTargetsOrEraseValidSibling() {
  var data=data();var row=(ObjectNode)data.at("/conditionInventory/inspections/1");
  row.put("status","found");row.putArray("items").addObject().put("quote",f.input.passages().get(1).text()).put("kind","condition").put("reason","수집 후보");
  for(String status:List.of("no_applicable_claim","unresolved","linked")) {
   var out=output();var bad=((ArrayNode)out.path("resolutions")).addObject().put("candidateId","other:condition-1").put("status",status).put("reason","관계 검토");
   var targets=bad.putArray("targets");if(!status.equals("linked"))targets.add(out.at("/resolutions/0/targets/0").deepCopy());
   var result=ContextGuardConditionLinker.validate(out,data,f.input,json);
   assertEquals(1,result.path("proposedLinks").size());
   assertEquals("exception:condition-1",result.at("/proposedLinks/0/candidateId").asText());
   assertEquals("other:condition-1",result.at("/unlinkedCandidateIds/0").asText());
   assertTrue(result.path("noApplicableClaimCandidateIds").isEmpty());
   assertEquals("status_targets_mismatch",result.at("/rejectedTargets/0/reason").asText());
   assertEquals("partial",result.path("status").asText());
  }
 }
 @Test void linksKeepCandidateIdentityAndOriginalConditionQuote() {
  var result=ContextGuardConditionLinker.validate(output(),data(),f.input,json);
  assertEquals("exception:condition-1",result.at("/proposedLinks/0/candidateId").asText());assertEquals(f.input.passages().get(2).text(),result.at("/proposedLinks/0/qualifierQuote").asText());assertTrue(result.path("unlinkedCandidateIds").isEmpty());
 }
 @Test void missingResolutionAndEarlierInventoryGapRemainUnfinished() {
  var empty=json.createObjectNode();empty.putArray("resolutions");
  var missing=ContextGuardConditionLinker.validate(empty,data(),f.input,json);assertEquals("exception:condition-1",missing.at("/unlinkedCandidateIds/0").asText());
  var data=data();((ArrayNode)data.at("/conditionInventory/inspections")).remove(1);
  var result=ContextGuardConditionLinker.validate(output(),data,f.input,json);assertEquals("other",result.at("/unreviewedSourceIds/0").asText());assertEquals("partial",result.path("status").asText());
 }
 @Test void selfContainedAndUnresolvedRemainDifferentWithoutErasingCandidates() {
  for(String status:List.of("no_applicable_claim","unresolved")) {
   var out=output();((ObjectNode)out.at("/resolutions/0")).put("status",status);((ArrayNode)out.at("/resolutions/0/targets")).removeAll();
   ((ObjectNode)out.at("/resolutions/0")).putArray("consideredClaims").addObject().put("claimSourceId","other").put("claimQuote",f.input.passages().get(1).text()).put("reason","이 문장은 다른 작업을 설명합니다.");
   var result=ContextGuardConditionLinker.validate(out,data(),f.input,json);assertEquals(1,result.path("candidates").size());
   assertEquals(status.equals("unresolved")?1:0,result.path("unlinkedCandidateIds").size());assertEquals(status.equals("no_applicable_claim")?1:0,result.path("noApplicableClaimCandidateIds").size());
  }
 }
 @Test void negativeConclusionWithoutOtherClaimComparisonStaysUnresolved() {
  var out=output();var row=(ObjectNode)out.at("/resolutions/0");row.put("status","no_applicable_claim");
  ((ArrayNode)row.path("targets")).removeAll();row.putArray("consideredClaims");
  var result=ContextGuardConditionLinker.validate(out,data(),f.input,json);
  assertEquals("partial",result.path("status").asText());assertEquals(1,result.path("unlinkedCandidateIds").size());
  row.withArray("consideredClaims").addObject().put("claimSourceId","exception").put("claimQuote",f.input.passages().get(2).text()).put("reason","자기 자신을 비교");
  assertEquals("partial",ContextGuardConditionLinker.validate(out,data(),f.input,json).path("status").asText());
 }
 @Test void heldMethodOrNavigationCannotResolveTheCandidate() {
  for(String field:List.of("claimRole","applicability")) {
   var out=output();((ObjectNode)out.at("/resolutions/0/targets/0")).put(field,field.equals("claimRole")?"navigation":"different_action");
   var result=ContextGuardConditionLinker.validate(out,data(),f.input,json);assertTrue(result.path("proposedLinks").isEmpty());assertEquals(1,result.path("heldLinks").size());assertEquals(1,result.path("unlinkedCandidateIds").size());assertEquals(2,result.path("unreviewedSourceIds").size());
  }
 }
 @Test void rejectsForeignDuplicateCandidatesAndInventedTargetQuotes() {
  var foreign=output();((ObjectNode)foreign.at("/resolutions/0")).put("candidateId","made-up");assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionLinker.validate(foreign,data(),f.input,json));
  var duplicate=output();((ArrayNode)duplicate.path("resolutions")).add(duplicate.at("/resolutions/0").deepCopy());assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionLinker.validate(duplicate,data(),f.input,json));
  var bad=output();((ObjectNode)bad.at("/resolutions/0/targets/0")).put("claimQuote","Everything is private forever.");var result=ContextGuardConditionLinker.validate(bad,data(),f.input,json);assertEquals(1,result.path("rejectedTargets").size());assertEquals(1,result.path("unlinkedCandidateIds").size());assertTrue(result.path("proposedLinks").isEmpty());
 }
 @Test void badSiblingDoesNotEraseValidLinkOrPretendCandidateIsComplete() {
  var out=output();var targets=(ArrayNode)out.at("/resolutions/0/targets");
  var bad=(ObjectNode)targets.get(0).deepCopy();bad.put("claimSourceId","exception");targets.add(bad);
  var result=ContextGuardConditionLinker.validate(out,data(),f.input,json);
  assertEquals(1,result.path("proposedLinks").size());assertEquals(1,result.path("rejectedTargets").size());
  assertEquals(1,result.path("unlinkedCandidateIds").size());assertEquals("partial",result.path("status").asText());
 }
 @Test void compactReferencesExcludeSelfAndCannotBeBorrowedOrInvented()throws Exception {
  var data=data();data.put("linkReferences",true);
  var request=ContextGuardConditionLinker.request(data,f.input,json);
  var refs=json.readTree(request.at("/contents/0/parts/0/text").asText()).path("allowedClaimReferences");
  assertEquals(2,refs.size());for(var r:refs)assertNotEquals("exception",r.path("claimSourceId").asText());
  var out=output();var target=(ObjectNode)out.at("/resolutions/0/targets/0");String source=target.remove("claimSourceId").asText();
  int index=-1;for(var r:refs)if(r.path("claimSourceId").asText().equals(source))index=r.path("linkRef").asInt();
  target.put("linkRef",index);assertEquals(1,ContextGuardConditionLinker.validate(out,data,f.input,json).path("proposedLinks").size());
  target.put("linkRef",9999);assertEquals("partial",ContextGuardConditionLinker.validate(out,data,f.input,json).path("status").asText());
  var second=((ObjectNode)data.at("/conditionInventory/inspections/0"));second.put("status","found");
  second.withArray("items").addObject().put("quote",f.input.passages().get(0).text()).put("kind","condition").put("reason","두번째 조건");
  var all=ContextGuardConditionLinker.linkReferences(ContextGuardConditionLinker.inventory(data,f.input,json),f.input,json);
  target.put("linkRef",all.get(0).path("linkRef").asInt());
  assertEquals("partial",ContextGuardConditionLinker.validate(out,data,f.input,json).path("status").asText());
  GroqResearchReplay.validateCaptured("context-condition-linker",data,ContextGuardConditionLinker.request(data,f.input,json),f.input.passages(),json);
 }
 @Test void fixedCandidateKeysAvoidChoiceExplosionAndPreserveValidation()throws Exception {
  var data=data();data.put("keyedResolutions",true);
  var request=ContextGuardConditionLinker.request(data,f.input,json);
  var schema=request.at("/generationConfig/responseJsonSchema/properties/resolutions");
  assertEquals("object",schema.path("type").asText());
  var row=schema.path("properties").path("exception:condition-1");
  assertFalse(row.path("properties").has("candidateId"));
  assertEquals(2,row.at("/properties/targets/items/properties/claimSourceId/enum").size());
  var raw=json.createObjectNode();var value=(ObjectNode)output().at("/resolutions/0").deepCopy();value.remove("candidateId");
  raw.putObject("resolutions").set("exception:condition-1",value);
  assertEquals(1,ContextGuardConditionLinker.validate(raw,data,f.input,json).path("proposedLinks").size());
  var empty=json.createObjectNode();empty.putObject("resolutions");
  assertEquals("partial",ContextGuardConditionLinker.validate(empty,data,f.input,json).path("status").asText());
  GroqResearchReplay.validateCaptured("context-condition-linker",data,request,f.input.passages(),json);
 }
 @Test void constrainedTargetsCannotSelectTheConditionsOwnSource()throws Exception {
  var data=data();data.put("disallowSelfTargets",true);
  var request=ContextGuardConditionLinker.request(data,f.input,json);
  var variants=request.at("/generationConfig/responseJsonSchema/properties/resolutions/items/anyOf");
  assertEquals(1,variants.size());
  var row=variants.get(0);
  assertEquals("exception:condition-1",row.at("/properties/candidateId/enum/0").asText());
  for(String field:List.of("targets","consideredClaims")) {
   var allowed=row.at("/properties/"+field+"/items/properties/claimSourceId/enum");
   assertEquals(2,allowed.size());for(var id:allowed)assertNotEquals("exception",id.asText());
  }
  GroqResearchReplay.validateCaptured("context-condition-linker",data,request,f.input.passages(),json);
 }
 @Test void requestIncludesVerifiedInventoryAndCompleteOriginal()throws Exception {
  var data=data();var request=ContextGuardConditionLinker.request(data,f.input,json);var supplied=json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals(3,supplied.path("passages").size());assertEquals(1,supplied.path("candidates").size());
  GroqResearchReplay.validateCaptured("context-condition-linker",data,request,f.input.passages(),json);
 }
}
