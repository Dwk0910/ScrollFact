package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;import java.util.*;import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;
class GeminiTemporalContractTest {
 private final ObjectMapper mapper=new ObjectMapper();
 private EvaluationInput input(String text){return new EvaluationInput(new DocumentInfo("https://example.com/","test"),List.of(new Passage("p1","p",text)),List.of());}
 private Output output(String text){return new Output(List.of(new Block("p1","body","제목",text,List.of())),List.of());}
 @Test void detectsAddedRemovedAndChangedTimeButAllowsSpacingAndMarkdown(){
  assertThat(GeminiTemporalContract.mismatches(output("이달 말까지 끝나요."),input("이달까지 완성한다."))).hasSize(1);
  assertThat(GeminiTemporalContract.mismatches(output("완성해요."),input("내년부터 시작한다."))).hasSize(1);
  assertThat(GeminiTemporalContract.mismatches(output("오늘 끝나요."),input("완성한다."))).hasSize(1);
  assertThat(GeminiTemporalContract.mismatches(output("**다음 달** 11일부터 13일까지예요."),input("다음달 11일부터 13일까지 진행한다."))).isEmpty();
  assertThat(GeminiTemporalContract.mismatches(output("내년부터 시작해요."),input("내년부터 시작한다."))).isEmpty();
 }
 private byte[] envelope(String summary)throws Exception{
  var root=mapper.valueToTree(output(summary));
  return mapper.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",mapper.writeValueAsString(root)))))),"usageMetadata",Map.of("promptTokenCount",10,"candidatesTokenCount",20)));
 }
 @Test void acceptsEquivalentNumericRangesWithoutIgnoringChangedEndpoints(){
  assertThat(GeminiTemporalContract.mismatches(output("20일부터 23일까지예요."),input("20일∼23일 진행한다."))).isEmpty();
  assertThat(GeminiTemporalContract.mismatches(output("20일부터 23일까지예요."),input("20~23일 진행한다."))).isEmpty();
  assertThat(GeminiTemporalContract.mismatches(output("20일부터 24일까지예요."),input("20일∼23일 진행한다."))).hasSize(1);
  assertThat(GeminiTemporalContract.mismatches(output("이달부터 시작해요."),input("이달까지 완성한다."))).hasSize(1);
 }
 @Test void regeneratesOnceAndCountsBothPaidResponses()throws Exception{run(false);}
 @Test void koreanLiteralCheckDoesNotTreatTranslatedEnglishDatesAsInventedDates()throws Exception {
  var source=input("Observed on September 24, 2026. Wait 24 hours before reporting.");
  var translated="2026년 9월 24일에 관찰했어요. 신고하기 전에 24시간 기다리세요.";
  assertThat(GeminiTemporalContract.mismatches(output(translated),source)).isEmpty();
  // A narrow Korean literal check does not certify a foreign-language translation's accuracy.
  var count=new AtomicInteger();var bytes=envelope(translated);
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",e->{e.getRequestBody().readAllBytes();count.incrementAndGet();e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);e.close();});server.start();
  try {
   new GeminiReader("fake","test-model",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),mapper).analyze(source);
   assertThat(count.get()).isEqualTo(1);
  }finally{server.stop(0);}
 }
 @Test void neverSilentlyAcceptsSecondIncorrectResponse()throws Exception{run(true);}
 @Test void targetedRepairPreservesOtherBlocksAndRequestsOnlyFailedIds()throws Exception{
  var input=new EvaluationInput(new DocumentInfo("https://example.com","test"),List.of(new Passage("p1","p","이달까지 완성한다."),new Passage("p2","p","내년부터 시행한다.")),List.of());
  var first=mapper.valueToTree(new Output(List.of(new Block("p1","body","첫 문단","이달 말까지 완성해요.",List.of()),new Block("p2","body","유지할 문단","내년부터 시행해요.",List.of())),List.of()));
  var firstBytes=mapper.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",mapper.writeValueAsString(first))))))));
  var good=envelope("이달까지 완성해요.");var count=new AtomicInteger();var req=new AtomicReference<JsonNode>();
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",e->{req.set(mapper.readTree(e.getRequestBody()));var bytes=count.incrementAndGet()==1?firstBytes:good;e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);e.close();});server.start();
  try{
   var result=new GeminiReader("fake","test-model",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),mapper).analyze(input);
   assertThat(count.get()).isEqualTo(2);assertThat(result.output().blocks()).hasSize(2);
   assertThat(result.output().blocks().get(1).summary()).isEqualTo("내년부터 시행해요.");
   assertThat(result.output().blocks().get(1).title()).isEqualTo("유지할 문단");
   assertThat(req.get().at("/generationConfig/responseJsonSchema/properties/blocks/items/properties/id/enum").toString()).isEqualTo("[\"p1\"]");
  }finally{server.stop(0);}
 }
 @Test void targetedTimeRepairKeepsPreviouslyAssignedComments()throws Exception {
  var source=new EvaluationInput(new DocumentInfo("https://example.org/thread","안내"),List.of(new Passage("p1","p","이달까지 완성한다."),new Passage("comment-1","c","왜 바꾸나요?")),List.of());
  var first=(com.fasterxml.jackson.databind.node.ObjectNode)mapper.valueToTree(output("이달 말까지 완성해요."));
  ((com.fasterxml.jackson.databind.node.ArrayNode)first.path("blocks")).addObject().put("id","comment-1").put("kind","opinion").put("title","이유 질문").put("summary","변경 이유를 묻고 있어요.").putArray("checks");
  first.remove("perspectives");
  first.putArray("perspectiveGroups").addObject().put("groupId","question").put("label","변경 이유 질문");
  first.putObject("commentAssignments").putObject("comment-1").put("groupId","question").put("quoteRef","all").put("reasonKind","not_stated").put("reason","이유가 명시되지 않았습니다.");
  var firstBytes=mapper.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",mapper.writeValueAsString(first))))))));
  var repaired=envelope("이달까지 완성해요.");var count=new AtomicInteger();var requests=new ArrayList<JsonNode>();
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",e->{requests.add(mapper.readTree(e.getRequestBody()));var bytes=count.incrementAndGet()==1?firstBytes:repaired;e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);e.close();});server.start();
  try {
   var result=new GeminiReader("fake","test-model",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),mapper).analyze(source);
   assertThat(count.get()).isEqualTo(2);
   assertThat(result.output().perspectives().get(0).entries().get(0).quote()).isEqualTo("왜 바꾸나요?");
   assertThat(result.output().blocks().get(1).summary()).isEqualTo("변경 이유를 묻고 있어요.");
   assertThat(requests.get(0).at("/generationConfig/responseJsonSchema/properties").has("commentAssignments")).isTrue();
   assertThat(requests.get(1).at("/generationConfig/responseJsonSchema/properties").has("commentAssignments")).isFalse();
   assertThat(requests.get(1).at("/generationConfig/responseJsonSchema/properties/perspectives/maxItems").asInt()).isZero();
  } finally {server.stop(0);}
 }
 private void run(boolean twiceBad)throws Exception{
  var count=new AtomicInteger();var correction=new AtomicReference<String>();
  var bad=envelope("이달 말까지 완성해요.");var good=envelope("이달까지 완성해요.");
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",e->{correction.set(new String(e.getRequestBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));byte[] b=(count.incrementAndGet()==1||twiceBad)?bad:good;e.sendResponseHeaders(200,b.length);e.getResponseBody().write(b);e.close();});server.start();
  try{
   var reader=new GeminiReader("fake","test-model",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),mapper);
   if(twiceBad)assertThatThrownBy(()->reader.analyze(input("이달까지 완성한다.")))
       .isInstanceOfSatisfying(ReaderValidationFailure.class,f->{
        assertThat(f.code).isEqualTo("reader_temporal_mismatch");
        assertThat(f.reason).isEqualTo("TEMPORAL_LITERAL_MISMATCH");
        assertThat(f.location).isEqualTo("/blocks/0/summary");
        assertThat(f.errorId).isNotBlank();
       }).hasMessageContaining("시간 표현").hasMessageNotContaining("이달");
   else{var result=reader.analyze(input("이달까지 완성한다."));assertThat(result.inputTokens()).isEqualTo(20);assertThat(result.outputTokens()).isEqualTo(40);assertThat(result.output().blocks().get(0).summary()).isEqualTo("이달까지 완성해요.");}
   assertThat(count.get()).isEqualTo(2);assertThat(correction.get()).contains("requiredTemporalLiterals");
  }finally{server.stop(0);}
 }
}
