package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research-only condition anchors. Valid references do not certify semantic entailment. */
final class CommentQualificationReferences {
    static JsonNode schema(JsonNode rows, ObjectMapper mapper) {
        var schema = rows.deepCopy();
        var item = schema.at("/properties/commentPositions/items/properties/positions/items");
        if (!(item instanceof ObjectNode object) || !item.path("properties").isObject()) throw invalid();
        var fields = (ObjectNode) item.path("properties");
        fields.putObject("qualificationQuoteRefs").put("type", "array")
            .putObject("items").put("type", "string");
        var required = object.putArray("required");
        fields.fieldNames().forEachRemaining(required::add);
        return schema;
    }

    private record Pending(ObjectNode position, List<String> refs) {}

    static JsonNode restore(JsonNode output, EvaluationInput input, GeminiQuoteReferences references,
                            ObjectMapper mapper, boolean checkQuotedOnly, boolean allowNoPosition) {
        var restored = output.deepCopy();
        var comments = restored.path("commentPositions");
        if (!comments.isObject()) throw invalid();
        var pending = new ArrayList<Pending>();
        var known = references.values();
        var entries = comments.fields();
        while (entries.hasNext()) {
            var entry = entries.next();
            if (!entry.getValue().isArray()) throw invalid();
            for (var node : entry.getValue()) {
                if (!(node instanceof ObjectNode position) || position.size() != 8
                    || !position.path("qualification").isTextual()) throw invalid();
                var refs = position.path("qualificationQuoteRefs");
                if (!refs.isArray() || position.path("qualification").asText().isBlank() != refs.isEmpty()) throw invalid();
                var selected = new LinkedHashSet<String>();
                for (var ref : refs) {
                    if (!ref.isTextual() || !selected.add(ref.asText())
                        || !known.containsKey(entry.getKey() + ":" + ref.asText())) throw invalid();
                }
                position.remove("qualificationQuoteRefs");
                pending.add(new Pending(position, List.copyOf(selected)));
            }
        }
        // Validate the author's original position before adding condition anchors. Otherwise a
        // nonquoted condition could disguise a position supported only by somebody else's quote.
        CommentPositionsResearch.validate(restored, input, checkQuotedOnly, allowNoPosition, references);
        for (var update : pending) {
            var merged = new LinkedHashSet<String>();
            update.position().path("positionQuoteRefs").forEach(ref -> merged.add(ref.asText()));
            merged.addAll(update.refs());
            update.position().set("positionQuoteRefs", mapper.valueToTree(merged));
        }
        return restored;
    }

    private static ReaderValidationFailure invalid() {
        return new ReaderValidationFailure("INVALID_PERSPECTIVE", "/commentPositions/qualificationQuoteRefs");
    }
}
