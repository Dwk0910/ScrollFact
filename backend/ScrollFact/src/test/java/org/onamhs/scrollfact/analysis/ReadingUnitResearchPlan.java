package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Experimental evidence-first output; not a production API or a semantic truth validator. */
final class ReadingUnitResearchPlan {
    static Map<String,Object> schema(List<Passage> passages) {
        var ids=passages.stream().filter(p->!p.id().startsWith("comment-")&&!p.id().startsWith("image-")).map(Passage::id).toList();
        var properties=new LinkedHashMap<String,Object>();
        properties.put("endSourceId",Map.of("type","string","enum",ids));
        properties.put("readerQuestion",Map.of("type","string"));
        properties.put("sourceFacts",Map.of("type","array","minItems",1,"items",Map.of("type","object","properties",Map.of(
            "sourceId",Map.of("type","string","enum",ids),"quote",Map.of("type","string")),
            "required",List.of("sourceId","quote"),"additionalProperties",false)));
        properties.put("title",Map.of("type","string"));
        properties.put("summary",Map.of("type","string"));
        return Map.of("type","array","items",Map.of("type","object","properties",properties,
            "required",List.of("endSourceId","readerQuestion","sourceFacts","title","summary"),"additionalProperties",false));
    }
    static List<ReadingUnitContract.Unit> validate(JsonNode output,List<Passage> passages) {
        var boundaries=new ArrayList<ReadingUnitContract.Boundary>();
        for(var u:output) boundaries.add(new ReadingUnitContract.Boundary(u.path("endSourceId").asText(),u.path("title").asText(),u.path("summary").asText()));
        var units=ReadingUnitContract.fromBoundaries(boundaries,passages);
        var originals=new HashMap<String,String>();passages.forEach(p->originals.put(p.id(),p.text()));
        for(int i=0;i<units.size();i++) {
            var node=output.get(i);var unit=units.get(i);var seen=new HashSet<String>();
            if(node.path("readerQuestion").asText().isBlank()) throw new ReaderValidationFailure("UNIT_SHAPE","/readingUnits/"+i+"/readerQuestion");
            for(var fact:node.path("sourceFacts")) {
                String id=fact.path("sourceId").asText(),quote=fact.path("quote").asText();
                if(!unit.sourceIds().contains(id)||quote.isBlank()||!originals.get(id).contains(quote))
                    throw new ReaderValidationFailure("UNIT_COVERAGE","/readingUnits/"+i+"/sourceFacts");
                seen.add(id);
            }
            if(!seen.equals(new HashSet<>(unit.sourceIds()))) throw new ReaderValidationFailure("UNIT_COVERAGE","/readingUnits/"+i+"/sourceFacts");
        }
        return units;
    }
}
