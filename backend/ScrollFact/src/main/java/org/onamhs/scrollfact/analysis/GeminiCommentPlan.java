package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** One assignment per collected comment; public perspective arrays are assembled locally. */
final class GeminiCommentPlan {
    static final String INSTRUCTIONS="\n댓글이 있으면 먼저 perspectiveGroups에 groupId와 짧은 label을 정하고 commentAssignments에 각 댓글을 정확히 하나씩 배정합니다. 같은 입장과 같은 이유의 댓글은 같은 groupId를 재사용합니다. 질문·안내·감사를 찬반이나 수용으로 추측하지 마세요. 댓글 하나에 여러 측면이 있으면 그 조건을 담은 입장으로 배정합니다. 각 배정은 groupId, quoteRef, reasonKind, reason입니다. reasonKind는 실제로 입장을 택한 이유가 원문에 있으면 stated, 없으면 not_stated입니다. 질문/제안 자체를 반복하는 것은 이유가 아닙니다. not_stated의 reason은 '이유가 명시되지 않았습니다.'입니다. 모든 키는 실제 댓글 ID여야 하며 본문을 배정하지 않습니다. perspectives 배열은 반환하지 않습니다. 서버가 배정 결과에서 관점 배열을 복원합니다.";
    static JsonNode schema(JsonNode original,EvaluationInput input,ObjectMapper mapper) {
        var comments=comments(input);if(comments.isEmpty())return original;
        var schema=original.deepCopy();var old=schema.path("properties");
        var ref=old.at("/perspectives/items/properties/entries/items/properties/quoteRef");
        var assignmentProps=mapper.createObjectNode();assignmentProps.set("groupId",mapper.valueToTree(Map.of("type","string")));assignmentProps.set("quoteRef",ref);
        assignmentProps.set("reasonKind",mapper.valueToTree(Map.of("type","string","enum",List.of("stated","not_stated"))));assignmentProps.set("reason",mapper.valueToTree(Map.of("type","string")));
        var assignment=mapper.createObjectNode().put("type","object").put("additionalProperties",false);assignment.set("properties",assignmentProps);assignment.set("required",mapper.valueToTree(List.of("groupId","quoteRef","reasonKind","reason")));
        var assignments=mapper.createObjectNode().put("type","object").put("additionalProperties",false);var fields=mapper.createObjectNode();
        var refs=new GeminiQuoteReferences(input).values();
        comments.forEach(p->{
            var local=assignment.deepCopy();var allowed=mapper.createArrayNode();
            refs.forEach((id,reference)->{if(reference.blockId().equals(p.id()))allowed.add(id.substring(p.id().length()+1));});
            ((ObjectNode)local.at("/properties/quoteRef")).set("enum",allowed);
            fields.set(p.id(),local);
        });assignments.set("properties",fields);assignments.set("required",mapper.valueToTree(comments.stream().map(Passage::id).toList()));
        var group=Map.of("type","object","properties",Map.of("groupId",Map.of("type","string"),"label",Map.of("type","string")),"required",List.of("groupId","label"),"additionalProperties",false);
        var properties=mapper.createObjectNode();properties.set("perspectiveGroups",mapper.valueToTree(Map.of("type","array","items",group)));properties.set("commentAssignments",assignments);
        old.fields().forEachRemaining(e->{if(!e.getKey().equals("perspectives"))properties.set(e.getKey(),e.getValue());});
        ((ObjectNode)schema).set("properties",properties);var required=mapper.createArrayNode();properties.fieldNames().forEachRemaining(required::add);((ObjectNode)schema).set("required",required);return schema;
    }
    static JsonNode restore(JsonNode output,EvaluationInput input,ObjectMapper mapper) {
        var comments=comments(input);if(comments.isEmpty())return output;
        var assignments=output.path("commentAssignments");var labels=output.path("perspectiveGroups");
        if(output.has("perspectives")||!assignments.isObject()||assignments.size()!=comments.size()||!labels.isArray())throw invalid();
        var labelMap=new LinkedHashMap<String,String>();var labelSet=new HashSet<String>();
        for(var group:labels) {
            if(!fields(group,Set.of("groupId","label"))) throw invalid();
            String id=group.path("groupId").asText(),label=group.path("label").asText().strip();
            if(id.isBlank()||label.isBlank()||labelMap.putIfAbsent(id,label)!=null||!labelSet.add(label))throw invalid();
        }
        var groups=new LinkedHashMap<String,ObjectNode>();
        for(var comment:comments) {
            var a=assignments.path(comment.id());
            if(!fields(a,Set.of("groupId","quoteRef","reasonKind","reason"))) throw invalid();
            String id=a.path("groupId").asText(),ref=a.path("quoteRef").asText(),kind=a.path("reasonKind").asText();
            if(!labelMap.containsKey(id)||ref.isBlank()||!Set.of("stated","not_stated").contains(kind))throw invalid();
            String reason=kind.equals("not_stated")?"이유가 명시되지 않았습니다.":a.path("reason").asText();if(reason.isBlank())throw invalid();
            var group=groups.computeIfAbsent(id,k->{var g=mapper.createObjectNode().put("label",labelMap.get(k));g.putArray("entries");return g;});
            ((ArrayNode)group.path("entries")).addObject().put("blockId",comment.id()).put("quoteRef",ref).put("reason",reason);
        }
        var restored=(ObjectNode)output.deepCopy();restored.remove(List.of("perspectiveGroups","commentAssignments"));restored.set("perspectives",mapper.valueToTree(groups.values()));return restored;
    }
    private static boolean fields(JsonNode value,Set<String> required) {
        if(!value.isObject()||value.size()!=required.size()) return false;
        return required.stream().allMatch(k->value.path(k).isTextual());
    }
    private static List<Passage> comments(EvaluationInput input){return input.passages().stream().filter(p->p.id().startsWith("comment-")).toList();}
    private static ReaderValidationFailure invalid(){return ReaderContract.invalid("INVALID_PERSPECTIVE","/commentAssignments");}
}
