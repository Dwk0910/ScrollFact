package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContextGuardInventoryCollectorTest {
    final ObjectMapper json=new ObjectMapper();
    final ContextGuardConditionInventoryTest fixture=new ContextGuardConditionInventoryTest();

    @Test void actualNarrativePathPreservesCollectedConditionDespiteEmptyCompletedReview()throws Exception {
        var requests=new ArrayList<JsonNode>();var stages=new LinkedHashMap<String,JsonNode>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            requests.add(json.readTree(exchange.getRequestBody()));
            JsonNode answer;
            if(requests.size()==1)answer=json.valueToTree(Map.of("contextGuard",List.of(),"readingUnits",List.of(
                Map.of("endSourceId","b","title","예약 안내","paragraphs",List.of(
                    Map.of("sourceIds",List.of("a","b"),"text","회원은 방 두 개를 예약할 수 있으며, 자세한 안내를 읽을 수 있습니다."))))));
            else if(requests.size()==2)answer=fixture.output();
            else answer=json.valueToTree(Map.of("inspections",List.of(
                Map.of("sourceId","a","status","reviewed","finding","self_contained","relatedSourceIds",List.of(),"reason","자체 완결"),
                Map.of("sourceId","b","status","reviewed","finding","no_claim","relatedSourceIds",List.of(),"reason","안내 링크")),"decisions",List.of()));
            byte[] bytes=reply(answer,"STOP");
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,3,10000,30000,1000,0,1000000,1));
            var reader=new GeminiNarrativeReader("test","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,
                (s,n)->stages.put(s,n.deepCopy()));
            var completion=reader.analyze(fixture.input);
            assertEquals(3,requests.size());
            for(var request:requests)FailureLessons.verifyPayload(json.writeValueAsBytes(request));
            var reviewData=json.readTree(requests.get(2).at("/contents/0/parts/0/text").asText());
            assertEquals("a:condition-1",reviewData.at("/conditionCandidates/0/id").asText());
            assertEquals("Members may reserve two rooms.",reviewData.at("/conditionCandidates/0/quote").asText());
            assertFalse(reviewData.at("/conditionCandidates/0").has("reason"));
            assertEquals(300,completion.inputTokens());assertEquals(75,completion.outputTokens());
            assertEquals(100,stages.get("context-review-finish").path("inputTokens").asLong());
            var result=json.valueToTree(completion);
            assertEquals("partial",result.at("/contextGuard/status").asText());
            assertEquals("a:condition-1",result.at("/contextGuard/conditionInventory/unlinkedCandidateIds/0").asText());
            var restored=json.treeToValue(result.path("contextGuard"),ContextGuard.Report.class);
            assertEquals(1,restored.conditionInventory().path("candidates").size());
        } finally {server.stop(0);}
    }

    @Test void retriesPreserveWholePromptAndInventoryCannotBeClearedByObserver()throws Exception {
        var calls=new AtomicInteger();var received=new ArrayList<byte[]>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            received.add(exchange.getRequestBody().readAllBytes());
            byte[] bytes=reply(fixture.output(),"STOP");
            exchange.sendResponseHeaders(calls.incrementAndGet()==1?503:200,bytes.length);
            exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(2,3,10000,30000,1000,0,1000000,1));
            var outcome=new ContextGuardInventoryCollector(json,caller).collect(fixture.input,"test","gemini-test",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),
                (stage,node)->{if(node instanceof ObjectNode object)object.removeAll();});
            assertEquals(2,calls.get());assertArrayEquals(received.get(0),received.get(1));
            FailureLessons.verifyPayload(received.get(0));
            var data=json.readTree(json.readTree(received.get(0)).at("/contents/0/parts/0/text").asText());
            assertEquals(2,data.path("passages").size());
            assertNull(outcome.failureCode());assertEquals(100,outcome.inputTokens());assertEquals(25,outcome.outputTokens());
            assertEquals(1,outcome.inventory().path("candidates").size());
            assertEquals("a:condition-1",outcome.inventory().at("/unlinkedCandidateIds/0").asText());
        } finally {server.stop(0);}
    }

    @Test void invalidQuotesIsolateTheirSourceButTruncationLeavesTheWholeResponsePending()throws Exception {
        for(String finish:List.of("STOP","MAX_TOKENS")) {
            var invalid=fixture.output();((ObjectNode)invalid.at("/inspections/0/items/0")).put("quote","Invented condition.");
            var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            server.createContext("/generate",exchange->{
                exchange.getRequestBody().readAllBytes();byte[] bytes=reply(invalid,finish);
                exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
            });server.start();
            try {
                var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));
                var observed=new LinkedHashMap<String,JsonNode>();
                var outcome=new ContextGuardInventoryCollector(json,caller).collect(fixture.input,"test","gemini-test",
                    URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->observed.put(s,n.deepCopy()));
                assertTrue(observed.get("context-inventory-provider-output").at("/content/parts/0/text").asText().contains("Invented condition."));
                if(finish.equals("STOP")) {
                    assertEquals("/inspections/0/items/0/quote",observed.get("context-inventory-failure").path("location").asText());
                    assertEquals("a",observed.get("context-inventory-failure").path("sourceId").asText());
                    assertEquals("quote",observed.get("context-inventory-failure").path("reason").asText());
                }
                assertNotNull(outcome.failureCode());assertEquals(100,outcome.inputTokens());assertEquals(25,outcome.outputTokens());
                assertEquals(finish.equals("STOP")?"inventory_partial":"inventory_unavailable",outcome.inventory().path("status").asText());
                assertEquals(finish.equals("STOP")?Set.of("a"):Set.of("a","b"),new HashSet<>(json.convertValue(outcome.inventory().path("unreviewedSourceIds"),List.class)));
                assertTrue(outcome.inventory().path("candidates").isEmpty());
            } finally {server.stop(0);}
        }
    }

    @Test void spentSharedBudgetDoesNotBecomeEmptySuccess() {
        var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));
        var budget=caller.budget();budget.calls=1;
        var outcome=new ContextGuardInventoryCollector(json,caller).collect(fixture.input,"test","gemini-test",
            URI.create("http://127.0.0.1:1/never"),budget,(s,n)->{});
        assertNotNull(outcome.failureCode());assertEquals(2,outcome.inventory().path("unreviewedSourceIds").size());
        assertEquals(1,budget.calls);
    }

    @Test void batchesRetainFullContextAndInspectEverySourceExactlyOnce()throws Exception {
        runBatchedInventory(false,false);
    }
    @Test void isolatedBatchFailurePreservesEvidenceAndContinuesUnrelatedSources()throws Exception {
        runBatchedInventory(true,false);
    }
    @Test void sharedBudgetStopsBatchesWithoutLosingEarlierEvidence()throws Exception {
        runBatchedInventory(false,true);
    }
    void runBatchedInventory(boolean corruptSecond,boolean budgetStops)throws Exception {
        var passages=new ArrayList<AnalysisModels.Passage>();
        for(int i=1;i<=65;i++)passages.add(new AnalysisModels.Passage("s"+i,"p:nth-child("+i+")","Members can reserve room "+i+"."));
        var input=new AnalysisModels.EvaluationInput(fixture.input.document(),passages,List.of());
        var received=new ArrayList<JsonNode>();var inspected=new ArrayList<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            var request=json.readTree(exchange.getRequestBody());received.add(request);
            var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
            var output=json.createObjectNode();var rows=output.putArray("inspections");
            for(var id:data.path("inspectionSourceIds")) {
                inspected.add(id.asText());
                var source=passages.stream().filter(p->p.id().equals(id.asText())).findFirst().orElseThrow();
                rows.addObject().put("sourceId",id.asText()).put("status","found").put("reason","회원 자격")
                    .putArray("items").addObject().put("quote",source.text()).put("kind","condition").put("reason","회원 예약 조건");
            }
            // A real but unrequested source is not allowed to impersonate this batch's receipt.
            if(corruptSecond&&received.size()==2)((ObjectNode)rows.get(0)).put("sourceId","s1");
            byte[] bytes=reply(output,"STOP");exchange.sendResponseHeaders(200,bytes.length);
            exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,budgetStops?1:3,10000,30000,1000,0,1000000,1));
            var outcome=new ContextGuardInventoryCollector(json,caller).collect(input,"test","gemini-test",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->{});
            int calls=budgetStops?1:3;
            assertEquals(calls,received.size());assertEquals(calls*100,outcome.inputTokens());assertEquals(calls*25,outcome.outputTokens());
            for(var request:received) {
                FailureLessons.verifyPayload(json.writeValueAsBytes(request));
                var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
                assertEquals(65,data.path("passages").size());
                assertEquals("Members can reserve room 65.",data.at("/passages/64/text").asText());
                assertTrue(data.path("inspectionSourceIds").size()<=32);
                var rows=request.at("/generationConfig/responseJsonSchema/properties/inspections");
                assertEquals("object",rows.path("type").asText());
                assertEquals(data.path("inspectionSourceIds"),rows.path("required"));
                assertEquals(data.path("inspectionSourceIds").size(),rows.path("properties").size());
                for(var id:data.path("inspectionSourceIds"))assertFalse(rows.path("properties").path(id.asText()).path("properties").has("sourceId"));
            }
            var inventory=outcome.inventory();
            if(corruptSecond||budgetStops) {
                assertNotNull(outcome.failureCode());assertEquals("inventory_partial",inventory.path("status").asText());
                assertEquals(corruptSecond?64:32,inventory.path("candidates").size());assertEquals(corruptSecond?1:33,inventory.path("unreviewedSourceIds").size());
                assertEquals("s33",inventory.at("/unreviewedSourceIds/0").asText());
                if(budgetStops)assertEquals("s65",inventory.path("unreviewedSourceIds").path(32).asText());
                if(corruptSecond)assertEquals("s65:condition-1",inventory.at("/candidates/63/id").asText());
                if(corruptSecond)assertEquals("unrequested_source",inventory.at("/collectionIssues/0/reason").asText());
            } else {
                assertNull(outcome.failureCode());assertEquals(65,inventory.path("candidates").size());
                assertTrue(inventory.path("unreviewedSourceIds").isEmpty());
                assertEquals(passages.stream().map(AnalysisModels.Passage::id).toList(),inspected);
                assertEquals("s65:condition-1",inventory.at("/unlinkedCandidateIds/64").asText());
            }
        } finally {server.stop(0);}
    }

    @Test void defaultReviewerUsesBoundedCollectionWithoutRemovingOriginalContext()throws Exception {
        var passages=new ArrayList<AnalysisModels.Passage>();
        for(int i=1;i<=65;i++)passages.add(new AnalysisModels.Passage("s"+i,"p","The item has a plain description number "+i+"."));
        var input=new AnalysisModels.EvaluationInput(fixture.input.document(),passages,List.of());
        var requests=new ArrayList<JsonNode>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            var request=json.readTree(exchange.getRequestBody());var data=json.readTree(request.at("/contents/0/parts/0/text").asText());requests.add(data);
            var output=json.createObjectNode();var rows=output.putArray("inspections");
            if(data.has("inspectionSourceIds"))for(var id:data.path("inspectionSourceIds"))
                rows.addObject().put("sourceId",id.asText()).put("status","none").put("reason","조건 없는 설명").putArray("items");
            else output.putArray("decisions");
            byte[] bytes=reply(output,"STOP");exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,4,10000,30000,1000,0,1000000,1));
            new ContextGuardReviewer("test","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,(s,n)->{})
                .withConditionInventory().review(input,ContextGuard.unavailable(),caller.budget());
            assertEquals(4,requests.size());
            assertEquals(List.of(32,32,1),requests.subList(0,3).stream().map(r->r.path("inspectionSourceIds").size()).toList());
            for(var request:requests)assertEquals(65,request.path("passages").size());
        } finally {server.stop(0);}
    }

    @Test void recordedMisattributionDoesNotAbandonLaterBatchOrMoveTheQuote()throws Exception {
        JsonNode recorded;
        try(var stream=getClass().getResourceAsStream("/context-guard/inventory-shutil-misattributed.json")) {
            recorded=json.readTree(stream);
        }
        var passages=new ArrayList<AnalysisModels.Passage>();
        for(var p:recorded.path("passages"))passages.add(json.treeToValue(p,AnalysisModels.Passage.class));
        passages.add(new AnalysisModels.Passage("later","p","This later paragraph is independent."));
        var input=new AnalysisModels.EvaluationInput(fixture.input.document(),passages,List.of());
        var requests=new ArrayList<JsonNode>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            requests.add(json.readTree(exchange.getRequestBody()));
            // First response is the captured erroneous pair, unchanged. The second is a
            // controlled sentinel: it proves execution continues, not AI semantic accuracy.
            var response=requests.size()==1?recorded.path("response"):json.valueToTree(Map.of("inspections",Map.of(
                "later",Map.of("status","none","reason","Independent description","items",List.of()))));
            byte[] bytes=reply(response,"STOP");exchange.sendResponseHeaders(200,bytes.length);
            exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,2,10000,30000,1000,0,1000000,1));
            var result=new ContextGuardInventoryCollector(json,caller,2).collect(input,"test","gemini-test",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->{});
            assertEquals(2,requests.size());
            var output=result.inventory();
            assertEquals(json.valueToTree(List.of("section-72")),output.path("unreviewedSourceIds"));
            assertEquals(1,output.path("candidates").size());
            assertEquals("section-73:condition-1",output.at("/candidates/0/id").asText());
            assertEquals("none",output.at("/inspections/2/status").asText());
            assertEquals("section-73",output.at("/collectionIssues/0/matchingOtherSourceIds/0").asText());
            assertEquals("CONTEXT_CONDITION_INVENTORY",result.failureCode());
            assertEquals(200,result.inputTokens());assertEquals(50,result.outputTokens());
            assertEquals(output.path("candidates"),ContextInventoryCheckpoint.checked(output,input,json).path("candidates"));
        } finally {server.stop(0);}
    }

    @Test void incompleteOrMalformedBatchStillStopsBeforeUnrelatedCalls()throws Exception {
        for(String failure:List.of("MAX_TOKENS","invalid-json","invalid-envelope")) {
            var calls=new AtomicInteger();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            server.createContext("/generate",exchange->{
                exchange.getRequestBody().readAllBytes();calls.incrementAndGet();
                String text=failure.equals("invalid-json")?"{":failure.equals("invalid-envelope")?"{}":json.writeValueAsString(fixture.output());
                var body=Map.of("candidates",List.of(Map.of("finishReason",failure.equals("MAX_TOKENS")?failure:"STOP",
                    "content",Map.of("parts",List.of(Map.of("text",text))))));
                byte[] bytes=json.writeValueAsBytes(body);exchange.sendResponseHeaders(200,bytes.length);
                exchange.getResponseBody().write(bytes);exchange.close();
            });server.start();
            try {
                var caller=new GeminiCaller(new GeminiCallPolicy(1,2,10000,30000,1000,0,1000000,1));
                var result=new ContextGuardInventoryCollector(json,caller,1).collect(fixture.input,"test","gemini-test",
                    URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->{});
                assertEquals(1,calls.get(),failure);assertNotNull(result.failureCode());
                assertEquals(2,result.inventory().path("unreviewedSourceIds").size());
                assertTrue(result.inventory().path("candidates").isEmpty());
            } finally {server.stop(0);}
        }
    }

    byte[] reply(JsonNode output,String finish)throws java.io.IOException {
        return json.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason",finish,
            "content",Map.of("parts",List.of(Map.of("text",json.writeValueAsString(output)))))),
            "usageMetadata",Map.of("promptTokenCount",100,"candidatesTokenCount",20,"thoughtsTokenCount",5)));
    }
}
