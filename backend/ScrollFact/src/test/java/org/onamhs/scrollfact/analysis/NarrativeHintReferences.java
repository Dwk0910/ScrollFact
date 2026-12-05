package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research-only receipts. IDs prove location, never semantic correctness. */
final class NarrativeHintReferences {
    static JsonNode schema(JsonNode base, JsonNode input, List<Passage> passages, ObjectMapper mapper) {
        if (!input.has("reviewHints") || input.path("appendOnlyEdits").asBoolean()) throw invalid();
        JsonNode result=base.deepCopy();
        var targets=NarrativeEditTargets.targets(input,passages);
        for (var hint:NarrativeHintReviewResearch.hints(input,passages).entrySet()) {
            var row=(ObjectNode)result.at("/properties/hintReviews/properties").path(hint.getKey());
            var props=(ObjectNode)row.path("properties");props.remove("draftQuote");
            var ids=targets.entrySet().stream().filter(e->e.getValue().paragraphId().equals(hint.getValue().path("paragraphId").asText())).map(Map.Entry::getKey).toList();
            props.set("targetIds",mapper.valueToTree(Map.of("type","array","items",Map.of("type","string","enum",ids))));
            row.set("required",mapper.valueToTree(List.of("status","targetIds","reason")));
        }
        return result;
    }
    static JsonNode restore(JsonNode output, JsonNode input, List<Passage> passages) {
        if (input.path("appendOnlyEdits").asBoolean()) throw invalid();
        var hints=NarrativeHintReviewResearch.hints(input,passages);
        var reviews=output.path("hintReviews");
        if (hints.isEmpty() || !reviews.isObject() || reviews.size()!=hints.size() || !output.path("edits").isArray()) throw invalid();
        var targets=NarrativeEditTargets.targets(input,passages);
        var edits=new HashMap<String,JsonNode>();
        for(var edit:output.path("edits")) {
            String id=edit.path("targetId").asText();
            if(!targets.containsKey(id) || edits.putIfAbsent(id,edit)!=null)throw invalid();
        }
        JsonNode restored=output.deepCopy();
        for(var entry:hints.entrySet()) {
            var review=reviews.path(entry.getKey());var fields=new HashSet<String>();review.fieldNames().forEachRemaining(fields::add);
            if(!fields.equals(Set.of("status","targetIds","reason")) || !review.path("reason").isTextual() || review.path("reason").asText().isBlank())throw invalid();
            String status=review.path("status").asText();var ids=review.path("targetIds");
            if(!Set.of("preserved","repaired","unresolved").contains(status) || !ids.isArray())throw invalid();
            if(status.equals("unresolved")?!ids.isEmpty():ids.isEmpty())throw invalid();
            var seen=new HashSet<String>();String quote="";
            for(var id:ids) {
                if(!id.isTextual() || !seen.add(id.asText()))throw invalid();
                var target=targets.get(id.asText());var hint=entry.getValue();
                if(target==null || !target.paragraphId().equals(hint.path("paragraphId").asText()))throw invalid();
                var edit=edits.get(id.asText());String evidence=target.text();
                if(status.equals("repaired")) {
                    if(edit==null || !edit.path("sourceId").equals(hint.path("sourceId")) || !edit.path("newText").isTextual() || edit.path("newText").asText().isBlank())throw invalid();
                    evidence=edit.path("newText").asText();
                } else if(edit!=null)throw invalid();
                if(quote.isEmpty())quote=evidence;
            }
            // One exact span for the legacy receipt; all requested references were checked above.
            var row=(ObjectNode)restored.path("hintReviews").path(entry.getKey());row.remove("targetIds");row.put("draftQuote",quote);
        }
        // Caller must still restore edit targets and apply: source quotes, ownership, overlaps,
        // and actual post-edit receipt evidence remain checked by the existing validators.
        return restored;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("HINT_REFERENCE_CONTRACT","/hintReviews");}
}
