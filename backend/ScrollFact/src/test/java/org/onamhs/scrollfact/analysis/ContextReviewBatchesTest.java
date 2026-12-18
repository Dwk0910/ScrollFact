package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextReviewBatchesTest {
    final ObjectMapper json=new ObjectMapper();
    EvaluationInput input(int count) {
        var sources=new ArrayList<Passage>();
        for(int i=0;i<count;i++)sources.add(new Passage("p"+i,"p",i%2==0?"Operation "+i+" is available.":"Operation "+(i-1)+" requires owner permission."));
        return new EvaluationInput(new DocumentInfo("https://example.test/full",""),sources,List.of());
    }
    ObjectNode answer(JsonNode data,boolean manyCards) {
        var root=json.createObjectNode();var rows=root.putArray("inspections");var decisions=root.putArray("decisions");
        for(var id:data.path("reviewSourceIds")) {
            int n=Integer.parseInt(id.asText().substring(1));boolean linked=manyCards||n<2;
            var row=rows.addObject().put("sourceId",id.asText()).put("status","reviewed")
                .put("finding",linked?"needs_link":"self_contained").put("reason","원문 전체와 권한 적용 범위를 대조했습니다.");
            if(linked)row.putArray("relatedSourceIds").add("p"+(n%2==0?n+1:n-1));else row.putArray("relatedSourceIds");
            if(linked&&n%2==0)decisions.add(decision(n));
        }
        return root;
    }
    ObjectNode decision(int n) {
        var d=json.createObjectNode().put("verdict","supported").put("target","같은 작업의 이용자")
            .put("time","동일한 현재 규칙").put("scope","소유자 권한").put("relation","뒤의 권한 조건이 앞의 작업 가능 범위를 제한합니다.");
        var card=d.putObject("card").put("kind","condition").put("heading","작업 "+n+"의 권한 조건")
            .put("explanation","이 작업은 소유자 권한이 있어야 사용할 수 있습니다.").put("boundary","원문에 명시된 작업의 권한 조건입니다.");
        card.putObject("anchor").put("sourceId","p"+n).put("startPart",0).put("endPart",0);
        card.putArray("related").addObject().put("sourceId","p"+(n+1)).put("startPart",0).put("endPart",0);
        return d;
    }
    record Run(ContextGuardReviewer.Outcome outcome,List<JsonNode> requests,List<JsonNode> partials,List<Integer> publishedAt) {}
    Run run(int count,boolean many,int failAt)throws Exception {
        var base=input(count);var requests=new ArrayList<JsonNode>();var partials=new ArrayList<JsonNode>();var publishedAt=new ArrayList<Integer>();
        var input=new EvaluationInput(base.document(),base.passages(),base.sources(),base.images(),base.progress(),base.context(),null,
            new OriginalUpdates(){@Override public void contextReady(ContextGuard.Report report){partials.add(json.valueToTree(report));publishedAt.add(requests.size());}});
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            var request=json.readTree(exchange.getRequestBody());requests.add(request);
            var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
            var envelope=new ContextGuardInventoryCollectorTest().reply(answer(data,many),requests.size()==failAt?"MAX_TOKENS":"STOP");
            byte[] bytes=("data: "+new String(envelope,java.nio.charset.StandardCharsets.UTF_8)+"\n\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","text/event-stream");
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,8,10000,30000,1000,0,1000000,1));
            var reviewer=new ContextGuardReviewer("local","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,
                (stage,data)->{});
            return new Run(reviewer.review(input,ContextGuard.unavailable(),caller.budget()),requests,partials,publishedAt);
        } finally {server.stop(0);}
    }
    @Test void productionReviewPartitionsOutputButEveryCallReadsAllOriginalsAndLessons()throws Exception {
        var run=run(50,false,-1);assertEquals(3,run.requests.size());assertEquals(List.of(1,2,3),run.publishedAt);
        assertEquals("completed",run.outcome.report().status());assertEquals(1,run.outcome.report().cards().size());
        assertEquals(50,run.outcome.report().coverage().reviewedSourceIds().size());
        assertEquals(300,run.outcome.inputTokens());assertEquals(75,run.outcome.outputTokens());
        var visited=new ArrayList<String>();
        for(var request:run.requests) {
            var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
            assertEquals(50,data.path("passages").size());assertEquals(50,data.path("quoteParts").size());
            assertTrue(data.path("reviewSourceIds").size()<=24);data.path("reviewSourceIds").forEach(id->visited.add(id.asText()));
            FailureLessons.verifyPayload(json.writeValueAsBytes(request));
            for(int i=0;i<50;i++)assertEquals(input(50).passages().get(i).text(),data.at("/passages/"+i+"/text").asText());
        }
        assertEquals(ContextGuard.sourceIds(input(50)),visited);
        assertEquals(24,run.partials.get(0).at("/coverage/reviewedSourceIds").size());
        assertEquals("partial",run.partials.get(0).path("status").asText());
    }
    @Test void truncatedLaterBatchDoesNotEraseValidatedEarlierCardOrCertifyOmittedSources()throws Exception {
        var run=run(50,false,2);assertEquals(2,run.requests.size());
        assertEquals("partial",run.outcome.report().status());assertEquals(1,run.outcome.report().cards().size());
        assertEquals(24,run.outcome.report().coverage().reviewedSourceIds().size());
        assertEquals(26,run.outcome.report().coverage().unreviewedSourceIds().size());
        assertEquals(200,run.outcome.inputTokens());assertEquals(50,run.outcome.outputTokens());
    }
    @Test void accumulatedCardsAreNotAllDiscardedByOldSingleResponseLimit()throws Exception {
        var run=run(50,true,-1);assertEquals(3,run.requests.size());
        assertEquals(25,run.outcome.report().cards().size());assertEquals("completed",run.outcome.report().status());
        assertEquals(25,run.outcome.report().cards().stream().map(ContextGuard.Card::id).distinct().count());
    }
    @Test void conditionOnlyTailHasEmptyInspectionsAndNoCandidateIsDropped()throws Exception {
        var inventory=json.createObjectNode();var candidates=inventory.putArray("candidates");
        for(int i=0;i<19;i++)candidates.addObject().put("id","c"+i);
        var plan=ContextReviewBatches.plan(List.of("a","b"),inventory);
        assertEquals(List.of(8,8,3),plan.stream().map(b->b.conditions().size()).toList());
        assertTrue(plan.get(1).sources().isEmpty());assertTrue(plan.get(2).sources().isEmpty());
        assertEquals(19,plan.stream().flatMap(b->b.conditions().stream()).distinct().count());
    }
    @Test void outOfScopeAndDuplicateRowsCannotOverwriteEarlierReceipts() {
        var batch=new ContextReviewBatches.Batch(List.of("p1"),List.of("c1"));
        var original=ContextReviewBatches.empty(json);original.withArray("inspections").addObject().put("sourceId","p0").put("reason","original");
        for(String bad:List.of("p0","unknown")) {
            var addition=ContextReviewBatches.empty(json);addition.withArray("inspections").addObject().put("sourceId",bad);
            assertThrows(IllegalArgumentException.class,()->ContextReviewBatches.append(original,addition,batch,null,json));
        }
        var duplicate=ContextReviewBatches.empty(json);duplicate.withArray("inspections").addObject().put("sourceId","p1");duplicate.withArray("inspections").addObject().put("sourceId","p1");
        assertThrows(IllegalArgumentException.class,()->ContextReviewBatches.append(original,duplicate,batch,null,json));
        var wrongCandidate=ContextReviewBatches.empty(json);wrongCandidate.withArray("conditionResolutions").addObject().put("candidateId","other");
        assertThrows(IllegalArgumentException.class,()->ContextReviewBatches.append(original,wrongCandidate,batch,null,json));
        assertEquals("original",original.at("/inspections/0/reason").asText());
        var missing=ContextReviewBatches.append(original,ContextReviewBatches.empty(json),batch,null,json);
        assertEquals(1,missing.path("inspections").size());assertTrue(missing.path("conditionResolutions").isEmpty());
    }
    @Test void repairsAreAlsoPartitionedAndCannotRecreateAnUnboundedResponse()throws Exception {
        var input=input(50);var scopes=new ArrayList<List<String>>();var count=new int[]{0};
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            var request=json.readTree(exchange.getRequestBody());var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
            var repair=data.has("repairSourceIds");var ids=data.path(repair?"repairSourceIds":"reviewSourceIds");
            var selected=new ArrayList<String>();ids.forEach(id->selected.add(id.asText()));scopes.add(selected);count[0]++;
            var output=ContextReviewBatches.empty(json);output.remove("conditionResolutions");
            for(var id:ids)output.withArray("inspections").addObject().put("sourceId",id.asText())
                .put("status",repair?"reviewed":"uncertain").put("finding",repair?"self_contained":"uncertain")
                .put("reason",repair?"테스트에서 대조를 완료했습니다.":"테스트에서 검토를 보류했습니다.").putArray("relatedSourceIds");
            byte[] bytes=new ContextGuardInventoryCollectorTest().reply(output,"STOP");
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,8,10000,30000,1000,0,1000000,1));
            var reader=new ContextGuardReviewer("local","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,(s,n)->{});
            var result=reader.review(input,ContextGuard.unavailable(),caller.budget());
            assertEquals(6,count[0]);assertEquals(List.of(24,24,2,24,24,2),scopes.stream().map(List::size).toList());
            assertEquals("completed",result.report().status());assertTrue(result.report().cards().isEmpty());
        } finally {server.stop(0);}
    }

}
