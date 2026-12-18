package org.onamhs.scrollfact.analysis;

import java.util.List;

public final class AnalysisModels {
    private AnalysisModels() {}
    public record Metadata(String snapshotId, String url, String title, long htmlBytes, String encoding, String mode) {
        public Metadata { if (mode == null) mode = "analysis"; }
        public Metadata(String snapshotId, String url, String title, long htmlBytes, String encoding) {
            this(snapshotId, url, title, htmlBytes, encoding, "analysis");
        }
    }
    public record SourceProgress(int completed, Integer total, int failed) {}
    public record JobView(String analysisId, String snapshotId, String status, String phase,
                          SourceProgress sources, String error, WorkProgress progress,
                          @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) JobFailure failure) {}
    public record DocumentInfo(String url, String title) {}
    public record Assessment(int score, String status, String summary) {}
    public record Reason(String title, String detail) {}
    public record SourceLink(String title, String publisher, String url) {}
    public record Section(String id, String selector, String title, String excerpt, int score,
                          String status, String summary, List<Reason> reasons, List<SourceLink> sources) {}
    public record Result(String schemaVersion, String analysisId, String snapshotId, DocumentInfo document,
                         Assessment overview, List<Section> sections) {}
    public record DiagnosticSource(String url, String title, int textCharacters, String failure) {}
    public record DiagnosticResult(String schemaVersion, String kind, String analysisId, String snapshotId,
                                   DocumentInfo document, long htmlBytes, List<Passage> passages,
                                   List<DiagnosticSource> sources) {}
    public record Passage(String id, String selector, String text) {}
    public record SourceList(String id,String kind,List<String> sourceIds,String precedingSourceId,
                             @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) String parentListId,
                             @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) List<List<String>> items) {
        public SourceList(String id,String kind,List<String> sourceIds,String precedingSourceId) {
            this(id,kind,sourceIds,precedingSourceId,"",List.of());
        }
        public SourceList(String id,String kind,List<String> sourceIds,String precedingSourceId,String parentListId) {
            this(id,kind,sourceIds,precedingSourceId,parentListId,List.of());
        }
        public SourceList {items=items==null?List.of():items.stream().map(List::copyOf).toList();sourceIds=List.copyOf(sourceIds);parentListId=parentListId==null?"":parentListId;}
    }
    /** Markup identifies a quoted span, not its speaker or whether the writer agrees. */
    public record SourceQuotation(String sourceId, String text) {}
    /** DOM cell order, not computed grid coordinates or verified semantic associations. */
    public record TableCell(List<String> sourceIds,boolean header,String scope,String rowSpan,String colSpan) {
        public TableCell {sourceIds=List.copyOf(sourceIds);}
    }
    public record SourceTable(String id,List<String> sourceIds,List<List<TableCell>> rows) {
        public SourceTable {sourceIds=List.copyOf(sourceIds);rows=rows.stream().map(List::copyOf).toList();}
    }
    public record SourceMarkup(String sourceId,String tag,String text,int start,int end) {}
    public record SourceReference(String sourceId,List<String> targetSourceIds,String label) {
        public SourceReference {targetSourceIds=List.copyOf(targetSourceIds);}
    }
    /** Authored dt/dd grouping only; it does not verify the meaning of either side. */
    public record SourceDefinition(List<String> termSourceIds,List<String> descriptionSourceIds) {
        public SourceDefinition {
            termSourceIds=termSourceIds==null?List.of():List.copyOf(termSourceIds);
            descriptionSourceIds=descriptionSourceIds==null?List.of():List.copyOf(descriptionSourceIds);
        }
        boolean retainedBy(java.util.Set<String> ids) {
            return !termSourceIds.isEmpty()&&!descriptionSourceIds.isEmpty()
                &&ids.containsAll(termSourceIds)&&ids.containsAll(descriptionSourceIds);
        }
    }
    public record SourceDefinitionList(String id,List<SourceDefinition> entries) {
        public SourceDefinitionList {entries=entries==null?List.of():List.copyOf(entries);}
    }
    public record DocumentContext(String publishedAt, java.util.Map<String,List<String>> headings,List<SourceList> lists,List<SourceQuotation> quotations,java.util.Map<String,String> sourceAuthors,@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) java.util.Map<String,String> commentParents,@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) List<SourceTable> tables,@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) List<SourceMarkup> markup,@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) List<SourceReference> references,@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) List<SourceDefinitionList> definitionLists) {
        public DocumentContext(String publishedAt,java.util.Map<String,List<String>> headings,List<SourceList> lists,List<SourceQuotation> quotations,java.util.Map<String,String> sourceAuthors,java.util.Map<String,String> commentParents,List<SourceTable> tables,List<SourceMarkup> markup,List<SourceReference> references){this(publishedAt,headings,lists,quotations,sourceAuthors,commentParents,tables,markup,references,List.of());}
        public DocumentContext(String publishedAt,java.util.Map<String,List<String>> headings,List<SourceList> lists,List<SourceQuotation> quotations,java.util.Map<String,String> sourceAuthors,java.util.Map<String,String> commentParents,List<SourceTable> tables,List<SourceMarkup> markup){this(publishedAt,headings,lists,quotations,sourceAuthors,commentParents,tables,markup,List.of());}
        public DocumentContext(String publishedAt,java.util.Map<String,List<String>> headings,List<SourceList> lists,List<SourceQuotation> quotations,java.util.Map<String,String> sourceAuthors,java.util.Map<String,String> commentParents,List<SourceTable> tables){this(publishedAt,headings,lists,quotations,sourceAuthors,commentParents,tables,List.of());}
        public DocumentContext(String publishedAt,java.util.Map<String,List<String>> headings,List<SourceList> lists,List<SourceQuotation> quotations,java.util.Map<String,String> sourceAuthors,java.util.Map<String,String> commentParents){this(publishedAt,headings,lists,quotations,sourceAuthors,commentParents,List.of());}
        public DocumentContext(String publishedAt,java.util.Map<String,List<String>> headings,List<SourceList> lists,List<SourceQuotation> quotations,java.util.Map<String,String> sourceAuthors){this(publishedAt,headings,lists,quotations,sourceAuthors,java.util.Map.of());}
        public DocumentContext(String publishedAt,java.util.Map<String,List<String>> headings,List<SourceList> lists,List<SourceQuotation> quotations){this(publishedAt,headings,lists,quotations,java.util.Map.of());}
        public DocumentContext(String publishedAt,java.util.Map<String,List<String>> headings,List<SourceList> lists){this(publishedAt,headings,lists,List.of());}
        public DocumentContext(String publishedAt,java.util.Map<String,List<String>> headings){this(publishedAt,headings,List.of());}
        public DocumentContext {
            definitionLists=definitionLists==null?List.of():List.copyOf(definitionLists);
            references=references==null?List.of():List.copyOf(references);
            markup=markup==null?List.of():List.copyOf(markup);
            tables=tables==null?List.of():List.copyOf(tables);
            publishedAt=publishedAt==null?"":publishedAt;
            var copy=new java.util.LinkedHashMap<String,List<String>>();
            if(headings!=null) headings.forEach((key,value)->copy.put(key,List.copyOf(value)));
            headings=java.util.Collections.unmodifiableMap(copy);
            lists=lists==null?List.of():List.copyOf(lists);
            quotations=quotations==null?List.of():List.copyOf(quotations);
            sourceAuthors=sourceAuthors==null?java.util.Map.of():java.util.Map.copyOf(sourceAuthors);
            commentParents=commentParents==null?java.util.Map.of():java.util.Map.copyOf(commentParents);
        }
        public DocumentContext forSourceIds(java.util.Set<String> ids) {
            var selectedHeadings = new java.util.LinkedHashMap<String,List<String>>();
            headings.forEach((id, value) -> { if (ids.contains(id)) selectedHeadings.put(id, value); });
            var retainedListIds = new java.util.HashSet<String>();
            lists.stream().filter(list -> list.sourceIds().stream().anyMatch(ids::contains)).forEach(list -> retainedListIds.add(list.id()));
            var selectedLists = lists.stream().map(list -> new SourceList(list.id(), list.kind(),
                list.sourceIds().stream().filter(ids::contains).toList(),
                ids.contains(list.precedingSourceId()) ? list.precedingSourceId() : "",
                retainedListIds.contains(list.parentListId()) ? list.parentListId() : "",
                list.items().stream().map(item -> item.stream().filter(ids::contains).toList()).filter(item -> !item.isEmpty()).toList()))
                .filter(list -> !list.sourceIds().isEmpty()).toList();
            var selectedAuthors=new java.util.LinkedHashMap<String,String>();
            sourceAuthors.forEach((id,name)->{if(ids.contains(id))selectedAuthors.put(id,name);});
            var selectedParents=new java.util.LinkedHashMap<String,String>();
            commentParents.forEach((child,parent)->{if(ids.contains(child)&&ids.contains(parent))selectedParents.put(child,parent);});
            return new DocumentContext(publishedAt, selectedHeadings, selectedLists,
                quotations.stream().filter(q -> ids.contains(q.sourceId())).toList(),selectedAuthors,selectedParents,
                tables.stream().filter(table -> !table.sourceIds().isEmpty() && ids.containsAll(table.sourceIds())).toList(),
                markup.stream().filter(mark -> ids.contains(mark.sourceId())).toList(),
                references.stream().filter(ref -> ids.contains(ref.sourceId())&&ids.containsAll(ref.targetSourceIds())).toList(),
                definitionLists.stream().map(list -> new SourceDefinitionList(list.id(),
                    list.entries().stream().filter(entry -> entry.retainedBy(ids)).toList()))
                    .filter(list -> !list.entries().isEmpty()).toList());
        }
        public static DocumentContext empty(){return new DocumentContext("",java.util.Map.of());}
    }
    public record ParsedPage(List<Passage> passages, List<String> sourceUrls, List<Passage> comments, boolean commentAreaDetected, List<ImageMaterial> images, DocumentContext context) {
        public ParsedPage(List<Passage> passages,List<String> sourceUrls,List<Passage> comments,boolean commentAreaDetected,List<ImageMaterial> images) {this(passages,sourceUrls,comments,commentAreaDetected,images,DocumentContext.empty());}
        public ParsedPage(List<Passage> passages, List<String> sourceUrls) { this(passages, sourceUrls, List.of(), false, List.of()); }
    }
    public record ImageMaterial(String id, String selector, String url, String caption) {}
    public record ImageInput(ImageMaterial material, String mimeType, String base64, String failure) {
        public boolean available() { return failure == null; }
    }
    public record ImageResult(String id, String selector, String url, String caption, boolean included, String failure) {}
    public record AiProgress(String stage, int attempt, int maxAttempts, long retryAt) {}
    public record WorkProgress(String stage, int paragraphs, int comments, boolean commentAreaDetected, int images, int imagesCompleted, int imagesFailed, int attempt, int maxAttempts, long retryAt,
                               @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) String operation) {
        public WorkProgress(String stage, int paragraphs, int comments, boolean commentAreaDetected, int images,
                            int imagesCompleted, int imagesFailed, int attempt, int maxAttempts, long retryAt) {
            this(stage, paragraphs, comments, commentAreaDetected, images, imagesCompleted, imagesFailed,
                attempt, maxAttempts, retryAt, null);
        }
        public WorkProgress ai(AiProgress p) {
            // Provider events describe activity within an operation, not a new top-level operation.
            String nextOperation = switch (p.stage()) {
                case "reading_body", "reading_context", "reading_sources", "reading_opinions", "reading_details" -> p.stage();
                default -> operation;
            };
            return new WorkProgress(p.stage(), paragraphs, comments, commentAreaDetected, images,
                imagesCompleted, imagesFailed, p.attempt(), p.maxAttempts(), p.retryAt(), nextOperation);
        }
    }
    public record SourceDocument(String url, String title, String publisher, String text, String failure) {
        public boolean available() { return failure == null; }
    }
    /** Internal delivery of completed, source-checked snapshots; never provider token fragments. */
    public interface OriginalUpdates {
        default void opinionsReady(ReaderModels.PerspectiveCompletion completion) {}
        default void overviewReady(String text) {}
        default void bodyReady(List<ReadingNarrative.Unit> units) {}
        default void contextReady(ContextGuard.Report report) {}
        /** Display-only answer prose; null stage clears it. Never a validated card. */
        default void contextDraft(String stage,String text) {}
    }
    public record EvaluationInput(DocumentInfo document, List<Passage> passages, List<SourceDocument> sources,
                                  @com.fasterxml.jackson.annotation.JsonIgnore List<ImageInput> images,
                                  @com.fasterxml.jackson.annotation.JsonIgnore java.util.function.Consumer<AiProgress> progress,
                                  @com.fasterxml.jackson.annotation.JsonIgnore DocumentContext context,
                                  @com.fasterxml.jackson.annotation.JsonIgnore java.util.function.Consumer<String> draft,
                                  @com.fasterxml.jackson.annotation.JsonIgnore OriginalUpdates updates,
                                  @com.fasterxml.jackson.annotation.JsonIgnore java.util.Set<String> reviewSourceIds,
                                  @com.fasterxml.jackson.annotation.JsonIgnore ReaderModels.PerspectiveCompletion previousOpinions) {
        public EvaluationInput(DocumentInfo document,List<Passage> passages,List<SourceDocument> sources,List<ImageInput> images,java.util.function.Consumer<AiProgress> progress,DocumentContext context,java.util.function.Consumer<String> draft,OriginalUpdates updates){this(document,passages,sources,images,progress,context,draft,updates,null,null);}
        public EvaluationInput(DocumentInfo document,List<Passage> passages,List<SourceDocument> sources,List<ImageInput> images,java.util.function.Consumer<AiProgress> progress,DocumentContext context,java.util.function.Consumer<String> draft) {this(document,passages,sources,images,progress,context,draft,null);}
        public EvaluationInput(DocumentInfo document,List<Passage> passages,List<SourceDocument> sources,List<ImageInput> images,java.util.function.Consumer<AiProgress> progress,DocumentContext context) {this(document,passages,sources,images,progress,context,null);}
        public EvaluationInput(DocumentInfo document,List<Passage> passages,List<SourceDocument> sources,List<ImageInput> images,java.util.function.Consumer<AiProgress> progress) {this(document,passages,sources,images,progress,DocumentContext.empty());}
        public EvaluationInput(DocumentInfo document, List<Passage> passages, List<SourceDocument> sources) { this(document, passages, sources, List.of(), p -> {}); }
    }
    public record EvaluatedSection(String id, String title, int score, String status, String summary,
                                   List<Reason> reasons, List<String> sourceUrls) {}
    public record Evaluation(Assessment overview, List<EvaluatedSection> sections) {}
}
