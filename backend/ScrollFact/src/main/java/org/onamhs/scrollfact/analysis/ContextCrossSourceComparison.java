package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research candidate: comparison receipts are necessary, not semantic proof. */
final class ContextCrossSourceComparison {
    static void request(ObjectNode request, ObjectMapper mapper) {
        try {
            var payload=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
            if(payload.has("contextScope")&&!payload.path("contextScope").asText().equals("body-v1"))
                throw invalid("request_scope_mismatch");
        } catch(com.fasterxml.jackson.core.JsonProcessingException failure) { throw invalid("request_json"); }
        applyRequest(request,mapper);
    }
    private static void applyRequest(ObjectNode request, ObjectMapper mapper) {
        var schema=(ObjectNode)request.at("/generationConfig/responseJsonSchema/properties/inspections/items");
        var properties=(ObjectNode)schema.path("properties");
        properties.set("comparisons",mapper.valueToTree(Map.of("type","array","items",Map.of(
            "type","object","additionalProperties",false,
            "properties",Map.of("sourceId",Map.of("type","string"),"quote",Map.of("type","string"),
                "effect",Map.of("type","string","enum",List.of("qualifies","same_scope","different_action_or_scope")),
                "reason",Map.of("type","string")),"required",List.of("sourceId","quote","effect","reason")))));
        ((ArrayNode)schema.path("required")).add("comparisons");
        // Generate comparison evidence before committing to a finding.
        var ordered=mapper.createObjectNode();
        ordered.set("sourceId",properties.path("sourceId"));
        ordered.set("comparisons",properties.path("comparisons"));
        properties.fields().forEachRemaining(e->{if(!ordered.has(e.getKey()))ordered.set(e.getKey(),e.getValue());});
        schema.set("properties",ordered);
        // Use complete object alternatives. A constraints-only anyOf alongside common
        // properties was accepted by the provider but did not constrain its output.
        var assertions=schema.deepCopy();
        ((ObjectNode)assertions.at("/properties/finding")).set("enum",mapper.valueToTree(List.of("self_contained","needs_link")));
        ((ObjectNode)assertions.at("/properties/comparisons")).put("minItems",1);
        var other=schema.deepCopy();
        ((ObjectNode)other.at("/properties/finding")).set("enum",mapper.valueToTree(List.of("no_claim","uncertain")));
        schema.removeAll();schema.putArray("anyOf").add(assertions).add(other);
        var system=(ObjectNode)request.at("/systemInstruction/parts/0");
        system.put("text",system.path("text").asText()+"""

            CROSS-SOURCE COMPARISON: A sentence can be clear locally and still omit an applicable
            rule elsewhere. For every assertion, compare the strongest potentially qualifying
            passage elsewhere BEFORE choosing finding. Supply comparisons with its sourceId,
            exact quote, effect and concrete reason. Compare actor, action, state, prerequisites
            and exceptions. A complete sentence is not a reason to stop comparison. Both a broad
            rule and a narrow exception must account for their counterpart. Read the full original;
            selecting one obviously unrelated sentence is not a search for the strongest counterpart.
            qualifies means the counterpart changes the assertion's applicable reading, in either
            direction. Then finding must be needs_link and relatedSourceIds must include it;
            implement that relationship with a supported card. same_scope means the actual same
            qualification is already expressed in this source; different_action_or_scope requires
            naming the difference rather than merely saying the paragraphs are independent.
            Use no_claim only for text with no assertion. A default option label makes an assertion
            about the default. A heading or procedural form does not exempt its actual claim.
            For self_contained/needs_link and a multi-source document, provide at least one actual
            other-source comparison. If you cannot perform it, return uncertain; never invent an
            irrelevant comparison to pass validation. No_claim/uncertain may use an empty array.
            These fields do not replace source inspections or full, applicable card explanations.
            """);
    }
    static void request(ObjectNode request, ContextGuardSourceScope scope, ObjectMapper mapper) {
        // This modifier must not silently promote a body-only base request to a conversation.
        // The caller first prepares the original sources in the explicit scope.
        if(!scope.isConversation()) { request(request,mapper);return; }
        try {
            var payload=(ObjectNode)mapper.readTree(request.at("/contents/0/parts/0/text").asText());
            var supplied=new LinkedHashMap<String,String>();
            if(!payload.path("passages").isArray())throw invalid("request_sources");
            for(var source:payload.path("passages")) {
                if(!source.path("id").isTextual()||!source.path("text").isTextual()
                    ||supplied.putIfAbsent(source.path("id").asText(),source.path("text").asText())!=null)
                    throw invalid("request_sources");
            }
            if(!supplied.equals(scope.texts()))throw invalid("request_scope_mismatch");
            if(payload.has("contextScope")&&!scope.id().equals(payload.path("contextScope").asText()))
                throw invalid("request_scope_mismatch");
            scope.annotateRequest(payload,mapper);
            ((ObjectNode)request.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(payload));
        } catch(com.fasterxml.jackson.core.JsonProcessingException failure) {
            throw invalid("request_json");
        }
        applyRequest(request,mapper);
        var system=(ObjectNode)request.at("/systemInstruction/parts/0");
        if(!system.path("text").asText().contains(ContextGuardSourceScope.CONVERSATION_PROMPT))
            system.put("text",system.path("text").asText()+"\n"+ContextGuardSourceScope.CONVERSATION_PROMPT);
    }
    static List<ObjectNode> variants(JsonNode schema) {
        if(schema.path("anyOf").isArray()) {
            var result=new ArrayList<ObjectNode>();schema.path("anyOf").forEach(v->result.add((ObjectNode)v));return result;
        }
        return List.of((ObjectNode)schema);
    }
    static JsonNode checked(JsonNode root, EvaluationInput input) {
        if(root.has("contextScope")&&!root.path("contextScope").asText().equals("body-v1"))throw invalid("report_scope_mismatch");
        return checkedSources(root,ContextGuardSourceScope.body(input).texts());
    }
    static JsonNode checked(JsonNode root, EvaluationInput input, ContextGuardSourceScope scope, ObjectMapper mapper) {
        scope.requireInput(input);
        if(root.has("contextScope")&&!scope.id().equals(root.path("contextScope").asText()))throw invalid("report_scope_mismatch");
        var result=checkedSources(root,scope.texts());
        scope.annotateReport((ObjectNode)result,mapper);
        return result;
    }
    private static JsonNode checkedSources(JsonNode root, Map<String,String> sources) {
        var copy=root.deepCopy();
        for(var node:copy.path("inspections")) {
            var row=(ObjectNode)node;String id=row.path("sourceId").asText(),finding=row.path("finding").asText();
            var comparisons=row.path("comparisons");boolean valid=comparisons.isArray();var seen=new HashSet<String>();
            var related=new HashSet<String>();row.path("relatedSourceIds").forEach(x->related.add(x.asText()));
            if(sources.size()>1 && Set.of("self_contained","needs_link").contains(finding) && comparisons.isEmpty())valid=false;
            for(var comparison:comparisons) {
                String other=comparison.path("sourceId").asText(),quote=comparison.path("quote").asText(),effect=comparison.path("effect").asText();
                valid &= !other.equals(id) && seen.add(other) && sources.containsKey(other)
                    && !quote.isBlank() && quote.length()<=1200 && sources.getOrDefault(other,"").contains(quote)
                    && !comparison.path("reason").asText().isBlank()
                    && Set.of("qualifies","same_scope","different_action_or_scope").contains(effect);
                if(effect.equals("qualifies"))valid &= finding.equals("needs_link") && related.contains(other);
            }
            if(!valid) {
                row.put("status","uncertain");row.put("finding","uncertain");row.putArray("relatedSourceIds");
                row.put("reason","다른 원문과의 조건 대조 기록을 검증하지 못했습니다.");
            }
        }
        return copy;
    }
    private static ReaderValidationFailure invalid(String where) {
        return new ReaderValidationFailure("CONTEXT_CROSS_SOURCE_COMPARISON",where);
    }
}
