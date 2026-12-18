package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContextInventoryTransportTest {
 final ObjectMapper json=new ObjectMapper();
 final ContextGuardConditionInventoryTest f=new ContextGuardConditionInventoryTest();
 ObjectNode keyed() {
  var output=json.createObjectNode();var rows=output.putObject("inspections");
  for(var row:f.output().path("inspections")) {
   var value=(ObjectNode)row.deepCopy();value.remove("sourceId");rows.set(row.path("sourceId").asText(),value);
  }
  return output;
 }
 JsonNode checked(JsonNode output) {
  return ContextInventoryIsolation.checked(ContextInventoryTransport.restore(output,json),f.input,
   ContextGuardQuoteReferences.sources(f.input).keySet(),json);
 }
 JsonNode inspection(JsonNode output,String sourceId) {
  for(var row:output.path("inspections"))if(row.path("sourceId").asText().equals(sourceId))return row;
  throw new AssertionError("Missing inspection: "+sourceId);
 }
 @Test void namedSlotsPreserveFullInputAndAllLessonsWithoutCrossProductOfIdsAndArrayLength()throws Exception {
  var original=ContextGuardConditionInventory.request(f.input,Set.of("a"),json);
  var request=ContextInventoryTransport.request(original,json);
  var before=json.readTree(original.at("/contents/0/parts/0/text").asText());
  var after=(ObjectNode)json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals(1,after.path("inspectionSources").size());
  var focused=(ObjectNode)after.path("inspectionSources").get(0).deepCopy();
  assertEquals(json.valueToTree(ContextGuardQuoteReferences.addresses(f.input.passages().get(0).text())),focused.remove("quoteParts"));
  assertEquals(before.path("passages").get(0),focused);
  after.remove("inspectionSources");assertEquals(before,after);
  var schema=request.at("/generationConfig/responseJsonSchema/properties/inspections");
  assertEquals("object",schema.path("type").asText());assertEquals(json.valueToTree(List.of("a")),schema.path("required"));
  assertFalse(schema.path("additionalProperties").asBoolean());assertEquals(1,schema.path("properties").size());
  assertFalse(schema.at("/properties/a/properties").has("sourceId"));
  var item=schema.at("/properties/a/properties/items/items/properties");
  assertFalse(item.has("quote"));assertTrue(item.has("startPart"));assertTrue(item.has("endPart"));
  assertEquals("array",original.at("/generationConfig/responseJsonSchema/properties/inspections/type").asText());
  FailureLessons.verifyPayload(json.writeValueAsBytes(request));
 }
 @Test void missingSlotIsPendingAndNotInventedAsNone() {
  var output=keyed();((ObjectNode)output.path("inspections")).remove("b");var result=checked(output);
  assertEquals(1,result.path("candidates").size());assertEquals(json.valueToTree(List.of("b")),result.path("unreviewedSourceIds"));
  assertEquals(1,result.path("inspections").size());
 }
 @Test void forgedIdentityOrHistoryCannotReplaceSlotAndIndependentRowsSurvive() {
  for(String field:List.of("sourceId","latestInspection")) {
   var output=keyed();((ObjectNode)output.at("/inspections/b")).put(field,"a");var result=checked(output);
   assertEquals(1,result.path("candidates").size());assertEquals(json.valueToTree(List.of("b")),result.path("unreviewedSourceIds"));
   assertEquals("b",result.at("/collectionIssues/0/sourceId").asText());
  }
 }
 @Test void unknownSlotAndWrongQuoteNeverBecomeValidEvidenceForAnotherSource() {
  var output=keyed();((ObjectNode)output.path("inspections")).set("invented",output.at("/inspections/a").deepCopy());
  var result=checked(output);assertEquals(1,result.path("candidates").size());assertEquals("unknown_source",result.at("/collectionIssues/0/reason").asText());
  output=keyed();((ObjectNode)output.at("/inspections/a/items/0")).put("quote",f.input.passages().get(1).text());
  result=checked(output);assertTrue(result.path("candidates").isEmpty());assertEquals(2,result.path("unreviewedSourceIds").size());
 }
 @Test void recordedKeyedRequestRemainsBoundToOriginalAndPrompt()throws Exception {
  var request=ContextInventoryTransport.request(ContextGuardConditionInventory.request(f.input,json),json);
  var report=checked(keyed());var bound=ContextInventoryCheckpoint.fromRecordedRequest(request,report,f.input,json);
  assertEquals(ContextInventoryCheckpoint.fingerprint(f.input,json),bound.path("inputFingerprint").asText());
  ((ObjectNode)request.at("/systemInstruction/parts/0")).put("text","changed instructions");
  assertThrows(IllegalArgumentException.class,()->ContextInventoryCheckpoint.fromRecordedRequest(request,report,f.input,json));
 }
 @Test void narrowCategoryAliasesKeepExactEvidenceAndUnknownCategoriesStillFail() {
  for(String alias:List.of("version","alternatives")) {
   var output=keyed();var item=(ObjectNode)output.at("/inspections/a/items/0");var before=item.deepCopy();item.put("kind",alias);
   var restored=ContextInventoryTransport.restore(output,json);var canonical=restored.at("/inspections/0/items/0");
   assertEquals(before.path("quote"),canonical.path("quote"));assertEquals(before.path("reason"),canonical.path("reason"));
   assertEquals(alias.equals("version")?"limit":"condition",canonical.path("kind").asText());
   assertEquals(alias,output.at("/inspections/a/items/0/kind").asText());assertEquals(1,checked(output).path("candidates").size());
  }
  var invalid=keyed();((ObjectNode)invalid.at("/inspections/a/items/0")).put("kind","verified_fact");
  assertTrue(checked(invalid).path("candidates").isEmpty());assertEquals(json.valueToTree(List.of("a")),checked(invalid).path("unreviewedSourceIds"));
 }
 @Test void actualCollectorRestoresKeyedRowsAndRejectsDuplicateKeysOrTrailingJson()throws Exception {
  String good=json.writeValueAsString(keyed());
  var reference=keyed();var referenceItem=(ObjectNode)reference.at("/inspections/a/items/0");
  referenceItem.remove("quote");referenceItem.put("startPart",0).put("endPart",0);
  String ranged=json.writeValueAsString(reference);
  String a=json.writeValueAsString(keyed().at("/inspections/a"));
  for(String answer:List.of(good,ranged,"{\"inspections\":{\"a\":"+a+",\"a\":"+a+"}}",good+" {}")) {
   var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
   server.createContext("/generate",exchange->{
    exchange.getRequestBody().readAllBytes();byte[] bytes=json.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",answer)))))));
    exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
   });server.start();
   try {
    var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));
    var result=new ContextGuardInventoryCollector(json,caller).collect(f.input,"test","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->{});
    if(answer.equals(good)||answer.equals(ranged)){assertNull(result.failureCode());assertEquals(1,result.inventory().path("candidates").size());}
    else {assertNotNull(result.failureCode());assertTrue(result.inventory().path("candidates").isEmpty());assertEquals(2,result.inventory().path("unreviewedSourceIds").size());}
   } finally {server.stop(0);}
  }
 }
 @Test void rangeSelectionRestoresPunctuationCodeCommentsAndUnicodeExactly()throws Exception {
  String text="A secure context (i.e., HTTPS) is required.\n// Only after a click.\n// Keep the user's choice 🔔.";
  var input=new AnalysisModels.EvaluationInput(f.input.document(),List.of(new AnalysisModels.Passage("a","pre",text),f.input.passages().get(1)),List.of());
  var output=keyed();var item=(ObjectNode)output.at("/inspections/a/items/0");item.remove("quote");
  item.put("startPart",0).put("endPart",ContextGuardQuoteReferences.parts(text).size()-1);
  var before=output.deepCopy();
  var restored=ContextInventoryTransport.restore(output,ContextGuardQuoteReferences.sources(input),json);
  var result=ContextInventoryIsolation.checked(restored,input,Set.of("a","b"),json);
  assertEquals(text,result.at("/candidates/0/quote").asText());assertEquals(before,output);
  assertFalse(restored.at("/inspections/0/items/0").has("startPart"));
  assertEquals(item.path("reason"),result.at("/candidates/0/reason"));
 }
 @Test void badRangesCannotUseAnotherSourcesTextOrFallbackToAProvidedQuote() {
  for(String failure:List.of("negative","reversed","too-large","fractional","source-override","quote-override","missing-end")) {
   var output=keyed();var item=(ObjectNode)output.at("/inspections/a/items/0");item.remove("quote");item.put("startPart",0).put("endPart",0);
   switch(failure) {
    case "negative" -> item.put("startPart",-1);
    case "reversed" -> item.put("startPart",1);
    case "too-large" -> item.put("endPart",999999999999L);
    case "fractional" -> item.put("startPart",0.5);
    case "source-override" -> item.put("sourceId","b");
    case "quote-override" -> item.put("quote",f.input.passages().get(0).text());
    case "missing-end" -> item.remove("endPart");
   }
   var restored=ContextInventoryTransport.restore(output,ContextGuardQuoteReferences.sources(f.input),json);
   var result=ContextInventoryIsolation.checked(restored,f.input,Set.of("a","b"),json);
   assertTrue(result.path("candidates").isEmpty(),failure);
   assertEquals(json.valueToTree(List.of("a")),result.path("unreviewedSourceIds"),failure);
   assertEquals("none",inspection(result,"b").path("status").asText());
  }
 }
 @Test void differentReadingsOfOneRangeKeepOneExactQuoteAndBothReasons() {
  var output=keyed();var item=(ObjectNode)output.at("/inspections/a/items/0");
  item.remove("quote");item.put("startPart",0).put("endPart",0);
  var other=item.deepCopy();other.put("kind","limit").put("reason","동시에 예약할 수 있는 수는 두 개입니다.");
  ((ArrayNode)output.at("/inspections/a/items")).add(other);
  var restored=ContextInventoryTransport.restore(output,ContextGuardQuoteReferences.sources(f.input),json);
  var result=ContextInventoryIsolation.checked(restored,f.input,Set.of("a","b"),json);
  assertTrue(result.path("unreviewedSourceIds").isEmpty());
  assertEquals(1,result.path("candidates").size());
  assertEquals(f.input.passages().get(0).text(),result.at("/candidates/0/quote").asText());
  assertEquals(item.path("reason").asText()+"\n"+other.path("reason").asText(),result.at("/candidates/0/reason").asText());
  assertEquals(2,inspection(result,"a").at("/items/0/rangeReadings").size());
  // A typed quote repetition has no mechanically proven shared range and remains invalid.
  var legacy=keyed();((ArrayNode)legacy.at("/inspections/a/items")).add(legacy.at("/inspections/a/items/0").deepCopy());
  assertEquals(json.valueToTree(List.of("a")),checked(legacy).path("unreviewedSourceIds"));
 }
}
