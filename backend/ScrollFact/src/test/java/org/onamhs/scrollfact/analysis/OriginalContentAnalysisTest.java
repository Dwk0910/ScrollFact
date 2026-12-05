package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

class OriginalContentAnalysisTest {
    @Test void publishesBodyBeforeIndependentChecksAndOverlapsOpinions() throws Exception {
        var pool=java.util.concurrent.Executors.newFixedThreadPool(1);
        var started=new java.util.concurrent.CountDownLatch(1);
        var bodyReady=new java.util.concurrent.atomic.AtomicBoolean();
        var body=new Passage("section-1","p","본문");var comment=new Passage("comment-1","aside","의견");
        ActiveReader.NarrativeReader narrative=input->new ReadingNarrative.Completion(List.of(new ReadingNarrative.Unit("u",List.of(body.id()),"제목",List.of(new ReadingNarrative.Paragraph(List.of(body.id()),"해설")))),"n",1,2);
        ActiveReader.PerspectiveReader opinion=input->{assertThat(bodyReady.get()).isTrue();started.countDown();return new PerspectiveCompletion(List.of(),"p",3,4);};
        ActiveReader.RequestReader source=input->{
            assertThat(bodyReady.get()).isTrue();
            assertThat(started.await(2,java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            return new Completion(new Output(List.of(new Block(body.id(),"body","본문","본문",List.of()),new Block(comment.id(),"opinion","댓글","의견",List.of())),List.of()),"s",5,6);
        };
        try {
            var result=new OriginalContentAnalysis(source,narrative,opinion).analyze(new EvaluationInput(new DocumentInfo("https://example.com","글"),List.of(body,comment),List.of()),units->{assertThat(units).hasSize(1);bodyReady.set(true);},pool);
            assertThat(result.inputTokens()).isEqualTo(9);
            assertThat(result.stages()).extracting(OriginalContentAnalysis.StageUsage::stage).containsExactly("body","sources","opinions");
        } finally {pool.shutdownNow();}
    }

    @Test void capturedJobKeepsAllProvidersAndStripsEvidenceForDirectInvocation() throws Exception {
        var gemini=mock(GeminiReader.class); when(gemini.configured()).thenReturn(true);
        var active=new ActiveReader("gemini",mock(OpenAiReader.class),gemini);
        var captured=active.snapshotOriginal();
        active.configure("openai","test-only-key","test-model");
        var body=new Passage("section-1","p","본문"); var comment=new Passage("comment-1","aside","댓글");
        var input=new EvaluationInput(new DocumentInfo("https://example.com","제목"),List.of(body,comment),
            List.of(new SourceDocument("https://other.example","외부","작성자","외부 자료",null)));
        when(gemini.analyzeNarrative(any())).thenAnswer(call->{
            EvaluationInput value=call.getArgument(0); assertThat(value.sources()).isEmpty();
            assertThat(value.passages()).containsExactly(body);
            return new ReadingNarrative.Completion(List.of(new ReadingNarrative.Unit("unit-1",List.of(body.id()),"본문",
                List.of(new ReadingNarrative.Paragraph(List.of(body.id()),"본문이에요.")))),"captured",1,2);
        });
        var entries=List.of(new Entry(comment.id(),comment.text(),"명시된 이유 없음"));
        when(gemini.analyzeSources(any())).thenAnswer(call->{
            EvaluationInput value=call.getArgument(0); assertThat(value.sources()).isEmpty();
            return new Completion(new Output(List.of(new Block(body.id(),"body","본문","본문",List.of()),
                new Block(comment.id(),"opinion","댓글","댓글",List.of())),List.of()),"captured",3,4);
        });
        when(gemini.analyzePerspectives(any())).thenAnswer(call->{
            EvaluationInput value=call.getArgument(0); assertThat(value.sources()).isEmpty();
            return new PerspectiveCompletion(List.of(new Perspective("댓글",entries)),"captured",5,6);
        });
        var result=captured.analyze(input);
        assertThat(result.stages()).extracting(OriginalContentAnalysis.StageUsage::model).containsExactly("captured","captured","captured");
        assertThat(result.inputTokens()).isEqualTo(9); assertThat(result.outputTokens()).isEqualTo(12);
        assertThat(input.sources()).hasSize(1);
        assertThatThrownBy(active::snapshotOriginal).isInstanceOf(ApiFailure.class);
    }

    @Test void failureOfSourceStageDoesNotReturnBodyOnlySuccessOrStartOpinions() {
        var phases=new ArrayList<String>();
        var source=mock(ActiveReader.RequestReader.class); var opinions=mock(ActiveReader.PerspectiveReader.class);
        var failure=new ApiFailure(503,"provider_unavailable","test failure");
        try {when(source.analyze(any())).thenThrow(failure);} catch(Exception e) {throw new AssertionError(e);}
        var reader=new OriginalContentAnalysis(source,input->new ReadingNarrative.Completion(List.of(),"mock",1,2),opinions);
        var input=new EvaluationInput(new DocumentInfo("https://example.com","제목"),
            List.of(new Passage("section-1","p","본문"),new Passage("comment-1","aside","댓글")),List.of(),List.of(),
            progress->phases.add(progress.stage()));
        assertThatThrownBy(()->reader.analyze(input)).isSameAs(failure);
        assertThat(phases).containsExactly("reading_body","reading_sources"); verifyNoInteractions(opinions);
    }
}
