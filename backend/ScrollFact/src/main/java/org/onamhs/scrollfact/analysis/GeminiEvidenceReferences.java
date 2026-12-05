package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Exact external-source references. Location integrity does not establish entailment. */
final class GeminiEvidenceReferences {
    static final String INSTRUCTIONS="\n외부 sources는 원문을 보존한 segments로 제공됩니다. 외부 근거 evidence에는 URL이나 인용문을 새로 쓰지 말고 해당 자료의 sourceRef만 선택하세요. 서버가 원래 URL과 정확한 인용문으로 복원합니다. allRef는 해당 자료 전체입니다. 필요한 내용이 담긴 구체적인 segment를 우선 선택하세요. 참조가 존재한다는 것만으로 주장이 입증되는 것은 아닙니다. 주체·시점·대상·조건과 필수/권장의 강도가 실제로 일치하는지 따로 판단하세요.";
    private record Evidence(String url,String quote) {}
    private final Map<String,Evidence> references=new LinkedHashMap<>();
    private final List<Map<String,Object>> documents=new ArrayList<>();
    GeminiEvidenceReferences(EvaluationInput input) {
        var byUrl=new LinkedHashMap<String,SourceDocument>();
        input.sources().stream().filter(SourceDocument::available).forEach(s->byUrl.put(s.url(),s));
        int index=0;
        for(var source:byUrl.values()) {
            String id="source-"+(++index);
            var local=new EvaluationInput(input.document(),List.of(new Passage(id,source.url(),source.text())),List.of());
            var refs=new GeminiQuoteReferences(local);
            refs.values().forEach((ref,value)->references.put(ref,new Evidence(source.url(),value.text())));
            var segments=new ArrayList<Map<String,String>>();
            @SuppressWarnings("unchecked") var raw=(List<Map<String,String>>)refs.blocks(local).get(0).get("segments");
            for(var segment:raw) {
                var value=new LinkedHashMap<String,String>();
                if(segment.containsKey("quoteRef"))value.put("sourceRef",id+":"+segment.get("quoteRef"));
                value.put("text",segment.get("text"));segments.add(Collections.unmodifiableMap(value));
            }
            var document=new LinkedHashMap<String,Object>();document.put("id",id);document.put("url",source.url());document.put("allRef",id+":all");
            if(source.title()!=null&&!source.title().isBlank())document.put("title",source.title());
            if(source.publisher()!=null&&!source.publisher().isBlank())document.put("publisher",source.publisher());
            document.put("segments",List.copyOf(segments));documents.add(Collections.unmodifiableMap(document));
        }
    }
    List<Map<String,Object>> data(){return List.copyOf(documents);}
    JsonNode schema(JsonNode original,ObjectMapper mapper) {
        var schema=original.deepCopy();var evidence=(ObjectNode)schema.at("/properties/blocks/items/properties/checks/items/properties/evidence");
        var ref=mapper.createObjectNode().put("type","string");
        if(references.isEmpty())evidence.put("maxItems",0);
        else ref.set("enum",mapper.valueToTree(references.keySet()));
        var properties=mapper.createObjectNode();properties.set("sourceRef",ref);
        var item=mapper.createObjectNode().put("type","object").put("additionalProperties",false);item.set("properties",properties);item.set("required",mapper.valueToTree(List.of("sourceRef")));evidence.set("items",item);
        return schema;
    }
    void restore(JsonNode output) {
        for(int bi=0;bi<output.path("blocks").size();bi++) {
            var checks=output.path("blocks").get(bi).path("checks");
            for(int ci=0;ci<checks.size();ci++) {
                var evidence=checks.get(ci).path("evidence");
                if(!evidence.isArray())throw ReaderContract.invalid("INVALID_CHECK","/blocks/"+bi+"/checks/"+ci+"/evidence");
                for(int ei=0;ei<evidence.size();ei++) {
                    var entry=evidence.get(ei);String path="/blocks/"+bi+"/checks/"+ci+"/evidence/"+ei;
                    if(!(entry instanceof ObjectNode object)||!entry.path("sourceRef").isTextual()||entry.has("url")||entry.has("quote"))throw ReaderContract.invalid("SOURCE_REF_FORMAT",path);
                    var original=references.get(entry.path("sourceRef").asText());if(original==null)throw ReaderContract.invalid("UNKNOWN_SOURCE_REF",path);
                    object.remove("sourceRef");object.put("url",original.url());object.put("quote",original.quote());
                }
            }
        }
    }
}
