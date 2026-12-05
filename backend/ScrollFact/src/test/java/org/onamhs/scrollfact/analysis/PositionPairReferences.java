package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Research-only immutable source references. Original whitespace is restored by the server. */
final class PositionPairReferences {
    record Span(String id,int start,int end,String text) {}
    static List<Span> spans(String prefix,String text) {
        var result=new ArrayList<Span>();int start=0;
        while(start<text.length()) {
            int newline=text.indexOf('\n',start),end=newline<0?text.length():newline+1;
            String part=text.substring(start,end);
            if(!part.isBlank())result.add(new Span(prefix+"/"+(result.size()+1),start,end,part));
            start=end;
        }
        return List.copyOf(result);
    }
    static JsonNode input(JsonNode input,ObjectMapper mapper) {
        var clean=PositionPairResearch.input(input,mapper);
        for(var pair:clean.path("pairs"))for(String side:List.of("left","right")) {
            var row=(ObjectNode)pair.path(side);String text=row.remove("quote").asText();
            var refs=row.putArray("sourceSpans");
            for(var span:spans(pair.path("id").asText()+"/"+side,text))refs.addObject().put("id",span.id()).put("text",span.text());
        }
        return clean;
    }
    static JsonNode schema(ObjectMapper mapper) {
        var schema=(ObjectNode)mapper.valueToTree(PositionPairResearch.schema());
        var row=(ObjectNode)schema.at("/properties/decisions/items");var fields=(ObjectNode)row.path("properties");
        fields.remove(List.of("leftQuote","rightQuote"));
        for(String side:List.of("left","right"))for(String edge:List.of("StartRef","EndRef"))fields.putObject(side+edge).put("type","string");
        var required=row.putArray("required");fields.fieldNames().forEachRemaining(required::add);
        return schema;
    }
    static JsonNode restore(JsonNode output,JsonNode input,ObjectMapper mapper) {
        var originals=new HashMap<String,JsonNode>();for(var pair:input.path("pairs"))originals.put(pair.path("id").asText(),pair);
        var restored=output.deepCopy();var rows=restored.path("decisions");
        if(!rows.isArray())throw invalid("/decisions");
        for(int i=0;i<rows.size();i++) {
            if(!rows.get(i).isObject())throw invalid("/decisions/"+i);
            var row=(ObjectNode)rows.get(i);String id=row.path("pairId").asText();var pair=originals.get(id);
            if(pair==null)throw invalid("/decisions/"+i+"/pairId");
            for(String side:List.of("left","right")) {
                String text=pair.path(side).path("quote").asText();var spans=spans(id+"/"+side,text);var byId=new HashMap<String,Span>();for(var span:spans)byId.put(span.id(),span);
                var start=byId.get(row.path(side+"StartRef").asText());var end=byId.get(row.path(side+"EndRef").asText());
                if(start==null||end==null||start.start()>end.start())throw invalid("/decisions/"+i+"/"+side+"Refs");
                row.remove(List.of(side+"StartRef",side+"EndRef"));row.put(side+"Quote",text.substring(start.start(),end.end()));
            }
        }
        return PositionPairResearch.validate(restored,input);
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("INVALID_PERSPECTIVE",path);}
}
