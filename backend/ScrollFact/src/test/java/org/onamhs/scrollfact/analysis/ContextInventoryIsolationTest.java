package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextInventoryIsolationTest {
    final ObjectMapper json=new ObjectMapper();
    final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.test",""),List.of(
        new Passage("a","#a","Only members may reserve rooms."),
        new Passage("b","#b","Overwrite original file"),
        new Passage("c","#c","If the file exists, overwrite it."),
        new Passage("d","#d","Read the menu.")),List.of());
    ObjectNode raw() {
        var output=json.createObjectNode();var rows=output.putArray("inspections");
        rows.add(found("a",input.passages().get(0).text()));
        rows.add(found("b",input.passages().get(2).text()));
        rows.add(none("c"));rows.add(none("d"));return output;
    }
    ObjectNode found(String id,String quote) {
        var row=json.createObjectNode().put("sourceId",id).put("status","found").put("reason","원문 조건");
        row.putArray("items").addObject().put("quote",quote).put("kind","condition").put("reason","원문에 적힌 자격 또는 동작의 조건");return row;
    }
    ObjectNode none(String id) {
        var row=json.createObjectNode().put("sourceId",id).put("status","none").put("reason","별도 조건을 찾지 못함");row.putArray("items");return row;
    }
    JsonNode checked(JsonNode output) {return ContextInventoryIsolation.checked(output,input,ContextGuardQuoteReferences.sources(input).keySet(),json);}
    List<String> ids(JsonNode value) {var ids=new ArrayList<String>();value.forEach(v->ids.add(v.asText()));return ids;}

    @Test void uncertainStatusWithItemsRemainsPendingWithoutClaimingTheExactQuoteWasWrong() {
        var output=json.createObjectNode();var rows=output.putArray("inspections");
        rows.add(found("a",input.passages().get(0).text()));
        // Actual B870 failure: author uncertainty was emitted as the receipt's status,
        // with an otherwise exact source quote. Do not silently certify or move it.
        rows.add(found("b",input.passages().get(1).text()).put("status","uncertain"));
        rows.add(none("c"));rows.add(none("d"));
        var result=checked(output);
        assertEquals(List.of("b"),ids(result.path("unreviewedSourceIds")));
        assertEquals(1,result.path("candidates").size());
        assertEquals("items",result.at("/collectionIssues/0/reason").asText());
        assertEquals("/inspections/1/items",result.at("/collectionIssues/0/location").asText());
        assertFalse(result.at("/inspections/1/reason").asText().contains("원문 연결이 일치하지"));
        assertTrue(result.at("/inspections/1/items").isEmpty());
    }

    @Test void preservesIndependentQuotesAndReopensMisattributedSourceWithoutMovingTheQuote() {
        var output=raw();var before=output.deepCopy();
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(output,input,json),"Strict validation remains unchanged");
        var result=checked(output);
        assertEquals(before,output);
        assertEquals("inventory_partial",result.path("status").asText());
        assertEquals(1,result.path("candidates").size());assertEquals("a:condition-1",result.at("/candidates/0/id").asText());
        assertEquals(List.of("b","c"),ids(result.path("unreviewedSourceIds")));
        assertEquals("uncertain",result.at("/inspections/1/status").asText());
        assertEquals("uncertain",result.at("/inspections/2/status").asText());
        assertTrue(result.at("/inspections/2/items").isEmpty(),"Do not relocate b's invented source binding to c");
        assertEquals("none",result.at("/inspections/3/status").asText());
        assertEquals("b",result.at("/collectionIssues/0/sourceId").asText());
        assertEquals("/inspections/1/items/0/quote",result.at("/collectionIssues/0/location").asText());
        assertEquals(List.of("c"),ids(result.at("/collectionIssues/0/matchingOtherSourceIds")));
    }

    @Test void oneBadItemQuarantinesItsWholeSourceButNotOtherFoundSources() {
        var output=raw();var rows=(ArrayNode)output.path("inspections");
        rows.set(1,found("b",input.passages().get(1).text()));
        ((ArrayNode)rows.get(1).path("items")).add(found("c",input.passages().get(2).text()).at("/items/0").deepCopy());
        rows.set(2,found("c",input.passages().get(2).text()));
        var result=checked(output);
        assertEquals(List.of("b"),ids(result.path("unreviewedSourceIds")));
        assertEquals(2,result.path("candidates").size());
        assertEquals("c:condition-1",result.at("/candidates/1/id").asText(),"Correctly bound found receipt is independent evidence");
        assertEquals("/inspections/1/items/1/quote",result.at("/collectionIssues/0/location").asText());
    }

    @Test void duplicateSourcesQuarantineEveryReceiptRatherThanAcceptingTheFirst() {
        for(boolean invalidFirst:List.of(false,true)) {
            var output=json.createObjectNode();var rows=output.putArray("inspections");
            var first=found("a",input.passages().get(0).text());var second=none("a");
            rows.add(invalidFirst?second:first);rows.add(invalidFirst?first:second);
            rows.add(found("c",input.passages().get(2).text()));rows.add(none("d"));
            var result=checked(output);
            assertEquals(List.of("a","b"),ids(result.path("unreviewedSourceIds")));
            assertEquals(1,result.path("candidates").size());assertEquals("c",result.at("/candidates/0/sourceId").asText());
            assertEquals(2,result.path("collectionIssues").size());
            assertEquals("duplicate_source",result.at("/collectionIssues/0/reason").asText());
            assertEquals("duplicate_source",result.at("/collectionIssues/1/reason").asText());
        }
    }

    @Test void unknownAndOutOfBatchSourcesCannotExpandTheRequestedScope() {
        var output=json.createObjectNode();var rows=output.putArray("inspections");
        rows.add(found("a",input.passages().get(0).text()));rows.add(found("invented",input.passages().get(2).text()));
        rows.add(found("c",input.passages().get(2).text()));
        var result=ContextInventoryIsolation.checked(output,input,new LinkedHashSet<>(List.of("a","b")),json);
        assertEquals(1,result.path("candidates").size());assertEquals("a",result.at("/candidates/0/sourceId").asText());
        assertEquals(List.of("b"),ids(result.path("unreviewedSourceIds")));
        assertEquals("unknown_source",result.at("/collectionIssues/0/reason").asText());
        assertEquals("unrequested_source",result.at("/collectionIssues/1/reason").asText());
    }

    @Test void rejectedDuplicateReceiptsStillReopenTheActualQuoteLocationsNegativeReceipt() {
        var output=json.createObjectNode();var rows=output.putArray("inspections");
        rows.add(found("a",input.passages().get(0).text()));
        rows.add(found("a",input.passages().get(2).text()));
        rows.add(found("b",input.passages().get(1).text()));rows.add(none("c"));rows.add(none("d"));
        var result=checked(output);
        assertEquals(List.of("a","c"),ids(result.path("unreviewedSourceIds")));
        assertEquals(1,result.path("candidates").size());assertEquals("b",result.at("/candidates/0/sourceId").asText());
        assertEquals("uncertain",result.at("/inspections/2/status").asText());
        assertTrue(result.at("/inspections/2/items").isEmpty());
        assertEquals(List.of("c"),ids(result.path("possibleMisattributedSourceIds")));
        assertEquals(List.of("c"),ids(result.at("/collectionIssues/1/matchingOtherSourceIds")));
        assertEquals("duplicate_source",result.at("/collectionIssues/1/reason").asText());
    }

    @Test void unknownAndUnrequestedSourceReceiptsReopenMatchingNoneWithoutRelocatingTheirItems() {
        for(String badId:List.of("invented","b")) {
            var output=json.createObjectNode();var rows=output.putArray("inspections");
            rows.add(found("a",input.passages().get(0).text()));
            rows.add(found(badId,input.passages().get(2).text()));rows.add(none("c"));rows.add(none("d"));
            var result=ContextInventoryIsolation.checked(output,input,new LinkedHashSet<>(List.of("a","c","d")),json);
            assertEquals(List.of("c"),ids(result.path("unreviewedSourceIds")));
            assertEquals(1,result.path("candidates").size());assertEquals("a",result.at("/candidates/0/sourceId").asText());
            assertEquals("uncertain",result.at("/inspections/1/status").asText());
            assertTrue(result.at("/inspections/1/items").isEmpty());
            assertEquals(List.of("c"),ids(result.path("possibleMisattributedSourceIds")));
            assertEquals(List.of("c"),ids(result.at("/collectionIssues/0/matchingOtherSourceIds")));
            assertEquals(badId.equals("invented")?"unknown_source":"unrequested_source",result.at("/collectionIssues/0/reason").asText());
        }
    }

    @Test void malformedIndividualRowsPreserveValidSiblingsAndLeaveMissingSourcesPending() {
        for(JsonNode malformed:List.of(NullNode.instance,TextNode.valueOf("broken receipt"),IntNode.valueOf(7),json.createArrayNode())) {
            var output=json.createObjectNode();var rows=output.putArray("inspections");
            rows.add(found("a",input.passages().get(0).text()));rows.add(malformed);rows.add(none("c"));rows.add(none("d"));
            var result=checked(output);
            assertEquals("inventory_partial",result.path("status").asText());
            assertEquals(1,result.path("candidates").size());assertEquals("a",result.at("/candidates/0/sourceId").asText());
            assertEquals(List.of("b"),ids(result.path("unreviewedSourceIds")));
            assertEquals(3,result.path("inspections").size());
            assertEquals("inspection_shape",result.at("/collectionIssues/0/reason").asText());
            assertEquals("/inspections/1",result.at("/collectionIssues/0/location").asText());
            assertEquals("",result.at("/collectionIssues/0/sourceId").asText());
        }
    }

    @Test void malformedEnvelopeStillRejectsTheWholeResponse() {
        for(var output:List.of(json.createArrayNode(),json.createObjectNode(),json.createObjectNode().put("inspections","not an array"),raw().put("extra","untrusted")))
            assertThrows(ReaderValidationFailure.class,()->checked(output));
    }

    @Test void unrequestedCrossSourceQuoteReopensPreviouslyCollectedNegativeReceipt()throws Exception {
        var initial=raw();((ArrayNode)initial.path("inspections")).set(1,none("b").put("status","uncertain"));
        var checkpoint=(ObjectNode)ContextGuardConditionInventory.validate(initial,input,json);
        checkpoint.put("inputFingerprint",ContextInventoryCheckpoint.fingerprint(input,json));
        var before=checkpoint.deepCopy();var requests=new ArrayList<JsonNode>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            requests.add(json.readTree(exchange.getRequestBody()));
            var answer=json.createObjectNode();answer.putArray("inspections").add(none("b")).add(found("a",input.passages().get(2).text()));
            byte[] bytes=new ContextGuardInventoryCollectorTest().reply(answer,"STOP");
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));
            var result=new ContextGuardInventoryCollector(json,caller).collect(input,"test","gemini-test",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->{},checkpoint);
            assertEquals(1,requests.size());
            var body=json.readTree(requests.get(0).at("/contents/0/parts/0/text").asText());
            assertEquals(List.of("b"),ids(body.path("inspectionSourceIds")));assertEquals(4,body.path("passages").size());
            assertEquals("CONTEXT_CONDITION_INVENTORY",result.failureCode());
            assertEquals(List.of("c"),ids(result.inventory().path("unreviewedSourceIds")));
            assertEquals("uncertain",result.inventory().at("/inspections/2/status").asText());
            assertEquals(1,result.inventory().path("candidates").size());
            assertEquals(input.passages().get(0).text(),result.inventory().at("/candidates/0/quote").asText());
            assertEquals(List.of("c"),ids(result.inventory().at("/collectionIssues/0/matchingOtherSourceIds")));
            assertEquals(before,checkpoint,"A rejected new receipt must not rewrite the saved snapshot");
        } finally {server.stop(0);}
    }

    @Test void checkpointResumeRequestsOnlyQuarantinedIdsAndDoesNotDropIndependentEvidence()throws Exception {
        var checkpoint=(ObjectNode)checked(raw());checkpoint.put("inputFingerprint",ContextInventoryCheckpoint.fingerprint(input,json));
        var requests=new ArrayList<JsonNode>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            requests.add(json.readTree(exchange.getRequestBody()));
            var answer=json.createObjectNode();answer.putArray("inspections").add(none("b")).add(found("c",input.passages().get(2).text()));
            byte[] bytes=new ContextGuardInventoryCollectorTest().reply(answer,"STOP");
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));
            var result=new ContextGuardInventoryCollector(json,caller).collect(input,"test","gemini-test",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->{},checkpoint);
            assertEquals(1,requests.size());FailureLessons.verifyPayload(json.writeValueAsBytes(requests.get(0)));
            var body=json.readTree(requests.get(0).at("/contents/0/parts/0/text").asText());
            assertEquals(List.of("b","c"),ids(body.path("inspectionSourceIds")));
            assertEquals(4,body.path("passages").size());assertEquals(2,result.inventory().path("candidates").size());
            assertTrue(result.inventory().path("unreviewedSourceIds").isEmpty());assertNull(result.failureCode());
            assertEquals("a:condition-1",result.inventory().at("/candidates/0/id").asText());
            assertEquals("c:condition-1",result.inventory().at("/candidates/1/id").asText());
        } finally {server.stop(0);}
    }
}
