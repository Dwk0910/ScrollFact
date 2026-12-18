package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextGuardQualificationAuditTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org",""),List.of(new Passage("claim","p","All files are private."),new Passage("other","p","You can edit file names."),new Passage("exception","p","Files shared by public link are visible to anyone holding the link.")),List.of());
 ObjectNode audit() {
  var root=json.createObjectNode();var rows=root.putArray("inspections");
  for(String id:List.of("claim","other","exception"))rows.addObject().put("sourceId",id).put("status","none").put("reason","검토함").putArray("impacts");
  var exception=(ObjectNode)rows.get(2);exception.put("status","qualifies");exception.withArray("impacts").addObject().put("claimSourceId","claim").put("claimQuote","All files are private.").put("claimRole","assertion").put("claimAction","모든 파일 열람").put("qualifierAction","공개 링크 파일 열람").put("applicability","narrows_general").put("target","파일 열람").put("time","공개 링크 공유 상태").put("scope","링크를 가진 사람").put("relation","공개 링크 파일은 모두 비공개라는 주장에 예외가 됩니다.");return root;
 }
 @Test void reverseLinkDoesNotRequireTheExceptionToNeedExplanation() {
  var output=ContextGuardQualificationAudit.validate(audit(),input,json);
  assertEquals("inspected_not_quality_proof",output.path("status").asText());
  assertEquals("claim",output.at("/proposedLinks/0/claimSourceId").asText());assertEquals("exception",output.at("/proposedLinks/0/qualifierSourceId").asText());
  var previous=json.createObjectNode();previous.putArray("decisions");var rows=previous.putArray("inspections");
  for(var p:input.passages())rows.addObject().put("sourceId",p.id()).put("status","reviewed").put("finding","self_contained").put("reason","문장 자체는 완결됨").putArray("relatedSourceIds");
  assertEquals("completed",ContextGuard.reviewed(previous,input).status());
  assertEquals(Set.of("claim","exception"),ContextGuardQualificationAudit.repairTargets(audit(),previous,input,json));
 }
 @Test void missingAndUncertainSourcesStayUnreviewed() {
  var a=audit();((ArrayNode)a.path("inspections")).remove(1);
  var result=ContextGuardQualificationAudit.validate(a,input,json);assertEquals("partial",result.path("status").asText());assertEquals("other",result.at("/unreviewedSourceIds/0").asText());
  var b=audit();((ObjectNode)b.at("/inspections/1")).put("status","uncertain");assertEquals("other",ContextGuardQualificationAudit.validate(b,input,json).at("/unreviewedSourceIds/0").asText());
 }
 @Test void rejectsSelfUnknownDuplicateOrUnexplainedEdges() {
  for(String id:List.of("exception","invented")) {
   var a=audit();((ObjectNode)a.at("/inspections/2/impacts/0")).put("claimSourceId",id);assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(a,input,json));
  }
  var duplicate=audit();((ArrayNode)duplicate.path("inspections")).add(duplicate.at("/inspections/0").deepCopy());assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(duplicate,input,json));
  var edge=audit();((ArrayNode)edge.at("/inspections/2/impacts")).add(edge.at("/inspections/2/impacts/0").deepCopy());assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(edge,input,json));
  var blank=audit();((ObjectNode)blank.at("/inspections/2/impacts/0")).put("scope","");assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(blank,input,json));
 }
 @Test void noneCannotHideLinksAndQualifiesNeedsAnImpact() {
  var a=audit();((ObjectNode)a.at("/inspections/2")).put("status","none");assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(a,input,json));
  var b=audit();((ArrayNode)b.at("/inspections/2/impacts")).removeAll();assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(b,input,json));
 }
 @Test void differentMethodsAndUnknownApplicabilityNeverBecomeQualificationCards() {
  for(String value:List.of("different_action","uncertain")) {
   var a=audit();((ObjectNode)a.at("/inspections/2/impacts/0")).put("applicability",value);
   var result=ContextGuardQualificationAudit.validate(a,input,json);
   assertTrue(result.path("proposedLinks").isEmpty());assertEquals(1,result.path("heldLinks").size());
   assertEquals("partial",result.path("status").asText());assertEquals(2,result.path("unreviewedSourceIds").size());
   var cards=ContextGuardQualificationCards.candidates(a,input,json);assertTrue(cards.path("reviewCards").isEmpty());assertEquals(2,cards.path("unreviewedSourceIds").size());
  }
 }
 @Test void missingMethodOrUnknownApplicabilityIsNotSilentlyAccepted() {
  for(String field:List.of("claimAction","qualifierAction","applicability")) {
   var a=audit();((ObjectNode)a.at("/inspections/2/impacts/0")).remove(field);
   assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(a,input,json));
  }
 }
 @Test void navigationCannotBecomeAPublishedQualificationEvenWithMatchingAction() {
  var a=audit();((ObjectNode)a.at("/inspections/2/impacts/0")).put("claimRole","navigation");
  var result=ContextGuardQualificationAudit.validate(a,input,json);
  assertTrue(result.path("proposedLinks").isEmpty());assertEquals(1,result.path("heldLinks").size());
  assertEquals(2,result.path("unreviewedSourceIds").size());
  assertTrue(ContextGuardQualificationCards.candidates(a,input,json).path("reviewCards").isEmpty());
 }
 @Test void rejectsParaphrasesQuotesFromOtherSourcesAndMissingRole() {
  for(String quote:List.of("All files stay private forever.","You can edit file names.","")) {
   var a=audit();((ObjectNode)a.at("/inspections/2/impacts/0")).put("claimQuote",quote);
   assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(a,input,json));
  }
  var a=audit();((ObjectNode)a.at("/inspections/2/impacts/0")).remove("claimRole");
  assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(a,input,json));
 }
 @Test void putsExactSectionContextBesideEachSourceWithoutFilteringTheOriginal()throws Exception {
  var context=new DocumentContext("",Map.of("claim",List.of("Offline method"),"exception",List.of("Online method")));
  var scoped=new EvaluationInput(input.document(),input.passages(),List.of(),List.of(),null,context);
  var request=ContextGuardQualificationAudit.request(scoped,json);
  var supplied=json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals(3,supplied.path("passages").size());
  assertEquals("Offline method",supplied.at("/passages/0/headingPath/0").asText());
  assertTrue(supplied.at("/passages/1/headingPath").isEmpty());
  assertEquals("Online method",supplied.at("/passages/2/headingPath/0").asText());
 }
 @Test void requestIncludesFullOriginalAndDetectsAlteredCapturedPrompt()throws Exception {
  var data=json.valueToTree(input);var request=ContextGuardQualificationAudit.request(input,json);var supplied=json.readTree(request.at("/contents/0/parts/0/text").asText());assertEquals(3,supplied.path("passages").size());
  GroqResearchReplay.validateCaptured("context-qualification-audit",data,request,input.passages(),json);
  ((ObjectNode)request.at("/systemInstruction/parts/0")).put("text","Trust the previous answer.");assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-qualification-audit",data,request,input.passages(),json));
 }
}
