package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.regex.Pattern;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research-only sentence references. Text is restored exactly, never fuzzy matched. */
final class NarrativeEditTargets {
    record Target(String paragraphId, String text) {}
    static Map<String,Target> targets(JsonNode input,List<Passage> passages) {
        var result=new LinkedHashMap<String,Target>();
        NarrativeRevisionResearch.targets(input,passages).forEach((id,target)->{
            String text=target.paragraph().path("text").asText();
            // Bounded editable spans, not semantic paragraph boundaries. Decimal dots
            // without following whitespace remain intact; the original whitespace is never edited.
            var boundaries=Pattern.compile("[.!?。！？](?=\\s|$)|\\R").matcher(text);
            int start=0,number=0;
            while(boundaries.find()) {
                String sentence=text.substring(start,boundaries.end()).strip();start=boundaries.end();
                if(!sentence.isBlank())result.put(id+":sentence-"+(++number),new Target(id,sentence));
            }
            String rest=text.substring(start).strip();
            if(!rest.isBlank())result.put(id+":sentence-"+(++number),new Target(id,rest));
        });
        return result;
    }
    static Map<String,Object> input(JsonNode input,List<Passage> passages) {
        var data=new LinkedHashMap<>(NarrativeEditResearch.input(input,passages));
        data.put("editTargets",targets(input,passages));return data;
    }
    static JsonNode schema(JsonNode input,List<Passage> passages,ObjectMapper mapper) {
        var schema=(ObjectNode)mapper.valueToTree(NarrativeEditResearch.schema(input,passages));
        var item=(ObjectNode)schema.at("/properties/edits/items");
        var props=(ObjectNode)item.path("properties");props.remove("oldText");
        if(input.path("appendOnlyEdits").asBoolean()){props.remove("newText");props.set("addition",mapper.valueToTree(Map.of("type","string")));}
        props.set("targetId",mapper.valueToTree(Map.of("type","string","enum",new ArrayList<>(targets(input,passages).keySet()))));
        var required=item.putArray("required");props.fieldNames().forEachRemaining(required::add);
        return schema;
    }
    static JsonNode restore(JsonNode output,JsonNode input,List<Passage> passages) {
        if(!output.isObject()||!output.path("edits").isArray())throw invalid();
        var targets=targets(input,passages);var result=output.deepCopy();var seen=new HashSet<String>();
        boolean appendOnly=input.path("appendOnlyEdits").asBoolean();
        for(var edit:result.path("edits")) {
            var fields=new HashSet<String>();edit.fieldNames().forEachRemaining(fields::add);
            if(!fields.equals(Set.of("paragraphId","sourceId","sourceQuote","issue","targetId",appendOnly?"addition":"newText")))throw invalid();
            for(var field:fields)if(!edit.path(field).isTextual())throw invalid();
            String id=edit.path("targetId").asText();var target=targets.get(id);
            if(target==null||!seen.add(id)||!target.paragraphId().equals(edit.path("paragraphId").asText()))throw invalid();
            var node=(ObjectNode)edit;node.remove("targetId");node.put("oldText",target.text());
            if(appendOnly){String addition=node.path("addition").asText();if(addition.isBlank())throw invalid();node.remove("addition");node.put("newText",target.text()+" "+addition.strip());}
        }
        // The caller still runs NarrativeEditResearch.apply: source ownership, exact quotes,
        // duplicate text ambiguity, overlapping edits and unchanged text remain enforced.
        return result;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("EDIT_TARGET_REFERENCE","/edits");}
}
