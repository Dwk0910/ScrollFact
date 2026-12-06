package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextGuardTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org","전화 전면 금지"),List.of(new Passage("p1","p","사용을 제한합니다."),new Passage("p8","p","정규 수업에만 적용하며 긴급 연락은 허용합니다.")),List.of());
 JsonNode cards()throws Exception{return json.readTree("""
 [{"kind":"scope","heading":"수업 중 제한이에요","anchor":{"sourceId":"$title","quote":"전면 금지"},"related":[{"sourceId":"p8","quote":"정규 수업에만 적용하며 긴급 연락은 허용합니다."}],"explanation":"제목과 달리 본문은 시간을 제한해요.","boundary":"쉬는 시간까지 금지한다는 뜻은 아니에요."}]
 """);}
 @Test void sourceQuotesAreRestoredWithoutLosingDistantConditions()throws Exception {
  var r=ContextGuard.read(cards(),input);assertEquals("completed",r.status());assertEquals("p8",r.cards().get(0).related().get(0).sourceId());
 }
 @Test void unknownOrInventedQuotesNeverBecomeGuidance()throws Exception {
  var n=cards();((com.fasterxml.jackson.databind.node.ObjectNode)n.get(0).path("related").get(0)).put("quote","자율성은 중요하지 않다");
  var r=ContextGuard.read(n,input);assertEquals("partial",r.status());assertTrue(r.cards().isEmpty());assertEquals(1,r.rejected());
 }
 @Test void quietAndNotAnalyzedAreDifferent()throws Exception {
  assertEquals("completed",ContextGuard.read(json.readTree("[]"),input).status());
  assertEquals("not_analyzed",ContextGuard.read(null,input).status());
 }
 @Test void validGuidanceSurvivesAnotherInvalidCard()throws Exception {
  var n=(com.fasterxml.jackson.databind.node.ArrayNode)cards();var wrong=n.get(0).deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)wrong).put("kind","lie");n.add(wrong);
  var r=ContextGuard.read(n,input);assertEquals(1,r.cards().size());assertEquals("partial",r.status());
 }
 @Test void generationUsesSeparateContextContractWithoutAnotherCall()throws Exception {
  var reader=new GeminiNarrativeReader("test","gemini-3-test",java.net.URI.create("http://localhost/generateContent"),json,new GeminiCaller(new GeminiCallPolicy(1,1,30000,30000,1000,0,1000000,1)));
  var payload=json.readTree(reader.request(input));assertTrue(payload.at("/generationConfig/responseJsonSchema/properties/contextGuard").isObject());
  assertTrue(payload.at("/systemInstruction/parts/0/text").asText().contains("같은 대상·행동·시점"));
 }
}
