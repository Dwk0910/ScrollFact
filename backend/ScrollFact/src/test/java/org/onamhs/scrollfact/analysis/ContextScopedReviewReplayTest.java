package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.net.URI;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextScopedReviewReplayTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.test",""),List.of(new Passage("a","p","신청할 수 있습니다."),new Passage("b","p","회원만 신청할 수 있습니다.")),List.of());
 ObjectNode data(){var d=json.createObjectNode();d.putArray("reviewSourceIds").add("a");return d;}
 @Test void scopedReplayPreservesFullOriginalAndLessonsAndMarksOtherSourcesPending()throws Exception {
  var reviewer=new ContextGuardReviewer("offline","gemini-test",URI.create("https://example.invalid"),json,null,(s,n)->{});
  var request=ContextScopedReviewReplay.request(data(),input,json.readTree(reviewer.request(input,ContextGuard.unavailable())),json);
  var body=json.readTree(request.at("/contents/0/parts/0/text").asText());assertEquals(2,body.path("passages").size());
  assertEquals(json.readTree("[\"a\"]"),body.path("reviewSourceIds"));FailureLessons.verifyPayload(json.writeValueAsBytes(request));
  var output=ContextReviewBatches.empty(json);output.withArray("inspections").addObject().put("sourceId","a").put("status","reviewed").put("finding","self_contained").put("reason","통제 검사 결과").putArray("relatedSourceIds");
  var restored=ContextScopedReviewReplay.checked(data(),input,output,json);
  var report=ContextGuard.reviewed(restored,input);assertEquals("partial",report.status());assertEquals(List.of("b"),report.coverage().unreviewedSourceIds());
  output.withArray("inspections").addObject().put("sourceId","b");
  assertThrows(IllegalArgumentException.class,()->ContextScopedReviewReplay.checked(data(),input,output,json));
 }
 @Test void invalidSelectionsAndSavedReceiptsCannotPretendSourceOnlyReview()throws Exception {
  for(String ids:List.of("[]","[\"a\",\"a\"]","[\"foreign\"]","null","[1]")) {
   var d=data();d.set("reviewSourceIds",json.readTree(ids));assertThrows(IllegalArgumentException.class,()->ContextScopedReviewReplay.batch(d,input));
  }
  for(String field:List.of("previousReview","conditionInventory","reviewConditionIds")) {
   var d=data();d.putObject(field);assertThrows(IllegalArgumentException.class,()->ContextScopedReviewReplay.batch(d,input));
  }
 }
}
