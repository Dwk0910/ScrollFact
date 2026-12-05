package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Research second step: immutable target membership, newly generated stance groups. */
final class FixedTargetGroupsResearch {
    static JsonNode schema(ObjectMapper mapper) {
        var schema=mapper.valueToTree(PositionClusterResearch.schema());
        var target=(ObjectNode)schema.at("/properties/targets/items");
        var properties=(ObjectNode)target.path("properties");
        properties.remove("label");properties.putObject("targetId").put("type","string");
        target.set("required",mapper.valueToTree(List.of("targetId","groups")));
        return schema;
    }
    /** A repair may replace only explicitly reviewed targets; all other rows are server-owned. */
    static JsonNode repairSchema(JsonNode input,ObjectMapper mapper) {
        var result=schema(mapper);
        if(!input.has("reviewTargetIds"))return result;
        var ids=repairTargets(input,mapper);
        ((ObjectNode)result.at("/properties/targets/items/properties/targetId"))
            .set("enum",mapper.valueToTree(ids));
        ((ObjectNode)result.at("/properties/targets")).put("minItems",ids.size()).put("maxItems",ids.size());
        return result;
    }
    private static Set<String> repairTargets(JsonNode input,ObjectMapper mapper) {
        validate(input.path("previousFixedGrouping"),input,mapper);
        if(!input.path("reviewTargetIds").isArray())throw invalid();
        var known=new HashSet<String>();input.path("targetPlan").forEach(p->known.add(p.path("targetId").asText()));
        var selected=new LinkedHashSet<String>();
        for(var id:input.path("reviewTargetIds"))
            if(!id.isTextual()||!known.contains(id.asText())||!selected.add(id.asText()))throw invalid();
        return selected;
    }
    static JsonNode mergeRepair(JsonNode output,JsonNode input,ObjectMapper mapper) {
        if(!input.has("reviewTargetIds"))return output;
        var selected=repairTargets(input,mapper);
        if(!output.isObject()||output.size()!=1||!output.path("targets").isArray())throw invalid();
        var replacements=new HashMap<String,JsonNode>();
        for(var row:output.path("targets")) {
            String id=row.path("targetId").asText();
            if(!selected.contains(id)||replacements.put(id,row)!=null)throw invalid();
        }
        if(!replacements.keySet().equals(selected))throw invalid();
        var merged=mapper.createObjectNode();var targets=merged.putArray("targets");
        for(var row:input.path("previousFixedGrouping").path("targets"))
            targets.add(replacements.getOrDefault(row.path("targetId").asText(),row).deepCopy());
        validate(merged,input,mapper);
        return merged;
    }
    static JsonNode validate(JsonNode output,JsonNode input,ObjectMapper mapper) {
        var known=new LinkedHashMap<String,JsonNode>();
        for(var p:input.path("positions")) if(known.put(p.path("id").asText(),p)!=null)throw invalid();
        var plans=new LinkedHashMap<String,JsonNode>();var owners=new HashMap<String,String>();
        if(!input.path("targetPlan").isArray())throw invalid();
        for(var plan:input.path("targetPlan")) {
            String id=plan.path("targetId").asText();
            if(id.isBlank()||!plan.path("targetId").isTextual()||!plan.path("label").isTextual()
                ||plan.path("label").asText().isBlank()||!plan.path("positions").isArray()
                ||plan.path("positions").isEmpty()||plans.put(id,plan)!=null)throw invalid();
            for(var p:plan.path("positions")) {
                String pid=p.path("id").asText();
                if(!p.equals(known.get(pid))||owners.put(pid,id)!=null)throw invalid();
            }
        }
        if(!owners.keySet().equals(known.keySet()))throw invalid();
        if(!output.isObject()||output.size()!=1||!output.path("targets").isArray())throw invalid();
        var rows=new HashMap<String,JsonNode>();
        for(var row:output.path("targets")) {
            String id=row.path("targetId").asText();
            if(!row.isObject()||row.size()!=2||!row.path("targetId").isTextual()||!plans.containsKey(id)
                ||rows.put(id,row)!=null||!row.path("groups").isArray())throw invalid();
            for(var group:row.path("groups")) {
                if(group.path("label").asText().strip().equals(plans.get(id).path("label").asText().strip()))
                    throw new ReaderValidationFailure("NON_INFORMATIVE_GROUP","/targets/"+id+"/groups");
                boolean question=false,statement=false;
                for(var pid:group.path("positionIds")) {
                    if(!id.equals(owners.get(pid.asText())))throw invalid();
                    if(input.path("preserveQuestionRole").asBoolean()) {
                        String kind=known.get(pid.asText()).path("kind").asText();
                        if(!Set.of("question","proposal","assessment","explanation").contains(kind))throw invalid();
                        if(kind.equals("question"))question=true;else statement=true;
                    }
                }
                if(question&&statement)throw new ReaderValidationFailure("MIXED_QUESTION_GROUP","/targets/"+id+"/groups");
            }
        }
        if(!rows.keySet().equals(plans.keySet()))throw invalid();
        var adapted=mapper.createObjectNode();var targets=adapted.putArray("targets");
        plans.forEach((id,plan)->{
            var row=targets.addObject().put("label",plan.path("label").asText());
            row.set("groups",rows.get(id).path("groups").deepCopy());
        });
        var result=PositionClusterResearch.validate(adapted,input,mapper);int index=0;
        for(var id:plans.keySet()) ((ObjectNode)result.get(index++)).put("targetId",id);
        return result;
    }
    static JsonNode revision(JsonNode input,JsonNode output,ObjectMapper mapper) {
        var before=validate(input.path("previousFixedGrouping"),input,mapper);
        var after=validate(output,input,mapper);
        var revisionInput=(ObjectNode)input.deepCopy();
        revisionInput.set("previousGrouping",transport(before,mapper));
        var trace=(ObjectNode)PositionClusterRevision.validate(revisionInput,transport(after,mapper),mapper);
        trace.set("groups",after);
        return trace;
    }
    private static JsonNode transport(JsonNode groups,ObjectMapper mapper) {
        var root=mapper.createObjectNode();var targets=root.putArray("targets");
        for(var target:groups) {
            var row=targets.addObject().put("label",target.path("label").asText());
            var rows=row.putArray("groups");
            for(var group:target.path("groups")) {
                var restored=rows.addObject().put("label",group.path("label").asText());
                var ids=restored.putArray("positionIds");
                group.path("positions").forEach(p->ids.add(p.path("id").asText()));
            }
        }
        return root;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("INVALID_PERSPECTIVE","/targetPlan");}
}
