package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Exhaustive cross-source candidates for an inventory, not a claim that inventory is complete. */
final class ContextGuardPairCoverage {
 static ObjectNode automatic(JsonNode data,EvaluationInput input,ObjectMapper mapper){
  var inventory=ContextGuardConditionLinker.inventory(data,input,mapper);
  var qualifiers=new LinkedHashMap<String,List<String>>();
  for(var c:inventory.path("candidates"))qualifiers.computeIfAbsent(c.path("sourceId").asText(),k->new ArrayList<>()).add(c.path("id").asText());
  var result=(ObjectNode)data.deepCopy();var pairs=result.putArray("relationPairs");int number=0;
  for(String a:ContextGuardQuoteReferences.sources(input).keySet())for(var b:qualifiers.entrySet())if(!a.equals(b.getKey())){
   pairs.addObject().put("id","p"+(++number)).put("a",a).put("b",b.getKey()).set("candidateIds",mapper.valueToTree(b.getValue()));
  }
  return switch(data.path("pairPriority").asText()) {
   case "lexical-v1" -> prioritized(result,input);
   case "lexical-round-robin-v1" -> roundRobin(result,input);
   case "" -> result;
   default -> throw ContextGuardPairProbe.invalid("pair_priority");
  };
 }
 /** Reorders every pair without deleting candidates or changing their stable identities. */
 static ObjectNode prioritized(ObjectNode automatic,EvaluationInput input) {
  var sourceTexts=ContextGuardQuoteReferences.sources(input);
  var terms=new LinkedHashMap<String,Map<String,Integer>>();var frequencies=new HashMap<String,Integer>();
  sourceTexts.forEach((id,text)->{
   var counts=new HashMap<String,Integer>();
   String combined=text+" "+String.join(" ",input.context().headings().getOrDefault(id,List.of()));
   for(String token:combined.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))if(!token.isBlank())counts.merge(token,1,Integer::sum);
   counts.keySet().forEach(token->frequencies.merge(token,1,Integer::sum));terms.put(id,counts);
  });
  var vectors=new HashMap<String,Map<String,Double>>();var norms=new HashMap<String,Double>();
  terms.forEach((id,counts)->{
   var weights=new HashMap<String,Double>();counts.forEach((token,count)->weights.put(token,(1+Math.log(count))*(1+Math.log((terms.size()+1.0)/(frequencies.get(token)+1.0)))));
   vectors.put(id,weights);norms.put(id,Math.sqrt(weights.values().stream().mapToDouble(v->v*v).sum()));
  });
  var pairs=new ArrayList<JsonNode>();automatic.path("relationPairs").forEach(pairs::add);
  var scores=new HashMap<String,Double>();for(var pair:pairs){
   String a=pair.path("a").asText(),b=pair.path("b").asText();double dot=0;
   for(var e:vectors.get(a).entrySet())dot+=e.getValue()*vectors.get(b).getOrDefault(e.getKey(),0.0);
   double denominator=norms.get(a)*norms.get(b);scores.put(pair.path("id").asText(),denominator==0?0:dot/denominator);
  }
  // List.sort is stable: equal scores retain the exhaustive enumeration order.
  pairs.sort(Comparator.comparingDouble((JsonNode p)->scores.get(p.path("id").asText())).reversed());
  var result=automatic.deepCopy();var rows=result.putArray("relationPairs");pairs.forEach(rows::add);return result;
 }
 /** Every qualifier gets one turn before any qualifier gets its next turn. */
 static ObjectNode roundRobin(ObjectNode automatic,EvaluationInput input) {
  var groups=new LinkedHashMap<String,ArrayDeque<JsonNode>>();
  automatic.path("relationPairs").forEach(pair->groups.computeIfAbsent(pair.path("b").asText(),id->new ArrayDeque<>()));
  prioritized(automatic,input).path("relationPairs").forEach(pair->groups.get(pair.path("b").asText()).add(pair));
  var result=automatic.deepCopy();var rows=result.putArray("relationPairs");boolean remaining=true;
  while(remaining){remaining=false;for(var group:groups.values())if(!group.isEmpty()){rows.add(group.removeFirst());remaining=true;}}
  return result;
 }
 static List<JsonNode> batches(JsonNode automatic,int size){
  if(size<1||size>40)throw ContextGuardPairProbe.invalid("batch_size");
  var result=new ArrayList<JsonNode>();var pairs=automatic.path("relationPairs");
  for(int i=0;i<pairs.size();i+=size){var batch=(ObjectNode)automatic.deepCopy();var selected=batch.putArray("relationPairs");for(int j=i;j<Math.min(i+size,pairs.size());j++)selected.add(pairs.get(j));result.add(batch);}
  return result;
 }
 static JsonNode merge(JsonNode data,List<JsonNode> batches,List<JsonNode> outputs,EvaluationInput input,ObjectMapper mapper){
  if(batches.size()!=outputs.size())throw ContextGuardPairProbe.invalid("batch_count");
  var all=automatic(data,input,mapper);var expected=new LinkedHashMap<String,JsonNode>();all.path("relationPairs").forEach(p->expected.put(p.path("id").asText(),p));
  var assigned=new HashSet<String>();var seen=new HashSet<String>();var pending=new LinkedHashSet<String>();var decisions=mapper.createArrayNode();var links=mapper.createArrayNode();
  var original=(ObjectNode)all.deepCopy();original.remove("relationPairs");
  for(int i=0;i<batches.size();i++){
   var batch=batches.get(i);var stripped=(ObjectNode)batch.deepCopy();stripped.remove("relationPairs");
   if(!stripped.equals(original))throw ContextGuardPairProbe.invalid("batch_original");
   for(var pair:batch.path("relationPairs")){
    String id=pair.path("id").asText();if(!pair.equals(expected.get(id))||!assigned.add(id))throw ContextGuardPairProbe.invalid("batch_pair");
   }
   var checked=ContextGuardPairProbe.validate(outputs.get(i),batch,input,mapper);var unresolved=new HashSet<String>();
   checked.path("unresolvedPairIds").forEach(id->unresolved.add(id.asText()));pending.addAll(unresolved);
   var restored=new HashMap<String,JsonNode>();checked.path("restoredEvidence").forEach(e->restored.put(e.path("id").asText(),e));
   for(var decision:outputs.get(i).path("decisions")){
    String id=decision.path("id").asText();seen.add(id);decisions.add(decision);
    if(decision.path("verdict").asText().equals("uncertain"))pending.add(id);
    if(decision.path("verdict").asText().equals("requires_condition")&&!unresolved.contains(id)){
     var link=(ObjectNode)expected.get(id).deepCopy();link.put("reason",decision.path("reason").asText());
     if(restored.containsKey(id)){link.set("aQuote",restored.get(id).path("aQuote"));link.set("bQuote",restored.get(id).path("bQuote"));}
     links.add(link);
    }
   }
  }
  expected.keySet().stream().filter(id->!seen.contains(id)).forEach(pending::add);
  var inventory=ContextGuardConditionLinker.inventory(data,input,mapper);
  return mapper.valueToTree(Map.of("status",pending.isEmpty()?"pair_coverage_complete_not_quality_proof":"partial",
   "expectedPairs",expected.size(),"reviewedPairs",seen.size(),"unresolvedPairIds",pending,"decisions",decisions,"proposedLinks",links,
   "unreviewedInventorySourceIds",inventory.path("unreviewedSourceIds"),"inventoryCompletenessVerified",false));
 }
}
