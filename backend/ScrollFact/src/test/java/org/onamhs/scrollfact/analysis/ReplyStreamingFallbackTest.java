package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ReplyStreamingFallbackTest {
 final ObjectMapper json=new ObjectMapper();
 JsonNode input()throws Exception{return new ReplyGuardTest().input();}
 String answer()throws Exception{return json.writeValueAsString(new ReplyGuardTest().answer());}
 @Test void unavailablePrimaryFallsThroughWithoutSleepingAndUsesValidatedAlternate()throws Exception{
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);var count=new AtomicInteger();
  server.createContext("/",e->{try{var body=json.readTree(e.getRequestBody());count.incrementAndGet();byte[] bytes;
   if(body.path("model").asText().equals("slow")){e.getResponseHeaders().set("retry-after","60");bytes="{}".getBytes();e.sendResponseHeaders(429,bytes.length);}
   else{try{bytes=json.writeValueAsBytes(Map.of("choices",List.of(Map.of("finish_reason","stop","message",Map.of("content",answer())))));}catch(Exception ex){throw new RuntimeException(ex);}e.sendResponseHeaders(200,bytes.length);}
   e.getResponseBody().write(bytes);
  }finally{e.close();}});server.start();
  var uri=URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/");
  var controller=new ReplyGuardController(json,List.of(new ReplyGuardController.Target("test","slow",uri,"NVIDIA"),new ReplyGuardController.Target("test","alternate",uri,"Groq")),1000,2500);
  try{long start=System.nanoTime();var out=controller.review(input()).getBody();assertEquals("alternate",out.path("model").asText());assertEquals(2,count.get());assertTrue((System.nanoTime()-start)/1_000_000<2500);assertTrue(out.path("needed").asBoolean());}
  finally{controller.stopStreams();server.stop(0);}
 }
 @Test void rejectedConditionPatchAndItsFindingReachTheFallback()throws Exception{
  var helper=new ReplyPatchContractTest();var in=helper.input("그냥 열면 안되나? 아무것도 안 하네.");
  var bad=helper.answer();helper.edit(bad,"e1","아무것도 안 하네.","조건이 따로 있는데.").put("issue","조건 누락");
  var good=helper.answer();helper.edit(good,"e1"," 아무것도 안 하네.","").put("issue","조건 누락");
  var seen=new AtomicReference<JsonNode>();var count=new AtomicInteger();
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",e->{try{
   var request=json.readTree(e.getRequestBody());boolean first=count.incrementAndGet()==1;if(!first)seen.set(request);
   byte[] bytes=json.writeValueAsBytes(Map.of("choices",List.of(Map.of("finish_reason","stop","message",Map.of("content",json.writeValueAsString(first?bad:good))))));
   e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);
  }finally{e.close();}});server.start();
  var uri=URI.create("http://127.0.0.1:"+server.getAddress().getPort());
  var controller=new ReplyGuardController(json,List.of(new ReplyGuardController.Target("x","first",uri,"NVIDIA"),new ReplyGuardController.Target("x","next",uri,"Groq")),1000,3000);
  try{
   var result=controller.review(in).getBody();assertEquals("그냥 열면 안되나?",result.path("text").asText());
   assertEquals(2,count.get());assertEquals("first",seen.get().path("model").asText());var messages=seen.get().path("messages");
   assertEquals(bad,json.readTree(messages.get(messages.size()-2).path("content").asText()));
   assertTrue(messages.get(messages.size()-1).path("content").asText().contains("rejected DATA"));
  }finally{controller.stopStreams();server.stop(0);}
 }
 @Test void allInvalidAnswersRemainIncompleteNeverGreenChecked()throws Exception{
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",e->{try{byte[] bytes="{}".getBytes();e.sendResponseHeaders(503,bytes.length);e.getResponseBody().write(bytes);}finally{e.close();}});server.start();
  var uri=URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/");var controller=new ReplyGuardController(json,List.of(new ReplyGuardController.Target("x","a",uri,"Groq"),new ReplyGuardController.Target("x","b",uri,"Groq")),100,1000);
  try{var out=controller.review(input()).getBody();assertEquals("review_incomplete",out.path("status").asText());assertFalse(out.path("needed").asBoolean());assertEquals(input().path("draft").asText(),out.path("text").asText());}finally{controller.stopStreams();server.stop(0);}
 }
 @Test void displayDecoderNeverPublishesInternalIdsQuotesOrThoughts(){
  assertEquals("상대도 찬성해요.",ReplyDraftText.extract("{\"status\":\"suggestions_available\",\"reason\":\"상대도 찬성해요.\",\"edits\":[{\"sourceId\":\"secret\",\"quote\":\"source text\",\"replacement\":\"쉬는 시간"));
  assertEquals("한글",ReplyDraftText.extract("{\"reason\":\"\\uD55C글\\uD8"));
 }
 @Test void streamSubscriberDeliversTextBeforeCompletionAndHandlesFragmentedUtf8()throws Exception{
  var texts=new ArrayList<String>();var subscriber=new GeminiStreamSubscriber(texts::add,true);
  subscriber.onSubscribe(new Flow.Subscription(){public void request(long n){}public void cancel(){}});
  String first="data: "+json.writeValueAsString(Map.of("choices",List.of(Map.of("delta",Map.of("content","{\"reason\":\"한글")))))+"\n\n";
  for(byte b:first.getBytes(java.nio.charset.StandardCharsets.UTF_8))subscriber.onNext(List.of(java.nio.ByteBuffer.wrap(new byte[]{b})));
  assertFalse(texts.isEmpty());assertFalse(subscriber.getBody().toCompletableFuture().isDone());
  subscriber.onNext(List.of(java.nio.ByteBuffer.wrap(("data: {\"choices\":[{\"delta\":{\"content\":\"\\\"}\"},\"finish_reason\":\"stop\"}]}\n\ndata: [DONE]\n\n").getBytes())));subscriber.onComplete();
  assertEquals("{\"reason\":\"한글\"}",json.readTree(subscriber.getBody().toCompletableFuture().get()).at("/candidates/0/content/parts/0/text").asText());
 }
 @Test void httpStreamPublishesDraftBeforeFinalAndIncludesVersionEcho()throws Exception{
  var provider=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);var release=new CountDownLatch(1);var first=new CountDownLatch(1);
  provider.createContext("/",e->{try{
   var request=json.readTree(e.getRequestBody());assertTrue(request.path("stream").asBoolean());assertEquals(12,request.path("messages").size());
   e.getResponseHeaders().set("Content-Type","text/event-stream");e.sendResponseHeaders(200,0);
   String partial="{\"schemaVersion\":2,\"needed\":false,\"status\":\"no_issue\",\"reason\":\"원문과";
   var bytes=("data: "+json.writeValueAsString(Map.of("choices",List.of(Map.of("delta",Map.of("content",partial)))))+"\n\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);e.getResponseBody().write(bytes);e.getResponseBody().flush();first.countDown();
   release.await(3,TimeUnit.SECONDS);
   String rest=" 일치해요.\",\"edits\":[],\"findings\":[]}";
   bytes=("data: "+json.writeValueAsString(Map.of("choices",List.of(Map.of("delta",Map.of("content",rest),"finish_reason","stop"))))+"\n\ndata: [DONE]\n\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);e.getResponseBody().write(bytes);
  }catch(InterruptedException ex){Thread.currentThread().interrupt();}finally{e.close();}});provider.start();
  var controller=new ReplyGuardController(json,List.of(new ReplyGuardController.Target("test","nvidia/test",URI.create("http://127.0.0.1:"+provider.getAddress().getPort()+"/"),"NVIDIA")),4000,5000);
  try{
   var mvc=org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(controller).build();
   var in=(com.fasterxml.jackson.databind.node.ObjectNode)input();in.put("requestId","stream-request").put("draftVersion","version1").put("sourceVersion","source1");
   var request=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/v1/reader/reply-guard/stream").contentType("application/json").content(json.writeValueAsBytes(in))).andReturn();
   assertTrue(first.await(2,TimeUnit.SECONDS));
   long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
   while(!request.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8).contains("event:draft")&&System.nanoTime()<until)Thread.sleep(10);
   var early=request.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);assertTrue(early.contains("event:draft"));assertFalse(early.contains("event:result"));
   release.countDown();request.getAsyncResult(3000);
   var body=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch(request)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
   assertTrue(body.contains("event:result"));assertTrue(body.contains("stream-request"));assertTrue(body.contains("version1"));assertTrue(body.contains("source1"));assertFalse(body.contains("event:failure"));
  }finally{release.countDown();controller.stopStreams();provider.stop(0);}
 }

 @Test void activeStreamCanOutliveIdleTimeoutButNotTotalDeadline()throws Exception{
  for(long total:new long[]{3000,650}) {
   var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
   server.createContext("/",e->{try{
    e.getResponseHeaders().set("Content-Type","text/event-stream");e.sendResponseHeaders(200,0);
    var chunks=List.of("{\"schemaVersion\":2,", "\"needed\":false,", "\"status\":\"no_issue\",", "\"reason\":\"원문과", " 일치해요.\",", "\"edits\":[],\"findings\":[]}");
    for(int n=0;n<chunks.size();n++){
     var choice=new LinkedHashMap<String,Object>();choice.put("delta",Map.of("content",chunks.get(n)));
     if(n==chunks.size()-1)choice.put("finish_reason","stop");
     e.getResponseBody().write(("data: "+json.writeValueAsString(Map.of("choices",List.of(choice)))+"\n\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));e.getResponseBody().flush();
     if(n<chunks.size()-1)Thread.sleep(180);
    }
   }catch(InterruptedException ex){Thread.currentThread().interrupt();}catch(java.io.IOException ignored){}finally{e.close();}});server.start();
   var controller=new ReplyGuardController(json,List.of(new ReplyGuardController.Target("x","stream",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),"NVIDIA")),500,total);
   try{
    var mvc=org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(controller).build();
    var result=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/v1/reader/reply-guard/stream").contentType("application/json").content(json.writeValueAsBytes(input()))).andReturn();
    result.getAsyncResult(4000);
    var body=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch(result)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    assertTrue(body.contains(total==3000?"no_issue":"review_incomplete"),body);
    assertEquals(total!=3000,body.contains("providers_unavailable"),body);
   }finally{controller.stopStreams();server.stop(0);}
  }
 }

 @Test void repeatingStreamStopsEarlyAndRepairsAutomatically()throws Exception{
  var count=new AtomicInteger();var correction=new AtomicReference<String>();
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",e->{try{
   var request=json.readTree(e.getRequestBody());int attempt=count.incrementAndGet();
   e.getResponseHeaders().set("Content-Type","text/event-stream");e.sendResponseHeaders(200,0);
   String content=attempt==1?"{\"reason\":\""+"같은 설명을 반복하는 응답이므로 이 부분에서 중단해야 합니다. ".repeat(10):"{\"schemaVersion\":2,\"needed\":false,\"status\":\"no_issue\",\"reason\":\"원문을 왜곡하지 않았어요.\",\"edits\":[],\"findings\":[]}";
   if(attempt>1)correction.set(request.path("messages").path(0).path("content").asText());
   e.getResponseBody().write(("data: "+json.writeValueAsString(Map.of("choices",List.of(Map.of("delta",Map.of("content",content),"finish_reason","stop"))))+"\n\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }finally{e.close();}});server.start();
  var controller=new ReplyGuardController(json,List.of(new ReplyGuardController.Target("x","stream",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),"NVIDIA")),1000,3000);
  try{
   var mvc=org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(controller).build();
   var result=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/v1/reader/reply-guard/stream").contentType("application/json").content(json.writeValueAsBytes(input()))).andReturn();result.getAsyncResult(4000);
   var body=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch(result)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
   assertEquals(2,count.get());assertTrue(correction.get().contains("previous generation was cancelled"));assertTrue(body.contains("no_issue"));assertFalse(body.contains("같은 설명을 반복"));
  }finally{controller.stopStreams();server.stop(0);}
 }

 @Test void patchRepairExplainsTheActualContractError(){
  assertTrue(ReplyGuardController.patchRepairInstruction("reply_guard_patch_overlap").contains("same offset"));
  assertTrue(ReplyGuardController.patchRepairInstruction("reply_guard_patch_version").contains("integer 2"));
  assertTrue(ReplyGuardController.patchRepairInstruction("reply_guard_patch_demand_removed").contains("premise ONLY"));
 }

}
