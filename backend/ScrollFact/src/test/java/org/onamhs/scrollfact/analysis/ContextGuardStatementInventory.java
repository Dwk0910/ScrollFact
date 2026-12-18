package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ContextGuard.object;

/**
 * B854 research-only extension of B752's lossless mechanical sentence spans to inventory.
 * A complete receipt is not evidence that a condition was correctly found or rejected.
 * No source, candidate, warning card, or user-facing paragraph is manufactured here.
 * Extra receipt output must be measured for latency/tokens before any production adoption.
 */
final class ContextGuardStatementInventory {
    private ContextGuardStatementInventory() {}

    static final String PROMPT = """
Research inventory coverage: sourceStatements repeats each source as complete, lossless mechanical
reading spans with stable IDs and UTF-16 start/end offsets. These spans do not define independent
claims. Read every span with its full source, headings and surrounding context, already supplied.
For each inspection row also return statementReviews for EVERY statement ID of that source once.
Each review has statementId, status (found, none, uncertain), and itemIndexes (zero-based indexes
into that SAME inspection row's items). Do not stop after finding one qualification in a source.
found means this span contains part of a collected qualification: include the indexes of the items
whose exact original quotes overlap the span. An item crossing reading spans can be referenced by
more than one review. Every collected item must be assigned to at least one found review.
none means no qualification was found in that span; uncertain means its role remains unresolved.
none and uncertain have empty itemIndexes. Review later sentences even after an earlier found.
Keep the existing source status rule: any collected items require source status found, even when
another statement is uncertain. With no items use uncertain if any statement is uncertain, otherwise
none. Do not invent an item just to complete these receipts, or mark uncertain statements as none.
The existing item reasons remain the only required explanations; no extra statement reason is needed.
This reports which spans were inspected, not semantic accuracy or document-wide link completeness.
""";

    static boolean enabled(JsonNode data) {
        if (data.has("statementInventory") && !data.path("statementInventory").isBoolean())
            throw invalid("option_boolean");
        return data.path("statementInventory").asBoolean(false);
    }

    static JsonNode request(JsonNode data, EvaluationInput input, ObjectMapper mapper) throws Exception {
        boolean enabled = enabled(data);
        var scope = ContextGuardSourceScope.from(data, input);
        var request = ContextGuardConditionInventory.request(input, scope, mapper);
        if (!enabled) return request;

        var payload = (ObjectNode) mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        payload.set("sourceStatements", mapper.valueToTree(statements(scope)));
        ((ObjectNode) request.at("/contents/0/parts/0")).put("text", mapper.writeValueAsString(payload));
        var system = (ObjectNode) request.at("/systemInstruction/parts/0");
        // Preserve the complete current inventory prompt and every existing failure lesson.
        system.put("text", system.path("text").asText() + "\n" + PROMPT);
        var row = (ObjectNode) request.at("/generationConfig/responseJsonSchema/properties/inspections/items");
        var review = object("statementId", Map.of("type", "string"),
                "status", Map.of("type", "string", "enum", List.of("found", "none", "uncertain")),
                "itemIndexes", Map.of("type", "array", "items", Map.of("type", "integer", "minimum", 0)));
        ((ObjectNode) row.path("properties")).set("statementReviews",
                mapper.valueToTree(Map.of("type", "array", "items", review)));
        ((ArrayNode) row.path("required")).add("statementReviews");
        return request;
    }

    static JsonNode validate(JsonNode output, JsonNode data, EvaluationInput input, ObjectMapper mapper) {
        var scope = ContextGuardSourceScope.from(data, input);
        if (!enabled(data)) return ContextGuardConditionInventory.validate(output, input, scope, mapper);
        if (!ContextGuardConditionInventory.validEnvelope(output))
            throw ContextGuardConditionInventory.invalid("shape");
        // Apply the production source-row isolation before the extra statement audit. Invalid
        // sources cannot discard independent exact siblings or regain their raw items afterward.
        JsonNode clean = output.deepCopy();
        if (clean.path("inspections").isArray()) for (var row : clean.path("inspections"))
            if (row.isObject()) ((ObjectNode) row).remove("statementReviews");
        var sources = scope.texts();
        var result = (ObjectNode) ContextInventoryIsolation.checked(clean, input, sources.keySet(), scope, mapper);
        var spans = statements(scope);
        var checkedRows = attachValidatedReviews(result, output);
        var pendingSources = new LinkedHashSet<String>();
        result.path("unreviewedSourceIds").forEach(id -> pendingSources.add(id.asText()));
        var pendingStatements = new LinkedHashSet<String>();
        var issues = mapper.createArrayNode();
        int expectedCount = 0, receivedCount = 0, completedCount = 0;

        for (var source : spans.entrySet()) {
            String sourceId = source.getKey();
            var expected = new LinkedHashMap<String, Map<String, Object>>();
            for (var span : source.getValue()) expected.put((String) span.get("id"), span);
            expectedCount += expected.size();
            JsonNode row = checkedRows.get(sourceId);
            if (row == null || !row.path("statementReviews").isArray()) {
                pendingSources.add(sourceId);
                pendingStatements.addAll(expected.keySet());
                issue(issues, sourceId, "", "missing_statement_reviews", "statementReviews");
                continue;
            }
            var reviews = row.path("statementReviews");
            receivedCount += reviews.size();
            var counts = new HashMap<String, Integer>();
            for (var review : reviews) if (review.path("statementId").isTextual())
                counts.merge(review.path("statementId").asText(), 1, Integer::sum);
            var completed = new LinkedHashSet<String>();
            var assigned = new HashSet<Integer>();
            for (int reviewIndex = 0; reviewIndex < reviews.size(); reviewIndex++) {
                var review = reviews.get(reviewIndex);
                String id = review.path("statementId").asText();
                String location = "statementReviews/" + reviewIndex;
                String failure = null;
                if (!review.isObject() || !fields(review).equals(Set.of("statementId", "status", "itemIndexes"))
                        || !review.path("statementId").isTextual()) failure = "statement_shape";
                else if (!expected.containsKey(id)) failure = "unknown_statement";
                else if (counts.getOrDefault(id, 0) != 1) failure = "duplicate_statement";
                String status = review.path("status").asText();
                var indexes = review.path("itemIndexes");
                if (failure == null && (!review.path("status").isTextual()
                        || !Set.of("found", "none", "uncertain").contains(status))) failure = "statement_status";
                if (failure == null && (!indexes.isArray()
                        || (status.equals("found") == indexes.isEmpty()))) failure = "statement_items";
                var rowIndexes = new LinkedHashSet<Integer>();
                if (failure == null) for (var index : indexes) {
                    if (!index.isIntegralNumber() || !index.canConvertToInt()
                            || index.intValue() < 0 || index.intValue() >= row.path("items").size()) {
                        failure = "item_index_out_of_range"; break;
                    }
                    if (!rowIndexes.add(index.intValue())) { failure = "duplicate_item_index"; break; }
                    String quote = row.path("items").get(index.intValue()).path("quote").asText();
                    failure = overlapFailure(sources.get(sourceId), quote, expected.get(id));
                    if (failure != null) break;
                }
                if (failure != null) {
                    pendingSources.add(sourceId);
                    issue(issues, sourceId, id, failure, location);
                } else if (status.equals("uncertain")) {
                    pendingSources.add(sourceId);
                    issue(issues, sourceId, id, "statement_uncertain", location);
                } else {
                    completed.add(id);
                    assigned.addAll(rowIndexes);
                }
            }
            for (String id : expected.keySet()) if (!completed.contains(id)) {
                pendingSources.add(sourceId);
                pendingStatements.add(id);
                if (!counts.containsKey(id)) issue(issues, sourceId, id, "missing_statement", "statementReviews");
            }
            for (int i = 0; i < row.path("items").size(); i++) if (!assigned.contains(i)) {
                pendingSources.add(sourceId);
                issue(issues, sourceId, "", "unassigned_item", "items/" + i);
            }
            completedCount += completed.size();
        }
        result.set("unreviewedSourceIds", mapper.valueToTree(pendingSources));
        var report = result.putObject("statementInventory");
        report.put("status", issues.isEmpty() ? "receipts_complete" : "receipts_partial")
                .put("receiptScope", "validated_source_rows_only")
                .put("semanticValidated", false)
                .put("expectedStatementCount", expectedCount).put("receivedStatementCount", receivedCount)
                .put("completedStatementCount", completedCount);
        report.set("unreviewedStatementIds", mapper.valueToTree(pendingStatements));
        report.set("issues", issues);
        if (!issues.isEmpty()) result.put("status", "inventory_partial");
        return result;
    }

    private static Map<String, JsonNode> attachValidatedReviews(ObjectNode inventory, JsonNode original) {
        var originals = new LinkedHashMap<String, List<JsonNode>>();
        for (var row : original.path("inspections")) if (row.isObject() && row.path("sourceId").isTextual())
            originals.computeIfAbsent(row.path("sourceId").asText(), ignored -> new ArrayList<>()).add(row);
        var checked = new LinkedHashMap<String, JsonNode>();
        for (var row : inventory.path("inspections")) {
            String id = row.path("sourceId").asText();
            var matches = originals.getOrDefault(id, List.of());
            // A duplicate, quarantined, or re-opened source has no trusted statement receipts.
            // Compare the entire row without the research field, rather than trusting the ID.
            if (matches.size() == 1) {
                var raw = matches.get(0);
                ObjectNode withoutReviews = raw.deepCopy(); withoutReviews.remove("statementReviews");
                if (withoutReviews.equals(row) && raw.has("statementReviews"))
                    ((ObjectNode) row).set("statementReviews", raw.path("statementReviews").deepCopy());
            }
            checked.put(id, row);
        }
        return checked;
    }

    private static Map<String, List<Map<String, Object>>> statements(ContextGuardSourceScope scope) {
        var spans = new LinkedHashMap<String, List<Map<String, Object>>>();
        scope.texts().forEach((id, text) ->
                spans.put(id, ContextGuardPairProbe.statements(id, text)));
        return spans;
    }

    private static Set<String> fields(JsonNode node) {
        var fields = new HashSet<String>(); node.fieldNames().forEachRemaining(fields::add); return fields;
    }

    private static void issue(ArrayNode issues, String sourceId, String statementId, String reason, String location) {
        issues.addObject().put("sourceId", sourceId).put("statementId", statementId)
                .put("reason", reason).put("location", location);
    }

    private static String overlapFailure(String source, String quote, Map<String, Object> span) {
        int start = (Integer) span.get("start"), end = (Integer) span.get("end");
        // Items have no offsets. Repeated verbatim quotes therefore cannot establish which
        // occurrence the model selected; keep the exact candidate, but leave the receipt pending.
        // Even unique overlap proves an address only, not the qualification's semantic location.
        int at = source.indexOf(quote);
        if (at < 0) return "item_quote_outside_statement";
        if (source.indexOf(quote, at + 1) >= 0) return "item_quote_ambiguous_occurrence";
        int a = Math.max(start, at), b = Math.min(end, at + quote.length());
        return a < b && !source.substring(a, b).isBlank() ? null : "item_quote_outside_statement";
    }

    private static ReaderValidationFailure invalid(String where) {
        return new ReaderValidationFailure("CONTEXT_STATEMENT_INVENTORY", where);
    }
}
