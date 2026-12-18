package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Isolates bad source receipts in a complete response; never repairs their quotations. */
final class ContextInventoryIsolation {
    private ContextInventoryIsolation() {}

    static JsonNode checked(JsonNode output,EvaluationInput input,Set<String> selected,ObjectMapper mapper) {
        return checked(output,input,selected,ContextGuardSourceScope.body(input),mapper);
    }
    static JsonNode checked(JsonNode output,EvaluationInput input,Set<String> selected,ContextGuardSourceScope scope,ObjectMapper mapper) {
        scope.requireInput(input);
        // Truncated/invalid JSON and a malformed envelope are not recoverable row sets.
        if(!ContextGuardConditionInventory.validEnvelope(output))
            throw ContextGuardConditionInventory.invalid("shape");
        var texts=scope.texts();
        if(selected.isEmpty()||!texts.keySet().containsAll(selected))throw ContextGuardConditionInventory.invalid("requested_sources");
        var rows=output.path("inspections");var counts=new HashMap<String,Integer>();
        for(var row:rows)if(row.isObject()&&row.path("sourceId").isTextual())counts.merge(row.path("sourceId").asText(),1,Integer::sum);
        var accepted=new LinkedHashMap<String,JsonNode>();var quarantined=new HashSet<String>();
        var suspects=new LinkedHashSet<String>();var issues=mapper.createArrayNode();
        for(int index=0;index<rows.size();index++) {
            var row=rows.get(index);String id=row.path("sourceId").asText();String path="/inspections/"+index;
            if(!row.isObject()) {
                // The envelope is complete, but this individual receipt has no usable
                // identity. Keep independent siblings; absent required sources remain pending.
                issue(issues,"",path,"inspection_shape");continue;
            }
            if(!row.path("sourceId").isTextual()||!texts.containsKey(id)||!selected.contains(id)) {
                var diagnostic=issue(issues,id,path+"/sourceId",!row.path("sourceId").isTextual()?"invalid_source_id":!texts.containsKey(id)?"unknown_source":"unrequested_source");
                noteMisattributedQuotes(row,id,texts,suspects,diagnostic,mapper);
                continue;
            }
            if(counts.getOrDefault(id,0)>1) {
                quarantined.add(id);
                var diagnostic=issue(issues,id,path+"/sourceId","duplicate_source");
                noteMisattributedQuotes(row,id,texts,suspects,diagnostic,mapper);continue;
            }
            try {
                var single=mapper.createObjectNode();single.putArray("inspections").add(row.deepCopy());
                ContextGuardConditionInventory.validate(single,input,Set.of(id),scope,mapper);
                accepted.put(id,row.deepCopy());
            } catch(ReaderValidationFailure failure) {
                quarantined.add(id);
                var diagnostic=issue(issues,id,path+location(row,texts.get(id),failure.location),failure.location);
                noteMisattributedQuotes(row,id,texts,suspects,diagnostic,mapper);
            }
        }
        // A quote attached to another source contradicts confidence in a same-response
        // 'none' receipt at its real location. Reopen that receipt; do not move the quote,
        // create a candidate there, or discard independently valid found receipts.
        for(var id:suspects)if(accepted.containsKey(id)&&accepted.get(id).path("status").asText().equals("none"))quarantined.add(id);
        var restored=mapper.createObjectNode();var kept=restored.putArray("inspections");
        for(var id:selected) {
            if(quarantined.contains(id))kept.add(uncertain(id,mapper));
            else if(accepted.containsKey(id))kept.add(accepted.get(id));
        }
        ContextGuardSourceSignals.copyReviews(output,restored);
        var checked=(ObjectNode)ContextGuardConditionInventory.validate(restored,input,selected,scope,mapper);
        if(!issues.isEmpty()) {
            checked.put("status","inventory_partial").put("failureCode","CONTEXT_CONDITION_INVENTORY");
            checked.set("collectionIssues",issues);
            checked.set("possibleMisattributedSourceIds",mapper.valueToTree(suspects));
        }
        return checked;
    }

    static ObjectNode uncertain(String id,ObjectMapper mapper) {
        var row=mapper.createObjectNode().put("sourceId",id).put("status","uncertain")
            .put("reason","AI가 반환한 검토 결과를 검증하지 못했습니다. 이 구간은 미검토로 남겨 둡니다.");
        row.putArray("items");return row;
    }

    private static ObjectNode issue(ArrayNode issues,String id,String path,String reason) {
        return issues.addObject().put("sourceId",id).put("location",path).put("reason",reason);
    }

    private static void noteMisattributedQuotes(JsonNode row,String id,Map<String,String> texts,Set<String> suspects,
                                                ObjectNode diagnostic,ObjectMapper mapper) {
        var matches=new LinkedHashSet<String>();String claimed=texts.get(id);
        if(row.path("items").isArray())for(var item:row.path("items")) {
            String quote=item.path("quote").asText();
            if(!ContextGuardConditionInventory.nonblank(item,"quote")||quote.length()>1200||(claimed!=null&&claimed.contains(quote)))continue;
            for(var source:texts.entrySet())if(source.getValue().contains(quote)) {
                matches.add(source.getKey());suspects.add(source.getKey());
            }
        }
        // Diagnostic evidence only. Even an exact match must never assign this rejected
        // item to another source or become a verified condition there.
        if(!matches.isEmpty())diagnostic.set("matchingOtherSourceIds",mapper.valueToTree(matches));
    }

    private static String location(JsonNode row,String text,String failure) {
        if(failure.equals("items"))return "/items";
        if(failure.equals("inspection")) {
            if(!Set.of("found","none","uncertain").contains(row.path("status").asText()))return "/status";
            if(!ContextGuardConditionInventory.nonblank(row,"reason"))return "/reason";
            return "/items";
        }
        var seen=new HashSet<String>();
        for(int index=0;index<row.path("items").size();index++) {
            var item=row.path("items").get(index);String quote=item.path("quote").asText();
            if(failure.equals("quote")&&(!ContextGuardConditionInventory.nonblank(item,"quote")||quote.length()>1200||!text.contains(quote)||!seen.add(quote)))
                return "/items/"+index+"/quote";
            if(failure.equals("item")) {
                if(!Set.of("condition","exception","limit","uncertainty","attribution","definition").contains(item.path("kind").asText()))return "/items/"+index+"/kind";
                if(!ContextGuardConditionInventory.nonblank(item,"reason"))return "/items/"+index+"/reason";
            }
        }
        return "";
    }
}
