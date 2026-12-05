package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Research transport: each explanation clause retains its own source references. */
final class CommentPositionClauses {
    static JsonNode schema(JsonNode rowSchema,ObjectMapper mapper) {
        var schema=rowSchema.deepCopy();var item=(ObjectNode)schema.at("/properties/commentPositions/items/properties/positions/items");
        var fields=(ObjectNode)item.path("properties");
        var clause=mapper.createObjectNode().put("type","object").put("additionalProperties",false);
        var props=clause.putObject("properties");props.putObject("text").put("type","string");
        props.putObject("quoteRefs").put("type","array").putObject("items").put("type","string");
        clause.putArray("required").add("text").add("quoteRefs");
        fields.putObject("position").put("type","array").set("items",clause);
        fields.remove("positionQuoteRefs");var required=item.putArray("required");fields.fieldNames().forEachRemaining(required::add);
        return schema;
    }
    static JsonNode restore(JsonNode output,GeminiQuoteReferences refs,ObjectMapper mapper) {
        var restored=output.deepCopy();var comments=restored.path("commentPositions");
        if(!comments.isObject())throw invalid("/commentPositions");
        var entries=comments.fields();
        while(entries.hasNext()) {
            var entry=entries.next();String id=entry.getKey();var positions=entry.getValue();
            if(!positions.isArray())throw invalid("/commentPositions");
            for(int i=0;i<positions.size();i++) {
                if(!(positions.get(i) instanceof ObjectNode position)||position.size()!=6)throw invalid("/commentPositions/positions");
                var clauses=position.path("position");if(!clauses.isArray()||clauses.isEmpty())throw invalid("/commentPositions/clauses");
                var texts=new ArrayList<String>();var allRefs=new LinkedHashSet<String>();
                for(var clause:clauses) {
                    if(!clause.isObject()||clause.size()!=2||!clause.path("text").isTextual()||clause.path("text").asText().isBlank()||!clause.path("quoteRefs").isArray()||clause.path("quoteRefs").isEmpty())throw invalid("/commentPositions/clauses");
                    var seen=new HashSet<String>();
                    for(var ref:clause.path("quoteRefs")) {
                        if(!ref.isTextual()||!seen.add(ref.asText())||!refs.values().containsKey(id+":"+ref.asText()))throw invalid("/commentPositions/clauses/quoteRefs");
                        allRefs.add(ref.asText());
                    }
                    texts.add(clause.path("text").asText());
                }
                position.put("position",String.join("\n",texts));position.set("positionQuoteRefs",mapper.valueToTree(allRefs));
            }
        }
        return restored;
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("INVALID_PERSPECTIVE",path);}
}
