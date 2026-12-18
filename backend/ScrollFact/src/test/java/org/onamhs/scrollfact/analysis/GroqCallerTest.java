package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
class GroqCallerTest {
 @Test void sendsBearerAuthAndUsesGroqSseWithoutChangingSourceContract()throws Exception {
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  var wire=new java.util.concurrent.atomic.AtomicReference<JsonNode>();
  var auth=new java.util.concurrent.atomic.AtomicReference<String>();
  var path=new java.util.concurrent.atomic.AtomicReference<String>();
  var json=new ObjectMapper();
  server.createContext("/chat/completions",exchange->{
   auth.set(exchange.getRequestHeaders().getFirst("Authorization"));path.set(exchange.getRequestURI().toString());
   wire.set(json.readTree(exchange.getRequestBody()));
   String payload="data: {\"choices\":[{\"delta\":{\"content\":\"{\\\"ok\\\":true}\"},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":8,\"completion_tokens\":3}}\n\ndata: [DONE]\n\n";
   exchange.getResponseHeaders().set("x-ratelimit-limit-tokens","8000");exchange.getResponseHeaders().set("x-ratelimit-remaining-tokens","7989");
   exchange.getResponseHeaders().set("Content-Type","text/event-stream");exchange.sendResponseHeaders(200,0);
   exchange.getResponseBody().write(payload.getBytes());exchange.close();
  });server.start();
  try {
   var caller=new GeminiCaller(new GeminiCallPolicy(1,2,3000,5000,1000,0,1_000_000,2),true);
   var seen=new ArrayList<String>();
   var body=json.writeValueAsBytes(Map.of("contents",List.of(Map.of("role","user","parts",List.of(Map.of("text","Return JSON")))),"generationConfig",Map.of("responseMimeType","application/json","maxOutputTokens",1024)));
   var response=caller.call("openai/gpt-oss-120b","test-secret",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/chat/completions"),body,caller.budget(),p->{},seen::add);
   assertThat(caller.limits("openai/gpt-oss-120b").tpm()).isEqualTo(8000);
   assertThat(path.get()).isEqualTo("/chat/completions");assertThat(auth.get()).isEqualTo("Bearer test-secret");
   assertThat(wire.get().path("messages").size()).isEqualTo(1);assertThat(wire.get().path("stream").asBoolean()).isTrue();
   assertThat(response.at("/candidates/0/finishReason").asText()).isEqualTo("STOP");
   assertThat(seen).contains("{\"ok\":true}");assertThat(response.at("/usageMetadata/promptTokenCount").asInt()).isEqualTo(8);
  }finally{server.stop(0);}
 }
}
