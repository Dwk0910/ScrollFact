package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Constant-size transport schema; full source ownership checks remain server-side. */
final class CommentPositionRows {
    static JsonNode schema(JsonNode original,ObjectMapper mapper) {
        var comments=original.at("/properties/commentPositions/properties");
        if(comments.isEmpty())throw invalid();
        var positions=(ObjectNode)comments.elements().next().deepCopy();
        var props=(ObjectNode)positions.path("items").path("properties");
        for(String name:List.of("positionQuoteRefs","reasonQuoteRefs"))
            ((ObjectNode)props.path(name)).set("items",mapper.createObjectNode().put("type","string"));
        var row=mapper.createObjectNode().put("type","object").put("additionalProperties",false);
        var fields=row.putObject("properties");fields.putObject("commentId").put("type","string");fields.set("positions",positions);
        row.putArray("required").add("commentId").add("positions");
        var root=mapper.createObjectNode().put("type","object").put("additionalProperties",false);
        root.putObject("properties").putObject("commentPositions").put("type","array").set("items",row);
        root.putArray("required").add("commentPositions");return root;
    }
    static JsonNode restore(JsonNode output,List<Passage> passages,ObjectMapper mapper) {
        if(!output.isObject()||output.size()!=1||!output.path("commentPositions").isArray())throw invalid();
        var known=new HashSet<String>();passages.stream().filter(p->p.id().startsWith("comment-")).forEach(p->known.add(p.id()));
        var root=mapper.createObjectNode();var comments=root.putObject("commentPositions");var seen=new HashSet<String>();
        for(var row:output.path("commentPositions")) {
            String id=row.path("commentId").asText();
            if(!row.isObject()||row.size()!=2||!row.path("commentId").isTextual()||!known.contains(id)||!seen.add(id)||!row.path("positions").isArray())throw invalid();
            comments.set(id,row.path("positions").deepCopy());
        }
        if(!seen.equals(known))throw invalid();return root;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("INVALID_PERSPECTIVE","/commentPositions");}
}
