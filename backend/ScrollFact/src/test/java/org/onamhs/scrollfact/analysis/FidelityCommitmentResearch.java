package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Research observations of assertion strength; never an external truth judgment. */
final class FidelityCommitmentResearch {
    static final List<String> CHANGES=List.of("preserved","strengthened","weakened","other_change","unclear");
    static JsonNode schema(JsonNode base,ObjectMapper mapper) {
        var result=base.deepCopy();var item=(ObjectNode)result.at("/properties/assessments/items");
        var fields=new LinkedHashMap<String,Object>();
        for(String field:List.of("sourceId","claim","sourceCommitment","candidateCommitment","reason"))fields.put(field,Map.of("type","string"));
        fields.put("change",Map.of("type","string","enum",CHANGES));
        ((ObjectNode)item.path("properties")).set("commitmentComparisons",mapper.valueToTree(Map.of("type","array","minItems",1,"items",Map.of("type","object","properties",fields,"required",new ArrayList<>(fields.keySet()),"additionalProperties",false))));
        ((ArrayNode)item.path("required")).add("commitmentComparisons");return result;
    }
    static void validate(JsonNode rows,JsonNode input) {
        var candidates=new HashMap<String,JsonNode>();input.path("candidates").forEach(c->candidates.put(c.path("id").asText(),c));
        for(int i=0;i<rows.size();i++) {
            var candidate=candidates.get(rows.get(i).path("candidateId").asText());
            var owned=new HashSet<String>();if(candidate!=null)candidate.path("sourceIds").forEach(s->owned.add(s.asText()));
            var seen=new HashSet<String>();var comparisons=rows.get(i).path("commitmentComparisons");
            String path="/assessments/"+i+"/commitmentComparisons";
            if(!comparisons.isArray()||comparisons.isEmpty())throw invalid(path);
            for(var row:comparisons) {
                for(String field:List.of("sourceId","claim","sourceCommitment","candidateCommitment","change","reason"))
                    if(!row.path(field).isTextual()||row.path(field).asText().isBlank())throw invalid(path+"/"+field);
                String source=row.path("sourceId").asText();
                if(!owned.contains(source)||!CHANGES.contains(row.path("change").asText()))throw invalid(path);
                seen.add(source);
            }
            if(!seen.equals(owned))throw invalid(path+"/sourceId");
        }
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("REPAIR_CONTRACT",path);}
}
