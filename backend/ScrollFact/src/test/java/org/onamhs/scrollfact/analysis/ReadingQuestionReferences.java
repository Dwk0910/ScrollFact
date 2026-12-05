package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
/** Research transport only. Whole source references do not certify answer entailment. */
final class ReadingQuestionReferences {
    static JsonNode schema(boolean plan, JsonNode input, ObjectMapper mapper) {
        var schema=(ObjectNode)mapper.valueToTree(plan?ReadingQuestionResearch.planSchema():ReadingQuestionResearch.schema(input));
        String key=plan?"questions":"answers";
        var item=(ObjectNode)schema.at("/properties/"+key+"/items");
        var properties=(ObjectNode)item.path("properties");properties.remove("excerpts");
        properties.set("sourceIds",mapper.valueToTree(Map.of("type","array","items",Map.of("type","string"))));
        var required=item.putArray("required");properties.fieldNames().forEachRemaining(required::add);
        return schema;
    }
    static JsonNode restore(JsonNode output,JsonNode input,boolean plan,ObjectMapper mapper) {
        String key=plan?"questions":"answers";
        if(!output.isObject()||output.size()!=1||!output.path(key).isArray())throw invalid("/"+key);
        var sources=new HashMap<String,String>();
        for(var p:input.path("passages")) {
            String id=p.path("id").asText(),text=p.path("text").asText();
            if(id.isBlank()||text.isBlank()||sources.putIfAbsent(id,text)!=null)throw invalid("/passages");
        }
        var result=output.deepCopy();
        for(int i=0;i<result.path(key).size();i++) {
            String path="/"+key+"/"+i;var row=result.path(key).get(i);
            var expected=plan?Set.of("id","text","sourceAnswer","sourceIds"):Set.of("questionId","status","answer","sourceIds");
            var fields=new HashSet<String>();row.fieldNames().forEachRemaining(fields::add);
            if(!row.isObject()||!fields.equals(expected)||!row.path("sourceIds").isArray())throw invalid(path);
            var ids=row.path("sourceIds");var seen=new HashSet<String>();
            var excerpts=((ObjectNode)row).putArray("excerpts");
            for(int j=0;j<ids.size();j++) {
                var id=ids.get(j);
                if(!id.isTextual()||!sources.containsKey(id.asText())||!seen.add(id.asText()))throw invalid(path+"/sourceIds/"+j);
                excerpts.addObject().put("blockId",id.asText()).put("quote",sources.get(id.asText()));
            }
            ((ObjectNode)row).remove("sourceIds");
        }
        if(plan)ReadingQuestionResearch.validatePlan(result,input);else ReadingQuestionResearch.validate(result,input);
        return result;
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("QUESTION_SOURCE_REFERENCES",path);}
}
