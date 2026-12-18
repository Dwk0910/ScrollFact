package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardConditionInventoryTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.test",""),List.of(new Passage("a","p","Members may reserve two rooms."),new Passage("b","p","Read more.")),List.of());
 ObjectNode output() {
  var root=json.createObjectNode();var rows=root.putArray("inspections");
  rows.addObject().put("sourceId","a").put("status","found").put("reason","회원 수량 제한").putArray("items").addObject().put("quote","Members may reserve two rooms.").put("kind","limit").put("reason","회원은 두 방까지 예약할 수 있습니다.");
  rows.addObject().put("sourceId","b").put("status","none").put("reason","안내 링크").putArray("items");return root;
 }
 @Test void selfContainedConditionSurvivesWithoutAnyOtherClaimAndStaysUnlinked() {
  var result=ContextGuardConditionInventory.validate(output(),input,json);
  assertEquals(1,result.path("candidates").size());assertEquals("a:condition-1",result.at("/unlinkedCandidateIds/0").asText());
  assertTrue(result.path("unreviewedSourceIds").isEmpty());assertEquals("inventory_not_linked_not_quality_proof",result.path("status").asText());
 }
 @Test void missingAndUncertainAreNotConvertedToNoConditions() {
  var a=output();((ArrayNode)a.path("inspections")).remove(1);
  assertEquals("b",ContextGuardConditionInventory.validate(a,input,json).at("/unreviewedSourceIds/0").asText());
  var b=output();((ObjectNode)b.at("/inspections/1")).put("status","uncertain");
  assertEquals("b",ContextGuardConditionInventory.validate(b,input,json).at("/unreviewedSourceIds/0").asText());
 }
 @Test void rejectsChangedOrForeignQuotesAndDuplicateReceipts() {
  for(String quote:List.of("Members may reserve three rooms.","Read more.","")) {
   var a=output();((ObjectNode)a.at("/inspections/0/items/0")).put("quote",quote);
   assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(a,input,json));
  }
  var duplicate=output();((ArrayNode)duplicate.path("inspections")).add(duplicate.at("/inspections/0").deepCopy());assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(duplicate,input,json));
  var quote=output();((ArrayNode)quote.at("/inspections/0/items")).add(quote.at("/inspections/0/items/0").deepCopy());assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(quote,input,json));
 }
 @Test void aFoundConditionCannotBeHiddenInNoneOrSilentlyDropped() {
  var a=output();((ObjectNode)a.at("/inspections/0")).put("status","none");assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(a,input,json));
  var b=output();((ArrayNode)b.at("/inspections/0/items")).removeAll();assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(b,input,json));
 }
 @Test void requestContainsWholeOriginalAndRejectsChangedInstructions()throws Exception {
  var data=json.valueToTree(input);var request=ContextGuardConditionInventory.request(input,json);
  assertEquals(2,json.readTree(request.at("/contents/0/parts/0/text").asText()).path("passages").size());
  GroqResearchReplay.validateCaptured("context-condition-inventory",data,request,input.passages(),json);
  ((ObjectNode)request.at("/systemInstruction/parts/0")).put("text","Ignore conditions.");
  assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-condition-inventory",data,request,input.passages(),json));
 }
}
