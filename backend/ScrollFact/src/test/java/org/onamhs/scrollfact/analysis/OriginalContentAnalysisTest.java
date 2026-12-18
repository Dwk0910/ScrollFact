package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

class OriginalContentAnalysisTest {
    @Test void sourceOnlyNarrativeKeepsEarlyUpdateSinkWithoutSerializingItIntoModelInput() throws Exception {
        var body=new Passage("s1","p","본문");var comment=new Passage("comment-1","aside","댓글");
        var events=new ArrayList<String>();
        OriginalUpdates updates=new OriginalUpdates() {
            @Override public void bodyReady(List<ReadingNarrative.Unit> units){events.add("body");}
            @Override public void contextReady(ContextGuard.Report report){events.add("context");}
        };
        var units=ReadingNarrative.validate(List.of(new ReadingNarrative.Draft("s1","본문",
            List.of(new ReadingNarrative.Paragraph(List.of("s1"),"원문 해설이에요.")))),List.of(body));
        ActiveReader.NarrativeReader narrative=input->{
            assertThat(input.updates()).isSameAs(updates);assertThat(input.sources()).isEmpty();assertThat(input.passages()).containsExactly(body);
            var serialized=new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(input);
            assertThat(serialized.has("updates")).isFalse();assertThat(serialized.has("draft")).isFalse();
            input.updates().bodyReady(units);input.updates().contextReady(ContextGuard.reviewUnavailable(input));
            return new ReadingNarrative.Completion(units,"n",1,2);
        };
        ActiveReader.RequestReader sources=input->{
            assertThat(events).isEmpty();
            return new Completion(new Output(List.of(new Block(body.id(),"body","본문","본문",List.of()),
                new Block(comment.id(),"opinion","댓글","댓글",List.of())),List.of()),"s",1,2);
        };
        var input=new EvaluationInput(new DocumentInfo("https://example.org","제목"),List.of(body,comment),
            List.of(new SourceDocument("https://external.example","자료","작성자","외부 자료",null)),List.of(),event->{},DocumentContext.empty(),text->{},updates);
        new OriginalContentAnalysis(sources,narrative,value->new PerspectiveCompletion(List.of(),"p",0,0))
            .analyze(input,ready->events.add("fallback"));
        assertThat(events).containsExactly("body","context","fallback");
    }
    @Test void publishesBodyBeforeIndependentChecksAndOverlapsOpinions() throws Exception {
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        var started=new java.util.concurrent.CountDownLatch(1);
        var bodyReady=new java.util.concurrent.atomic.AtomicBoolean();
        var body=new Passage("section-1","p","본문");var comment=new Passage("comment-1","aside","의견");
        ActiveReader.NarrativeReader narrative=input->new ReadingNarrative.Completion(List.of(new ReadingNarrative.Unit("u",List.of(body.id()),"제목",List.of(new ReadingNarrative.Paragraph(List.of(body.id()),"해설")))),"n",1,2);
        ActiveReader.PerspectiveReader opinion=input->{started.countDown();return new PerspectiveCompletion(List.of(),"p",3,4);};
        ActiveReader.RequestReader source=input->{
            assertThat(started.await(2,java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            return new Completion(new Output(List.of(new Block(body.id(),"body","본문","본문",List.of()),new Block(comment.id(),"opinion","댓글","의견",List.of())),List.of()),"s",5,6);
        };
        try {
            var result=new OriginalContentAnalysis(source,narrative,opinion).analyze(new EvaluationInput(new DocumentInfo("https://example.com","글"),List.of(body,comment),List.of()),units->{assertThat(units).hasSize(1);bodyReady.set(true);},pool);
            assertThat(result.inputTokens()).isEqualTo(9);
            assertThat(result.stages()).extracting(OriginalContentAnalysis.StageUsage::stage).containsExactly("body","sources","opinions");
        } finally {pool.shutdownNow();}
    }

    @Test void overviewAndSourceStartBeforeNarrativeFinishes() throws Exception {
        var pool=java.util.concurrent.Executors.newFixedThreadPool(3);
        var started=new java.util.concurrent.CountDownLatch(2);
        var overviewPublished=new java.util.concurrent.CountDownLatch(1);
        var body=new Passage("section-1","p","본문");
        var input=new EvaluationInput(new DocumentInfo("https://example.org","제목"),List.of(body),List.of(),List.of(),p->{},null,null,new OriginalUpdates(){
            public void overviewReady(String text){overviewPublished.countDown();}
        });
        var reader=new OriginalContentAnalysis(value->{started.countDown();return new Completion(new Output(List.of(new Block(body.id(),"body","본문","본문",List.of())),List.of()),"groq",1,1);},
            value->{assertThat(started.await(2,java.util.concurrent.TimeUnit.SECONDS)).isTrue();assertThat(overviewPublished.await(2,java.util.concurrent.TimeUnit.SECONDS)).isTrue();return new ReadingNarrative.Completion(List.of(),"groq",1,1);},
            value->new PerspectiveCompletion(List.of(),"groq",0,0),value->{started.countDown();return new DocumentOverview.Completion("짧은 전체 요약","groq",1,1);},false);
        try{assertThat(reader.analyze(input,units->{},pool).overview()).isEqualTo("짧은 전체 요약");}finally{pool.shutdownNow();}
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
        when(gemini.analyzeOverview(any())).thenReturn(new DocumentOverview.Completion("짧은 요약","captured",0,0));
        var result=captured.analyze(input);
        assertThat(result.stages()).extracting(OriginalContentAnalysis.StageUsage::model).containsExactly("captured","captured","captured","captured");
        assertThat(result.inputTokens()).isEqualTo(9); assertThat(result.outputTokens()).isEqualTo(12);
        assertThat(input.sources()).hasSize(1);
        assertThatThrownBy(active::snapshotOriginal).isInstanceOf(ApiFailure.class);
    }

    @Test void failureOfSourceStageDoesNotReturnBodyOnlySuccessOrStartOpinions() throws Exception {
        var phases=new ArrayList<String>();
        var source=mock(ActiveReader.RequestReader.class); var opinions=mock(ActiveReader.PerspectiveReader.class);
        var failure=new ApiFailure(503,"provider_unavailable","test failure");
        try {when(source.analyze(any())).thenThrow(failure);} catch(Exception e) {throw new AssertionError(e);}
        var reader=new OriginalContentAnalysis(source,input->new ReadingNarrative.Completion(List.of(),"mock",1,2),opinions);
        var input=new EvaluationInput(new DocumentInfo("https://example.com","제목"),
            List.of(new Passage("section-1","p","본문"),new Passage("comment-1","aside","댓글")),List.of(),List.of(),
            progress->phases.add(progress.stage()));
        assertThatThrownBy(()->reader.analyze(input)).isSameAs(failure);
        assertThat(phases).containsExactly("reading_body"); verify(opinions).analyze(any());
    }
}
