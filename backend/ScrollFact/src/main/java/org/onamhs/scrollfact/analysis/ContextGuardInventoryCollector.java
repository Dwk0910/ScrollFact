package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.util.*;
import java.util.function.BiConsumer;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Collects source qualifications without treating collection as verified applicability. */
final class ContextGuardInventoryCollector {
    static final int DEFAULT_MAX_INSPECTIONS_PER_CALL=32;
    record Outcome(JsonNode inventory, long inputTokens, long outputTokens, String failureCode) {}
    private record Batch(Outcome outcome, boolean terminal) {}
    private final int maxInspectionsPerCall;
    private final ObjectMapper mapper;
    private final GeminiCaller caller;
    ContextGuardInventoryCollector(ObjectMapper mapper, GeminiCaller caller) {
        this(mapper,caller,DEFAULT_MAX_INSPECTIONS_PER_CALL);
    }
    ContextGuardInventoryCollector(ObjectMapper mapper,GeminiCaller caller,int maxInspectionsPerCall) {
        if(maxInspectionsPerCall<1)throw new IllegalArgumentException("Batch size must be positive");
        this.mapper=mapper.copy().enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.caller=caller;this.maxInspectionsPerCall=maxInspectionsPerCall;
    }
    Outcome collect(EvaluationInput input, String key, String model, URI endpoint,
                    GeminiCaller.Budget budget, BiConsumer<String,JsonNode> observer) {
        return collect(input,key,model,endpoint,budget,observer,null);
    }
    Outcome collect(EvaluationInput input,String key,String model,URI endpoint,
                    GeminiCaller.Budget budget,BiConsumer<String,JsonNode> observer,JsonNode checkpoint) {
        var allIds=ContextGuardQuoteReferences.sources(input).keySet();
        var retained=new LinkedHashMap<String,JsonNode>();
        var signalReviews=mapper.createArrayNode();boolean hasSignalReviews=false;
        var checkpointPending=new HashSet<String>();
        if(checkpoint!=null) {
            var checked=ContextInventoryCheckpoint.checked(checkpoint,input,mapper);
            for(var row:checked.path("inspections"))retained.put(row.path("sourceId").asText(),row.deepCopy());
            checked.path("unreviewedSourceIds").forEach(id->checkpointPending.add(id.asText()));
            hasSignalReviews=checked.has("signalReviews");
            if(hasSignalReviews)signalReviews=ContextGuardSourceSignals.mergeReviews(signalReviews,checked.path("signalReviews"),mapper);
        }
        var ids=new ArrayList<String>();
        // A syntactically valid none/found receipt can still omit an explicit source
        // signal. Only an explicit resume reopens that source; this adds no retry loop.
        for(var id:allIds)if(!retained.containsKey(id)||checkpointPending.contains(id)
            ||retained.get(id).path("status").asText().equals("uncertain"))ids.add(id);
        var inspections=mapper.createArrayNode();var issues=mapper.createArrayNode();
        long in=0,out=0;
        String failure=null;
        for(int offset=0;offset<ids.size();offset+=maxInspectionsPerCall) {
            var selected=new LinkedHashSet<>(ids.subList(offset,Math.min(ids.size(),offset+maxInspectionsPerCall)));
            var collected=collectBatch(input,selected,key,model,endpoint,budget,observer);
            var batch=collected.outcome();
            in+=batch.inputTokens();out+=batch.outputTokens();
            for(var row:batch.inventory().path("inspections")) {
                String sourceId=row.path("sourceId").asText();
                retained.put(sourceId,retainCollectedItems(retained.get(sourceId),row));
            }
            if(hasSignalReviews||batch.inventory().has("signalReviews")) {
                hasSignalReviews=true;
                signalReviews=ContextGuardSourceSignals.mergeReviewedBatch(signalReviews,batch.inventory(),input,mapper);
            }
            for(var issue:batch.inventory().path("collectionIssues"))issues.add(issue.deepCopy());
            for(var suspect:batch.inventory().path("possibleMisattributedSourceIds")) {
                String id=suspect.asText();
                if(retained.containsKey(id)&&retained.get(id).path("status").asText().equals("none"))
                    retained.put(id,ContextInventoryIsolation.uncertain(id,mapper));
            }
            // Complete, parsed responses have already isolated invalid source receipts.
            // Keep those sources pending, but do not abandon unrelated later batches.
            // Transport, budget, truncation and malformed envelopes still stop this run.
            if(batch.failureCode()!=null)failure=batch.failureCode();
            if(collected.terminal())break;
        }
        for(var id:allIds)if(retained.containsKey(id))inspections.add(retained.get(id));
        var combinedRaw=mapper.createObjectNode();combinedRaw.set("inspections",inspections);
        if(hasSignalReviews)combinedRaw.set("signalReviews",signalReviews);
        var combined=ContextGuardConditionInventory.validate(combinedRaw,input,mapper);
        if(failure!=null)((com.fasterxml.jackson.databind.node.ObjectNode)combined)
            .put("status",inspections.isEmpty()?"inventory_unavailable":"inventory_partial")
            .put("failureCode",failure);
        if(!issues.isEmpty())((com.fasterxml.jackson.databind.node.ObjectNode)combined).set("collectionIssues",issues);
        ((com.fasterxml.jackson.databind.node.ObjectNode)combined).put("inputFingerprint",ContextInventoryCheckpoint.fingerprint(input,mapper));
        observer.accept("context-inventory-output",combined.deepCopy());
        return new Outcome(combined,in,out,failure);
    }
    /**
     * Reopening a source for an omitted literal marker is additive collection, not
     * permission to withdraw its earlier exact quotations. Keep their order so the
     * source-local candidate IDs remain stable. Both receipts were independently
     * validated before reaching this method; repeated quotes keep their old metadata.
     * A none/uncertain/invalid retry cannot erase prior items. Its latest raw review
     * remains separately available so accumulated items cannot mask current uncertainty.
     */
    private JsonNode retainCollectedItems(JsonNode previous,JsonNode current) {
        if(previous==null||!"found".equals(previous.path("status").asText()))return current.deepCopy();
        var merged=(com.fasterxml.jackson.databind.node.ObjectNode)previous.deepCopy();
        var latest=current.has("latestInspection")?current.path("latestInspection"):current;
        var receipt=mapper.createObjectNode();
        for(String field:List.of("sourceId","status","reason","items"))receipt.set(field,latest.path(field).deepCopy());
        merged.set("latestInspection",receipt);
        if(!"found".equals(current.path("status").asText()))return merged;
        var items=(com.fasterxml.jackson.databind.node.ArrayNode)merged.path("items");
        var quotes=new HashSet<String>();items.forEach(item->quotes.add(item.path("quote").asText()));
        for(var item:current.path("items"))if(quotes.add(item.path("quote").asText()))items.add(item.deepCopy());
        // Inventory items have no maxItems contract. Each retained/new quote has
        // already passed the same 1200-character, source, kind and uniqueness checks.
        return merged;
    }
    private Batch collectBatch(EvaluationInput input,Set<String> selected,String key,String model,URI endpoint,
                    GeminiCaller.Budget budget,BiConsumer<String,JsonNode> observer) {
        long in=0,out=0;
        try {
            byte[] payload=mapper.writeValueAsBytes(ContextInventoryTransport.request(ContextGuardConditionInventory.request(input,selected,mapper),mapper));
            observer.accept("context-inventory-request",mapper.readTree(payload));
            var response=ContextGuardStreaming.call("context-inventory",caller,model,key,endpoint,payload,budget,input,observer);
            var usage=response.path("usageMetadata");
            in=usage.path("promptTokenCount").asLong();
            out=usage.path("candidatesTokenCount").asLong()+usage.path("thoughtsTokenCount").asLong();
            var answer=response.path("candidates").path(0);
            observer.accept("context-inventory-provider-output",answer.deepCopy());
            observer.accept("context-inventory-finish",mapper.createObjectNode()
                .put("finishReason",answer.path("finishReason").asText())
                .put("inputTokens",in).put("outputTokens",out));
            if(!"STOP".equals(answer.path("finishReason").asText()))
                throw new ApiFailure(502,"context_inventory_incomplete","조건 수집 응답이 끝까지 생성되지 않았습니다.");
            var text=new StringBuilder();
            for(var part:answer.path("content").path("parts"))
                if(!part.path("thought").asBoolean()&&part.has("text"))text.append(part.path("text").asText());
            var inventory=ContextInventoryIsolation.checked(ContextInventoryTransport.restore(mapper.readTree(text.toString()),ContextGuardQuoteReferences.sources(input),mapper),input,selected,mapper);
            observer.accept("context-inventory-batch-output",inventory.deepCopy());
            String failure=inventory.path("failureCode").isTextual()?inventory.path("failureCode").asText():null;
            if(failure!=null) {
                var first=inventory.path("collectionIssues").path(0);
                var diagnostic=mapper.createObjectNode().put("type","ReaderValidationFailure").put("code",failure)
                    .put("sourceId",first.path("sourceId").asText()).put("location",first.path("location").asText())
                    .put("reason",first.path("reason").asText());
                diagnostic.set("issues",inventory.path("collectionIssues").deepCopy());
                observer.accept("context-inventory-failure",diagnostic);
                org.slf4j.LoggerFactory.getLogger(ContextGuardInventoryCollector.class).warn(
                    "Context inventory partial job={} code={} sourceId={} location={} rejectedReceipts={}",
                    org.slf4j.MDC.get("analysisId"),failure,first.path("sourceId").asText(),first.path("location").asText(),
                    inventory.path("collectionIssues").size());
            }
            return new Batch(new Outcome(inventory,in,out,failure),false);
        } catch(InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Context inventory interrupted",failure);
        } catch(Exception failure) {
            String code=failure instanceof ReaderValidationFailure validation?validation.reason:
                failure instanceof ApiFailure api?api.code:"inventory_contract";
            var diagnostic=mapper.createObjectNode().put("type",failure.getClass().getSimpleName()).put("code",code);
            if(failure instanceof ReaderValidationFailure validation)diagnostic.put("location",validation.location);
            observer.accept("context-inventory-failure",diagnostic);
            var pending=mapper.valueToTree(Map.of("status","inventory_unavailable",
                "inspections",List.of(),"candidates",List.of(),
                "unreviewedSourceIds",selected,"unlinkedCandidateIds",List.of()));
            return new Batch(new Outcome(pending,in,out,code),true);
        }
    }
}
