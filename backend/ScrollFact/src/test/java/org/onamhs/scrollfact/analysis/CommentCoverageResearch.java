package org.onamhs.scrollfact.analysis;

import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research-only coverage accounting; a mapped source is not proof of faithful interpretation. */
final class CommentCoverageResearch {
    static final String INSTRUCTIONS = """
        commentPositions 작성 후 coverage에서 모든 댓글의 모든 개별 구절(s1 등)을 대조한다.
        coverage는 댓글 ID별 구절 ID별 객체다. treatment와 positionIndexes를 작성한다.
        positionIndexes는 해당 댓글 positions 배열의 0부터 시작하는 번호다.
        treatment=represented: 이 구절의 주장·이유·조건을 실제로 담은 입장 번호들을 연결한다.
        treatment=quoted_only: 작성자가 수용/반박하지 않은 타인의 인용만 있는 구절이다.
        treatment=background: 독립적인 입장·이유·제안·조건이 아닌 연결/소개 문구다.
        treatment=acknowledgement: 단순 감사·인사다. 이 세 가지에는 빈 positionIndexes를 쓴다.
        질문·제안·조건·이유를 background로 처리해 생략하지 않는다. 빠진 판단은 positions에 보완한다.
        같은 입장의 반복은 같은 번호에 연결한다. 한 구절에 여러 판단이 있으면 모두 반영한다.
        출력 전에 각 연결이 실제 내용 보존인지 확인한다. 번호만 달고 내용을 생략하지 않는다.
        """;
    static ObjectNode schema(EvaluationInput input,ObjectMapper mapper) { return schema(input,mapper,new GeminiQuoteReferences(input)); }
    static ObjectNode schema(EvaluationInput input,ObjectMapper mapper,GeminiQuoteReferences references) {
        var root=(ObjectNode)CommentPositionsResearch.schema(input,mapper,references);
        var comments=mapper.createObjectNode();
        var refs=references.values();
        for(var passage: input.passages()) {
            if(!passage.id().startsWith("comment-")) continue;
            var fields=mapper.createObjectNode();
            refs.forEach((id,ref)-> {
                if(ref.blockId().equals(passage.id()) && !id.endsWith(":all"))
                    fields.set(id.substring(passage.id().length()+1),mapper.valueToTree(object(Map.of(
                        "treatment",Map.of("type","string","enum",List.of("represented","quoted_only","background","acknowledgement")),
                        "positionIndexes",Map.of("type","array","items",Map.of("type","integer"))))));
            });
            comments.set(passage.id(),nodeObject(fields,mapper));
        }
        ((ObjectNode)root.path("properties")).set("coverage",nodeObject(comments,mapper));
        ((ArrayNode)root.path("required")).add("coverage");
        return root;
    }
    static ObjectNode compactSchema(EvaluationInput input,ObjectMapper mapper) { return compactSchema(input,mapper,new GeminiQuoteReferences(input)); }
    static ObjectNode compactSchema(EvaluationInput input,ObjectMapper mapper,GeminiQuoteReferences references) {
        var root=schema(input,mapper,references);
        // Avoid repeating a complete object schema for every sentence in a long discussion.
        // Exact IDs, complete coverage and duplicates remain server-validated.
        var row=object(Map.of(
            "commentId",Map.of("type","string"),"quoteRef",Map.of("type","string"),
            "treatment",Map.of("type","string","enum",List.of("represented","quoted_only","background","acknowledgement")),
            "positionIndexes",Map.of("type","array","items",Map.of("type","integer"))));
        ((ObjectNode)root.path("properties")).set("coverage",mapper.valueToTree(Map.of("type","array","items",row)));
        return root;
    }
    static JsonNode validateCompact(JsonNode output,EvaluationInput input,ObjectMapper mapper) { return validateCompact(output,input,mapper,new GeminiQuoteReferences(input)); }
    static JsonNode validateCompact(JsonNode output,EvaluationInput input,ObjectMapper mapper,GeminiQuoteReferences references) {
        if(!output.isObject()||output.size()!=2||!output.path("coverage").isArray()) throw invalid();
        var canonical=mapper.createObjectNode();canonical.set("commentPositions",output.path("commentPositions"));
        var byComment=canonical.putObject("coverage");
        for(var row:output.path("coverage")) {
            if(!row.isObject()||row.size()!=4||!row.path("commentId").isTextual()||!row.path("quoteRef").isTextual()) throw invalid();
            String id=row.path("commentId").asText(),ref=row.path("quoteRef").asText();
            var entries=byComment.has(id)?(ObjectNode)byComment.path(id):byComment.putObject(id);
            if(entries.has(ref)) throw invalid();
            var value=entries.putObject(ref);value.set("treatment",row.path("treatment"));value.set("positionIndexes",row.path("positionIndexes"));
        }
        return validate(canonical,input,mapper,references);
    }
    private static Map<String,Object> object(Map<String,?> fields) {
        return Map.of("type","object","properties",fields,"required",new ArrayList<>(fields.keySet()),"additionalProperties",false);
    }
    private static ObjectNode nodeObject(ObjectNode fields,ObjectMapper mapper) {
        var node=mapper.createObjectNode().put("type","object").put("additionalProperties",false);
        node.set("properties",fields);var required=node.putArray("required");fields.fieldNames().forEachRemaining(required::add);return node;
    }
    static JsonNode validate(JsonNode output,EvaluationInput input,ObjectMapper mapper) { return validate(output,input,mapper,new GeminiQuoteReferences(input)); }
    static JsonNode validate(JsonNode output,EvaluationInput input,ObjectMapper mapper,GeminiQuoteReferences references) {
        if(!output.isObject()||output.size()!=2||!output.path("coverage").isObject()) throw invalid();
        var positions=mapper.createObjectNode();positions.set("commentPositions",output.path("commentPositions"));
        CommentPositionsResearch.validate(positions,input,true,true,references);
        var expected=schema(input,mapper,references).at("/properties/coverage/properties");
        var coverage=output.path("coverage");
        if(coverage.size()!=expected.size()) throw invalid();
        for(var it=expected.fieldNames();it.hasNext();) {
            String id=it.next();var actual=coverage.path(id);var segments=expected.path(id).path("properties");
            if(!actual.isObject()||actual.size()!=segments.size()) throw invalid();
            for(var names=segments.fieldNames();names.hasNext();) {
                String sourceRef=names.next();
                var value=actual.path(sourceRef);var indexes=value.path("positionIndexes");var kind=value.path("treatment").asText();
                if(!value.isObject()||value.size()!=2||!indexes.isArray()||!Set.of("represented","quoted_only","background","acknowledgement").contains(kind)) throw invalid();
                if(kind.equals("represented")==indexes.isEmpty()) throw invalid();
                var seen=new HashSet<Integer>();
                for(var index:indexes) {
                    if(!index.isIntegralNumber()||!index.canConvertToInt()||index.intValue()<0
                        ||index.intValue()>=positions.at("/commentPositions/"+id).size()||!seen.add(index.intValue())) throw invalid();
                    // A valid array index is not evidence that this source was represented.
                    // Every claimed position must itself cite the segment (or its whole comment).
                    var position=positions.at("/commentPositions/"+id).get(index.intValue());
                    boolean cites=false;
                    for(String field:List.of("positionQuoteRefs","reasonQuoteRefs"))
                        for(var ref:position.path(field))
                            cites |= ref.asText().equals(sourceRef)||ref.asText().equals("all");
                    if(!cites)throw new ReaderValidationFailure("COVERAGE_REFERENCE_MISMATCH",
                        "/coverage/"+id+"/"+sourceRef+"/positionIndexes");
                }
            }
        }
        return output.deepCopy();
    }
    private static ReaderValidationFailure invalid() {return new ReaderValidationFailure("INVALID_PERSPECTIVE","/coverage");}
}
