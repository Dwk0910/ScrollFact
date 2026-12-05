package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Research evidence transport; source ownership and exact text, not semantic certification. */
final class FidelityEvidenceReferences {
    static JsonNode schema(ObjectMapper mapper,boolean relations) {
        var schema=mapper.valueToTree(SourceFidelityResearch.schema(relations,true));
        var item=(ObjectNode)schema.at("/properties/assessments/items/properties/evidence/items");
        var props=(ObjectNode)item.path("properties");props.remove(List.of("sourceQuote","candidateQuote"));
        item.set("required",mapper.valueToTree(List.of("sourceId")));
        return schema;
    }
    static JsonNode restore(JsonNode output,JsonNode input,ObjectMapper mapper) {
        // Validate input ownership before constructing any evidence.
        var clean=SourceFidelityResearch.input(input,mapper);
        var sources=new HashMap<String,String>();clean.path("passages").forEach(p->sources.put(p.path("id").asText(),p.path("text").asText()));
        var candidates=new HashMap<String,JsonNode>();clean.path("candidates").forEach(c->candidates.put(c.path("id").asText(),c));
        var result=output.deepCopy();var rows=result.path("assessments");
        if(!rows.isArray())throw invalid("/assessments");
        for(int i=0;i<rows.size();i++) {
            var row=rows.get(i);var candidate=candidates.get(row.path("candidateId").asText());
            String path="/assessments/"+i;
            if(candidate==null)throw invalid(path+"/candidateId");
            var owned=new HashSet<String>();candidate.path("sourceIds").forEach(id->owned.add(id.asText()));
            var entries=row.path("evidence");var seen=new HashSet<String>();
            if(!entries.isArray()||entries.isEmpty())throw invalid(path+"/evidence");
            for(int j=0;j<entries.size();j++) {
                var entry=entries.get(j);String id=entry.path("sourceId").asText(),ep=path+"/evidence/"+j;
                if(!entry.isObject()||entry.size()!=1||!entry.path("sourceId").isTextual()||!owned.contains(id)||!seen.add(id))throw invalid(ep);
                ((ObjectNode)entry).put("sourceQuote",sources.get(id)).put("candidateQuote",candidate.path("text").asText());
            }
        }
        SourceFidelityResearch.validate(result,input,true);
        return result;
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("REPAIR_CONTRACT",path);}
}
