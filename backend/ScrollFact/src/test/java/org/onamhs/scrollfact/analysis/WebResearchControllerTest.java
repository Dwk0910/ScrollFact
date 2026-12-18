package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WebResearchControllerTest {
 final ObjectMapper mapper=new ObjectMapper();
 JsonNode source()throws Exception{return mapper.readTree("""
 {"kind":"original","passages":[{"id":"p1","text":"도서관은 12월 7일에 엽니다. 좋은 소식입니다."}],"sourceBlocks":[{"id":"p1","checks":[{"quote":"도서관은 12월 7일에 엽니다.","status":"needs_verification"},{"quote":"좋은 소식입니다.","status":"opinion"}]}]}
 """);}
 @Test void acceptsOnlyExactUncheckedClaimInOriginalPassage()throws Exception{
  var original=source();assertEquals("도서관은 12월 7일에 엽니다.",WebResearchController.claim(original,new WebResearchController.Request("p1","도서관은 12월 7일에 엽니다.")));
  for(var request:java.util.List.of(new WebResearchController.Request("p2","도서관은 12월 7일에 엽니다."),new WebResearchController.Request("p1","도서관은 12월 8일에 엽니다."),new WebResearchController.Request("p1","좋은 소식입니다."),new WebResearchController.Request("p1","도서관은")))assertThrows(ApiFailure.class,()->WebResearchController.claim(original,request));
  assertThrows(ApiFailure.class,()->WebResearchController.claim(original,null));
 }
 @Test void acceptsLinkedContextExcerptButNotOtherText()throws Exception{
  var original=(com.fasterxml.jackson.databind.node.ObjectNode)source();
  original.set("contextGuard",mapper.readTree("""
   {"cards":[{"anchor":{"sourceId":"p1","quote":"12월 7일"},"related":[]}]}
   """));
  assertEquals("12월 7일",WebResearchController.claim(original,new WebResearchController.Request("p1","12월 7일")));
  assertThrows(ApiFailure.class,()->WebResearchController.claim(original,new WebResearchController.Request("p2","12월 7일")));
  assertThrows(ApiFailure.class,()->WebResearchController.claim(original,new WebResearchController.Request("p1","도서관은")));
 }
 @Test void workerShipsWithRepository(){assertTrue(java.nio.file.Files.isRegularFile(WebResearchController.workerPath()));}
}
