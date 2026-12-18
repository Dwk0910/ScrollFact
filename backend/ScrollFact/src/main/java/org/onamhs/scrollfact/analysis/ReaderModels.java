package org.onamhs.scrollfact.analysis;

import java.util.List;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

public final class ReaderModels {
    private ReaderModels() {}
    public record Evidence(String url, String quote) {}
    public record Check(String quote, String status, String reason, List<Evidence> evidence) {}
    public record Block(String id, String kind, String title, String summary, List<Check> checks) {}
    public record Entry(String blockId, String quote, String reason) {}
    public static final java.util.Set<String> STANCES=java.util.Set.of("support","oppose","skeptical","other","off_topic");
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public record Perspective(String label,List<Entry> entries,String stance,String target,String overview) {
        public Perspective(String label,List<Entry> entries){this(label,entries,null,null,null);}
        public Perspective(String label,List<Entry> entries,String stance,String target){this(label,entries,stance,target,null);}
        @com.fasterxml.jackson.annotation.JsonCreator(mode=com.fasterxml.jackson.annotation.JsonCreator.Mode.DELEGATING)
        public static Perspective read(com.fasterxml.jackson.databind.JsonNode node){
            if(!node.isObject()||!node.path("label").isTextual()||!node.path("entries").isArray())throw new IllegalArgumentException("Invalid perspective");
            var names=new java.util.HashSet<String>();node.fieldNames().forEachRemaining(names::add);
            if(!java.util.Set.of("label","entries","stance","target","overview").containsAll(names))throw new IllegalArgumentException("Unknown perspective field");
            var entries=new java.util.ArrayList<Entry>();
            for(var e:node.path("entries")){
                if(e.size()!=3||!e.path("blockId").isTextual()||!e.path("quote").isTextual()||!e.path("reason").isTextual())throw new IllegalArgumentException("Invalid perspective entry");
                entries.add(new Entry(e.path("blockId").asText(),e.path("quote").asText(),e.path("reason").asText()));
            }
            String stance=null,target=null;
            if(node.has("stance") || (node.has("target")&&!node.has("overview"))){
                if(!node.path("stance").isTextual()||!STANCES.contains(node.path("stance").asText())||!node.path("target").isTextual()||node.path("target").asText().isBlank()||node.path("target").asText().length()>160)throw new IllegalArgumentException("Invalid opinion axis");
                stance=node.path("stance").asText();target=node.path("target").asText();
            }
            String overview=null;
            if(node.has("overview")){
                if(!node.path("overview").isTextual()||node.path("overview").asText().isBlank()||node.path("overview").asText().length()>80||!node.path("target").isTextual()||node.path("target").asText().isBlank()||node.path("target").asText().length()>160)throw new IllegalArgumentException("Invalid overview category");
                overview=node.path("overview").asText();target=node.path("target").asText();
            }
            return new Perspective(node.path("label").asText(),List.copyOf(entries),stance,target,overview);
        }
    }
    public record Output(List<Block> blocks, List<Perspective> perspectives) {}
    public record Result(String schemaVersion, String kind, String analysisId, String snapshotId,
                         DocumentInfo document, long htmlBytes, List<Passage> passages,
                         List<Block> blocks, List<Perspective> perspectives, int excludedBlocks,
                         String model, long inputTokens, long outputTokens, List<Passage> comments, boolean commentAreaDetected, List<ImageResult> images, String verificationStatus, List<String> linkedSourceUrls) {}
    /** Original-source interpretations, not external verification or additional votes. */
    public record CommentInterpretation(String blockId,String target,String position,String reason,String qualification) {}
    /** Compact grouping already contains the checked position/reason; do not invent extra context. */
    static List<CommentInterpretation> compactInterpretations(List<Perspective> groups) {
        return groups.stream().flatMap(group->group.entries().stream().map(entry->
            new CommentInterpretation(entry.blockId(),"",group.label(),entry.reason(),""))).toList();
    }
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
