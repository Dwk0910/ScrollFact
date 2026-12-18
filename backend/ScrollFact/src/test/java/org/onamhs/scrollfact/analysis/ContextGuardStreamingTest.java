package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardStreamingTest {
    final ObjectMapper json=new ObjectMapper();
    @Test void partialCardProseDoesNotExposeInternalReasonsOrReferences() {
        String raw="{\"inspections\":[{\"reason\":\"PRIVATE\",\"card\":{\"heading\":\"NOT_A_CARD\"}}],\"decisions\":[{\"card\":{\"heading\":\"권한 조건\",\"anchor\":{\"sourceId\":\"SECRET_ID\",\"quote\":\"PRIVATE_QUOTE\"},\"explanation\":\"소유자만 내보낼 수 있";
        assertEquals("권한 조건\n\n소유자만 내보낼 수 있",ContextDraftText.extract(raw));
        assertEquals("앞",ContextDraftText.extract("{\"rows\":[{\"card\":{\"explanation\":\"앞\\uD83D"));
        assertEquals("앞😀",ContextDraftText.extract("{\"rows\":[{\"card\":{\"explanation\":\"앞\\uD83D\\uDE00"));
        assertEquals("",ContextDraftText.extract("{\"resolutions\":[{\"reason\":\"PRIVATE\"}]}"));
        assertEquals("",ContextDraftText.extract("{\"reason\":\"\\\"card\\\":{\\\"explanation\\\":\\\"FAKE\\\"}\"}"));
    }
    @Test void currentComparisonProseAppearsBeforeJsonCompletesWithoutInternalFields() {
        String raw="{\"comparisons\":[{\"id\":\"PRIVATE_ID\",\"reason\":\"PRIVATE_REASON\",\"claimQuote\":\"PRIVATE_QUOTE\",\"disposition\":\"qualifies\",\"heading\":\"전 세계 비용\",\"explanation\":\"국내만의 비용은 아니";
        assertEquals("전 세계 비용\n\n국내만의 비용은 아니",ContextDraftText.extract(raw));
        assertEquals("전 세계 비용\n\n국내만의 비용은 아니에요.",ContextDraftText.extract(raw+"에요.\"}]}"));
    }
    String event(String text,String finish,boolean thought)throws Exception {
        var part=json.createObjectNode().put("text",text).put("thought",thought);
        var candidate=json.createObjectNode();candidate.putObject("content").putArray("parts").add(part);
        if(finish!=null)candidate.put("finishReason",finish);
        var envelope=json.createObjectNode();envelope.putArray("candidates").add(candidate);
        if(finish!=null)envelope.putObject("usageMetadata").put("promptTokenCount",12).put("candidatesTokenCount",4);
        return "data: "+json.writeValueAsString(envelope)+"\n\n";
    }
    EvaluationInput input(OriginalUpdates updates) {
        return new EvaluationInput(new DocumentInfo("https://example.org/guide","Guide"),
            List.of(new Passage("s1","#one","Owners can export files.")),List.of(),List.of(),p->{},DocumentContext.empty(),null,updates);
    }
    @Test void actualReviewStreamsBeforeStopAndRetains503RetryAndCompleteValidation()throws Exception {
        var updates=new CopyOnWriteArrayList<String>();var first=new CountDownLatch(1);
        var early=new AtomicBoolean();var count=new AtomicInteger();var paths=new CopyOnWriteArrayList<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",e->{
            byte[] request=e.getRequestBody().readAllBytes();FailureLessons.verifyPayload(request);paths.add(e.getRequestURI().toString());
            if(count.incrementAndGet()==1){e.sendResponseHeaders(503,0);e.close();return;}
            e.getResponseHeaders().set("Content-Type","text/event-stream");e.sendResponseHeaders(200,0);
            try {
                e.getResponseBody().write((event("PRIVATE_THOUGHT",null,true)+event("{\"decisions\":[{\"card\":{\"explanation\":\"소유자만 ",null,false)).getBytes(StandardCharsets.UTF_8));e.getResponseBody().flush();
                early.set(first.await(2,TimeUnit.SECONDS));
                e.getResponseBody().write(event("내보낼 수 있어요.\"}}]}","STOP",false).getBytes(StandardCharsets.UTF_8));
            }catch(Exception failure){throw new java.io.IOException(failure);}finally{e.close();}
        });server.start();
        try {
            var input=input(new OriginalUpdates(){@Override public void contextDraft(String stage,String text){
                updates.add(stage==null?"CLEARED":text);if(text.equals("소유자만 "))first.countDown();
            }});
            var caller=new GeminiCaller(new GeminiCallPolicy(2,3,5000,15000,1000,0,10_000_000,1));var budget=caller.budget();
            var request=ContextGuardConditionInventory.request(input,json);
            var response=ContextGuardStreaming.call("context-review",caller,"test","local-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v1beta/models/test:generateContent"),json.writeValueAsBytes(request),budget,input,(s,n)->{});
            assertTrue(early.get());assertTrue(paths.stream().allMatch(p->p.endsWith(":streamGenerateContent?alt=sse")));
            assertTrue(updates.contains("소유자만 "));assertTrue(updates.contains("소유자만 내보낼 수 있어요."));
            assertEquals("소유자만 내보낼 수 있어요.",updates.get(updates.size()-1));assertFalse(updates.toString().contains("PRIVATE"));
            assertEquals(List.of(503,200),budget.attempts().stream().map(GeminiCaller.Attempt::http).toList());
            assertEquals("STOP",response.at("/candidates/0/finishReason").asText());
            assertEquals(12,response.at("/usageMetadata/promptTokenCount").asInt());
            // Streaming is not a validation bypass: this fixture is not a valid card.
            var raw=json.readTree(response.at("/candidates/0/content/parts/0/text").asText());
            assertTrue(ContextGuard.read(raw.at("/decisions/0/card"),input).cards().isEmpty());
        }finally{server.stop(0);}
    }
    @Test void groqCompactCardsStreamBeforeProviderClosesHttpResponse() throws Exception {
        var seen=new CountDownLatch(1);var beforeStop=new AtomicBoolean();var streamed=new AtomicBoolean();
        var updates=new CopyOnWriteArrayList<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",e->{
            streamed.set(json.readTree(e.getRequestBody()).path("stream").asBoolean());
            e.getResponseHeaders().set("Content-Type","text/event-stream");e.sendResponseHeaders(200,0);
            try {
                String prefix="{\"cards\":[{\"heading\":\"권한 조건\",\"explanation\":\"소유자만 ";
                String first="data: "+json.writeValueAsString(Map.of("choices",List.of(Map.of("delta",Map.of("content",prefix)))))+"\n\n";
                e.getResponseBody().write(first.getBytes(StandardCharsets.UTF_8));e.getResponseBody().flush();
                beforeStop.set(seen.await(2,TimeUnit.SECONDS));
                String tail="data: "+json.writeValueAsString(Map.of("choices",List.of(Map.of("delta",Map.of("content","내보낼 수 있어요.\"}],\"decisions\":[],\"inspections\":[]}"),"finish_reason","stop"))))+"\n\ndata: [DONE]\n\n";
                e.getResponseBody().write(tail.getBytes(StandardCharsets.UTF_8));
            }catch(Exception ex){throw new java.io.IOException(ex);}finally{e.close();}
        });server.start();
        try {
            var input=input(new OriginalUpdates(){@Override public void contextDraft(String stage,String text){
                updates.add(text);if(text.equals("권한 조건\n\n소유자만 "))seen.countDown();
            }});
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,5000,8000,1,0,10_000_000,1),true);
            var result=GroqContextReader.analyze("local-test","openai/gpt-oss-20b",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/chat/completions"),json,caller,input);
            assertTrue(streamed.get());assertTrue(beforeStop.get(),"HTTP stream must reach UI updates before STOP");
            assertTrue(updates.contains("권한 조건\n\n소유자만 내보낼 수 있어요."));
            assertTrue(result.report().cards().isEmpty(),"Prose is not a substitute for validated references");
        }finally{server.stop(0);}
    }
    @Test void unfinishedProviderResponseClearsProvisionalText()throws Exception {
        var updates=new ArrayList<String>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",e->{
            e.getRequestBody().readAllBytes();e.sendResponseHeaders(200,0);
            try{e.getResponseBody().write(event("{\"rows\":[{\"card\":{\"explanation\":\"버릴 초안",null,false).getBytes(StandardCharsets.UTF_8));}
            catch(Exception failure){throw new java.io.IOException(failure);}finally{e.close();}
        });server.start();
        try {
            var input=input(new OriginalUpdates(){@Override public void contextDraft(String stage,String text){updates.add(stage==null?"CLEARED":text);}});
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,3000,6000,1000,0,10_000_000,1));
            assertThrows(ApiFailure.class,()->ContextGuardStreaming.call("context-anchor",caller,"test","local-test",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v1beta/models/test:generateContent"),
                json.writeValueAsBytes(ContextGuardConditionInventory.request(input,json)),caller.budget(),input,(s,n)->{}));
            assertTrue(updates.contains("버릴 초안"));assertEquals("CLEARED",updates.get(updates.size()-1));
        }finally{server.stop(0);}
    }
}
