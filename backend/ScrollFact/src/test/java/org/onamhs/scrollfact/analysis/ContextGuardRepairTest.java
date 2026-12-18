package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextGuardRepairTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org",""),List.of(new Passage("p1","p","All devices work."),new Passage("p2","p","Only supported devices work.")),List.of());
 JsonNode inventory()throws Exception{return json.readTree("""
 {"inspections":[{"sourceId":"p1","status":"reviewed","finding":"needs_link","relatedSourceIds":["p2"],"reason":"범위 조건"},{"sourceId":"p2","status":"reviewed","finding":"self_contained","relatedSourceIds":[],"reason":"조건 명시"}],"decisions":[]}
 """);}
 @Test void explicitExpansionReplacesOnlyNamedCardAndKeepsAllEarlierEvidence()throws Exception {
  var original=inventory();var first=supportedDecision();
  var other=supportedDecision().deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)other.path("card")).put("heading","별도 안내");
  ((com.fasterxml.jackson.databind.node.ArrayNode)original.path("decisions")).add(first).add(other);
  var patch=inventory();var changed=(com.fasterxml.jackson.databind.node.ObjectNode)supportedDecision();
  changed.put("replacesDecisionIndex",0);
  ((com.fasterxml.jackson.databind.node.ObjectNode)changed.path("card")).put("heading","보완된 안내").put("explanation","기존 조건과 추가 조건을 함께 확인해요.");
  ((com.fasterxml.jackson.databind.node.ArrayNode)changed.at("/card/related")).addObject().put("sourceId","p3").put("quote","A reservation is required.");
  ((com.fasterxml.jackson.databind.node.ArrayNode)patch.path("decisions")).add(changed);
  var expanded=new EvaluationInput(input.document(),List.of(input.passages().get(0),input.passages().get(1),new Passage("p3","p","A reservation is required.")),List.of());
  var merged=ContextGuard.checkedRepair(original,patch,Set.of("p1","p2"),expanded);
  assertEquals(2,merged.path("decisions").size());
  assertEquals(2,original.path("decisions").size());
  assertEquals("지원 범위",original.at("/decisions/0/card/heading").asText());
  assertTrue(merged.path("decisions").toString().contains("별도 안내"));
  ((com.fasterxml.jackson.databind.node.ArrayNode)changed.at("/card/related")).remove(0);
  assertThrows(IllegalArgumentException.class,()->ContextGuard.checkedRepair(original,patch,Set.of("p1","p2"),expanded));
 }
 @Test void explicitReplacementRejectsUnknownDuplicateOrWrongAnchorWithoutMutatingOriginal()throws Exception {
  var original=inventory();((com.fasterxml.jackson.databind.node.ArrayNode)original.path("decisions")).add(supportedDecision());
  var snapshot=original.deepCopy();var patch=inventory();var changed=(com.fasterxml.jackson.databind.node.ObjectNode)supportedDecision();
  ((com.fasterxml.jackson.databind.node.ArrayNode)patch.path("decisions")).add(changed);
  for(int index:List.of(-2,1,999)) {
   changed.put("replacesDecisionIndex",index);
   assertThrows(IllegalArgumentException.class,()->ContextGuard.checkedRepair(original,patch,Set.of("p1","p2"),input));
  }
  changed.put("replacesDecisionIndex",0);
  ((com.fasterxml.jackson.databind.node.ArrayNode)patch.path("decisions")).add(changed.deepCopy());
  assertThrows(IllegalArgumentException.class,()->ContextGuard.checkedRepair(original,patch,Set.of("p1","p2"),input));
  ((com.fasterxml.jackson.databind.node.ArrayNode)patch.path("decisions")).remove(1);
  ((com.fasterxml.jackson.databind.node.ObjectNode)changed.at("/card/anchor")).put("sourceId","p2").put("quote","Only supported devices work.");
  assertThrows(Exception.class,()->ContextGuard.checkedRepair(original,patch,Set.of("p1","p2"),input));
  assertEquals(snapshot,original);
 }
 @Test void identicalOutOfScopeCardWithCorrectReplacementIndexIsANoOp()throws Exception {
  var original=inventory();((com.fasterxml.jackson.databind.node.ArrayNode)original.path("decisions")).add(supportedDecision());
  var patch=json.createObjectNode();patch.putArray("inspections");
  var repeat=(com.fasterxml.jackson.databind.node.ObjectNode)supportedDecision().deepCopy();repeat.put("replacesDecisionIndex",0);
  patch.putArray("decisions").add(repeat);
  var merged=ContextGuard.checkedRepair(original,patch,Set.of(),input);
  assertEquals(original,merged);
  repeat.put("replacesDecisionIndex",1);
  assertThrows(IllegalArgumentException.class,()->ContextGuard.checkedRepair(original,patch,Set.of(),input));
  repeat.put("replacesDecisionIndex",0);((com.fasterxml.jackson.databind.node.ObjectNode)repeat.path("card")).put("explanation","수정된 설명");
  assertThrows(IllegalArgumentException.class,()->ContextGuard.checkedRepair(original,patch,Set.of(),input));
 }
 @Test void repeatedInventoryIsStillIncomplete()throws Exception {
  var original=inventory();var targets=ContextGuard.repairTargets(original,input);
  assertEquals(Set.of("p1","p2"),targets);
  assertEquals("partial",ContextGuard.reviewed(ContextGuard.mergeRepair(original,inventory(),targets),input).status());
 }
 @Test void omittedSourceWithoutAnyLinkRowIsExplicitlyReviewedAndMerged()throws Exception {
  var original=inventory();
  var rows=(com.fasterxml.jackson.databind.node.ArrayNode)original.path("inspections");rows.remove(1);
  var first=(com.fasterxml.jackson.databind.node.ObjectNode)rows.get(0);
  first.put("finding","self_contained");first.putArray("relatedSourceIds");
  assertEquals(Set.of("p2"),ContextGuard.repairTargets(original,input));
  var patch=json.createObjectNode();patch.putArray("decisions");
  patch.putArray("inspections").add(inventory().path("inspections").get(1));
  var merged=ContextGuard.checkedRepair(original,patch,Set.of("p2"),input);
  assertEquals("completed",ContextGuard.reviewed(merged,input).status());
  assertEquals(2,merged.path("inspections").size());assertEquals(1,original.path("inspections").size());
 }
 @Test void uncertainOmittedSourceRemainsUnreviewedAfterRepair()throws Exception {
  var original=inventory();((com.fasterxml.jackson.databind.node.ArrayNode)original.path("inspections")).remove(1);
  var patch=json.createObjectNode();patch.putArray("decisions");
  var rows=patch.putArray("inspections");rows.add(original.path("inspections").get(0));
  rows.addObject().put("sourceId","p2").put("status","uncertain").put("finding","uncertain").put("reason","적용 범위를 확인하지 못함").putArray("relatedSourceIds");
  var report=ContextGuard.reviewed(ContextGuard.checkedRepair(original,patch,ContextGuard.repairTargets(original,input),input),input);
  assertEquals("partial",report.status());assertTrue(report.coverage().unreviewedSourceIds().contains("p2"));assertTrue(report.cards().isEmpty());
 }
 @Test void repairedExactLinkCompletesInventoryWithoutMutatingOriginal()throws Exception {
  var original=inventory();var patch=inventory();
  ((com.fasterxml.jackson.databind.node.ArrayNode)patch.path("decisions")).add(json.readTree("""
  {"verdict":"supported","target":"devices","time":"same","scope":"supported devices","relation":"restriction","card":{"kind":"scope","heading":"지원 범위","anchor":{"sourceId":"p1","quote":"All devices work."},"related":[{"sourceId":"p2","quote":"Only supported devices work."}],"explanation":"지원되는 기기에 한정됩니다.","boundary":"기기 범위를 확인하세요."}}
  """));
  var report=ContextGuard.reviewed(ContextGuard.mergeRepair(original,patch,Set.of("p1","p2")),input);
  assertEquals("completed",report.status());assertEquals(1,report.cards().size());assertTrue(original.path("decisions").isEmpty());
 }
 @Test void missingOrForeignInspectionCannotSilentlyReplaceReview()throws Exception {
  var original=inventory();
  assertThrows(IllegalArgumentException.class,()->ContextGuard.mergeRepair(original,json.readTree("{\"inspections\":[],\"decisions\":[]}"),Set.of("p1")));
  assertThrows(IllegalArgumentException.class,()->ContextGuard.mergeRepair(original,inventory(),Set.of("p1")));
 }
 @Test void unrelatedDecisionCannotEnterTargetedRepair()throws Exception {
  var original=inventory();var patch=inventory();
  ((com.fasterxml.jackson.databind.node.ArrayNode)patch.path("decisions")).add(json.readTree("{\"card\":{\"anchor\":{\"sourceId\":\"foreign\"},\"related\":[]}}"));
  assertThrows(IllegalArgumentException.class,()->ContextGuard.mergeRepair(original,patch,Set.of("p1","p2")));
 }
 @Test void probesProvideOnlyCuesNotDecisions(){
  var probes=ContextGuardProbes.collect(input);assertEquals(2,probes.size());
  assertEquals(List.of("broad_scope_wording"),probes.get(0).signals());
  assertEquals(List.of("conditional_or_limiting_wording"),probes.get(1).signals());
 }
 JsonNode supportedDecision()throws Exception {
  return json.readTree("""
  {"verdict":"supported","target":"devices","time":"same","scope":"supported devices","relation":"restriction","card":{"kind":"scope","heading":"지원 범위","anchor":{"sourceId":"p1","quote":"All devices work."},"related":[{"sourceId":"p2","quote":"Only supported devices work."}],"explanation":"지원되는 기기에 한정됩니다.","boundary":"기기 범위를 확인하세요."}}
  """);
 }
 @Test void invalidReplacementCannotEraseAnAlreadyVerifiedConnection()throws Exception {
  var original=inventory();
  ((com.fasterxml.jackson.databind.node.ArrayNode)original.path("decisions")).add(supportedDecision());
  var patch=original.deepCopy();
  ((com.fasterxml.jackson.databind.node.ObjectNode)patch.at("/decisions/0/card/related/0")).put("quote","Only supported devices work.1");
  assertThrows(ApiFailure.class,()->ContextGuard.checkedRepair(original,patch,Set.of("p1","p2"),input));
  assertEquals(1,ContextGuard.reviewed(original,input).cards().size());
  assertEquals("Only supported devices work.",original.at("/decisions/0/card/related/0/quote").asText());
 }
 @Test void validSemanticRetractionStillRemovesAnExactButUnrelatedConnection()throws Exception {
  var original=inventory();
  ((com.fasterxml.jackson.databind.node.ArrayNode)original.path("decisions")).add(supportedDecision());
  var patch=original.deepCopy();
  ((com.fasterxml.jackson.databind.node.ObjectNode)patch.at("/decisions/0")).put("verdict","unrelated");
  var merged=ContextGuard.checkedRepair(original,patch,Set.of("p1","p2"),input);
  var report=ContextGuard.reviewed(merged,input);
  assertTrue(report.cards().isEmpty());
  assertEquals("partial",report.status()); // still needs_link until explicitly reclassified
  assertEquals(1,ContextGuard.reviewed(original,input).cards().size());
 }
 @Test void unchangedOutOfTargetDecisionIsANoOpButAnyChangedClaimIsRejected()throws Exception {
  var original=inventory();
  ((com.fasterxml.jackson.databind.node.ArrayNode)original.path("decisions")).add(supportedDecision());
  var patch=json.createObjectNode();patch.putArray("decisions").add(supportedDecision());
  patch.putArray("inspections").addObject().put("sourceId","p3").put("status","reviewed").put("finding","self_contained").put("reason","별도 완결된 문장").putArray("relatedSourceIds");
  var passages=new ArrayList<>(input.passages());passages.add(new Passage("p3","p","Separate topic."));
  var expanded=new EvaluationInput(input.document(),passages,List.of());
  var merged=ContextGuard.checkedRepair(original,patch,Set.of("p3"),expanded);
  assertEquals(1,merged.path("decisions").size());assertEquals("completed",ContextGuard.reviewed(merged,expanded).status());
  ((com.fasterxml.jackson.databind.node.ObjectNode)patch.at("/decisions/0/card")).put("boundary","다른 기능에는 영향이 없습니다.");
  assertThrows(IllegalArgumentException.class,()->ContextGuard.checkedRepair(original,patch,Set.of("p3"),expanded));
  assertEquals(1,original.path("decisions").size());assertEquals(2,original.path("inspections").size());
 }
 @Test void quoteExtensionInRepairReplacesSameGuidanceButKeepsDifferentExplanation()throws Exception {
  var original=inventory();var patch=inventory();
  var card=json.createObjectNode();card.put("kind","condition").put("heading","같은 안내").put("explanation","같은 설명").put("boundary","같은 범위");
  card.putObject("anchor").put("sourceId","p1").put("quote","All devices work.");
  card.putArray("related").addObject().put("sourceId","p2").put("quote","Only supported devices work.");
  var first=json.createObjectNode();first.set("card",card);
  ((com.fasterxml.jackson.databind.node.ArrayNode)original.path("decisions")).add(first);
  var updated=first.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)updated.at("/card/related/0")).put("quote","Only supported devices work.1");
  ((com.fasterxml.jackson.databind.node.ArrayNode)patch.path("decisions")).add(updated);
  assertEquals(1,ContextGuard.mergeRepair(original,patch,Set.of("p1","p2")).path("decisions").size());
  var distinct=updated.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)distinct.path("card")).put("explanation","별도의 다른 조건 설명");
  ((com.fasterxml.jackson.databind.node.ArrayNode)patch.path("decisions")).add(distinct);
  assertEquals(2,ContextGuard.mergeRepair(original,patch,Set.of("p1","p2")).path("decisions").size());
 }
 @Test void anchorExpansionPreservesSeparateClaimsAndRejectsAmbiguousCollapse()throws Exception {
  var original=inventory();var patch=inventory();var first=supportedDecision();
  ((com.fasterxml.jackson.databind.node.ObjectNode)first.at("/card/anchor")).put("quote","devices");
  ((com.fasterxml.jackson.databind.node.ArrayNode)original.path("decisions")).add(first);
  var extended=first.deepCopy();
  ((com.fasterxml.jackson.databind.node.ObjectNode)extended.at("/card/anchor")).put("quote","All devices work.");
  ((com.fasterxml.jackson.databind.node.ArrayNode)patch.path("decisions")).add(extended);
  var merged=ContextGuard.checkedRepair(original,patch,Set.of("p1","p2"),input);
  assertEquals(1,merged.path("decisions").size());
  assertEquals("All devices work.",merged.at("/decisions/0/card/anchor/quote").asText());
  assertEquals("devices",original.at("/decisions/0/card/anchor/quote").asText());
  var separate=first.deepCopy();
  ((com.fasterxml.jackson.databind.node.ObjectNode)separate.at("/card/anchor")).put("quote","work.");
  ((com.fasterxml.jackson.databind.node.ArrayNode)original.path("decisions")).add(separate);
  assertEquals(3,ContextGuard.checkedRepair(original,patch,Set.of("p1","p2"),input).path("decisions").size());
  var distinct=first.deepCopy();
  ((com.fasterxml.jackson.databind.node.ObjectNode)distinct.at("/card/anchor")).put("quote","All");
  ((com.fasterxml.jackson.databind.node.ArrayNode)patch.path("decisions")).removeAll().add(distinct);
  assertEquals(3,ContextGuard.checkedRepair(original,patch,Set.of("p1","p2"),input).path("decisions").size());
 }

}
