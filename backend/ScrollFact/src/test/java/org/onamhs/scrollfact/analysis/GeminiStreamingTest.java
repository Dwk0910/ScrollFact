package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class GeminiStreamingTest {
    private final ObjectMapper json=new ObjectMapper();
    private String event(String text,String finish) throws Exception {
        var part=json.createObjectNode().put("text",text);
        var candidate=json.createObjectNode().set("content",json.createObjectNode().set("parts",json.createArrayNode().add(part)));
        if(finish!=null)((com.fasterxml.jackson.databind.node.ObjectNode)candidate).put("finishReason",finish);
        var envelope=json.createObjectNode().set("candidates",json.createArrayNode().add(candidate));
        return "data: "+json.writeValueAsString(envelope)+"\r\n\r\n";
    }
    @Test void bytesAndKoreanEscapesStreamBeforeCompletionAndThoughtsStayPrivate() throws Exception {
        var updates=new ArrayList<String>();var subscriber=new GeminiStreamSubscriber(updates::add);
        subscriber.onSubscribe(new Flow.Subscription(){public void request(long n){}public void cancel(){}});
        String stream=":heartbeat\n\ndata: {\"candidates\":[{\"content\":{\"parts\":[{\"thought\":true,\"text\":\"PRIVATE\"}]}}]}\n\n"+event("안녕",null)+event("하세요","STOP")+"data: {\"usageMetadata\":{\"promptTokenCount\":9,\"candidatesTokenCount\":3}}\n\n";
        for(byte b:stream.getBytes(StandardCharsets.UTF_8))subscriber.onNext(List.of(ByteBuffer.wrap(new byte[]{b})));
        assertThat(updates).containsExactly("안녕","안녕하세요");
        assertThat(subscriber.getBody().toCompletableFuture().isDone()).isFalse();
        subscriber.onComplete();var result=json.readTree(subscriber.getBody().toCompletableFuture().get());
        assertThat(result.at("/candidates/0/content/parts/0/text").asText()).isEqualTo("안녕하세요");
        assertThat(result.toString()).doesNotContain("PRIVATE");assertThat(result.at("/usageMetadata/promptTokenCount").asInt()).isEqualTo(9);
    }
    @Test void displayDecodesIncompleteTextButNeverShowsJsonIdsOrEmbeddedFakeKeys() {
        String raw="{\"readingUnits\":[{\"endSourceId\":\"secret-id\",\"title\":\"제목\",\"paragraphs\":[{\"sourceIds\":[\"secret-id\"],\"text\":\"한글 \\n인용 \\\"text\\\": 가";
        assertThat(NarrativeDraftText.extract(raw)).isEqualTo("제목\n\n한글 \n인용 \"text\": 가");
        assertThat(NarrativeDraftText.extract("{\"text\":\"앞\\uD83D")).isEqualTo("앞");
        assertThat(NarrativeDraftText.extract("{\"text\":\"앞\\uD83D\\uDE00")).isEqualTo("앞😀");
        assertThat(NarrativeDraftText.extract("{\"sourceIds\":[\"not text\"]")).isEmpty();
    }
    @Test void actualHttpPublishesBeforeServerFinishesAndRetains503Policy() throws Exception {
        var count=new AtomicInteger();var gotText=new CountDownLatch(1);var early=new AtomicBoolean();
        var paths=new CopyOnWriteArrayList<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",e->{
            e.getRequestBody().readAllBytes();paths.add(e.getRequestURI().toString());
            if(count.incrementAndGet()==1){e.sendResponseHeaders(503,0);e.close();return;}
            e.getResponseHeaders().set("Content-Type","text/event-stream");e.sendResponseHeaders(200,0);
            try {
                e.getResponseBody().write(event("첫 글자",null).getBytes(StandardCharsets.UTF_8));e.getResponseBody().flush();
                early.set(gotText.await(2,TimeUnit.SECONDS));
                e.getResponseBody().write(event("가 이어집니다.","STOP").getBytes(StandardCharsets.UTF_8));
            }catch(Exception failure){throw new java.io.IOException(failure);}finally{e.close();}
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(2,4,4000,10000,1000,0,100000,1));
            var updates=new CopyOnWriteArrayList<String>();var budget=caller.budget();
            var result=caller.call("test","test-only",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v1beta/models/test:generateContent"),"{}".getBytes(),budget,p->{},text->{updates.add(text);if(!text.isEmpty())gotText.countDown();});
            assertThat(early.get()).isTrue();assertThat(paths).allMatch(p->p.endsWith(":streamGenerateContent?alt=sse"));
            assertThat(updates).containsSubsequence("첫 글자","첫 글자가 이어집니다.");
            assertThat(budget.attempts()).extracting(GeminiCaller.Attempt::http).containsExactly(503,200);
            assertThat(result.at("/candidates/0/finishReason").asText()).isEqualTo("STOP");
        }finally{server.stop(0);}
    }
    @Test void truncatedAttemptIsClearedBeforeRetry() throws Exception {
        var count=new AtomicInteger();var updates=new CopyOnWriteArrayList<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",e->{
            e.getRequestBody().readAllBytes();e.sendResponseHeaders(200,0);
            try{e.getResponseBody().write((count.incrementAndGet()==1?event("버릴 초안",null):event("새 초안","STOP")).getBytes(StandardCharsets.UTF_8));}
            catch(Exception failure){throw new java.io.IOException(failure);}finally{e.close();}
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(2,4,2000,6000,1000,0,100000,1));
            caller.call("test","test-only",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),"{}".getBytes(),caller.budget(),p->{},updates::add);
            assertThat(updates).containsSubsequence("버릴 초안","","새 초안");
        }finally{server.stop(0);}
    }
    @Test void receivingTextDoesNotResetOverallDeadlineOrPublishAfterTimeout() throws Exception {
        var updates=new CopyOnWriteArrayList<String>();
        var executor=Executors.newCachedThreadPool();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.setExecutor(executor);
        server.createContext("/",e->{
            e.getRequestBody().readAllBytes();
            e.getResponseHeaders().set("Content-Type","text/event-stream");
            e.sendResponseHeaders(200,0);
            try {
                for(int i=0;i<50;i++) {
                    e.getResponseBody().write(event("이어지는 내용",null).getBytes(StandardCharsets.UTF_8));
                    e.getResponseBody().flush();Thread.sleep(50);
                }
            }catch(Exception ignored){}finally{e.close();}
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,600,1200,1000,0,100000,1));
            var budget=caller.budget();long start=System.nanoTime();
            assertThatThrownBy(()->caller.call("test","test-only",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),
                "{}".getBytes(StandardCharsets.UTF_8),budget,p->{},updates::add)).isInstanceOf(ApiFailure.class);
            assertThat(updates).anyMatch(text->!text.isEmpty());
            assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)).isLessThan(2000);
            assertThat(budget.attempts()).hasSize(1);
            assertThat(budget.attempts().get(0).classification()).isEqualTo("CLIENT_TIMEOUT");
            assertThat(budget.attempts().get(0).outputTokens()).isNull();
            int count=updates.size();Thread.sleep(150);
            assertThat(updates).hasSize(count);
        }finally{server.stop(0);executor.shutdownNow();}
    }
}
