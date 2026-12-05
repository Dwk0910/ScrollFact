package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
/** Focused entailment review experiment. The validator checks references, not semantic correctness. */
final class EvidenceReviewResearch {
    static Map<String,Object> schema() {
        var props=new LinkedHashMap<String,Object>();props.put("id",Map.of("type","string"));
        props.put("unverifiedParts",Map.of("type","array","items",Map.of("type","string")));
        props.put("verdict",Map.of("type","string","enum",List.of("fully_supported","partly_supported","not_addressed","contradicted","conflicting","value_only")));
        props.put("reason",Map.of("type","string"));
        return Map.of("type","object","properties",Map.of("reviews",Map.of("type","array","items",Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false))),"required",List.of("reviews"),"additionalProperties",false);
    }
    static JsonNode validate(JsonNode output,JsonNode input) {
        var expected=new HashMap<String,String>();input.path("claims").forEach(c->expected.put(c.path("id").asText(),c.path("quote").asText()));
        var reviews=output.path("reviews");if(!reviews.isArray()||reviews.size()!=expected.size())throw invalid();
        for(var review:reviews) {
            String quote=expected.remove(review.path("id").asText());
            if(quote==null||!review.path("unverifiedParts").isArray()||review.path("reason").asText().isBlank())throw invalid();
            String verdict=review.path("verdict").asText();if(!Set.of("fully_supported","partly_supported","not_addressed","contradicted","conflicting","value_only").contains(verdict))throw invalid();
            for(var part:review.path("unverifiedParts"))if(!part.isTextual()||part.asText().isBlank()||!quote.contains(part.asText()))throw invalid();
            if(verdict.equals("fully_supported")&&!review.path("unverifiedParts").isEmpty())throw invalid();
            if(verdict.equals("partly_supported")&&review.path("unverifiedParts").isEmpty())throw invalid();
        }
        return reviews.deepCopy();
    }
    private static ReaderValidationFailure invalid(){return ReaderContract.invalid("INVALID_CHECK","/reviews");}
}
