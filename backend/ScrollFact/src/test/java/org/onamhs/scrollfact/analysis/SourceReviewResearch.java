package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Requires an explicit source-by-source comparison; quoted matches do not establish entailment. */
final class SourceReviewResearch {
    static Map<String,Object> schema(JsonNode input,List<Passage> passages) {
        var targetIds=new ArrayList<>(NarrativeRevisionResearch.targets(input,passages).keySet());
        var match=Map.of("type","object","properties",Map.of("paragraphId",Map.of("type","string","enum",targetIds),"quote",Map.of("type","string")),"required",List.of("paragraphId","quote"),"additionalProperties",false);
        var properties=new LinkedHashMap<String,Object>();
        properties.put("matches",Map.of("type","array","items",match));properties.put("reason",Map.of("type","string"));
        properties.put("decision",Map.of("type","string","enum",List.of("faithful","needs_edit")));
        var row=Map.of("type","object","properties",properties,"required",new ArrayList<>(properties.keySet()),"additionalProperties",false);
        var rows=new LinkedHashMap<String,Object>();
        for(var range:GroupedReadingResearch.ranges(input,passages)) for(String id:range.sourceIds()) rows.put(id,row);
        var editSchema=new ObjectMapper().valueToTree(NarrativeEditResearch.schema(input,passages)).at("/properties/edits");
        var root=new LinkedHashMap<String,Object>();
        root.put("judgments",Map.of("type","object","properties",rows,"required",new ArrayList<>(rows.keySet()),"additionalProperties",false));root.put("edits",editSchema);
        return Map.of("type","object","properties",root,"required",List.of("judgments","edits"),"additionalProperties",false);
    }
    static JsonNode apply(JsonNode output,JsonNode input,List<Passage> passages) {
        var expected=new LinkedHashSet<String>();for(var range:GroupedReadingResearch.ranges(input,passages)) expected.addAll(range.sourceIds());
        var judgments=output.path("judgments");var targets=NarrativeRevisionResearch.targets(input,passages);
        if(!judgments.isObject()||judgments.size()!=expected.size()) throw invalid();
        for(String id:expected) {
            var row=judgments.path(id);String decision=row.path("decision").asText();
            if(!Set.of("faithful","needs_edit").contains(decision)||row.path("reason").asText().isBlank()||!row.path("matches").isArray()) throw invalid();
            for(var match:row.path("matches")) {
                var target=targets.get(match.path("paragraphId").asText());String quote=match.path("quote").asText();
                if(target==null||quote.isBlank()||!target.paragraph().path("text").asText().contains(quote)) throw invalid();
            }
            if(decision.equals("faithful")&&row.path("matches").isEmpty()) throw invalid();
            if(decision.equals("needs_edit")) {
                boolean addressed=false;for(var edit:output.path("edits")) if(edit.path("sourceId").asText().equals(id)) addressed=true;
                if(!addressed) throw invalid();
            }
        }
        return NarrativeEditResearch.apply(output,input,passages);
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("REPAIR_CONTRACT","/judgments");}
}
