package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardSourceScopeTest {
    final ObjectMapper json=new ObjectMapper();
    final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.test/thread","Question"),List.of(
        new Passage("s1","#question","Can I export?"),
        new Passage("comment-1","#followup","I wrote: ‘Can I export?’ I mean my own files."),
        new Passage("comment-2","#anonymous","Only administrators can export the archive."),
        new Passage("image-1","img","A caption.")),List.of(),List.of(),null,
        new DocumentContext("",Map.of(),List.of(),List.of(new SourceQuotation("comment-1","Can I export?")),
            Map.of("s1","Same author","comment-1","Same author"),Map.of("comment-1","s1")));

    @Test void registryPreservesSameAuthorRepliesAndUnknownQuotedSpeakersWithoutInventingAttribution() {
        var scope=ContextGuardSourceScope.conversation(input);var payload=json.createObjectNode();
        scope.annotateRequest(payload,json);var registry=payload.path("sourceRegistry");
        assertEquals(List.of("$title","s1","comment-1","comment-2"),new ArrayList<>(scope.texts().keySet()));
        assertEquals(4,registry.size());assertEquals("conversation-v1",payload.path("contextScope").asText());
        assertEquals("Same author",registry.get(1).path("sourceOwner").asText());
        assertEquals("Same author",registry.get(2).path("sourceOwner").asText());
        assertEquals("comment",registry.get(2).path("kind").asText());
        assertEquals("#followup",registry.get(2).path("selector").asText());
        assertEquals("Can I export?",registry.get(2).at("/quotations/0/text").asText());
        assertTrue(registry.get(2).at("/quotations/0/speaker").isNull());
        assertEquals(Set.of("text","speaker"),fields(registry.get(2).at("/quotations/0")));
        assertTrue(registry.get(3).path("sourceOwner").isNull());assertTrue(registry.get(0).path("selector").isNull());
        assertTrue(ContextGuardSourceScope.CONVERSATION_PROMPT.contains("same person\nor someone else"));
        assertFalse(ContextGuardSourceScope.CONVERSATION_PROMPT.contains("separate person's text"));
        var report=json.createObjectNode();scope.annotateReport(report,json);
        assertEquals(ContextInventoryCheckpoint.fingerprint(input,scope,json),report.path("inputFingerprint").asText());
        assertFalse(payload.has("inputFingerprint")); // Binding is server metadata, not model output.
        report.remove("inputFingerprint");assertEquals(payload,report);
    }

    @Test void bodyAnnotationIsANoopAndRegistryMapsCannotBeMutatedOrConflateDuplicateSources() {
        var scope=ContextGuardSourceScope.body(input);var payload=json.createObjectNode().put("retained","value");
        var before=payload.deepCopy();scope.annotateRequest(payload,json);scope.annotateReport(payload,json);
        assertEquals(before,payload);assertEquals(List.of("$title","s1"),new ArrayList<>(scope.texts().keySet()));
        assertThrows(UnsupportedOperationException.class,()->scope.texts().put("comment-1","invented"));
        var rows=new ArrayList<>(input.passages());rows.add(new Passage("comment-1","#different","Different source."));
        var duplicate=new EvaluationInput(input.document(),rows,List.of(),List.of(),null,input.context());
        assertThrows(ReaderValidationFailure.class,()->ContextGuardSourceScope.conversation(duplicate));
    }

    @Test void scopeSelectionRejectsUnknownOrMistypedOptionsAndBindsTheCompleteSnapshot() {
        var data=json.createObjectNode();assertEquals("body-v1",ContextGuardSourceScope.from(data,input).id());
        data.put("contextScope","body-v1");assertFalse(ContextGuardSourceScope.from(data,input).isConversation());
        data.put("contextScope","conversation-v1");var scope=ContextGuardSourceScope.from(data,input);
        assertTrue(scope.isConversation());scope.requireInput(input);
        for(var invalid:List.of(json.getNodeFactory().textNode("conversation"),json.getNodeFactory().booleanNode(true),json.getNodeFactory().nullNode())) {
            data.set("contextScope",invalid);assertThrows(ReaderValidationFailure.class,()->ContextGuardSourceScope.from(data,input));
        }
        var changed=new EvaluationInput(input.document(),input.passages().subList(0,2),List.of(),List.of(),null,input.context());
        assertThrows(ReaderValidationFailure.class,()->scope.requireInput(changed));
    }
    Set<String> fields(com.fasterxml.jackson.databind.JsonNode node) {
        var names=new HashSet<String>();node.fieldNames().forEachRemaining(names::add);return names;
    }
}
