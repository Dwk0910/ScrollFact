package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research-only paragraph attribution. References establish location, not semantic entailment. */
final class NarrativeReadingResearch {
    static Map<String,Object> schema(JsonNode input,List<Passage> passages) {
        var properties=new LinkedHashMap<String,Object>();
        for(var range:GroupedReadingResearch.ranges(input,passages)) {
            var paragraph=Map.of("type","object","properties",Map.of(
                "sourceIds",Map.of("type","array","minItems",1,"items",Map.of("type","string","enum",range.sourceIds())),
                "text",Map.of("type","string")),"required",List.of("sourceIds","text"),"additionalProperties",false);
            properties.put(range.id(),Map.of("type","object","properties",Map.of(
                "title",Map.of("type","string"),"paragraphs",Map.of("type","array","minItems",1,"items",paragraph)),
                "required",List.of("title","paragraphs"),"additionalProperties",false));
        }
        return Map.of("type","object","properties",properties,"required",new ArrayList<>(properties.keySet()),"additionalProperties",false);
    }
    static List<ReadingUnitContract.Unit> validate(JsonNode output,JsonNode input,List<Passage> passages) {
        var ranges=GroupedReadingResearch.ranges(input,passages);var drafts=new ArrayList<ReadingUnitContract.Draft>();
        if(!output.isObject()||output.size()!=ranges.size()) throw invalid("UNIT_COVERAGE","/readingUnits");
        for(var range:ranges) {
            var unit=output.path(range.id());var paragraphs=unit.path("paragraphs");var seen=new HashSet<String>();var text=new ArrayList<String>();
            if(!paragraphs.isArray()||paragraphs.isEmpty()) throw invalid("UNIT_SHAPE","/readingUnits/paragraphs");
            for(var paragraph:paragraphs) {
                var refs=paragraph.path("sourceIds");var sentence=paragraph.path("text");
                if(!refs.isArray()||refs.isEmpty()||!sentence.isTextual()||sentence.asText().isBlank()) throw invalid("UNIT_SHAPE","/readingUnits/paragraphs");
                var local=new HashSet<String>();
                for(var ref:refs) {
                    if(!ref.isTextual()||!range.sourceIds().contains(ref.asText())||!local.add(ref.asText())) throw invalid("UNIT_COVERAGE","/readingUnits/paragraphs/sourceIds");
                    seen.add(ref.asText());
                }
                text.add(sentence.asText());
            }
            if(!seen.equals(new HashSet<>(range.sourceIds()))) throw invalid("UNIT_COVERAGE","/readingUnits/paragraphs/sourceIds");
            drafts.add(new ReadingUnitContract.Draft(range.sourceIds(),unit.path("title").asText(),String.join("\n\n",text)));
        }
        return ReadingUnitContract.validate(drafts,passages);
    }
    private static ReaderValidationFailure invalid(String code,String path) {return new ReaderValidationFailure(code,path);}
}
