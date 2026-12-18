package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
class NvidiaOriginalProtocolTest {
 @Test void originalFallbackUsesNvidiaWireShapeAndKeepsSchemaAndStreaming()throws Exception {
  var json=new ObjectMapper();var received=new AtomicReference<JsonNode>();var auth=new AtomicReference<String>();
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/chat",exchange->{
   received.set(json.readTree(exchange.getRequestBody()));auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
   byte[] body=("data: {\"choices\":[{\"delta\":{\"content\":\"{\\\"text\\\":\\\"요약\\\"}\"},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":2,\"completion_tokens\":3}}\n\ndata: [DONE]\n\n").getBytes(StandardCharsets.UTF_8);
   exchange.getResponseHeaders().set("Content-Type","text/event-stream");exchange.sendResponseHeaders(200,body.length);exchange.getResponseBody().write(body);exchange.close();
  });server.start();
  try {
   var caller=new GeminiCaller(new GeminiCallPolicy(1,1,2000,3000,20,0,100000,1),true,"NVIDIA");
   var payload=json.writeValueAsBytes(Map.of("systemInstruction",Map.of("parts",List.of(Map.of("text","Use only the original source."))),"contents",List.of(Map.of("role","user","parts",List.of(Map.of("text","unchanged source")))),"generationConfig",Map.of("responseMimeType","application/json","responseJsonSchema",Map.of("type","object"),"maxOutputTokens",1024)));
   var drafts=new ArrayList<String>();var result=caller.call("nvidia/test","test-key",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/chat"),payload,caller.budget(),p->{},drafts::add);
   assertEquals("Bearer test-key",auth.get());assertFalse(received.get().has("max_completion_tokens"));assertEquals(1024,received.get().path("max_tokens").asInt());
   assertFalse(received.get().at("/chat_template_kwargs/enable_thinking").asBoolean(true));assertTrue(received.get().path("stream").asBoolean());
   assertTrue(received.get().at("/messages/0/content").asText().contains("schema exactly"));assertEquals("STOP",result.at("/candidates/0/finishReason").asText());assertTrue(drafts.contains("{\"text\":\"요약\"}"));
  }finally{server.stop(0);}
 }
}
