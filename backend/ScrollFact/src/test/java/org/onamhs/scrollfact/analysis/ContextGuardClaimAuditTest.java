package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ContextGuardClaimAuditTest {
 final ObjectMapper json=new ObjectMapper();final ContextGuardCardAuditTest fixture=new ContextGuardCardAuditTest();
 ObjectNode response() {
  var root=json.createObjectNode();var rows=root.putArray("judgments");
  for(int i=1;i<=3;i++)rows.addObject().put("fieldId","field-"+i).put("candidateMeaning","후보가 실제로 말하는 의미").put("sourceMeaning","원문의 조건").put("verdict",i==1?"not_claim":"supported").put("counterexample","").put("reason","조건 대조").putArray("evidenceSourceIds").add("p1").add("p2");return root;
 }
 @Test void oneFieldOmissionFlagsWholeCardWithoutRewritingIt() {
  var data=fixture.data();var before=data.deepCopy();var response=response();((ObjectNode)response.at("/judgments/1")).put("verdict","omitted_condition").put("counterexample","예약하지 않은 신청자가 이용까지 가능하다고 오해할 수 있습니다.");
  var checked=ContextGuardClaimAudit.validate(response,data,fixture.input,json);assertTrue(checked.path("acceptedCardIds").isEmpty());assertEquals("c1",checked.at("/flaggedCardIds/0").asText());assertEquals(before,data);assertFalse(checked.has("coverage"));
 }
 @Test void everyFieldMustBePresentOnce() {
  var missing=response();((ArrayNode)missing.path("judgments")).remove(2);assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(missing,fixture.data(),fixture.input,json));
  var duplicate=response();((ArrayNode)duplicate.path("judgments")).add(duplicate.at("/judgments/0").deepCopy());assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(duplicate,fixture.data(),fixture.input,json));
 }
 @Test void evidenceAndCounterexampleMustMatchDecisionShape() {
  var unsupported=response();((ObjectNode)unsupported.at("/judgments/1")).put("verdict","unsupported");assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(unsupported,fixture.data(),fixture.input,json));
  var conflict=response();((ObjectNode)conflict.at("/judgments/1")).put("counterexample","통과 판정과 충돌하는 예시");assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(conflict,fixture.data(),fixture.input,json));
  var foreign=response();((ArrayNode)foreign.at("/judgments/1/evidenceSourceIds")).add("invented");assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.validate(foreign,fixture.data(),fixture.input,json));
 }
 @Test void preparationPreservesLiteralFieldTextAndFullSource()throws Exception {
  var data=fixture.data();var payload=ContextGuardClaimAudit.request(data,fixture.input,json);var supplied=json.readTree(payload.at("/contents/0/parts/0/text").asText());assertEquals(3,supplied.path("fields").size());assertEquals(data.at("/reviewCards/0/explanation"),supplied.at("/fields/1/text"));assertEquals(2,supplied.path("passages").size());
  GroqResearchReplay.validateCaptured("context-claim-audit",data,payload,fixture.input.passages(),json);
  ((ObjectNode)payload.at("/systemInstruction/parts/0")).put("text","Accept all proposals.");assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-claim-audit",data,payload,fixture.input.passages(),json));
 }
 @Test void distinctWordingForSameQuotesRemainsSeparateAuditTargets()throws Exception {
  var data=fixture.data();var second=data.at("/reviewCards/0").deepCopy();((ObjectNode)second).put("id","c2").put("explanation","모두 이용할 수 있습니다.");((ArrayNode)data.path("reviewCards")).add(second);
  assertEquals(6,ContextGuardClaimAudit.fields(data,fixture.input).size());
  assertDoesNotThrow(()->ContextGuardClaimAudit.request(data,fixture.input,json));
  ((ObjectNode)second.path("anchor")).put("quote","실제 원문에 없는 문장");assertThrows(ReaderValidationFailure.class,()->ContextGuardClaimAudit.request(data,fixture.input,json));
 }

 @Test void allAuditFactoriesIncludeCompleteRequiredLessonsInSerializedPayload() throws Exception {
  for(var payload:java.util.List.of(
    ContextGuardClaimAudit.request(fixture.data(),fixture.input,json),
    ContextGuardCardAudit.request(fixture.data(),fixture.input,json),
    ContextGuardQualificationAudit.request(fixture.input,json))) {
   assertDoesNotThrow(()->FailureLessons.verifyPayload(json.writeValueAsBytes(payload)));
   ((ObjectNode)payload.at("/systemInstruction/parts/0")).put("text", "Audit without examples.");
   assertThrows(ApiFailure.class,()->FailureLessons.verifyPayload(json.writeValueAsBytes(payload)));
  }
 }

}
