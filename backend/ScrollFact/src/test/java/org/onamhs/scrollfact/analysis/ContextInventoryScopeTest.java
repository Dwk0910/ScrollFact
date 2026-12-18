package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextInventoryScopeTest {
    final ObjectMapper json=new ObjectMapper();
    final ContextGuardSourceSignalsTest f=new ContextGuardSourceSignalsTest();
    EvaluationInput input(String body,String comment,String speaker,String parent) {
        var context=new DocumentContext("2026-12-07",Map.of("section-1",List.of("Guide")),List.of(),List.of(),
            Map.of("section-1","Author","comment-1",speaker,"comment-2","Second speaker"),Map.of("comment-2",parent));
        return new EvaluationInput(new DocumentInfo("https://example.test/thread","Discussion"),List.of(
            new Passage("section-1","p",body),new Passage("comment-1","#reply-1",comment),
            new Passage("comment-2","#reply-2","Only workspace owners may export."),
            new Passage("image-1","img","An unrelated image description.")),List.of(),List.of(),p->{},context);
    }
    EvaluationInput input() {return input("Members may export.","My measurement is 33 ± 1 minutes.","First speaker","comment-1");}
    ObjectNode raw(EvaluationInput input) {
        return f.output(f.none("$title"),f.none("section-1"),
            f.found("comment-1",input.passages().get(1).text()),f.found("comment-2",input.passages().get(2).text()));
    }
    Set<String> ids(JsonNode rows,String field) {
        var ids=new LinkedHashSet<String>();rows.forEach(row->ids.add(row.path(field).asText()));return ids;
    }

    @Test void explicitBodyOverloadsRetainTheExistingWireAndRejectCommentReceipts()throws Exception {
        var input=input();var body=ContextGuardSourceScope.body(input);
        var legacy=ContextGuardConditionInventory.request(input,json);
        assertEquals(legacy,ContextGuardConditionInventory.request(input,body,json));
        assertArrayEquals(json.writeValueAsBytes(legacy),json.writeValueAsBytes(ContextGuardConditionInventory.request(input,body,json)));
        var payload=json.readTree(legacy.at("/contents/0/parts/0/text").asText());
        assertEquals(Set.of("$title","section-1"),ids(payload.path("passages"),"id"));
        assertFalse(payload.has("sourceSignals"));
        var raw=f.output(f.none("$title"),f.found("section-1",input.passages().get(0).text()));
        var checked=ContextGuardConditionInventory.validate(raw,input,json);
        assertEquals(checked,ContextGuardConditionInventory.validate(raw,input,body,json));
        assertEquals(ContextInventoryCheckpoint.fingerprint(input,json),ContextInventoryCheckpoint.fingerprint(input,body,json));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(raw(input),input,json));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardSourceSignals.scan(input,Set.of("comment-1")));
    }

    @Test void conversationInventoryIncludesEveryScopedSourceWhileSelectingOnlyTheRequestedComment()throws Exception {
        var input=input();var scope=ContextGuardSourceScope.conversation(input);
        var request=ContextGuardConditionInventory.request(input,Set.of("comment-1"),scope,json);
        var payload=json.readTree(request.at("/contents/0/parts/0/text").asText());
        assertEquals(scope.texts().keySet(),ids(payload.path("passages"),"id"));
        assertTrue(scope.texts().containsKey("comment-1"));assertTrue(scope.texts().containsKey("comment-2"));
        assertFalse(scope.texts().containsKey("image-1"));
        assertEquals(json.valueToTree(Set.of("comment-1")),payload.path("inspectionSourceIds"));
        for(var row:payload.path("passages"))assertEquals(scope.texts().get(row.path("id").asText()),row.path("text").asText());
        assertEquals(json.valueToTree(input.context()),payload.path("context"));
        assertEquals("conversation-v1",payload.path("contextScope").asText());
        assertEquals(scope.texts().keySet(),ids(payload.path("sourceRegistry"),"id"));
        for(var source:payload.path("sourceRegistry"))if(source.path("id").asText().equals("comment-1")) {
            assertEquals("comment",source.path("kind").asText());assertEquals("First speaker",source.path("sourceOwner").asText());
        }
        assertEquals("comment-1",payload.at("/sourceSignals/0/sourceId").asText());
        assertEquals("±",payload.at("/sourceSignals/0/quote").asText());
        assertTrue(request.at("/systemInstruction/parts/0/text").asText().contains(ContextGuardSourceScope.CONVERSATION_PROMPT));
        FailureLessons.verifyPayload(json.writeValueAsBytes(request));
        var checked=ContextGuardConditionInventory.validate(raw(input),input,scope,json);
        assertEquals(Set.of("comment-1","comment-2"),ids(checked.path("candidates"),"sourceId"));
        assertTrue(checked.path("unreviewedSignalIds").isEmpty());
        var annotation=json.createObjectNode();scope.annotateReport(annotation,json);
        annotation.fields().forEachRemaining(field->assertEquals(field.getValue(),checked.path(field.getKey())));
        assertFalse(annotation.isEmpty());
        var noMarker=input("Members may export.","My measurement is 33 minutes.","First speaker","comment-1");
        var noMarkerScope=ContextGuardSourceScope.conversation(noMarker);
        var noMarkerResult=ContextGuardConditionInventory.validate(raw(noMarker),noMarker,noMarkerScope,json);
        assertFalse(noMarkerResult.has("sourceSignals"));assertEquals("conversation-v1",noMarkerResult.path("contextScope").asText());
    }

    @Test void conversationIsolationNeverMovesAQuoteBetweenSpeakersAndRetainsIndependentBodyEvidence() {
        var input=input();var scope=ContextGuardSourceScope.conversation(input);
        var wrong=f.output(f.none("$title"),f.found("section-1",input.passages().get(0).text()),
            f.found("comment-1",input.passages().get(2).text()),f.none("comment-2"));
        var checked=ContextInventoryIsolation.checked(wrong,input,scope.texts().keySet(),scope,json);
        assertEquals(Set.of("section-1"),ids(checked.path("candidates"),"sourceId"));
        assertEquals(Set.of("comment-1","comment-2"),f.strings(checked.path("unreviewedSourceIds")));
        assertEquals(Set.of("comment-2"),f.strings(checked.path("possibleMisattributedSourceIds")));
        assertFalse(checked.path("collectionIssues").isEmpty());
        assertEquals("uncertain",checked.at("/inspections/2/status").asText());
    }

    @Test void conversationSignalWrappersAndRecollectionUseTheSameScopeInsteadOfFallingBackToBody() {
        var input=input();var scope=ContextGuardSourceScope.conversation(input);var selected=Set.of("comment-1");
        var raw=f.output(f.none("comment-1"));raw.putArray("signalReviews").addNull();
        var before=ContextInventoryIsolation.checked(raw,input,selected,scope,json);
        assertEquals("comment-1",before.at("/signalReviews/0/sourceId").asText());
        assertEquals(Set.of("comment-1"),f.strings(before.path("unreviewedSignalSourceIds")));
        var newRaw=f.output(f.found("comment-1",input.passages().get(1).text()));newRaw.putArray("signalReviews");
        var fresh=ContextInventoryIsolation.checked(newRaw,input,selected,scope,json);
        assertEquals("represented_by_candidate",fresh.at("/sourceSignals/0/status").asText());
        var reviews=ContextGuardSourceSignals.mergeReviewedBatch(before.path("signalReviews"),fresh,input,scope,json);
        assertTrue(reviews.isEmpty());
        var combined=ContextGuardSourceSignals.envelope(fresh,json);combined.set("signalReviews",reviews);
        var recovered=ContextGuardConditionInventory.validate(combined,input,selected,scope,json);
        assertTrue(recovered.path("unreviewedSignalIds").isEmpty());
        assertEquals("comment-1",recovered.at("/sourceSignals/0/sourceId").asText());
    }

    @Test void checkpointRejectsScopeSpeakerBodyCommentAndReplyParentChanges()throws Exception {
        var input=input();var scope=ContextGuardSourceScope.conversation(input);
        var checked=(ObjectNode)ContextGuardConditionInventory.validate(raw(input),input,scope,json);
        checked.put("inputFingerprint",ContextInventoryCheckpoint.fingerprint(input,scope,json));
        var request=ContextGuardConditionInventory.request(input,scope,json);
        assertEquals(checked.path("inspections"),ContextInventoryCheckpoint.checked(checked,input,scope,json).path("inspections"));
        assertEquals(checked.path("candidates"),ContextInventoryCheckpoint.fromRecordedRequest(request,checked,input,scope,json).path("candidates"));
        assertThrows(IllegalArgumentException.class,()->ContextInventoryCheckpoint.checked(checked,input,json));
        for(var changed:List.of(
            input("Members may export.","My measurement is 33 ± 1 minutes.","Different speaker","comment-1"),
            input("Guests may export.","My measurement is 33 ± 1 minutes.","First speaker","comment-1"),
            input("Members may export.","My measurement is 34 ± 1 minutes.","First speaker","comment-1"),
            input("Members may export.","My measurement is 33 ± 1 minutes.","First speaker","section-1"))) {
            var changedScope=ContextGuardSourceScope.conversation(changed);
            assertThrows(IllegalArgumentException.class,()->ContextInventoryCheckpoint.checked(checked,changed,changedScope,json));
            assertThrows(IllegalArgumentException.class,()->ContextInventoryCheckpoint.fromRecordedRequest(request,checked,changed,changedScope,json));
            assertThrows(RuntimeException.class,()->ContextGuardConditionInventory.request(changed,scope,json));
            assertThrows(RuntimeException.class,()->ContextGuardSourceSignals.scan(changed,Set.of("comment-1"),scope));
        }
    }

    @Test void conversationLatestInspectionIsRevalidatedWithoutDroppingCommentCandidates() {
        var input=input();var scope=ContextGuardSourceScope.conversation(input);
        var raw=raw(input);var latest=f.none("comment-1").put("status","uncertain");
        ((ObjectNode)raw.at("/inspections/2")).set("latestInspection",latest);
        var checked=ContextGuardConditionInventory.validate(raw,input,scope,json);
        assertEquals(Set.of("comment-1"),f.strings(checked.path("unreviewedSourceIds")));
        assertEquals(Set.of("comment-1","comment-2"),ids(checked.path("candidates"),"sourceId"));
        ((ObjectNode)raw.at("/inspections/2/latestInspection")).put("sourceId","comment-2");
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(raw,input,scope,json));
    }
}
