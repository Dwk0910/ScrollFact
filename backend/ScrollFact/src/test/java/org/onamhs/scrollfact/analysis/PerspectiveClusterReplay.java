package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

/** Research only: reuse a validated first reading, never call the reading model again. */
final class PerspectiveClusterReplay {
    static JsonNode data(EvaluationInput input, JsonNode readings, ObjectMapper mapper) {
        var wrapper=mapper.createObjectNode().set("commentReadings",readings.deepCopy());
        CommentReadingContract.validateAndRemove(wrapper,input);
        var textInput=new EvaluationInput(input.document(),input.passages().stream()
            .filter(p->!p.id().startsWith("image-")).toList(),List.of(),List.of(),input.progress(),input.context());
        var result=mapper.createObjectNode();
        result.set("document",mapper.valueToTree(input.document()));
        result.set("blocks",mapper.valueToTree(new GeminiQuoteReferences(textInput).blocks(textInput)));
        if(input.context()!=null) result.set("context",mapper.valueToTree(input.context().forSourceIds(
            new HashSet<>(textInput.passages().stream().map(Passage::id).toList()))));
        result.set("commentReadings",readings.deepCopy());
        return result;
    }
    static JsonNode schema(EvaluationInput input,ObjectMapper mapper) {
        var schema=(ObjectNode)GeminiCommentPlan.schema(new GeminiQuoteReferences(input).schema(mapper,input),input,mapper);
        ((ObjectNode)schema.path("properties")).remove("blocks");
        schema.set("required",mapper.valueToTree(List.of("perspectiveGroups","commentAssignments")));
        for(var item:schema.at("/properties/commentAssignments/properties")) {
            ((ObjectNode)item.path("properties")).remove(List.of("quoteRef","reasonKind","reason"));
            ((ObjectNode)item).set("required",mapper.valueToTree(List.of("groupId")));
        }
        return schema;
    }
    static JsonNode validate(JsonNode output,EvaluationInput input,JsonNode readings,ObjectMapper mapper)throws Exception {
        data(input,readings,mapper); // Validate the reused reading's coverage and quote ownership too.
        var ids=new LinkedHashSet<String>();
        input.passages().stream().filter(p->p.id().startsWith("comment-")).forEach(p->ids.add(p.id()));
        var copy=output.deepCopy();
        var assignments=copy.path("commentAssignments");
        if(!copy.isObject()||copy.size()!=2||!copy.has("perspectiveGroups")||!assignments.isObject()||assignments.size()!=ids.size())
            throw new IllegalArgumentException("Invalid cluster output shape");
        for(String id:ids) {
            var item=assignments.path(id);
            if(!(item instanceof ObjectNode object)||item.size()!=1||!item.path("groupId").isTextual())
                throw new IllegalArgumentException("Invalid cluster assignment");
            var reading=readings.path(id);String ref=reading.path("ownQuoteRef").asText();
            if(ref.startsWith(id+":"))ref=ref.substring(id.length()+1);
            String reason=reading.path("reason").asText();
            object.put("quoteRef",ref).put("reasonKind",reason.isBlank()?"not_stated":"stated").put("reason",reason);
        }
        var restored=GeminiCommentPlan.restore(copy,input,mapper);
        new GeminiQuoteReferences(input).restorePerspectives(restored);
        var perspectives=new ArrayList<Perspective>();
        for(var group:restored.path("perspectives"))perspectives.add(mapper.treeToValue(group,Perspective.class));
        ReaderContract.validatePerspectives(perspectives,input,ids);
        return mapper.valueToTree(perspectives); // Structure/source checks only, not semantic certification.
    }
}
