package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Research candidate: explicit related-source content, separate from its connection to the anchor. */
final class ContextDetailResearch {
    static final String INSTRUCTIONS = """
        이번 출력은 각 assessment에 contextDetails도 포함한다.
        contextDetails는 relatedSourceIds로 고른 각 원문마다 sourceId와 text를 하나씩 갖는다.
        text에는 그 관련 원문에서 독자가 알아야 할 내용·조건·이유를 작성자에 귀속하여 설명한다.
        현재 anchor의 내용을 대신 요약하지 않는다. 해당 관련 원문에 없는 내용은 보태지 않는다.
        explanation에는 그 내용이 현재 구절과 어떻게 이어지는지 독자가 이해할 수 있게 쓴다.
        contextDetails와 explanation을 함께 읽으면 관련 대목의 내용과 연결 이유가 드러나야 한다.
        관련 원문이 없으면 contextDetails도 빈 배열이다. 빈칸을 채우려고 연결을 만들지 않는다.
        이는 독자에게 보여줄 설명이며 추론 과정이나 분류표가 아니다. 외부 검증은 하지 않았다.
        """;

    static JsonNode schema(JsonNode input,ObjectMapper mapper)throws Exception {
        var schema=ContextObservationResearch.singleAnchorSchema(input,mapper);
        var row=(ObjectNode)schema.at("/properties/assessments/items");
        var fields=(ObjectNode)row.path("properties");
        var details=fields.putObject("contextDetails").put("type","array");
        var item=details.putObject("items").put("type","object").put("additionalProperties",false);
        var props=item.putObject("properties");
        props.set("sourceId",fields.at("/relatedSourceIds/items").deepCopy());
        props.putObject("text").put("type","string");
        item.putArray("required").add("sourceId").add("text");
        ((ArrayNode)row.path("required")).add("contextDetails");
        return schema;
    }

    static JsonNode restore(JsonNode output,JsonNode input,ObjectMapper mapper) {
        var legacy=output.deepCopy();
        if(!legacy.path("assessments").isArray())throw invalid();
        var notes=new HashMap<String,Map<String,String>>();
        for(var value:legacy.path("assessments")) {
            if(!(value instanceof ObjectNode row)||row.size()!=6)throw invalid();
            var details=row.remove("contextDetails");
            if(details==null||!details.isArray())throw invalid();
            var selected=new HashSet<String>();row.path("relatedSourceIds").forEach(id->selected.add(id.asText()));
            var bySource=new LinkedHashMap<String,String>();
            for(var detail:details) {
                if(!detail.isObject()||detail.size()!=2||!ContextObservationResearch.text(detail.path("sourceId"))
                    ||!ContextObservationResearch.text(detail.path("text")))throw invalid();
                String id=detail.path("sourceId").asText();
                if(!selected.contains(id)||bySource.putIfAbsent(id,detail.path("text").asText())!=null)throw invalid();
            }
            if(!bySource.keySet().equals(selected)||notes.putIfAbsent(row.path("sourceId").asText(),bySource)!=null)throw invalid();
        }
        var restored=ContextObservationResearch.restore(legacy,input,mapper);
        for(var row:restored.path("assessments")) {
            for(var related:row.path("related"))
                ((ObjectNode)related).put("description",notes.get(row.path("sourceId").asText()).get(related.path("sourceId").asText()));
        }
        // Exact source coverage does not prove that a generated description preserves its meaning.
        return restored;
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid context detail coverage");}
}
