package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextQuestionReviewTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org",""),List.of(new Passage("a","p","The process improves accuracy."),new Passage("b","p","Only ceramic samples were tested.")),List.of());
 JsonNode output(String scope,String finding,List<String> evidence,List<String> related) {
  var r=json.createObjectNode();r.putArray("decisions");var row=r.putArray("inspections").addObject();
  row.put("sourceId","a").put("question","어떤 시료에서 확인됐나요?").put("answer","세라믹 시료에서 확인됐어요.").put("answerScope",scope).put("status","reviewed").put("finding",finding).put("reason","실험 범위를 함께 확인해요.");
  row.set("relatedSourceIds",json.valueToTree(related));var refs=row.putArray("answerEvidence");
  for(String id:evidence)refs.addObject().put("sourceId",id).put("startPart",0).put("endPart",0);
  return r;
 }
 @Test void localAnswerCannotSupportAnOutgoingQualificationCardButIncomingCardIsAllowed() {
  var root=output("local","self_contained",List.of("a"),List.of());
  var decision=((com.fasterxml.jackson.databind.node.ArrayNode)root.path("decisions")).addObject().put("verdict","supported");
  var card=decision.putObject("card");card.putObject("anchor").put("sourceId","a");card.putArray("related").addObject().put("sourceId","b");
  assertEquals("uncertain",ContextQuestionReview.checked(root,input).at("/inspections/0/finding").asText());
  ((com.fasterxml.jackson.databind.node.ObjectNode)card.path("anchor")).put("sourceId","b");
  ((com.fasterxml.jackson.databind.node.ObjectNode)card.at("/related/0")).put("sourceId","a");
  assertEquals("self_contained",ContextQuestionReview.checked(root,input).at("/inspections/0/finding").asText());
 }
 @Test void crossProviderReplayChecksQuestionGroundingInsteadOfTrustingReviewedLabel()throws Exception {
  var data=json.valueToTree(Map.of("document",input.document(),"passages",input.passages(),"questionReview",true));
  var output=output("external","needs_link",List.of("a","missing"),List.of("missing"));
  var report=GroqResearchReplay.validateOutput("context-quote-references",output,data,input.passages(),json);
  assertEquals("partial",report.path("status").asText());
  assertTrue(report.path("coverage").path("unreviewedSourceIds").toString().contains("a"));
 }
 @Test void externalAnswerRequiresActualSourcesAndMatchingLinkInventory() {
  var valid=output("external","needs_link",List.of("a","b"),List.of("b"));
  assertEquals("needs_link",ContextQuestionReview.checked(valid,input).at("/inspections/0/finding").asText());
  assertEquals("uncertain",ContextQuestionReview.checked(output("local","self_contained",List.of("a","b"),List.of()),input).at("/inspections/0/finding").asText());
  assertEquals("uncertain",ContextQuestionReview.checked(output("external","needs_link",List.of("a","b"),List.of()),input).at("/inspections/0/finding").asText());
 }
 @Test void badReferenceDoesNotMutateInputOrEraseValidSibling() {
  var root=output("external","needs_link",List.of("a","missing"),List.of("missing"));var snapshot=root.deepCopy();
  ((com.fasterxml.jackson.databind.node.ArrayNode)root.path("inspections")).add(output("local","self_contained",List.of("a"),List.of()).at("/inspections/0"));
  var result=ContextQuestionReview.checked(root,input);
  assertEquals("uncertain",result.at("/inspections/0/finding").asText());
  assertEquals("self_contained",result.at("/inspections/1/finding").asText());
  assertEquals(snapshot.at("/inspections/0"),root.at("/inspections/0"));
  // Syntactically grounded answers may still be semantically wrong; not a quality pass.
 }
 @Test void defaultRequestDoesNotEnableResearchContract()throws Exception {
  var reviewer=new ContextGuardReviewer("unused","gemini-test",java.net.URI.create("https://example.invalid"),json,null,(s,n)->{});
  var base=json.readTree(reviewer.request(input,ContextGuard.unavailable()));
  assertFalse(base.at("/generationConfig/responseJsonSchema/properties/inspections/items/properties").has("question"));
  var candidate=json.readTree(reviewer.withQuestionReview().request(input,ContextGuard.unavailable()));
  assertTrue(candidate.at("/generationConfig/responseJsonSchema/properties/inspections/items/properties").has("answerEvidence"));
  assertEquals(base.path("contents"),candidate.path("contents"));
 }
}
