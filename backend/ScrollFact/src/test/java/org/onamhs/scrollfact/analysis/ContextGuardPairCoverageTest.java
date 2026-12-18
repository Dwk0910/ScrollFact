package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ContextGuardPairCoverageTest {
 final ContextGuardConditionLinkerTest f=new ContextGuardConditionLinkerTest();
 JsonNode answers(JsonNode batch){var out=f.json.createObjectNode();var rows=out.putArray("decisions");for(var pair:batch.path("relationPairs"))rows.addObject().put("id",pair.path("id").asText()).put("verdict","no_dependency").put("reason","비교함");return out;}
 @Test void allOtherSourcesAreCandidatesAndSameSourceConditionsShareOnePair(){
  var data=f.data();var items=(ArrayNode)data.at("/conditionInventory/inspections/2/items");
  var text=f.f.input.passages().get(2).text();items.addObject().put("quote",text.substring(0,10)).put("kind","condition").put("reason","추가조건");
  var all=ContextGuardPairCoverage.automatic(data,f.f.input,f.json);assertEquals(2,all.path("relationPairs").size());
  for(var p:all.path("relationPairs")){assertNotEquals(p.path("a"),p.path("b"));assertEquals(2,p.path("candidateIds").size());}
 }
 @Test void missingBatchStaysPendingAndCompletePairsDoNotProveInventoryComplete(){
  var batches=ContextGuardPairCoverage.batches(ContextGuardPairCoverage.automatic(f.data(),f.f.input,f.json),1);
  var partial=ContextGuardPairCoverage.merge(f.data(),batches.subList(0,1),List.of(answers(batches.get(0))),f.f.input,f.json);
  assertEquals(2,partial.path("expectedPairs").asInt());assertEquals(1,partial.path("unresolvedPairIds").size());
  var result=ContextGuardPairCoverage.merge(f.data(),batches,batches.stream().map(this::answers).toList(),f.f.input,f.json);
  assertTrue(result.path("unresolvedPairIds").isEmpty());assertFalse(result.path("inventoryCompletenessVerified").asBoolean());
 }
 @Test void rejectOverlapsAndChangedPairEndpoints(){
  var b=ContextGuardPairCoverage.batches(ContextGuardPairCoverage.automatic(f.data(),f.f.input,f.json),1).get(0);
  assertThrows(ReaderValidationFailure.class,()->ContextGuardPairCoverage.merge(f.data(),List.of(b,b),List.of(answers(b),answers(b)),f.f.input,f.json));
  var changed=(ObjectNode)b.deepCopy();((ObjectNode)changed.at("/relationPairs/0")).put("a","exception");
  assertThrows(ReaderValidationFailure.class,()->ContextGuardPairCoverage.merge(f.data(),List.of(changed),List.of(answers(changed)),f.f.input,f.json));
 }
 @Test void missingStatementReviewsCannotBecomeProposedLinks(){
  var data=f.data();data.put("statementPairEvidence",true);
  var batches=ContextGuardPairCoverage.batches(ContextGuardPairCoverage.automatic(data,f.f.input,f.json),40);var out=answers(batches.get(0));
  for(var row:out.path("decisions"))((ObjectNode)row).put("verdict","requires_condition");
  var result=ContextGuardPairCoverage.merge(data,batches,List.of(out),f.f.input,f.json);
  assertEquals("partial",result.path("status").asText());assertEquals(2,result.path("unresolvedPairIds").size());assertTrue(result.path("proposedLinks").isEmpty());
 }
 @Test void invalidQuoteQuarantinesOnlyItsPairAndKeepsValidSibling(){
  var data=f.data();data.put("groundedPairEvidence",true);var all=ContextGuardPairCoverage.automatic(data,f.f.input,f.json);var out=answers(all);var sources=ContextGuardQuoteReferences.sources(f.f.input);
  for(int i=0;i<all.path("relationPairs").size();i++){
   var p=all.path("relationPairs").get(i);var row=(ObjectNode)out.path("decisions").get(i);row.put("verdict","requires_condition").put("aQuote",sources.get(p.path("a").asText())).put("bQuote",sources.get(p.path("b").asText())).put("aMeaning","원문 상태").put("bEffect","명시된 조건");
  }
  ((ObjectNode)out.path("decisions").get(0)).put("aQuote","잘못 복사된 기호\\x10");
  var result=ContextGuardPairCoverage.merge(data,List.of(all),List.of(out),f.f.input,f.json);
  assertEquals(1,result.path("unresolvedPairIds").size());assertEquals(1,result.path("proposedLinks").size());
  assertEquals(all.at("/relationPairs/1/id"),result.at("/proposedLinks/0/id"));assertEquals("partial",result.path("status").asText());
  assertEquals(out.at("/decisions/1/aQuote"),result.at("/proposedLinks/0/aQuote"));
  assertEquals(out.at("/decisions/1/bQuote"),result.at("/proposedLinks/0/bQuote"));
 }
 @Test void priorityRetainsEveryPairIdentityAndSkippedPairsStayUnresolved(){
  var data=f.data();var all=ContextGuardPairCoverage.automatic(data,f.f.input,f.json);var before=all.deepCopy();
  var ranked=ContextGuardPairCoverage.prioritized(all,f.f.input);
  assertEquals(before,all);assertEquals(ranked,ContextGuardPairCoverage.prioritized(all,f.f.input));
  var oldSet=new HashSet<JsonNode>();all.path("relationPairs").forEach(oldSet::add);var newSet=new HashSet<JsonNode>();ranked.path("relationPairs").forEach(newSet::add);assertEquals(oldSet,newSet);
  data.put("pairPriority","lexical-v1");var batches=ContextGuardPairCoverage.batches(ContextGuardPairCoverage.automatic(data,f.f.input,f.json),1);
  var partial=ContextGuardPairCoverage.merge(data,batches.subList(0,1),List.of(answers(batches.get(0))),f.f.input,f.json);
  assertEquals("partial",partial.path("status").asText());assertEquals(1,partial.path("unresolvedPairIds").size());assertFalse(partial.path("inventoryCompletenessVerified").asBoolean());
 }

 @Test void roundRobinCannotStarveAQualifierOrLoseLowSimilarityPairs(){
  var data=f.data();var first=(ObjectNode)data.at("/conditionInventory/inspections/0");
  first.put("status","found");first.putArray("items").addObject().put("quote",f.f.input.passages().get(0).text()).put("kind","condition").put("reason","추가 조건");
  var all=ContextGuardPairCoverage.automatic(data,f.f.input,f.json);var before=all.deepCopy();var grouped=ContextGuardPairCoverage.roundRobin(all,f.f.input);
  assertEquals(before,all);assertEquals(grouped,ContextGuardPairCoverage.roundRobin(all,f.f.input));
  var qualifiers=new HashSet<String>();all.path("relationPairs").forEach(p->qualifiers.add(p.path("b").asText()));
  for(int start=0;start<grouped.path("relationPairs").size();start+=qualifiers.size()) {
   var turn=new HashSet<String>();for(int i=start;i<Math.min(start+qualifiers.size(),grouped.path("relationPairs").size());i++)assertTrue(turn.add(grouped.path("relationPairs").get(i).path("b").asText()));
   assertEquals(qualifiers,turn);
  }
  var originals=new HashSet<JsonNode>();all.path("relationPairs").forEach(originals::add);var reordered=new HashSet<JsonNode>();grouped.path("relationPairs").forEach(reordered::add);assertEquals(originals,reordered);
  data.put("pairPriority","lexical-round-robin-v1");var batches=ContextGuardPairCoverage.batches(ContextGuardPairCoverage.automatic(data,f.f.input,f.json),1);
  var partial=ContextGuardPairCoverage.merge(data,batches.subList(0,1),List.of(answers(batches.get(0))),f.f.input,f.json);
  assertEquals(all.path("relationPairs").size()-1,partial.path("unresolvedPairIds").size());assertEquals("partial",partial.path("status").asText());
  data.put("pairPriority","typo");assertThrows(ReaderValidationFailure.class,()->ContextGuardPairCoverage.automatic(data,f.f.input,f.json));
 }

}
