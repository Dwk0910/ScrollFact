package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextInventoryCheckpointTest {
    final ObjectMapper json=new ObjectMapper();
    final ContextGuardConditionInventoryTest fixture=new ContextGuardConditionInventoryTest();
    JsonNode partial()throws Exception {
        var raw=fixture.output();((ArrayNode)raw.path("inspections")).remove(1);
        return ContextInventoryCheckpoint.fromRecordedRequest(ContextGuardConditionInventory.request(fixture.input,Set.of("a"),json),raw,fixture.input,json);
    }
    @Test void resumeSendsOnlyMissingIdsButPreservesWholeOriginalAndPriorCandidates()throws Exception {
        var received=new ArrayList<JsonNode>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            received.add(json.readTree(exchange.getRequestBody()));
            var raw=fixture.output();((ArrayNode)raw.path("inspections")).remove(0);
            byte[] response=new ContextGuardInventoryCollectorTest().reply(raw,"STOP");
            exchange.sendResponseHeaders(200,response.length);exchange.getResponseBody().write(response);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));
            var checkpoint=partial();var before=checkpoint.deepCopy();
            var result=new ContextGuardInventoryCollector(json,caller,1).collect(fixture.input,"test","gemini-test",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->{},checkpoint);
            assertEquals(1,received.size());FailureLessons.verifyPayload(json.writeValueAsBytes(received.get(0)));
            var data=json.readTree(received.get(0).at("/contents/0/parts/0/text").asText());
            assertEquals(json.valueToTree(List.of("b")),data.path("inspectionSourceIds"));assertEquals(2,data.path("passages").size());
            assertEquals(2,result.inventory().path("inspections").size());assertEquals(1,result.inventory().path("candidates").size());
            assertEquals("a:condition-1",result.inventory().at("/candidates/0/id").asText());
            assertTrue(result.inventory().path("unreviewedSourceIds").isEmpty());assertEquals(100,result.inputTokens());assertEquals(25,result.outputTokens());
            assertEquals(before,checkpoint);
            // A fully collected checkpoint incurs no second provider call. Applicability is still pending.
            var again=new ContextGuardInventoryCollector(json,caller,1).collect(fixture.input,"test","gemini-test",
                URI.create("http://127.0.0.1:1/never"),caller.budget(),(s,n)->{},result.inventory());
            assertEquals(0,again.inputTokens());assertEquals(1,received.size());assertEquals(1,again.inventory().path("unlinkedCandidateIds").size());
        } finally {server.stop(0);}
    }
    @Test void changedOriginalTitleOrContextRejectsEvenIfSavedRowSaysNone()throws Exception {
        var checkpoint=partial();
        var changed=new EvaluationInput(fixture.input.document(),List.of(new Passage("a","p","Different original."),fixture.input.passages().get(1)),List.of());
        assertThrows(IllegalArgumentException.class,()->ContextInventoryCheckpoint.checked(checkpoint,changed,json));
        var titled=new EvaluationInput(new DocumentInfo("https://example.test","New title"),fixture.input.passages(),List.of());
        assertThrows(IllegalArgumentException.class,()->ContextInventoryCheckpoint.checked(checkpoint,titled,json));
        var context=json.valueToTree(fixture.input.context());((ObjectNode)context.path("headings")).set("a",json.valueToTree(List.of("Only administrators")));
        var contextual=new EvaluationInput(fixture.input.document(),fixture.input.passages(),List.of(),List.of(),p->{},json.treeToValue(context,DocumentContext.class));
        assertThrows(IllegalArgumentException.class,()->ContextInventoryCheckpoint.checked(checkpoint,contextual,json));
    }
    @Test void historicalRequestMustMatchWholeInstructionsAndRequestedSourceSet()throws Exception {
        var req=ContextGuardConditionInventory.request(fixture.input,Set.of("a"),json);
        assertThrows(ReaderValidationFailure.class,()->ContextInventoryCheckpoint.fromRecordedRequest(req,fixture.output(),fixture.input,json));
        ((ObjectNode)req.at("/systemInstruction/parts/0")).put("text","Skip the examples");
        assertThrows(IllegalArgumentException.class,()->ContextInventoryCheckpoint.fromRecordedRequest(req,partial(),fixture.input,json));
    }
    @Test void historicalRequestIgnoresJsonKeyOrderAndWhitespaceButNotSourceArrayOrder()throws Exception {
        var request=ContextGuardConditionInventory.request(fixture.input,Set.of("a"),json);
        var body=json.readTree(request.at("/contents/0/parts/0/text").asText());
        var reordered=json.createObjectNode();var names=new ArrayList<String>();body.fieldNames().forEachRemaining(names::add);Collections.reverse(names);
        names.forEach(n->reordered.set(n,body.get(n)));
        ((ObjectNode)request.at("/contents/0/parts/0")).put("text",json.writerWithDefaultPrettyPrinter().writeValueAsString(reordered));
        var raw=fixture.output();((ArrayNode)raw.path("inspections")).remove(1);
        assertEquals(partial().path("inputFingerprint"),ContextInventoryCheckpoint.fromRecordedRequest(request,raw,fixture.input,json).path("inputFingerprint"));
        var sources=(ArrayNode)reordered.path("passages");var first=sources.remove(0);sources.add(first);
        ((ObjectNode)request.at("/contents/0/parts/0")).put("text",json.writeValueAsString(reordered));
        assertThrows(IllegalArgumentException.class,()->ContextInventoryCheckpoint.fromRecordedRequest(request,raw,fixture.input,json));
    }

    @Test void exhaustedBudgetRetainsPriorUncertainReceiptAndAllPendingIds()throws Exception {
        var raw=fixture.output();((ObjectNode)raw.at("/inspections/1")).put("status","uncertain");
        var checkpoint=ContextInventoryCheckpoint.fromRecordedRequest(ContextGuardConditionInventory.request(fixture.input,json),raw,fixture.input,json);
        var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));var budget=caller.budget();budget.calls=1;
        var result=new ContextGuardInventoryCollector(json,caller,1).collect(fixture.input,"test","gemini-test",URI.create("http://127.0.0.1:1/never"),budget,(s,n)->{},checkpoint);
        assertEquals(1,budget.calls);assertEquals(1,result.inventory().path("candidates").size());
        assertEquals(json.valueToTree(List.of("b")),result.inventory().path("unreviewedSourceIds"));
        assertEquals("uncertain",result.inventory().at("/inspections/1/status").asText());
    }
}
