package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContextCardPresentationTest {
    final ContextGraphAnchorReviewReplayTest fixture = new ContextGraphAnchorReviewReplayTest();
    final com.fasterxml.jackson.databind.ObjectMapper json = fixture.json;

    ObjectNode focused() { return json.createObjectNode().put("focusedPresentation", true); }
    JsonNode request(boolean fidelity) throws Exception {
        var data = fixture.data("claim", "other");
        data.put("presentationFidelity", fidelity);
        return ContextGraphAnchorReviewReplay.request(data, fixture.input, json);
    }
    ObjectNode focusedRow(String id, int index) {
        var row = fixture.row(id, "applicable", index);
        ((ObjectNode) row.path("card")).remove(List.of("heading", "boundary"));
        return row;
    }
    Set<String> fieldNames(JsonNode value) {
        var names = new HashSet<String>(); value.fieldNames().forEachRemaining(names::add); return names;
    }

    @Test void missingAndFalseFlagsLeaveLegacyBytesAndOutputIdentityUnchanged() throws Exception {
        for (boolean fidelity : List.of(false, true)) {
            var request = request(fidelity); var bytes = json.writeValueAsBytes(request);
            var output = fixture.output(fixture.row("claim", "applicable", 0));
            for (var data : List.of(json.createObjectNode(), json.createObjectNode().put("focusedPresentation", false))) {
                assertFalse(ContextCardPresentation.enabled(data));
                assertSame(request, ContextCardPresentation.request(data, request, json));
                assertArrayEquals(bytes, json.writeValueAsBytes(request));
                assertSame(output, ContextCardPresentation.restore(data, output));
            }
        }
    }

    @Test void invalidFlagsIncludingUnknownFutureModesFailAtBothEntryPoints() throws Exception {
        var request = request(false); var output = fixture.output();
        for (JsonNode flag : List.of(NullNode.instance, json.getNodeFactory().textNode("true"),
                json.getNodeFactory().textNode("focused-v2"), json.getNodeFactory().numberNode(1),
                json.createObjectNode(), json.createArrayNode())) {
            var data = json.createObjectNode().set("focusedPresentation", flag);
            assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.enabled(data));
            assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.request(data, request, json));
            assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.restore(data, output));
        }
        assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.enabled(null));
        assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.enabled(json.createArrayNode()));
    }

    @Test void focusedRequestRemovesOnlyTwoCardFieldsAndKeepsAllInputAndExamples() throws Exception {
        for (boolean fidelity : List.of(false, true)) {
            var base = request(fidelity); var before = base.deepCopy(); var options = focused(); var optionsBefore = options.deepCopy();
            var converted = ContextCardPresentation.request(options, base, json);
            assertEquals(before, base); assertEquals(optionsBefore, options);
            assertEquals(base.path("contents"), converted.path("contents"));
            var expectedConfig = (ObjectNode) base.path("generationConfig").deepCopy();
            var expectedCard = (ObjectNode) expectedConfig.at("/responseJsonSchema/properties/rows/items/properties/card");
            ((ObjectNode) expectedCard.path("properties")).remove(List.of("heading", "boundary"));
            var required = json.createArrayNode();
            for (var field : expectedCard.path("required"))
                if (!Set.of("heading", "boundary").contains(field.asText())) required.add(field.deepCopy());
            expectedCard.set("required", required);
            assertEquals(expectedConfig, converted.path("generationConfig"));
            assertEquals(Set.of("kind", "relatedProposalIndexes", "explanation"),
                fieldNames(converted.at("/generationConfig/responseJsonSchema/properties/rows/items/properties/card/properties")));
            String text = converted.at("/systemInstruction/parts/0/text").asText();
            assertTrue(text.contains(ContextCardPresentation.WRITING_INSTRUCTIONS));
            assertFalse(text.contains(ContextGuardAnchorReview.ORIGINAL_WRITING_INSTRUCTIONS));
            assertFalse(text.contains(ContextGuardAnchorReview.FIDELITY_WRITING_INSTRUCTIONS));
            assertFalse(text.contains("Keep heading within 100"));
            String lessons = ContextGuardAnchorReview.presentationLessons(json);
            assertTrue(text.contains(lessons));
            assertEquals(text.indexOf(lessons), text.lastIndexOf(lessons));
            assertEquals(text.indexOf(ContextGuardAnchorReview.PRESENTATION_MARKER), text.lastIndexOf(ContextGuardAnchorReview.PRESENTATION_MARKER));
            FailureLessons.verifyPayload(json.writeValueAsBytes(converted));
        }
    }

    @Test void unfamiliarOrAlreadyConvertedRequestContractIsNotSilentlyAccepted() throws Exception {
        var base = request(true);
        var future = (ObjectNode) base.deepCopy();
        ((ObjectNode) future.at("/generationConfig/responseJsonSchema/properties/rows/items/properties/card/properties"))
            .putObject("futureField").put("type", "string");
        assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.request(focused(), future, json));
        var missingRequired = (ObjectNode) base.deepCopy();
        ((ArrayNode) missingRequired.at("/generationConfig/responseJsonSchema/properties/rows/items/properties/card/required")).remove(0);
        assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.request(focused(), missingRequired, json));
        var open = (ObjectNode) base.deepCopy();
        ((ObjectNode) open.at("/generationConfig/responseJsonSchema/properties/rows/items/properties/card")).put("additionalProperties", true);
        assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.request(focused(), open, json));
        var converted = ContextCardPresentation.request(focused(), base, json);
        assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.request(focused(), converted, json));
    }

    @Test void changedPromptAnchorsAndMissingOrAlteredLessonsFailBeforeSending() throws Exception {
        var base = request(true); String original = base.at("/systemInstruction/parts/0/text").asText();
        String lessons = ContextGuardAnchorReview.presentationLessons(json);
        for (String broken : List.of(
                original.replace(ContextGuardAnchorReview.FIDELITY_WRITING_INSTRUCTIONS, "Write something else.\n"),
                original.replace("Keep heading within 100, explanation within 700 and boundary within 350 characters.\n", ""),
                original.replace(lessons, "{}"),
                original.replace(ContextGuardAnchorReview.PRESENTATION_MARKER, "[FUTURE_LESSONS]"))) {
            var changed = (ObjectNode) base.deepCopy();
            ((ObjectNode) changed.at("/systemInstruction/parts/0")).put("text", broken);
            assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.request(focused(), changed, json));
        }
        var missing101 = (ObjectNode) base.deepCopy();
        ((ObjectNode) missing101.at("/systemInstruction/parts/0")).put("text", ContextGuardAnchorReview.PROMPT);
        assertThrows(ApiFailure.class, () -> ContextCardPresentation.request(focused(), missing101, json));
    }

    @Test void restoringKnownKindsAddsOnlyNeutralServerLabelsAndDoesNotMutateEvidence() {
        for (String kind : ContextGuard.KINDS) {
            var row = focusedRow("claim", 0); ((ObjectNode) row.path("card")).put("kind", kind);
            var output = fixture.output(row); var before = output.deepCopy();
            var restored = ContextCardPresentation.restore(focused(), output);
            assertEquals(before, output);
            assertEquals(output.at("/rows/0/comparisons"), restored.at("/rows/0/comparisons"));
            var card = (ObjectNode) restored.at("/rows/0/card").deepCopy();
            assertTrue(card.path("heading").isTextual()); assertFalse(card.path("heading").asText().isBlank());
            assertEquals(ContextCardPresentation.SOURCE_READING_GUIDANCE, card.path("boundary").asText());
            card.remove(List.of("heading", "boundary"));
            assertEquals(output.at("/rows/0/card"), card);
        }
    }

    @Test void aGeneratedHeadingOrBoundaryIsNotDeletedAndAcceptedAsFocusedOutput() throws Exception {
        for (String field : List.of("heading", "boundary", "futureField")) {
            var bad = focusedRow("claim", 0); ((ObjectNode) bad.path("card")).put(field, "원문에 없는 무조건 보장");
            var output = fixture.output(bad, focusedRow("other", 1)); var before = output.deepCopy();
            var restored = ContextCardPresentation.restore(focused(), output);
            assertEquals(before, output);
            assertTrue(restored.at("/rows/0/card").has(ContextCardPresentation.INVALID_CARD_FIELD));
            assertEquals("원문에 없는 무조건 보장", restored.at("/rows/0/card").path(field).asText());
            var report = fixture.result(fixture.data("claim", "other"), restored);
            assertEquals(1, report.path("cards").size());
            assertEquals("other", report.at("/cards/0/anchor/sourceId").asText());
            assertEquals(1, report.path("graphUnreviewedLinks").size());
            assertEquals("partial", report.path("status").asText());
        }
    }

    @Test void malformedFocusedCardsRetainPendingAndDoNotEraseGoodSibling() throws Exception {
        var badCards = new java.util.ArrayList<ObjectNode>();
        for (String field : List.of("kind", "explanation", "relatedProposalIndexes")) {
            var card = (ObjectNode) focusedRow("claim", 0).path("card"); card.remove(field); badCards.add(card);
        }
        var unknownKind = (ObjectNode) focusedRow("claim", 0).path("card"); unknownKind.put("kind", "future-v2"); badCards.add(unknownKind);
        var tooLong = (ObjectNode) focusedRow("claim", 0).path("card"); tooLong.put("explanation", "가".repeat(701)); badCards.add(tooLong);
        var blank = (ObjectNode) focusedRow("claim", 0).path("card"); blank.put("explanation", "  "); badCards.add(blank);
        var numeric = (ObjectNode) focusedRow("claim", 0).path("card"); numeric.put("explanation", 1); badCards.add(numeric);
        for (JsonNode refs : List.of(json.createArrayNode(), json.createArrayNode().add("0"),
                json.createArrayNode().add(-1), json.createArrayNode().add(0).add(0),
                json.createArrayNode().add(Long.MAX_VALUE))) {
            var card = (ObjectNode) focusedRow("claim", 0).path("card"); card.set("relatedProposalIndexes", refs); badCards.add(card);
        }
        for (var card : badCards) {
            var bad = focusedRow("claim", 0); bad.set("card", card);
            var restored = ContextCardPresentation.restore(focused(), fixture.output(bad, focusedRow("other", 1)));
            assertTrue(restored.at("/rows/0/card").has(ContextCardPresentation.INVALID_CARD_FIELD));
            var report = fixture.result(fixture.data("claim", "other"), restored);
            assertEquals(1, report.path("cards").size()); assertEquals(1, report.path("graphUnreviewedLinks").size());
        }
    }

    @Test void nullCardAndRejectedComparisonsKeepExistingMeaning() throws Exception {
        var quiet = fixture.row("claim", "not_applicable", 0);
        var absent = focusedRow("other", 1); absent.putNull("card");
        var restored = ContextCardPresentation.restore(focused(), fixture.output(quiet, absent));
        assertTrue(restored.at("/rows/0/card").isNull()); assertTrue(restored.at("/rows/1/card").isNull());
        var report = fixture.result(fixture.data("claim", "other"), restored);
        assertTrue(report.path("cards").isEmpty());
        assertEquals(1, report.at("/graphScope/declinedReceipts").asInt());
        assertEquals(1, report.path("graphUnreviewedLinks").size());
    }

    @Test void conflictingCardOrWrongProposalIsStillRejectedByAnchorValidation() throws Exception {
        var conflict = fixture.row("claim", "not_applicable", 0);
        conflict.set("card", focusedRow("claim", 0).path("card"));
        var wrong = focusedRow("claim", 1);
        for (var bad : List.of(conflict, wrong)) {
            var report = fixture.result(fixture.data("claim", "other"),
                ContextCardPresentation.restore(focused(), fixture.output(bad, focusedRow("other", 1))));
            assertEquals(1, report.path("cards").size());
            assertEquals("other", report.at("/cards/0/anchor/sourceId").asText());
            assertEquals(1, report.path("graphUnreviewedLinks").size());
        }
    }

    @Test void unknownOutputEnvelopeFailsAndSuccessfulRestorationDoesNotClaimMeaningVerification() throws Exception {
        var future = fixture.output(); future.put("mode", "future-v2");
        assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.restore(focused(), future));
        assertThrows(ReaderValidationFailure.class, () -> ContextCardPresentation.restore(focused(), json.createObjectNode()));
        var report = fixture.result(fixture.data("claim"),
            ContextCardPresentation.restore(focused(), fixture.output(focusedRow("claim", 0))));
        assertEquals(1, report.path("cards").size());
        for (String flag : List.of("semanticAccuracyVerified", "fullSourceCoverageVerified", "outsideGraphRelationsReviewed"))
            assertFalse(report.path("graphScope").path(flag).asBoolean(true));
    }
}
