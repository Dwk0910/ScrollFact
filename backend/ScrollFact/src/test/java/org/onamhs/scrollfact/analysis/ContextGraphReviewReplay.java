package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.net.URI;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research adapter: proposals are review input only; never synthesized cards or audit verdicts. */
final class ContextGraphReviewReplay {
 record Saved(JsonNode inventory,JsonNode graph) {}
 static Saved saved(JsonNode data,EvaluationInput input,ObjectMapper mapper)throws Exception {
  if(!data.path("wholeParagraphAnchor").isBoolean()||!data.path("wholeParagraphAnchor").asBoolean())throw invalid("whole_paragraph_required");
  if(!data.path("connectionGraphRequest").isObject()||!data.path("connectionGraphOutput").isObject())throw invalid("saved_graph_required");
  GroqResearchReplay.validateCaptured("context-connection-graph",data,data.path("connectionGraphRequest"),input.passages(),mapper);
  var inventory=ContextGuardConditionLinker.inventory(data,input,mapper);
  var graph=ContextGuardConnectionGraph.validate(data.path("connectionGraphOutput"),data,input,mapper);
  // Only restored quotations can be proposed. Failed siblings are retained as
  // graphRejectedReferences/pending candidates by result(), not silently cleared.
  return new Saved(inventory,graph);
 }
 static JsonNode request(JsonNode data,EvaluationInput input,ObjectMapper mapper)throws Exception {
  var saved=saved(data,input,mapper);
  var reviewer=new ContextGuardReviewer("unused-offline","gemini-placeholder",URI.create("https://example.invalid"),mapper,null,(s,n)->{});
  var payload=(ObjectNode)mapper.readTree(reviewer.request(input,ContextGuard.unavailable(),saved.inventory()));
  var body=(ObjectNode)mapper.readTree(payload.at("/contents/0/parts/0/text").asText());
  body.set("connectionProposals",saved.graph().path("proposedLinks").deepCopy());
  ((ObjectNode)payload.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(body));
  var system=(ObjectNode)payload.at("/systemInstruction/parts/0");
  system.put("text",system.path("text").asText()+"""

CONNECTION PROPOSALS ARE UNVERIFIED INPUT:
connectionProposals contains original quotation pairs proposed by an earlier discovery stage.
They are NOT supported cards, verified dependencies, or requirements to publish a warning.
Review the full original independently and retain the existing inspection and conditionResolutions
contract for ALL sources and candidates. Recover useful connections absent from these proposals.
For EVERY supplied proposal, its candidateId must have either a supported applicable target in
targets or a rejected comparison for that SAME claimSourceId in consideredClaims. A linked
candidate can have valid targets AND rejected consideredClaims. Do not silently drop the latter.
Do not put the same proposed pair in both lists. If uncertain, retain status unresolved; do not
manufacture a negative comparison merely to complete the record. Empty discovery results or a
previous negative proposal do not prove that no applicable claim exists.
Every rejected comparison needs the exact compared claimQuote, reason, claimMeaning and
conditionEffectOnClaim, including when the candidate is linked to another target. Quote the
WHOLE compared source if it contains at most 1200 characters. For longer sources select a complete
span containing the proposed claim; do not replace it with a different claim in the same paragraph.
For accepted proposals, target claimQuote must contain the proposed claim quote, preserving its
scope; return the corresponding supported card under the existing review contract. If you cannot
establish that identity, leave the candidate unresolved instead of silently substituting another claim.
Read the whole anchor paragraph before judging missing context. A qualifier already IN that
paragraph is not a new omission just because the discovery quote selected only its last sentence.
Alternative workflows, optional feature-preservation steps and failure-only remedies are not general
eligibility requirements. Preserve any stated purpose or failure condition. Merge overlapping
supported guidance for the same anchor where appropriate, without omitting distinct restrictions.
These receipts track what you reviewed, not whether your semantic judgment is infallible.
""");
  return ContextGuardQuoteReferences.request(payload,input,mapper,true);
 }

 static JsonNode result(JsonNode data,JsonNode referenceOutput,EvaluationInput input,ObjectMapper mapper)throws Exception {
  var saved=saved(data,input,mapper);
  var restored=ContextGuardQuoteReferences.restorePartial(referenceOutput,input,true);
  var review=restored.output();
  var report=ContextGuard.withUnreviewed(ContextGuard.reviewed(review,input),input,restored.affectedSources(),restored.failures().size());
  var inventory=(ObjectNode)ContextGuardConditionReview.checked(review,saved.inventory(),input,mapper).deepCopy();
  var pending=strings(inventory.path("unlinkedCandidateIds"));var pendingSources=strings(inventory.path("unreviewedSourceIds"));
  var candidates=new LinkedHashMap<String,JsonNode>();saved.inventory().path("candidates").forEach(c->candidates.put(c.path("id").asText(),c));
  for(var failure:saved.graph().path("rejectedReferences")) {
   String id=failure.path("candidateId").asText();pending.add(id);pendingSources.add(candidates.get(id).path("sourceId").asText());
  }
  var rows=new LinkedHashMap<String,JsonNode>();inventory.path("resolutions").forEach(r->rows.put(r.path("candidateId").asText(),r));
  var negatives=strings(inventory.path("noApplicableClaimCandidateIds"));
  var comparisons=new HashMap<String,List<JsonNode>>();var comparisonFailures=mapper.createArrayNode();
  var texts=ContextGuardQuoteReferences.sources(input);
  for(var entry:rows.entrySet()) {
   String id=entry.getKey();var row=entry.getValue();String status=row.path("status").asText();
   boolean hasValidatedTarget=false;
   for(var target:inventory.path("proposedLinks"))if(id.equals(target.path("candidateId").asText()))hasValidatedTarget=true;
   if(!(status.equals("no_applicable_claim")&&negatives.contains(id))&&!(status.equals("linked")&&hasValidatedTarget))continue;
   String own=candidates.get(id).path("sourceId").asText();var seen=new HashSet<String>();var accepted=new ArrayList<JsonNode>();
   if(!row.path("consideredClaims").isArray()) {
    comparisonFailures.addObject().put("candidateId",id).put("index",-1).put("reason","comparison_array");pending.add(id);pendingSources.add(own);continue;
   }
   int index=0;
   for(var comparison:row.path("consideredClaims")) {
    String source=comparison.path("claimSourceId").asText();String quote=comparison.path("claimQuote").asText();String text=texts.get(source);
    boolean valid=ContextGuardConnectionGraph.fields(comparison,Set.of("claimSourceId","claimQuote","reason","claimMeaning","conditionEffectOnClaim"))
     &&comparison.path("claimSourceId").isTextual()&&!source.equals(own)&&text!=null&&seen.add(source)
     &&ContextGuardConditionInventory.nonblank(comparison,"claimQuote")&&quote.length()<=1200
     &&text.contains(quote)&&(text.length()>1200||text.equals(quote));
    for(String field:List.of("reason","claimMeaning","conditionEffectOnClaim"))valid&=ContextGuardConditionInventory.nonblank(comparison,field);
    if(valid)accepted.add(comparison);else {
     comparisonFailures.addObject().put("candidateId",id).put("index",index).put("reason","invalid_comparison");
     pending.add(id);pendingSources.add(own);if(text!=null)pendingSources.add(source);
    }
    index++;
   }
   // Repeated comparisons to one source are ambiguous, not independent receipts.
   var duplicated=new HashSet<String>();var once=new HashSet<String>();
   for(var comparison:row.path("consideredClaims"))if(!once.add(comparison.path("claimSourceId").asText()))duplicated.add(comparison.path("claimSourceId").asText());
   accepted.removeIf(c->duplicated.contains(c.path("claimSourceId").asText()));comparisons.put(id,accepted);
  }
  var receipts=mapper.createArrayNode();var gaps=mapper.createArrayNode();var unpublishable=new ArrayList<JsonNode>();
  int acceptedCount=0,declinedCount=0,index=0;
  for(var proposal:saved.graph().path("proposedLinks")) {
   String id=proposal.path("candidateId").asText(),claim=proposal.path("claimSourceId").asText(),quote=proposal.path("claimQuote").asText();
   boolean accepted=false,declined=false;
   for(var target:inventory.path("proposedLinks"))if(id.equals(target.path("candidateId").asText())&&claim.equals(target.path("claimSourceId").asText())
      &&target.at("/assessment/claimQuote").asText().contains(quote)
      &&proposal.path("qualifierQuote").asText().equals(target.path("qualifierQuote").asText()))accepted=true;
   for(var comparison:comparisons.getOrDefault(id,List.of()))if(claim.equals(comparison.path("claimSourceId").asText())&&comparison.path("claimQuote").asText().contains(quote))declined=true;
   boolean cardPresent=report.cards().stream().anyMatch(card->represents(card,proposal));
   boolean contradiction=declined&&(accepted||cardPresent);
   // Card generation is independent of condition receipts. A supported decision
   // cannot overrule a rejection or replace a missing applicability receipt.
   if(cardPresent&&(!accepted||declined))unpublishable.add(proposal);
   String disposition=accepted&&declined?"conflicting_receipts":declined&&cardPresent?"conflicting_card":accepted?"accepted_receipt":declined?"declined_receipt":"unreviewed";
   var receipt=(ObjectNode)proposal.deepCopy();receipt.put("proposalIndex",index++).put("disposition",disposition);receipts.add(receipt);
   if(contradiction)gaps.add(receipt.deepCopy());
   else if(accepted)acceptedCount++;
   else if(declined)declinedCount++;
   else gaps.add(receipt.deepCopy());
   if(contradiction||accepted==declined){pending.add(id);pendingSources.add(claim);pendingSources.add(proposal.path("qualifierSourceId").asText());}
  }
  if(!unpublishable.isEmpty()) {
   var retained=report.cards().stream().filter(card->unpublishable.stream().noneMatch(p->represents(card,p))).toList();
   report=new ContextGuard.Report("partial",retained,report.rejected()+report.cards().size()-retained.size(),report.coverage(),report.conditionInventory());
  }
  inventory.set("unlinkedCandidateIds",mapper.valueToTree(pending));inventory.set("unreviewedSourceIds",mapper.valueToTree(pendingSources));
  inventory.set("graphProposalReceipts",receipts);inventory.set("graphUnreviewedLinks",gaps);inventory.set("graphComparisonFailures",comparisonFailures);
  inventory.set("graphRejectedReferences",saved.graph().path("rejectedReferences").deepCopy());
  inventory.putObject("graphProposalCoverage").put("expected",index).put("acceptedReceipts",acceptedCount).put("declinedReceipts",declinedCount).put("unreviewed",gaps.size()).put("semanticAccuracyVerified",false);
  var origins=inventory.putArray("graphCandidateDispositions");
  for(var row:saved.graph().path("resolutions"))origins.addObject().put("candidateId",row.path("candidateId").asText()).put("discoveryStatus",row.path("status").asText());
  if(!gaps.isEmpty()||!comparisonFailures.isEmpty()||!saved.graph().path("rejectedReferences").isEmpty())inventory.put("status","partial");
  return mapper.valueToTree(ContextGuard.withConditionInventory(report,inventory));
 }
 static boolean represents(ContextGuard.Card card,JsonNode proposal) {
  return card.anchor().sourceId().equals(proposal.path("claimSourceId").asText())&&card.anchor().quote().contains(proposal.path("claimQuote").asText())
   &&card.related().stream().anyMatch(q->q.sourceId().equals(proposal.path("qualifierSourceId").asText())&&q.quote().contains(proposal.path("qualifierQuote").asText()));
 }
 static LinkedHashSet<String> strings(JsonNode values){var result=new LinkedHashSet<String>();values.forEach(v->result.add(v.asText()));return result;}
 static ReaderValidationFailure invalid(String where){return new ReaderValidationFailure("CONTEXT_GRAPH_REVIEW",where);}
}
