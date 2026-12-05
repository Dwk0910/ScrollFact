package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import java.util.regex.Pattern;

/** Model chooses boundaries only. Every character and source binding is restored locally. */
final class ReviewPartitionResearch {
    private record Span(String id,int end,String text) {}
    private static List<Span> spans(String text) {
        var result=new ArrayList<Span>();
        var matcher=Pattern.compile("(?U)\\S+\\s*").matcher(text);int start=0;
        while(matcher.find()) {
            result.add(new Span("w"+(result.size()+1),matcher.end(),text.substring(start,matcher.end())));
            start=matcher.end();
        }
        if(result.isEmpty()||start!=text.length())throw invalid();
        return result;
    }
    static JsonNode input(JsonNode original,ObjectMapper mapper) {
        var clean=SourceFidelityResearch.input(original,mapper);
        var data=mapper.createObjectNode();var candidates=data.putArray("candidates");
        for(var candidate:clean.path("candidates")) {
            var row=candidates.addObject().put("id",candidate.path("id").asText());
            var words=row.putArray("spans");
            for(var span:spans(candidate.path("text").asText()))words.addObject().put("id",span.id()).put("text",span.text());
        }
        return data; // Partitioning needs generated text, not answer keys or external evidence.
    }
    static Map<String,Object> schema(JsonNode original,ObjectMapper mapper) {
        var props=new LinkedHashMap<String,Object>();
        for(var candidate:SourceFidelityResearch.input(original,mapper).path("candidates")) {
            var ids=spans(candidate.path("text").asText()).stream().map(Span::id).toList();
            props.put(candidate.path("id").asText(),Map.of("type","array","minItems",1,
                "items",Map.of("type","string","enum",ids)));
        }
        var cuts=Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false);
        return Map.of("type","object","properties",Map.of("cuts",cuts),"required",List.of("cuts"),"additionalProperties",false);
    }
    static JsonNode restore(JsonNode output,JsonNode original,ObjectMapper mapper) {
        var clean=SourceFidelityResearch.input(original,mapper);var cuts=output.path("cuts");
        if(!output.isObject()||output.size()!=1||!cuts.isObject()||cuts.size()!=clean.path("candidates").size())throw invalid();
        var result=mapper.createObjectNode().put("assessment","lossless_partition_not_semantic_verification");
        var projected=clean.deepCopy();var rows=((com.fasterxml.jackson.databind.node.ObjectNode)projected).putArray("candidates");
        var mapping=result.putArray("mapping");var allIds=new HashSet<String>();
        for(var candidate:clean.path("candidates")) {
            String id=candidate.path("id").asText(),text=candidate.path("text").asText();
            var ends=new HashMap<String,Integer>();spans(text).forEach(s->ends.put(s.id(),s.end()));
            var boundaries=cuts.path(id);if(!boundaries.isArray()||boundaries.isEmpty())throw invalid();
            int start=0,index=0;
            for(var boundary:boundaries) {
                Integer end=boundary.isTextual()?ends.get(boundary.asText()):null;
                if(end==null||end<=start)throw invalid();
                String child=id+"/part"+(++index);if(!allIds.add(child))throw invalid();
                rows.addObject().put("id",child).put("text",text.substring(start,end)).set("sourceIds",candidate.path("sourceIds").deepCopy());
                mapping.addObject().put("id",child).put("parentId",id).put("startUtf16",start).put("endUtf16",end);
                start=end;
            }
            if(start!=text.length())throw invalid();
        }
        SourceFidelityResearch.input(projected,mapper);
        result.set("reviewInput",projected);return result;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("REVIEW_PARTITION","/cuts");}
}
