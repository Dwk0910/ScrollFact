package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextParagraphAnchorTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org",""),List.of(new Passage("a","p","Data excludes attachments. Use file sync instead. 🔎"),new Passage("b","p","Only personal libraries."),new Passage("long","p","x".repeat(1500))),List.of());
 JsonNode output(JsonNode anchor) {
  var root=json.createObjectNode();var card=root.putArray("decisions").addObject().putObject("card");card.set("anchor",anchor);
  card.putArray("related").addObject().put("sourceId","b").put("startPart",0).put("endPart",0);return root;
 }
 @Test void wholeParagraphRestoresAllOriginalSentencesAndDefaultRejectsNewProtocol() {
  var original=output(json.createObjectNode().put("sourceId","a"));var snapshot=original.deepCopy();
  var result=ContextGuardQuoteReferences.restore(original,input,true);
  assertEquals(input.passages().get(0).text(),result.at("/decisions/0/card/anchor/quote").asText());
  assertEquals(original,snapshot);
  assertThrows(ReaderValidationFailure.class,()->ContextGuardQuoteReferences.restore(original,input));
  assertThrows(ReaderValidationFailure.class,()->ContextGuardQuoteReferences.restore(output(json.createObjectNode().put("sourceId","a").put("startPart",0).put("endPart",0)),input,true));
 }
 @Test void longParagraphUsesExplicitRangeWithoutTruncatingWholeSource() {
  assertThrows(ReaderValidationFailure.class,()->ContextGuardQuoteReferences.restore(output(json.createObjectNode().put("sourceId","long")),input,true));
  var ranged=output(json.createObjectNode().put("sourceId","long").put("startPart",0).put("endPart",0));
  assertEquals(600,ContextGuardQuoteReferences.restore(ranged,input,true).at("/decisions/0/card/anchor/quote").asText().length());
  var mixed=output(json.createObjectNode().put("sourceId","a"));
  ((com.fasterxml.jackson.databind.node.ArrayNode)mixed.path("decisions")).add(output(json.createObjectNode().put("sourceId","long")).path("decisions").get(0));
  var partial=ContextGuardQuoteReferences.restorePartial(mixed,input,true);
  assertEquals(1,partial.output().path("decisions").size());assertEquals(Set.of("long","b"),partial.affectedSources());
 }
 @Test void mixedRequestSchemaSeparatesWholeAndRangedAnchorsButKeepsRelatedQuoteProtocol()throws Exception {
  var reviewer=new ContextGuardReviewer("unused","gemini-test",java.net.URI.create("https://example.invalid"),json,null,(s,n)->{});
  var captured=json.readTree(reviewer.request(input,ContextGuard.unavailable()));
  var request=ContextGuardQuoteReferences.request(captured,input,json,true);
  var schema=request.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties/card/properties");
  assertEquals(2,schema.at("/anchor/anyOf").size());
  assertEquals(List.of("a","b"),json.convertValue(schema.at("/anchor/anyOf/0/properties/sourceId/enum"),List.class));
  assertEquals(List.of("long"),json.convertValue(schema.at("/anchor/anyOf/1/properties/sourceId/enum"),List.class));
  assertTrue(schema.at("/related/items/properties").has("startPart"));
  assertFalse(captured.toString().contains("PARAGRAPH ANCHORS"));
 }
}
