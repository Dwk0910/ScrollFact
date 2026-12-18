package org.onamhs.scrollfact.analysis;

import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

/** Coordinates existing source-only readers without changing source IDs or mixing their output units. */
final class OriginalContentAnalysis {
    record Completion(List<ReadingNarrative.Unit> readingUnits, List<Block> sourceBlocks,
                      List<Perspective> perspectives, List<CommentInterpretation> commentInterpretations,
                      List<StageUsage> stages, long inputTokens, long outputTokens, ContextGuard.Report contextGuard, String overview, List<Issue> issues) {}
    record Issue(String stage,String code,String message,Integer providerHttpStatus) {
        static Issue from(String stage,ApiFailure failure){return new Issue(stage,failure.code,failure.getMessage(),failure.providerHttpStatus);}
    }
    record StageUsage(String stage, String model, long inputTokens, long outputTokens) {}
    record Result(String schemaVersion, String kind, String analysisId, String snapshotId,
                  DocumentInfo document, long htmlBytes, List<Passage> passages, List<Passage> comments,
                  boolean commentAreaDetected, List<ImageResult> images,
                  List<ReadingNarrative.Unit> readingUnits, List<Block> sourceBlocks,
                  List<Perspective> perspectives, List<CommentInterpretation> commentInterpretations,
                  String opinionStatus, String verificationStatus, DocumentContext context,
                  List<String> linkedSourceUrls, List<StageUsage> stages, long inputTokens, long outputTokens, ContextGuard.Report contextGuard, String overview,String readingMode,List<Issue> issues) {
        Result {
            // Backward-compatible repair for compact replies saved before interpretations were emitted.
            // Only a complete, source-validated assignment can be projected; partial data stays invalid.
            if("analyzed".equals(opinionStatus)&&commentInterpretations!=null&&commentInterpretations.isEmpty()
                &&comments!=null&&!comments.isEmpty()&&perspectives!=null&&!perspectives.isEmpty()) {
                ReaderContract.validatePerspectives(perspectives,new EvaluationInput(document,comments,List.of()),
                    new HashSet<>(comments.stream().map(Passage::id).toList()));
                commentInterpretations=ReaderModels.compactInterpretations(perspectives);
            }
        }
    }

    private final long deadlineMillis;
    private final GroqContextReader.Reader contextReader;
    private final DocumentOverview.Reader overviewReader;
    private final boolean supportsImages;
    boolean supportsImages(){return supportsImages;}
    boolean selective(){return contextReader!=null;}
    private final ActiveReader.RequestReader sourceReader;
    private final ActiveReader.NarrativeReader narrativeReader;
    private final ActiveReader.PerspectiveReader perspectiveReader;

    OriginalContentAnalysis(ActiveReader.RequestReader sourceReader, ActiveReader.NarrativeReader narrativeReader,
                            ActiveReader.PerspectiveReader perspectiveReader) {
        this(sourceReader,narrativeReader,perspectiveReader,null,true);
    }
    OriginalContentAnalysis(ActiveReader.RequestReader sourceReader,ActiveReader.NarrativeReader narrativeReader,
        ActiveReader.PerspectiveReader perspectiveReader,DocumentOverview.Reader overviewReader,boolean supportsImages) {
        this(sourceReader,narrativeReader,perspectiveReader,overviewReader,supportsImages,null);
    }
    OriginalContentAnalysis(ActiveReader.RequestReader sourceReader,ActiveReader.NarrativeReader narrativeReader,
        ActiveReader.PerspectiveReader perspectiveReader,DocumentOverview.Reader overviewReader,boolean supportsImages,GroqContextReader.Reader contextReader) {
        this(sourceReader,narrativeReader,perspectiveReader,overviewReader,supportsImages,contextReader,27_000);
    }
    OriginalContentAnalysis(ActiveReader.RequestReader sourceReader,ActiveReader.NarrativeReader narrativeReader,
        ActiveReader.PerspectiveReader perspectiveReader,DocumentOverview.Reader overviewReader,boolean supportsImages,GroqContextReader.Reader contextReader,long deadlineMillis) {
        this.deadlineMillis=deadlineMillis;
        this.contextReader=contextReader;
        this.overviewReader=overviewReader;this.supportsImages=supportsImages;
        this.sourceReader=sourceReader; this.narrativeReader=narrativeReader; this.perspectiveReader=perspectiveReader;
    }

    Completion analyze(EvaluationInput input) throws Exception { return analyze(input, units -> {}); }

    Completion analyze(EvaluationInput input, java.util.function.Consumer<List<ReadingNarrative.Unit>> ready) throws Exception { return analyze(input,ready,null); }

    Completion analyze(EvaluationInput input, java.util.function.Consumer<List<ReadingNarrative.Unit>> ready, java.util.concurrent.ExecutorService executor) throws Exception {
        return analyze(input,ready,executor,deadlineMillis);
    }
    Completion analyze(EvaluationInput input, java.util.function.Consumer<List<ReadingNarrative.Unit>> ready, java.util.concurrent.ExecutorService executor,long remainingMillis) throws Exception {
        if(selective()&&remainingMillis<=0)throw new ApiFailure(504,"analysis_deadline","분석 대기 시간이 길어져 중단했어요.");
        // Strip external evidence even for direct callers. Stage 2 is a separate user action.
        var original=new EvaluationInput(input.document(),input.passages(),List.of(),input.images(),input.progress(),input.context(),input.draft(),input.updates());
        var body=ReadingNarrative.body(original.passages());
        var stages=new ArrayList<StageUsage>();
        var issues=new ArrayList<Issue>();
        long deadline=selective()?System.nanoTime()+java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(Math.max(1,Math.min(deadlineMillis,remainingMillis))):Long.MAX_VALUE;
        boolean hasComments=original.passages().stream().anyMatch(p->p.id().startsWith("comment-"));
        var tasks=new ArrayList<java.util.concurrent.Future<?>>();
        var overviewDispatched=new java.util.concurrent.CountDownLatch(overviewReader==null||body.isEmpty()?0:1);
        try {
            // Independent consumers of the SAME source snapshot. No stage waits for a generated retelling.
            var overviewTask=overviewReader==null||body.isEmpty()?null:submit(executor,()->{
                try {
                    var overviewInput=new EvaluationInput(original.document(),original.passages(),List.of(),original.images(),
                        progress->{if("requesting".equals(progress.stage()))overviewDispatched.countDown();original.progress().accept(progress);},
                        original.context(),original.draft(),original.updates());
                    var result=overviewReader.analyze(overviewInput);
                    if(original.updates()!=null)original.updates().overviewReady(result.text());
                    return result;
                } finally {overviewDispatched.countDown();}
            });
            if(overviewTask!=null)tasks.add(overviewTask);
            var sourceTask=submit(executor,()->{
                if(selective())return new ReaderModels.Completion(new Output(original.passages().stream().map(p->new Block(p.id(),p.id().startsWith("comment-")?"opinion":"body","원문",p.text(),List.of(new Check(p.text(),"needs_verification","외부 확인 전",List.of())))).toList(),List.of()),"source-only",0,0);
                return sourceReader.analyze(original);
            });tasks.add(sourceTask);
            var opinionCheckpoint=new java.util.concurrent.atomic.AtomicReference<PerspectiveCompletion>();
            var opinionTask=hasComments?submit(executor,()->{
                if(selective())overviewDispatched.await(5,java.util.concurrent.TimeUnit.SECONDS);
                var text=original.passages().stream().filter(p->!p.id().startsWith("image-")).toList();
                var ids=new HashSet<>(text.stream().map(Passage::id).toList());
                return perspectiveReader.analyze(new EvaluationInput(original.document(),text,List.of(),List.of(),original.progress(),original.context()==null?null:original.context().forSourceIds(ids),null,new OriginalUpdates(){public void opinionsReady(PerspectiveCompletion value){opinionCheckpoint.set(value);}}));
            }):null;
            if(opinionTask!=null)tasks.add(opinionTask);
            var contextTask=contextReader==null||body.isEmpty()?null:submit(executor,()->{
                if(selective())overviewDispatched.await(5,java.util.concurrent.TimeUnit.SECONDS);
                var result=contextReader.analyze(original);
                if(original.updates()!=null)original.updates().contextReady(result.report());
                return result;
            });
            if(contextTask!=null)tasks.add(contextTask);
            List<ReadingNarrative.Unit> units=List.of();ContextGuard.Report guard=ContextGuard.unavailable();
            if(!body.isEmpty()&&!selective()) {
                stage(original,"reading_body");
                var ids=new HashSet<>(body.stream().map(Passage::id).toList());
                var result=narrativeReader.analyze(new EvaluationInput(original.document(),body,List.of(),List.of(),original.progress(),
                    original.context()==null?null:original.context().forSourceIds(ids),original.draft(),original.updates()));
                units=result.readingUnits();guard=result.contextGuard();ready.accept(units);
                stages.add(new StageUsage("body",result.model(),result.inputTokens(),result.outputTokens()));
            }
            var sources=await(sourceTask,deadline);
            ReaderContract.validateSourceBlocks(sources.output(),original);
            var preserved=ReaderContract.preserveParagraphs(sources.output(),original);
            stages.add(new StageUsage("sources",sources.model(),sources.inputTokens(),sources.outputTokens()));
            List<Perspective> perspectives=List.of();List<CommentInterpretation> interpretations=List.of();
            if(opinionTask!=null) {
                try {
                    var result=await(opinionTask,deadline);perspectives=result.perspectives();interpretations=result.commentInterpretations();
                    stages.add(new StageUsage("opinions",result.model(),result.inputTokens(),result.outputTokens()));
                    if(!opinionStatus((int)original.passages().stream().filter(p->p.id().startsWith("comment-")).count(),perspectives).equals("analyzed"))issues.add(new Issue("opinions","opinion_partial","완료한 댓글 분류는 유지했어요. 일부 댓글은 분류를 마치지 못했어요.",null));
                }catch(ApiFailure failure){
                    if(!selective())throw failure;
                    org.slf4j.LoggerFactory.getLogger(OriginalContentAnalysis.class).warn("Opinion analysis unavailable code={}",failure.code);
                    var saved=opinionCheckpoint.get();
                    if(saved!=null){perspectives=saved.perspectives();interpretations=saved.commentInterpretations();stages.add(new StageUsage("opinions",saved.model(),saved.inputTokens(),saved.outputTokens()));}
                    else stages.add(new StageUsage("opinions","unavailable",0,0));
                    issues.add(Issue.from("opinions",failure));
                }
            }
            if(contextTask!=null) {
                try {
                    var result=await(contextTask,deadline);guard=result.report();
                    stages.add(new StageUsage("context",result.model(),result.inputTokens(),result.outputTokens()));
                    if(result.issue()!=null)issues.add(result.issue());
                } catch(ApiFailure failure) {
                    guard=ContextGuard.reviewUnavailable(original);
                    stages.add(new StageUsage("context","unavailable",0,0));issues.add(Issue.from("context",failure));
                }
            }
            String overview="";
            if(overviewTask!=null) {
                try {
                    var result=await(overviewTask,deadline);overview=result.text();stages.add(new StageUsage("overview",result.model(),result.inputTokens(),result.outputTokens()));
                } catch(ApiFailure failure) {
                    if(!selective())throw failure;
                    stages.add(new StageUsage("overview","unavailable",0,0));issues.add(Issue.from("overview",failure));
                }
            }
            return new Completion(units,preserved.blocks(),perspectives,interpretations,List.copyOf(stages),
                stages.stream().mapToLong(StageUsage::inputTokens).sum(),stages.stream().mapToLong(StageUsage::outputTokens).sum(),guard,overview,List.copyOf(issues));
        } finally {tasks.forEach(task->task.cancel(true));}
    }
    static String opinionStatus(int total,List<Perspective> groups){
        long assigned=groups.stream().flatMap(g->g.entries().stream()).map(Entry::blockId).distinct().count();
        return total==0?"no_comments":assigned==0?"not_analyzed":assigned==total?"analyzed":"partial";
    }
    /** Only failed stages are submitted. Successful prose, comments and marks remain immutable. */
    Result recover(Result previous,java.util.concurrent.ExecutorService executor)throws Exception {
        var passages=new ArrayList<>(previous.passages());passages.addAll(previous.comments());
        var focus=previous.contextGuard()==null||previous.contextGuard().coverage()==null?null:new LinkedHashSet<>(previous.contextGuard().coverage().unreviewedSourceIds().stream().limit(12).toList());
        // Rejected candidate cards are not a reason to repeat every successful passage.
        // An old result with no located pending IDs needs one audit, still in bounded batches.
        if(focus!=null&&focus.isEmpty()&&previous.contextGuard().rejected()>0)
            focus=new LinkedHashSet<>(ContextGuard.sourceIds(new EvaluationInput(previous.document(),List.copyOf(passages),List.of())).stream().limit(12).toList());
        var input=new EvaluationInput(previous.document(),List.copyOf(passages),List.of(),List.of(),p->{},previous.context(),null,null,focus,
            new PerspectiveCompletion(previous.perspectives(),"",0,0,previous.commentInterpretations()));
        var issues=new ArrayList<Issue>();var stages=new ArrayList<>(previous.stages());
        var guard=previous.contextGuard();String overview=previous.overview();
        var perspectives=previous.perspectives();var interpretations=previous.commentInterpretations();
        var tasks=new ArrayList<java.util.concurrent.Future<?>>();
        long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(deadlineMillis);
        boolean contextMissing=guard!=null&&!"completed".equals(guard.status())&&contextReader!=null;
        var contextTask=contextMissing?submit(executor,()->contextReader.analyze(input)):null;
        var opinionTask=(!previous.comments().isEmpty()&&(!"analyzed".equals(previous.opinionStatus())||previous.perspectives().stream().anyMatch(g->g.overview()==null&&!"off_topic".equals(g.stance()))))?submit(executor,()->perspectiveReader.analyze(input)):null;
        var overviewTask=(overview==null||overview.isBlank())&&overviewReader!=null?submit(executor,()->overviewReader.analyze(input)):null;
        if(contextTask!=null)tasks.add(contextTask);if(opinionTask!=null)tasks.add(opinionTask);if(overviewTask!=null)tasks.add(overviewTask);
        if(previous.issues()!=null)for(var issue:previous.issues())
            if(!(issue.stage().equals("context")&&contextTask!=null)&&!(issue.stage().equals("opinions")&&opinionTask!=null)&&!(issue.stage().equals("overview")&&overviewTask!=null))issues.add(issue);
        try {
            if(contextTask!=null)try {
                var next=await(contextTask,deadline);guard=mergeContext(guard,next.report(),input);
                stages.add(new StageUsage("context",next.model(),next.inputTokens(),next.outputTokens()));
                var issue=GroqContextReader.reviewIssue(guard);if(issue!=null)issues.add(next.issue()!=null?next.issue():issue);
            }catch(ApiFailure failure){issues.add(Issue.from("context",failure));}
            if(opinionTask!=null)try {
                var next=await(opinionTask,deadline);
                var assigned=new HashSet<>(next.perspectives().stream().flatMap(g->g.entries().stream()).map(Entry::blockId).toList());
                var known=new HashSet<>(previous.comments().stream().map(Passage::id).toList());
                if(!known.containsAll(assigned))throw new ApiFailure(502,"recovery_unknown_comment","복구 결과에 없는 댓글 ID가 있어요.");
                var covered=input.passages().stream().filter(p->!p.id().startsWith("comment-")||assigned.contains(p.id())).toList();
                ReaderContract.validatePerspectives(next.perspectives(),new EvaluationInput(input.document(),covered,List.of()),assigned);
                perspectives=next.perspectives();interpretations=next.commentInterpretations();
                stages.add(new StageUsage("opinions",next.model(),next.inputTokens(),next.outputTokens()));
            }catch(ApiFailure failure){issues.add(Issue.from("opinions",failure));}
            if(overviewTask!=null)try {
                var next=await(overviewTask,deadline);overview=next.text();stages.add(new StageUsage("overview",next.model(),next.inputTokens(),next.outputTokens()));
            }catch(ApiFailure failure){issues.add(Issue.from("overview",failure));}
            return new Result(previous.schemaVersion(),previous.kind(),previous.analysisId(),previous.snapshotId(),previous.document(),previous.htmlBytes(),
                previous.passages(),previous.comments(),previous.commentAreaDetected(),previous.images(),previous.readingUnits(),previous.sourceBlocks(),perspectives,interpretations,
                opinionStatus(previous.comments().size(),perspectives),previous.verificationStatus(),previous.context(),previous.linkedSourceUrls(),List.copyOf(stages),
                stages.stream().mapToLong(StageUsage::inputTokens).sum(),stages.stream().mapToLong(StageUsage::outputTokens).sum(),guard,overview,previous.readingMode(),List.copyOf(issues));
        }finally{tasks.forEach(task->task.cancel(true));}
    }
    static ContextGuard.Report mergeContext(ContextGuard.Report old,ContextGuard.Report next,EvaluationInput input) {
        var checked=ContextGuard.readBatches(new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(next.cards()),input);
        if(checked.rejected()!=0)throw new ApiFailure(502,"recovery_context_reference","복구된 인용을 확인하지 못했어요.");
        var cards=new ArrayList<>(old.cards());var ids=new HashSet<>(old.cards().stream().map(ContextGuard.Card::id).toList());
        for(var card:next.cards()) {
            if(cards.stream().anyMatch(c->c.kind().equals(card.kind())&&c.anchor().equals(card.anchor())&&c.related().equals(card.related())))continue;
            String id=card.id();int n=1;while(!ids.add(id))id=card.id()+"-recovered-"+(n++);
            cards.add(new ContextGuard.Card(id,card.kind(),card.heading(),card.anchor(),card.related(),card.explanation(),card.boundary(),card.layout()));
        }
        var reviewed=new HashSet<String>();if(old.coverage()!=null)reviewed.addAll(old.coverage().reviewedSourceIds());
        if(next.coverage()!=null)reviewed.addAll(next.coverage().reviewedSourceIds());
        var expected=ContextGuard.sourceIds(input);var pending=expected.stream().filter(id->!reviewed.contains(id)).toList();
        // The new receipt resolves old rejected candidates in this recovery scope. Never
        // keep a historical max counter that requires a fresh full-document response.
        boolean scopeReviewed=next.coverage()!=null&&(input.reviewSourceIds()==null
            ?next.coverage().unreviewedSourceIds().isEmpty()
            :next.coverage().reviewedSourceIds().containsAll(input.reviewSourceIds()));
        int rejected=scopeReviewed&&next.rejected()==0?0:Math.max(old.rejected(),next.rejected());
        return new ContextGuard.Report(pending.isEmpty()&&rejected==0?"completed":"partial",List.copyOf(cards),rejected,
            new ContextGuard.Coverage("model_review",expected.stream().filter(reviewed::contains).toList(),pending));
    }
    private static <T> java.util.concurrent.Future<T> submit(java.util.concurrent.ExecutorService executor,java.util.concurrent.Callable<T> operation) {
        var logging=org.slf4j.MDC.getCopyOfContextMap();
        var task=new java.util.concurrent.FutureTask<T>(()->{
            var previous=org.slf4j.MDC.getCopyOfContextMap();
            try{if(logging!=null)org.slf4j.MDC.setContextMap(logging);else org.slf4j.MDC.clear();return operation.call();}
            finally{if(previous!=null)org.slf4j.MDC.setContextMap(previous);else org.slf4j.MDC.clear();}
        });
        if(executor==null)task.run();else executor.execute(task);
        return task;
    }
    private static <T> T await(java.util.concurrent.Future<T> task,long deadline)throws Exception {
        try {
            // Retrieve already completed stages even when another stage exhausted the shared deadline.
            if(task.isDone()||deadline==Long.MAX_VALUE)return task.get();
            return task.get(Math.max(0,deadline-System.nanoTime()),java.util.concurrent.TimeUnit.NANOSECONDS);
        } catch(java.util.concurrent.TimeoutException timeout) {
            task.cancel(true);
            throw new ApiFailure(504,"analysis_deadline","분석 대기 시간이 길어져 이 단계는 중단했어요. 완료된 내용은 그대로 보여드려요.");
        } catch(java.util.concurrent.ExecutionException failure){if(failure.getCause() instanceof Exception cause)throw cause;throw failure;}
    }
    private static void stage(EvaluationInput input,String stage) {
        if(Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
        input.progress().accept(new AiProgress(stage,0,0,0));
    }
}
