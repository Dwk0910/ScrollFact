package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class AnalysisDeadlineTest {
    private final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org","본문"),List.of(new Passage("p1","p","원문"),new Passage("comment-1","aside","댓글")),List.of());
    @Test void slowOpinionDoesNotDiscardFinishedOverviewOrContextAndIsCancelled() throws Exception {
        var cancelled=new CountDownLatch(1);
        var reader=new OriginalContentAnalysis(i->{throw new AssertionError();},i->{throw new AssertionError();},i->{
            try{new CountDownLatch(1).await();throw new AssertionError();}finally{cancelled.countDown();}
        },i->new DocumentOverview.Completion("완료한 요약","model",3,4),false,i->new GroqContextReader.Completion(ContextGuard.reviewUnavailable(i),"model",5,6),200);
        var executor=Executors.newFixedThreadPool(4);
        try {
            long start=System.nanoTime();var result=reader.analyze(input,u->{},executor);
            assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)).isLessThan(2000);
            assertThat(result.overview()).isEqualTo("완료한 요약");
            assertThat(result.issues()).extracting(OriginalContentAnalysis.Issue::stage).containsExactly("opinions");
            assertThat(result.issues().get(0).code()).isEqualTo("analysis_deadline");
            assertThat(result.stages()).extracting(OriginalContentAnalysis.StageUsage::stage).contains("overview","context");
            assertThat(cancelled.await(1,TimeUnit.SECONDS)).isTrue();
        }finally{executor.shutdownNow();}
    }
    @Test void failedOverviewDoesNotDiscardOtherCompletedStagesAndPreservesDiagnostic() throws Exception {
        var reader=new OriginalContentAnalysis(i->{throw new AssertionError();},i->{throw new AssertionError();},i->new ReaderModels.PerspectiveCompletion(List.of(new ReaderModels.Perspective("의견",List.of(new ReaderModels.Entry("comment-1","댓글","이유가 명시되지 않았습니다.")))),"model",0,0),i->{throw new ApiFailure(502,"provider_failed","요청 크기 제한",413);},false,i->new GroqContextReader.Completion(ContextGuard.reviewUnavailable(i),"model",5,6));
        var result=reader.analyze(input);
        assertThat(result.sourceBlocks()).hasSize(2);
        assertThat(result.issues()).hasSize(1);
        assertThat(result.issues().get(0).providerHttpStatus()).isEqualTo(413);
        assertThat(result.overview()).isEmpty();
    }
    @Test void coordinatorDeadlineRetainsAlreadyClassifiedCommentCheckpoint()throws Exception {
        var passages=new ArrayList<>(input.passages());passages.add(new Passage("comment-2","aside","두 번째 댓글"));
        var two=new EvaluationInput(input.document(),passages,List.of());
        var reader=new OriginalContentAnalysis(i->{throw new AssertionError();},i->{throw new AssertionError();},i->{
            var groups=List.of(new ReaderModels.Perspective("의견",List.of(new ReaderModels.Entry("comment-1","댓글","명시된 의견"))));
            i.updates().opinionsReady(new ReaderModels.PerspectiveCompletion(groups,"model",10,20,ReaderModels.compactInterpretations(groups)));
            new CountDownLatch(1).await();throw new AssertionError();
        },i->new DocumentOverview.Completion("완료한 요약","model",3,4),false,i->new GroqContextReader.Completion(ContextGuard.reviewUnavailable(i),"model",5,6),200);
        var executor=Executors.newFixedThreadPool(4);
        try{
            var result=reader.analyze(two,u->{},executor);
            assertThat(result.perspectives()).hasSize(1);assertThat(result.commentInterpretations()).hasSize(1);
            assertThat(OriginalContentAnalysis.opinionStatus(2,result.perspectives())).isEqualTo("partial");
            assertThat(result.stages().stream().filter(s->s.stage().equals("opinions")).findFirst().orElseThrow().inputTokens()).isEqualTo(10);
        }finally{executor.shutdownNow();}
    }

    @Test void groupingTimeoutCannotEraseCompletedSingleBatch()throws Exception {
        var passages=new ArrayList<Passage>();passages.add(input.passages().get(0));
        var groups=new ArrayList<ReaderModels.Perspective>();
        for(int n=1;n<=5;n++){String id="comment-"+n,text="의견 "+n;passages.add(new Passage(id,"aside",text));groups.add(new ReaderModels.Perspective(text,List.of(new ReaderModels.Entry(id,text,text))));}
        var five=new EvaluationInput(input.document(),passages,List.of());
        var done=new ReaderModels.PerspectiveCompletion(groups,"model",10,20,ReaderModels.compactInterpretations(groups));
        var fallback=new OriginalStageFallback(List.of(new OriginalStageFallback.Candidate("fixture",null,null,i2->done,(i2,previous)->{new CountDownLatch(1).await();throw new AssertionError();})));
        var reader=new OriginalContentAnalysis(i2->{throw new AssertionError();},i2->{throw new AssertionError();},fallback::opinions,i2->new DocumentOverview.Completion("요약","model",0,0),false,i2->new GroqContextReader.Completion(ContextGuard.reviewUnavailable(i2),"model",0,0),200);
        var executor=Executors.newFixedThreadPool(4);
        try{var result=reader.analyze(five,u->{},executor);assertThat(result.perspectives()).hasSize(5);assertThat(result.commentInterpretations()).hasSize(5);}
        finally{executor.shutdownNow();}
    }

}
