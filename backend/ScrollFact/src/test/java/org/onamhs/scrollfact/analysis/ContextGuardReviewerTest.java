package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardReviewerTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org","제목"),List.of(new Passage("p1","#secret-selector","원문 내용")),List.of());
 @Test void oneBadReferenceTriggersTargetedRepairAndKeepsGoodCardWhenRepairFails()throws Exception{
  var fixture=new ContextGuardTest();var raw=(com.fasterxml.jackson.databind.node.ObjectNode)fixture.review("supported");
  var card=(com.fasterxml.jackson.databind.node.ObjectNode)raw.at("/decisions/0/card");
  card.set("anchor",json.createObjectNode().put("sourceId","$title").put("startPart",0).put("endPart",0));
  card.putArray("related").addObject().put("sourceId","p8").put("startPart",0).put("endPart",0);
  var bad=raw.at("/decisions/0").deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)bad.at("/card/related/0")).put("endPart",999);
  ((com.fasterxml.jackson.databind.node.ArrayNode)raw.path("decisions")).add(bad);
  var calls=new AtomicInteger();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  var observed=new ArrayList<String>();
  var draftUpdates=new java.util.concurrent.CopyOnWriteArrayList<String>();
  var liveInput=new EvaluationInput(fixture.input.document(),fixture.input.passages(),fixture.input.sources(),
      fixture.input.images(),fixture.input.progress(),fixture.input.context(),null,new OriginalUpdates(){
       @Override public void contextDraft(String stage,String text){draftUpdates.add(stage==null?"CLEARED":text);}
      });
  server.createContext("/generate",exchange->{
   assertEquals("alt=sse",exchange.getRequestURI().getQuery());
   int attempt=calls.incrementAndGet();var request=json.readTree(exchange.getRequestBody());var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
   if(attempt==2){assertEquals(Set.of("$title","p8"),new HashSet<>(json.convertValue(data.path("repairSourceIds"),List.class)));assertEquals(3,data.path("passages").size());assertEquals(1,data.path("referenceFailures").size());assertEquals(1,data.at("/previousReview/decisions").size());}
   byte[] bytes=attempt==1?json.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",json.writeValueAsString(raw)))))),"usageMetadata",Map.of("promptTokenCount",100,"candidatesTokenCount",20))):"{}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
   if(attempt==1)bytes=("data: "+new String(bytes,java.nio.charset.StandardCharsets.UTF_8)+"\n\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
   exchange.sendResponseHeaders(attempt==1?200:503,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
  });server.start();
  try{
   var caller=new GeminiCaller(new GeminiCallPolicy(1,2,10000,30000,1000,0,1000000,1));
   var reviewer=new ContextGuardReviewer("test","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,(s,n)->observed.add(s));
   var outcome=reviewer.review(liveInput,ContextGuard.unavailable(),caller.budget());
   assertEquals(2,calls.get());assertEquals("partial",outcome.report().status());assertEquals(1,outcome.report().cards().size());
   assertEquals(Set.of("$title","p8"),new HashSet<>(outcome.report().coverage().unreviewedSourceIds()));
   assertEquals(1,outcome.report().rejected());assertEquals(100,outcome.inputTokens());assertTrue(observed.contains("context-review-reference-failures"));
   assertTrue(draftUpdates.stream().anyMatch(text->text.contains(card.path("explanation").asText())));
   assertEquals("CLEARED",draftUpdates.get(draftUpdates.size()-1));
  }finally{server.stop(0);}
 }
 @Test void retriesUseExistingCallerAndRecordUsageWithoutTrustingCandidateOrObserver()throws Exception {
  var calls=new AtomicInteger();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/generate",exchange->{
   var payload=json.readTree(exchange.getRequestBody());var data=json.readTree(payload.at("/contents/0/parts/0/text").asText());
   assertEquals("$title",data.at("/passages/0/id").asText());assertEquals("원문 내용",data.at("/passages/1/text").asText());assertFalse(data.toString().contains("#secret-selector"));
   byte[] bytes=json.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text","{\"inspections\":[{\"sourceId\":\"$title\",\"status\":\"reviewed\",\"finding\":\"self_contained\",\"relatedSourceIds\":[],\"reason\":\"조건 없음\"},{\"sourceId\":\"p1\",\"status\":\"reviewed\",\"finding\":\"self_contained\",\"relatedSourceIds\":[],\"reason\":\"조건 없음\"}],\"decisions\":[]}"))))),"usageMetadata",Map.of("promptTokenCount",100,"candidatesTokenCount",20,"thoughtsTokenCount",5)));
   exchange.sendResponseHeaders(calls.incrementAndGet()==1?503:200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
  });server.start();
  try {
   var caller=new GeminiCaller(new GeminiCallPolicy(2,3,10000,30000,1000,0,1000000,1));
   var reviewer=new ContextGuardReviewer("test","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,(s,n)->{if(n.isObject())((com.fasterxml.jackson.databind.node.ObjectNode)n).removeAll();});
   var result=reviewer.review(input,new ContextGuard.Report("completed",List.of(),0),caller.budget());
   assertEquals(2,calls.get());assertEquals("completed",result.report().status());assertEquals(100,result.inputTokens());assertEquals(25,result.outputTokens());assertEquals(2,result.report().coverage().reviewedSourceIds().size());
  }finally{server.stop(0);}
 }
 @Test void exhaustedSharedBudgetDoesNotTurnFailureIntoAllClear() {
  var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));var budget=caller.budget();budget.calls=1;
  var reviewer=new ContextGuardReviewer("test","gemini-test",URI.create("http://127.0.0.1:1/never"),json,caller,(s,n)->{});
  var result=reviewer.review(input,new ContextGuard.Report("completed",List.of(),0),budget);
  assertEquals("partial",result.report().status());assertEquals(2,result.report().coverage().unreviewedSourceIds().size());assertTrue(result.report().cards().isEmpty());
 }
 @Test void sharedRepairRequestPreservesFullOriginalAndDoesNotMutateDraft()throws Exception {
  var reviewer=new ContextGuardReviewer("unused","gemini-test",URI.create("https://example.invalid"),json,null,(s,n)->{});
  var prior=json.readTree("{\"inspections\":[],\"decisions\":[]}");
  var original=reviewer.request(input,ContextGuard.unavailable());
  var payload=reviewer.repairRequest(original,prior,input);
  var data=json.readTree(payload.at("/contents/0/parts/0/text").asText());
  assertEquals(List.of("$title","p1"),json.convertValue(data.path("repairSourceIds"),List.class));
  assertEquals(2,data.path("passages").size());
  assertTrue(payload.at("/generationConfig/responseJsonSchema/properties/inspections/minItems").isMissingNode());
  assertTrue(payload.at("/generationConfig/responseJsonSchema/properties/inspections/maxItems").isMissingNode());
  assertFalse(json.readTree(original).at("/contents/0/parts/0/text").asText().contains("previousReview"));
  assertEquals(0,prior.path("inspections").size());
  var caseInput=json.valueToTree(input);
  ((com.fasterxml.jackson.databind.node.ObjectNode)caseInput).set("previousReview",prior);
  GroqResearchReplay.validateCaptured("context-repair-replay",caseInput,payload,input.passages(),json);
  assertThrows(Exception.class,()->GroqResearchReplay.validateOutput("context-repair-replay",prior,caseInput,input.passages(),json));
  var patch=json.createObjectNode();var rows=patch.putArray("inspections");patch.putArray("decisions");
  for(String id:List.of("$title","p1")) {
   var row=rows.addObject().put("sourceId",id).put("status","reviewed").put("finding","self_contained").put("reason","다른 원문에 적용 조건 없음");
   row.putArray("relatedSourceIds");
  }
  var restored=GroqResearchReplay.validateOutput("context-repair-replay",patch,caseInput,input.passages(),json);
  assertEquals("completed",restored.path("status").asText());
  assertEquals(0,restored.path("coverage").path("unreviewedSourceIds").size());
  assertEquals(0,prior.path("inspections").size());

 }
 @Test void missingInspectionTriggersRepairEvenWithoutAnyNeedsLinkRow()throws Exception {
  var calls=new AtomicInteger();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/generate",exchange->{
   int attempt=calls.incrementAndGet();var payload=json.readTree(exchange.getRequestBody());
   var data=json.readTree(payload.at("/contents/0/parts/0/text").asText());
   if(attempt==2) {
    assertEquals(List.of("p1"),json.convertValue(data.path("repairSourceIds"),List.class));
    assertTrue(payload.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties").has("replacesDecisionIndex"));
    assertTrue(data.path("missingLinks").isEmpty());
    assertEquals(2,data.path("passages").size()); // full original retained for applicability
   }
   String id=attempt==1?"$title":"p1";
   var review=Map.of("inspections",List.of(Map.of("sourceId",id,"status","reviewed","finding","self_contained","relatedSourceIds",List.of(),"reason","원문 전체와 비교했으며 별도 조건 없음")),"decisions",List.of());
   byte[] bytes=json.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",json.writeValueAsString(review))))))));
   exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
  });server.start();
  try {
   var caller=new GeminiCaller(new GeminiCallPolicy(2,3,10000,30000,1000,0,1000000,1));
   var reviewer=new ContextGuardReviewer("test","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,(s,n)->{});
   var result=reviewer.review(input,ContextGuard.unavailable(),caller.budget());
   assertEquals(2,calls.get());assertEquals("completed",result.report().status());
   assertEquals(List.of("$title","p1"),result.report().coverage().reviewedSourceIds());
   assertTrue(result.report().cards().isEmpty()); // no invented warning to fill the gap
  }finally{server.stop(0);}
 }
 @Test void largeRepairKeepsExactServerCoverageWithoutFixedProviderArraySize()throws Exception {
  var passages=new ArrayList<Passage>();
  for(int i=0;i<60;i++)passages.add(new Passage("p"+i,"p","Independent statement "+i+"."));
  var expanded=new EvaluationInput(new DocumentInfo("https://example.org",""),passages,List.of());
  var reviewer=new ContextGuardReviewer("unused","gemini-test",URI.create("https://example.invalid"),json,null,(a,b)->{});
  var original=json.readTree("{\"inspections\":[],\"decisions\":[]}");
  var request=reviewer.repairRequest(reviewer.request(expanded,ContextGuard.unavailable()),original,expanded);
  var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals(60,data.path("repairSourceIds").size());
  assertEquals(60,request.at("/generationConfig/responseJsonSchema/properties/inspections/items/properties/sourceId/enum").size());
  assertTrue(request.at("/generationConfig/responseJsonSchema/properties/inspections/minItems").isMissingNode());
  var targets=ContextGuard.repairTargets(original,expanded);
  var patch=json.createObjectNode();var rows=patch.putArray("inspections");patch.putArray("decisions");
  for(var p:passages)rows.addObject().put("sourceId",p.id()).put("status","reviewed").put("finding","self_contained").put("reason","독립된 설명").putArray("relatedSourceIds");
  assertEquals("completed",ContextGuard.reviewed(ContextGuard.checkedRepair(original,patch,targets,expanded),expanded).status());
  rows.remove(59);
  assertThrows(IllegalArgumentException.class,()->ContextGuard.checkedRepair(original,patch,targets,expanded));
  rows.add(rows.get(0).deepCopy());
  assertThrows(IllegalArgumentException.class,()->ContextGuard.checkedRepair(original,patch,targets,expanded));
 }

 @Test void taskLastOrderingPreservesInputSchemaAndAllRequiredLessons()throws Exception {
  var reviewer=new ContextGuardReviewer("unused","gemini-3.5-flash-lite",URI.create("https://example.invalid"),json,null,(stage,data)->{});
  var baseline=json.readTree(reviewer.request(input,ContextGuard.unavailable()));
  var reordered=json.readTree(reviewer.withTaskPromptLast().request(input,ContextGuard.unavailable()));
  assertEquals(json.readTree(baseline.at("/contents/0/parts/0/text").asText()),json.readTree(reordered.at("/contents/0/parts/0/text").asText()));
  assertEquals(baseline.path("generationConfig"),reordered.path("generationConfig"));
  String first=baseline.at("/systemInstruction/parts/0/text").asText(),last=reordered.at("/systemInstruction/parts/0/text").asText();
  assertTrue(first.startsWith("You review source-local Context Guard guidance."));
  assertTrue(last.indexOf(FailureLessons.MARKER)<last.indexOf("You review source-local Context Guard guidance."));
  assertDoesNotThrow(()->FailureLessons.verifyPayload(json.writeValueAsBytes(reordered)));
 }

}
