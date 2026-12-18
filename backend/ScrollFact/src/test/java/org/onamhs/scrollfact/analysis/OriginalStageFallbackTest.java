package org.onamhs.scrollfact.analysis;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class OriginalStageFallbackTest {
    EvaluationInput input(){var old=new OriginalRecoveryTest().previous();return new EvaluationInput(old.document(),old.passages(),List.of());}
    OriginalStageFallback.Candidate candidate(String name,DocumentOverview.Reader overview,GroqContextReader.Reader context){
        return new OriginalStageFallback.Candidate(name,overview,context,i->new ReaderModels.PerspectiveCompletion(List.of(),name,1,2));
    }
    @Test void nvidiaOpinionsGetTheSameBoundedBudgetAsContext() {
        var fallback=new OriginalStageFallback(List.of(candidate("test",null,null)));
        assertEquals(18000,fallback.attemptBudget("opinions","integrate.api.nvidia.com/model"));
        assertEquals(18000,fallback.attemptBudget("context","integrate.api.nvidia.com/model"));
        assertEquals(4000,fallback.attemptBudget("overview","integrate.api.nvidia.com/model"));
        assertEquals(8000,fallback.attemptBudget("opinions","api.groq.com/model"));
        assertEquals(12000,fallback.attemptBudget("opinion_groups","integrate.api.nvidia.com/model"));
    }
    @Test void opinionFailureAutomaticallyCallsTheNextProvider()throws Exception {
        var calls=new ArrayList<String>();
        var fallback=new OriginalStageFallback(List.of(
            new OriginalStageFallback.Candidate("limited",null,null,i->{calls.add("limited");throw new ApiFailure(429,"capacity","too large");}),
            new OriginalStageFallback.Candidate("alternate",null,null,i->{calls.add("alternate");return new ReaderModels.PerspectiveCompletion(List.of(),"alternate",1,2);})
        ),500,500);
        assertEquals("alternate",fallback.opinions(input()).model());assertEquals(List.of("limited","alternate"),calls);
    }
    @Test void evenOneCompletedGroupReceivesAnOverviewAndKeepsItsOriginalEntries()throws Exception{
        var entry=new ReaderModels.Entry("comment-1","댓글 원문","운영 효과에 의문을 제기해요.");
        var before=new ReaderModels.PerspectiveCompletion(List.of(new ReaderModels.Perspective("효과에 의문",List.of(entry))),"model",1,1);
        var grouped=new AtomicInteger();var checkpoints=new ArrayList<ReaderModels.PerspectiveCompletion>();
        var original=input();var input=new EvaluationInput(original.document(),original.passages(),List.of(),List.of(),p->{},original.context(),null,new OriginalUpdates(){public void opinionsReady(ReaderModels.PerspectiveCompletion result){checkpoints.add(result);}});
        var fallback=new OriginalStageFallback(List.of(new OriginalStageFallback.Candidate("model",null,null,i->before,(i,r)->{
            grouped.incrementAndGet();assertEquals(before,r);
            return new ReaderModels.PerspectiveCompletion(List.of(new ReaderModels.Perspective("효과에 의문",r.perspectives().get(0).entries(),"skeptical","운영 확대")),"model",2,2);
        })),500,500);
        var result=fallback.opinions(input);assertEquals(1,grouped.get());assertEquals(List.of(before),checkpoints);
        assertEquals("skeptical",result.perspectives().get(0).stance());assertEquals(List.of(entry),result.perspectives().get(0).entries());
    }
    @Test void continuationClassifiesOnlyMissingCommentsThenRegroupsWithoutLosingFinishedEntries()throws Exception {
        var old=new ReaderModels.Entry("comment-1","첫 댓글","기존 해석");
        var previous=new ReaderModels.PerspectiveCompletion(List.of(new ReaderModels.Perspective("기존 관점",List.of(old))),"saved",0,0);
        var input=new EvaluationInput(input().document(),List.of(new Passage("p1","p","기사"),new Passage("comment-1","c1","첫 댓글"),new Passage("comment-2","c2","새 댓글")),List.of(),List.of(),p->{},DocumentContext.empty(),null,null,null,previous);
        var fallback=new OriginalStageFallback(List.of(new OriginalStageFallback.Candidate("provider",null,null,i->{
            assertEquals(List.of("p1","comment-2"),i.passages().stream().map(Passage::id).toList());
            return new ReaderModels.PerspectiveCompletion(List.of(new ReaderModels.Perspective("새 관점",List.of(new ReaderModels.Entry("comment-2","새 댓글","새 해석")))),"provider",2,3);
        },(i,result)->{assertEquals(2,result.perspectives().size());return result;})),500,500);
        var result=fallback.opinions(input);assertEquals(old,result.perspectives().get(0).entries().get(0));assertEquals(2,result.perspectives().size());
    }
    @Test void allLocallyBusyCandidatesAreRevisitedWithoutRepeatingFinishedProviderCalls()throws Exception{
        var attempts=new AtomicInteger();long available=System.currentTimeMillis()+350;
        var fallback=new OriginalStageFallback(List.of(candidate("busy",i->{attempts.incrementAndGet();if(System.currentTimeMillis()<available)i.progress().accept(new AiProgress("rate_wait",0,3,available));return new DocumentOverview.Completion("복구","busy",1,1);},null)),1000,1000);
        assertEquals("복구",fallback.overview(input()).text());assertEquals(2,attempts.get());
    }
    @Test void realQuotaWaitBeyondBudgetDoesNotLoop()throws Exception{
        var attempts=new AtomicInteger();var fallback=new OriginalStageFallback(List.of(candidate("quota",i->{attempts.incrementAndGet();i.progress().accept(new AiProgress("rate_wait",0,3,System.currentTimeMillis()+60000));return null;},null)),200,200);
        assertThrows(ApiFailure.class,()->fallback.overview(input()));assertEquals(1,attempts.get());
    }
    @Test void errorsFallThroughDifferentCandidatesWithoutRepeatingSuccess()throws Exception {
        var calls=new ArrayList<String>();
        var readers=List.of(candidate("limited",i->{calls.add("limited");throw new ApiFailure(429,"quota","limit",429);},null),
            candidate("broken",i->{calls.add("broken");throw new com.fasterxml.jackson.core.JsonParseException(null,"invalid");},null),
            candidate("ready",i->{calls.add("ready");return new DocumentOverview.Completion("요약", "ready",2,3);},null));
        var fallback=new OriginalStageFallback(readers,500,500);
        assertEquals("요약",fallback.overview(input()).text());assertEquals(List.of("limited","broken","ready"),calls);
    }
    @Test void rateAndRetryWaitSwitchImmediatelyBeforeSleeping()throws Exception {
        for(String stage:List.of("rate_wait","retry_wait")){
            var waited=new AtomicBoolean();var next=new AtomicInteger();
            var fallback=new OriginalStageFallback(List.of(candidate("waiting",i->{
                i.progress().accept(new AiProgress(stage,1,3,60000));
                waited.set(true);Thread.sleep(60000);return null;
            },null),candidate("alternate",i->{next.incrementAndGet();return new DocumentOverview.Completion("바로 전환","alternate",1,1);},null)),5000,5000);
            long start=System.nanoTime();assertEquals("바로 전환",fallback.overview(input()).text());
            assertFalse(waited.get());assertEquals(1,next.get());assertTrue((System.nanoTime()-start)/1_000_000<1500);
        }
    }
    @Test void partialCardsAndCoverageSurviveFallbackAndTokensAreAccumulated()throws Exception {
        var old=new OriginalRecoveryTest().previous();var calls=new AtomicInteger();var previews=new ArrayList<ContextGuard.Report>();
        var input=new EvaluationInput(old.document(),old.passages(),List.of(),List.of(),p->{},old.context(),null,new OriginalUpdates(){public void contextReady(ContextGuard.Report r){previews.add(r);}});
        var fallback=new OriginalStageFallback(List.of(candidate("first",null,i->new GroqContextReader.Completion(old.contextGuard(),"first",3,2)),
            candidate("next",null,i->{calls.incrementAndGet();assertEquals(old.passages(),i.passages());return new GroqContextReader.Completion(new ContextGuard.Report("completed",List.of(),0,new ContextGuard.Coverage("model_review",List.of("$title","p1","p2"),List.of())),"next",4,5);}),
            candidate("unused",null,i->{fail("completed stage repeated");return null;})),500,500);
        var result=fallback.context(input);assertEquals(1,calls.get());assertEquals("completed",result.report().status());
        assertEquals(old.contextGuard().cards(),result.report().cards());assertEquals(7,result.inputTokens());assertEquals(7,result.outputTokens());
        assertEquals(2,previews.size());assertNull(result.issue());assertEquals("first + next",result.model());
    }
    @Test void allCandidatesUnavailablePreservesPartialCardsAndHonestStatus()throws Exception {
        var old=new OriginalRecoveryTest().previous();
        var fallback=new OriginalStageFallback(List.of(candidate("partial",null,i->new GroqContextReader.Completion(old.contextGuard(),"partial",1,2)),
            candidate("down",null,i->{throw new ApiFailure(503,"down","unavailable");})),500,500);
        var result=fallback.context(input());assertEquals(old.contextGuard(),result.report());assertNotNull(result.issue());assertEquals("partial",result.report().status());
    }
    @Test void timeoutSwitchesAndLateProviderTextCannotOverwriteNewAttempt()throws Exception {
        var drafts=Collections.synchronizedList(new ArrayList<String>());var lateDone=new CountDownLatch(1);
        var original=input();var input=new EvaluationInput(original.document(),original.passages(),List.of(),List.of(),p->{},original.context(),drafts::add);
        var fallback=new OriginalStageFallback(List.of(candidate("slow",i->{
            try{Thread.sleep(1000);}catch(InterruptedException ignored){}
            // Misbehaving provider ignores cancellation; its callbacks still cannot escape.
            Thread.sleep(80);i.draft().accept("old");lateDone.countDown();return new DocumentOverview.Completion("old","slow",1,1);
        },null),candidate("fast",i->{i.draft().accept("new");return new DocumentOverview.Completion("new","fast",1,1);},null)),30,30);
        assertEquals("new",fallback.overview(input).text());assertTrue(lateDone.await(1,TimeUnit.SECONDS));assertFalse(drafts.contains("old"));assertTrue(drafts.contains("new"));
    }
    @Test void callerCancellationNeverStartsAnotherProvider()throws Exception {
        var started=new CountDownLatch(1);var cancelled=new CountDownLatch(1);var next=new AtomicInteger();
        var fallback=new OriginalStageFallback(List.of(candidate("first",i->{started.countDown();try{Thread.sleep(5000);}catch(InterruptedException e){cancelled.countDown();throw e;}return null;},null),
            candidate("next",i->{next.incrementAndGet();return null;},null)),3000,3000);
        var pool=Executors.newSingleThreadExecutor();
        try{var task=pool.submit(()->fallback.overview(input()));assertTrue(started.await(1,TimeUnit.SECONDS));task.cancel(true);assertTrue(cancelled.await(1,TimeUnit.SECONDS));assertEquals(0,next.get());}
        finally{pool.shutdownNow();}
    }
    @Test void remainingJobBudgetCancelsSlowStageAndPreservesCompletedOverview()throws Exception {
        var cancelled=new CountDownLatch(1);
        var coordinator=new OriginalContentAnalysis(null,null,null,
            i->new DocumentOverview.Completion("완료된 요약","fast",1,1),false,
            i->{try{Thread.sleep(5000);}catch(InterruptedException e){cancelled.countDown();throw e;}return null;},5000);
        var pool=Executors.newFixedThreadPool(3);
        try{
            long start=System.nanoTime();var out=coordinator.analyze(input(),u->{},pool,100);
            assertTrue((System.nanoTime()-start)/1_000_000<1500);assertTrue(cancelled.await(1,TimeUnit.SECONDS));
            assertEquals("완료된 요약",out.overview());assertFalse(out.sourceBlocks().isEmpty());
            assertTrue(out.issues().stream().anyMatch(i->i.code().equals("analysis_deadline")));
        }finally{pool.shutdownNow();}
    }
    @Test void expiredJobBudgetDoesNotStartAnotherModel() {
        var coordinator=new OriginalContentAnalysis(null,null,null,i->{fail("expired overview");return null;},false,i->{fail("expired context");return null;});
        assertEquals("analysis_deadline",assertThrows(ApiFailure.class,()->coordinator.analyze(input(),u->{},null,0)).code);
    }
    @Test void oneStageFailureDoesNotRerunSuccessfulOverviewOrDiscardSource()throws Exception {
        var old=new OriginalRecoveryTest().previous();var overviewCalls=new AtomicInteger();var contextCalls=new AtomicInteger();
        var fallback=new OriginalStageFallback(List.of(candidate("primary",i->{overviewCalls.incrementAndGet();return new DocumentOverview.Completion("완료된 요약","first",1,1);},i->{contextCalls.incrementAndGet();throw new ApiFailure(503,"down","unavailable");}),
            candidate("alternate",i->{fail("successful overview repeated");return null;},i->{contextCalls.incrementAndGet();return new GroqContextReader.Completion(new ContextGuard.Report("completed",List.of(),0,new ContextGuard.Coverage("model_review",List.of("$title","p1","p2"),List.of())),"alternate",1,1);})),500,500);
        var coordinator=new OriginalContentAnalysis(null,null,fallback::opinions,fallback::overview,false,fallback::context,2000);
        var pool=Executors.newFixedThreadPool(3);
        try{var result=coordinator.analyze(input(),u->{},pool);assertEquals("완료된 요약",result.overview());assertEquals(1,overviewCalls.get());assertEquals(2,contextCalls.get());assertEquals(old.passages().size(),result.sourceBlocks().size());assertTrue(result.issues().isEmpty());}
        finally{pool.shutdownNow();}
    }
}
