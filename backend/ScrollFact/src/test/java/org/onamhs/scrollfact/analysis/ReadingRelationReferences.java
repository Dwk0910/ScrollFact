package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Research only: source-owned ranges for cross-passage context links, not semantic verification. */
final class ReadingRelationReferences {
    static JsonNode input(JsonNode input,ObjectMapper mapper) { return input(input,mapper,false); }
    static JsonNode input(JsonNode input,ObjectMapper mapper,boolean wholePassages) { return input(input,mapper,wholePassages,false); }
    static List<PositionPairReferences.Span> spans(String id,String text,boolean words) {
        if(!words)return PositionPairReferences.spans(id,text);
        var spans=new ArrayList<PositionPairReferences.Span>();
        var matcher=java.util.regex.Pattern.compile("(?U)\\S+\\s*").matcher(text);int start=0;
        while(matcher.find()) {
            int end=matcher.end();spans.add(new PositionPairReferences.Span(id+"/w"+(spans.size()+1),start,end,text.substring(start,end)));start=end;
        }
        return spans;
    }
    static JsonNode input(JsonNode input,ObjectMapper mapper,boolean wholePassages,boolean words) {
        if(wholePassages&&words)throw invalid("/referenceMode");
        var clean=ReadingRelationsResearch.input(input,mapper);
        if(wholePassages)return clean;
        for(var p:clean.path("passages")) {
            var row=(ObjectNode)p;String text=row.remove("text").asText();
            var spans=row.putArray("sourceSpans");
            for(var span:spans(row.path("id").asText(),text,words))
                spans.addObject().put("id",span.id()).put("text",span.text());
        }
        return clean;
    }
    static JsonNode schema(ObjectMapper mapper) { return schema(mapper,false); }
    static JsonNode schema(ObjectMapper mapper,boolean wholePassages) {
        var schema=mapper.valueToTree(ReadingRelationsResearch.schema());
        for(String side:List.of("left","right")) {
            var ref=(ObjectNode)schema.at("/properties/relations/items/properties/"+side);
            var fields=(ObjectNode)ref.path("properties");fields.remove("quote");
            if(wholePassages) {ref.set("required",mapper.valueToTree(List.of("sourceId")));continue;}
            fields.putObject("startRef").put("type","string");
            fields.putObject("endRef").put("type","string");
            ref.set("required",mapper.valueToTree(List.of("sourceId","startRef","endRef")));
        }
        return schema;
    }
    static JsonNode restore(JsonNode output,JsonNode input,ObjectMapper mapper) { return restore(output,input,mapper,false); }
    static JsonNode restore(JsonNode output,JsonNode input,ObjectMapper mapper,boolean wholePassages) { return restore(output,input,mapper,wholePassages,false); }
    static JsonNode restore(JsonNode output,JsonNode input,ObjectMapper mapper,boolean wholePassages,boolean words) {
        if(wholePassages&&words)throw invalid("/referenceMode");
        // Validate unique input IDs before constructing any source lookup.
        var clean=ReadingRelationsResearch.input(input,mapper);
        var originals=new HashMap<String,String>();
        clean.path("passages").forEach(p->originals.put(p.path("id").asText(),p.path("text").asText()));
        var restored=output.deepCopy();var rows=restored.path("relations");
        if(!restored.isObject()||restored.size()!=1||!rows.isArray())throw invalid("/relations");
        for(int i=0;i<rows.size();i++) {
            var row=rows.get(i);String path="/relations/"+i;
            if(!row.isObject()||row.size()!=3)throw invalid(path);
            for(String side:List.of("left","right")) {
                if(!(row.path(side) instanceof ObjectNode ref)||ref.size()!=(wholePassages?1:3))throw invalid(path+"/"+side);
                for(String field:wholePassages?List.of("sourceId"):List.of("sourceId","startRef","endRef"))
                    if(!ref.path(field).isTextual())throw invalid(path+"/"+side+"/"+field);
                String id=ref.path("sourceId").asText(),text=originals.get(id);
                if(text==null)throw invalid(path+"/"+side+"/sourceId");
                if(wholePassages) {ref.put("quote",text);continue;}
                var byId=new HashMap<String,PositionPairReferences.Span>();
                spans(id,text,words).forEach(s->byId.put(s.id(),s));
                var start=byId.get(ref.path("startRef").asText());var end=byId.get(ref.path("endRef").asText());
                if(start==null||end==null||start.start()>end.start())throw invalid(path+"/"+side+"/refs");
                ref.remove(List.of("startRef","endRef"));ref.put("quote",text.substring(start.start(),end.end()));
            }
        }
        return ReadingRelationsResearch.validate(restored,input);
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("CONTEXT_REFERENCE",path);}
}
