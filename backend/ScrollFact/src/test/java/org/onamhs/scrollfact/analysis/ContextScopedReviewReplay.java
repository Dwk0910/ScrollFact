package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Diagnostic replay of one production output partition; never narrows the original input. */
final class ContextScopedReviewReplay {
    static ContextReviewBatches.Batch batch(JsonNode data,EvaluationInput input) {
        var selected=data.path("reviewSourceIds");
        if(!selected.isArray()||selected.isEmpty()||selected.size()>ContextReviewBatches.SOURCE_LIMIT)
            throw new IllegalArgumentException("Invalid scoped review sources");
        var known=new HashSet<>(ContextGuard.sourceIds(input));var ids=new ArrayList<String>();
        for(var id:selected)if(!id.isTextual()||!known.contains(id.asText())||ids.contains(id.asText()))
            throw new IllegalArgumentException("Unknown or repeated scoped review source");
        else ids.add(id.asText());
        // No saved semantic receipts or collection completion are certified by this diagnostic.
        if(data.has("previousReview")||data.has("conditionInventory")||data.has("reviewConditionIds"))
            throw new IllegalArgumentException("Source-only diagnostic cannot resume other review receipts");
        return new ContextReviewBatches.Batch(List.copyOf(ids),List.of());
    }
    static JsonNode request(JsonNode data,EvaluationInput input,JsonNode payload,ObjectMapper mapper)throws Exception {
        if(!data.has("reviewSourceIds"))return payload;
        return ContextReviewBatches.request(payload,batch(data,input),mapper);
    }
    static JsonNode checked(JsonNode data,EvaluationInput input,JsonNode output,ObjectMapper mapper) {
        if(!data.has("reviewSourceIds"))return output;
        return ContextReviewBatches.append(ContextReviewBatches.empty(mapper),output,batch(data,input),null,mapper);
    }
}
