package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
/** Experimental wire shape: one required property per comment, grouped locally by label. */
final class CommentAssignmentsResearch {
    static final String INSTRUCTIONS="\n댓글이 있으면 perspectives 배열 대신 commentAssignments를 반환합니다. 이 객체의 키는 각 댓글의 원문 ID이고 각 값은 label, quoteRef, reason입니다. 모든 댓글에 정확히 하나의 분류를 배정합니다. label이 같은 댓글들은 서버가 하나의 관점 그룹으로 묶으므로 실제 같은 입장과 같은 이유이면 label을 똑같이 쓰세요. 서로 다른 의미를 억지로 같은 label에 넣지 마세요. 하나의 댓글에 두 측면이 있으면 그 둘을 함께 담은 입장으로 분류하세요. 본문 발언은 이 객체에 넣지 않습니다. 질문은 질문으로, 설명은 설명으로 분류하며 지지나 반대를 추정하지 마세요. 이유가 없으면 이유가 명시되지 않았습니다.라고 적습니다.";
    static JsonNode schema(JsonNode original,EvaluationInput input,ObjectMapper mapper) {
        var comments=input.passages().stream().filter(p->p.id().startsWith("comment-")).toList();
        if(comments.isEmpty())return original;
        var schema=original.deepCopy();var properties=(ObjectNode)schema.path("properties");
        var entry=properties.at("/perspectives/items/properties/entries/items/properties");
        var assignmentProperties=mapper.createObjectNode();assignmentProperties.set("label",mapper.valueToTree(Map.of("type","string")));
        assignmentProperties.set("quoteRef",entry.path("quoteRef"));assignmentProperties.set("reason",entry.path("reason"));
        var assignment=mapper.createObjectNode().put("type","object").put("additionalProperties",false);assignment.set("properties",assignmentProperties);assignment.set("required",mapper.valueToTree(List.of("label","quoteRef","reason")));
        var all=mapper.createObjectNode();for(var p:comments)all.set(p.id(),assignment.deepCopy());
        var assignments=mapper.createObjectNode().put("type","object").put("additionalProperties",false);assignments.set("properties",all);assignments.set("required",mapper.valueToTree(comments.stream().map(Passage::id).toList()));
        properties.remove("perspectives");properties.set("commentAssignments",assignments);
        var required=(ArrayNode)schema.path("required");for(int i=0;i<required.size();i++)if(required.get(i).asText().equals("perspectives"))required.set(i,mapper.getNodeFactory().textNode("commentAssignments"));
        return schema;
    }
    static JsonNode restore(JsonNode output,EvaluationInput input,ObjectMapper mapper) {
        var comments=input.passages().stream().filter(p->p.id().startsWith("comment-")).toList();if(comments.isEmpty())return output;
        var copy=output.deepCopy();var assignments=copy.path("commentAssignments");
        if(copy.has("perspectives")||!assignments.isObject()||assignments.size()!=comments.size())throw invalid();
        var groups=new LinkedHashMap<String,ObjectNode>();
        for(var comment:comments) {
            var a=assignments.path(comment.id());for(String f:List.of("label","quoteRef","reason"))if(!a.path(f).isTextual()||a.path(f).asText().isBlank())throw invalid();
            String label=a.path("label").asText().strip();
            var group=groups.computeIfAbsent(label,k->{var node=mapper.createObjectNode().put("label",k);node.putArray("entries");return node;});
            ((ArrayNode)group.path("entries")).addObject().put("blockId",comment.id()).put("quoteRef",a.path("quoteRef").asText()).put("reason",a.path("reason").asText());
        }
        ((ObjectNode)copy).remove("commentAssignments");((ObjectNode)copy).set("perspectives",mapper.valueToTree(groups.values()));return copy;
    }
    private static ReaderValidationFailure invalid(){return ReaderContract.invalid("INVALID_PERSPECTIVE","/commentAssignments");}
}
