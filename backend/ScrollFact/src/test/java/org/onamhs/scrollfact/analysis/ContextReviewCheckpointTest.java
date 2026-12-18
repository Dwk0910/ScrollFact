package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContextReviewCheckpointTest {
    final ObjectMapper json=new ObjectMapper();
    final ContextGuardConditionInventoryTest fixture=new ContextGuardConditionInventoryTest();

    @Test void completedInventoryIsReusedButStillSentForSemanticReview()throws Exception {
        var checkpoint=ContextInventoryCheckpoint.fromRecordedRequest(
            ContextGuardConditionInventory.request(fixture.input,json),fixture.output(),fixture.input,json);
        var requests=new ArrayList<JsonNode>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            requests.add(json.readTree(exchange.getRequestBody()));
            var answer=json.valueToTree(Map.of("inspections",List.of(
                Map.of("sourceId","a","status","reviewed","finding","self_contained","relatedSourceIds",List.of(),"reason","회원 예약 조건이 본문에 있습니다."),
                Map.of("sourceId","b","status","reviewed","finding","no_claim","relatedSourceIds",List.of(),"reason","안내 링크입니다.")),"decisions",List.of()));
            byte[] bytes=new ContextGuardInventoryCollectorTest().reply(answer,"STOP");
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));
            var reader=new ContextGuardReviewer("test","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,(s,n)->{}).withConditionInventory();
            var result=reader.review(fixture.input,ContextGuard.unavailable(),caller.budget(),checkpoint);
            assertEquals(1,requests.size());
            var data=json.readTree(requests.get(0).at("/contents/0/parts/0/text").asText());
            assertFalse(data.has("inspectionSourceIds"));
            assertEquals(2,data.path("passages").size());
            assertEquals("a:condition-1",data.at("/conditionCandidates/0/id").asText());
            assertEquals(checkpoint.at("/candidates/0/quote"),data.at("/conditionCandidates/0/quote"));
            assertFalse(data.at("/conditionCandidates/0").has("reason"));
            FailureLessons.verifyPayload(json.writeValueAsBytes(requests.get(0)));
            assertEquals(100,result.inputTokens());assertEquals(25,result.outputTokens());
            // Collection is not a proof of applicability. An empty semantic response
            // cannot erase the candidate or turn this into a fully reviewed report.
            assertEquals("partial",result.report().status());
            assertEquals("a:condition-1",result.report().conditionInventory().at("/unlinkedCandidateIds/0").asText());
        } finally {server.stop(0);}
    }

    @Test void changedSourceAndUnsupportedModesRejectCheckpointBeforeCallingProvider()throws Exception {
        var checkpoint=ContextInventoryCheckpoint.fromRecordedRequest(
            ContextGuardConditionInventory.request(fixture.input,json),fixture.output(),fixture.input,json);
        var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));
        var reader=new ContextGuardReviewer("test","gemini-test",URI.create("http://127.0.0.1:1/never"),json,caller,(s,n)->{});
        assertThrows(IllegalArgumentException.class,()->reader.review(fixture.input,ContextGuard.unavailable(),caller.budget(),checkpoint));
        reader.withConditionInventory();
        var changed=new AnalysisModels.EvaluationInput(fixture.input.document(),List.of(new AnalysisModels.Passage("a","p","Changed original")),List.of());
        assertThrows(IllegalArgumentException.class,()->reader.review(changed,ContextGuard.unavailable(),caller.budget(),checkpoint));
        reader.withConnectionGraphReview();
        assertThrows(IllegalArgumentException.class,()->reader.review(fixture.input,ContextGuard.unavailable(),caller.budget(),checkpoint));
    }
}
