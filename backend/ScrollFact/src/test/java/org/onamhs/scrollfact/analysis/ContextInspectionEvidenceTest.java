package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextInspectionEvidenceTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org","System improves accuracy"),List.of(new Passage("a","p","In simulation, accuracy improved."),new Passage("b","p","Field trials are planned.")),List.of());
 JsonNode row(String id,String claim,String scope)throws Exception {
  return json.valueToTree(Map.of("sourceId",id,"basis","local_qualification","claimQuote",claim,"localScopeQuote",scope,"finding","self_contained","status","reviewed","relatedSourceIds",List.of(),"reason","범위가 명시되어 있어요."));
 }
 @Test void readingPathCandidatePreservesContractAndSourceStructureWithoutChangingDefault()throws Exception {
  var reviewer=new ContextGuardReviewer("unused","gemini-test",java.net.URI.create("https://example.invalid"),json,null,(s,n)->{});
  var baseline=json.readTree(reviewer.request(input,ContextGuard.unavailable()));
  var candidate=json.readTree(reviewer.withReadingPathReview().request(input,ContextGuard.unavailable()));
  assertEquals(baseline.path("generationConfig"),candidate.path("generationConfig"));
  assertEquals(baseline.path("contents"),candidate.path("contents"));
  assertNotEquals(baseline.path("systemInstruction"),candidate.path("systemInstruction"));
  var fresh=new ContextGuardReviewer("unused","gemini-test",java.net.URI.create("https://example.invalid"),json,null,(s,n)->{});
  assertEquals(baseline,json.readTree(fresh.request(input,ContextGuard.unavailable())));
 }
 @Test void rejectsBorrowedScopeWhileRetainingValidSiblingAndNotMutatingInput()throws Exception {
  var root=json.createObjectNode();root.putArray("inspections").add(row("$title","System improves accuracy","In simulation")).add(row("a","accuracy improved","In simulation"));root.putArray("decisions");
  var checked=ContextInspectionEvidence.checked(root,input);
  assertEquals("uncertain",checked.at("/inspections/0/finding").asText());
  assertEquals("self_contained",checked.at("/inspections/1/finding").asText());
  assertEquals("self_contained",root.at("/inspections/0/finding").asText());
  assertTrue(ContextGuard.repairTargets(checked,input).contains("$title"));
 }
 @Test void missingEvidenceDoesNotPassAsCompleted()throws Exception {
  var root=json.readTree("{\"inspections\":[{\"sourceId\":\"a\",\"status\":\"reviewed\",\"finding\":\"self_contained\",\"reason\":\"summary\",\"relatedSourceIds\":[]}],\"decisions\":[]}");
  assertEquals("uncertain",ContextInspectionEvidence.checked(root,input).at("/inspections/0/status").asText());
 }
 @Test void candidateRequestIncludesEvidenceContractButDefaultRemainsUnchanged()throws Exception {
  var reviewer=new ContextGuardReviewer("unused","gemini-test",java.net.URI.create("https://example.invalid"),json,null,(s,n)->{});
  assertFalse(json.readTree(reviewer.request(input,ContextGuard.unavailable())).at("/generationConfig/responseJsonSchema/properties/inspections/items/properties").has("basis"));
  var candidate=json.readTree(reviewer.withInspectionEvidence().request(input,ContextGuard.unavailable()));
  assertTrue(candidate.at("/generationConfig/responseJsonSchema/properties/inspections/items/properties").has("basis"));
  assertTrue(candidate.at("/systemInstruction/parts/0/text").asText().contains("localScopeQuote"));
 }
}
