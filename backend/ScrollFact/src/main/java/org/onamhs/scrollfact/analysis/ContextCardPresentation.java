package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Opt-in presentation experiment: one generated explanation instead of three factual retellings.
 * Neutral server labels do not validate a relationship or certify the explanation's meaning.
 * Restored output MUST still pass ContextGuardAnchorReview's source/index/receipt validation.
 */
final class ContextCardPresentation {
    private ContextCardPresentation() {}

    static final String FLAG = "focusedPresentation";
    static final String INVALID_CARD_FIELD = "presentationContractError";
    static final String MARKER = "[SCROLLFACT_FOCUSED_PRESENTATION_V1]";
    private static final Set<String> LEGACY_FIELDS =
        Set.of("kind", "heading", "relatedProposalIndexes", "explanation", "boundary");
    private static final Set<String> FOCUSED_FIELDS =
        Set.of("kind", "relatedProposalIndexes", "explanation");
    private static final String LEGACY_LIMITS =
        "Keep heading within 100, explanation within 700 and boundary within 350 characters.\n";
    private static final String LESSON_INTRO =
        "These four supplementary lessons concern wording fidelity. They are teaching material, not this original or verified evidence. Read all four without copying their facts or IDs. The existing rows schema and review scope remain unchanged.\n";
    private static final String FOCUSED_LESSON_INTRO =
        "These four supplementary lessons concern wording fidelity. They are teaching material, not this original or verified evidence. Preserve their semantic lessons without copying their facts or IDs. Legacy headings and boundaries in examples are NOT output fields: return only the current focused card schema.\n";

    static final String WRITING_INSTRUCTIONS = """
        [SCROLLFACT_FOCUSED_PRESENTATION_V1]
        The server supplies a neutral heading and a source-reading label. Do NOT generate heading,
        boundary, a replacement title, a checklist, or a separate reassurance. A non-null card has
        ONLY kind, relatedProposalIndexes and explanation. Comparisons and review scope stay unchanged.
        explanation is the only reader-facing factual prose you write. In calm Korean 해요체, connect
        the actual anchor claim to ALL supported applicable conditions in one coherent explanation.
        Preserve the actor, action, method, object, purpose, trigger, timing, scope, negation, degree
        of certainty, numerical precision, alternatives and exceptions wherever they affect meaning.
        Keep each condition with its own action: a requirement for retaining a feature is not a
        requirement for every migration; a remedy after failure is not a prerequisite for normal use.
        If a condition applies only when the user wants a particular result, say that purpose in
        the same explanation. Preserve OR versus AND and approximate versus exact quantities.
        An examples list is not an exhaustive list. Do not add only or 만 unless that exclusive
        scope is established by the original. Do not turn a cited permission into an obligation.
        Do not replace a real condition with a generic warning or repeat the anchor as a summary.
        Do not add a paragraph about what all other actions do, do not do, or what the whole document
        does not explain. Give no unsupported absence, safety, no-effect or unrestricted-use assurance.
        If the relationship or its applicable conditions cannot be stated faithfully, retain
        uncertainty/card=null under the existing review rules; never hide a condition to fit the text.
        Keep explanation within 700 characters. This reduced wording contract is not proof of
        semantic accuracy and does not change source, proposal-index, or completeness requirements.
        """;

    private static final Map<String, String> HEADINGS = Map.of(
        "condition", "관련 조건", "scope", "적용 범위", "attribution", "발언의 출처",
        "uncertainty", "관련 표현", "statistic", "수치의 맥락", "contradiction", "연결된 설명");
    static final String SOURCE_READING_GUIDANCE = "연결된 원문에서 설명의 근거를 함께 읽어보세요.";

    /** A boolean is the entire mode contract. Unknown strings/versions must not become false. */
    static boolean enabled(JsonNode data) {
        if (data == null || !data.isObject()) throw invalid("options_object");
        if (data.has(FLAG) && !data.path(FLAG).isBoolean()) throw invalid("focused_presentation_boolean");
        return data.path(FLAG).asBoolean(false);
    }

    /** Legacy mode returns the same node, preserving schema, field order and serialized bytes. */
    static JsonNode request(JsonNode data, JsonNode payload, ObjectMapper mapper) throws IOException {
        if (!enabled(data)) return payload;
        if (payload == null || !payload.isObject()) throw invalid("request_object");
        var source = payload.at("/systemInstruction/parts/0/text");
        if (!source.isTextual()) throw invalid("system_instruction");
        String instructions = source.asText();
        FailureLessons.requireComplete(instructions);
        if (instructions.contains(MARKER)) throw invalid("already_focused_request");
        String lessons = ContextGuardAnchorReview.presentationLessons(mapper);
        String rewritten = writingInstructions(instructions, lessons);

        var result = (ObjectNode) payload.deepCopy();
        var schema = result.at("/generationConfig/responseJsonSchema/properties/rows/items/properties/card");
        if (!(schema instanceof ObjectNode card) || !fields(card.path("properties"), LEGACY_FIELDS)
                || !requiredFields(card.path("required"), LEGACY_FIELDS)
                || !card.path("additionalProperties").isBoolean() || card.path("additionalProperties").asBoolean()
                || !card.path("type").equals(mapper.valueToTree(List.of("object", "null")))) {
            throw invalid("legacy_card_schema");
        }
        ((ObjectNode) card.path("properties")).remove(List.of("heading", "boundary"));
        var required = mapper.createArrayNode();
        for (var field : card.path("required")) {
            if (!Set.of("heading", "boundary").contains(field.asText())) required.add(field.deepCopy());
        }
        card.set("required", required);
        ((ObjectNode) result.at("/systemInstruction/parts/0")).put("text", rewritten);
        FailureLessons.verifyPayload(mapper.writeValueAsBytes(result));
        return result;
    }

    private static String writingInstructions(String original, String lessons) {
        String legacy = ContextGuardAnchorReview.ORIGINAL_WRITING_INSTRUCTIONS;
        String fidelity = ContextGuardAnchorReview.FIDELITY_WRITING_INSTRUCTIONS;
        boolean hasLegacy = exactlyOnce(original, legacy), hasFidelity = exactlyOnce(original, fidelity);
        if (hasLegacy == hasFidelity || !exactlyOnce(original, LEGACY_LIMITS)) throw invalid("writing_instruction_anchor");
        String rewritten = original.replace(hasFidelity ? fidelity : legacy, WRITING_INSTRUCTIONS)
            .replace(LEGACY_LIMITS, "");
        String marker = ContextGuardAnchorReview.PRESENTATION_MARKER;
        if (original.contains(marker)) {
            if (!exactlyOnce(original, marker) || !exactlyOnce(original, lessons)
                    || !exactlyOnce(original, LESSON_INTRO)) throw invalid("supplementary_lessons");
            rewritten = rewritten.replace(LESSON_INTRO, FOCUSED_LESSON_INTRO);
        } else {
            // Focused mode keeps all 101 existing examples and also supplies the same four lessons.
            if (original.contains(lessons)) throw invalid("supplementary_marker");
            rewritten += "\n\n" + marker + "\n" + FOCUSED_LESSON_INTRO + lessons;
        }
        return rewritten;
    }

    /**
     * Add only server-owned labels. A malformed card is deliberately left invalid for the strict
     * anchor validator, which keeps its proposals pending without erasing valid sibling anchors.
     * Never silently delete an unknown/generated heading or boundary and accept that card.
     */
    static JsonNode restore(JsonNode data, JsonNode output) {
        if (!enabled(data)) return output;
        if (!fields(output, Set.of("rows")) || !output.path("rows").isArray()) throw invalid("output_shape");
        var restored = (ObjectNode) output.deepCopy();
        for (var row : restored.path("rows")) {
            // Unknown/malformed row fields are checked by the existing anchor contract.
            if (!row.isObject() || !row.has("card") || row.path("card").isNull()) continue;
            var raw = row.path("card");
            String failure = cardFailure(raw);
            if (failure != null) {
                if (raw instanceof ObjectNode bad) bad.put(INVALID_CARD_FIELD, failure);
                continue;
            }
            var card = (ObjectNode) raw;
            card.put("heading", HEADINGS.get(card.path("kind").asText()));
            card.put("boundary", SOURCE_READING_GUIDANCE);
        }
        return restored;
    }

    private static String cardFailure(JsonNode card) {
        if (!fields(card, FOCUSED_FIELDS)) return "focused_card_fields";
        if (!card.path("kind").isTextual() || !HEADINGS.containsKey(card.path("kind").asText())) return "focused_card_kind";
        if (!card.path("explanation").isTextual() || card.path("explanation").asText().isBlank()
                || card.path("explanation").asText().length() > 700) return "focused_card_explanation";
        if (!card.path("relatedProposalIndexes").isArray() || card.path("relatedProposalIndexes").isEmpty()) return "focused_card_indexes";
        var seen = new HashSet<Integer>();
        for (var index : card.path("relatedProposalIndexes")) {
            if (!index.isIntegralNumber() || !index.canConvertToInt() || index.intValue() < 0
                    || !seen.add(index.intValue())) return "focused_card_indexes";
        }
        return null;
    }

    private static boolean fields(JsonNode value, Set<String> expected) {
        if (value == null || !value.isObject()) return false;
        var actual = new HashSet<String>(); value.fieldNames().forEachRemaining(actual::add);
        return expected.equals(actual);
    }
    private static boolean requiredFields(JsonNode value, Set<String> expected) {
        if (!value.isArray() || value.size() != expected.size()) return false;
        var actual = new HashSet<String>();
        for (var field : value) if (!field.isTextual() || !actual.add(field.asText())) return false;
        return actual.equals(expected);
    }
    private static boolean exactlyOnce(String text, String part) {
        int start = text.indexOf(part); return start >= 0 && start == text.lastIndexOf(part);
    }
    private static ReaderValidationFailure invalid(String location) {
        return new ReaderValidationFailure("CONTEXT_CARD_PRESENTATION", location);
    }
}
