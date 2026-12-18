package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ContextGuardAtomicAuditTest {
 final ObjectMapper json=new ObjectMapper();final ContextGuardCardAuditTest f=new ContextGuardCardAuditTest();
 ObjectNode data(){var d=(ObjectNode)f.data();d.put("atomicClaimAudit",true);return d;}
 ObjectNode output(){var out=json.createObjectNode();var rows=out.putArray("judgments");for(var field:ContextGuardClaimAudit.fields(data(),f.input)) {
  var claim=rows.addObject().put("fieldId",field.get("fieldId")).putArray("claims").addObject().put("quote",field.get("text")).put("meaning","후보의 의미").put("verdict","supported").put("reason","근거 설명");
  claim.putArray("evidence").addObject().put("sourceId","p2").put("quote",f.input.passages().get(1).text());
 }return out;}
 @Test void omittedTailAndAlteredEvidenceCannotPassStructuralValidation(){
  var out=output();((ObjectNode)out.at("/judgments/2/claims/0")).put("quote","이용 자격");assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(out,data(),f.input,json));
  var bad=output();((ObjectNode)bad.at("/judgments/0/claims/0/evidence/0")).put("quote","없는 근거");assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(bad,data(),f.input,json));
 }
 @Test void absenceNeedsNoInventedCounterexampleAndFlagsCard(){
  var out=output();var claim=(ObjectNode)out.at("/judgments/2/claims/0");claim.put("verdict","absent");claim.putArray("evidence");var result=ContextGuardClaimAudit.validate(out,data(),f.input,json);assertEquals("c1",result.at("/flaggedCardIds/0").asText());assertFalse(result.has("coverage"));
  claim.put("verdict","supported");assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(out,data(),f.input,json));
 }
 @Test void missingOrDuplicateFieldsAndUnsupportedVerdictsFail(){
  var out=output();((ArrayNode)out.path("judgments")).remove(0);assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(out,data(),f.input,json));
  var duplicate=output();((ArrayNode)duplicate.path("judgments")).add(duplicate.at("/judgments/0"));assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(duplicate,data(),f.input,json));
  var bad=output();((ObjectNode)bad.at("/judgments/0/claims/0")).put("verdict","true");assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(bad,data(),f.input,json));
 }
 @Test void actualRequestRetainsLessonsAndDoesNotReplaceDefaultAudit()throws Exception{
  var payload=ContextGuardClaimAudit.request(data(),f.input,json);assertDoesNotThrow(()->FailureLessons.verifyPayload(json.writeValueAsBytes(payload)));GroqResearchReplay.validateCaptured("context-claim-audit",data(),payload,f.input.passages(),json);
  assertTrue(payload.at("/generationConfig/responseJsonSchema/properties/judgments/items/properties/claims").isObject());assertTrue(ContextGuardClaimAudit.request(f.data(),f.input,json).at("/generationConfig/responseJsonSchema/properties/judgments/items/properties/verdict").isObject());
 }
 @Test void taskLastChangesOnlySystemOrderingAndKeepsAllLessons()throws Exception {
  var source=data();var baseline=ContextGuardClaimAudit.request(source,f.input,json);source.put("taskPromptLast",true);
  var reordered=ContextGuardClaimAudit.request(source,f.input,json);
  assertEquals(baseline.path("contents"),reordered.path("contents"));assertEquals(baseline.path("generationConfig"),reordered.path("generationConfig"));
  String system=reordered.at("/systemInstruction/parts/0/text").asText();
  assertTrue(system.endsWith(ContextGuardAtomicAudit.PROMPT));assertTrue(system.indexOf(FailureLessons.MARKER)<system.indexOf(ContextGuardAtomicAudit.PROMPT));
  assertDoesNotThrow(()->FailureLessons.verifyPayload(json.writeValueAsBytes(reordered)));
 }

 ObjectNode references(ObjectNode data) {
  var result=output();var fields=ContextGuardClaimAudit.fields(data,f.input);
  for(int i=0;i<fields.size();i++) {
   var claim=(ObjectNode)result.at("/judgments/"+i+"/claims/0");claim.remove("quote");
   claim.put("startPart",0).put("endPart",ContextGuardQuoteReferences.parts(fields.get(i).get("text")).size()-1);
  }return result;
 }
 @Test void referencesRestoreExactCandidateAndLeaveInputUntouched()throws Exception {
  var data=data();data.put("candidateQuoteReferences",true);var response=references(data);var before=response.deepCopy();
  var checked=ContextGuardClaimAudit.validate(response,data,f.input,json);
  assertEquals(data.at("/reviewCards/0/boundary"),checked.at("/judgments/2/claims/0/quote"));assertEquals(before,response);
  var payload=ContextGuardClaimAudit.request(data,f.input,json);assertDoesNotThrow(()->FailureLessons.verifyPayload(json.writeValueAsBytes(payload)));
  GroqResearchReplay.validateCaptured("context-claim-audit",data,payload,f.input.passages(),json);
  assertTrue(payload.at("/generationConfig/responseJsonSchema/properties/judgments/items/properties/claims/items/properties/quote").isMissingNode());
 }
 @Test void referenceGapsOverlapsOutOfRangeAndRewrittenQuotesAreRejected() {
  var data=data();data.put("candidateQuoteReferences",true);
  ((ObjectNode)data.at("/reviewCards/0")).put("explanation","첫 문장입니다. 두 번째 문장입니다.");
  var gap=references(data);((ObjectNode)gap.at("/judgments/1/claims/0")).put("startPart",1);
  assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(gap,data,f.input,json));
  var tail=references(data);((ObjectNode)tail.at("/judgments/1/claims/0")).put("endPart",0);
  assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(tail,data,f.input,json));
  var overlap=references(data);((ArrayNode)overlap.at("/judgments/1/claims")).add(overlap.at("/judgments/1/claims/0").deepCopy());
  assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(overlap,data,f.input,json));
  var outside=references(data);((ObjectNode)outside.at("/judgments/1/claims/0")).put("endPart",999);
  assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(outside,data,f.input,json));
  var rewrite=references(data);((ObjectNode)rewrite.at("/judgments/1/claims/0")).put("quote","모델이 바꾼 문구");
  assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(rewrite,data,f.input,json));
 }

}
