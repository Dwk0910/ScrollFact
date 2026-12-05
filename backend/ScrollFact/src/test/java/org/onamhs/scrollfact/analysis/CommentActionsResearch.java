package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** An action inventory candidate, not a correctness certificate or a replacement for opinions. */
final class CommentActionsResearch {
    private static final Set<String> MODALITIES=Set.of("required","optional","prohibited","not_required","proposed","unclear");
    private static final List<String> FIELDS=List.of("actor","action","modality","condition","exception","sourceQuote");
    static Map<String,Object> schema(JsonNode input) { return schema(input,false); }
    static Map<String,Object> schema(JsonNode input,boolean conditions) { return schema(input,conditions,false); }
    static Map<String,Object> schema(JsonNode input,boolean conditions,boolean stances) {
        if(stances&&!conditions)throw invalid();
        var fields=new LinkedHashMap<String,Object>();
        for(var field:FIELDS) fields.put(field,field.equals("modality")?Map.of("type","string","enum",MODALITIES):Map.of("type","string"));
        if(conditions) {
            var modalities=new ArrayList<>(MODALITIES);modalities.sort(String::compareTo);modalities.add("restricted");
            fields.put("modality",Map.of("type","string","enum",modalities));
            fields.put("conditionRole",Map.of("type","string","enum",List.of("prerequisite","trigger","scope","none","unclear")));
        }
        if(stances) {
            fields.put("stanceHolder",Map.of("type","string"));
            fields.put("stance",Map.of("type","string","enum",List.of("support","oppose","not_advocating","unspecified")));
            fields.put("conditionAppliesTo",Map.of("type","string","enum",List.of("stance","execution","none","unclear")));
        }
        var comments=new LinkedHashMap<String,Object>();
        for(var p:input.path("passages")) if(p.path("id").asText().startsWith("comment-"))
            comments.put(p.path("id").asText(),Map.of("type","array","items",object(fields)));
        return object(Map.of("commentActions",object(comments)));
    }
    private static Map<String,Object> object(Map<String,?> fields) {
        return Map.of("type","object","properties",fields,"required",new ArrayList<>(fields.keySet()),"additionalProperties",false);
    }
    static JsonNode validate(JsonNode output,JsonNode input) { return validate(output,input,false); }
    static JsonNode validate(JsonNode output,JsonNode input,boolean conditions) { return validate(output,input,conditions,false); }
    static JsonNode validate(JsonNode output,JsonNode input,boolean conditions,boolean stances) {
        if(stances&&!conditions)throw invalid();
        var originals=new LinkedHashMap<String,String>();
        for(var p:input.path("passages")) if(p.path("id").asText().startsWith("comment-")) originals.put(p.path("id").asText(),p.path("text").asText());
        var comments=output.path("commentActions");
        if(!output.isObject()||output.size()!=1||!comments.isObject()||comments.size()!=originals.size())throw invalid();
        int commentIndex=0;
        for(var entry:originals.entrySet()) {
            // Ordinals refer to input comment order, avoiding arbitrary IDs/text in diagnostics.
            String commentPath="/commentActions/"+(commentIndex++);
            var actions=comments.path(entry.getKey());
            if(!actions.isArray())throw invalid("OUTPUT_SHAPE",commentPath);
            for(int i=0;i<actions.size();i++) {
                var action=actions.get(i);String path=commentPath+"/"+i;
                if(!action.isObject()||action.size()!=FIELDS.size()+(conditions?1:0)+(stances?3:0))throw invalid("OUTPUT_SHAPE",path);
                for(var field:FIELDS)if(!action.path(field).isTextual())throw invalid("OUTPUT_SHAPE",path+"/"+field);
                if(action.path("action").asText().isBlank())throw invalid("OUTPUT_SHAPE",path+"/action");
                if(!(MODALITIES.contains(action.path("modality").asText())||(conditions&&action.path("modality").asText().equals("restricted"))))throw invalid("ACTION_MODALITY",path+"/modality");
                if(conditions) {
                    String role=action.path("conditionRole").asText();
                    if(!action.path("conditionRole").isTextual()||!Set.of("prerequisite","trigger","scope","none","unclear").contains(role))throw invalid("ACTION_CONDITION_ROLE",path+"/conditionRole");
                    if(role.equals("none")&&!action.path("condition").asText().isBlank())throw invalid("ACTION_UNEXPECTED_CONDITION",path+"/condition");
                    if(!role.equals("none")&&action.path("condition").asText().isBlank())throw invalid("ACTION_MISSING_CONDITION",path+"/condition");
                    if(action.path("modality").asText().equals("restricted")&&!role.equals("prerequisite"))throw invalid("ACTION_RESTRICTION_PREREQUISITE",path+"/conditionRole");
                }
                if(stances) {
                    for(String field:List.of("stanceHolder","stance","conditionAppliesTo"))
                        if(!action.path(field).isTextual())throw invalid("OUTPUT_SHAPE",path+"/"+field);
                    String stance=action.path("stance").asText(),scope=action.path("conditionAppliesTo").asText();
                    if(!Set.of("support","oppose","not_advocating","unspecified").contains(stance))throw invalid("ACTION_STANCE",path+"/stance");
                    if(!Set.of("stance","execution","none","unclear").contains(scope))throw invalid("ACTION_CONDITION_SCOPE",path+"/conditionAppliesTo");
                    if(scope.equals("none")!=action.path("condition").asText().isBlank())throw invalid("ACTION_CONDITION_SCOPE",path+"/conditionAppliesTo");
                    if(scope.equals("stance")&&stance.equals("unspecified"))throw invalid("ACTION_CONDITION_SCOPE",path+"/stance");
                }
                String quote=action.path("sourceQuote").asText();
                if(quote.isBlank()||!entry.getValue().contains(quote))throw invalid("QUOTE_MISMATCH",path+"/sourceQuote");
            }
        }
        return output.deepCopy();
    }
    private static ReaderValidationFailure invalid(String reason,String path){return new ReaderValidationFailure(reason,path);}
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("INVALID_ACTION_INVENTORY","/commentActions");}
}
