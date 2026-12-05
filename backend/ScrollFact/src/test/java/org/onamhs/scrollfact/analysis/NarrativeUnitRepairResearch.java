package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Repairs invalid unit coverage without rewriting already validated neighboring units. */
final class NarrativeUnitRepairResearch {
    private static final ObjectMapper MAPPER=new ObjectMapper();
    static List<String> targets(JsonNode input,List<Passage> passages) {
        var ranges=GroupedReadingResearch.ranges(input,passages);var draft=input.path("draft");
        if(!draft.isObject()) throw invalid();
        var ids=ranges.stream().map(ReadingUnitContract.Unit::id).toList();
        var fields=draft.fieldNames();while(fields.hasNext()) if(!ids.contains(fields.next())) throw invalid();
        var invalid=new ArrayList<String>();
        for(var range:ranges) {
            var localInput=MAPPER.valueToTree(Map.of("preparedUnits",List.of(Map.of("endSourceId",range.sourceIds().get(range.sourceIds().size()-1)))));
            var localPassages=passages.stream().filter(p->range.sourceIds().contains(p.id())).toList();
            var localOutput=MAPPER.createObjectNode().set("reading-unit-1",draft.path(range.id()));
            try {NarrativeReadingResearch.validate(localOutput,localInput,localPassages);}
            catch(ReaderValidationFailure failure) {invalid.add(range.id());}
        }
        return List.copyOf(invalid);
    }
    static Map<String,Object> input(JsonNode input,List<Passage> passages) {
        var data=new LinkedHashMap<>(GroupedReadingResearch.input(input,passages));
        data.put("repairTargets",targets(input,passages));return data;
    }
    static JsonNode schema(JsonNode input,List<Passage> passages) {
        var targets=targets(input,passages);if(targets.isEmpty()) throw invalid();
        ObjectNode unitSchema=MAPPER.valueToTree(NarrativeReadingResearch.schema(input,passages));
        var properties=(ObjectNode)unitSchema.path("properties");
        var names=new ArrayList<String>();properties.fieldNames().forEachRemaining(names::add);
        for(String name:names) if(!targets.contains(name)) properties.remove(name);
        unitSchema.set("required",MAPPER.valueToTree(targets));
        return MAPPER.valueToTree(Map.of("type","object","properties",Map.of("readingUnits",unitSchema),"required",List.of("readingUnits"),"additionalProperties",false));
    }
    static JsonNode apply(JsonNode output,JsonNode input,List<Passage> passages) {
        var targets=targets(input,passages);var replacements=output.path("readingUnits");
        if(!replacements.isObject()||replacements.size()!=targets.size()||targets.isEmpty()) throw invalid();
        ObjectNode merged=input.path("draft").deepCopy();
        for(String target:targets) {
            if(!replacements.has(target)) throw invalid();
            merged.set(target,replacements.path(target).deepCopy());
        }
        NarrativeReadingResearch.validate(merged,input,passages);return merged;
    }
    private static ReaderValidationFailure invalid() {return new ReaderValidationFailure("REPAIR_CONTRACT","/readingUnits");}
}
