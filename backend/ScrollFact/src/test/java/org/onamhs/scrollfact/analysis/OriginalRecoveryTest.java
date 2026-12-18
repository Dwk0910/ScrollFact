package org.onamhs.scrollfact.analysis;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class OriginalRecoveryTest {
 OriginalContentAnalysis.Result previous(){
  var passages=List.of(new Passage("p1","p","대상 안내"),new Passage("p2","p+p","대상 조건"));
  var guard=new ContextGuard.Report("partial",List.of(new ContextGuard.Card("c1","scope","대상 확인",new ContextGuard.Quote("p1","대상 안내"),List.of(new ContextGuard.Quote("p2","대상 조건")),"조건을 함께 확인해요.","")),0,new ContextGuard.Coverage("model_review",List.of("$title","p1"),List.of("p2")));
  return new OriginalContentAnalysis.Result("1.0","original","job","snapshot",new DocumentInfo("https://example.test","제목"),100,passages,List.of(),false,List.of(),List.of(),List.of(),List.of(),List.of(),"no_comments","not_requested",DocumentContext.empty(),List.of(),List.of(new OriginalContentAnalysis.StageUsage("overview","first",10,5)),10,5,guard,"이미 완료된 요약","selective",List.of(new OriginalContentAnalysis.Issue("context","incomplete","검토 중",null)));
 }
 @Test void onlyIncompleteContextRunsAndPreviousOverviewAndMarksArePreserved()throws Exception{
  var old=previous();var calls=new java.util.concurrent.atomic.AtomicInteger();
  var service=new OriginalContentAnalysis(input->{fail("sources repeated");return null;},input->{fail("body repeated");return null;},input->{fail("opinions repeated");return null;},input->{fail("overview repeated");return null;},false,input->{assertEquals(Set.of("p2"),input.reviewSourceIds());assertEquals(2,input.passages().size());calls.incrementAndGet();return new GroqContextReader.Completion(new ContextGuard.Report("completed",List.of(),0,new ContextGuard.Coverage("model_review",List.of("$title","p1","p2"),List.of())),"alternate",3,2);},1000);
  var pool=Executors.newFixedThreadPool(2);
  try{var result=service.recover(old,pool);assertEquals(1,calls.get());assertEquals(old.overview(),result.overview());assertEquals(old.contextGuard().cards(),result.contextGuard().cards());assertEquals("completed",result.contextGuard().status());assertTrue(result.issues().isEmpty());assertEquals(13,result.inputTokens());assertEquals(old.snapshotId(),result.snapshotId());}
  finally{pool.shutdownNow();}
 }
 @Test void rejectedHistoryDoesNotResetScopeOrBlockCompletedRecovery()throws Exception{
  var mapper=new com.fasterxml.jackson.databind.ObjectMapper();var tree=mapper.valueToTree(previous());
  ((com.fasterxml.jackson.databind.node.ObjectNode)tree.path("contextGuard")).put("rejected",3);
  var old=mapper.treeToValue(tree,OriginalContentAnalysis.Result.class);
  var service=new OriginalContentAnalysis(null,null,null,null,false,input->{
   assertEquals(Set.of("p2"),input.reviewSourceIds());
   // A targeted response does not repeat receipts for already successful passages.
   return new GroqContextReader.Completion(new ContextGuard.Report("partial",List.of(),0,new ContextGuard.Coverage("model_review",List.of("p2"),List.of("$title","p1"))),"test",1,1);
  },1000);
  var pool=Executors.newFixedThreadPool(2);
  try{var result=service.recover(old,pool);assertEquals("completed",result.contextGuard().status());assertEquals(0,result.contextGuard().rejected());assertTrue(result.contextGuard().coverage().unreviewedSourceIds().isEmpty());assertEquals(old.contextGuard().cards(),result.contextGuard().cards());}
  finally{pool.shutdownNow();}
 }
 @Test void recoveryTimeoutPreservesPartialResultInsteadOfErasingIt()throws Exception{
  var old=previous();var service=new OriginalContentAnalysis(null,null,null,null,false,input->{Thread.sleep(5000);return null;},50);var pool=Executors.newSingleThreadExecutor();
  try{var result=service.recover(old,pool);assertEquals(old.contextGuard(),result.contextGuard());assertEquals(old.overview(),result.overview());assertEquals("analysis_deadline",result.issues().get(0).code());}
  finally{pool.shutdownNow();}
 }
}
