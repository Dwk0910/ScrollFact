package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardStatementInventoryTest {
    final ObjectMapper json = new ObjectMapper();
    final EvaluationInput input = new EvaluationInput(new DocumentInfo("https://example.test", ""),
            List.of(new Passage("a", "p", "Members may reserve two rooms. Guests may reserve one room. Read more."),
                    new Passage("b", "p", "Reservations close on Friday.")), List.of());

    ObjectNode data(boolean enabled) {
        var data = (ObjectNode) json.valueToTree(input); data.put("statementInventory", enabled); return data;
    }
    ObjectNode output() {
        var output = json.createObjectNode(); var rows = output.putArray("inspections");
        var a = rows.addObject().put("sourceId", "a").put("status", "found").put("reason", "회원과 방문자의 예약 제한");
        var items = a.putArray("items");
        item(items, "Members may reserve two rooms."); item(items, "Guests may reserve one room.");
        var reviews = a.putArray("statementReviews");
        review(reviews, "a:s1", "found", 0); review(reviews, "a:s2", "found", 1); review(reviews, "a:s3", "none");
        var b = rows.addObject().put("sourceId", "b").put("status", "found").put("reason", "예약 기한");
        item(b.putArray("items"), "Reservations close on Friday.");
        review(b.putArray("statementReviews"), "b:s1", "found", 0);
        return output;
    }
    void item(ArrayNode items, String quote) {
        items.addObject().put("quote", quote).put("kind", "limit").put("reason", "원문에 명시된 예약 제한입니다.");
    }
    ObjectNode review(ArrayNode reviews, String id, String status, int... indexes) {
        var row = reviews.addObject().put("statementId", id).put("status", status);
        var values = row.putArray("itemIndexes"); for (int index : indexes) values.add(index); return row;
    }
    JsonNode validate(JsonNode output) { return ContextGuardStatementInventory.validate(output, data(true), input, json); }
    Set<String> strings(JsonNode values) {
        var result = new LinkedHashSet<String>(); values.forEach(value -> result.add(value.asText())); return result;
    }
    Set<String> issues(JsonNode result) {
        var reasons = new HashSet<String>();
        result.at("/statementInventory/issues").forEach(issue -> reasons.add(issue.path("reason").asText()));
        return reasons;
    }
    void assertSourceAPendingAndAllExactCandidatesKept(JsonNode result) {
        assertEquals(Set.of("a"), strings(result.path("unreviewedSourceIds")));
        assertEquals(List.of("a:condition-1", "a:condition-2", "b:condition-1"),
                json.convertValue(result.path("unlinkedCandidateIds"), List.class));
        assertEquals(3, result.path("candidates").size());
        assertFalse(result.at("/statementInventory/semanticValidated").asBoolean(true));
    }

    @Test void disabledAndAbsentModesKeepOriginalRequestAndResultByteForByte() throws Exception {
        var baseline = ContextGuardConditionInventory.request(input, json);
        var plainOutput = output();
        plainOutput.path("inspections").forEach(row -> ((ObjectNode) row).remove("statementReviews"));
        var expected = ContextGuardConditionInventory.validate(plainOutput, input, json);
        for (var data : List.of(json.valueToTree(input), data(false))) {
            assertArrayEquals(json.writeValueAsBytes(baseline),
                    json.writeValueAsBytes(ContextGuardStatementInventory.request(data, input, json)));
            assertArrayEquals(json.writeValueAsBytes(expected),
                    json.writeValueAsBytes(ContextGuardStatementInventory.validate(plainOutput, data, input, json)));
        }
    }

    @Test void flagMustBeBooleanInsteadOfSilentlySelectingAnotherMode() {
        for (var value : List.of(json.getNodeFactory().textNode("true"), json.getNodeFactory().numberNode(1),
                json.getNodeFactory().nullNode())) {
            var data = data(true); data.set("statementInventory", value);
            assertThrows(ReaderValidationFailure.class, () -> ContextGuardStatementInventory.request(data, input, json));
            assertThrows(ReaderValidationFailure.class, () -> ContextGuardStatementInventory.validate(output(), data, input, json));
        }
    }

    @Test void addsOnlyLosslessB752SpansAndReceiptsPreservingAllSourcesContextLessonsAndBudget() throws Exception {
        var baseline = ContextGuardConditionInventory.request(input, json);
        var request = ContextGuardStatementInventory.request(data(true), input, json);
        var payload = (ObjectNode) json.readTree(request.at("/contents/0/parts/0/text").asText());
        var spans = payload.remove("sourceStatements");
        assertEquals(json.readTree(baseline.at("/contents/0/parts/0/text").asText()), payload);
        for (var source : ContextGuardQuoteReferences.sources(input).entrySet()) {
            assertEquals(json.valueToTree(ContextGuardPairProbe.statements(source.getKey(), source.getValue())), spans.path(source.getKey()));
            var reconstructed = new StringBuilder(); int cursor = 0;
            for (var span : spans.path(source.getKey())) {
                assertEquals(cursor, span.path("start").asInt());
                assertEquals(source.getValue().substring(cursor, span.path("end").asInt()), span.path("text").asText());
                cursor = span.path("end").asInt(); reconstructed.append(span.path("text").asText());
            }
            assertEquals(source.getValue(), reconstructed.toString());
        }
        assertEquals(baseline.at("/systemInstruction/parts/0/text").asText() + "\n" + ContextGuardStatementInventory.PROMPT,
                request.at("/systemInstruction/parts/0/text").asText());
        assertEquals(baseline.at("/generationConfig/maxOutputTokens"), request.at("/generationConfig/maxOutputTokens"));
        assertFalse(request.at("/generationConfig").has("thinkingConfig"));
        var rowSchema = (ObjectNode) request.at("/generationConfig/responseJsonSchema/properties/inspections/items");
        assertTrue(strings(rowSchema.path("required")).contains("statementReviews"));
        ((ObjectNode) rowSchema.path("properties")).remove("statementReviews");
        var required = json.createArrayNode(); rowSchema.path("required").forEach(name -> {
            if (!name.asText().equals("statementReviews")) required.add(name);
        }); rowSchema.set("required", required);
        assertEquals(baseline.at("/generationConfig"), request.at("/generationConfig"));
    }

    @Test void completeReceiptsKeepBothQualificationsWithoutClaimingSemanticAccuracy() {
        var original = output(); var before = original.deepCopy(); var result = validate(original);
        assertEquals(before, original); assertEquals(before.path("inspections"), result.path("inspections"));
        assertEquals(3, result.path("candidates").size()); assertTrue(result.path("unreviewedSourceIds").isEmpty());
        assertEquals(4, result.at("/statementInventory/expectedStatementCount").asInt());
        assertEquals(4, result.at("/statementInventory/receivedStatementCount").asInt());
        assertEquals(4, result.at("/statementInventory/completedStatementCount").asInt());
        assertEquals("receipts_complete", result.at("/statementInventory/status").asText());
        assertFalse(result.at("/statementInventory/semanticValidated").asBoolean(true));
    }

    @Test void missingReceiptDoesNotMakeAnEarlierFoundItemCompleteTheSource() {
        var output = output(); ((ArrayNode) output.at("/inspections/0/statementReviews")).remove(1);
        var result = validate(output); assertSourceAPendingAndAllExactCandidatesKept(result);
        assertEquals(Set.of("a:s2"), strings(result.at("/statementInventory/unreviewedStatementIds")));
        assertTrue(issues(result).containsAll(Set.of("missing_statement", "unassigned_item")));
        ((ObjectNode) output.at("/inspections/0")).remove("statementReviews");
        result = validate(output); assertSourceAPendingAndAllExactCandidatesKept(result);
        assertEquals(Set.of("a:s1", "a:s2", "a:s3"), strings(result.at("/statementInventory/unreviewedStatementIds")));
    }

    @Test void duplicateStatementNeverUsesFirstReceiptAndUnknownOrForeignIdsStayPending() {
        for (String id : List.of("a:s1", "unknown", "b:s1")) {
            var output = output(); var reviews = (ArrayNode) output.at("/inspections/0/statementReviews");
            review(reviews, id, "none"); var result = validate(output);
            assertSourceAPendingAndAllExactCandidatesKept(result);
            assertTrue(issues(result).contains(id.equals("a:s1") ? "duplicate_statement" : "unknown_statement"));
            if (id.equals("a:s1")) assertTrue(strings(result.at("/statementInventory/unreviewedStatementIds")).contains("a:s1"));
        }
    }

    @Test void invalidIndexesWrongSentenceAndUnassignedItemsAreSourcePendingNotCandidateLoss() {
        for (int index : new int[]{-1, 2, 1}) {
            var output = output(); ((ObjectNode) output.at("/inspections/0/statementReviews/0")).putArray("itemIndexes").add(index);
            var result = validate(output); assertSourceAPendingAndAllExactCandidatesKept(result);
            assertTrue(issues(result).contains(index == 1 ? "item_quote_outside_statement" : "item_index_out_of_range"));
        }
        for (JsonNode value : List.of(json.getNodeFactory().textNode("0"), json.getNodeFactory().numberNode(0.0),
                json.getNodeFactory().numberNode(Long.MAX_VALUE))) {
            var output = output(); ((ObjectNode) output.at("/inspections/0/statementReviews/0")).putArray("itemIndexes").add(value);
            var result = validate(output); assertSourceAPendingAndAllExactCandidatesKept(result);
            assertTrue(issues(result).contains("item_index_out_of_range"));
        }
        var output = output(); ((ArrayNode) output.at("/inspections/0/statementReviews/0/itemIndexes")).add(0);
        assertTrue(issues(validate(output)).contains("duplicate_item_index"));
        output = output(); var row = (ObjectNode) output.at("/inspections/0/statementReviews/1");
        row.put("status", "none"); row.putArray("itemIndexes");
        var result = validate(output); assertSourceAPendingAndAllExactCandidatesKept(result);
        assertTrue(issues(result).contains("unassigned_item"));
    }

    @Test void uncertainRemainsPendingAlongsideAValidFoundCandidateAndNoneCannotCarryIndexes() {
        for (String status : List.of("uncertain", "none")) {
            var output = output(); var review = (ObjectNode) output.at("/inspections/0/statementReviews/2");
            review.put("status", status);
            if (status.equals("none")) review.putArray("itemIndexes").add(0);
            var result = validate(output); assertSourceAPendingAndAllExactCandidatesKept(result);
            assertTrue(issues(result).contains(status.equals("uncertain") ? "statement_uncertain" : "statement_items"));
        }
    }

    @Test void malformedStatementFieldsKeepCandidatesAndWrongOriginalQuotesAreIsolatedBySource() {
        var output = output(); ((ObjectNode) output.at("/inspections/0/statementReviews/0")).put("reason", "Unrequested extra field");
        var result = validate(output); assertSourceAPendingAndAllExactCandidatesKept(result);
        assertTrue(issues(result).contains("statement_shape"));
        output = output(); ((ObjectNode) output.at("/inspections/0/items/0")).put("quote", "Members may reserve three rooms.");
        var before = output.deepCopy(); result = validate(output);
        assertEquals(before, output);
        assertEquals(Set.of("a"), strings(result.path("unreviewedSourceIds")));
        assertEquals(1, result.path("candidates").size());
        assertEquals("b:condition-1", result.at("/candidates/0/id").asText());
        assertEquals("uncertain", result.at("/inspections/0/status").asText());
        assertTrue(result.at("/inspections/0/items").isEmpty());
        assertFalse(result.at("/inspections/0").has("statementReviews"));
        assertEquals(Set.of("a:s1", "a:s2", "a:s3"), strings(result.at("/statementInventory/unreviewedStatementIds")));
        assertThrows(ReaderValidationFailure.class, () -> validate(null));
    }

    @Test void statusNoneWithAnItemKeepsNormalSiblingsButDoesNotReinjectItsRawItemsOrReceipts() {
        var output = output(); ((ObjectNode) output.at("/inspections/1")).put("status", "none");
        var before = output.deepCopy(); var result = validate(output);
        assertEquals(before, output);
        assertEquals(List.of("a:condition-1", "a:condition-2"), json.convertValue(result.path("unlinkedCandidateIds"), List.class));
        assertEquals(Set.of("b"), strings(result.path("unreviewedSourceIds")));
        assertEquals(Set.of("b:s1"), strings(result.at("/statementInventory/unreviewedStatementIds")));
        assertEquals("uncertain", result.at("/inspections/1/status").asText());
        assertTrue(result.at("/inspections/1/items").isEmpty());
        assertFalse(result.at("/inspections/1").has("statementReviews"));
        assertEquals(before.at("/inspections/0"), result.at("/inspections/0"));
        assertEquals(3, result.at("/statementInventory/receivedStatementCount").asInt());
        assertEquals(3, result.at("/statementInventory/completedStatementCount").asInt());
        assertEquals("validated_source_rows_only", result.at("/statementInventory/receiptScope").asText());
        assertEquals("items", result.at("/collectionIssues/0/reason").asText());
        assertEquals("inventory_partial", result.path("status").asText());
    }

    @Test void duplicateSourceRowsArePendingRatherThanSelectingTheFirstOrLastReceipt() {
        for (boolean conflicting : List.of(false, true)) {
            var output = output(); var duplicate = (ObjectNode) output.at("/inspections/0").deepCopy();
            if (conflicting) { duplicate.put("status", "none"); duplicate.putArray("items"); }
            ((ArrayNode) output.path("inspections")).add(duplicate);
            var result = validate(output);
            assertEquals(2, result.path("inspections").size());
            assertEquals("uncertain", result.at("/inspections/0/status").asText());
            assertFalse(result.at("/inspections/0").has("statementReviews"));
            assertEquals(1, result.path("candidates").size());
            assertEquals("b:condition-1", result.at("/candidates/0/id").asText());
            assertEquals(Set.of("a"), strings(result.path("unreviewedSourceIds")));
            assertEquals(Set.of("a:s1", "a:s2", "a:s3"), strings(result.at("/statementInventory/unreviewedStatementIds")));
            assertEquals(1, result.at("/statementInventory/completedStatementCount").asInt());
        }
    }

    @Test void entirelyMissingSourceRowsStayMissingAndPendingWithoutInventedNoneReceipts() {
        var output = output(); ((ArrayNode) output.path("inspections")).remove(1);
        var result = validate(output);
        assertEquals(1, result.path("inspections").size());
        assertEquals(2, result.path("candidates").size());
        assertEquals(Set.of("b"), strings(result.path("unreviewedSourceIds")));
        assertEquals(Set.of("b:s1"), strings(result.at("/statementInventory/unreviewedStatementIds")));
        assertEquals(4, result.at("/statementInventory/expectedStatementCount").asInt());
        assertEquals(3, result.at("/statementInventory/completedStatementCount").asInt());
        assertEquals("inventory_partial", result.path("status").asText());
    }

    @Test void isolationIsOptInAndDefaultStillUsesOriginalStrictValidation() {
        var badQuote = output(); ((ObjectNode) badQuote.at("/inspections/0/items/0")).put("quote", "Changed quote.");
        var badStatus = output(); ((ObjectNode) badStatus.at("/inspections/1")).put("status", "none");
        for (var malformed : List.of(badQuote, badStatus)) for (var data : List.of(json.valueToTree(input), data(false)))
            assertThrows(ReaderValidationFailure.class,
                    () -> ContextGuardStatementInventory.validate(malformed, data, input, json));
    }

    @Test void exactQuoteMayCoverMultipleSpansButWhitespaceIntersectionDoesNotCount() {
        var output = output(); var a = (ObjectNode) output.at("/inspections/0");
        item(a.putArray("items"), "Members may reserve two rooms. Guests may reserve one room.");
        ((ObjectNode) a.at("/statementReviews/1")).putArray("itemIndexes").add(0);
        var result = validate(output); assertTrue(result.path("unreviewedSourceIds").isEmpty());
        assertEquals(2, result.path("candidates").size());
        // B752 includes the trailing space in s1. A leading-space quote from s2 must not
        // thereby become evidence for a found receipt in s1.
        ((ObjectNode) a.at("/items/0")).put("quote", " Guests may reserve one room.");
        result = validate(output); assertEquals(Set.of("a"), strings(result.path("unreviewedSourceIds")));
        assertTrue(issues(result).contains("item_quote_outside_statement"));
    }

    @Test void repeatedExactTextPreservesCandidateButCannotCertifyAnOccurrenceWithoutOffsets() {
        var repeated = new EvaluationInput(new DocumentInfo("https://example.test", ""),
                List.of(new Passage("a", "p", "Members may reserve. Members may reserve.")), List.of());
        var output = json.createObjectNode(); var row = output.putArray("inspections").addObject()
                .put("sourceId", "a").put("status", "found").put("reason", "원문 반복");
        item(row.putArray("items"), "Members may reserve.");
        var reviews = row.putArray("statementReviews"); review(reviews, "a:s1", "found", 0); review(reviews, "a:s2", "found", 0);
        var result = ContextGuardStatementInventory.validate(output, data(true), repeated, json);
        assertEquals(Set.of("a"), strings(result.path("unreviewedSourceIds")));
        assertEquals(Set.of("a:s1", "a:s2"), strings(result.at("/statementInventory/unreviewedStatementIds")));
        assertTrue(issues(result).contains("item_quote_ambiguous_occurrence"));
        assertEquals(1, result.path("candidates").size());
        ((ObjectNode) row.at("/items/0")).put("quote", repeated.passages().get(0).text());
        result = ContextGuardStatementInventory.validate(output, data(true), repeated, json);
        assertTrue(result.path("unreviewedSourceIds").isEmpty());
    }

    @Test void falseNoneCanStillBeSemanticallyWrongEvenWithAllReceiptsSoNeverClaimsQualityProof() {
        var output = output(); var a = (ObjectNode) output.at("/inspections/0");
        a.put("status", "none"); a.putArray("items");
        for (var row : a.path("statementReviews")) { ((ObjectNode) row).put("status", "none"); ((ObjectNode) row).putArray("itemIndexes"); }
        var result = validate(output);
        assertTrue(result.path("unreviewedSourceIds").isEmpty());
        assertEquals("receipts_complete", result.at("/statementInventory/status").asText());
        assertFalse(result.at("/statementInventory/semanticValidated").asBoolean(true));
    }

    @Test void sourceSignalsAndTheirUnreviewedStateAreNotRemovedByStatementReceipts() throws Exception {
        var measured = new EvaluationInput(new DocumentInfo("https://example.test", ""),
                List.of(new Passage("a", "p", "The interval is 33 minutes, plus or minus one minute.")), List.of());
        var base = ContextGuardConditionInventory.request(measured, json);
        var request = ContextGuardStatementInventory.request(data(true), measured, json);
        assertEquals(base.at("/generationConfig/responseJsonSchema/properties/signalReviews"),
                request.at("/generationConfig/responseJsonSchema/properties/signalReviews"));
        var original = json.readTree(base.at("/contents/0/parts/0/text").asText());
        var amended = json.readTree(request.at("/contents/0/parts/0/text").asText());
        assertEquals(original.path("sourceSignals"), amended.path("sourceSignals"));
        var output = json.createObjectNode(); var row = output.putArray("inspections").addObject()
                .put("sourceId", "a").put("status", "none").put("reason", "검토되지 않은 측정 정보");
        row.putArray("items"); review(row.putArray("statementReviews"), "a:s1", "none");
        var result = ContextGuardStatementInventory.validate(output, data(true), measured, json);
        assertEquals(Set.of("a"), strings(result.path("unreviewedSourceIds")));
    }

    @Test void researchHarnessRequiresFullUnchangedInputPromptSchemaAndRestoresReceiptDiagnostics() throws Exception {
        var data = data(true); var request = ContextGuardStatementInventory.request(data, input, json);
        GroqResearchReplay.validateCaptured("context-condition-inventory", data, request, input.passages(), json);
        var result = GroqResearchReplay.validateOutput("context-condition-inventory", output(), data, input.passages(), json);
        assertEquals(4, result.at("/statementInventory/completedStatementCount").asInt());
        var changed = request.deepCopy(); var payload = (ObjectNode) json.readTree(changed.at("/contents/0/parts/0/text").asText());
        ((ObjectNode) payload.path("sourceStatements")).remove("b");
        ((ObjectNode) changed.at("/contents/0/parts/0")).put("text", json.writeValueAsString(payload));
        assertThrows(IllegalArgumentException.class, () -> GroqResearchReplay.validateCaptured("context-condition-inventory", data, changed, input.passages(), json));
        var badPrompt = request.deepCopy(); ((ObjectNode) badPrompt.at("/systemInstruction/parts/0")).put("text", ContextGuardStatementInventory.PROMPT);
        assertThrows(IllegalArgumentException.class, () -> GroqResearchReplay.validateCaptured("context-condition-inventory", data, badPrompt, input.passages(), json));
        var wrongMode = data(false);
        assertThrows(IllegalArgumentException.class, () -> GroqResearchReplay.validateCaptured("context-condition-inventory", wrongMode, request, input.passages(), json));
    }
}
