package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextCrossSourceComparisonTest {
 final ObjectMapper mapper=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org",""),List.of(new Passage("a","p","You can unlock offline."),new Passage("b","p","Managed devices require a connection.")),List.of());
 ObjectNode row(String finding,String other,String quote,String effect) {
  var row=mapper.createObjectNode().put("sourceId","a").put("status","reviewed").put("finding",finding).put("reason","대조했어요.");
  row.putArray("relatedSourceIds");var comparisons=row.putArray("comparisons");
  if(other!=null)comparisons.addObject().put("sourceId",other).put("quote",quote).put("effect",effect).put("reason","해제 동작에 적용되는 기기 조건이에요.");
  return row;
 }
 JsonNode check(ObjectNode row) {var root=mapper.createObjectNode();root.putArray("inspections").add(row);return ContextCrossSourceComparison.checked(root,input).at("/inspections/0");}
 @Test void rejectsMissingSelfUnknownAndAlteredComparisonWithoutMutatingOriginal() {
  for(var row:List.of(row("self_contained",null,"",""),row("self_contained","a","You can unlock offline.","same_scope"),row("self_contained","missing","unknown","same_scope"),row("self_contained","b","Managed devices never require a connection.","same_scope"))) {
   assertThat(check(row).path("finding").asText()).isEqualTo("uncertain");
   assertThat(row.path("finding").asText()).isEqualTo("self_contained");
  }
 }
 @Test void qualificationCannotDisappearBehindSelfContainedOrMissingCounterpart() {
  var row=row("self_contained","b","Managed devices require a connection.","qualifies");
  assertThat(check(row).path("finding").asText()).isEqualTo("uncertain");
  row.put("finding","needs_link");assertThat(check(row).path("finding").asText()).isEqualTo("uncertain");
  ((ArrayNode)row.path("relatedSourceIds")).add("b");assertThat(check(row).path("finding").asText()).isEqualTo("needs_link");
 }
 @Test void receiptValidationDoesNotPretendToJudgeSemantics() {
  var row=row("self_contained","b","Managed devices require a connection.","different_action_or_scope");
  // Exact but semantically wrong reason can pass this structural check. Model quality tests must detect it.
  assertThat(check(row).path("finding").asText()).isEqualTo("self_contained");
 }
 @Test void defaultIsUnchangedAndCandidateRetainsFullLessons() throws Exception {
  var reviewer=new ContextGuardReviewer("unused","gemini-test",java.net.URI.create("https://example.invalid"),mapper,null,(s,n)->{});
  var baseline=mapper.readTree(reviewer.request(input,ContextGuard.unavailable()));
  var candidate=mapper.readTree(reviewer.withCrossSourceReview().request(input,ContextGuard.unavailable()));
  assertThat(baseline.at("/generationConfig/responseJsonSchema/properties/inspections/items/properties").has("comparisons")).isFalse();
  assertThat(candidate.at("/generationConfig/responseJsonSchema/properties/inspections/items/anyOf/0/properties").has("comparisons")).isTrue();
  FailureLessonsTest.assertAllLessons(candidate.at("/systemInstruction/parts/0/text").asText());
  var schema=candidate.at("/generationConfig/responseJsonSchema/properties/inspections/items");
  var names=new ArrayList<String>();schema.at("/anyOf/0/properties").fieldNames().forEachRemaining(names::add);
  assertThat(names.subList(0,2)).containsExactly("sourceId","comparisons");
  assertThat(schema.at("/anyOf/0/properties/comparisons/minItems").asInt()).isEqualTo(1);
  assertThat(schema.at("/anyOf/1/properties/finding/enum").toString()).contains("no_claim","uncertain");
  var previous=mapper.createObjectNode();previous.putArray("inspections");previous.putArray("decisions");
  var repair=reviewer.repairRequest(mapper.writeValueAsBytes(candidate),previous,input,Set.of("a"));
  assertThat(repair.at("/generationConfig/responseJsonSchema/properties/inspections/items/anyOf/0/properties/comparisons")).isEqualTo(schema.at("/anyOf/0/properties/comparisons"));
  assertThat(repair.at("/generationConfig/responseJsonSchema/properties/inspections/items/anyOf/0/properties/sourceId/enum/0").asText()).isEqualTo("a");

 }
}
