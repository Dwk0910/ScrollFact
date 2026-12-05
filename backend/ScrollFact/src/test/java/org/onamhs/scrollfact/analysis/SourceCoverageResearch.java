package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Research only: coverage evidence is separate from fidelity and external verification. */
final class SourceCoverageResearch {
    static Object schema() {
        var string=Map.of("type","string");
        var item=object("sourceId",string,"sourceQuote",string,"draftQuote",string,"coverage",Map.of("type","string","enum",List.of("represented","missing","unclear")),"reason",string);
        var row=object("candidateId",string,"items",Map.of("type","array","items",item));
        return object("assessments",Map.of("type","array","items",row));
    }
    static JsonNode validate(JsonNode output,JsonNode input,ObjectMapper mapper) {
        var clean=SourceFidelityResearch.input(input,mapper);var candidates=new LinkedHashMap<String,JsonNode>();
        clean.path("candidates").forEach(c->candidates.put(c.path("id").asText(),c));
        var sources=new HashMap<String,String>();clean.path("passages").forEach(p->sources.put(p.path("id").asText(),p.path("text").asText()));
        if(!output.isObject()||output.size()!=1||!output.path("assessments").isArray())throw invalid("/assessments");
        var seen=new HashSet<String>();
        for(int i=0;i<output.path("assessments").size();i++) {
            var row=output.path("assessments").get(i);String path="/assessments/"+i,id=row.path("candidateId").asText();
            var candidate=candidates.get(id);
            if(!row.isObject()||row.size()!=2||!row.path("candidateId").isTextual()||candidate==null||!seen.add(id)||!row.path("items").isArray())throw invalid(path);
            var allowed=new HashSet<String>();candidate.path("sourceIds").forEach(x->allowed.add(x.asText()));
            var covered=new HashSet<String>();var unique=new HashSet<List<String>>();
            for(int j=0;j<row.path("items").size();j++) {
                var item=row.path("items").get(j);String loc=path+"/items/"+j;
                if(!item.isObject()||item.size()!=5)throw invalid(loc);
                for(var field:List.of("sourceId","sourceQuote","draftQuote","coverage","reason"))if(!item.path(field).isTextual())throw invalid(loc+"/"+field);
                String sid=item.path("sourceId").asText(),quote=item.path("sourceQuote").asText(),draft=item.path("draftQuote").asText(),state=item.path("coverage").asText();
                if(!allowed.contains(sid)||quote.isBlank()||!sources.get(sid).contains(quote)||!unique.add(List.of(sid,quote))||item.path("reason").asText().isBlank())throw invalid(loc);
                if(!Set.of("represented","missing","unclear").contains(state))throw invalid(loc+"/coverage");
                if(state.equals("represented")&&draft.isBlank())throw invalid(loc+"/draftQuote");
                // Missing qualifiers may have a related but incomplete draft expression.
                if(!draft.isEmpty()&&!candidate.path("text").asText().contains(draft))throw invalid(loc+"/draftQuote");
                covered.add(sid);
            }
            if(!covered.equals(allowed))throw invalid(path+"/sourceCoverage");
        }
        if(!seen.equals(candidates.keySet()))throw invalid("/assessments/candidateCoverage");
        return output.path("assessments").deepCopy();
    }
    private static Object object(Object... fields) {
        var props=new LinkedHashMap<String,Object>();for(int i=0;i<fields.length;i+=2)props.put((String)fields[i],fields[i+1]);
        return Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false);
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("SOURCE_COVERAGE_CONTRACT",path);}
}
