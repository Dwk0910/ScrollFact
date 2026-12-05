package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Request-only projection. Original interpretations remain server-owned for restoration. */
final class SourceOnlyGroupInput {
    static JsonNode prepare(JsonNode input,ObjectMapper mapper) throws Exception {
        return prepare(input,mapper,false);
    }
    static JsonNode prepare(JsonNode input,ObjectMapper mapper,boolean roles) throws Exception {
        var passages=new ArrayList<Passage>();
        for(var p:input.path("passages"))passages.add(mapper.treeToValue(p,Passage.class));
        var refs=new GeminiQuoteReferences(ReferenceReaderResearch.input(input,passages,mapper),true).values();
        var result=mapper.createObjectNode();
        for(var field:List.of("document","passages","context","sourceAuthors"))
            if(input.has(field))result.set(field,input.path(field).deepCopy());
        var positions=result.putArray("positions");var known=new HashSet<String>();
        for(var p:input.path("positions")) {
            String id=p.path("id").asText(),cid=p.path("commentId").asText();
            if(id.isBlank()||cid.isBlank()||!known.add(id))throw invalid();
            var row=positions.addObject().put("id",id).put("commentId",cid);
            if(input.path("preserveQuestionRole").asBoolean()) {
                String kind=p.path("kind").asText();
                if(!Set.of("question","proposal","assessment","explanation").contains(kind))throw invalid();
                row.put("kind",kind);
            }
            var combined=roles?null:row.putArray("sourceQuotes");var seen=new LinkedHashSet<String>();
            int selectedCount=0;
            for(var field:List.of("positionQuoteRefs","reasonQuoteRefs")) {
                if(!p.path(field).isArray())throw invalid();
                var selected=roles?row.putArray(field.equals("positionQuoteRefs")?"positionQuotes":"reasonQuotes"):combined;
                if(roles)seen.clear();
                for(var ref:p.path(field)) {
                    var value=refs.get(cid+":"+ref.asText());
                    if(!ref.isTextual()||value==null)throw invalid();
                    if(seen.add(ref.asText())) {selected.addObject().put("quoteRef",ref.asText()).put("text",value.text());selectedCount++;}
                }
            }
            if(selectedCount==0 || (roles && row.path("positionQuotes").isEmpty()))throw invalid();
        }
        var plans=result.putArray("targetPlan");
        for(var target:input.path("targetPlan")) {
            var row=plans.addObject().put("targetId",target.path("targetId").asText()).put("label",target.path("label").asText());
            var ids=row.putArray("positionIds");
            for(var p:target.path("positions")) {
                var id=p.path("id").asText();if(!known.contains(id))throw invalid();ids.add(id);
            }
        }
        if(input.has("groupLabelReviews")) {
            var restored=FixedTargetGroupsResearch.validate(input.path("previousFixedGrouping"),input,mapper);
            var labels=new HashMap<String,String>();var previous=result.putObject("previousFixedGrouping").putArray("targets");
            for(var target:restored) {
                var row=previous.addObject().put("targetId",target.path("targetId").asText());var groups=row.putArray("groups");
                for(var group:target.path("groups")) {
                    String label=group.path("label").asText();var ids=groups.addObject().put("label",label).putArray("positionIds");
                    for(var position:group.path("positions")) {String id=position.path("id").asText();ids.add(id);labels.put(id,label);}
                }
            }
            if(!input.path("groupLabelReviews").isArray())throw invalid();
            var reviews=result.putArray("groupLabelReviews");var reviewed=new HashSet<String>();
            for(var review:input.path("groupLabelReviews")) {
                if(!review.isObject()||review.size()!=4)throw invalid();
                for(var field:List.of("positionId","groupLabel","verdict","reason"))if(!review.path(field).isTextual())throw invalid();
                String id=review.path("positionId").asText(),label=review.path("groupLabel").asText();
                if(!reviewed.add(id)||!label.equals(labels.get(id))||review.path("reason").asText().isBlank()
                    ||!Set.of("consistent","meaning_changed","needs_review").contains(review.path("verdict").asText()))throw invalid();
                reviews.add(review.deepCopy());
            }
        }
        if(input.has("reviewTargetIds")) {
            FixedTargetGroupsResearch.repairSchema(input,mapper);
            result.set("reviewTargetIds",input.path("reviewTargetIds").deepCopy());
        }
        return result;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("INVALID_PERSPECTIVE","/sourceOnlyGrouping");}
}
