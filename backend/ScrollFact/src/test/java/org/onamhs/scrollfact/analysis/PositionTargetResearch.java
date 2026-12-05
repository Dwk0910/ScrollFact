package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Align decisions before stance grouping. A shared target is not agreement. */
final class PositionTargetResearch {
    static Map<String,Object> schema() {
        var fields=new LinkedHashMap<String,Object>();
        fields.put("label",Map.of("type","string"));
        fields.put("positionIds",Map.of("type","array","items",Map.of("type","string")));
        var target=Map.of("type","object","properties",fields,"required",List.of("label","positionIds"),"additionalProperties",false);
        return Map.of("type","object","properties",Map.of("targets",Map.of("type","array","items",target)),"required",List.of("targets"),"additionalProperties",false);
    }
    static JsonNode validate(JsonNode output,JsonNode input,ObjectMapper mapper) {
        if(!output.isObject()||output.size()!=1||!output.path("targets").isArray())throw invalid();
        var adapted=mapper.createObjectNode();var targets=adapted.putArray("targets");
        for(var target:output.path("targets")) {
            if(!target.isObject()||target.size()!=2||!target.path("label").isTextual()
                ||!target.path("positionIds").isArray())throw invalid();
            var row=targets.addObject().put("label",target.path("label").asText());
            var group=row.putArray("groups").addObject().put("label","unclassified");
            group.set("positionIds",target.path("positionIds").deepCopy());
        }
        var checked=PositionClusterResearch.validate(adapted,input,mapper);
        var result=mapper.createArrayNode();int i=0;
        for(var target:checked) {
            var row=result.addObject().put("targetId","target-"+(++i)).put("label",target.path("label").asText());
            row.set("positions",target.at("/groups/0/positions").deepCopy());
            row.put("stanceGroupingComplete",false);
        }
        return result;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("INVALID_PERSPECTIVE","/targets");}
}
