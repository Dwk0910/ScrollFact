package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;
class CompactOpinionProjectionTest {
 final ObjectMapper json=new ObjectMapper();
 com.fasterxml.jackson.databind.node.ObjectNode stored() {
  var node=(com.fasterxml.jackson.databind.node.ObjectNode)json.valueToTree(new OriginalRecoveryTest().previous());
  node.set("comments",json.valueToTree(List.of(new Passage("comment-1","#comment","토요일 운영에 찬성해요. 평일에는 일을 해요."))));
  node.set("perspectives",json.valueToTree(List.of(new Perspective("토요일 운영 환영",List.of(new Entry("comment-1","토요일 운영에 찬성해요. 평일에는 일을 해요.","평일에는 일하기 때문이에요."))))));
  node.put("opinionStatus","analyzed");return node;
 }
 @Test void existingCompactResultIsProjectedWithoutAnotherAiCallOrInventedQualifications()throws Exception {
  var node=stored();var repository=mock(AnalysisRepository.class);var entity=new AnalysisEntity();entity.id="job";entity.status="completed";entity.resultJson=node.toString();
  when(repository.findById("job")).thenReturn(Optional.of(entity));
  var active=mock(ActiveReader.class);var service=new AnalysisService(repository,mock(AnalysisEvaluator.class),mock(HtmlParser.class),mock(PublicSourceFetcher.class),mock(ResultAssembler.class),json,active);
  var result=service.result("job");assertEquals(1,result.path("commentInterpretations").size());
  assertEquals("comment-1",result.at("/commentInterpretations/0/blockId").asText());
  assertEquals("토요일 운영 환영",result.at("/commentInterpretations/0/position").asText());
  assertEquals("평일에는 일하기 때문이에요.",result.at("/commentInterpretations/0/reason").asText());
  assertEquals("",result.at("/commentInterpretations/0/target").asText());assertEquals("",result.at("/commentInterpretations/0/qualification").asText());
  assertEquals(node.toString(),entity.resultJson);verifyNoInteractions(active);
 }
 @Test void missingAssignmentAndInventedQuoteAreStillRejected()throws Exception {
  var missing=stored();((com.fasterxml.jackson.databind.node.ArrayNode)missing.path("comments")).add(json.valueToTree(new Passage("comment-2","#c2","일요일도 운영해주세요.")));
  assertThrows(Exception.class,()->json.treeToValue(missing,OriginalContentAnalysis.Result.class));
  var wrong=stored();((com.fasterxml.jackson.databind.node.ObjectNode)wrong.at("/perspectives/0/entries/0")).put("quote","원문에 없는 문장");
  assertThrows(Exception.class,()->json.treeToValue(wrong,OriginalContentAnalysis.Result.class));
 }
}
