package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** A review may replace only named paragraphs. Unchanged text is copied, never regenerated. */
final class NarrativeRevisionResearch {
    record Target(String unitId,int index,JsonNode paragraph) {}
    static Map<String,Target> targets(JsonNode input,List<Passage> passages) {
        NarrativeReadingResearch.validate(input.path("draft"),input,passages);
        var targets=new LinkedHashMap<String,Target>();
        for(var range:GroupedReadingResearch.ranges(input,passages)) {
            var paragraphs=input.path("draft").path(range.id()).path("paragraphs");
            for(int i=0;i<paragraphs.size();i++) targets.put(range.id()+"-paragraph-"+(i+1),new Target(range.id(),i,paragraphs.get(i)));
        }
        if(input.has("reviewUnitIds")) {
            var ids=input.path("reviewUnitIds");var selected=new LinkedHashSet<String>();
            if(!ids.isArray()||ids.isEmpty())throw invalid();
            var known=new HashSet<String>();targets.values().forEach(t->known.add(t.unitId()));
            for(var id:ids) {
                if(!id.isTextual()||!known.contains(id.asText())||!selected.add(id.asText()))throw invalid();
            }
            targets.entrySet().removeIf(e->!selected.contains(e.getValue().unitId()));
        }
        return targets;
    }
    static Map<String,Object> input(JsonNode input,List<Passage> passages) {
        var data=new LinkedHashMap<>(GroupedReadingResearch.input(input,passages));
        JsonNode draft=input.path("draft").deepCopy();
        for(var entry:targets(input,passages).entrySet()) {
            var target=entry.getValue();
            ((ObjectNode)draft.path(target.unitId()).path("paragraphs").get(target.index())).put("paragraphId",entry.getKey());
        }
        data.put("draft",draft);
        if(input.has("reviewUnitIds"))data.put("reviewUnitIds",input.path("reviewUnitIds").deepCopy());
        return data;
    }
    static Map<String,Object> schema(JsonNode input,List<Passage> passages) {
        var patch=Map.of("type","object","properties",Map.of(
            "paragraphId",Map.of("type","string","enum",new ArrayList<>(targets(input,passages).keySet())),
            "sourceId",Map.of("type","string","enum",passages.stream().map(Passage::id).toList()),
            "sourceQuote",Map.of("type","string"),"issue",Map.of("type","string"),"replacementText",Map.of("type","string")),
            "required",List.of("paragraphId","sourceId","sourceQuote","issue","replacementText"),"additionalProperties",false);
        return Map.of("type","object","properties",Map.of("patches",Map.of("type","array","items",patch)),"required",List.of("patches"),"additionalProperties",false);
    }
    static JsonNode apply(JsonNode output,JsonNode input,List<Passage> passages) {
        var targets=targets(input,passages);var seen=new HashSet<String>();
        JsonNode draft=input.path("draft").deepCopy();var patches=output.path("patches");
        if(!patches.isArray()) throw invalid();
        for(var patch:patches) {
            String id=patch.path("paragraphId").asText();var target=targets.get(id);
            if(target==null||!seen.add(id)||patch.path("issue").asText().isBlank()||patch.path("replacementText").asText().isBlank()) throw invalid();
            String sourceId=patch.path("sourceId").asText(),quote=patch.path("sourceQuote").asText();
            boolean belongs=false;for(var ref:target.paragraph().path("sourceIds")) if(ref.asText().equals(sourceId)) belongs=true;
            if(!belongs||quote.isBlank()||passages.stream().noneMatch(p->p.id().equals(sourceId)&&p.text().contains(quote))) throw invalid();
            ((ObjectNode)draft.path(target.unitId()).path("paragraphs").get(target.index())).put("text",patch.path("replacementText").asText());
        }
        NarrativeReadingResearch.validate(draft,input,passages);
        return draft;
    }
    private static ReaderValidationFailure invalid() {return new ReaderValidationFailure("REPAIR_CONTRACT","/patches");}
}
