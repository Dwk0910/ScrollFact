package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Pairwise grouping experiment, not an automatic semantic certificate. */
final class PositionPairResearch {
    static JsonNode input(JsonNode input, ObjectMapper mapper) {
        var result=mapper.createObjectNode();var pairs=result.putArray("pairs");var ids=new HashSet<String>();
        if(!input.path("pairs").isArray())throw invalid("/pairs");
        for(var pair:input.path("pairs")) {
            String id=pair.path("id").asText();
            if(id.isBlank()||!ids.add(id))throw invalid("/pairs/id");
            var clean=pairs.addObject().put("id",id);
            for(String side:List.of("left","right")) {
                var position=pair.path(side);var row=clean.putObject(side);
                for(String field:List.of("id","target","stance","reason","qualification","quote")) {
                    if(!position.path(field).isTextual())throw invalid("/pairs/"+id+"/"+side+"/"+field);
                    row.put(field,position.path(field).asText());
                }
                if(row.path("id").asText().isBlank()||row.path("quote").asText().isBlank())throw invalid("/pairs/"+id+"/"+side);
                if(position.has("authorId")) {
                    if(!position.path("authorId").isTextual())throw invalid("/pairs/"+id+"/"+side+"/authorId");
                    row.put("authorId",position.path("authorId").asText());
                }
                if(position.has("quotedTexts")) {
                    if(!position.path("quotedTexts").isArray())throw invalid("/pairs/"+id+"/"+side+"/quotedTexts");
                    var quotes=row.putArray("quotedTexts");
                    for(var quote:position.path("quotedTexts")) {
                        if(!quote.isTextual()||quote.asText().isBlank()||!row.path("quote").asText().contains(quote.asText()))throw invalid("/pairs/"+id+"/"+side+"/quotedTexts");
                        quotes.add(quote.asText());
                    }
                }
            }
        }
        return result;
    }
    static Map<String,Object> schema() {
        var fields=new LinkedHashMap<String,Object>();
        fields.put("pairId",Map.of("type","string"));
        fields.put("decision",Map.of("type","string","enum",List.of("merge","separate","uncertain")));
        for(String field:List.of("reason","commonPosition","leftQuote","rightQuote"))fields.put(field,Map.of("type","string"));
        var row=Map.of("type","object","properties",fields,"required",new ArrayList<>(fields.keySet()),"additionalProperties",false);
        return Map.of("type","object","properties",Map.of("decisions",Map.of("type","array","items",row)),"required",List.of("decisions"),"additionalProperties",false);
    }
    static JsonNode validate(JsonNode output,JsonNode input) {
        var pairs=new LinkedHashMap<String,JsonNode>();for(var p:input.path("pairs"))pairs.put(p.path("id").asText(),p);
        var rows=output.path("decisions");var seen=new HashSet<String>();
        if(!rows.isArray())throw invalid("/decisions");
        for(int i=0;i<rows.size();i++) {
            var row=rows.get(i);String path="/decisions/"+i,id=row.path("pairId").asText(),decision=row.path("decision").asText();var pair=pairs.get(id);
            if(pair==null||!seen.add(id))throw invalid(path+"/pairId");
            if(!Set.of("merge","separate","uncertain").contains(decision)||row.path("reason").asText().isBlank())throw invalid(path+"/decision");
            if(!row.path("commonPosition").isTextual()||decision.equals("merge")==row.path("commonPosition").asText().isBlank())throw invalid(path+"/commonPosition");
            for(String side:List.of("left","right")) {
                String quote=row.path(side+"Quote").asText();
                if(quote.isBlank()||!pair.path(side).path("quote").asText().contains(quote))throw invalid(path+"/"+side+"Quote");
            }
        }
        if(!seen.equals(pairs.keySet()))throw invalid("/decisions");
        return rows.deepCopy();
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("INVALID_PERSPECTIVE",path);}
}
