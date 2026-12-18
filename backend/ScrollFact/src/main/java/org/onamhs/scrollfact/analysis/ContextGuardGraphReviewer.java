package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.net.URI;
import java.util.*;
import java.util.function.BiConsumer;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Collection -> proposed connections -> output-scoped review, using one caller and work budget. */
final class ContextGuardGraphReviewer {
    private static final int ANCHORS_PER_CALL=3, MAX_CARDS=24;
    private final String key,model;
    private final URI endpoint;
    private final ObjectMapper mapper;
    private final GeminiCaller caller;
    private final BiConsumer<String,JsonNode> observer;
    private final int inventoryBatchSize;
    private final boolean presentationFidelity;
    private static final class Usage {long input,output;}

    ContextGuardGraphReviewer(String key,String model,URI endpoint,ObjectMapper mapper,GeminiCaller caller,
                             BiConsumer<String,JsonNode> observer,int inventoryBatchSize,boolean presentationFidelity) {
        this.key=key;this.model=model;this.endpoint=endpoint;this.caller=caller;this.observer=observer;
        this.inventoryBatchSize=inventoryBatchSize;this.presentationFidelity=presentationFidelity;
        this.mapper=mapper.copy().enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    ContextGuardReviewer.Outcome review(EvaluationInput input,GeminiCaller.Budget budget) {
        var usage=new Usage();
        JsonNode inventory=null,graph=null,merged=null;
        ObjectNode failure=null;
        String stage="context-inventory",stopReason=null;
        try {
            var collected=new ContextGuardInventoryCollector(mapper,caller,inventoryBatchSize)
                .collect(input,key,model,endpoint,budget,observer);
            inventory=collected.inventory();usage.input+=collected.inputTokens();usage.output+=collected.outputTokens();
            // An unavailable collection is not an empty, verified graph. A partial collection
            // can still supply independently valid candidates; its missing sources remain pending.
            if(inventory.path("candidates").isEmpty()) {
                stopReason=collected.failureCode()==null?"no_collected_candidates":collected.failureCode();
            } else {
                var data=ContextGuardConditionReview.data(inventory,mapper);
                data.put("presentationFidelity",presentationFidelity);
                stage="context-graph";
                var raw=call(stage,ContextGuardConnectionGraph.request(data,input,mapper),input,budget,usage);
                data.set("connectionGraphOutput",raw);
                var state=ContextGuardAnchorReview.bind(data,input,mapper);
                graph=state.graph();
                observer.accept("context-graph-checked",graph.deepCopy());
                var all=ContextGuardAnchorReview.anchors(graph,input);
                var batchCases=new ArrayList<JsonNode>();var outputs=new ArrayList<JsonNode>();
                int published=0;
                for(int offset=0;offset<all.size();) {
                    // Do not generate then silently cut cards. Restrict this call's OUTPUT
                    // scope to remaining display capacity; every original stays in its INPUT.
                    int capacity=MAX_CARDS-published;
                    if(capacity==0){stopReason="card_capacity";break;}
                    int end=Math.min(all.size(),offset+Math.min(ANCHORS_PER_CALL,capacity));
                    var batch=(ObjectNode)data.deepCopy();
                    batch.set("selectedAnchorSourceIds",mapper.valueToTree(all.subList(offset,end)));
                    batchCases.add(batch);outputs.add(NullNode.instance);
                    stage="context-anchor";
                    try {
                        var output=call(stage,ContextGuardAnchorReview.request(batch,input,mapper,state),input,budget,usage);
                        outputs.set(outputs.size()-1,output);
                        var checked=ContextGuardAnchorReview.result(batch,output,input,mapper,state);
                        published+=checked.path("cards").size();
                        observer.accept("context-anchor-checked",checked.deepCopy());
                        // Publish a cumulative snapshot only after every emitted row in
                        // this completed response has passed its own source/scope checks.
                        // Pending/unexecuted proposals are retained by merge and report.
                        merged=ContextGuardAnchorReview.merge(data,batchCases,outputs,input,mapper,state);
                        if(input.updates()!=null)input.updates().contextReady(report(input,inventory,graph,merged,null,null));
                    } catch(java.util.concurrent.CancellationException cancelled) {
                        throw cancelled;
                    } catch(InterruptedException interrupted) {
                        throw interrupted;
                    } catch(Exception error) {
                        failure=diagnostic(stage,error);observer.accept("context-graph-review-failure",failure.deepCopy());
                        stopReason=failure.path("code").asText();
                        // The failed batch and later batches remain pending. Earlier valid
                        // cards/receipts survive; a failed call never expands another scope.
                        break;
                    }
                    offset=end;
                }
                // Each raw output is checked against its own scope before the merge. Never
                // validate a concatenated row list under a wider, combined authorization.
                merged=ContextGuardAnchorReview.merge(data,batchCases,outputs,input,mapper,state);
                if(all.isEmpty())stopReason="no_proposed_anchors";
            }
        } catch(java.util.concurrent.CancellationException cancelled) {
            throw cancelled;
        } catch(InterruptedException interrupted) {
            Thread.currentThread().interrupt();throw new IllegalStateException("Context graph review interrupted",interrupted);
        } catch(Exception error) {
            if(Thread.currentThread().isInterrupted())throw new IllegalStateException("Context graph review interrupted",error);
            failure=diagnostic(stage,error);stopReason=failure.path("code").asText();
            observer.accept("context-graph-review-failure",failure.deepCopy());
        }
        var report=report(input,inventory,graph,merged,failure,stopReason);
        if(input.updates()!=null)input.updates().contextReady(report);
        observer.accept("context-graph-review-output",mapper.valueToTree(report));
        return new ContextGuardReviewer.Outcome(report,usage.input,usage.output);
    }

    private JsonNode call(String stage,JsonNode request,EvaluationInput input,GeminiCaller.Budget budget,Usage usage)throws Exception {
        // Byte serialization precedes observer notification, so diagnostic consumers cannot
        // mutate the model's request. The shared caller enforces retry/call/time limits.
        byte[] bytes=mapper.writeValueAsBytes(request);
        observer.accept(stage+"-request",request.deepCopy());
        var response=ContextGuardStreaming.call(stage,caller,model,key,endpoint,bytes,budget,input,observer);
        var tokens=response.path("usageMetadata");
        long in=tokens.path("promptTokenCount").asLong();
        long out=tokens.path("candidatesTokenCount").asLong()+tokens.path("thoughtsTokenCount").asLong();
        usage.input+=in;usage.output+=out;
        var answer=response.path("candidates").path(0);
        observer.accept(stage+"-finish",mapper.createObjectNode().put("finishReason",answer.path("finishReason").asText())
            .put("inputTokens",in).put("outputTokens",out));
        if(!"STOP".equals(answer.path("finishReason").asText()))
            throw new ApiFailure(502,"context_graph_incomplete","맥락 연결 검토 응답이 끝까지 생성되지 않았습니다.");
        var text=new StringBuilder();
        for(var part:answer.path("content").path("parts"))
            if(!part.path("thought").asBoolean()&&part.path("text").isTextual())text.append(part.path("text").asText());
        var output=mapper.readTree(text.toString());
        if(output==null)throw new ReaderValidationFailure("CONTEXT_GRAPH_REVIEW","empty_answer");
        observer.accept(stage+"-output",output.deepCopy());
        return output;
    }

    private ObjectNode diagnostic(String stage,Exception failure) {
        String code=failure instanceof ReaderValidationFailure validation?validation.reason:
            failure instanceof ApiFailure api?api.code:"graph_review_contract";
        var data=mapper.createObjectNode().put("stage",stage).put("type",failure.getClass().getSimpleName()).put("code",code);
        if(failure instanceof ReaderValidationFailure validation)data.put("location",validation.location);
        org.slf4j.LoggerFactory.getLogger(ContextGuardGraphReviewer.class).warn(
            "Context graph review incomplete job={} stage={} code={} type={}",org.slf4j.MDC.get("analysisId"),stage,code,failure.getClass().getSimpleName());
        return data;
    }

    private ContextGuard.Report report(EvaluationInput input,JsonNode inventory,JsonNode graph,JsonNode merged,JsonNode failure,String stopReason) {
        var retained=ContextGuard.reviewUnavailable(input);
        var detail=inventory==null?mapper.createObjectNode():(ObjectNode)inventory.deepCopy();
        if(graph!=null)detail.set("graphDiscovery",graph.deepCopy());
        if(merged!=null) {
            if(merged.path("cards").size()>MAX_CARDS)throw new IllegalStateException("Graph review exceeded reserved card capacity");
            var checked=ContextGuard.read(merged.path("cards"),input);
            retained=new ContextGuard.Report("partial",checked.cards(),merged.path("rejected").asInt()+checked.rejected(),retained.coverage());
            for(String field:List.of("graphProposalReceipts","graphUnreviewedLinks","graphRejectedReferences","anchorReviewFailures","graphScope"))
                detail.set(field,merged.path(field).deepCopy());
        } else {
            detail.putObject("graphScope").put("fullSourceCoverageVerified",false)
                .put("outsideGraphRelationsReviewed",false).put("semanticAccuracyVerified",false);
        }
        if(failure!=null)detail.set("graphReviewFailure",failure.deepCopy());
        if(stopReason!=null)detail.put("graphReviewStopReason",stopReason);
        // The public status/coverage contract stays unchanged. Anchor receipts validate
        // proposed pairs, not all possible relations in any source or the whole document.
        // In particular, discovery's no_target_proposed never becomes a verified negative.
        return ContextGuard.withConditionInventory(retained,detail);
    }
}
