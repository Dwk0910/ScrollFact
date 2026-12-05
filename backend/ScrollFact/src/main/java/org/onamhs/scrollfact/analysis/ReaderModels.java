package org.onamhs.scrollfact.analysis;

import java.util.List;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

public final class ReaderModels {
    private ReaderModels() {}
    public record Evidence(String url, String quote) {}
    public record Check(String quote, String status, String reason, List<Evidence> evidence) {}
    public record Block(String id, String kind, String title, String summary, List<Check> checks) {}
    public record Entry(String blockId, String quote, String reason) {}
    public record Perspective(String label, List<Entry> entries) {}
    public record Output(List<Block> blocks, List<Perspective> perspectives) {}
    public record Result(String schemaVersion, String kind, String analysisId, String snapshotId,
                         DocumentInfo document, long htmlBytes, List<Passage> passages,
                         List<Block> blocks, List<Perspective> perspectives, int excludedBlocks,
                         String model, long inputTokens, long outputTokens, List<Passage> comments, boolean commentAreaDetected, List<ImageResult> images, String verificationStatus, List<String> linkedSourceUrls) {}
    /** Original-source interpretations, not external verification or additional votes. */
    public record CommentInterpretation(String blockId,String target,String position,String reason,String qualification) {}
    /** Opt-in original-comment analysis; comment IDs are neither people nor extra votes. */
    public record PerspectiveResult(String schemaVersion,String kind,String analysisId,String snapshotId,
                                    DocumentInfo document,List<Passage> passages,List<Passage> comments,
                                    boolean commentAreaDetected,List<Perspective> perspectives,
                                    List<CommentInterpretation> commentInterpretations,String analysisStatus,
                                    String model,long inputTokens,long outputTokens,String verificationStatus,DocumentContext context) {}
    public record PerspectiveCompletion(List<Perspective> perspectives, String model, long inputTokens, long outputTokens,
                                        List<CommentInterpretation> commentInterpretations) {
        public PerspectiveCompletion(List<Perspective> perspectives,String model,long inputTokens,long outputTokens) {
            this(perspectives,model,inputTokens,outputTokens,List.of());
        }
        public PerspectiveCompletion { commentInterpretations=List.copyOf(commentInterpretations); }
    }
    public record Completion(Output output, String model, long inputTokens, long outputTokens) {}
}
