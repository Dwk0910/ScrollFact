package org.onamhs.scrollfact.analysis;

import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

/** Coordinates existing source-only readers without changing source IDs or mixing their output units. */
final class OriginalContentAnalysis {
    record Completion(List<ReadingNarrative.Unit> readingUnits, List<Block> sourceBlocks,
                      List<Perspective> perspectives, List<CommentInterpretation> commentInterpretations,
                      List<StageUsage> stages, long inputTokens, long outputTokens, ContextGuard.Report contextGuard) {}
    record StageUsage(String stage, String model, long inputTokens, long outputTokens) {}
    record Result(String schemaVersion, String kind, String analysisId, String snapshotId,
                  DocumentInfo document, long htmlBytes, List<Passage> passages, List<Passage> comments,
                  boolean commentAreaDetected, List<ImageResult> images,
                  List<ReadingNarrative.Unit> readingUnits, List<Block> sourceBlocks,
                  List<Perspective> perspectives, List<CommentInterpretation> commentInterpretations,
                  String opinionStatus, String verificationStatus, DocumentContext context,
                  List<String> linkedSourceUrls, List<StageUsage> stages, long inputTokens, long outputTokens, ContextGuard.Report contextGuard) {}

    private final ActiveReader.RequestReader sourceReader;
    private final ActiveReader.NarrativeReader narrativeReader;
    private final ActiveReader.PerspectiveReader perspectiveReader;

    OriginalContentAnalysis(ActiveReader.RequestReader sourceReader, ActiveReader.NarrativeReader narrativeReader,
                            ActiveReader.PerspectiveReader perspectiveReader) {
        this.sourceReader=sourceReader; this.narrativeReader=narrativeReader; this.perspectiveReader=perspectiveReader;
    }

    Completion analyze(EvaluationInput input) throws Exception { return analyze(input, units -> {}); }

    Completion analyze(EvaluationInput input, java.util.function.Consumer<List<ReadingNarrative.Unit>> ready) throws Exception { return analyze(input,ready,null); }

    Completion analyze(EvaluationInput input, java.util.function.Consumer<List<ReadingNarrative.Unit>> ready, java.util.concurrent.ExecutorService executor) throws Exception {
        // Strip external evidence even for direct callers. Stage 2 is a separate user action.
        var original=new EvaluationInput(input.document(),input.passages(),List.of(),input.images(),input.progress(),input.context(),input.draft());
        var body=ReadingNarrative.body(original.passages());
        var stages=new ArrayList<StageUsage>();
        List<ReadingNarrative.Unit> units=List.of();
        ContextGuard.Report guard=ContextGuard.unavailable();
        if(!body.isEmpty()) {
            stage(original,"reading_body");
            var ids=new HashSet<>(body.stream().map(Passage::id).toList());
            var result=narrativeReader.analyze(new EvaluationInput(original.document(),body,List.of(),List.of(),original.progress(),
                original.context()==null?null:original.context().forSourceIds(ids),original.draft()));
            units=result.readingUnits(); guard=result.contextGuard();
            ready.accept(units);
            stages.add(new StageUsage("body",result.model(),result.inputTokens(),result.outputTokens()));
        }
        // Keep source-level checks and image interpretation; never use their per-source summaries as the reading units.
        boolean hasComments=original.passages().stream().anyMatch(p->p.id().startsWith("comment-"));
        // Both stages read the same original input, never each other's generated answer.
        // The provider's existing shared rate gate and retries still apply to every request.
        java.util.concurrent.Future<PerspectiveCompletion> opinionTask=null;
        stage(original,hasComments && executor!=null?"reading_details":"reading_sources");
        if(hasComments && executor!=null) {
            var loggingContext=org.slf4j.MDC.getCopyOfContextMap();
            opinionTask=executor.submit(()->{
                var previous=org.slf4j.MDC.getCopyOfContextMap();
                try {
                    if(loggingContext!=null)org.slf4j.MDC.setContextMap(loggingContext);else org.slf4j.MDC.clear();
                    return perspectiveReader.analyze(original);
                } finally {if(previous!=null)org.slf4j.MDC.setContextMap(previous);else org.slf4j.MDC.clear();}
            });
        }
        try {
        var sources=sourceReader.analyze(original);
        ReaderContract.validateSourceBlocks(sources.output(),original);
        var preserved=ReaderContract.preserveParagraphs(sources.output(),original);
        stages.add(new StageUsage("sources",sources.model(),sources.inputTokens(),sources.outputTokens()));
        List<Perspective> perspectives=List.of(); List<CommentInterpretation> interpretations=List.of();
        if(hasComments) {
            if(opinionTask==null)stage(original,"reading_opinions");
            PerspectiveCompletion result;
            try {result=opinionTask==null?perspectiveReader.analyze(original):opinionTask.get();}
            catch(java.util.concurrent.ExecutionException failure){
                if(failure.getCause() instanceof Exception cause)throw cause;
                throw failure;
            }
            perspectives=result.perspectives(); interpretations=result.commentInterpretations();
            stages.add(new StageUsage("opinions",result.model(),result.inputTokens(),result.outputTokens()));
        }
        return new Completion(units,preserved.blocks(),perspectives,interpretations,List.copyOf(stages),
            stages.stream().mapToLong(StageUsage::inputTokens).sum(),stages.stream().mapToLong(StageUsage::outputTokens).sum(),guard);
        } finally {if(opinionTask!=null)opinionTask.cancel(true);}
    }
    private static void stage(EvaluationInput input,String stage) {
        if(Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
        input.progress().accept(new AiProgress(stage,0,0,0));
    }
}
