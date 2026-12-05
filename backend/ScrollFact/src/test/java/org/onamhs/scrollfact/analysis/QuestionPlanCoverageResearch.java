package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Accounts for each source, without claiming question selection is complete or semantically correct. */
final class QuestionPlanCoverageResearch {
    static JsonNode schema(JsonNode base,JsonNode input,ObjectMapper mapper) {
        var result=(ObjectNode)base.deepCopy();var fields=new LinkedHashMap<String,Object>();
        var row=Map.of("type","object","properties",Map.of("questionIds",Map.of("type","array","items",Map.of("type","string")),"reason",Map.of("type","string")),"required",List.of("questionIds","reason"),"additionalProperties",false);
        for(var p:input.path("passages"))fields.put(p.path("id").asText(),row);
        ((ObjectNode)result.path("properties")).set("coverage",mapper.valueToTree(Map.of("type","object","properties",fields,"required",new ArrayList<>(fields.keySet()),"additionalProperties",false)));
        ((ArrayNode)result.path("required")).add("coverage");return result;
    }
    static JsonNode plan(JsonNode output,JsonNode input,ObjectMapper mapper) {
        if(!output.isObject()||output.size()!=2||!output.path("questions").isArray()||!output.path("coverage").isObject())throw invalid();
        var plans=new HashMap<String,Set<String>>();
        for(var q:output.path("questions")) {
            String id=q.path("id").asText();if(id.isBlank()||plans.containsKey(id)||!q.path("sourceIds").isArray())throw invalid();
            var refs=new HashSet<String>();q.path("sourceIds").forEach(x->refs.add(x.asText()));plans.put(id,refs);
        }
        var sources=new HashSet<String>();input.path("passages").forEach(x->sources.add(x.path("id").asText()));
        if(output.path("coverage").size()!=sources.size())throw invalid();
        for(var source:sources) {
            var row=output.path("coverage").path(source);
            if(!row.isObject()||row.size()!=2||!row.path("questionIds").isArray()||!row.path("reason").isTextual()||row.path("reason").asText().isBlank())throw invalid();
            var ids=new HashSet<String>();
            for(var id:row.path("questionIds"))if(!id.isTextual()||!ids.add(id.asText())||!plans.containsKey(id.asText())||!plans.get(id.asText()).contains(source))throw invalid();
            for(var entry:plans.entrySet())if(entry.getValue().contains(source)&&!ids.contains(entry.getKey()))throw invalid();
        }
        var result=mapper.createObjectNode();result.set("questions",output.path("questions").deepCopy());
        // Reuse existing validation for IDs, mandatory fields and original reference restoration.
        ReadingQuestionReferences.restore(result,input,true,mapper);return result;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("QUESTION_COVERAGE","/coverage");}
}
