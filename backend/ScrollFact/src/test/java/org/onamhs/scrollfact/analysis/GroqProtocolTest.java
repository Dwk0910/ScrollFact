package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import java.nio.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
class GroqProtocolTest {
 final ObjectMapper json=new ObjectMapper();
 @Test void streamingCarriesCompleteSchemaAndLessonsWithoutUnsupportedStrictMode()throws Exception {
  var input=json.valueToTree(Map.of("systemInstruction",Map.of("parts",List.of(Map.of("text",FailureLessons.appendTo("source checks")))),"contents",List.of(Map.of("role","user","parts",List.of(Map.of("text","source")))),"generationConfig",Map.of("responseMimeType","application/json","responseJsonSchema",Map.of("type","object"),"maxOutputTokens",2048)));
  var request=GroqProtocol.request(input,"openai/gpt-oss-120b",true,json);
  assertThat(request.path("stream").asBoolean()).isTrue();
  assertThat(request.at("/response_format/type").asText()).isEqualTo("json_object");
  GroqLessons.verify(request.at("/messages/0/content").asText(),input.at("/generationConfig/responseJsonSchema"));
  assertThat(request.at("/messages/0/content").asText()).doesNotContain(FailureLessons.MARKER);
  assertThat(request.at("/messages/0/content").asText()).contains("schema exactly","\"type\":\"object\"");
 }
 @Test void preservesToolIdsAndResultsAcrossRounds()throws Exception {
  var input=json.readTree("""
   {"contents":[{"role":"model","parts":[{"functionCall":{"id":"abc","name":"web_read","args":{"url":"https://example.com"}}}]},{"role":"user","parts":[{"functionResponse":{"name":"web_read","response":{"text":"evidence"}}}]}],"tools":[{"functionDeclarations":[{"name":"web_read","parameters":{"type":"object"}}]}],"toolConfig":{"functionCallingConfig":{"mode":"ANY","allowedFunctionNames":["web_read"]}}}
   """);
  var request=GroqProtocol.request(input,"openai/gpt-oss-120b",false,json);
  assertThat(request.at("/messages/1/tool_call_id").asText()).isEqualTo("abc");
  assertThat(request.at("/tool_choice/function/name").asText()).isEqualTo("web_read");
  var response=GroqProtocol.response(json.readTree("""
   {"choices":[{"finish_reason":"tool_calls","message":{"tool_calls":[{"id":"xyz","function":{"name":"web_read","arguments":"{\"url\":\"https://example.com\"}"}}]}}],"usage":{"prompt_tokens":4,"completion_tokens":8}}
   """.replace("\"{\"url\":\"https://example.com\"}\"","\"{\\\"url\\\":\\\"https://example.com\\\"}\"")),json);
  assertThat(response.at("/candidates/0/content/parts/0/functionCall/id").asText()).isEqualTo("xyz");
  assertThat(response.at("/usageMetadata/candidatesTokenCount").asInt()).isEqualTo(8);
 }
 @Test void streamPublishesKoreanIncrementallyAndExcludesReasoning()throws Exception {
  var seen=new ArrayList<String>();var decoder=new GeminiStreamSubscriber(seen::add,true);
  decoder.onSubscribe(new Flow.Subscription(){public void request(long n){}public void cancel(){}});
  String events="data: {\"choices\":[{\"delta\":{\"content\":\"안녕\",\"reasoning\":\"PRIVATE\"}}]}\n\ndata: {\"choices\":[{\"delta\":{\"content\":\"하세요\"},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":2,\"completion_tokens\":3}}\n\ndata: [DONE]\n\n";
  for(byte b:events.getBytes(java.nio.charset.StandardCharsets.UTF_8))decoder.onNext(List.of(ByteBuffer.wrap(new byte[]{b})));
  decoder.onComplete();String result=new String(decoder.getBody().toCompletableFuture().get());
  assertThat(seen).containsExactly("안녕","안녕하세요");assertThat(result).doesNotContain("PRIVATE").contains("STOP");
 }
}
