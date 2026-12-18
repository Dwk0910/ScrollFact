package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextGuardCardAuditTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org",""),List.of(new Passage("p1","#private","모두 신청할 수 있습니다."),new Passage("p2","#private-two","예약자만 이용할 수 있습니다.")),List.of());
 JsonNode data() {
  var root=json.valueToTree(input);((ObjectNode)root).putArray("reviewCards").add(json.valueToTree(Map.of("id","c1","kind","condition","heading","신청 조건","anchor",Map.of("sourceId","p1","quote",input.passages().get(0).text()),"related",List.of(Map.of("sourceId","p2","quote",input.passages().get(1).text())),"explanation","이용에는 예약이 필요합니다.","boundary","이용 자격에 관한 조건입니다.")));return root;
 }
 ObjectNode output() {
  var root=json.createObjectNode();var row=root.putArray("reviews").addObject().put("cardId","c1").put("anchorAction","신청 가능성").put("relatedAction","이용 자격").put("relationship","different_action").put("fidelity","uncertain").put("reason","신청과 이용의 차이를 더 확인해야 합니다.");row.putArray("evidenceSourceIds").add("p1").add("p2");return root;
 }
 @Test void auditsDoNotBecomeCoverageOrImplicitQualityPass() {
  var result=ContextGuardCardAudit.validate(output(),data(),input,json);
  assertEquals("audited_not_quality_proof",result.path("status").asText());assertEquals("c1",result.at("/flaggedCardIds/0").asText());assertTrue(result.path("coverage").isMissingNode());
 }
 @Test void missingDuplicatesAndForeignEvidenceAreRejected() {
  var root=output();((ArrayNode)root.path("reviews")).removeAll();assertThrows(ReaderValidationFailure.class,()->ContextGuardCardAudit.validate(root,data(),input,json));
  var duplicate=output();((ArrayNode)duplicate.path("reviews")).add(duplicate.at("/reviews/0").deepCopy());assertThrows(ReaderValidationFailure.class,()->ContextGuardCardAudit.validate(duplicate,data(),input,json));
  var missing=output();((ArrayNode)missing.at("/reviews/0/evidenceSourceIds")).remove(1);assertThrows(ReaderValidationFailure.class,()->ContextGuardCardAudit.validate(missing,data(),input,json));
  var foreign=output();((ArrayNode)foreign.at("/reviews/0/evidenceSourceIds")).add("foreign");assertThrows(ReaderValidationFailure.class,()->ContextGuardCardAudit.validate(foreign,data(),input,json));
 }
 @Test void fullOriginalAndExactCandidatesAreValidatedBeforeCalling()throws Exception {
  var data=data();var request=ContextGuardCardAudit.request(data,input,json);
  var body=json.readTree(request.at("/contents/0/parts/0/text").asText());assertEquals(2,body.path("passages").size());assertEquals(data.path("reviewCards"),body.path("cards"));assertFalse(body.toString().contains("#private"));
  GroqResearchReplay.validateCaptured("context-card-audit",data,request,input.passages(),json);
  ((ObjectNode)data.at("/reviewCards/0/anchor")).put("quote","없는 원문");assertThrows(ReaderValidationFailure.class,()->ContextGuardCardAudit.request(data,input,json));
 }
}
