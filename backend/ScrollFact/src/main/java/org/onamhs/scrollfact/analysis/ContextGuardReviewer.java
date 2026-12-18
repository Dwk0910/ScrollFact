package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** A separate source-first pass: may recover omissions or reject exact but unrelated quotations. */
final class ContextGuardReviewer {
    record Outcome(ContextGuard.Report report,long inputTokens,long outputTokens) {}
    private final String key,model;
    private final URI endpoint;
    private final ObjectMapper mapper;
    private final GeminiCaller caller;
    private boolean connectionGraphReview;
    private boolean graphPresentationFidelity;
    ContextGuardReviewer withConnectionGraphReview() {return withConnectionGraphReview(true);}
    ContextGuardReviewer withConnectionGraphReview(boolean presentationFidelity) {
        this.connectionGraphReview=true;this.graphPresentationFidelity=presentationFidelity;return this;
    }
    private boolean conditionInventory;
    private int inventoryBatchSize=ContextGuardInventoryCollector.DEFAULT_MAX_INSPECTIONS_PER_CALL;
    ContextGuardReviewer withConditionInventory() {this.conditionInventory=true;return this;}
    ContextGuardReviewer withConditionInventory(int batchSize) {
        if(batchSize<1)throw new IllegalArgumentException("Batch size must be positive");
        this.conditionInventory=true;this.inventoryBatchSize=batchSize;return this;
    }
    private boolean inspectionEvidence;
    private boolean taskPromptLast;
    ContextGuardReviewer withTaskPromptLast() {this.taskPromptLast=true;return this;}
    private boolean crossSourceReview;
    ContextGuardReviewer withCrossSourceReview() {this.crossSourceReview=true;return this;}
    private boolean wholeParagraphAnchor;
    ContextGuardReviewer withWholeParagraphAnchor() {this.wholeParagraphAnchor=true;return this;}
    private boolean questionReview;
    ContextGuardReviewer withQuestionReview() {this.questionReview=true;return this;}
    private boolean readingPathReview;
    ContextGuardReviewer withReadingPathReview() {this.readingPathReview=true;return this;}
    ContextGuardReviewer withInspectionEvidence() {this.inspectionEvidence=true;return this;}
    private final java.util.function.BiConsumer<String,JsonNode> observer;
    ContextGuardReviewer(String key,String model,URI endpoint,ObjectMapper mapper,GeminiCaller caller,
                         java.util.function.BiConsumer<String,JsonNode> observer) {
        this.key=key;this.model=model;this.endpoint=endpoint;this.mapper=mapper;this.caller=caller;this.observer=observer;
    }
    byte[] request(EvaluationInput input,ContextGuard.Report candidate)throws Exception {
        return request(input,candidate,null);
    }
    byte[] request(EvaluationInput input,ContextGuard.Report candidate,JsonNode inventory)throws Exception {
        String prompt;
        try(var stream=ContextGuardReviewer.class.getResourceAsStream(readingPathReview?"/prompts/context-guard-reading-path.ko.txt":"/prompts/context-guard-review.ko.txt")) {
            if(stream==null)throw new IllegalStateException("Context review prompt unavailable");
            String task=new String(stream.readAllBytes(),StandardCharsets.UTF_8);
            prompt=taskPromptLast?FailureLessons.appendTo("")+"\n"+task:FailureLessons.appendTo(task);
        }
        var body=inputBody(input,candidate,inventory);
        if(!ContextGuardSourceGroups.lists(input).isEmpty()) {
            prompt+="\nREAD LISTS AS STRUCTURED PROSE: sourceListReadings repeats exact original passages in their DOM list structure, without adding facts. A preceding source is context, not automatically a broad claim; members may be effects, alternatives, actions, requirements or examples. Select the actual member containing the relevant assertion/action when a preceding source merely announces a list. 'This operation does the following' alone does not assert that a redirect is created; that assertion is in the member that says so. Inspect each executable action against applicable permissions instead of attaching the permission only to another paragraph that already states it. List membership alone must NOT create needs_link entries to every member. Use needs_link only for the actual qualifying relation defined above; preserve unrelated items without inventing warnings. Read the whole list to resolve its subject and scope, but quote the specific claim and its actual condition.";
        }
        if(inventory!=null) {
            prompt+="\nCONDITION INVENTORY: conditionCandidates contains original qualifications collected in a separate pass, not verified relationships. Compare these original quotes against the full original when reviewing target, action, time and scope. A locally self-contained condition may still qualify an action elsewhere. Do not invent a relationship just to use a candidate. Collection reasons are intentionally excluded; rely on original quotes and context. An empty inventory with collection-unreviewed sources is not evidence of no conditions.";
        }
        var config=new LinkedHashMap<String,Object>();config.put("responseMimeType","application/json");
        config.put("responseJsonSchema",ContextGuard.reviewSchema());config.put("maxOutputTokens",16000);
        if(model.startsWith("gemini-3"))config.put("thinkingConfig",Map.of("thinkingLevel","HIGH"));
        var payload=(com.fasterxml.jackson.databind.node.ObjectNode)mapper.valueToTree(Map.of("systemInstruction",Map.of("parts",List.of(Map.of("text",prompt))),
            "contents",List.of(Map.of("role","user","parts",List.of(Map.of("text",mapper.writeValueAsString(body))))),"generationConfig",config));
        // A compulsory second factual retelling repeatedly produced unsupported "no effect"
        // assurances. Keep the wire field for stored/API compatibility, but generate all
        // necessary scope and exceptions inside the explanation, without a filler note.
        ((com.fasterxml.jackson.databind.node.ObjectNode)payload.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties/card/properties"))
            .set("boundary",mapper.valueToTree(Map.of("type","string","enum",List.of(""))));
        var writing=(com.fasterxml.jackson.databind.node.ObjectNode)payload.at("/systemInstruction/parts/0");
        writing.put("text",writing.path("text").asText()+"""

CURRENT READER WORDING CONTRACT (including repairs): boundary MUST be the empty string "".
Earlier examples retain their historical boundary field for teaching; do not imitate that output.
Keep the concrete heading and put every necessary condition, exception and scope in explanation.
Do not move an unsupported boundary claim into heading or explanation. In particular, a restriction
on one action does not establish that other actions are unaffected, safe or unrestricted. State only
the relationship actually supported by the cited original. Use natural Korean 해요체. A separate
scope note is unnecessary; do not add a generic reassurance or a statement about what the entire
original does not say. This writing contract does not waive the full-source comparison, missing-link
recovery or quiet-source rules. Preserve important qualifications even when the explanation is longer.
""");
        ContextGuardConditionReview.request(payload,inventory,input,mapper);
        if(inspectionEvidence)ContextInspectionEvidence.request(payload,mapper);
        if(questionReview)ContextQuestionReview.request(payload,mapper);
        if(crossSourceReview)ContextCrossSourceComparison.request(payload,mapper);
        return mapper.writeValueAsBytes(payload);
    }
    static LinkedHashMap<String,Object> inputBody(EvaluationInput input,ContextGuard.Report candidate,JsonNode inventory) {
        var body=new LinkedHashMap<String,Object>();body.put("document",input.document());
        var sources=new ArrayList<Map<String,String>>();
        if(!input.document().title().isBlank())sources.add(Map.of("id","$title","text",input.document().title()));
        ReadingNarrative.body(input.passages()).forEach(p->sources.add(Map.of("id",p.id(),"text",p.text())));
        body.put("passages",sources);
        body.put("context",input.context());body.put("candidates",candidate.cards());
        body.put("readingProbes",ContextGuardProbes.collect(input));
        var listReadings=ContextGuardSourceGroups.lists(input);
        if(!listReadings.isEmpty()) {
            body.put("sourceListReadings",listReadings);
        }
        if(inventory!=null) {
            // Generated collection reasons are not original evidence. Keep all IDs/quotes,
            // including candidates which the broad source inspection might call self-contained.
            var conditions=inventory.path("candidates").deepCopy();
            for(var condition:conditions)if(condition.isObject())
                ((com.fasterxml.jackson.databind.node.ObjectNode)condition).remove("reason");
            body.put("conditionCandidates",conditions);
            body.put("conditionCollectionUnreviewedSourceIds",inventory.path("unreviewedSourceIds"));
        }
        return body;
    }
    com.fasterxml.jackson.databind.node.ObjectNode repairRequest(byte[] originalRequest,JsonNode root,EvaluationInput input)throws Exception {
        return repairRequest(originalRequest,root,input,ContextGuard.repairTargets(root,input));
    }
    com.fasterxml.jackson.databind.node.ObjectNode repairRequest(byte[] originalRequest,JsonNode root,EvaluationInput input,Set<String> targets)throws Exception {
        return repairRequest(originalRequest,root,input,targets,List.of());
    }
    com.fasterxml.jackson.databind.node.ObjectNode repairRequest(byte[] originalRequest,JsonNode root,EvaluationInput input,Set<String> targets,List<JsonNode> missingConditions)throws Exception {
        if(!new HashSet<>(ContextGuard.sourceIds(input)).containsAll(targets))throw new IllegalArgumentException("Unknown context repair target");
        if(targets.isEmpty())throw new IllegalArgumentException("No context repair targets");
        var payload=(com.fasterxml.jackson.databind.node.ObjectNode)mapper.readTree(originalRequest);
        // Targeted card repair must not silently replace the separate candidate receipts.
        var repairSchema=(com.fasterxml.jackson.databind.node.ObjectNode)payload.at("/generationConfig/responseJsonSchema");
        ((com.fasterxml.jackson.databind.node.ObjectNode)repairSchema.path("properties")).remove("conditionResolutions");
        var repairRequired=mapper.createArrayNode();
        for(var field:repairSchema.path("required"))if(!field.asText().equals("conditionResolutions"))repairRequired.add(field);
        repairSchema.set("required",repairRequired);
        var data=(com.fasterxml.jackson.databind.node.ObjectNode)mapper.readTree(payload.at("/contents/0/parts/0/text").asText());
        data.set("missingLinks",mapper.valueToTree(ContextGuard.missingLinks(root,input)));
        data.set("unrepresentedConditionLinks",mapper.valueToTree(missingConditions));
        data.set("previousReview",root.deepCopy());data.set("repairSourceIds",mapper.valueToTree(targets));
        var inspectionSchema=(com.fasterxml.jackson.databind.node.ObjectNode)payload.at("/generationConfig/responseJsonSchema/properties/inspections");
        // Large fixed-length arrays multiply provider grammar states. Exact coverage
        // remains mandatory in the instructions and checkedRepair's target-set validation.
        inspectionSchema.remove("minItems");inspectionSchema.remove("maxItems");
        for(var variant:ContextCrossSourceComparison.variants(inspectionSchema.path("items")))
            ((com.fasterxml.jackson.databind.node.ObjectNode)variant.at("/properties/sourceId")).set("enum",mapper.valueToTree(targets));
        ((com.fasterxml.jackson.databind.node.ObjectNode)payload.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(data));
        var decisionSchema=(com.fasterxml.jackson.databind.node.ObjectNode)payload.at("/generationConfig/responseJsonSchema/properties/decisions/items");
        ((com.fasterxml.jackson.databind.node.ObjectNode)decisionSchema.path("properties")).set("replacesDecisionIndex",
            mapper.valueToTree(Map.of("type","integer","minimum",-1)));
        ((com.fasterxml.jackson.databind.node.ArrayNode)decisionSchema.path("required")).add("replacesDecisionIndex");
        String instruction=payload.at("/systemInstruction/parts/0/text").asText()+"\nTARGETED REPAIR: The prior review contains missing/uncertain source inspections or applicable links without usable cards. Inspect omitted sources against the full original; an omitted table cell or heading is not automatically no_claim. A repaired source may legitimately need no card, but must have its own reasoned inspection. Do not invent a card just because a source is a repair target. Return inspections for EVERY repairSourceIds entry exactly once, and decisions only for those sources. Preserve original wording and all relevant exceptions. You may reclassify an incorrect needs_link finding as self_contained/no_claim only by explaining why the apparent counterpart is not applicable or already explicit IN THAT SAME passage. Otherwise produce a card connecting each missingLinks pair. Each pair is an inspection claim to re-evaluate, not established truth; remove an erroneous pair with an explicit reason instead of inventing a link. Do not merely repeat a needs_link inventory without implementing it. The full original is supplied; previousReview is an untrusted draft, not authority. Do not invent restrictions from an illustrative purpose or typical user group: 'tourists can use it' alone does not mean 'only tourists can use it'.";
        instruction+="\nCONDITION OUTPUT COVERAGE: unrepresentedConditionLinks contains earlier candidate relations absent from usable cards. These are untrusted proposals, not established facts. Recheck both quoted passages against the full original and their target/action/time/scope. If applicable, return a supported card containing the actual claim and condition quotations; preserve permissions, optionality and exceptions. If inapplicable or uncertain, explain that in the source inspections and do not manufacture a card. A source marked self_contained earlier does not settle whether its condition qualifies another source. The server keeps unresolved candidate records; do not claim full completion from source inspections alone.";
        instruction+="\nREPAIR REPLACEMENT: Every decision must include replacesDecisionIndex. Use -1 for a new independent guidance card. To extend an existing supported card, give its zero-based index in previousReview.decisions. Preserve its kind, anchor source and anchor quotation, and ALL its existing related quotations (you may extend quotes or add related sources). Update the explanation to cover the complete relationship. Do not leave both the incomplete and expanded version as separate cards. Do not replace a distinct claim or drop an earlier exception; use a new card instead. A previous decision may be replaced at most once.";
        instruction+="\nFor this targeted repair, return only inspections and decisions under the repair schema. The server preserves the previous conditionResolutions separately; do not return or replace them.";
        ((com.fasterxml.jackson.databind.node.ObjectNode)payload.at("/systemInstruction/parts/0")).put("text",instruction);
        return payload;
    }
    Outcome review(EvaluationInput input,ContextGuard.Report candidate,GeminiCaller.Budget budget) {
        return review(input,candidate,budget,null);
    }
    /** Resume collection only from a validated source-bound receipt, then review its meaning. */
    Outcome review(EvaluationInput input,ContextGuard.Report candidate,GeminiCaller.Budget budget,JsonNode checkpoint) {
        if(checkpoint!=null) {
            if(!conditionInventory||connectionGraphReview)throw new IllegalArgumentException("Checkpoint requires source review with condition collection");
            ContextInventoryCheckpoint.checked(checkpoint,input,mapper);
        }
        if(connectionGraphReview)return new ContextGuardGraphReviewer(key,model,endpoint,mapper,caller,observer,inventoryBatchSize,graphPresentationFidelity).review(input,budget);
        long in=0,out=0;
        ContextGuard.Report retained=ContextGuard.reviewUnavailable(input);
        JsonNode inventory=null;
        try {
            if(conditionInventory) {
                var collected=new ContextGuardInventoryCollector(mapper,caller,inventoryBatchSize).collect(input,key,model,endpoint,budget,observer,checkpoint);
                inventory=collected.inventory();in+=collected.inputTokens();out+=collected.outputTokens();
            }
            if(ContextReviewBatches.plan(ContextGuard.sourceIds(input),inventory).size()>1) {
                var batched=reviewBatches(input,candidate,inventory,budget);
                return new Outcome(batched.report(),in+batched.inputTokens(),out+batched.outputTokens());
            }
            byte[] baseRequest=request(input,candidate,inventory);
            byte[] request=mapper.writeValueAsBytes(ContextGuardQuoteReferences.request(mapper.readTree(baseRequest),input,mapper,wholeParagraphAnchor));
            observer.accept("context-review-request",mapper.readTree(request));
            var response=ContextGuardStreaming.call("context-review",caller,model,key,endpoint,request,budget,input,observer);
            var usage=response.path("usageMetadata");in+=usage.path("promptTokenCount").asLong();
            out+=usage.path("candidatesTokenCount").asLong()+usage.path("thoughtsTokenCount").asLong();
            var answer=response.path("candidates").path(0);
            observer.accept("context-review-provider-output",answer.deepCopy());
            observer.accept("context-review-finish",mapper.createObjectNode().put("finishReason",answer.path("finishReason").asText()).put("inputTokens",usage.path("promptTokenCount").asLong()).put("outputTokens",usage.path("candidatesTokenCount").asLong()+usage.path("thoughtsTokenCount").asLong()));
            if(!"STOP".equals(answer.path("finishReason").asText()))throw new ApiFailure(502,"context_review_incomplete","맥락 검토 응답이 끝까지 생성되지 않았습니다.");
            var text=new StringBuilder();for(var part:answer.path("content").path("parts"))
                if(!part.path("thought").asBoolean()&&part.has("text"))text.append(part.path("text").asText());
            var referenceOutput=mapper.readTree(text.toString());observer.accept("context-review-reference-output",referenceOutput.deepCopy());
            var restoration=ContextGuardQuoteReferences.restorePartial(referenceOutput,input,wholeParagraphAnchor);
            var root=restoration.output();
            if(inspectionEvidence)root=ContextInspectionEvidence.checked(root,input);
            if(crossSourceReview)root=ContextCrossSourceComparison.checked(root,input);
            if(questionReview)root=ContextQuestionReview.checked(root,input);
            observer.accept("context-review-output",root.deepCopy());
            if(!restoration.failures().isEmpty())observer.accept("context-review-reference-failures",mapper.valueToTree(restoration.failures()));
            retained=ContextGuard.withUnreviewed(ContextGuard.reviewed(root,input),input,restoration.affectedSources(),restoration.failures().size());
            // Checkpoint candidate receipts before an optional repair can exhaust the
            // shared budget. A failed repair must not erase an already received review.
            inventory=ContextGuardConditionReview.checked(root,inventory,input,mapper);
            var targets=new LinkedHashSet<>(ContextGuard.repairTargets(root,input));targets.addAll(restoration.affectedSources());
            var missingConditions=ContextGuard.missingConditionLinks(retained,inventory);
            for(var link:missingConditions) {
                targets.add(link.path("claimSourceId").asText());
                targets.add(link.path("qualifierSourceId").asText());
            }
            if(!targets.isEmpty()) {
                var repairPayload=repairRequest(baseRequest,root,input,targets,missingConditions);
                if(!restoration.failures().isEmpty()){
                    var repairData=(com.fasterxml.jackson.databind.node.ObjectNode)mapper.readTree(repairPayload.at("/contents/0/parts/0/text").asText());
                    repairData.set("referenceFailures",mapper.valueToTree(restoration.failures()));
                    ((com.fasterxml.jackson.databind.node.ObjectNode)repairPayload.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(repairData));
                    var system=(com.fasterxml.jackson.databind.node.ObjectNode)repairPayload.at("/systemInstruction/parts/0");
                    system.put("text",system.path("text").asText()+"\nREFERENCE REPAIR: Some earlier cards were removed because their quote references were invalid. referenceFailures records their involved source IDs, not verified relationships. Reinspect these sources against the complete original and choose valid original part indices. Absence of the removed card is not evidence of no relationship. Do not reproduce invalid coordinates or force a positive relationship.");
                }
                var payload=ContextGuardQuoteReferences.request(repairPayload,input,mapper,wholeParagraphAnchor);
                observer.accept("context-repair-request",payload.deepCopy());
                var repair=ContextGuardStreaming.call("context-repair",caller,model,key,endpoint,mapper.writeValueAsBytes(payload),budget,input,observer);
                var u=repair.path("usageMetadata");in+=u.path("promptTokenCount").asLong();out+=u.path("candidatesTokenCount").asLong()+u.path("thoughtsTokenCount").asLong();
                var answer2=repair.path("candidates").path(0);
                observer.accept("context-repair-provider-output",answer2.deepCopy());
                observer.accept("context-repair-finish",mapper.createObjectNode().put("finishReason",answer2.path("finishReason").asText()).put("inputTokens",u.path("promptTokenCount").asLong()).put("outputTokens",u.path("candidatesTokenCount").asLong()+u.path("thoughtsTokenCount").asLong()));
                if(!"STOP".equals(answer2.path("finishReason").asText()))throw new ApiFailure(502,"context_repair_incomplete","누락된 맥락 안내 생성이 끝나지 않았습니다.");
                var text2=new StringBuilder();for(var part:answer2.path("content").path("parts"))if(!part.path("thought").asBoolean()&&part.has("text"))text2.append(part.path("text").asText());
                var referencePatch=mapper.readTree(text2.toString());observer.accept("context-repair-reference-output",referencePatch.deepCopy());
                var patch=ContextGuardQuoteReferences.restore(referencePatch,input,wholeParagraphAnchor);
                if(inspectionEvidence)patch=ContextInspectionEvidence.checked(patch,input);
                if(crossSourceReview)patch=ContextCrossSourceComparison.checked(patch,input);
                if(questionReview)patch=ContextQuestionReview.checked(patch,input);
                observer.accept("context-repair-output",patch.deepCopy());
                root=ContextGuard.checkedRepair(root,patch,targets,input);
                retained=ContextGuard.reviewed(root,input);
            }
            inventory=ContextGuardConditionReview.checked(root,inventory,input,mapper);
            return new Outcome(inventory==null?retained:ContextGuard.withConditionInventory(retained,inventory),in,out);
        } catch(java.util.concurrent.CancellationException cancelled) {
            throw cancelled;
        } catch(InterruptedException failure) {
            Thread.currentThread().interrupt();throw new IllegalStateException("Context review interrupted",failure);
        } catch(Exception failure) {
            // Never show a failed/unfinished review as an empty all-clear result.
            String code=failure instanceof ReaderValidationFailure validation?validation.reason:failure instanceof ApiFailure api?api.code:"review_contract";
            org.slf4j.LoggerFactory.getLogger(ContextGuardReviewer.class).warn("Context review incomplete job={} code={} type={}",
                org.slf4j.MDC.get("analysisId"),code,failure.getClass().getSimpleName());
            var diagnostic=mapper.createObjectNode().put("type",failure.getClass().getSimpleName()).put("code",code);
            if(failure instanceof ReaderValidationFailure validation)diagnostic.put("location",validation.location);
            else if(failure instanceof IllegalArgumentException&&failure.getMessage()!=null
                &&failure.getMessage().matches("repair_[a-z_]{1,48}"))diagnostic.put("location",failure.getMessage());
            observer.accept("context-review-failure",diagnostic);
            return new Outcome(inventory==null?retained:ContextGuard.withConditionInventory(retained,inventory),in,out);
        }
    }
    /** Full-context requests, bounded output work, and a durable in-memory aggregate. */
    private Outcome reviewBatches(EvaluationInput input,ContextGuard.Report candidate,JsonNode collected,
                                  GeminiCaller.Budget budget)throws Exception {
        var baseRequest=request(input,candidate,collected);
        var batches=ContextReviewBatches.plan(ContextGuard.sourceIds(input),collected);
        JsonNode root=ContextReviewBatches.empty(mapper),inventory=collected;
        var retained=ContextGuard.reviewUnavailable(input);
        var failedSources=new LinkedHashSet<String>();long[] usage={0,0};int sequence=0;
        try {
            for(var batch:batches) {
                observer.accept("context-review-batch",mapper.createObjectNode().put("index",++sequence)
                    .put("total",batches.size()).set("scope",mapper.valueToTree(batch)));
                var scoped=ContextReviewBatches.request(mapper.readTree(baseRequest),batch,mapper);
                var payload=ContextGuardQuoteReferences.request(scoped,input,mapper,wholeParagraphAnchor);
                var references=completeBatchCall("context-review",payload,input,budget,usage);
                var restoration=ContextGuardQuoteReferences.restorePartial(references,input,wholeParagraphAnchor);
                var addition=checkReviewModifiers(restoration.output(),input);
                // Commit only after output IDs and per-call cardinality have passed.
                root=ContextReviewBatches.append(root,addition,batch,collected,mapper);
                failedSources.addAll(restoration.affectedSources());
                if(!restoration.failures().isEmpty())observer.accept("context-review-reference-failures",mapper.valueToTree(restoration.failures()));
                inventory=ContextGuardConditionReview.checked(root,collected,input,mapper);
                retained=ContextGuard.withUnreviewed(ContextGuard.reviewedBatches(root,input),input,failedSources,failedSources.size());
                observer.accept("context-review-output",root.deepCopy());
                publishReviewBatch(retained,inventory,input);
            }
            var targets=new LinkedHashSet<>(retained.coverage().unreviewedSourceIds());
            for(var link:ContextGuard.missingLinks(root,input,true)){targets.add(link.sourceId());targets.add(link.relatedSourceId());}
            var missingConditions=ContextGuard.missingConditionLinks(retained,inventory);
            for(var link:missingConditions){targets.add(link.path("claimSourceId").asText());targets.add(link.path("qualifierSourceId").asText());}
            // Repair has the same output bound. Never send every missing source back
            // in one giant response after successfully partitioning the initial review.
            for(var repairBatch:ContextReviewBatches.plan(new ArrayList<>(targets),null)) {
                var selected=new LinkedHashSet<>(repairBatch.sources());
                var missing=ContextGuard.missingConditionLinks(retained,inventory).stream().filter(link->
                    selected.contains(link.path("claimSourceId").asText())||selected.contains(link.path("qualifierSourceId").asText())).toList();
                var repair=repairRequest(baseRequest,root,input,selected,missing);
                ((com.fasterxml.jackson.databind.node.ObjectNode)repair.path("generationConfig")).put("maxOutputTokens",24576);
                var payload=ContextGuardQuoteReferences.request(repair,input,mapper,wholeParagraphAnchor);
                var references=completeBatchCall("context-repair",payload,input,budget,usage);
                var patch=checkReviewModifiers(ContextGuardQuoteReferences.restore(references,input,wholeParagraphAnchor),input);
                root=ContextGuard.checkedRepair(root,patch,selected,input);
                failedSources.removeAll(selected);
                inventory=ContextGuardConditionReview.checked(root,collected,input,mapper);
                retained=ContextGuard.withUnreviewed(ContextGuard.reviewedBatches(root,input),input,failedSources,failedSources.size());
                observer.accept("context-repair-output",patch.deepCopy());
                publishReviewBatch(retained,inventory,input);
            }
        } catch(java.util.concurrent.CancellationException cancelled) {
            throw cancelled;
        } catch(InterruptedException interrupted) {
            Thread.currentThread().interrupt();throw interrupted;
        } catch(Exception failure) {
            String code=failure instanceof ReaderValidationFailure validation?validation.reason:failure instanceof ApiFailure api?api.code:"review_batch_contract";
            var diagnostic=mapper.createObjectNode().put("type",failure.getClass().getSimpleName()).put("code",code).put("batch",sequence);
            if(failure instanceof ReaderValidationFailure validation)diagnostic.put("location",validation.location);
            else if(failure instanceof IllegalArgumentException&&failure.getMessage()!=null
                &&failure.getMessage().matches("(?:review_batch|repair)_[a-zA-Z_]{1,80}"))diagnostic.put("location",failure.getMessage());
            observer.accept("context-review-failure",diagnostic);
            org.slf4j.LoggerFactory.getLogger(ContextGuardReviewer.class).warn("Context batch incomplete job={} batch={} code={}",
                org.slf4j.MDC.get("analysisId"),sequence,code);
        }
        return new Outcome(inventory==null?retained:ContextGuard.withConditionInventory(retained,inventory),usage[0],usage[1]);
    }
    private void publishReviewBatch(ContextGuard.Report report,JsonNode inventory,EvaluationInput input) {
        var publicReport=inventory==null?report:ContextGuard.withConditionInventory(report,inventory);
        observer.accept("context-review-batch-report",mapper.valueToTree(publicReport));
        // Same checked-snapshot channel as the final context result. The service
        // validates job/source identity and keeps the body preview intact.
        if(input.updates()!=null)input.updates().contextReady(publicReport);
    }
    private JsonNode checkReviewModifiers(JsonNode output,EvaluationInput input) {
        if(inspectionEvidence)output=ContextInspectionEvidence.checked(output,input);
        if(crossSourceReview)output=ContextCrossSourceComparison.checked(output,input);
        if(questionReview)output=ContextQuestionReview.checked(output,input);
        return output;
    }
    private JsonNode completeBatchCall(String stage,JsonNode payload,EvaluationInput input,GeminiCaller.Budget budget,long[] totals)throws Exception {
        observer.accept(stage+"-request",payload.deepCopy());
        var response=ContextGuardStreaming.call(stage,caller,model,key,endpoint,mapper.writeValueAsBytes(payload),budget,input,observer);
        var usage=response.path("usageMetadata");long in=usage.path("promptTokenCount").asLong();
        long out=usage.path("candidatesTokenCount").asLong()+usage.path("thoughtsTokenCount").asLong();
        totals[0]+=in;totals[1]+=out;
        var answer=response.path("candidates").path(0);observer.accept(stage+"-provider-output",answer.deepCopy());
        observer.accept(stage+"-finish",mapper.createObjectNode().put("finishReason",answer.path("finishReason").asText()).put("inputTokens",in).put("outputTokens",out));
        if(!"STOP".equals(answer.path("finishReason").asText()))throw new ApiFailure(502,"context_review_incomplete","맥락 검토 응답이 끝까지 생성되지 않았습니다.");
        var text=new StringBuilder();for(var part:answer.path("content").path("parts"))
            if(!part.path("thought").asBoolean()&&part.has("text"))text.append(part.path("text").asText());
        var result=mapper.readTree(text.toString());observer.accept(stage+"-reference-output",result.deepCopy());return result;
    }

}
