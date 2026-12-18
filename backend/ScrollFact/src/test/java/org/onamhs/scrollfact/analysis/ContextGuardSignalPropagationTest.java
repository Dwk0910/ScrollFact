package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardSignalPropagationTest {
    final ObjectMapper json=new ObjectMapper();
    final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org/report",""),List.of(
        new Passage("measure","p:nth-of-type(1)","The measured change was 33 minutes, plus or minus one minute."),
        new Passage("access","p:nth-of-type(2)","Only members may reserve a room.")),List.of());
    ObjectNode receipts(boolean collectSignal) {
        var result=json.createObjectNode();var rows=result.putArray("inspections");
        for(var passage:input.passages()) {
            boolean found=passage.id().equals("access")||collectSignal;
            var row=rows.addObject().put("sourceId",passage.id()).put("status",found?"found":"none").put("reason","원문 검토 기록");
            var items=row.putArray("items");
            if(found)items.addObject().put("quote",passage.text()).put("kind",passage.id().equals("access")?"condition":"uncertainty").put("reason","원문에 명시된 조건");
        }
        return result;
    }
    JsonNode inventory(boolean collected) {return ContextGuardConditionInventory.validate(receipts(collected),input,json);}

    @Test void modelNoneSurvivesAsAReceiptButCannotClearSignalOrAnUnrelatedCandidate() {
        var collected=inventory(false);
        assertEquals("none",collected.at("/inspections/0/status").asText());
        assertEquals(1,collected.path("candidates").size());
        assertEquals("access:condition-1",collected.at("/candidates/0/id").asText());
        assertEquals("measure",collected.at("/unreviewedSignalSourceIds/0").asText());
        var root=json.createObjectNode();var rows=root.putArray("conditionResolutions");
        var resolution=rows.addObject().put("candidateId","access:condition-1").put("status","no_applicable_claim").put("reason","측정 결과와 예약 자격은 별개입니다.");
        resolution.putArray("targets");resolution.putArray("consideredClaims").addObject()
            .put("claimSourceId","measure").put("claimQuote",input.passages().get(0).text())
            .put("reason","다른 행동입니다.").put("claimMeaning","측정된 변화량입니다.").put("conditionEffectOnClaim","예약 자격은 이 측정값의 범위를 바꾸지 않습니다.");
        var reviewed=ContextGuardConditionReview.checked(root,collected,input,json);
        assertTrue(reviewed.path("unlinkedCandidateIds").isEmpty());
        assertEquals("measure",reviewed.at("/unreviewedSignalSourceIds/0").asText());
        assertFalse(reviewed.at("/sourceSignals/0/semanticValidated").asBoolean());
        var report=ContextGuard.withConditionInventory(new ContextGuard.Report("completed",List.of(),0),reviewed);
        assertEquals("partial",report.status());assertTrue(report.cards().isEmpty());
        assertEquals("plus or minus",report.conditionInventory().at("/sourceSignals/0/quote").asText());
    }

    @Test void checkpointsRecomputeSignalsRatherThanTrustingCallerEditedSidecars() {
        var checkpoint=(ObjectNode)inventory(false);
        checkpoint.put("inputFingerprint",ContextInventoryCheckpoint.fingerprint(input,json));
        checkpoint.remove(List.of("sourceSignals","unreviewedSignalIds","unreviewedSignalSourceIds"));
        checkpoint.putArray("unreviewedSourceIds");
        var checked=ContextInventoryCheckpoint.checked(checkpoint,input,json);
        assertEquals("measure",checked.at("/unreviewedSourceIds/0").asText());
        assertEquals(1,checked.path("unreviewedSignalIds").size());
        var graphCase=ContextGuardConditionReview.data(checked,json);
        var graphOutput=json.createObjectNode();graphOutput.putArray("resolutions");
        var graph=ContextGuardConnectionGraph.validate(graphOutput,graphCase,input,json);
        assertEquals("measure",graph.at("/collectionUnreviewedSourceIds/0").asText());
        assertTrue(graph.path("proposedLinks").isEmpty());
    }

    @Test void explicitResumeReopensOnlyTheOmittedSignalSourceAndDoesNotCreateAutomaticRetry()throws Exception {
        var checkpoint=(ObjectNode)inventory(false);checkpoint.put("inputFingerprint",ContextInventoryCheckpoint.fingerprint(input,json));
        var received=new ArrayList<JsonNode>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            received.add(json.readTree(exchange.getRequestBody()));
            var output=receipts(true);((ArrayNode)output.path("inspections")).remove(1);
            var bytes=new ContextGuardInventoryCollectorTest().reply(output,"STOP");
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,20000,1000,0,1000000,1));
            var outcome=new ContextGuardInventoryCollector(json,caller).collect(input,"test","gemini-test",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->{},checkpoint);
            assertEquals(1,received.size());FailureLessons.verifyPayload(json.writeValueAsBytes(received.get(0)));
            var payload=json.readTree(received.get(0).at("/contents/0/parts/0/text").asText());
            assertEquals(json.valueToTree(List.of("measure")),payload.path("inspectionSourceIds"));
            assertEquals(2,payload.path("passages").size());
            assertEquals(1,payload.path("sourceSignals").size());
            assertEquals(2,outcome.inventory().path("candidates").size());
            assertTrue(outcome.inventory().path("unreviewedSignalIds").isEmpty());
            assertFalse(outcome.inventory().at("/sourceSignals/0/semanticValidated").asBoolean());
            assertEquals("represented_by_candidate",outcome.inventory().at("/sourceSignals/0/status").asText());
            assertEquals(2,outcome.inventory().path("unlinkedCandidateIds").size());
        } finally {server.stop(0);}
    }

    @Test void unavailableCollectionStillKeepsOriginalSignalLocationWithoutInventingCandidates() {
        var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,20000,1000,0,1000000,1));
        var budget=caller.budget();budget.calls=1;
        var result=new ContextGuardInventoryCollector(json,caller).collect(input,"test","gemini-test",
            URI.create("http://127.0.0.1:1/never"),budget,(s,n)->{});
        assertEquals("inventory_unavailable",result.inventory().path("status").asText());
        assertTrue(result.inventory().path("candidates").isEmpty());
        assertEquals("measure",result.inventory().at("/sourceSignals/0/sourceId").asText());
        assertEquals(1,result.inventory().path("unreviewedSignalIds").size());
        assertEquals(1,budget.calls);
    }

    final String membership="Only members may reserve a room.";
    final String payment="Advance payment is required.";
    final String measurement="33 ± 1 minutes";
    EvaluationInput inputWithCollectedAndOmittedItems() {
        return new EvaluationInput(new DocumentInfo("https://example.org/report",""),List.of(
            new Passage("mixed","p:nth-of-type(1)",membership+" "+payment+" The measured change was "+measurement+"."),
            new Passage("other","p:nth-of-type(2)","Only adults may enter the archive.")),List.of());
    }
    ObjectNode sourceReceipt(String id,String status,String... quotes) {
        var row=json.createObjectNode().put("sourceId",id).put("status",status).put("reason","원문에 있는 내용을 수집합니다.");
        var items=row.putArray("items");
        for(var quote:quotes)items.addObject().put("quote",quote).put("kind",quote.equals(measurement)?"uncertainty":"condition")
            .put("reason","해당 원문 구절을 보존합니다.");
        return row;
    }
    ObjectNode checkpointWithCollectedAndOmittedItems(EvaluationInput original) {
        var raw=json.createObjectNode();var rows=raw.putArray("inspections");
        rows.add(sourceReceipt("mixed","found",membership,payment));
        rows.add(sourceReceipt("other","found",original.passages().get(1).text()));
        var checkpoint=(ObjectNode)ContextGuardConditionInventory.validate(raw,original,json);
        checkpoint.put("inputFingerprint",ContextInventoryCheckpoint.fingerprint(original,json));
        assertEquals("mixed",checkpoint.at("/unreviewedSignalSourceIds/0").asText());
        return checkpoint;
    }
    record Resumed(ContextGuardInventoryCollector.Outcome outcome,JsonNode payload) {}
    Resumed resume(EvaluationInput original,JsonNode checkpoint,ObjectNode responseRow)throws Exception {
        var requests=new ArrayList<JsonNode>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            requests.add(json.readTree(exchange.getRequestBody()));
            var output=json.createObjectNode();output.putArray("inspections").add(responseRow);
            var bytes=new ContextGuardInventoryCollectorTest().reply(output,"STOP");
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,20000,1000,0,1000000,1));
            var outcome=new ContextGuardInventoryCollector(json,caller).collect(original,"test","gemini-test",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->{},checkpoint);
            assertEquals(1,requests.size());
            var payload=json.readTree(requests.get(0).at("/contents/0/parts/0/text").asText());
            assertEquals(json.valueToTree(List.of("mixed")),payload.path("inspectionSourceIds"));
            assertEquals(2,payload.path("passages").size());
            return new Resumed(outcome,payload);
        } finally {server.stop(0);}
    }
    JsonNode candidate(JsonNode inventory,String id) {
        for(var item:inventory.path("candidates"))if(item.path("id").asText().equals(id))return item;
        fail("Missing candidate "+id);return null;
    }
    void assertPriorItemsSurvive(JsonNode before,JsonNode after) {
        for(String id:List.of("mixed:condition-1","mixed:condition-2","other:condition-1"))
            assertEquals(candidate(before,id),candidate(after,id));
        assertEquals("found",after.at("/inspections/0/status").asText());
    }
    void assertOmittedMarkerRemainsPending(JsonNode result,EvaluationInput original) {
        assertEquals(json.valueToTree(List.of("mixed")),result.path("unreviewedSignalSourceIds"));
        assertEquals(json.valueToTree(List.of("mixed")),result.path("unreviewedSourceIds"));
        // Revalidation for another explicit resume must not silently clear the issue.
        var checked=ContextInventoryCheckpoint.checked(result,original,json);
        assertEquals(result.path("unreviewedSignalIds"),checked.path("unreviewedSignalIds"));
        assertEquals(result.path("unreviewedSourceIds"),checked.path("unreviewedSourceIds"));
        assertEquals("partial",ContextGuard.withConditionInventory(new ContextGuard.Report("completed",List.of(),0),checked).status());
    }

    @Test void resumeNoneCannotWithdrawEarlierSameSourceConditions()throws Exception {
        var original=inputWithCollectedAndOmittedItems();var before=checkpointWithCollectedAndOmittedItems(original);
        String snapshot=before.toString();
        var result=resume(original,before,sourceReceipt("mixed","none")).outcome().inventory();
        assertEquals(snapshot,before.toString());
        assertPriorItemsSurvive(before,result);assertEquals(3,result.path("candidates").size());
        assertOmittedMarkerRemainsPending(result,original);
    }

    @Test void resumeMarkerOnlyAppendsWithoutRenumberingEarlierConditions()throws Exception {
        var original=inputWithCollectedAndOmittedItems();var before=checkpointWithCollectedAndOmittedItems(original);
        var result=resume(original,before,sourceReceipt("mixed","found",measurement)).outcome().inventory();
        assertPriorItemsSurvive(before,result);assertEquals(4,result.path("candidates").size());
        assertEquals(measurement,candidate(result,"mixed:condition-3").path("quote").asText());
        assertEquals(json.valueToTree(List.of("mixed:condition-3")),result.at("/sourceSignals/0/representedCandidateIds"));
        assertTrue(result.path("unreviewedSignalIds").isEmpty());
        assertTrue(result.path("unreviewedSourceIds").isEmpty());
        assertEquals(result.path("candidates"),ContextInventoryCheckpoint.checked(result,original,json).path("candidates"));
    }

    @Test void uncertainOrRejectedResumeKeepsEarlierItemsAndTheUnfinishedMarker()throws Exception {
        var original=inputWithCollectedAndOmittedItems();var before=checkpointWithCollectedAndOmittedItems(original);
        for(var row:List.of(sourceReceipt("mixed","uncertain"),sourceReceipt("mixed","found","Invented ± condition."))) {
            var outcome=resume(original,before,row).outcome();var result=outcome.inventory();
            assertPriorItemsSurvive(before,result);assertEquals(3,result.path("candidates").size());
            assertOmittedMarkerRemainsPending(result,original);
            if(row.path("status").asText().equals("found"))assertNotNull(outcome.failureCode());
            else assertNull(outcome.failureCode());
        }
    }

    @Test void resumedDuplicatesKeepOriginalMetadataAndOnlyNovelQuotesAreAppended()throws Exception {
        var original=inputWithCollectedAndOmittedItems();var before=checkpointWithCollectedAndOmittedItems(original);
        var row=sourceReceipt("mixed","found",payment,measurement,membership);
        ((ObjectNode)row.at("/items/0")).put("kind","limit").put("reason","재검토에서 바뀐 분류");
        var result=resume(original,before,row).outcome().inventory();
        assertPriorItemsSurvive(before,result);assertEquals(4,result.path("candidates").size());
        assertEquals(measurement,candidate(result,"mixed:condition-3").path("quote").asText());
        var quotes=new ArrayList<String>();result.at("/inspections/0/items").forEach(item->quotes.add(item.path("quote").asText()));
        assertEquals(List.of(membership,payment,measurement),quotes);
        assertTrue(result.path("unreviewedSignalIds").isEmpty());
    }

    @Test void unavailableResumeKeepsPreviouslyCollectedItemsAndPendingLocation() {
        var original=inputWithCollectedAndOmittedItems();var before=checkpointWithCollectedAndOmittedItems(original);
        var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,20000,1000,0,1000000,1));
        var budget=caller.budget();budget.calls=1;
        var outcome=new ContextGuardInventoryCollector(json,caller).collect(original,"test","gemini-test",
            URI.create("http://127.0.0.1:1/never"),budget,(s,n)->{},before);
        assertNotNull(outcome.failureCode());assertPriorItemsSurvive(before,outcome.inventory());
        assertEquals(3,outcome.inventory().path("candidates").size());
        assertOmittedMarkerRemainsPending(outcome.inventory(),original);
        assertEquals(1,budget.calls);
    }
}
