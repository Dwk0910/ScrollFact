package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import java.util.regex.Pattern;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research-only replacements inside an immutable sentence. Not a semantic validator. */
final class NarrativeEditSpans {
    record Token(int index,String text,int start,int end) {}
    record Change(int start,int end,String text) {}
    static List<Token> tokens(String text) {
        var result=new ArrayList<Token>();
        var matcher=Pattern.compile("\\S+",Pattern.UNICODE_CHARACTER_CLASS).matcher(text);
        while(matcher.find())result.add(new Token(result.size(),matcher.group(),matcher.start(),matcher.end()));
        return result;
    }
    static Map<String,Object> input(JsonNode input,List<Passage> passages) {
        if(input.path("appendOnlyEdits").asBoolean())throw invalid();
        var data=new LinkedHashMap<>(NarrativeEditTargets.input(input,passages));
        var rows=new LinkedHashMap<String,Object>();
        NarrativeEditTargets.targets(input,passages).forEach((id,target)->rows.put(id,
            input.path("compactEditTokenTable").asBoolean()
                ?tokens(target.text()).stream().map(Token::text).toList()
                :tokens(target.text()).stream().map(t->Map.of("index",t.index(),"text",t.text())).toList()));
        data.put("editTokenIndices",rows);return data;
    }
    static JsonNode schema(JsonNode input,List<Passage> passages,ObjectMapper mapper) {
        if(input.path("appendOnlyEdits").asBoolean())throw invalid();
        var result=NarrativeHintReferences.schema(NarrativeEditTargets.schema(input,passages,mapper),input,passages,mapper);
        var item=(ObjectNode)result.at("/properties/edits/items");var props=(ObjectNode)item.path("properties");
        props.remove("newText");
        var replacement=Map.of("type","object","properties",Map.of(
            "startToken",Map.of("type","integer","minimum",0),
            "endToken",Map.of("type","integer","minimum",0),
            "text",Map.of("type","string")),"required",List.of("startToken","endToken","text"),"additionalProperties",false);
        props.set("replacements",mapper.valueToTree(Map.of("type","array","minItems",1,"items",replacement)));
        var required=item.putArray("required");props.fieldNames().forEachRemaining(required::add);return result;
    }
    static JsonNode restore(JsonNode output,JsonNode input,List<Passage> passages) {
        if(input.path("appendOnlyEdits").asBoolean()||!output.isObject()||!output.path("edits").isArray())throw invalid();
        var targets=NarrativeEditTargets.targets(input,passages);var seen=new HashSet<String>();JsonNode result=output.deepCopy();
        for(var edit:result.path("edits")) {
            var fields=new HashSet<String>();edit.fieldNames().forEachRemaining(fields::add);
            if(!fields.equals(Set.of("paragraphId","sourceId","sourceQuote","issue","targetId","replacements")))throw invalid();
            for(String key:List.of("paragraphId","sourceId","sourceQuote","issue","targetId"))if(!edit.path(key).isTextual())throw invalid();
            String id=edit.path("targetId").asText();var target=targets.get(id);
            if(target==null||!seen.add(id)||!target.paragraphId().equals(edit.path("paragraphId").asText()))throw invalid();
            var rows=edit.path("replacements");if(!rows.isArray()||rows.isEmpty())throw invalid();
            var tokens=tokens(target.text());var changes=new ArrayList<Change>();
            for(var row:rows) {
                var keys=new HashSet<String>();row.fieldNames().forEachRemaining(keys::add);
                if(!keys.equals(Set.of("startToken","endToken","text"))||!row.path("text").isTextual())throw invalid();
                for(String key:List.of("startToken","endToken"))if(!row.path(key).isIntegralNumber()||!row.path(key).canConvertToInt())throw invalid();
                int start=row.path("startToken").asInt(),end=row.path("endToken").asInt();
                if(start<0||end<start||end>=tokens.size())throw invalid();
                changes.add(new Change(tokens.get(start).start(),tokens.get(end).end(),row.path("text").asText()));
            }
            changes.sort(Comparator.comparingInt(Change::start));int cursor=0;var revised=new StringBuilder();
            for(var change:changes) {
                if(change.start()<cursor)throw invalid();
                revised.append(target.text(),cursor,change.start()).append(change.text());cursor=change.end();
            }
            revised.append(target.text(),cursor,target.text().length());
            var node=(ObjectNode)edit;node.remove("replacements");node.put("newText",revised.toString());
        }
        // Caller restores hint receipts, sentence references, then applies all existing checks.
        return result;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("EDIT_SPAN_REFERENCE","/edits");}
}
