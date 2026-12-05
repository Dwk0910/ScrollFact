package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research-only evidence receipts. Exact quotes prove provenance, never semantic fidelity. */
final class NarrativeHintReviewResearch {
    static Map<String,JsonNode> hints(JsonNode input,List<Passage> passages) {
        var result=new LinkedHashMap<String,JsonNode>();
        if(!input.has("reviewHints"))return result;
        var rows=input.path("reviewHints");
        if(!rows.isArray()||rows.isEmpty())throw invalid();
        var targets=NarrativeRevisionResearch.targets(input,passages);
        for(var row:rows) {
            for(var name:List.of("id","sourceId","paragraphId","sourceQuote"))
                if(!row.path(name).isTextual()||row.path(name).asText().isBlank())throw invalid();
            String id=row.path("id").asText(),sid=row.path("sourceId").asText(),quote=row.path("sourceQuote").asText();
            var target=targets.get(row.path("paragraphId").asText());
            if(target==null||result.putIfAbsent(id,row)!=null)throw invalid();
            boolean owns=false;for(var ref:target.paragraph().path("sourceIds"))if(ref.asText().equals(sid))owns=true;
            if(!owns||passages.stream().noneMatch(p->p.id().equals(sid)&&p.text().contains(quote)))throw invalid();
        }
        return result;
    }
    static Map<String,Object> schema(Map<String,Object> base,JsonNode input,List<Passage> passages) {
        if(!input.has("reviewHints"))return base;
        var reviewProperties=new LinkedHashMap<String,Object>();
        for(var id:hints(input,passages).keySet())reviewProperties.put(id,Map.of("type","object","properties",Map.of(
            "status",Map.of("type","string","enum",List.of("preserved","repaired","unresolved")),
            "draftQuote",Map.of("type","string"),"reason",Map.of("type","string")),
            "required",List.of("status","draftQuote","reason"),"additionalProperties",false));
        var properties=new LinkedHashMap<String,Object>();
        ((Map<?,?>)base.get("properties")).forEach((k,v)->properties.put(k.toString(),v));
        properties.put("hintReviews",Map.of("type","object","properties",reviewProperties,"required",new ArrayList<>(reviewProperties.keySet()),"additionalProperties",false));
        return Map.of("type","object","properties",properties,"required",List.of("edits","hintReviews"),"additionalProperties",false);
    }
    static void validate(JsonNode output,JsonNode input,JsonNode after,List<Passage> passages) {
        if(!input.has("reviewHints"))return;
        var hints=hints(input,passages);var reviews=output.path("hintReviews");
        if(!reviews.isObject()||reviews.size()!=hints.size())throw invalid();
        var targets=NarrativeRevisionResearch.targets(input,passages);
        for(var entry:hints.entrySet()) {
            var row=reviews.path(entry.getKey());
            if(!row.isObject()||row.size()!=3||!row.path("reason").isTextual()||row.path("reason").asText().isBlank()||!row.path("draftQuote").isTextual())throw invalid();
            String status=row.path("status").asText(),quote=row.path("draftQuote").asText();
            if(!Set.of("preserved","repaired","unresolved").contains(status))throw invalid();
            var hint=entry.getValue();var target=targets.get(hint.path("paragraphId").asText());
            String original=target.paragraph().path("text").asText();
            String revised=after.path(target.unitId()).path("paragraphs").get(target.index()).path("text").asText();
            String evidence=status.equals("repaired")?revised:original;
            if((!status.equals("unresolved")&&quote.isBlank())||(!quote.isEmpty()&&!evidence.contains(quote)))throw invalid();
            if(status.equals("repaired")) {
                boolean edited=false;
                for(var edit:output.path("edits"))if(edit.path("paragraphId").equals(hint.path("paragraphId"))&&edit.path("sourceId").equals(hint.path("sourceId")))edited=true;
                if(!edited||original.equals(revised))throw invalid();
            }
        }
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("HINT_REVIEW_CONTRACT","/hintReviews");}
}
