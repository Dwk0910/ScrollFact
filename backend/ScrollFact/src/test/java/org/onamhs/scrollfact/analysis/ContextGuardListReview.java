package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research-only explicit audit of authored lists. Adjacency does not establish conditions. */
final class ContextGuardListReview {
 static final Set<String> RELATIONS=Set.of("joint_conditions","alternatives","procedure","examples","independent","uncertain");
 static List<SourceList> groups(EvaluationInput input) {
  var ids=new HashSet<>(ContextGuard.sourceIds(input));
  return input.context().lists().stream().filter(g->!g.sourceIds().isEmpty()&&(g.precedingSourceId().isBlank()||ids.contains(g.precedingSourceId()))
   &&ids.containsAll(g.sourceIds())&&!g.sourceIds().contains(g.precedingSourceId())).toList();
 }
 static JsonNode request(JsonNode captured,EvaluationInput input,ObjectMapper mapper)throws Exception {
  ObjectNode result=captured.deepCopy();var groups=groups(input);
  var data=(ObjectNode)mapper.readTree(result.at("/contents/0/parts/0/text").asText());
  data.set("listReviewGroups",mapper.valueToTree(groups));
  ((ObjectNode)result.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(data));
  var schema=(ObjectNode)result.at("/generationConfig/responseJsonSchema");
  var idSchema=mapper.createObjectNode().put("type","string");
  if(!groups.isEmpty())idSchema.set("enum",mapper.valueToTree(groups.stream().map(SourceList::id).toList()));
  var item=Map.of("type","object","properties",Map.of("listId",idSchema,
   "relationship",Map.of("type","string","enum",RELATIONS.stream().sorted().toList()),
   "reason",Map.of("type","string"),"appliesToSourceIds",Map.of("type","array","items",Map.of("type","string","enum",ContextGuard.sourceIds(input)))),"required",List.of("listId","relationship","reason","appliesToSourceIds"),"additionalProperties",false);
  ((ObjectNode)schema.path("properties")).set("listReviews",mapper.valueToTree(Map.of("type","array","minItems",groups.size(),"maxItems",groups.size(),"items",item)));
  ((ArrayNode)schema.path("required")).add("listReviews");
  var system=(ObjectNode)result.at("/systemInstruction/parts/0");
  system.put("text",system.path("text").asText()+"\nAUTHOR LIST AUDIT: Return one listReviews entry for every listReviewGroups ID. Read the lead (precedingSourceId, when present), the supplied heading context, and ALL members. For a list without a lead source ID, headings are context only, not quotable source IDs. Identify the actual existing source assertion whose applicability the list qualifies. Return appliesToSourceIds for joint_conditions only; return an empty array for other relationships. A list with a lead must use that lead as its sole appliesToSourceIds entry. A list without a lead must name at least one actual non-member source assertion or remain uncertain. Never invent an ID for a heading. Sharing and adaptation can be separately permitted actions, not jointly mandatory actions. A navigation link or resource label alone is not a requirement or exception; do not force cards just to connect labels. A linked article can contain a claim, so judge its actual supplied wording rather than treating all hyperlinks as navigation. Choose joint_conditions only when the author makes the list requirements jointly necessary for the applicable source assertion; alternatives for choices; procedure for steps; examples for illustrations; independent for unrelated statements; uncertain if you cannot establish the relationship. Explain why from the actual wording. A shared heading or adjacent layout alone is not evidence. A lead saying that a claim depends on conditions in the following list is not self_contained when those conditions have separate source IDs. For joint_conditions, connect each appliesToSourceIds assertion to ALL required members in a supported card, preserve the conjunction and exceptions, and use needs_link inspections. Do not transfer these conditions to a different action or a separate eligibility path. Other list types do not automatically require a warning. No card quota; assess non-list passages as before. This audit is a model judgment, not ground truth.");
  return result;
 }
 static ContextGuard.Report reviewed(JsonNode restored,EvaluationInput input) {
  var report=ContextGuard.reviewed(restored,input);var expected=new LinkedHashMap<String,SourceList>();
  for(var group:groups(input))if(expected.put(group.id(),group)!=null)throw invalid();
  var reviews=restored.path("listReviews");var byId=new HashMap<String,JsonNode>();
  if(!reviews.isArray())return invalidate(report,input,groupSourceIds(expected.values()));
  for(var row:reviews) {
   String id=row.path("listId").asText();
   if(!expected.containsKey(id)||byId.put(id,row)!=null||!RELATIONS.contains(row.path("relationship").asText())||row.path("reason").asText().isBlank())throw invalid();
   claims(row,expected.get(id),input);
  }
  var incomplete=new LinkedHashSet<String>();
  for(var group:expected.values()) {
   var row=byId.get(group.id());
   if(row==null||row.path("relationship").asText().equals("uncertain")){incomplete.addAll(groupSourceIds(List.of(group)));continue;}
   if(!row.path("relationship").asText().equals("joint_conditions"))continue;
   var applies=claims(row,group,input);
   // Each actual assertion must be connected to the entire joint set. A single
   // card may cover multiple assertions, but separate partial cards cannot.
   boolean linked=!applies.isEmpty()&&applies.stream().allMatch(claim->report.cards().stream().anyMatch(card->{
    var quoted=new HashSet<String>();quoted.add(card.anchor().sourceId());card.related().forEach(q->quoted.add(q.sourceId()));
    return applies.contains(card.anchor().sourceId())&&quoted.contains(claim)&&quoted.containsAll(group.sourceIds());
   }));
   if(!linked){incomplete.addAll(groupSourceIds(List.of(group)));incomplete.addAll(applies);}
  }
  return invalidate(report,input,incomplete);
 }
 static Set<String> repairTargets(JsonNode original,EvaluationInput input) {
  var targets=new LinkedHashSet<>(ContextGuard.repairTargets(original,input));
  targets.addAll(reviewed(original,input).coverage().unreviewedSourceIds());
  return Collections.unmodifiableSet(targets);
 }
 static JsonNode repairRequest(ContextGuardReviewer reviewer,byte[] initial,JsonNode original,EvaluationInput input,ObjectMapper mapper)throws Exception {
  var payload=request(reviewer.repairRequest(initial,original,input,repairTargets(original,input)),input,mapper);
  var data=(ObjectNode)mapper.readTree(payload.at("/contents/0/parts/0/text").asText());
  data.set("missingListConnections",mapper.valueToTree(missingListConnections(original,input)));
  ((ObjectNode)payload.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(data));
  var system=(ObjectNode)payload.at("/systemInstruction/parts/0");
  system.put("text",system.path("text").asText()+"\nLIST REPAIR: Some repairSourceIds come from a missing or incomplete authored-list review, even when earlier individual inspections said self_contained. missingListConnections explicitly lists prior joint requirements that lack a complete card: for each listed assertion, connect ALL requiredSourceIds together, unless re-reading the source shows the prior relationship was wrong. Treat these entries as review claims to reassess, not established truth. A generic reference to following terms does not substitute for the actual listed terms. Review those sources together with their lead and members. Return listReviews for all supplied groups. Preserve each prior list review outside the repair sources exactly. For affected groups, re-evaluate the relationship from the original, not from the prior label. Joint requirements need cards connecting the actual appliesToSourceIds assertions to all required members. Headings are context, never invented source IDs. Do not replace missing cards with an inventory alone. If the prior joint label was incorrect, explain the corrected relationship without forcing a warning. Keep existing unrelated cards; return only changes involving repairSourceIds.");
  return ContextGuardQuoteReferences.request(payload,input,mapper);
 }
 static List<Map<String,Object>> missingListConnections(JsonNode original,EvaluationInput input) {
  // Validate receipts first; never manufacture targets from malformed model IDs.
  reviewed(original,input);
  var cards=ContextGuard.reviewed(original,input).cards();var result=new ArrayList<Map<String,Object>>();
  for(var group:groups(input))for(var row:original.path("listReviews")) {
   if(!group.id().equals(row.path("listId").asText())||!row.path("relationship").asText().equals("joint_conditions"))continue;
   var applies=claims(row,group,input);var missing=new ArrayList<String>();
   for(String claim:applies) {
    boolean linked=cards.stream().anyMatch(card->{
     var quoted=new HashSet<String>();quoted.add(card.anchor().sourceId());card.related().forEach(q->quoted.add(q.sourceId()));
     return applies.contains(card.anchor().sourceId())&&quoted.contains(claim)&&quoted.containsAll(group.sourceIds());
    });
    if(!linked)missing.add(claim);
   }
   if(!missing.isEmpty())result.add(Map.of("listId",group.id(),"appliesToSourceIds",List.copyOf(applies),"missingAssertionIds",missing,"requiredSourceIds",group.sourceIds()));
  }
  return List.copyOf(result);
 }
 static JsonNode checkedRepair(JsonNode original,JsonNode patch,EvaluationInput input) {
  var targets=repairTargets(original,input);
  // Require complete receipts before merging. Missing rows must not erase earlier audits.
  var expected=new LinkedHashMap<String,SourceList>();groups(input).forEach(g->expected.put(g.id(),g));
  var rows=patch.path("listReviews");if(!rows.isArray()||rows.size()!=expected.size())throw invalid();
  var seen=new HashSet<String>();var retained=com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.arrayNode();
  for(var row:rows) {
   String id=row.path("listId").asText();var group=expected.get(id);
   if(group==null||!seen.add(id)||!RELATIONS.contains(row.path("relationship").asText())||row.path("reason").asText().isBlank())throw invalid();
   claims(row,group,input);
   JsonNode prior=null;for(var old:original.path("listReviews"))if(id.equals(old.path("listId").asText()))prior=old;
   var oldApplies=prior==null?Set.<String>of():claims(prior,group,input);
   boolean affected=targets.contains(group.precedingSourceId())||group.sourceIds().stream().anyMatch(targets::contains)||oldApplies.stream().anyMatch(targets::contains);
   if(!affected) {
    if(prior==null||!prior.path("relationship").equals(row.path("relationship"))||!oldApplies.equals(claims(row,group,input)))throw invalid();
    // Rewording or translation is not an authorized edit: preserve the original
    // receipt verbatim instead of rejecting otherwise usable targeted work.
    retained.add(prior.deepCopy());
   } else retained.add(row.deepCopy());
  }
  var merged=(ObjectNode)ContextGuard.checkedRepair(original,patch,targets,input);
  merged.set("listReviews",retained);
  return merged;
 }
 private static ContextGuard.Report invalidate(ContextGuard.Report report,EvaluationInput input,Collection<String> additional) {
  var missing=new HashSet<>(report.coverage().unreviewedSourceIds());
  missing.addAll(additional);
  var ids=ContextGuard.sourceIds(input);
  return new ContextGuard.Report(missing.isEmpty()?report.status():"partial",report.cards(),report.rejected(),
   new ContextGuard.Coverage("model_review",ids.stream().filter(id->!missing.contains(id)).toList(),ids.stream().filter(missing::contains).toList()));
 }
 private static Set<String> groupSourceIds(Collection<SourceList> groups) {
  var ids=new LinkedHashSet<String>();for(var g:groups){if(!g.precedingSourceId().isBlank())ids.add(g.precedingSourceId());ids.addAll(g.sourceIds());}return ids;
 }
 private static Set<String> claims(JsonNode row,SourceList group,EvaluationInput input) {
  var result=new LinkedHashSet<String>();var supplied=row.path("appliesToSourceIds");
  if(!supplied.isMissingNode()) {
   if(!supplied.isArray())throw invalid();
   var known=new HashSet<>(ContextGuard.sourceIds(input));
   for(var id:supplied)if(!id.isTextual()||!known.contains(id.asText())||group.sourceIds().contains(id.asText())||!result.add(id.asText()))throw invalid();
  }
  if(!row.path("relationship").asText().equals("joint_conditions")) {if(!result.isEmpty())throw invalid();return result;}
  if(!group.precedingSourceId().isBlank()) {
   // Accept stored legacy lead-list reviews during replay; new schema always asks for targets.
   if(result.isEmpty())result.add(group.precedingSourceId());
   if(!result.equals(Set.of(group.precedingSourceId())))throw invalid();
  }
  return result;
 }
 private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("CONTEXT_LIST_REVIEW","listReviews");}
}
