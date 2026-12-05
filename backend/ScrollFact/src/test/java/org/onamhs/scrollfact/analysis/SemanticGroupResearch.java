package org.onamhs.scrollfact.analysis;

import java.util.*;
import com.fasterxml.jackson.databind.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research alternative: semantic ownership need not be a contiguous interval in the original DOM. */
final class SemanticGroupResearch {
    record Draft(List<String> sourceIds,String title,List<ReadingNarrative.Paragraph> paragraphs) {}
    static Map<String,Object> schema() {
        var ids=Map.of("type","array","items",Map.of("type","string"));
        var paragraph=object("sourceIds",ids,"text",Map.of("type","string"));
        var unit=object("sourceIds",ids,"title",Map.of("type","string"),"paragraphs",Map.of("type","array","items",paragraph));
        return object("readingUnits",Map.of("type","array","items",unit));
    }
    private static Map<String,Object> object(Object... fields) {
        var props=new LinkedHashMap<String,Object>();
        for(int i=0;i<fields.length;i+=2)props.put((String)fields[i],fields[i+1]);
        return Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false);
    }
    static List<ReadingNarrative.Unit> validate(JsonNode output,EvaluationInput input,ObjectMapper mapper) throws Exception {
        if(!output.isObject()||output.size()!=1||!output.path("readingUnits").isArray())throw invalid();
        var originals=new LinkedHashSet<String>();
        for(var passage:ReadingNarrative.body(input.passages()))if(!originals.add(passage.id()))throw invalid();
        var seen=new HashSet<String>();var units=new ArrayList<ReadingNarrative.Unit>();
        for(var node:output.path("readingUnits")) {
            var draft=mapper.treeToValue(node,Draft.class);
            if(draft.sourceIds()==null||draft.sourceIds().isEmpty()||draft.title()==null||draft.title().isBlank()
                ||draft.paragraphs()==null||draft.paragraphs().isEmpty())throw invalid();
            var owned=new HashSet<String>();
            for(String id:draft.sourceIds())if(!originals.contains(id)||!owned.add(id)||!seen.add(id))throw invalid();
            var covered=new HashSet<String>();var paragraphs=new ArrayList<ReadingNarrative.Paragraph>();
            for(var paragraph:draft.paragraphs()) {
                if(paragraph==null||paragraph.sourceIds()==null||paragraph.sourceIds().isEmpty()||paragraph.text()==null||paragraph.text().isBlank())throw invalid();
                var local=new HashSet<String>();
                for(String id:paragraph.sourceIds())if(!owned.contains(id)||!local.add(id))throw invalid();
                covered.addAll(local);
                paragraphs.add(new ReadingNarrative.Paragraph(originals.stream().filter(local::contains).toList(),paragraph.text()));
            }
            if(!covered.equals(owned))throw invalid();
            units.add(new ReadingNarrative.Unit("reading-unit-"+(units.size()+1),originals.stream().filter(owned::contains).toList(),draft.title(),List.copyOf(paragraphs)));
        }
        if(!seen.equals(originals))throw invalid();
        return List.copyOf(units);
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("UNIT_COVERAGE","/readingUnits/semanticOwnership");}
}
