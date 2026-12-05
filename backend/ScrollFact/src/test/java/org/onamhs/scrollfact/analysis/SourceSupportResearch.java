package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Source support is distinct from real-world truth. Validation checks shape/ownership only. */
final class SourceSupportResearch {
    private static final List<String> STATUSES=List.of("supported","contradicted","not_stated","unclear");
    static Map<String,Object> schema(JsonNode input,ObjectMapper mapper) {
        var candidates=SourceFidelityResearch.input(input,mapper).path("candidates");
        var fields=new LinkedHashMap<String,Object>();
        for(var candidate:candidates) {
            var ids=new ArrayList<String>();candidate.path("sourceIds").forEach(x->ids.add(x.asText()));
            var props=new LinkedHashMap<String,Object>();
            if(input.path("scopeComparison").asBoolean()) {
                var comparison=new LinkedHashMap<String,Object>();
                comparison.put("sourceId",Map.of("type","string","enum",ids));
                for(var field:List.of("sourceQuote","candidateQuote","sourceAction","candidateAction","sourceScope","candidateScope"))
                    comparison.put(field,Map.of("type","string"));
                props.put("comparison",Map.of("type","object","properties",comparison,"required",new ArrayList<>(comparison.keySet()),"additionalProperties",false));
            }
            props.put("status",Map.of("type","string","enum",STATUSES));
            props.put("sourceIds",Map.of("type","array","items",Map.of("type","string","enum",ids)));
            props.put("reason",Map.of("type","string"));
            fields.put(candidate.path("id").asText(),Map.of("type","object","properties",props,
                "required",new ArrayList<>(props.keySet()),"additionalProperties",false));
        }
        var review=Map.of("type","object","properties",fields,"required",new ArrayList<>(fields.keySet()),"additionalProperties",false);
        return Map.of("type","object","properties",Map.of("sourceSupport",review),"required",List.of("sourceSupport"),"additionalProperties",false);
    }
    static JsonNode validate(JsonNode output,JsonNode input,ObjectMapper mapper) {
        var candidates=SourceFidelityResearch.input(input,mapper).path("candidates");var reviews=output.path("sourceSupport");
        if(!output.isObject()||output.size()!=1||!reviews.isObject()||reviews.size()!=candidates.size())throw invalid();
        for(var candidate:candidates) {
            var row=reviews.path(candidate.path("id").asText());var status=row.path("status");
            boolean scope=input.path("scopeComparison").asBoolean();
            if(!row.isObject()||row.size()!=(scope?4:3)||!status.isTextual()||!STATUSES.contains(status.asText())
                ||!row.path("reason").isTextual()||row.path("reason").asText().isBlank()||!row.path("sourceIds").isArray())throw invalid();
            var owned=new HashSet<String>();candidate.path("sourceIds").forEach(x->owned.add(x.asText()));
            var seen=new HashSet<String>();
            for(var ref:row.path("sourceIds"))if(!ref.isTextual()||!owned.contains(ref.asText())||!seen.add(ref.asText()))throw invalid();
            if(Set.of("supported","contradicted").contains(status.asText())&&seen.isEmpty())throw invalid();
            if(scope) {
                var comparison=row.path("comparison");
                if(!comparison.isObject()||comparison.size()!=7)throw invalid();
                for(var field:List.of("sourceId","sourceQuote","candidateQuote","sourceAction","candidateAction","sourceScope","candidateScope"))
                    if(!comparison.path(field).isTextual()||comparison.path(field).asText().isBlank())throw invalid();
                String sourceId=comparison.path("sourceId").asText();
                if(!owned.contains(sourceId))throw invalid();
                String comparisonPath="/sourceSupport/"+candidate.path("id").asText()+"/comparison/";
                if(!candidate.path("text").asText().contains(comparison.path("candidateQuote").asText()))
                    throw new ReaderValidationFailure("SOURCE_SUPPORT_QUOTE_MISMATCH",comparisonPath+"candidateQuote");
                boolean quoted=false;
                for(var passage:input.path("passages"))
                    if(passage.path("id").asText().equals(sourceId)&&passage.path("text").asText().contains(comparison.path("sourceQuote").asText()))quoted=true;
                if(!quoted)throw new ReaderValidationFailure("SOURCE_SUPPORT_QUOTE_MISMATCH",comparisonPath+"sourceQuote");
                // Exact quotations establish provenance, not correctness of the semantic fields.
            }
        }
        return reviews.deepCopy();
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("SOURCE_SUPPORT_SHAPE","/sourceSupport");}
}
