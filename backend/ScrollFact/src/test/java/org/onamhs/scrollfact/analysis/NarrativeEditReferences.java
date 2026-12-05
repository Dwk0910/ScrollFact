package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
/** Research transport. The existing edit validator still enforces target/source bounds and offsets. */
final class NarrativeEditReferences {
    static JsonNode schema(JsonNode input,List<Passage> passages,ObjectMapper mapper) {
        return withoutSourceQuote(mapper.valueToTree(NarrativeEditResearch.schema(input,passages)));
    }
    static JsonNode withoutSourceQuote(JsonNode base) {
        var schema=(ObjectNode)base.deepCopy();
        var item=(ObjectNode)schema.at("/properties/edits/items");
        var properties=(ObjectNode)item.path("properties");properties.remove("sourceQuote");
        var required=item.putArray("required");properties.fieldNames().forEachRemaining(required::add);
        return schema;
    }
    static JsonNode restore(JsonNode output,List<Passage> passages) {
        return restore(output,passages,false,false);
    }
    static JsonNode restore(JsonNode output,List<Passage> passages,boolean targetReferences,boolean appendOnly) {
        if(!output.isObject()||output.size()!=1||!output.path("edits").isArray())throw invalid("/edits");
        var sources=new HashMap<String,String>();
        for(var p:passages)if(sources.putIfAbsent(p.id(),p.text())!=null)throw invalid("/passages");
        var result=output.deepCopy();
        for(int i=0;i<result.path("edits").size();i++) {
            var row=result.path("edits").get(i);String path="/edits/"+i;
            var fields=new HashSet<String>();row.fieldNames().forEachRemaining(fields::add);
            if(!row.isObject()||!fields.equals(Set.of("paragraphId","sourceId","issue",targetReferences?"targetId":"oldText",appendOnly?"addition":"newText")))throw invalid(path);
            for(var f:fields)if(!row.path(f).isTextual())throw invalid(path+"/"+f);
            String text=sources.get(row.path("sourceId").asText());
            if(text==null||text.isBlank())throw invalid(path+"/sourceId");
            ((ObjectNode)row).put("sourceQuote",text);
        }
        return result;
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("EDIT_SOURCE_REFERENCES",path);}
}
