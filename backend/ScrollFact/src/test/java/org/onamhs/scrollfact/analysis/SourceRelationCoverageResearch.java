package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Every source gets an explicit review; coverage is not semantic correctness. */
final class SourceRelationCoverageResearch {
    static JsonNode schema(JsonNode input,ObjectMapper mapper) { return schema(input,mapper,false); }
    static JsonNode schema(JsonNode input,ObjectMapper mapper,boolean words) {
        var clean=ReadingRelationsResearch.input(input,mapper);
        var relationArray=ReadingRelationReferences.schema(mapper).at("/properties/relations");
        var props=mapper.createObjectNode();var ids=new ArrayList<String>();
        var knownIds=new ArrayList<String>();clean.path("passages").forEach(p->knownIds.add(p.path("id").asText()));
        for(var p:clean.path("passages")) {
            String id=p.path("id").asText();ids.add(id);
            var row=props.putObject(id).put("type","object").put("additionalProperties",false);
            var fields=row.putObject("properties");fields.putObject("reason").put("type","string");fields.set("relations",relationArray.deepCopy());
            ((ObjectNode)fields.at("/relations/items/properties/left/properties/sourceId")).set("enum",mapper.valueToTree(List.of(id)));
            var ownedRefs=ReadingRelationReferences.spans(id,p.path("text").asText(),words).stream().map(PositionPairReferences.Span::id).toList();
            for(String field:List.of("startRef","endRef"))
                ((ObjectNode)fields.at("/relations/items/properties/left/properties/"+field)).set("enum",mapper.valueToTree(ownedRefs));
            ((ObjectNode)fields.at("/relations/items/properties/right/properties/sourceId")).set("enum",mapper.valueToTree(knownIds));
            row.set("required",mapper.valueToTree(List.of("reason","relations")));
        }
        return mapper.valueToTree(Map.of("type","object","properties",Map.of("bySource",Map.of("type","object","properties",props,"required",ids,"additionalProperties",false)),"required",List.of("bySource"),"additionalProperties",false));
    }
    static JsonNode restore(JsonNode output,JsonNode input,ObjectMapper mapper) { return restore(output,input,mapper,false); }
    static JsonNode restore(JsonNode output,JsonNode input,ObjectMapper mapper,boolean words) {
        var clean=ReadingRelationsResearch.input(input,mapper);var rows=output.path("bySource");
        if(!output.isObject()||output.size()!=1||!rows.isObject()||rows.size()!=clean.path("passages").size())throw invalid();
        var transport=mapper.createObjectNode();var combined=transport.putArray("relations");
        for(var p:clean.path("passages")) {
            String id=p.path("id").asText();var row=rows.path(id);
            if(!row.isObject()||row.size()!=2||!row.path("reason").isTextual()||row.path("reason").asText().isBlank()||!row.path("relations").isArray())throw invalid();
            for(var relation:row.path("relations")) {
                if(!relation.at("/left/sourceId").asText().equals(id))throw invalid();
                combined.add(relation.deepCopy());
            }
        }
        return ReadingRelationReferences.restore(transport,input,mapper,false,words);
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("CONTEXT_ANCHOR_COVERAGE","/bySource");}
}
