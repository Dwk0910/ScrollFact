package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.text.BreakIterator;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Copy-free draft citations, following the same principle as production quoteRef. */
final class SourceReviewReferences {
    static Map<String,Map<String,String>> references(JsonNode input,List<Passage> passages) {
        var result=new LinkedHashMap<String,Map<String,String>>();
        for(var entry:NarrativeRevisionResearch.targets(input,passages).entrySet()) {
            String text=entry.getValue().paragraph().path("text").asText();var refs=new LinkedHashMap<String,String>();refs.put("all",text);
            var iterator=BreakIterator.getSentenceInstance(Locale.KOREAN);iterator.setText(text);int start=iterator.first(),number=0;
            for(int end=iterator.next();end!=BreakIterator.DONE;start=end,end=iterator.next()) {
                String sentence=text.substring(start,end);if(!sentence.isBlank()) refs.put("s"+(++number),sentence);
            }
            result.put(entry.getKey(),refs);
        }
        return result;
    }
    static Map<String,Object> input(JsonNode input,List<Passage> passages) {
        var data=new LinkedHashMap<>(NarrativeEditResearch.input(input,passages));data.put("draftReferences",references(input,passages));return data;
    }
    static JsonNode schema(JsonNode input,List<Passage> passages) {
        var mapper=new ObjectMapper();var schema=mapper.valueToTree(SourceReviewResearch.schema(input,passages));
        var refs=new LinkedHashSet<String>();references(input,passages).values().forEach(m->refs.addAll(m.keySet()));
        schema.at("/properties/judgments/properties").forEach(row->{
            var match=(ObjectNode)row.at("/properties/matches/items");var props=(ObjectNode)match.path("properties");props.remove("quote");
            props.set("quoteRef",mapper.valueToTree(Map.of("type","string","enum",refs)));
            match.set("required",mapper.valueToTree(List.of("paragraphId","quoteRef")));
        });
        return schema;
    }
    static JsonNode apply(JsonNode output,JsonNode input,List<Passage> passages) {
        JsonNode restored=output.deepCopy();var references=references(input,passages);
        for(var row:restored.path("judgments")) for(var match:row.path("matches")) {
            var refs=references.get(match.path("paragraphId").asText());String quote=refs==null?null:refs.get(match.path("quoteRef").asText());
            if(!(match instanceof ObjectNode node)||quote==null||match.has("quote")) throw new ReaderValidationFailure("REPAIR_CONTRACT","/judgments/matches");
            node.remove("quoteRef");node.put("quote",quote);
        }
        return SourceReviewResearch.apply(restored,input,passages);
    }
}
