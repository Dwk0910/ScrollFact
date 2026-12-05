package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Forces a review response for every literal hint, without equating string absence with error. */
final class LiteralReviewResearch {
    static Map<String,ReadingUnitAudit.Hint> hints(JsonNode input,List<Passage> passages) {
        var units=NarrativeReadingResearch.validate(input.path("draft"),input,passages);
        var values=new LinkedHashMap<String,ReadingUnitAudit.Hint>();int i=0;
        for(var hint:ReadingUnitAudit.missingLiterals(units,passages)) values.put("hint-"+(++i),hint);
        return values;
    }
    static Map<String,Object> input(JsonNode input,List<Passage> passages) {
        var data=new LinkedHashMap<>(NarrativeRevisionResearch.input(input,passages));data.put("hints",hints(input,passages));return data;
    }
    static Map<String,Object> schema(JsonNode input,List<Passage> passages) {
        var decisionProps=new LinkedHashMap<String,Object>();
        decisionProps.put("reason",Map.of("type","string"));
        decisionProps.put("matchedParagraphId",Map.of("type","string"));
        decisionProps.put("matchedText",Map.of("type","string"));
        decisionProps.put("decision",Map.of("type","string","enum",List.of("equivalent","covered_elsewhere","missing")));
        var props=new LinkedHashMap<String,Object>();
        for(String id:hints(input,passages).keySet()) props.put(id,Map.of("type","object","properties",decisionProps,"required",new ArrayList<>(decisionProps.keySet()),"additionalProperties",false));
        var mapper=new ObjectMapper();var editSchema=mapper.valueToTree(NarrativeEditResearch.schema(input,passages)).at("/properties/edits");
        return Map.of("type","object","properties",Map.of("decisions",Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false),"edits",editSchema),"required",List.of("decisions","edits"),"additionalProperties",false);
    }
    static JsonNode apply(JsonNode output,JsonNode input,List<Passage> passages) {
        var hints=hints(input,passages);var decisions=output.path("decisions");var targets=NarrativeRevisionResearch.targets(input,passages);
        if(!decisions.isObject()||decisions.size()!=hints.size()) throw invalid();
        for(var entry:hints.entrySet()) {
            var decision=decisions.path(entry.getKey());String value=decision.path("decision").asText();
            if(decision.path("reason").asText().isBlank()||!Set.of("equivalent","covered_elsewhere","missing").contains(value)) throw invalid();
            if(!value.equals("missing")) {
                var target=targets.get(decision.path("matchedParagraphId").asText());String text=decision.path("matchedText").asText();
                if(target==null||text.isBlank()||!target.paragraph().path("text").asText().contains(text)) throw invalid();
            } else {
                boolean addressed=false;
                for(var edit:output.path("edits")) if(edit.path("sourceId").asText().equals(entry.getValue().sourceId())) addressed=true;
                if(!addressed) throw invalid();
            }
        }
        return NarrativeEditResearch.apply(output,input,passages);
    }
    private static ReaderValidationFailure invalid() {return new ReaderValidationFailure("REPAIR_CONTRACT","/decisions");}
}
