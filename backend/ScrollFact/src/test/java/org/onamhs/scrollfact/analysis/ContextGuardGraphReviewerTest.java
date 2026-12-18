package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardGraphReviewerTest {
    final ObjectMapper json=new ObjectMapper();
    final ContextGraphAnchorReviewReplayTest cards=new ContextGraphAnchorReviewReplayTest();

    EvaluationInput input(int claims) {
        var passages=new ArrayList<Passage>();
        for(int i=0;i<claims;i++)passages.add(new Passage("claim-"+i,"#not-sent-"+i,"Export archive "+i+" to a file."));
        passages.add(new Passage("rule","#not-sent-rule","Only workspace owners may export archives."));
        return new EvaluationInput(new DocumentInfo("https://example.org/export","Archive export guide"),passages,List.of());
    }
    JsonNode collection(EvaluationInput input) {
        var output=json.createObjectNode();var inspections=output.putArray("inspections");
        ContextGuardQuoteReferences.sources(input).forEach((id,text)->{
            var row=inspections.addObject().put("sourceId",id).put("status",id.equals("rule")?"found":"none").put("reason","원문에서 자격 조건을 찾았어요.");
            var items=row.putArray("items");
            if(id.equals("rule"))items.addObject().put("quote",text).put("kind","condition").put("reason","내보내기 권한 조건이에요.");
        });return output;
    }
    ObjectNode graph(EvaluationInput input) {
        var output=json.createObjectNode();var row=output.putArray("resolutions").addObject().put("candidateId","rule:condition-1").put("status","proposed");
        var targets=row.putArray("targets");row.putArray("considered");
        for(var p:input.passages())if(p.id().startsWith("claim-"))targets.addObject().put("sourceId",p.id()).put("startPart",0).put("endPart",0);
        return output;
    }
    JsonNode anchor(JsonNode body) {
        var output=json.createObjectNode();var rows=output.putArray("rows");
        for(var id:body.path("selectedAnchorSourceIds")) {
            var indexes=new ArrayList<Integer>();
            for(var proposal:body.path("connectionProposals"))if(id.asText().equals(proposal.path("claimSourceId").asText()))indexes.add(proposal.path("proposalIndex").asInt());
            rows.add(cards.row(id.asText(),"applicable",indexes.stream().mapToInt(Integer::intValue).toArray()));
        }return output;
    }
    String kind(JsonNode request) {
        var properties=request.at("/generationConfig/responseJsonSchema/properties");
        if(properties.has("rows"))return "anchor";
        if(properties.has("resolutions"))return "graph";
        if(properties.has("inspections"))return "inventory";
        throw new IllegalArgumentException("Unexpected request contract");
    }
    JsonNode body(JsonNode request)throws Exception{return json.readTree(request.at("/contents/0/parts/0/text").asText());}
    record Reply(int http,JsonNode output,String finish) {
        Reply(JsonNode output){this(200,output,"STOP");}
    }
    final class Local implements AutoCloseable {
        final HttpServer server;
        final List<JsonNode> requests=new ArrayList<>();
        final List<String> kinds=new ArrayList<>();
        Local(EvaluationInput input,BiFunction<String,JsonNode,Reply> override)throws Exception {
            server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            server.createContext("/generate",exchange->{
                var request=json.readTree(exchange.getRequestBody());requests.add(request);String kind=kind(request);kinds.add(kind);
                var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
                Reply answer=override==null?null:override.apply(kind,data);
                if(answer==null)answer=new Reply(switch(kind){case "inventory"->collection(input);case "graph"->graph(input);default->anchor(data);});
                byte[] bytes=json.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason",answer.finish(),
                    "content",Map.of("parts",List.of(Map.of("text",json.writeValueAsString(answer.output())))))),
                    "usageMetadata",Map.of("promptTokenCount",100,"candidatesTokenCount",20,"thoughtsTokenCount",5)));
                if(answer.http()==200&&"alt=sse".equals(exchange.getRequestURI().getQuery())) {
                    bytes=("data: "+new String(bytes,java.nio.charset.StandardCharsets.UTF_8)+"\n\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type","text/event-stream");
                }
                exchange.sendResponseHeaders(answer.http(),bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
            });server.start();
        }
        URI endpoint(){return URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate");}
        public void close(){server.stop(0);}
    }
    GeminiCaller caller(int attempts,int maxCalls) {
        return new GeminiCaller(new GeminiCallPolicy(attempts,maxCalls,10000,90000,1000,0,10_000_000,1));
    }
    ContextGuardReviewer reviewer(Local server,GeminiCaller caller,boolean fidelity) {
        return new ContextGuardReviewer("local-test","gemini-test",server.endpoint(),json,caller,(s,n)->{}).withConnectionGraphReview(fidelity);
    }
    void partialContract(ContextGuard.Report report,EvaluationInput input) {
        assertEquals("partial",report.status());assertTrue(report.cards().size()<=24);
        assertEquals("model_review",report.coverage().method());assertTrue(report.coverage().reviewedSourceIds().isEmpty());
        assertEquals(ContextGuard.sourceIds(input),report.coverage().unreviewedSourceIds());
        for(String field:List.of("fullSourceCoverageVerified","outsideGraphRelationsReviewed","semanticAccuracyVerified"))
            assertFalse(report.conditionInventory().path("graphScope").path(field).asBoolean(true));
    }

    EvaluationInput updates(EvaluationInput input,OriginalUpdates updates) {
        return new EvaluationInput(input.document(),input.passages(),input.sources(),input.images(),input.progress(),input.context(),input.draft(),updates);
    }
    @Test void completedFirstBatchIsDeliveredBeforeNextCallAndSnapshotsKeepUnreviewedScope()throws Exception {
        var base=input(4);var delivered=new java.util.concurrent.CopyOnWriteArrayList<ContextGuard.Report>();
        var input=updates(base,new OriginalUpdates(){@Override public void contextReady(ContextGuard.Report report){delivered.add(report);}});
        var observations=new java.util.concurrent.CopyOnWriteArrayList<List<Integer>>();
        try(var local=new Local(input,(kind,data)->{
            observations.add(delivered.stream().map(report->report.cards().size()).toList());return null;
        })) {
            var caller=caller(1,4);var result=reviewer(local,caller,true).review(input,ContextGuard.unavailable(),caller.budget());
            assertEquals(List.of(List.of(),List.of(),List.of(),List.of(3)),observations);
            assertEquals(List.of(3,4,4),delivered.stream().map(report->report.cards().size()).toList());
            for(var snapshot:delivered)partialContract(snapshot,input);
            assertEquals(1,delivered.get(0).conditionInventory().path("graphUnreviewedLinks").size());
            assertEquals(result.report(),delivered.get(delivered.size()-1));
            assertEquals(4,local.requests.size()); // callbacks do not reset or spend another budget
        }
    }
    @Test void invalidSiblingAndTruncatedLaterResponseNeverEnterAnEarlierValidSnapshot()throws Exception {
        var base=input(4);var delivered=new ArrayList<ContextGuard.Report>();
        var input=updates(base,new OriginalUpdates(){@Override public void contextReady(ContextGuard.Report report){delivered.add(report);}});
        try(var local=new Local(input,(kind,data)->{
            if(!kind.equals("anchor"))return null;
            var output=anchor(data);
            if(data.at("/selectedAnchorSourceIds/0").asText().equals("claim-3"))return new Reply(200,output,"MAX_TOKENS");
            ((ObjectNode)output.at("/rows/1")).putArray("comparisons");
            return new Reply(output);
        })) {
            var caller=caller(1,4);reviewer(local,caller,true).review(input,ContextGuard.unavailable(),caller.budget());
            assertEquals(2,delivered.size());
            for(var snapshot:delivered) {
                assertEquals(List.of("claim-0","claim-2"),snapshot.cards().stream().map(card->card.anchor().sourceId()).toList());
                partialContract(snapshot,input);
            }
            assertEquals("context_graph_incomplete",delivered.get(1).conditionInventory().path("graphReviewStopReason").asText());
        }
    }
    @Test void cancelledDeliveryStopsBeforeAnotherBatchInsteadOfBecomingPartialSuccess()throws Exception {
        var base=input(4);var delivered=new ArrayList<ContextGuard.Report>();
        var input=updates(base,new OriginalUpdates(){@Override public void contextReady(ContextGuard.Report report){
            delivered.add(report);throw new java.util.concurrent.CancellationException("Job deleted");
        }});
        try(var local=new Local(input,null)) {
            var caller=caller(1,4);
            assertThrows(java.util.concurrent.CancellationException.class,
                ()->reviewer(local,caller,true).review(input,ContextGuard.unavailable(),caller.budget()));
            assertEquals(List.of("inventory","graph","anchor"),local.kinds);
            assertEquals(1,delivered.size());assertEquals(3,delivered.get(0).cards().size());
        }
    }

    @Test void selectedProductionReviewerRunsThreeRealContractsOnSameRemainingBudget()throws Exception {
        var input=input(2);var before=json.valueToTree(input);
        try(var local=new Local(input,null)) {
            var caller=caller(1,4);var budget=caller.budget();budget.calls=1; // the existing narrative already used one call
            var outcome=reviewer(local,caller,true).review(input,new ContextGuard.Report("completed",List.of(),0),budget);
            assertEquals(List.of("inventory","graph","anchor"),local.kinds);assertEquals(4,budget.calls);
            assertEquals(2,outcome.report().cards().size());partialContract(outcome.report(),input);
            assertEquals(300,outcome.inputTokens());assertEquals(75,outcome.outputTokens());assertEquals(before,json.valueToTree(input));
            for(var request:local.requests) {
                FailureLessons.verifyPayload(json.writeValueAsBytes(request));var data=body(request);
                assertEquals(4,data.path("passages").size());assertEquals("Archive export guide",data.at("/passages/0/text").asText());
                assertEquals(json.valueToTree(input.context()),data.path("context"));assertFalse(data.toString().contains("#not-sent"));
            }
            var anchorRequest=local.requests.get(2);var data=body(anchorRequest);
            assertEquals(1,data.path("conditionCandidates").size());assertEquals(2,data.path("connectionProposals").size());
            assertTrue(data.path("candidates").isEmpty()); // the discovery graph was never injected as already-supported cards
            assertEquals(ContextGuardAnchorReview.instructions(json.createObjectNode().put("presentationFidelity",true),json),anchorRequest.at("/systemInstruction/parts/0/text").asText());
            assertEquals(2,outcome.report().conditionInventory().at("/graphScope/acceptedReceipts").asInt());
            assertFalse(outcome.report().conditionInventory().path("unlinkedCandidateIds").isEmpty());
        }
    }

    @Test void defaultReviewerStillUsesLegacyContractInsteadOfSilentlyEnablingGraph()throws Exception {
        var input=input(1);var reviewer=new ContextGuardReviewer("test","gemini-test",URI.create("https://example.invalid"),json,null,(s,n)->{});
        var request=json.readTree(reviewer.request(input,ContextGuard.unavailable()));
        assertTrue(request.at("/generationConfig/responseJsonSchema/properties").has("inspections"));
        assertTrue(request.at("/generationConfig/responseJsonSchema/properties").has("decisions"));
        assertFalse(request.at("/generationConfig/responseJsonSchema/properties").has("rows"));
    }

    @Test void exhaustedSharedBudgetKeepsPublishedFirstBatchAndUnexecutedAnchorsPending()throws Exception {
        var input=input(7);
        try(var local=new Local(input,null)) {
            var caller=caller(1,4);var budget=caller.budget();budget.calls=1;
            var outcome=reviewer(local,caller,false).review(input,ContextGuard.unavailable(),budget);
            assertEquals(List.of("inventory","graph","anchor"),local.kinds);assertEquals(4,budget.calls);
            assertEquals(3,outcome.report().cards().size());partialContract(outcome.report(),input);
            var detail=outcome.report().conditionInventory();assertEquals(4,detail.path("graphUnreviewedLinks").size());
            assertEquals("gemini_budget_exhausted",detail.path("graphReviewStopReason").asText());
            assertEquals("claim-3",detail.at("/graphUnreviewedLinks/0/claimSourceId").asText());
            assertEquals(300,outcome.inputTokens());assertEquals(75,outcome.outputTokens());
            assertFalse(local.requests.get(2).at("/systemInstruction/parts/0/text").asText().contains(ContextGuardAnchorReview.PRESENTATION_MARKER));
        }
    }

    @Test void oneFailedAnchorCannotEraseGoodSiblingOrPublishWithoutAnApprovalReceipt()throws Exception {
        var input=input(3);
        try(var local=new Local(input,(kind,data)->{
            if(!kind.equals("anchor"))return null;
            var output=anchor(data);
            ((ObjectNode)output.at("/rows/1")).putArray("comparisons");
            ((ObjectNode)output.at("/rows/2/comparisons/0")).put("verdict","not_applicable");
            return new Reply(output);
        })) {
            var caller=caller(1,4);var result=reviewer(local,caller,true).review(input,ContextGuard.unavailable(),caller.budget()).report();
            assertEquals(1,result.cards().size());assertEquals("claim-0",result.cards().get(0).anchor().sourceId());
            assertEquals(2,result.conditionInventory().path("graphUnreviewedLinks").size());
            assertEquals(0,result.conditionInventory().at("/graphScope/declinedReceipts").asInt());partialContract(result,input);
        }
    }

    @Test void laterBatchCannotLegalizeAnEarlierOutOfScopeCard()throws Exception {
        var input=input(4);
        try(var local=new Local(input,(kind,data)->{
            if(!kind.equals("anchor"))return null;
            if(data.at("/selectedAnchorSourceIds/0").asText().equals("claim-0")){
                var output=anchor(data);((ArrayNode)output.path("rows")).add(cards.row("claim-3","applicable",3));return new Reply(output);
            }
            return new Reply(cards.output());
        })) {
            var caller=caller(1,4);var result=reviewer(local,caller,false).review(input,ContextGuard.unavailable(),caller.budget()).report();
            assertEquals(4,local.requests.size());assertEquals(3,result.cards().size());
            assertTrue(result.cards().stream().noneMatch(c->c.anchor().sourceId().equals("claim-3")));
            assertEquals("claim-3",result.conditionInventory().at("/graphUnreviewedLinks/0/claimSourceId").asText());partialContract(result,input);
        }
    }

    @Test void truncatedLaterAnswerRetainsEarlierCardsAndCountsItsActualUsage()throws Exception {
        var input=input(4);
        try(var local=new Local(input,(kind,data)->kind.equals("anchor")&&data.at("/selectedAnchorSourceIds/0").asText().equals("claim-3")
            ?new Reply(200,anchor(data),"MAX_TOKENS"):null)) {
            var caller=caller(1,5);var outcome=reviewer(local,caller,true).review(input,ContextGuard.unavailable(),caller.budget());
            assertEquals(3,outcome.report().cards().size());assertEquals(1,outcome.report().conditionInventory().path("graphUnreviewedLinks").size());
            assertEquals(400,outcome.inputTokens());assertEquals(100,outcome.outputTokens());
            assertEquals("context_graph_incomplete",outcome.report().conditionInventory().path("graphReviewStopReason").asText());
        }
    }

    @Test void invalidGraphReferenceDoesNotEraseValidProposalAndNeverBecomesACard()throws Exception {
        var input=input(2);
        try(var local=new Local(input,(kind,data)->{
            if(!kind.equals("graph"))return null;var output=graph(input);
            ((ObjectNode)output.at("/resolutions/0/targets/1")).put("sourceId","unknown");return new Reply(output);
        })) {
            var caller=caller(1,4);var result=reviewer(local,caller,false).review(input,ContextGuard.unavailable(),caller.budget()).report();
            assertEquals(1,result.cards().size());assertEquals("claim-0",result.cards().get(0).anchor().sourceId());
            assertEquals(1,result.conditionInventory().path("graphRejectedReferences").size());partialContract(result,input);
        }
    }

    @Test void negativeDiscoveryIsNotInventedClearanceAndDoesNotSpendAnAnchorCall()throws Exception {
        var input=input(1);
        try(var local=new Local(input,(kind,data)->{
            if(!kind.equals("graph"))return null;var output=graph(input);var row=(ObjectNode)output.at("/resolutions/0");
            row.put("status","no_target_proposed");row.putArray("targets");row.putArray("considered").addObject().put("sourceId","claim-0").put("startPart",0).put("endPart",0);
            return new Reply(output);
        })) {
            var caller=caller(1,4);var result=reviewer(local,caller,true).review(input,ContextGuard.unavailable(),caller.budget()).report();
            assertEquals(List.of("inventory","graph"),local.kinds);assertTrue(result.cards().isEmpty());partialContract(result,input);
            assertEquals("rule:condition-1",result.conditionInventory().at("/unlinkedCandidateIds/0").asText());
            assertEquals("no_target_proposed",result.conditionInventory().at("/graphDiscovery/resolutions/0/status").asText());
        }
    }

    @Test void sharedRetryUsesIdenticalGraphPayloadAndDoesNotResetTheBudget()throws Exception {
        var input=input(1);var attempts=new int[1];
        try(var local=new Local(input,(kind,data)->kind.equals("graph")&&attempts[0]++==0?new Reply(503,json.createObjectNode(),"STOP"):null)) {
            var caller=caller(2,4);var budget=caller.budget();var result=reviewer(local,caller,true).review(input,ContextGuard.unavailable(),budget);
            assertEquals(List.of("inventory","graph","graph","anchor"),local.kinds);assertEquals(4,budget.calls);
            assertEquals(local.requests.get(1),local.requests.get(2));assertEquals(1,result.report().cards().size());
            assertEquals(300,result.inputTokens());assertEquals(75,result.outputTokens());
        }
    }

    @Test void cardCapacityReservesOutputScopeInsteadOfTruncatingGeneratedCards()throws Exception {
        var input=input(26);
        try(var local=new Local(input,(kind,data)->{
            if(!kind.equals("anchor")||!data.at("/selectedAnchorSourceIds/0").asText().equals("claim-0"))return null;
            var output=anchor(data);((ArrayNode)output.path("rows")).set(0,cards.row("claim-0","not_applicable",0));return new Reply(output);
        })) {
            var caller=caller(1,15);var result=reviewer(local,caller,false).review(input,ContextGuard.unavailable(),caller.budget()).report();
            assertEquals(24,result.cards().size());assertEquals(11,local.requests.size());
            var last=body(local.requests.get(local.requests.size()-1));assertEquals(1,last.path("selectedAnchorSourceIds").size());
            assertEquals("claim-24",last.at("/selectedAnchorSourceIds/0").asText());
            assertEquals(26,last.path("connectionProposals").size());assertEquals(28,last.path("passages").size());
            assertEquals("card_capacity",result.conditionInventory().path("graphReviewStopReason").asText());
            assertEquals(1,result.conditionInventory().path("graphUnreviewedLinks").size());
            assertEquals("claim-25",result.conditionInventory().at("/graphUnreviewedLinks/0/claimSourceId").asText());
            assertEquals(1,result.conditionInventory().at("/graphScope/declinedReceipts").asInt());partialContract(result,input);
        }
    }

    @Test void zeroRemainingBudgetCannotBecomeAnEmptyCompletedReport() {
        var input=input(1);var caller=caller(1,4);var budget=caller.budget();budget.calls=4;
        var reviewer=new ContextGuardReviewer("test","gemini-test",URI.create("http://127.0.0.1:1/never"),json,caller,(s,n)->{}).withConnectionGraphReview();
        var result=reviewer.review(input,ContextGuard.unavailable(),budget);assertTrue(result.report().cards().isEmpty());partialContract(result.report(),input);
        assertEquals(4,budget.calls);assertEquals(0,result.inputTokens());
    }

    @Test void diagnosticConsumerCannotMutateTheRequestOrTheRetainedGraph()throws Exception {
        var input=input(1);
        try(var local=new Local(input,null)) {
            var caller=caller(1,4);var reviewer=new ContextGuardReviewer("test","gemini-test",local.endpoint(),json,caller,
                (s,n)->{if(n instanceof ObjectNode o)o.removeAll();}).withConnectionGraphReview();
            var result=reviewer.review(input,ContextGuard.unavailable(),caller.budget());
            assertEquals(1,result.report().cards().size());assertEquals(1,result.report().conditionInventory().path("graphProposalReceipts").size());
            for(var request:local.requests)FailureLessons.verifyPayload(json.writeValueAsBytes(request));
        }
    }
}
