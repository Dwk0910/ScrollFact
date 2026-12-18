package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Delivery-state tests, not an assertion that the AI's interpretation is correct. */
class AnalysisPreviewTest {
    final ObjectMapper json=new ObjectMapper();
    final DocumentInfo document=new DocumentInfo("https://example.org/archive","보관함 안내");
    final List<Passage> passages=List.of(new Passage("s1","#one","자료를 보관함으로 내보낼 수 있어요."),
        new Passage("s2","#two","소유자만 자료를 내보낼 수 있어요."),
        new Passage("s3","#three","보관함은 30일 뒤 삭제됩니다."));
    List<ReadingNarrative.Unit> units(String text) {
        return ReadingNarrative.validate(List.of(new ReadingNarrative.Draft("s3","보관함 조건",
            List.of(new ReadingNarrative.Paragraph(List.of("s1","s2","s3"),text)))),passages);
    }
    ContextGuard.Card card(int number,String relatedId) {
        var related=passages.stream().filter(p->p.id().equals(relatedId)).findFirst().orElseThrow();
        return new ContextGuard.Card("context-"+number,"condition","보관함 사용 조건",
            new ContextGuard.Quote("s1",passages.get(0).text()),List.of(new ContextGuard.Quote(relatedId,related.text())),
            "이용 조건을 함께 확인해 주세요.","이 원문에 적힌 조건을 연결한 안내예요.");
    }
    ContextGuard.Report report(ContextGuard.Card...cards) {
        return new ContextGuard.Report("partial",List.of(cards),0,
            new ContextGuard.Coverage("model_review",List.of(),List.of("$title","s1","s2","s3")),
            json.createObjectNode().put("internalInventory","not included in live preview"));
    }
    final class Job implements AutoCloseable {
        final AnalysisEntity entity=new AnalysisEntity();
        final AtomicReference<AnalysisEntity> stored=new AtomicReference<>();
        final AnalysisService service;
        final OriginalUpdates updates;
        Job() {
            entity.id="job";entity.snapshotId="snapshot";entity.status="running";entity.phase="summarizing";stored.set(entity);
            var repository=mock(AnalysisRepository.class);
            when(repository.findById("job")).thenAnswer(invocation->Optional.ofNullable(stored.get()));
            doAnswer(invocation->{stored.set(null);return null;}).when(repository).delete(entity);
            service=new AnalysisService(repository,mock(AnalysisEvaluator.class),mock(HtmlParser.class),
                mock(PublicSourceFetcher.class),mock(ResultAssembler.class),json,mock(ActiveReader.class));
            var all=new ArrayList<>(passages);all.add(new Passage("comment-1","#comment","댓글 원문"));
            updates=service.updates("job","snapshot",document,all);
        }
        AnalysisService.Preview preview(){return service.frame("job").preview();}
        public void close(){service.shutdown();}
    }

    @Test void overviewArrivesBeforeBodyAndSurvivesContextUpdates() {
        try(var job=new Job()) {
            job.updates.overviewReady("보관함의 이용 조건을 안내해요.");
            assertThat(job.preview().readingUnits()).isEmpty();
            assertThat(job.preview().passages()).isEqualTo(passages);
            assertThat(job.preview().revision()).isPositive();
            job.updates.bodyReady(units("소유자 조건과 보관 기간을 확인해요."));
            job.updates.contextReady(report(card(1,"s2")));
            assertThat(job.preview().overview()).isEqualTo("보관함의 이용 조건을 안내해요.");
            assertThat(job.preview().readingUnits()).hasSize(1);
            assertThatThrownBy(()->job.updates.overviewReady("가".repeat(351))).isInstanceOf(IllegalArgumentException.class);
        }
    }
    @Test void cumulativeCardsAdvanceRevisionAndLateBodyCannotEraseThem() {
        try(var job=new Job()) {
            var body=units("내보내기 권한과 보관 기간을 함께 읽어요.");job.updates.bodyReady(body);
            assertThat(job.preview().revision()).isEqualTo(1);
            assertThat(job.preview().contextGuard()).isNull();
            assertThat(job.preview().document()).isEqualTo(document);
            assertThat(job.preview().passages()).isEqualTo(passages);
            job.updates.contextReady(report(card(1,"s2")));
            assertThat(job.preview().revision()).isEqualTo(2);
            assertThat(job.preview().contextGuard().status()).isEqualTo("partial");
            assertThat(job.preview().contextGuard().coverage().unreviewedSourceIds()).containsExactly("$title","s1","s2","s3");
            assertThat(job.preview().contextGuard().conditionInventory()).isNull();
            job.updates.bodyReady(body);job.updates.bodyReady(units("늦게 도착한 다른 해설"));
            job.updates.contextReady(report(card(1,"s2")));
            assertThat(job.preview().revision()).isEqualTo(2);
            job.updates.contextReady(report(card(1,"s2"),card(2,"s3")));
            assertThat(job.preview().revision()).isEqualTo(3);
            assertThat(job.preview().readingUnits()).isEqualTo(body);
            job.updates.contextReady(report(card(1,"s2")));
            assertThat(job.preview().revision()).isEqualTo(3);
            assertThat(job.preview().contextGuard().cards()).hasSize(2);
        }
    }
    @Test void crossBatchCounterpartIsPendingThenAppearsAsSoonAsItsInspectionArrives() {
        try(var job=new Job()) {
            job.updates.bodyReady(units("원문 전체 해설"));
            var root=json.createObjectNode();var rows=root.putArray("inspections");
            rows.addObject().put("sourceId","s1").put("status","reviewed").put("finding","needs_link")
                .put("reason","내보내기 권한이 다른 구절에 있습니다.").putArray("relatedSourceIds").add("s2");
            var decision=root.putArray("decisions").addObject().put("verdict","supported")
                .put("target","같은 보관함 이용자").put("time","동일 시점").put("scope","소유자")
                .put("relation","원문에서 내보내기에 소유자 권한을 요구합니다.");
            decision.set("card",json.valueToTree(card(1,"s2")));
            var input=new EvaluationInput(document,passages,List.of());
            var waiting=ContextGuard.reviewedBatches(root,input);
            assertThat(waiting.cards()).isEmpty();assertThat(waiting.rejected()).isZero();
            assertThat(waiting.coverage().unreviewedSourceIds()).contains("s1","s2");
            job.updates.contextReady(waiting);long before=job.preview().revision();
            rows.addObject().put("sourceId","s2").put("status","reviewed").put("finding","needs_link")
                .put("reason","소유자 권한이 내보내기 범위를 제한합니다.").putArray("relatedSourceIds").add("s1");
            var ready=ContextGuard.reviewedBatches(root,input);job.updates.contextReady(ready);
            assertThat(job.preview().revision()).isEqualTo(before+1);
            assertThat(job.preview().contextGuard().cards()).hasSize(1);
            assertThat(job.preview().contextGuard().coverage().unreviewedSourceIds()).containsExactly("$title","s3");
            // A stale pre-counterpart report still cannot roll back the new card or coverage.
            job.updates.contextReady(waiting);assertThat(job.preview().revision()).isEqualTo(before+1);
            ((com.fasterxml.jackson.databind.node.ObjectNode)decision.path("card").path("related").get(0)).put("quote","원문에 없는 권한");
            var invalid=ContextGuard.reviewedBatches(root,input);assertThat(invalid.cards()).isEmpty();assertThat(invalid.rejected()).isEqualTo(1);
        }
    }
    @Test void fewerRejectedCandidatesDoNotBlockNewlyValidatedCards() {
        try(var job=new Job()) {
            job.updates.bodyReady(units("해설"));
            var coverage=new ContextGuard.Coverage("model_review",List.of(),List.of("$title","s1","s2","s3"));
            job.updates.contextReady(new ContextGuard.Report("partial",List.of(),2,coverage));
            long before=job.preview().revision();
            job.updates.contextReady(new ContextGuard.Report("partial",List.of(card(1,"s2")),0,
                new ContextGuard.Coverage("model_review",List.of("s1","s2"),List.of("$title","s3"))));
            assertThat(job.preview().revision()).isEqualTo(before+1);
            assertThat(job.preview().contextGuard().rejected()).isZero();
            assertThat(job.preview().contextGuard().cards()).hasSize(1);
        }
    }
    @Test void sourceCheckedContextCanArriveBeforeBodyWithoutWaivingBodyCoverage() {
        try(var job=new Job()) {
            job.updates.contextReady(report(card(1,"s2")));
            assertThat(job.preview().contextGuard().cards()).hasSize(1);
            assertThat(job.preview().readingUnits()).isEmpty();
            var bad=new ReadingNarrative.Unit("unit-1",List.of("s1"),"누락",List.of(new ReadingNarrative.Paragraph(List.of("s1"),"일부만 해설")));
            assertThatThrownBy(()->job.updates.bodyReady(List.of(bad))).isInstanceOf(ReaderValidationFailure.class);
            assertThat(job.preview().contextGuard().cards()).hasSize(1);
            assertThat(job.preview().readingUnits()).isEmpty();
        }
    }
    @Test void wrongQuoteAndCoverageCannotEnterPreviewOrDisplaceEarlierGoodCards() {
        try(var job=new Job()) {
            job.updates.bodyReady(units("원문 전체를 연결한 해설"));job.updates.contextReady(report(card(1,"s2")));
            var before=job.preview();var good=card(2,"s3");
            var wrong=new ContextGuard.Card(good.id(),good.kind(),good.heading(),good.anchor(),
                List.of(new ContextGuard.Quote("s3","원문에 없는 인용")),good.explanation(),good.boundary());
            assertThatThrownBy(()->job.updates.contextReady(report(card(1,"s2"),wrong))).isInstanceOf(ReaderValidationFailure.class);
            var wrongCoverage=new ContextGuard.Report("completed",List.of(card(1,"s2")),0,
                new ContextGuard.Coverage("model_review",List.of("s1"),List.of("s2")));
            assertThatThrownBy(()->job.updates.contextReady(wrongCoverage)).isInstanceOf(ReaderValidationFailure.class);
            assertThat(job.preview()).isEqualTo(before);
        }
    }
    @Test void callbackForAnotherSnapshotOrSourceCannotMixIntoThisJob() {
        try(var job=new Job()) {
            job.updates.bodyReady(units("원문 해설"));
            var wrongJob=job.service.updates("job","another-snapshot",document,passages);
            assertThatThrownBy(()->wrongJob.bodyReady(units("다른 작업"))).isInstanceOf(CancellationException.class);
            var changed=new ArrayList<>(passages);changed.set(0,new Passage("s1","#one","다른 원문입니다."));
            var wrongSource=job.service.updates("job","snapshot",document,changed);
            assertThatThrownBy(()->wrongSource.contextReady(report(card(1,"s2")))).isInstanceOf(CancellationException.class);
            var wrongDocument=job.service.updates("job","snapshot",new DocumentInfo(document.url(),"다른 제목"),passages);
            assertThatThrownBy(()->wrongDocument.contextReady(report(card(1,"s2")))).isInstanceOf(CancellationException.class);
            assertThat(job.preview().revision()).isEqualTo(1);
        }
    }
    @Test void contradictoryStatusCannotPublishAnInvalidFrame() {
        try(var job=new Job()) {
            job.updates.bodyReady(units("원문 해설"));var before=job.preview();
            var notAnalyzed=new ContextGuard.Report("not_analyzed",List.of(card(1,"s2")),0);
            assertThatThrownBy(()->job.updates.contextReady(notAnalyzed)).isInstanceOf(ReaderValidationFailure.class);
            var completed=new ContextGuard.Report("completed",List.of(card(1,"s2")),0,report().coverage());
            assertThatThrownBy(()->job.updates.contextReady(completed)).isInstanceOf(ReaderValidationFailure.class);
            assertThat(job.preview()).isEqualTo(before);
        }
    }
    @Test void deletedFailedAndCompletedJobsRejectLateUpdates() {
        for(String status:List.of("deleted","failed","completed"))try(var job=new Job()) {
            job.updates.bodyReady(units("원문 해설"));
            if(status.equals("deleted"))job.stored.set(null);else job.entity.status=status;
            assertThatThrownBy(()->job.updates.contextReady(report(card(1,"s2")))).isInstanceOf(CancellationException.class);
            assertThatThrownBy(()->job.updates.bodyReady(units("늦은 해설"))).isInstanceOf(CancellationException.class);
        }
    }
    @Test void interruptedCallbackCannotPublishAndDoesNotClearInterruption() {
        try(var job=new Job()) {
            Thread.currentThread().interrupt();
            try {assertThatThrownBy(()->job.updates.bodyReady(units("원문 해설"))).isInstanceOf(CancellationException.class);
                assertThat(Thread.currentThread().isInterrupted()).isTrue();}
            finally {Thread.interrupted();}
            assertThat(job.preview()).isNull();
        }
    }
    @Test void transportActivityKeepsReadingContextOperation() {
        var progress=new WorkProgress("reading_body",3,0,false,0,0,0,1,1,0);
        progress=progress.ai(new AiProgress("reading_context",0,0,0)).ai(new AiProgress("retry_wait",1,3,100));
        assertThat(progress.operation()).isEqualTo("reading_context");assertThat(progress.stage()).isEqualTo("retry_wait");
    }
    @Test void bodyOnlyWirePreviewExplicitlyIncludesNullContextUnderProductionNonNullPolicy() {
        try(var job=new Job()) {
            job.updates.bodyReady(units("원문 해설"));
            var productionMapper=json.copy().setSerializationInclusion(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL);
            var wire=productionMapper.valueToTree(job.service.frame("job"));
            assertThat(wire.path("preview").has("contextGuard")).isTrue();
            assertThat(wire.at("/preview/contextGuard").isNull()).isTrue();
            assertThat(wire.at("/preview/revision").asLong()).isEqualTo(1);
            assertThat(wire.at("/preview/passages").size()).isEqualTo(3);
            assertThat(wire.at("/preview/document/url").asText()).isEqualTo(document.url());
        }
    }
    @Test void contextDraftStartsWithoutWaitingForBodyAndIsReplacedByVerifiedCards() {
        try(var job=new Job()) {
            job.updates.contextDraft("context-review","본문 준비 전 조각");
            assertThat(job.service.frame("job").contextDraft().text()).isEqualTo("본문 준비 전 조각");
            assertThat(job.preview().passages()).isEqualTo(passages);
            assertThat(job.preview().revision()).isPositive();
            job.updates.bodyReady(units("원문 전체 해설"));var before=job.preview();
            job.updates.contextDraft("context-review","조건을");
            assertThat(job.service.frame("job").contextDraft()).isEqualTo(new AnalysisService.ContextDraft(1,"context-review","조건을"));
            job.updates.contextDraft("context-review","조건을 함께 살펴봅니다.");
            assertThat(job.service.frame("job").contextDraft()).isEqualTo(new AnalysisService.ContextDraft(1,"context-review","조건을 함께 살펴봅니다."));
            assertThat(job.preview()).isEqualTo(before);
            assertThat(job.preview().contextGuard()).isNull();
            assertThat(job.service.frame("job").draft()).isNull();
            job.updates.contextReady(report(card(1,"s2")));
            assertThat(job.service.frame("job").contextDraft()).isNull();
            assertThat(job.preview().contextGuard().cards()).containsExactly(card(1,"s2"));
            job.updates.contextDraft(null,null);
            assertThat(job.service.frame("job").contextDraft()).isNull();
            assertThat(job.preview().contextGuard().cards()).containsExactly(card(1,"s2"));
        }
    }
    @Test void retryAndStageChangesReplaceDraftTextAndKeepRevisionsIncreasingAcrossClear() {
        try(var job=new Job()) {
            job.updates.bodyReady(units("원문 전체 해설"));var before=job.preview();
            job.updates.contextDraft("context-review","첫 시도에서 생성된 문장");
            job.updates.contextDraft("context-review","");
            assertThat(job.service.frame("job").contextDraft()).isEqualTo(new AnalysisService.ContextDraft(2,"context-review",""));
            job.updates.contextDraft("context-review","다시 생성한 문장");
            assertThat(job.service.frame("job").contextDraft().text()).doesNotContain("첫 시도");
            assertThat(job.service.frame("job").contextDraft().revision()).isEqualTo(2);
            job.updates.contextDraft(null,null);
            assertThat(job.service.frame("job").contextDraft()).isNull();
            job.updates.contextDraft("context-anchor","새 안내문");
            assertThat(job.service.frame("job").contextDraft()).isEqualTo(new AnalysisService.ContextDraft(3,"context-anchor","새 안내문"));
            job.updates.contextDraft("context-repair","수정 중인 문장");
            assertThat(job.service.frame("job").contextDraft()).isEqualTo(new AnalysisService.ContextDraft(4,"context-repair","수정 중인 문장"));
            assertThat(job.preview()).isEqualTo(before);
        }
    }
    @Test void contextDraftRejectsAnotherSnapshotDocumentOrOriginalIncludingClear() {
        try(var job=new Job()) {
            job.updates.bodyReady(units("원문 해설"));job.updates.contextDraft("context-review","현재 글의 문장");
            var before=job.service.frame("job").contextDraft();
            var changed=new ArrayList<>(passages);changed.set(0,new Passage("s1","#one","다른 원문입니다."));
            var foreignCallbacks=List.of(
                job.service.updates("job","another-snapshot",document,passages),
                job.service.updates("job","snapshot",new DocumentInfo(document.url(),"다른 제목"),passages),
                job.service.updates("job","snapshot",document,changed),
                job.service.updates("other-job","snapshot",document,passages));
            for(var foreign:foreignCallbacks) {
                assertThatThrownBy(()->foreign.contextDraft("context-review","다른 작업에서 도착한 문장")).isInstanceOf(CancellationException.class);
                assertThatThrownBy(()->foreign.contextDraft(null,null)).isInstanceOf(CancellationException.class);
                assertThat(job.service.frame("job").contextDraft()).isEqualTo(before);
            }
        }
    }
    @Test void invalidContextDraftCannotReplaceGoodDraftOrTheBody() {
        try(var job=new Job()) {
            job.updates.bodyReady(units("원문 해설"));job.updates.contextDraft("context-review","생성 중인 문장");
            var before=job.service.frame("job");
            assertThatThrownBy(()->job.updates.contextDraft("invented-stage","문장")).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(()->job.updates.contextDraft("context-review",null)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(()->job.updates.contextDraft("context-review","x".repeat(1_000_001))).isInstanceOf(IllegalArgumentException.class);
            assertThat(job.service.frame("job").contextDraft()).isEqualTo(before.contextDraft());
            assertThat(job.preview()).isEqualTo(before.preview());
        }
    }
    @Test void completeFailureAndDeleteRemoveDraftAndRejectLateChunks() {
        for(String ending:List.of("completed","failed","deleted"))try(var job=new Job()) {
            job.updates.bodyReady(units("원문 해설"));job.updates.contextDraft("context-review","종료 전 문장");
            // Exercise the service lifecycle, not a direct mutation of terminal entity.status.
            if(ending.equals("completed"))ReflectionTestUtils.invokeMethod(job.service,"complete","job",Map.of("result","done"));
            else if(ending.equals("failed"))ReflectionTestUtils.invokeMethod(job.service,"fail","job",new ApiFailure(502,"provider_failed","분석 실패"));
            else job.service.delete("job");
            if(ending.equals("deleted"))assertThatThrownBy(()->job.service.frame("job")).isInstanceOf(ApiFailure.class);
            else assertThat(job.service.frame("job").contextDraft()).isNull();
            assertThatThrownBy(()->job.updates.contextDraft("context-review","종료 후 도착한 문장")).isInstanceOf(CancellationException.class);
            assertThatThrownBy(()->job.updates.contextDraft(null,null)).isInstanceOf(CancellationException.class);
        }
    }
    @Test void interruptedContextDraftKeepsExistingTextAndTheInterruptFlag() {
        try(var job=new Job()) {
            job.updates.bodyReady(units("원문 해설"));job.updates.contextDraft("context-review","기존 문장");
            var before=job.service.frame("job").contextDraft();Thread.currentThread().interrupt();
            try {
                assertThatThrownBy(()->job.updates.contextDraft("context-review","중단된 요청의 조각")).isInstanceOf(CancellationException.class);
                assertThatThrownBy(()->job.updates.contextDraft(null,null)).isInstanceOf(CancellationException.class);
                assertThat(Thread.currentThread().isInterrupted()).isTrue();
            } finally {Thread.interrupted();}
            assertThat(job.service.frame("job").contextDraft()).isEqualTo(before);
        }
    }
    @Test void clearedContextDraftIsExplicitNullOnTheWireEvenWithNonNullSerialization() {
        try(var job=new Job()) {
            var productionMapper=json.copy().setSerializationInclusion(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL);
            assertThat(productionMapper.valueToTree(job.service.frame("job")).has("contextDraft")).isTrue();
            job.updates.bodyReady(units("원문 해설"));job.updates.contextDraft("context-review","생성 중 문장");
            var active=productionMapper.valueToTree(job.service.frame("job"));
            assertThat(active.at("/contextDraft/text").asText()).isEqualTo("생성 중 문장");
            assertThat(active.at("/preview/contextGuard").isNull()).isTrue();
            job.updates.contextDraft(null,null);
            var cleared=productionMapper.valueToTree(job.service.frame("job"));
            assertThat(cleared.has("contextDraft")).isTrue();assertThat(cleared.path("contextDraft").isNull()).isTrue();
            assertThat(cleared.at("/preview/readingUnits").size()).isEqualTo(1);
        }
    }


    @Test void parsedSourcesCanBeAttachedWhileEveryAiStageIsStillPending() {
        try(var job=new Job()) {
            var input=new EvaluationInput(document,passages,List.of());
            job.updates.contextReady(ContextGuard.reviewUnavailable(input));
            assertThat(job.preview().passages()).isEqualTo(passages);
            assertThat(job.preview().readingUnits()).isEmpty();
            assertThat(job.preview().contextGuard().cards()).isEmpty();
            assertThat(job.preview().contextGuard().coverage().reviewedSourceIds()).isEmpty();
            job.updates.overviewReady("이용 조건을 안내해요.");
            assertThat(job.preview().overview()).isEqualTo("이용 조건을 안내해요.");
        }
    }
}
