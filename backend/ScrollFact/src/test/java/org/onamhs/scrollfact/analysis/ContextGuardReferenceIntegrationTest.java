package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextGuardReferenceIntegrationTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org",""),List.of(
  new Passage("p1","#private-one","모든 회원이 신청할 수 있습니다."),new Passage("p2","#private-two","단, 예약이 필요합니다."),new Passage("p3","#private-three","행사는 토요일입니다.")),List.of());
 ObjectNode row(String id,String finding,String... links) {
  var r=json.createObjectNode().put("sourceId",id).put("status","reviewed").put("finding",finding).put("reason","원문 적용 관계를 확인했습니다.");r.set("relatedSourceIds",json.valueToTree(links));return r;
 }
 ObjectNode decision(String id,int index) {
  var d=json.createObjectNode();for(String key:List.of("verdict","target","time","scope","relation"))d.put(key,"supported");
  var card=d.putObject("card").put("kind","condition").put("heading","신청 조건").put("explanation","회원이라도 예약이 필요합니다.").put("boundary","행사 신청의 조건입니다.");
  card.putObject("anchor").put("sourceId",id).put("startPart",index).put("endPart",index);
  card.putArray("related").addObject().put("sourceId","p2").put("startPart",0).put("endPart",0);return d;
 }
 @Test void initialAndRepairUseReferencesAndKeepPriorCardsOnBadRepair()throws Exception {
  for(boolean badRepair:List.of(false,true)) {
   var calls=new AtomicInteger();var failures=new ArrayList<String>();
   var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
   server.createContext("/generate",exchange->{
    int call=calls.incrementAndGet();var wire=json.readTree(exchange.getRequestBody());var data=json.readTree(wire.at("/contents/0/parts/0/text").asText());
    assertEquals(3,data.path("passages").size());assertEquals(3,data.path("quoteParts").size());assertFalse(data.toString().contains("#private"));
    assertTrue(wire.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties/card/properties/anchor/properties/startPart").isObject());
    var answer=json.createObjectNode();var rows=answer.putArray("inspections");var decisions=answer.putArray("decisions");
    if(call==1){rows.add(row("p1","needs_link","p2"));rows.add(row("p2","self_contained"));decisions.add(decision("p1",0));}
    else {
     assertEquals(List.of("p3"),json.convertValue(data.path("repairSourceIds"),List.class));
     assertEquals(input.passages().get(0).text(),data.at("/previousReview/decisions/0/card/anchor/quote").asText());
     rows.add(row("p3","self_contained"));if(badRepair)decisions.add(decision("p3",99));
    }
    var envelope=Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",answer.toString()))))),"usageMetadata",Map.of("promptTokenCount",10,"candidatesTokenCount",20));
    byte[] bytes=json.writeValueAsBytes(envelope);exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
   });server.start();
   try {
    var caller=new GeminiCaller(new GeminiCallPolicy(2,3,10000,30000,1000,0,1000000,1));
    var reviewer=new ContextGuardReviewer("test","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,(s,n)->{if(s.equals("context-review-failure"))failures.add(n.path("code").asText());});
    var result=reviewer.review(input,ContextGuard.unavailable(),caller.budget());
    assertEquals(2,calls.get());assertEquals(1,result.report().cards().size());
    assertEquals(input.passages().get(0).text(),result.report().cards().get(0).anchor().quote());
    assertEquals(20,result.inputTokens());assertEquals(40,result.outputTokens());
    assertEquals(badRepair?"partial":"completed",result.report().status());
    assertEquals(badRepair?List.of("p3"):List.of(),result.report().coverage().unreviewedSourceIds());
    assertEquals(badRepair?List.of("CONTEXT_QUOTE_REFERENCE"):List.of(),failures);
   }finally{server.stop(0);}
  }
 }
}
