package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Selected list lines are copied locally. Selection/completeness and generated prose remain unverified. */
final class NarrativeLineDetailsResearch {
    static Map<String,Map<String,Object>> catalog(List<Passage> passages) {
        var result=new LinkedHashMap<String,Map<String,Object>>();
        for(var p:ReadingNarrative.body(passages))for(var line:SourceLineLayoutResearch.lines(p.text())) {
            if(!line.get("marker").equals("list_marker"))continue;
            var row=new LinkedHashMap<String,Object>(line);row.put("sourceId",p.id());result.put("line-"+(result.size()+1),row);
        }
        return result;
    }
    static JsonNode schema(JsonNode base,List<Passage> passages,ObjectMapper mapper) {
        var result=base.deepCopy();var p=(ObjectNode)result.at("/properties/readingUnits/items/properties/paragraphs/items");
        var refs=((ObjectNode)p.path("properties")).putObject("lineRefs").put("type","array");
        var item=refs.putObject("items").put("type","string");var ids=catalog(passages).keySet();
        if(ids.isEmpty())refs.put("maxItems",0);else item.set("enum",mapper.valueToTree(ids));
        ((ArrayNode)p.path("required")).add("lineRefs");return result;
    }
    static JsonNode restore(JsonNode output,List<Passage> passages,ObjectMapper mapper) {
        var result=output.deepCopy();var catalog=catalog(passages);var seen=new HashSet<String>();
        if(!result.path("readingUnits").isArray())throw invalid();
        for(var unit:result.path("readingUnits")) {
            if(!unit.isObject()||!unit.path("paragraphs").isArray()||!unit.path("sourceIds").isArray())throw invalid();
            var owned=new HashSet<String>();unit.path("sourceIds").forEach(x->owned.add(x.asText()));var rows=mapper.createArrayNode();
            for(var p:unit.path("paragraphs")) {
                if(!p.isObject()||!p.path("lineRefs").isArray())throw invalid();
                var lead=(ObjectNode)p.deepCopy();lead.remove("lineRefs");rows.add(lead);
                for(var ref:p.path("lineRefs")) {
                    if(!ref.isTextual()||!catalog.containsKey(ref.asText())||!seen.add(ref.asText()))throw invalid();
                    var line=catalog.get(ref.asText());String source=(String)line.get("sourceId");if(!owned.contains(source))throw invalid();
                    var row=rows.addObject();row.putArray("sourceIds").add(source);row.put("text",((String)line.get("raw")).stripTrailing());
                }
            }
            ((ObjectNode)unit).set("paragraphs",rows);
        }
        return result;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("UNIT_SHAPE","/lineRefs");}
}
