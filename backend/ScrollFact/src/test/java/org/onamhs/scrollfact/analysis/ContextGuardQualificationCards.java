package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Lossless bridge into independent card audit, not production/UI output. */
final class ContextGuardQualificationCards {
 static ObjectNode candidates(JsonNode reverse,EvaluationInput input,ObjectMapper mapper) {
  var inspected=ContextGuardQualificationAudit.validate(reverse,input,mapper);
  var texts=ContextGuardQuoteReferences.sources(input);var result=mapper.createObjectNode();
  var cards=result.putArray("reviewCards");var pending=result.putArray("pendingLinks");
  var unresolved=new LinkedHashSet<String>();inspected.path("unreviewedSourceIds").forEach(id->unresolved.add(id.asText()));
  int sequence=0;
  for(var link:inspected.path("proposedLinks")) {
   String claim=link.path("claimSourceId").asText(),qualifier=link.path("qualifierSourceId").asText();var assessment=link.path("assessment");
   var card=mapper.createObjectNode().put("id","qualification-"+(++sequence)).put("kind","condition").put("heading","역방향 적용 조건 검토");
   card.putObject("anchor").put("sourceId",claim).put("quote",assessment.path("claimQuote").asText());
   card.putArray("related").addObject().put("sourceId",qualifier).put("quote",texts.get(qualifier));
   // Preserve every proposed dimension verbatim; do not silently correct a faulty
   // proposal before testing whether the independent audit can detect it.
   card.put("explanation","대상: "+assessment.path("target").asText()+"\n시점: "+assessment.path("time").asText()+"\n관계: "+assessment.path("relation").asText());
   card.put("boundary",assessment.path("scope").asText());
   var checked=ContextGuard.read(mapper.createArrayNode().add(card),input);
   if(checked.cards().size()!=1||cards.size()>=24) {
    pending.addObject().put("claimSourceId",claim).put("qualifierSourceId",qualifier).put("reason",cards.size()>=24?"audit_batch_limit":"card_contract_limit");
    unresolved.add(claim);unresolved.add(qualifier);
   } else cards.add(card);
  }
  result.put("status","candidates_not_quality_proof");result.set("unreviewedSourceIds",mapper.valueToTree(unresolved));return result;
 }
 static JsonNode checked(JsonNode reverse,JsonNode audit,EvaluationInput input,ObjectMapper mapper) {
  var candidates=candidates(reverse,input,mapper);var data=mapper.valueToTree(input);((ObjectNode)data).set("reviewCards",candidates.path("reviewCards"));
  JsonNode checked;
  if(candidates.path("reviewCards").isEmpty()) {
   if(!audit.isObject()||audit.size()!=1||!audit.path("reviews").isArray()||!audit.path("reviews").isEmpty())throw ContextGuardCardAudit.invalid("unexpected_audit");
   checked=mapper.valueToTree(Map.of("status","no_candidates_not_quality_proof","reviews",List.of(),"acceptedCardIds",List.of(),"flaggedCardIds",List.of()));
  } else checked=ContextGuardCardAudit.validate(audit,data,input,mapper);
  var accepted=new HashSet<String>();checked.path("acceptedCardIds").forEach(id->accepted.add(id.asText()));
  var unresolved=new LinkedHashSet<String>();candidates.path("unreviewedSourceIds").forEach(id->unresolved.add(id.asText()));
  var result=mapper.createObjectNode();var cards=result.putArray("acceptedCandidates");
  for(var card:candidates.path("reviewCards")) {
   if(accepted.contains(card.path("id").asText()))cards.add(card.deepCopy());
   else {unresolved.add(card.path("anchor").path("sourceId").asText());card.path("related").forEach(q->unresolved.add(q.path("sourceId").asText()));}
  }
  result.put("status","audited_candidates_not_quality_proof");result.set("pendingLinks",candidates.path("pendingLinks").deepCopy());
  result.set("unreviewedSourceIds",mapper.valueToTree(unresolved));result.set("audit",checked);return result;
 }
}
