package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Literal source markers are review prompts, never conditions, links, or semantic judgments. */
final class ContextGuardSourceSignals {
    static final String RULE_VERSION="literal-markers-v1";
    static final String PROVENANCE="source_literal_signal";
    private static final String REJECTION_PROVENANCE="server_unidentified_review_scope_v1";
    static final String REQUEST_HINT="""
SOURCE SIGNALS: sourceSignals locate literal markers in the requested original sources. They are
reading prompts, not condition judgments or evidence that a warning is needed. Inspect their meaning
in the full original context. A mathematical symbol or an explanation of terminology must not become
a condition merely because its marker matched. Collect actual qualifications in inspections.items.
For a signal not represented by such a candidate, return an explicit signalReviews receipt. Use
no_qualification only when this marker has a non-qualifying role in its original context; explain
that role in Korean. Use uncertain when you cannot establish it. A source-level none is not this
review. signalId and sourceId must match the supplied signal. quote must be the whole source when
it is at most 1200 UTF-16 characters; otherwise use an exact, unique span of at most 1200 characters
containing the entire marker AND its context, not just the marker. Keep uncertain when the context
cannot be quoted faithfully. Do not create cards or links. These receipts record your judgment,
not a semantic guarantee. Return an empty signalReviews array when all signals are represented by
collected candidates. Never fabricate a receipt merely to make the review appear complete.
""";
    // ASCII word boundaries prevent matching inside English words/identifiers; Unicode whitespace
    // is matched in place, without normalizing the source or changing its UTF-16 offsets.
    private static final Pattern MARKERS=Pattern.compile(
        "±|(?<![A-Za-z0-9_])plus\\s+or\\s+minus(?![A-Za-z0-9_])|오차\\s*범위",
        Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE|Pattern.UNICODE_CHARACTER_CLASS);
    record Signal(String id,String sourceId,String quote,int start,int end,String ruleVersion,
                  String provenance,boolean semanticValidated) {}

    static Object reviewSchema() {
        var string=Map.of("type","string");
        return Map.of("type","array","items",ContextGuard.object("signalId",string,"sourceId",string,
            "quote",string,"disposition",Map.of("type","string","enum",List.of("no_qualification","uncertain")),"reason",string));
    }

    /** Only model-authored fields cross this boundary; derived sidecars are always re-derived. */
    static ObjectNode envelope(JsonNode inventory,ObjectMapper mapper) {
        var raw=mapper.createObjectNode();raw.set("inspections",inventory.path("inspections").deepCopy());
        copyReviews(inventory,raw);return raw;
    }
    static void copyReviews(JsonNode from,ObjectNode to) {
        if(from.has("signalReviews"))to.set("signalReviews",from.path("signalReviews").deepCopy());
    }
    /** New receipts replace older receipts of the same ID as a group, preserving duplicates. */
    static ArrayNode mergeReviews(JsonNode previous,JsonNode incoming,ObjectMapper mapper) {
        var result=mapper.createArrayNode();var replacements=new HashSet<String>();
        for(var row:incoming)if(row.path("signalId").isTextual())replacements.add(row.path("signalId").asText());
        for(var row:previous)if(!replacements.contains(row.path("signalId").asText()))result.add(row.deepCopy());
        if(incoming.isArray())incoming.forEach(row->result.add(row.deepCopy()));
        else if(!incoming.isMissingNode())result.add(incoming.deepCopy()); // Keep malformed receipts diagnosable.
        return result;
    }
    /** A newly validated candidate can finish an older unresolved review, never vice versa. */
    static ArrayNode mergeReviewedBatch(JsonNode previous,JsonNode batch,EvaluationInput input,ObjectMapper mapper) {
        return mergeReviewedBatch(previous,batch,input,ContextGuardSourceScope.body(input),mapper);
    }
    static ArrayNode mergeReviewedBatch(JsonNode previous,JsonNode batch,EvaluationInput input,ContextGuardSourceScope scope,ObjectMapper mapper) {
        scope.requireInput(input);
        var represented=new HashSet<String>();
        for(var signal:batch.path("sourceSignals"))if("represented_by_candidate".equals(signal.path("status").asText()))
            represented.add(signal.path("id").asText());
        var sources=scope.texts();
        var old=checkedReviews(previous,scan(input,sources.keySet(),scope),sources,mapper);
        var kept=mapper.createArrayNode();
        for(var row:previous) {
            String id=row.path("signalId").asText();var accepted=old.valid().get(id);
            boolean explicitNoQualification=accepted!=null&&"no_qualification".equals(accepted.path("disposition").asText());
            if(!represented.contains(id)||explicitNoQualification)kept.add(row.deepCopy());
        }
        return mergeReviews(kept,batch.path("signalReviews"),mapper);
    }

    static List<Signal> scan(EvaluationInput input,Set<String> selected) {
        return scan(input,selected,ContextGuardSourceScope.body(input));
    }
    static List<Signal> scan(EvaluationInput input,Set<String> selected,ContextGuardSourceScope scope) {
        scope.requireInput(input);
        var sources=scope.texts();
        if(!sources.keySet().containsAll(selected))throw ContextGuardConditionInventory.invalid("signal_requested_sources");
        var signals=new ArrayList<Signal>();
        // Original source order, rather than caller-set iteration order, keeps batch receipts stable.
        sources.forEach((id,text)->{
            if(!selected.contains(id))return;
            var marker=MARKERS.matcher(text);
            while(marker.find())signals.add(new Signal(id+":"+RULE_VERSION+":"+marker.start()+"-"+marker.end(),
                id,text.substring(marker.start(),marker.end()),marker.start(),marker.end(),RULE_VERSION,PROVENANCE,false));
        });
        return List.copyOf(signals);
    }

    /** Call only after the normal inventory contract has validated the model's inspections. */
    static JsonNode reconcile(JsonNode inventory,EvaluationInput input,Set<String> selected,ObjectMapper mapper) {
        return reconcile(inventory,input,selected,ContextGuardSourceScope.body(input),mapper);
    }
    static JsonNode reconcile(JsonNode inventory,EvaluationInput input,Set<String> selected,ContextGuardSourceScope scope,ObjectMapper mapper) {
        scope.requireInput(input);
        var signals=scan(input,selected,scope);
        if(signals.isEmpty()&&!inventory.has("signalReviews")&&!scope.isConversation())return inventory;
        var sources=scope.texts();
        ObjectNode result=inventory.deepCopy();
        if(scope.isConversation())scope.annotateReport(result,mapper);
        if(signals.isEmpty()&&!inventory.has("signalReviews"))return result;
        // A receipt rejected by one requested batch must not become valid when batches
        // are later combined into a larger source scope. Preserve its fields and rejection.
        if(result.path("signalReviews").isArray()) {
            var selectedIds=new HashSet<String>();signals.forEach(signal->selectedIds.add(signal.id()));
            var allIds=new HashSet<String>();scan(input,sources.keySet(),scope).forEach(signal->allIds.add(signal.id()));
            for(var row:result.path("signalReviews"))if(row.isObject()&&allIds.contains(row.path("signalId").asText())
                &&!selectedIds.contains(row.path("signalId").asText()))
                ((ObjectNode)row).put("rejectedAtCollectionScope","unrequested_signal");
        }
        if(result.has("signalReviews"))result.set("signalReviews",
            pinUnidentifiedReviews(result.path("signalReviews"),signals,sources,input,scope,mapper));
        var reviews=checkedReviews(result.path("signalReviews"),signals,sources,mapper);
        result.remove("signalReviewIssues");
        if(!reviews.issues().isEmpty())result.set("signalReviewIssues",reviews.issues());
        var receipts=result.putArray("sourceSignals");
        var unreviewedSignals=result.putArray("unreviewedSignalIds");
        var signalSources=new LinkedHashSet<String>();
        var pendingSources=new LinkedHashSet<String>();
        inventory.path("unreviewedSourceIds").forEach(id->pendingSources.add(id.asText()));
        for(var signal:signals) {
            var represented=new LinkedHashSet<String>();
            String original=sources.get(signal.sourceId());
            for(var candidate:inventory.path("candidates")) {
                if(!signal.sourceId().equals(candidate.path("sourceId").asText()))continue;
                String quote=candidate.path("quote").asText();
                if(quote.isEmpty())continue;
                int start=original.indexOf(quote);
                // An exact repeated quote does not identify which occurrence the model collected.
                if(start<0||original.indexOf(quote,start+1)>=0)continue;
                if(start<=signal.start()&&start+quote.length()>=signal.end())represented.add(candidate.path("id").asText());
            }
            ObjectNode receipt=mapper.valueToTree(signal);
            var review=reviews.valid().get(signal.id());
            String status=reviews.invalid().contains(signal.id())?"unreviewed":review!=null
                ?("no_qualification".equals(review.path("disposition").asText())?"reviewed_no_qualification":"unreviewed")
                :represented.isEmpty()?"unreviewed":"represented_by_candidate";
            receipt.put("status",status);
            receipt.set("representedCandidateIds",mapper.valueToTree(represented));
            if(review!=null) {
                var publicReview=(ObjectNode)review.deepCopy();
                publicReview.put("provenance","model_signal_review").put("semanticValidated",false);
                receipt.set("review",publicReview);
            }
            receipts.add(receipt);
            if("unreviewed".equals(status)) {
                unreviewedSignals.add(signal.id());
                signalSources.add(signal.sourceId());
                pendingSources.add(signal.sourceId());
            }
        }
        result.set("unreviewedSignalSourceIds",mapper.valueToTree(signalSources));
        result.set("unreviewedSourceIds",mapper.valueToTree(pendingSources));
        return result;
    }

    /** Pin rejection effects to this request, not to an unidentified record's guessed source. */
    private static ArrayNode pinUnidentifiedReviews(JsonNode raw,List<Signal> signals,Map<String,String> sources,
                                                    EvaluationInput input,ContextGuardSourceScope scope,ObjectMapper mapper) {
        var known=new HashSet<String>();scan(input,sources.keySet(),scope).forEach(signal->known.add(signal.id()));
        var identified=mapper.createArrayNode();var unidentified=new ArrayList<Map.Entry<String,JsonNode>>();
        if(raw.isArray()) {
            for(int index=0;index<raw.size();index++) {
                var row=raw.get(index);
                if(isScopedRejection(row)||known.contains(row.path("signalId").asText()))identified.add(row.deepCopy());
                else unidentified.add(Map.entry("/signalReviews/"+index,row));
            }
        } else unidentified.add(Map.entry("/signalReviews",raw));
        var accepted=checkedReviews(identified,signals,sources,mapper).valid();
        for(var bad:unidentified) {
            boolean affected=false;
            for(var signal:signals)if(!accepted.containsKey(signal.id())) {
                identified.add(rejection(signal.id(),signal.sourceId(),bad.getKey(),bad.getValue(),mapper));affected=true;
            }
            // Keep diagnostics even if every scoped signal has its own valid review, or
            // there are no signals. An empty ID records no affected signal, never a new one.
            if(!affected)identified.add(rejection("","",bad.getKey(),bad.getValue(),mapper));
        }
        return identified;
    }
    private static ObjectNode rejection(String id,String sourceId,String location,JsonNode original,ObjectMapper mapper) {
        var wrapper=mapper.createObjectNode().put("signalId",id).put("sourceId",sourceId);
        var rejected=wrapper.putObject("rejectedReceipt");
        rejected.put("provenance",REJECTION_PROVENANCE).put("reason","unidentified_receipt").put("location",location);
        rejected.set("original",original.deepCopy());
        return wrapper;
    }
    private static boolean isScopedRejection(JsonNode row) {
        return row.isObject()&&row.size()==3&&row.path("signalId").isTextual()&&row.path("sourceId").isTextual()
            &&row.path("rejectedReceipt").isObject()&&REJECTION_PROVENANCE.equals(row.at("/rejectedReceipt/provenance").asText())
            &&row.path("rejectedReceipt").has("original");
    }

    private record Reviews(Map<String,JsonNode> valid,Set<String> invalid,ArrayNode issues) {}
    private static Reviews checkedReviews(JsonNode raw,List<Signal> signals,Map<String,String> sources,ObjectMapper mapper) {
        var known=new LinkedHashMap<String,Signal>();signals.forEach(signal->known.put(signal.id(),signal));
        var valid=new LinkedHashMap<String,JsonNode>();var invalid=new LinkedHashSet<String>();var issues=mapper.createArrayNode();
        if(raw.isMissingNode())return new Reviews(valid,invalid,issues);
        if(!raw.isArray()) {
            issue(issues,"","","/signalReviews","reviews_shape");invalid.addAll(known.keySet());
            return new Reviews(valid,invalid,issues);
        }
        var counts=new HashMap<String,Integer>();
        for(var row:raw)if(row.path("signalId").isTextual())counts.merge(row.path("signalId").asText(),1,Integer::sum);
        for(int index=0;index<raw.size();index++) {
            var row=raw.get(index);String id=row.path("signalId").asText(),sourceId=row.path("sourceId").asText();
            String path="/signalReviews/"+index;var signal=known.get(id);
            if(signal==null) {
                issue(issues,id,sourceId,path+"/signalId",isScopedRejection(row)?"unidentified_receipt":"unknown_or_missing_signal");continue;
            }
            String failure=null;
            var fields=new HashSet<String>();row.fieldNames().forEachRemaining(fields::add);
            if(isScopedRejection(row))failure="unidentified_receipt";
            else if(counts.getOrDefault(id,0)>1)failure="duplicate_signal";
            else if(!row.isObject()||!fields.equals(Set.of("signalId","sourceId","quote","disposition","reason")))failure="review_fields";
            else if(!row.path("sourceId").isTextual()||!signal.sourceId().equals(sourceId))failure="review_source";
            else if(!ContextGuardConditionInventory.nonblank(row,"reason"))failure="review_reason";
            else if(!row.path("disposition").isTextual()||!Set.of("no_qualification","uncertain").contains(row.path("disposition").asText()))failure="review_disposition";
            else {
                String quote=row.path("quote").asText(),original=sources.get(signal.sourceId());
                int start=quote.isEmpty()?-1:original.indexOf(quote);
                if(!row.path("quote").isTextual()||quote.isBlank()||quote.length()>1200||start<0
                    ||original.indexOf(quote,start+1)>=0||start>signal.start()||start+quote.length()<signal.end()
                    ||(original.length()<=1200&&!original.equals(quote))
                    ||(original.length()>1200&&!hasContextOutsideMarker(quote,signal.start()-start,signal.end()-start)))failure="review_quote_context";
            }
            if(failure!=null) {invalid.add(id);issue(issues,id,sourceId,path,failure);}
            else valid.put(id,row.deepCopy());
        }
        return new Reviews(valid,invalid,issues);
    }
    private static boolean hasContextOutsideMarker(String quote,int start,int end) {
        String outside=quote.substring(0,start)+quote.substring(end);
        return outside.codePoints().anyMatch(c->!Character.isWhitespace(c)&&!Character.isSpaceChar(c));
    }
    private static void issue(ArrayNode issues,String signalId,String sourceId,String location,String reason) {
        issues.addObject().put("signalId",signalId).put("sourceId",sourceId).put("location",location).put("reason",reason);
    }
}
