package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Bound generated work, never the original context available to a review. */
final class ContextReviewBatches {
    static final int SOURCE_LIMIT=24, CONDITION_LIMIT=8;
    record Batch(List<String> sources,List<String> conditions) {}
    static List<Batch> plan(List<String> sources,JsonNode inventory) {
        var conditions=new ArrayList<String>();
        if(inventory!=null)inventory.path("candidates").forEach(c->conditions.add(c.path("id").asText()));
        int count=Math.max((sources.size()+SOURCE_LIMIT-1)/SOURCE_LIMIT,(conditions.size()+CONDITION_LIMIT-1)/CONDITION_LIMIT);
        var batches=new ArrayList<Batch>();
        for(int i=0;i<count;i++)batches.add(new Batch(slice(sources,i*SOURCE_LIMIT,SOURCE_LIMIT),slice(conditions,i*CONDITION_LIMIT,CONDITION_LIMIT)));
        return List.copyOf(batches);
    }
    private static List<String> slice(List<String> all,int start,int size) {
        return List.copyOf(all.subList(Math.min(start,all.size()),Math.min(start+size,all.size())));
    }
    static ObjectNode request(JsonNode original,Batch batch,ObjectMapper mapper)throws Exception {
        ObjectNode result=original.deepCopy();
        var data=(ObjectNode)mapper.readTree(result.at("/contents/0/parts/0/text").asText());
        data.set("reviewSourceIds",mapper.valueToTree(batch.sources()));
        data.set("reviewConditionIds",mapper.valueToTree(batch.conditions()));
        ((ObjectNode)result.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(data));
        var schema=(ObjectNode)result.at("/generationConfig/responseJsonSchema");
        constrain((ObjectNode)schema.at("/properties/inspections"),"sourceId",batch.sources(),mapper);
        if(schema.path("properties").has("conditionResolutions"))
            constrain((ObjectNode)schema.at("/properties/conditionResolutions"),"candidateId",batch.conditions(),mapper);
        var system=(ObjectNode)result.at("/systemInstruction/parts/0");
        system.put("text",system.path("text").asText()+"""

OUTPUT WORK PARTITION (overrides earlier instructions to emit every source/candidate in one response):
Read the COMPLETE original and all conditionCandidates, but emit inspections ONLY for reviewSourceIds,
once per ID, and conditionResolutions ONLY for reviewConditionIds, once per ID. Empty selected lists
require empty output arrays. Do not continue with unselected IDs. They have separate review calls;
absence from this batch does NOT mean reviewed, irrelevant, or no condition. Each selected source or
condition must be compared against the WHOLE original, including distant, unselected counterparts.
Return decisions needed for these selected sources or conditions; card anchor/related may refer to
ANY original source when the relationship actually applies. Do not repeat unrelated context-only
cards. Keep explanations concrete and concise, while retaining all material qualifications. If a
comparison cannot be completed, mark it uncertain/unresolved rather than omitting its record.
""");
        // Thinking shares the output allowance on supported Gemini models. Bounded
        // output work plus headroom prevents reasoning from consuming the whole JSON budget.
        ((ObjectNode)result.path("generationConfig")).put("maxOutputTokens",24576);
        return result;
    }
    private static void constrain(ObjectNode array,String id,List<String> allowed,ObjectMapper mapper) {
        if(allowed.isEmpty()){array.put("maxItems",0);return;}
        for(var variant:ContextCrossSourceComparison.variants(array.path("items")))
            ((ObjectNode)variant.at("/properties/"+id)).set("enum",mapper.valueToTree(allowed));
    }
    static ObjectNode empty(ObjectMapper mapper) {
        var root=mapper.createObjectNode();root.putArray("inspections");root.putArray("decisions");root.putArray("conditionResolutions");return root;
    }
    static ObjectNode append(JsonNode before,JsonNode addition,Batch batch,JsonNode inventory,ObjectMapper mapper) {
        if(!addition.isObject()||!addition.path("inspections").isArray()||!addition.path("decisions").isArray()
            ||addition.path("decisions").size()>48)throw invalid("shape");
        checkIds(addition.path("inspections"),batch.sources(),"sourceId");
        if(addition.has("conditionResolutions")) {
            if(!addition.path("conditionResolutions").isArray())throw invalid("conditions");
            checkIds(addition.path("conditionResolutions"),batch.conditions(),"candidateId");
        }
        var involved=new HashSet<>(batch.sources());
        if(inventory!=null)for(var c:inventory.path("candidates"))
            if(batch.conditions().contains(c.path("id").asText()))involved.add(c.path("sourceId").asText());
        for(var d:addition.path("decisions")) {
            boolean matches=involved.contains(d.at("/card/anchor/sourceId").asText());
            for(var q:d.at("/card/related"))matches|=involved.contains(q.path("sourceId").asText());
            if(!matches)throw invalid("unrequested_decision");
        }
        ObjectNode result=before.deepCopy();
        for(String field:List.of("inspections","conditionResolutions")) {
            var destination=(ArrayNode)result.path(field);
            for(var row:addition.path(field))destination.add(row.deepCopy());
        }
        var decisions=(ArrayNode)result.path("decisions");
        for(var d:addition.path("decisions")) {
            boolean identical=false;for(var old:decisions)identical|=old.equals(d);
            if(!identical)decisions.add(d.deepCopy());
        }
        return result;
    }
    private static void checkIds(JsonNode rows,List<String> allowed,String field) {
        var seen=new HashSet<String>();
        for(var row:rows)if(!row.path(field).isTextual()||!allowed.contains(row.path(field).asText())||!seen.add(row.path(field).asText()))
            throw invalid("unexpected_or_duplicate_"+field);
        // Missing rows remain absent/pending; never manufacture negative findings.
    }
    private static IllegalArgumentException invalid(String reason){return new IllegalArgumentException("review_batch_"+reason);}
}
