package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Intermediate semantic frames are generated hypotheses, not independently verified facts. */
final class ClaimFrameResearch {
    static Map<String,Object> guidance(JsonNode frames,List<Passage> passages) {
        var checked=validate(frames,passages);var clean=new ObjectMapper().createObjectNode();
        checked.fields().forEachRemaining(entry->{
            var rows=clean.putArray(entry.getKey());
            for(var row:entry.getValue()) {
                var target=rows.addObject();
                for(String field:List.of("actor","action","target","qualifiers","attribution","kind"))target.set(field,row.path(field).deepCopy());
            }
        });
        return Map.of("status","model_generated_unverified","frames",clean);
    }
    static JsonNode sourceBoundSchema(List<Passage> passages) {
        var mapper=new ObjectMapper();var schema=mapper.valueToTree(schema(passages));
        schema.path("properties").forEach(source->{
            var row=(com.fasterxml.jackson.databind.node.ObjectNode)source.path("items");
            ((com.fasterxml.jackson.databind.node.ObjectNode)row.path("properties")).remove("sourceQuote");
            row.set("required",mapper.valueToTree(List.of("actor","action","target","qualifiers","attribution","kind")));
        });
        return schema;
    }
    static JsonNode restoreSourceAnchors(JsonNode frames,List<Passage> passages) {
        JsonNode restored=frames.deepCopy();
        for(var source:ReadingNarrative.body(passages)) for(var row:restored.path(source.id())) {
            if(!(row instanceof com.fasterxml.jackson.databind.node.ObjectNode object)||row.has("sourceQuote")) throw invalid();
            object.put("sourceQuote",source.text());
        }
        return validate(restored,passages);
    }
    static Map<String,Object> schema(List<Passage> passages) {
        var props=new LinkedHashMap<String,Object>();
        for(String name:List.of("sourceQuote","actor","action","target")) props.put(name,Map.of("type","string"));
        props.put("qualifiers",Map.of("type","array","items",Map.of("type","string")));
        props.put("attribution",Map.of("type","string"));
        props.put("kind",Map.of("type","string","enum",List.of("reported_event","evaluation","plan","preference","uncertain","instruction","heading")));
        var frame=Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false);
        var bySource=new LinkedHashMap<String,Object>();for(var p:ReadingNarrative.body(passages)) bySource.put(p.id(),Map.of("type","array","minItems",1,"items",frame));
        return Map.of("type","object","properties",bySource,"required",new ArrayList<>(bySource.keySet()),"additionalProperties",false);
    }
    static JsonNode validate(JsonNode frames,List<Passage> passages) {
        var body=ReadingNarrative.body(passages);
        if(!frames.isObject()||frames.size()!=body.size()) throw invalid();
        for(var source:body) {
            var rows=frames.path(source.id());if(!rows.isArray()||rows.isEmpty()) throw invalid();
            for(var row:rows) {
                for(String name:List.of("sourceQuote","actor","action","target","attribution","kind")) if(!row.path(name).isTextual()) throw invalid();
                String quote=row.path("sourceQuote").asText();
                if(quote.isBlank()||!source.text().contains(quote)||row.path("action").asText().isBlank()||!row.path("qualifiers").isArray()) throw invalid();
                for(var qualifier:row.path("qualifiers")) if(!qualifier.isTextual()||qualifier.asText().isBlank()) throw invalid();
                if(!Set.of("reported_event","evaluation","plan","preference","uncertain","instruction","heading").contains(row.path("kind").asText())) throw invalid();
            }
        }
        return frames.deepCopy();
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("UNIT_COVERAGE","/frames");}
}
