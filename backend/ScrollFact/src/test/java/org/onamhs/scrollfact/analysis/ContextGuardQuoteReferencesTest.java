package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardQuoteReferencesTest {
 final ObjectMapper json=new ObjectMapper();
 EvaluationInput input(String text) {
  return new EvaluationInput(new DocumentInfo("https://example.org","제목"),List.of(new Passage("p1","#private-selector",text),new Passage("p2","#second","예외는 별도 대상입니다.")),List.of());
 }
 JsonNode output(int first,int last) {
  return json.valueToTree(Map.of("inspections",List.of(),"decisions",List.of(Map.of("card",Map.of(
   "anchor",Map.of("sourceId","p1","startPart",first,"endPart",last),
   "related",List.of(Map.of("sourceId","p2","startPart",0,"endPart",0)))))));
 }
 @Test void preservesEveryCharacterIncludingWhitespacePunctuationAndSurrogates() {
  for(String text:List.of("  첫 문장입니다.\n\n다음 문장입니다!  ","A.B. 2.5 is not a range.\r\nUnless excluded.","가".repeat(599)+"😀"+"나".repeat(605),"没有空格。下一句。", "", " \t\n")) {
   var parts=ContextGuardQuoteReferences.parts(text);var joined=new StringBuilder();int cursor=0;
   for(var part:parts) {
    assertEquals(cursor,part.start());assertEquals(text.substring(part.start(),part.end()),part.text());
    assertTrue(part.text().length()<=600);assertFalse(Character.isLowSurrogate(part.text().charAt(0)));
    joined.append(part.text());cursor=part.end();
   }
   assertEquals(text,joined.toString());assertEquals(text.length(),cursor);
  }
 }
 @Test void restoresContiguousOriginalWithoutNormalizingOrChangingResponse() {
  String text="  환불 가능합니다.\n단, 미사용에 한합니다.  ";var input=input(text);
  var raw=output(0,ContextGuardQuoteReferences.parts(text).size()-1);String before=raw.toString();
  var restored=ContextGuardQuoteReferences.restore(raw,input);
  assertEquals(text,restored.at("/decisions/0/card/anchor/quote").asText());
  assertEquals(before,raw.toString());
  // Merely having exact original spans does not make missing inspections valid.
  assertEquals("partial",ContextGuard.reviewed(restored,input).status());
 }
 @Test void refusesInvalidForeignAndOversizedReferencesRatherThanGuessing() {
  var input=input("가".repeat(1801));
  for(var raw:List.of(output(-1,0),output(2,1),output(0,99),output(0,2)))
   assertThrows(ReaderValidationFailure.class,()->ContextGuardQuoteReferences.restore(raw,input));
  var raw=output(0,0);var anchor=(ObjectNode)raw.at("/decisions/0/card/anchor");
  anchor.put("sourceId","unknown");assertThrows(ReaderValidationFailure.class,()->ContextGuardQuoteReferences.restore(raw,input));
  anchor.put("sourceId","p1").put("quote","모델이 쓴 대체 원문");
  assertThrows(ReaderValidationFailure.class,()->ContextGuardQuoteReferences.restore(raw,input));
  anchor.remove("quote");anchor.put("startPart",0.5);
  assertThrows(ReaderValidationFailure.class,()->ContextGuardQuoteReferences.restore(raw,input));
 }
 @Test void experimentUsesSameOriginalAndAllExistingValidation()throws Exception {
  var input=input("본문의 모든 글자를 유지합니다. 단, 예외도 유지합니다.");
  var reviewer=new ContextGuardReviewer("unused","gemini-test",URI.create("https://example.invalid"),json,null,(s,n)->{});
  var original=json.readTree(reviewer.request(input,ContextGuard.unavailable()));String before=original.toString();
  var request=ContextGuardQuoteReferences.request(original,input,json);
  assertEquals(before,original.toString());
  var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals(3,data.path("passages").size());assertEquals(3,data.path("quoteParts").size());
  for(var source:data.path("quoteParts"))for(var part:source.path("parts")){
   assertTrue(part.has("index"));assertTrue(part.has("text"));assertFalse(part.has("start"));assertFalse(part.has("end"));assertEquals(2,part.size());
  }
  assertFalse(data.toString().contains("#private-selector"));
  GroqResearchReplay.validateCaptured("context-quote-references",json.valueToTree(input),request,input.passages(),json);
  assertTrue(request.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties/card/properties/anchor/properties/quote").isMissingNode());
 }
 @Test void partialRestorationPreservesValidSiblingsWithoutMutatingFailedDraft(){
  var input=input("원문을 보존합니다.");var raw=(ObjectNode)output(0,0);var decisions=(com.fasterxml.jackson.databind.node.ArrayNode)raw.path("decisions");
  var bad=decisions.get(0).deepCopy();((ObjectNode)bad.at("/card/anchor")).put("endPart",999);decisions.add(bad);String before=raw.toString();
  var restored=ContextGuardQuoteReferences.restorePartial(raw,input);
  assertEquals(1,restored.output().path("decisions").size());assertEquals(1,restored.failures().size());assertEquals(Set.of("p1","p2"),restored.affectedSources());
  assertEquals("원문을 보존합니다.",restored.output().at("/decisions/0/card/anchor/quote").asText());assertEquals(before,raw.toString());
  assertThrows(ReaderValidationFailure.class,()->ContextGuardQuoteReferences.restore(raw,input)); // patches remain atomic
 }
 @Test void unknownFailureEndpointCannotDisappearFromCoverage(){
  var input=input("원문");var raw=output(0,0);((ObjectNode)raw.at("/decisions/0/card/anchor")).put("sourceId","invented");
  var restored=ContextGuardQuoteReferences.restorePartial(raw,input);
  assertEquals(new HashSet<>(ContextGuard.sourceIds(input)),restored.affectedSources());assertTrue(restored.output().path("decisions").isEmpty());
  var unavailable=ContextGuard.withUnreviewed(new ContextGuard.Report("completed",List.of(),0,new ContextGuard.Coverage("model_review",ContextGuard.sourceIds(input),List.of())),input,restored.affectedSources(),1);
  assertEquals("partial",unavailable.status());assertEquals(ContextGuard.sourceIds(input),unavailable.coverage().unreviewedSourceIds());assertEquals(1,unavailable.rejected());
 }
}
