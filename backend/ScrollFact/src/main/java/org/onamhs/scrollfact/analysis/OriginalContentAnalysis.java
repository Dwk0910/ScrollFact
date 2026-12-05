package org.onamhs.scrollfact.analysis;

import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

/** Coordinates existing source-only readers without changing source IDs or mixing their output units. */
final class OriginalContentAnalysis {
    record Completion(List<ReadingNarrative.Unit> readingUnits, List<Block> sourceBlocks,
                      List<Perspective> perspectives, List<CommentInterpretation> commentInterpretations,
                      List<StageUsage> stages, long inputTokens, long outputTokens) {}
    record StageUsage(String stage, String model, long inputTokens, long outputTokens) {}
    record Result(String schemaVersion, String kind, String analysisId, String snapshotId,
                  DocumentInfo document, long htmlBytes, List<Passage> passages, List<Passage> comments,
                  boolean commentAreaDetected, List<ImageResult> images,
                  List<ReadingNarrative.Unit> readingUnits, List<Block> sourceBlocks,
                  List<Perspective> perspectives, List<CommentInterpretation> commentInterpretations,
                  String opinionStatus, String verificationStatus, DocumentContext context,
                  List<String> linkedSourceUrls, List<StageUsage> stages, long inputTokens, long outputTokens) {}

    private final ActiveReader.RequestReader sourceReader;
    private final ActiveReader.NarrativeReader narrativeReader;
    private final ActiveReader.PerspectiveReader perspectiveReader;

    OriginalContentAnalysis(ActiveReader.RequestReader sourceReader, ActiveReader.NarrativeReader narrativeReader,
                            ActiveReader.PerspectiveReader perspectiveReader) {
        this.sourceReader=sourceReader; this.narrativeReader=narrativeReader; this.perspectiveReader=perspectiveReader;
    }

    Completion analyze(EvaluationInput input) throws Exception {
        // Strip external evidence even for direct callers. Stage 2 is a separate user action.
        var original=new EvaluationInput(input.document(),input.passages(),List.of(),input.images(),input.progress(),input.context());
        var body=ReadingNarrative.body(original.passages());
        var stages=new ArrayList<StageUsage>();
        List<ReadingNarrative.Unit> units=List.of();
        if(!body.isEmpty()) {
            stage(original,"reading_body");
            var ids=new HashSet<>(body.stream().map(Passage::id).toList());
            var result=narrativeReader.analyze(new EvaluationInput(original.document(),body,List.of(),List.of(),original.progress(),
                original.context()==null?null:original.context().forSourceIds(ids)));
            units=result.readingUnits();
            stages.add(new StageUsage("body",result.model(),result.inputTokens(),result.outputTokens()));
        }
        // Keep source-level checks and image interpretation; never use their per-source summaries as the reading units.
        stage(original,"reading_sources");
        var sources=sourceReader.analyze(original);
        ReaderContract.validateSourceBlocks(sources.output(),original);
        var preserved=ReaderContract.preserveParagraphs(sources.output(),original);
        stages.add(new StageUsage("sources",sources.model(),sources.inputTokens(),sources.outputTokens()));
        List<Perspective> perspectives=List.of(); List<CommentInterpretation> interpretations=List.of();
        if(original.passages().stream().anyMatch(p->p.id().startsWith("comment-"))) {
            stage(original,"reading_opinions");
            var result=perspectiveReader.analyze(original);
            perspectives=result.perspectives(); interpretations=result.commentInterpretations();
            stages.add(new StageUsage("opinions",result.model(),result.inputTokens(),result.outputTokens()));
        }
        return new Completion(units,preserved.blocks(),perspectives,interpretations,List.copyOf(stages),
            stages.stream().mapToLong(StageUsage::inputTokens).sum(),stages.stream().mapToLong(StageUsage::outputTokens).sum());
    }
    private static void stage(EvaluationInput input,String stage) {
        if(Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
        input.progress().accept(new AiProgress(stage,0,0,0));
    }
}
