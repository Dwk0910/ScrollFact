package org.onamhs.scrollfact.analysis;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Per-stage fallback: same immutable source snapshot, bounded attempts, no racing generations. */
final class OriginalStageFallback {
    record Candidate(String id, DocumentOverview.Reader overview, GroqContextReader.Reader context,
                     ActiveReader.PerspectiveReader opinions, GroupReader grouping) {
        Candidate(String id,DocumentOverview.Reader overview,GroqContextReader.Reader context,ActiveReader.PerspectiveReader opinions){this(id,overview,context,opinions,null);}
        static Candidate of(GeminiReader reader) {
            return new Candidate(reader.candidateId(),reader::analyzeOverview,reader::analyzeContext,reader::analyzePerspectives,reader::groupPerspectives);
        }
    }
    @FunctionalInterface interface GroupReader {ReaderModels.PerspectiveCompletion merge(EvaluationInput input,ReaderModels.PerspectiveCompletion result)throws Exception;}
    @FunctionalInterface interface Call<T> { T run(Candidate candidate,EvaluationInput input)throws Exception; }
    private static final ExecutorService WORKERS=new ThreadPoolExecutor(9,9,30,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(18),r->{var t=new Thread(r,"original-fallback");t.setDaemon(true);return t;});
    private final List<Candidate> candidates;
    private final long overviewMillis,stageMillis,nvidiaStageMillis;
    OriginalStageFallback(List<Candidate> candidates){this(candidates,4000,8000,18000);}
    OriginalStageFallback(List<Candidate> candidates,long overviewMillis,long stageMillis) {
        this(candidates,overviewMillis,stageMillis,stageMillis);
    }
    private OriginalStageFallback(List<Candidate> candidates,long overviewMillis,long stageMillis,long nvidiaStageMillis) {
        if(candidates.isEmpty())throw new IllegalArgumentException("Fallback needs a configured candidate");
        this.candidates=List.copyOf(candidates);this.overviewMillis=overviewMillis;this.stageMillis=stageMillis;this.nvidiaStageMillis=nvidiaStageMillis;
    }
    long attemptBudget(String stage,String candidateId) {
        if(stage.equals("opinion_groups"))return candidateId.startsWith("integrate.api.nvidia.com/")?12000:8000;
        if(stage.equals("overview"))return overviewMillis;
        return candidateId.startsWith("integrate.api.nvidia.com/")?nvidiaStageMillis:stageMillis;
    }
    DocumentOverview.Completion overview(EvaluationInput input)throws Exception {
        return run("overview",input,(c,i)->c.overview().analyze(i),value->true,java.util.function.UnaryOperator.identity());
    }
    ReaderModels.PerspectiveCompletion opinions(EvaluationInput input)throws Exception {
        // Reserve the final seven seconds of the 27-second coordinator for the common-target overview.
        var baseline=input.previousOpinions();
        var owned=baseline==null?Set.<String>of():new HashSet<>(baseline.perspectives().stream().flatMap(g->g.entries().stream()).map(ReaderModels.Entry::blockId).toList());
        var pendingIds=new HashSet<>(input.passages().stream().filter(p->p.id().startsWith("comment-")&&!owned.contains(p.id())).map(Passage::id).toList());
        boolean hasPending=!pendingIds.isEmpty();
        if(input.context()!=null){var queue=new ArrayDeque<>(pendingIds);while(!queue.isEmpty()){var parent=input.context().commentParents().get(queue.removeFirst());if(parent!=null&&pendingIds.add(parent))queue.addLast(parent);}}
        var pending=input.passages().stream().filter(p->!p.id().startsWith("comment-")||pendingIds.contains(p.id())).toList();
        var pendingInput=baseline==null?input:new EvaluationInput(input.document(),pending,input.sources(),input.images(),input.progress(),input.context());
        var result=baseline!=null&&!hasPending?new ReaderModels.PerspectiveCompletion(List.of(),"",0,0):OpinionBatches.analyze(pendingInput,batch->run("opinions",batch,(c,i)->c.opinions().analyze(i),value->true,java.util.function.UnaryOperator.identity()),20_000);
        if(baseline!=null){
            var groups=new ArrayList<>(baseline.perspectives());
            for(var group:result.perspectives()){
                var entries=group.entries().stream().filter(e->!owned.contains(e.blockId())).toList();
                if(!entries.isEmpty())groups.add(new ReaderModels.Perspective(group.label(),entries));
            }
            var readings=new ArrayList<>(baseline.commentInterpretations());readings.addAll(result.commentInterpretations().stream().filter(c->!owned.contains(c.blockId())).toList());
            result=new ReaderModels.PerspectiveCompletion(List.copyOf(groups),result.model(),result.inputTokens(),result.outputTokens(),List.copyOf(readings));
        }
        if(input.updates()!=null)input.updates().opinionsReady(result);
        final var groupedInput=result;
        if(result.perspectives().isEmpty()||candidates.stream().noneMatch(c->c.grouping()!=null))return result;
        try{return run("opinion_groups",input,(c,i)->c.grouping()==null?groupedInput:c.grouping().merge(i,groupedInput),value->true,java.util.function.UnaryOperator.identity());}
        catch(ApiFailure failure){return result;}

    }
    GroqContextReader.Completion context(EvaluationInput input)throws Exception {
        var reports=new ArrayList<GroqContextReader.Completion>();
        try {
            return run("context",input,(c,i)->c.context().analyze(i),value->"completed".equals(value.report().status())||(input.reviewSourceIds()!=null&&value.report().rejected()==0&&value.report().coverage()!=null&&value.report().coverage().reviewedSourceIds().containsAll(input.reviewSourceIds())),next->{
                // Keep every validated card from earlier candidates, including partial answers.
                var report=reports.isEmpty()?next.report():OriginalContentAnalysis.mergeContext(reports.get(reports.size()-1).report(),next.report(),input);
                String models=reports.isEmpty()?next.model():reports.get(reports.size()-1).model()+" + "+next.model();
                var combined=new GroqContextReader.Completion(report,models,next.inputTokens()+(reports.isEmpty()?0:reports.get(reports.size()-1).inputTokens()),
                    next.outputTokens()+(reports.isEmpty()?0:reports.get(reports.size()-1).outputTokens()),GroqContextReader.reviewIssue(report));
                reports.add(combined);
                if(input.updates()!=null)input.updates().contextReady(report);
                return combined;
            });
        }catch(ApiFailure failure) {
            if(reports.isEmpty())throw failure;
            var best=reports.get(reports.size()-1);
            return new GroqContextReader.Completion(best.report(),best.model(),best.inputTokens(),best.outputTokens(),OriginalContentAnalysis.Issue.from("context",failure));
        }
    }
    private <T> T run(String stage,EvaluationInput input,Call<T> call,Predicate<T> complete,java.util.function.UnaryOperator<T> accepted)throws Exception {
        ApiFailure last=null;T partial=null;
        // Broad stance needs a consistent semantic decision across batches. Prefer the
        // stronger fast model here; use the normal bounded alternatives if unavailable.
        var stageCandidates=stage.equals("opinion_groups")?candidates.stream().sorted(Comparator.comparingInt(c->c.id().endsWith("openai/gpt-oss-120b")?0:c.id().endsWith("openai/gpt-oss-20b")?1:2)).toList():candidates;
        // A locally occupied provider is not a failed provider. Try alternatives first,
        // then revisit only candidates that never sent a request, within the same job deadline.
        long admissionDeadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(stage.equals("overview")?overviewMillis:Math.min(24_000,Math.max(stageMillis,nvidiaStageMillis)));
        var readyAt=new LinkedHashMap<Integer,Long>();for(int i=0;i<candidates.size();i++)readyAt.put(i,0L);
        var attempted=new HashSet<Integer>();
        while(!readyAt.isEmpty()) {
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(System.nanoTime()>=admissionDeadline&&attempted.containsAll(readyAt.keySet()))break;
            long now=System.currentTimeMillis();
            var choice=readyAt.entrySet().stream().filter(e->e.getValue()<=now).findFirst();
            if(choice.isEmpty()){
                long delay=Math.max(1,readyAt.values().stream().min(Long::compare).orElse(now)-now);
                long remaining=TimeUnit.NANOSECONDS.toMillis(admissionDeadline-System.nanoTime());
                if(delay>=remaining)break;
                Thread.sleep(Math.min(delay,250));continue;
            }
            int index=choice.get().getKey();readyAt.remove(index);
            var candidate=stageCandidates.get(index);var active=new AtomicBoolean(true);
            var guarded=guarded(input,active);
            if(index>0&&!attempted.contains(index)) {
                if(stage.equals("overview")&&input.draft()!=null)input.draft().accept("");
                if(stage.equals("context")&&input.updates()!=null)input.updates().contextDraft(null,"");
                input.progress().accept(new AiProgress("model_fallback",index+1,candidates.size(),0));
            }
            attempted.add(index);
            var mdc=org.slf4j.MDC.getCopyOfContextMap();
            Future<T> task;
            try{task=WORKERS.submit(()->{
                if(mdc!=null)org.slf4j.MDC.setContextMap(mdc);
                try{return call.run(candidate,guarded);}finally{org.slf4j.MDC.clear();}
            });}catch(RejectedExecutionException busy){throw new ApiFailure(503,"analysis_capacity","분석 요청이 많아요. 완료된 내용은 유지해요.");}
            long started=System.nanoTime();
            try {
                // The shared coordinator deadline still bounds the entire chain.
                long budget=attemptBudget(stage,candidate.id());
                T result=accepted.apply(task.get(budget,TimeUnit.MILLISECONDS));
                if(complete.test(result))return result;
                partial=result;
                last=new ApiFailure(502,"context_review_incomplete","일부 맥락을 더 확인해야 해요.");
            }catch(TimeoutException timeout){last=new ApiFailure(504,"stage_candidate_timeout","다른 모델로 남은 분석을 이어갑니다.");}
            catch(ExecutionException failure) {
                if(failure.getCause() instanceof InterruptedException)throw new InterruptedException();
                if(failure.getCause() instanceof CancellationException cancel)throw cancel;
                if(failure.getCause() instanceof Error error)throw error;
                last=failure.getCause() instanceof ApiFailure api?api:new ApiFailure(502,"stage_candidate_invalid","응답을 확인하지 못해 다른 모델로 이어갑니다.");
            } catch(ApiFailure invalid){last=invalid;}
            finally {active.set(false);task.cancel(true);}
            if(last instanceof AdmissionWait pending && pending.retryAt<System.currentTimeMillis()+TimeUnit.NANOSECONDS.toMillis(admissionDeadline-System.nanoTime()))
                readyAt.put(index,Math.max(System.currentTimeMillis()+250,pending.retryAt));
            org.slf4j.LoggerFactory.getLogger(OriginalStageFallback.class).warn("Original fallback job={} stage={} candidate={} attempt={} elapsedMs={} code={} validationReason={} validationPath={}",
                org.slf4j.MDC.get("analysisId"),stage,candidate.id(),index+1,(System.nanoTime()-started)/1_000_000,last.code,last instanceof ReaderValidationFailure v?v.reason:"",last instanceof ReaderValidationFailure v?v.location:"");
        }
        if(partial!=null)return partial;
        if(last==null)throw new ApiFailure(504,"analysis_deadline","분석 시간 한도에 도달했어요.");
        throw last;
    }
    static final class AdmissionWait extends ApiFailure {
        final long retryAt;
        AdmissionWait(long retryAt){super(429,"stage_candidate_wait","다른 제공자로 전환하고 사용 가능한 호출을 자동으로 이어갑니다.");this.retryAt=retryAt;}
    }
    /** A cancelled provider cannot append late text or progress to the replacement attempt. */
    private static EvaluationInput guarded(EvaluationInput input,AtomicBoolean active) {
        var updates=input.updates()==null?null:new OriginalUpdates(){
            public void overviewReady(String text){if(active.get())input.updates().overviewReady(text);}
            public void bodyReady(List<ReadingNarrative.Unit> units){if(active.get())input.updates().bodyReady(units);}
            public void contextReady(ContextGuard.Report report){if(active.get())input.updates().contextReady(report);}
            public void contextDraft(String stage,String text){if(active.get())input.updates().contextDraft(stage,text);}
        };
        return new EvaluationInput(input.document(),input.passages(),input.sources(),input.images(),p->{
            if(!active.get())return;
            // Never park an interactive analysis behind a provider's queue/backoff.
            if("rate_wait".equals(p.stage())&&p.attempt()==0)throw new AdmissionWait(p.retryAt());
            if("rate_wait".equals(p.stage())||"retry_wait".equals(p.stage()))
                throw new ApiFailure(429,"stage_candidate_wait","호출 대기 없이 다른 제공자로 전환합니다.");
            input.progress().accept(p);
        },input.context(),
            input.draft()==null?null:text->{if(active.get())input.draft().accept(text);},updates,input.reviewSourceIds(),input.previousOpinions());
    }
}
