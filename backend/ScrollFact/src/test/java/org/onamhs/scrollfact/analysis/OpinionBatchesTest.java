package org.onamhs.scrollfact.analysis;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;
class OpinionBatchesTest {
 EvaluationInput input(){
  var passages=new ArrayList<Passage>();passages.add(new Passage("p1","p","도서관은 주말 개방을 검토합니다."));
  for(int i=1;i<=45;i++)passages.add(new Passage("comment-"+i,"#c"+i,"주말 개방에 관한 의견 "+i));
  var context=new DocumentContext("",Map.of(),List.of(),List.of(),Map.of(),Map.of("comment-13","comment-1","comment-25","comment-13"));
  return new EvaluationInput(new DocumentInfo("https://example.test","도서관"),passages,List.of(),List.of(),p->{},context);
 }
 PerspectiveCompletion complete(EvaluationInput input){
  var entries=input.passages().stream().filter(p->p.id().startsWith("comment-")).map(p->new Entry(p.id(),p.text(),"주말 개방에 대한 의견")).toList();
  return new PerspectiveCompletion(List.of(new Perspective("개방 의견",entries)),"fixture",10,5);
 }
 @Test void keepsParentsAndBodyButCountsEachOf45CommentsOnlyOnce()throws Exception{
  var input=input();var batches=OpinionBatches.split(input);assertEquals(2,batches.size());
  assertTrue(batches.get(1).input().passages().stream().anyMatch(p->p.id().equals("comment-1")));
  assertEquals("comment-13",batches.get(1).input().context().commentParents().get("comment-25"));
  assertTrue(batches.stream().allMatch(b->b.owned().size()<=24&&b.input().passages().get(0).id().equals("p1")));
  var calls=new AtomicInteger();var result=OpinionBatches.analyze(input,i->{calls.incrementAndGet();return complete(i);});
  assertEquals(2,calls.get());assertEquals(45,result.perspectives().get(0).entries().size());
  assertEquals(45,result.commentInterpretations().size());assertEquals(20,result.inputTokens());assertEquals(10,result.outputTokens());
 }
 @Test void missingCommentCannotBeReportedAsCompleted()throws Exception{
  var result=OpinionBatches.analyze(input(),i->new PerspectiveCompletion(List.of(),"broken",0,0));assertTrue(result.perspectives().isEmpty());assertEquals("not_analyzed",OriginalContentAnalysis.opinionStatus(45,result.perspectives()));
 }
 @Test void fallbackOnlyRepeatsFailedBatch()throws Exception{
  var calls=new java.util.concurrent.ConcurrentHashMap<String,AtomicInteger>();
  var primary=new OriginalStageFallback.Candidate("primary",null,null,i->{var id=i.passages().stream().filter(p->p.id().startsWith("comment-")).map(Passage::id).reduce((a,b)->b).orElseThrow();calls.computeIfAbsent(id,k->new AtomicInteger()).incrementAndGet();if(id.equals("comment-24"))throw new IllegalStateException("provider unavailable");return complete(i);});
  var fallbackCalls=new AtomicInteger();var alternate=new OriginalStageFallback.Candidate("alternate",null,null,i->{fallbackCalls.incrementAndGet();return complete(i);});
  var result=new OriginalStageFallback(List.of(primary,alternate),1000,1000).opinions(input());
  assertEquals(1,fallbackCalls.get());assertEquals(2,calls.size());assertTrue(calls.values().stream().allMatch(n->n.get()==1));assertEquals(45,result.perspectives().get(0).entries().size());
 }
 @Test void failedBatchDoesNotDiscardOtherFinishedComments()throws Exception{
  var result=OpinionBatches.analyze(input(),i->{if(i.passages().stream().anyMatch(p->p.id().equals("comment-24")))throw new ApiFailure(503,"down","unavailable");return complete(i);});
  assertEquals(21,result.commentInterpretations().size());assertEquals("partial",OriginalContentAnalysis.opinionStatus(45,result.perspectives()));
  assertTrue(result.commentInterpretations().stream().noneMatch(c->c.blockId().equals("comment-24")));
 }
 @Test void deadlineKeepsFinishedBatchAndCancelsOnlyPendingWork()throws Exception{
  var emitted=new java.util.concurrent.atomic.AtomicReference<PerspectiveCompletion>();var original=input();
  var withUpdates=new EvaluationInput(original.document(),original.passages(),List.of(),List.of(),p->{},original.context(),null,new OriginalUpdates(){public void opinionsReady(PerspectiveCompletion c){emitted.set(c);}});
  var result=OpinionBatches.analyze(withUpdates,i->{if(i.passages().stream().anyMatch(p->p.id().equals("comment-12")))return complete(i);Thread.sleep(5000);return complete(i);},200);
  assertEquals(24,result.commentInterpretations().size());assertNotNull(emitted.get());assertEquals(24,emitted.get().commentInterpretations().size());
 }

 @Test void longCommentsSplitByBytesWithoutTruncatingAnyComment(){
  var original=input();var passages=new ArrayList<Passage>();passages.add(original.passages().get(0));
  for(int i=1;i<=5;i++)passages.add(new Passage("comment-"+i,"#c"+i,"가".repeat(1000)));
  var bounded=new EvaluationInput(original.document(),passages,List.of());var batches=OpinionBatches.split(bounded);
  assertEquals(5,batches.size());assertTrue(batches.stream().allMatch(b->b.owned().size()==1));
  assertEquals(passages.stream().skip(1).map(Passage::text).toList(),batches.stream().map(b->b.input().passages().get(1).text()).toList());
 }

}
