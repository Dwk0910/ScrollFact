package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Research coverage contract: every original passage gets a decision, including no links. */
final class ReadingAnchorRelationsResearch {
    static final List<String> APPLICABILITY=List.of("same_subject","comparison","unclear");
    static final String APPLICABILITY_INSTRUCTIONS="\n각 related에는 applicability도 적는다. same_subject는 현재 구절의 바로 그 대상·행동·시점에 적용되는 조건·예외·범위 또는 그 주장의 근거·발언 주체를 제공한다. comparison은 다른 대상·행동·시점의 규칙과 비교할 자료이며 현재 대상의 예외나 제한으로 적용해서는 안 된다. 적용 대상이 불분명하면 unclear다. 같은 기관이나 주제라는 이유만으로 same_subject라고 하지 않는다. 서로 다른 대상의 규칙을 비교할 필요가 없으면 연결하지 않는다. 분류는 미검증 해석이며 새로운 조건이나 외부 사실을 만들지 않는다.";
    static final String SELECTION_INSTRUCTIONS="\n검토 범위: anchorSourceIds가 있으면 앞의 모든 문단 출력 지시 대신 그 목록의 ID만 anchors에 정확히 한 번 반환한다. 나머지 passages는 조건을 이해하기 위한 문맥이며 related의 대상이 될 수 있다. anchorSourceIds가 없으면 모든 passages를 검토한다. 선택되지 않은 문단을 anchor로 추가하지 않는다. 연결이 없으면 해당 anchor의 related는 빈 배열이다.";
    static Object schema(JsonNode input,ObjectMapper mapper) {
        return schema(input,mapper,false);
    }
    static Object schema(JsonNode input,ObjectMapper mapper,boolean applicability) {
        var clean=ReadingRelationsResearch.input(input,mapper);
        var known=new LinkedHashSet<String>();clean.path("passages").forEach(p->known.add(p.path("id").asText()));
        var expected=selected(input,known);
        var link=applicability?object("sourceId",Map.of("type","string","enum",List.copyOf(known)),"kind",Map.of("type","string","enum",ReadingRelationsResearch.KINDS),"applicability",Map.of("type","string","enum",APPLICABILITY)):object("sourceId",Map.of("type","string","enum",List.copyOf(known)),"kind",Map.of("type","string","enum",ReadingRelationsResearch.KINDS));
        var anchor=object("sourceId",Map.of("type","string","enum",List.copyOf(expected)),"related",Map.of("type","array","items",link));
        return object("anchors",Map.of("type","array","minItems",expected.size(),"maxItems",expected.size(),"items",anchor));
    }
    static Object schema() {
        var id=Map.of("type","string");
        var link=object("sourceId",id,"kind",Map.of("type","string","enum",ReadingRelationsResearch.KINDS));
        var anchor=object("sourceId",id,"related",Map.of("type","array","items",link));
        return object("anchors",Map.of("type","array","items",anchor));
    }
    static JsonNode input(JsonNode input,ObjectMapper mapper) {
        var clean=(com.fasterxml.jackson.databind.node.ObjectNode)ReadingRelationsResearch.input(input,mapper);
        var known=new LinkedHashSet<String>();clean.path("passages").forEach(p->known.add(p.path("id").asText()));
        if(input.has("anchorSourceIds"))clean.set("anchorSourceIds",mapper.valueToTree(selected(input,known)));
        return clean;
    }
    private static LinkedHashSet<String> selected(JsonNode input,LinkedHashSet<String> known) {
        if(!input.has("anchorSourceIds"))return new LinkedHashSet<>(known);
        var ids=input.path("anchorSourceIds");var result=new LinkedHashSet<String>();
        if(!ids.isArray()||ids.isEmpty())throw invalid("/anchorSourceIds");
        for(var id:ids)if(!id.isTextual()||!known.contains(id.asText())||!result.add(id.asText()))throw invalid("/anchorSourceIds");
        return result;
    }
    static JsonNode restore(JsonNode output,JsonNode input,ObjectMapper mapper) {
        var clean=ReadingRelationsResearch.input(input,mapper);
        var known=new LinkedHashSet<String>();clean.path("passages").forEach(p->known.add(p.path("id").asText()));
        var expected=selected(input,known);
        if(!output.isObject()||output.size()!=1||!output.path("anchors").isArray())throw invalid("/anchors");
        var seen=new HashSet<String>();var transport=mapper.createObjectNode();var relations=transport.putArray("relations");
        for(int i=0;i<output.path("anchors").size();i++) {
            var anchor=output.path("anchors").get(i);String path="/anchors/"+i,id=anchor.path("sourceId").asText();
            if(!anchor.isObject()||anchor.size()!=2||!anchor.path("sourceId").isTextual()||!expected.contains(id)||!seen.add(id)||!anchor.path("related").isArray())throw invalid(path);
            var targets=new HashSet<String>();
            for(int j=0;j<anchor.path("related").size();j++) {
                var link=anchor.path("related").get(j);String target=link.path("sourceId").asText();
                if(!link.isObject()||link.size()!=2||!link.path("sourceId").isTextual()||!link.path("kind").isTextual()||!known.contains(target)||target.equals(id)||!targets.add(target))throw invalid(path+"/related/"+j);
                var row=relations.addObject().put("kind",link.path("kind").asText());
                row.putObject("left").put("sourceId",id);row.putObject("right").put("sourceId",target);
            }
        }
        if(!seen.equals(expected))throw invalid("/anchors/coverage");
        return ReadingRelationReferences.restore(transport,input,mapper,true);
    }
    static JsonNode restoreApplicability(JsonNode output,JsonNode input,ObjectMapper mapper) {
        // Strip only the explicitly requested annotation, then apply the unchanged reference validation.
        JsonNode plain=output.deepCopy();var labels=new ArrayList<String>();
        if(!plain.path("anchors").isArray())throw invalid("/anchors");
        int i=0;
        for(var anchor:plain.path("anchors")) {
            if(!anchor.path("related").isArray())throw invalid("/anchors/"+i+"/related");
            int j=0;
            for(var link:anchor.path("related")) {
                if(!link.isObject()||link.size()!=3||!link.path("applicability").isTextual()||!APPLICABILITY.contains(link.path("applicability").asText()))throw invalid("/anchors/"+i+"/related/"+j+"/applicability");
                labels.add(link.path("applicability").asText());
                ((com.fasterxml.jackson.databind.node.ObjectNode)link).remove("applicability");j++;
            }
            i++;
        }
        var restored=restore(plain,input,mapper);
        for(i=0;i<restored.size();i++)((com.fasterxml.jackson.databind.node.ObjectNode)restored.get(i)).put("applicability",labels.get(i)).put("classificationBasis","model_interpretation_not_verified");
        return restored;
    }
    private static Map<String,Object> object(Object... fields) {
        var props=new LinkedHashMap<String,Object>();for(int i=0;i<fields.length;i+=2)props.put((String)fields[i],fields[i+1]);
        return Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false);
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("CONTEXT_ANCHOR_COVERAGE",path);}
}
