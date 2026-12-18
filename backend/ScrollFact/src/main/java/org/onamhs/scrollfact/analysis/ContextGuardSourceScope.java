package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** An explicit, immutable source boundary. Conversation membership is not agreement,
 * authorship of embedded quotations, or evidence that a proposed connection is correct. */
final class ContextGuardSourceScope {
    static final String CONVERSATION_PROMPT = """
CONVERSATION SOURCE SCOPE: Read the original body AND supplied replies. sourceRegistry preserves
their original IDs, selectors and known source owners. A comment may be written by the same person
or someone else. Treat it as a distinct source, not automatically as an extension of the original
author's assertions. sourceOwner identifies the owner of that
source only; embedded quotations may belong to someone else. A null owner or quoted speaker
means unknown. Do not infer agreement, an accepted answer, expertise, intention or chronological
order from placement or a quotation. A question, reported suggestion and assertion are different
speech acts. Preserve that distinction and hedges such as may, usually, should and I think.
Conditions in a reply may help interpret a question or another reply, but do not turn that reply
into an established fact or the original author's own condition. Check the SAME subject, action,
time and scope before proposing a connection. Quote only the addressed original source. Nearby
or similarly worded material does not establish applicability. Missing replies or unresolved
relationships stay unreviewed or uncertain; a valid source address is not semantic verification.
""";

    private final String id;
    private final DocumentInfo document;
    private final List<Passage> passages;
    private final DocumentContext context;
    private final Map<String,String> texts;
    private final Map<String,String> selectors;

    private ContextGuardSourceScope(EvaluationInput input, boolean conversation) {
        id = conversation ? "conversation-v1" : "body-v1";
        document = Objects.requireNonNull(input.document());
        passages = List.copyOf(input.passages());
        context = context(input);
        var originals = new LinkedHashMap<String,String>();
        var locations = new LinkedHashMap<String,String>();
        if (!document.title().isBlank()) originals.put("$title", document.title());
        for (var passage : passages) {
            if (passage.id().startsWith("image-") || (!conversation && passage.id().startsWith("comment-"))) continue;
            if (originals.putIfAbsent(passage.id(), passage.text()) != null) throw invalid("duplicate_source");
            locations.put(passage.id(), passage.selector());
        }
        texts = Collections.unmodifiableMap(originals);
        selectors = Collections.unmodifiableMap(locations);
    }

    static ContextGuardSourceScope body(EvaluationInput input) { return new ContextGuardSourceScope(input, false); }
    static ContextGuardSourceScope conversation(EvaluationInput input) { return new ContextGuardSourceScope(input, true); }
    static ContextGuardSourceScope from(JsonNode data, EvaluationInput input) {
        if (!data.has("contextScope")) return body(input);
        var value = data.path("contextScope");
        if (!value.isTextual()) throw invalid("option_type");
        return switch (value.textValue()) {
            case "body-v1" -> body(input);
            case "conversation-v1" -> conversation(input);
            default -> throw invalid("unknown_scope");
        };
    }
    Map<String,String> texts() { return texts; }
    boolean isConversation() { return id.equals("conversation-v1"); }
    String id() { return id; }
    void requireInput(EvaluationInput input) {
        // Callbacks and fetched external documents are not the authoritative source snapshot.
        if (!document.equals(input.document()) || !passages.equals(input.passages()) || !context.equals(context(input)))
            throw invalid("input_mismatch");
    }
    void annotateRequest(ObjectNode payload, ObjectMapper mapper) { annotate(payload, mapper); }
    void annotateReport(ObjectNode report, ObjectMapper mapper) {
        annotate(report, mapper);
        if(isConversation())report.put("inputFingerprint",ContextInventoryCheckpoint.fingerprint(
            new EvaluationInput(document,passages,List.of(),List.of(),null,context),this,mapper));
    }
    private void annotate(ObjectNode target, ObjectMapper mapper) {
        if (!isConversation()) return; // Preserve existing body request/report contracts exactly.
        target.put("contextScope", id);
        var registry = target.putArray("sourceRegistry");
        for (var entry : texts.entrySet()) {
            String sourceId = entry.getKey();
            var row = registry.addObject().put("id", sourceId)
                .put("kind", sourceId.equals("$title") ? "title" : sourceId.startsWith("comment-") ? "comment" : "body");
            row.put("sourceOwner", context.sourceAuthors().get(sourceId));
            row.put("selector", selectors.get(sourceId));
            // Existing markup gives quotation text, not an identified speaker or endorsement.
            var quotations = row.putArray("quotations");
            for (var quotation : context.quotations()) if (sourceId.equals(quotation.sourceId()))
                quotations.addObject().put("text", quotation.text()).putNull("speaker");
        }
    }
    private static DocumentContext context(EvaluationInput input) {
        return input.context() == null ? DocumentContext.empty() : input.context();
    }
    private static ReaderValidationFailure invalid(String location) {
        return new ReaderValidationFailure("CONTEXT_SOURCE_SCOPE", location);
    }
}
