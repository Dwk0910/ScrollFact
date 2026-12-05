package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Intermediate comment interpretation; structural validation does not certify its meaning. */
final class CommentReadingContract {
    static final String INSTRUCTIONS = """
        \n관점 그룹을 정하기 전에 commentReadings를 먼저 작성한다. 각 댓글별로 다음을 구별한다.
        이름·별칭·약칭·낯선 단어는 원문 표기를 보존한다. 기사 주제에 익숙한 단어로 자동 교정하지 않는다.
        누굴 가리키는지 입력만으로 확정되지 않으면 target과 position에 그 표현을 인용하고,
        qualification에 대상의 구체적 신원은 원문에서 확인되지 않는다고 적는다. 입장 자체까지 지우지는 않는다.
        명시된 인물·집단은 그대로 구별한다. 맞춤법을 다듬더라도 대상/행위자/소속을 바꾸면 안 된다.
        target: 무엇에 관한 판단인가(특정 사건/일반 규칙/제안된 절차 등).
        position: 작성자 자신의 입장. 다른 사람의 인용문과 구별한다. 질문이면 질문임을 적는다.
        reason: 그 입장을 택한 명시된 이유. 제안/입장 자체의 반복은 이유가 아니다. 없으면 빈 문자열.
        qualification: 예외, 조건, 미확인 부분, 적용 대상 제한. 없으면 빈 문자열.
        ownQuoteRef: 해당 댓글 blocks.segments의 quoteRef 값(예: "s1") 또는 "all"을 그대로 선택한다.
        실제 인용문·댓글 ID·selector를 적지 않는다. 작성자 자신의 입장이 나타나는 구절을 선택하고 인용된 남의 주장만 선택하지 않는다.
        그다음 이 내용을 바탕으로 그룹과 댓글 배정을 작성한다. 같은 주제라는 이유만으로 다른 이유를 한 그룹으로 합치지 않는다.
        이 중간 읽기도 검증된 사실이 아니라 원문 해석이다. 원문에 없는 배경이나 의도를 추가하지 않는다.
        """;

    static JsonNode schema(JsonNode original, EvaluationInput input, ObjectMapper mapper) {
        var fields = mapper.createObjectNode();
        var refs = new GeminiQuoteReferences(input).values();
        for (var passage : input.passages()) {
            if (!passage.id().startsWith("comment-")) continue;
            var props = mapper.createObjectNode();
            for (String name : List.of("target", "position", "reason", "qualification", "ownQuoteRef"))
                props.set(name, mapper.valueToTree(Map.of("type", "string")));
            var allowed = mapper.createArrayNode();
            refs.forEach((id, reference) -> {
                if (reference.blockId().equals(passage.id())) allowed.add(id.substring(passage.id().length() + 1));
            });
            ((ObjectNode) props.path("ownQuoteRef")).set("enum", allowed);
            var item = mapper.createObjectNode().put("type", "object").put("additionalProperties", false);
            item.set("properties", props);
            item.set("required", mapper.valueToTree(List.of("target", "position", "reason", "qualification", "ownQuoteRef")));
            fields.set(passage.id(), item);
        }
        var readings = mapper.createObjectNode().put("type", "object").put("additionalProperties", false);
        readings.set("properties", fields);
        var ids = mapper.createArrayNode(); fields.fieldNames().forEachRemaining(ids::add); readings.set("required", ids);
        var schema = (ObjectNode) original.deepCopy();
        var props = mapper.createObjectNode(); props.set("commentReadings", readings);
        schema.path("properties").fields().forEachRemaining(e -> props.set(e.getKey(), e.getValue()));
        schema.set("properties", props);
        var required = mapper.createArrayNode(); props.fieldNames().forEachRemaining(required::add); schema.set("required", required);
        return schema;
    }

    static JsonNode validateAndRemove(JsonNode output, EvaluationInput input) {
        var readings = output.path("commentReadings");
        var comments = input.passages().stream().filter(p -> p.id().startsWith("comment-")).toList();
        if (!readings.isObject() || readings.size() != comments.size()) throw invalid();
        var refs = new GeminiQuoteReferences(input).values();
        for (var comment : comments) {
            var reading = readings.path(comment.id());
            if (reading.size() != 5) throw invalid();
            for (String name : List.of("target", "position", "reason", "qualification", "ownQuoteRef"))
                if (!reading.path(name).isTextual()) throw invalid();
            if (reading.path("target").asText().isBlank() || reading.path("position").asText().isBlank()) throw invalid();
            String ref = reading.path("ownQuoteRef").asText();
            var original = refs.get(ref.contains(":") ? ref : comment.id() + ":" + ref);
            if (original == null || !original.blockId().equals(comment.id())) throw ReaderContract.invalid("UNKNOWN_QUOTE_REF", "/commentReadings/ownQuoteRef");
        }
        // Exact location checking is deliberately not a semantic pass/fail score.
        ((ObjectNode) output).remove("commentReadings");
        return readings;
    }

    private static ReaderValidationFailure invalid() {
        return ReaderContract.invalid("INVALID_PERSPECTIVE", "/commentReadings");
    }
}
