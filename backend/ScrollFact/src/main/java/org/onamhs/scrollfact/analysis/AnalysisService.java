package org.onamhs.scrollfact.analysis;

import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class AnalysisService {
    private final AnalysisRepository repository;
    private final AnalysisEvaluator evaluator;
    private final ActiveReader reader;
    private final HtmlParser parser;
    private final PublicSourceFetcher fetcher;
    private final ResultAssembler assembler;
    private final ObjectMapper mapper;
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(8));
    private final ExecutorService sources = Executors.newFixedThreadPool(4);
    record Preview(List<ReadingNarrative.Unit> readingUnits,long revision,DocumentInfo document,
                   List<Passage> passages,
                   @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.ALWAYS) ContextGuard.Report contextGuard, String overview) {
        Preview(List<ReadingNarrative.Unit> units,long revision,DocumentInfo document,List<Passage> passages,ContextGuard.Report guard){this(units,revision,document,passages,guard,"");}
        Preview(List<ReadingNarrative.Unit> units){this(units,1,null,List.of(),null);}
    }
    record Draft(long revision,String text) {}
    record ContextDraft(long revision,String stage,String text) {}
    record StreamFrame(JobView job, Preview preview, Draft draft,
                       @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.ALWAYS) ContextDraft contextDraft) {
        StreamFrame(JobView job,Preview preview){this(job,preview,null,null);}
        StreamFrame(JobView job,Preview preview,Draft draft){this(job,preview,draft,null);}
    }
    private final Set<String> originalJobs=ConcurrentHashMap.newKeySet();
    private final ConcurrentMap<String,Draft> drafts=new ConcurrentHashMap<>();
    private final ConcurrentMap<String,ContextDraft> contextDrafts=new ConcurrentHashMap<>();
    private final ConcurrentMap<String,Long> contextDraftRevisions=new ConcurrentHashMap<>();
    private synchronized void contextDraft(String id,String snapshotId,DocumentInfo document,List<Passage> body,String stage,String text) {
        var preview=previousPreview(id,snapshotId,document,body);
        if(stage==null){contextDrafts.remove(id);return;}
        if(!Set.of("context-inventory","context-graph","context-review","context-anchor","context-repair").contains(stage)
            ||text==null||text.length()>1_000_000)throw new IllegalArgumentException("Invalid context draft");
        // Context and overview run independently; the first prose must not wait
        // for another task to create a preview.
        if(preview==null)previews.put(id,new Preview(List.of(),1,document,body,null));
        var previous=contextDrafts.get(id);
        long revision=previous==null||text.isEmpty()||!stage.equals(previous.stage())
            ?contextDraftRevisions.merge(id,1L,Long::sum):previous.revision();
        contextDrafts.put(id,new ContextDraft(revision,stage,text));
    }
    private synchronized void draft(String id,String snapshotId,String text) {
        requireActive(id,snapshotId);
        // The body is complete. A delayed transport callback must not put an older
        // model draft above the already checked body or later context cards.
        var preview=previews.get(id);if(preview!=null&&!preview.readingUnits().isEmpty())return;
        drafts.compute(id,(key,previous)->new Draft(previous==null?1:previous.revision()+(text.isEmpty()?1:0),text));
    }
    private final ConcurrentMap<String, Preview> previews = new ConcurrentHashMap<>();
    OriginalUpdates updates(String id,String snapshotId,DocumentInfo document,List<Passage> passages) {
        var body=List.copyOf(ReadingNarrative.body(passages));
        return new OriginalUpdates() {
            @Override public void overviewReady(String text){previewOverview(id,snapshotId,document,body,text);}
            @Override public void bodyReady(List<ReadingNarrative.Unit> units){previewBody(id,snapshotId,document,body,units);}
            @Override public void contextReady(ContextGuard.Report report){previewContext(id,snapshotId,document,body,report);}
            @Override public void contextDraft(String stage,String text){AnalysisService.this.contextDraft(id,snapshotId,document,body,stage,text);}
        };
    }
    private void requireActive(String id,String snapshotId) {
        var entity=repository.findById(id).orElseThrow(CancellationException::new);
        if(Thread.currentThread().isInterrupted()||terminal(entity)||!Objects.equals(entity.snapshotId,snapshotId))
            throw new CancellationException();
    }
    private Preview previousPreview(String id,String snapshotId,DocumentInfo document,List<Passage> body) {
        requireActive(id,snapshotId);
        var previous=previews.get(id);
        if(previous!=null&&(!previous.document().equals(document)||!previous.passages().equals(body)))
            throw new CancellationException("Preview source snapshot changed");
        return previous;
    }
    private synchronized void previewOverview(String id,String snapshotId,DocumentInfo document,List<Passage> body,String text) {
        var previous=previousPreview(id,snapshotId,document,body);
        if(text==null||text.isBlank()||text.codePointCount(0,text.length())>350)throw new IllegalArgumentException("Invalid overview");
        previews.put(id,new Preview(previous==null?List.of():previous.readingUnits(),previous==null?1:previous.revision()+1,document,body,previous==null?null:previous.contextGuard(),text));
    }
    private synchronized void previewBody(String id,String snapshotId,DocumentInfo document,List<Passage> body,List<ReadingNarrative.Unit> units) {
        var previous=previousPreview(id,snapshotId,document,body);
        // One generation owns this job. The fallback callback after the narrative
        // returns is a duplicate; a different late body is never a replacement.
        if(previous!=null&&!previous.readingUnits().isEmpty())return;
        var drafts=units.stream().map(unit->new ReadingNarrative.Draft(
            unit.sourceIds().get(unit.sourceIds().size()-1),unit.title(),unit.paragraphs())).toList();
        var checked=ReadingNarrative.validate(drafts,body);
        var snapshots=new ArrayList<ReadingNarrative.Unit>();var ids=new HashSet<String>();
        for(int index=0;index<units.size();index++) {
            var unit=units.get(index);var validated=checked.get(index);
            if(unit.id()==null||unit.id().isBlank()||!ids.add(unit.id())||!unit.sourceIds().equals(validated.sourceIds())
                ||!unit.paragraphs().equals(validated.paragraphs()))
                throw new ReaderValidationFailure("PREVIEW_BODY_REFERENCE","/preview/readingUnits/"+index);
            snapshots.add(new ReadingNarrative.Unit(unit.id(),validated.sourceIds(),validated.title(),validated.paragraphs()));
        }
        previews.put(id,new Preview(List.copyOf(snapshots),previous==null?1:previous.revision()+1,document,body,
            previous==null?null:previous.contextGuard(),previous==null?"":previous.overview()));
        this.drafts.remove(id);
    }
    private synchronized void previewContext(String id,String snapshotId,DocumentInfo document,List<Passage> body,ContextGuard.Report report) {
        var previous=previousPreview(id,snapshotId,document,body);
        // Independent source-first inspection can arrive before the narrative.
        // The report is validated below against the original snapshot, not generated text.
        if(previous==null)previous=new Preview(List.of(),0,document,body,null);
        var input=new EvaluationInput(document,body,List.of());
        var checked=ContextGuard.readBatches(mapper.valueToTree(report.cards()),input);
        if(checked.rejected()!=0||checked.cards().size()!=report.cards().size()||report.rejected()<0
            ||!Set.of("not_analyzed","partial","completed").contains(report.status())
            ||("not_analyzed".equals(report.status())&&!checked.cards().isEmpty()))
            throw new ReaderValidationFailure("PREVIEW_CONTEXT_REFERENCE","/preview/contextGuard");
        ContextGuard.Coverage coverage=null;
        if(report.coverage()!=null) {
            var expected=new HashSet<>(ContextGuard.sourceIds(input));
            var reviewed=report.coverage().reviewedSourceIds();var unreviewed=report.coverage().unreviewedSourceIds();
            var distinct=new HashSet<>(reviewed);boolean valid=distinct.size()==reviewed.size();
            for(String source:unreviewed)valid&=distinct.add(source);
            if(!valid||!distinct.equals(expected)||!"model_review".equals(report.coverage().method())
                ||("completed".equals(report.status())&&!unreviewed.isEmpty()))
                throw new ReaderValidationFailure("PREVIEW_CONTEXT_COVERAGE","/preview/contextGuard/coverage");
            coverage=new ContextGuard.Coverage(report.coverage().method(),List.copyOf(reviewed),List.copyOf(unreviewed));
        }
        // The internal inventory contains all proposals and diagnostics. The live
        // preview needs only the public checked cards and honest coverage state.
        var next=new ContextGuard.Report(report.status(),checked.cards(),report.rejected(),coverage,null);
        var old=previous.contextGuard();
        if(old!=null) {
            if(old.equals(next))return;
            // A repair can resolve a rejected/uncertain candidate. That count is a current
            // result statistic, not a revision clock. Preserve cards and reviewed coverage
            // below, but do not block a newer result merely because rejection decreased.
            if(!next.cards().containsAll(old.cards()))return;
            if(old.coverage()!=null&&(next.coverage()==null||!next.coverage().reviewedSourceIds().containsAll(old.coverage().reviewedSourceIds())))return;
            if("completed".equals(old.status())&&!"completed".equals(next.status()))return;
        }
        previews.put(id,new Preview(previous.readingUnits(),previous.revision()+1,document,body,next,previous.overview()));
        contextDrafts.remove(id);
        drafts.remove(id);
    }
    public synchronized StreamFrame frame(String id) {
        var job=get(id);
        return new StreamFrame(job, previews.get(id),drafts.get(id),contextDrafts.get(id));
    }
    private final ConcurrentMap<String, WorkProgress> details = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Future<?>> running = new ConcurrentHashMap<>();
    public AnalysisService(AnalysisRepository repository, AnalysisEvaluator evaluator, HtmlParser parser,
                           PublicSourceFetcher fetcher, ResultAssembler assembler, ObjectMapper mapper, ActiveReader reader) {
        this.repository = repository; this.evaluator = evaluator; this.parser = parser;
        this.reader = reader;
        this.fetcher = fetcher; this.assembler = assembler; this.mapper = mapper;
    }
    public synchronized JobView create(UploadReader.Input input) {
        var meta = input.metadata();
        var existing = repository.findBySnapshotId(meta.snapshotId());
        if (existing.isPresent()) {
            if (!existing.get().digest.equals(input.digest())) throw new ApiFailure(409, "idempotency_conflict", "같은 snapshotId에 다른 페이지 내용이 전달되었습니다.");
            return view(existing.get());
        }
        if ("reader".equals(meta.mode()) && !reader.configured()) throw new ApiFailure(503, "reader_unconfigured", "서버에 선택한 AI 제공자의 API 키와 모델을 설정해 주세요.");
        if ("analysis".equals(meta.mode()) && !evaluator.configured()) throw new ApiFailure(503, "evaluator_unconfigured", "AI 분석기가 아직 연결되지 않았습니다. 서버의 분석 제공자를 설정해 주세요.");
        var selectedNarrative = "narrative".equals(meta.mode()) ? reader.snapshotNarrative() : null;
        var selectedPerspectives = "perspectives".equals(meta.mode()) ? reader.snapshotPerspectives() : null;
        var selectedOriginal = "original".equals(meta.mode()) ? reader.snapshotOriginal() : null;
        if (repository.count() >= 1000) throw new ApiFailure(429, "capacity_exceeded", "보관 중인 분석이 많습니다. 잠시 후 다시 시도해 주세요.");
        var entity = new AnalysisEntity();
        entity.id = UUID.randomUUID().toString(); entity.snapshotId = meta.snapshotId(); entity.digest = input.digest();
        entity.status = "queued"; entity.phase = "queued"; entity.createdAt = System.currentTimeMillis();
        repository.saveAndFlush(entity);
        // Register before execution so a very fast worker cannot leave a completed Future in the map.
        var selectedReader = reader.snapshot();
        var task = new FutureTask<Void>(() -> { process(entity.id, input, selectedReader, selectedNarrative,selectedPerspectives,selectedOriginal); return null; });
        running.put(entity.id, task);
        if(selectedOriginal!=null)originalJobs.add(entity.id);
        try { workers.execute(task); }
        catch (RejectedExecutionException e) {
            running.remove(entity.id); originalJobs.remove(entity.id); repository.deleteById(entity.id);
            throw new ApiFailure(429, "queue_full", "분석 대기열이 가득 찼습니다. 잠시 후 다시 시도해 주세요.");
        }
        return view(entity);
    }
    public synchronized JobView get(String id) { return view(find(id)); }
    public synchronized com.fasterxml.jackson.databind.JsonNode result(String id) {
        var entity = find(id);
        if (!"completed".equals(entity.status)) throw new ApiFailure(409, "result_not_ready", "완료된 분석 결과가 아직 없습니다.");
        try {
            var result=mapper.readTree(entity.resultJson);
            if("original".equals(result.path("kind").asText())&&"analyzed".equals(result.path("opinionStatus").asText())
                &&result.path("commentInterpretations").isArray()&&result.path("commentInterpretations").isEmpty())
                return mapper.valueToTree(mapper.treeToValue(result,OriginalContentAnalysis.Result.class));
            return result;
        }
        catch (Exception e) { throw new ApiFailure(500, "invalid_stored_result", "저장된 결과를 읽지 못했습니다."); }
    }
    private final Set<String> recovering=ConcurrentHashMap.newKeySet();
    public com.fasterxml.jackson.databind.JsonNode retry(String id) {
        OriginalContentAnalysis.Result previous;String previousJson;
        synchronized(this) {
            var entity=find(id);
            if(!"completed".equals(entity.status))throw new ApiFailure(409,"result_not_ready","진행 중인 분석은 완료 후 이어서 복구할 수 있어요.");
            previousJson=entity.resultJson;
            try {previous=mapper.readValue(previousJson,OriginalContentAnalysis.Result.class);}
            catch(Exception e){throw new ApiFailure(422,"recovery_unsupported","이 분석은 부분 복구를 지원하지 않아요.");}
            if(!"original".equals(previous.kind())||!"selective".equals(previous.readingMode()))throw new ApiFailure(422,"recovery_unsupported","원문 맥락 분석에서만 부분 복구를 지원해요.");
            if(!recovering.add(id))throw new ApiFailure(409,"recovery_running","미완료 부분을 이미 복구 중이에요.");
        }
        try {
            var repaired=reader.snapshotRecovery().recover(previous,sources);
            synchronized(this) {
                var entity=find(id);
                if(!Objects.equals(entity.resultJson,previousJson))throw new ApiFailure(409,"recovery_superseded","새 결과가 있어 이전 복구를 적용하지 않았어요.");
                entity.resultJson=mapper.writeValueAsString(repaired);repository.saveAndFlush(entity);
                return mapper.valueToTree(repaired);
            }
        }catch(ApiFailure failure){throw failure;}
        catch(InterruptedException failure){Thread.currentThread().interrupt();throw new ApiFailure(503,"recovery_cancelled","복구를 중단했어요. 완료된 결과는 유지해요.");}
        catch(Exception failure){throw new ApiFailure(502,"recovery_incomplete","남은 분석을 마치지 못했어요. 완료된 결과는 유지해요.");}
        finally{recovering.remove(id);}
    }
    public synchronized void delete(String id) {
        originalJobs.remove(id);
        details.remove(id); previews.remove(id); drafts.remove(id);contextDrafts.remove(id);contextDraftRevisions.remove(id);
        Future<?> task = running.remove(id);
        if (task != null) task.cancel(true);
        workers.purge();
        repository.findById(id).ifPresent(repository::delete);
    }
    private AnalysisEntity find(String id) { return repository.findById(id).orElseThrow(() -> new ApiFailure(404, "analysis_not_found", "분석이 없거나 만료되었습니다.")); }
    private JobView view(AnalysisEntity entity) {
        SourceProgress progress = entity.totalSources == null ? null : new SourceProgress(entity.completedSources, entity.totalSources, entity.failedSources);
        return new JobView(entity.id, entity.snapshotId, entity.status, entity.phase, progress, entity.error, details.get(entity.id), failureDetails(entity));
    }
    private JobFailure failureDetails(AnalysisEntity entity) {
        if (entity.failureJson == null) return null; // Existing stored jobs predate structured failures.
        try { return mapper.readValue(entity.failureJson, JobFailure.class); }
        catch (Exception ignored) { return null; } // Keep the legacy error readable even if metadata is corrupt.
    }
    private synchronized void progress(String id, String phase, Integer total, int completed, int failed) {
        var entity = find(id);
        if (Thread.currentThread().isInterrupted() || terminal(entity)) throw new CancellationException();
        entity.status = "running"; entity.phase = phase;
        entity.totalSources = total; entity.completedSources = completed; entity.failedSources = failed;
        repository.saveAndFlush(entity);
    }
    private synchronized void complete(String id, Object result) throws Exception {
        var entity = find(id);
        if (Thread.currentThread().isInterrupted() || terminal(entity)) throw new CancellationException();
        entity.resultJson = mapper.writeValueAsString(result); entity.status = "completed"; entity.phase = null;
        entity.finishedAt = System.currentTimeMillis(); repository.saveAndFlush(entity);
        drafts.remove(id);contextDrafts.remove(id);contextDraftRevisions.remove(id);
    }
    private synchronized void fail(String id, ApiFailure failure) {
        drafts.remove(id);
        contextDrafts.remove(id);contextDraftRevisions.remove(id);
        repository.findById(id).ifPresent(entity -> {
            if (terminal(entity)) return;
            entity.status = "failed"; entity.phase = null; entity.error = failure.getMessage();
            try { entity.failureJson = mapper.writeValueAsString(JobFailure.from(failure)); }
            catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
            entity.finishedAt = System.currentTimeMillis(); repository.saveAndFlush(entity);
        });
    }
    private static boolean terminal(AnalysisEntity e) { return "completed".equals(e.status) || "failed".equals(e.status); }
    private void process(String id, UploadReader.Input input, ActiveReader.RequestReader selectedReader, ActiveReader.NarrativeReader selectedNarrative, ActiveReader.PerspectiveReader selectedPerspectives, OriginalContentAnalysis selectedOriginal) {
        org.slf4j.MDC.put("analysisId", id);
        var pending = new ArrayList<Future<SourceDocument>>();
        try {
            progress(id, "extracting", null, 0, 0);
            boolean originalOnly = Set.of("reader", "narrative", "perspectives", "original").contains(input.metadata().mode());
            ParsedPage page = originalOnly ? parser.parseOriginal(input.html(), input.metadata().url())
                : parser.parse(input.html(), input.metadata().url());
            details.put(id, new WorkProgress(originalOnly ? "extracting" : "sources", page.passages().size(), page.comments().size(), page.commentAreaDetected(), page.images().size(), 0, 0, 0, 0, 0));
            if (!originalOnly) progress(id, "checking_sources", page.sourceUrls().size(), 0, 0);
            var completion = new ExecutorCompletionService<SourceDocument>(sources);
            if (!originalOnly)
                for (String url : page.sourceUrls()) pending.add(completion.submit(() -> fetcher.fetch(url)));
            var documents = new ArrayList<SourceDocument>();
            int failed = 0;
            for (int i = 0; i < pending.size(); i++) {
                var document = completion.take().get(); documents.add(document);
                if (!document.available()) failed++;
                progress(id, "checking_sources", pending.size(), i + 1, failed);
            }
            documents.sort(Comparator.comparing(SourceDocument::url));
            var meta = input.metadata();
            if ("diagnostic".equals(meta.mode())) {
                complete(id, new DiagnosticResult("1.0", "diagnostic", id, meta.snapshotId(),
                    new DocumentInfo(meta.url(), meta.title()), meta.htmlBytes(), page.passages(),
                    documents.stream().map(d -> new DiagnosticSource(d.url(), d.title(),
                        d.text() == null ? 0 : d.text().length(), d.failure())).toList()));
                return;
            }
            progress(id, "summarizing", originalOnly ? null : pending.size(), pending.size(), failed);
            if ("perspectives".equals(meta.mode())) {
                var allText=new ArrayList<>(page.passages());allText.addAll(page.comments());
                var evaluationInput=new EvaluationInput(new DocumentInfo(meta.url(),meta.title()),List.copyOf(allText),List.of(),List.of(),event->{
                    if(Thread.currentThread().isInterrupted()) throw new CancellationException();
                    details.computeIfPresent(id,(key,value)->value.ai(event));
                },page.context());
                var result=page.comments().isEmpty()
                    ? new ReaderModels.PerspectiveCompletion(List.of(),"",0,0)
                    : selectedPerspectives.analyze(evaluationInput);
                complete(id,new ReaderModels.PerspectiveResult("1.0","perspectives",id,meta.snapshotId(),evaluationInput.document(),
                    page.passages(),page.comments(),page.commentAreaDetected(),result.perspectives(),result.commentInterpretations(),
                    page.comments().isEmpty()?"no_comments":"analyzed",result.model(),result.inputTokens(),result.outputTokens(),"not_requested",page.context()));
                return;
            }
            if ("narrative".equals(meta.mode())) {
                var evaluationInput = new EvaluationInput(new DocumentInfo(meta.url(), meta.title()), page.passages(), List.copyOf(documents), List.of(), event -> {
                    if (Thread.currentThread().isInterrupted()) throw new CancellationException();
                    details.computeIfPresent(id, (key, value) -> value.ai(event));
                },page.context());
                var narrative = selectedNarrative.analyze(evaluationInput);
                complete(id, new ReadingNarrative.Result("1.0", "narrative", id, meta.snapshotId(), evaluationInput.document(),
                    meta.htmlBytes(), page.passages(), narrative.readingUnits(), narrative.model(), narrative.inputTokens(), narrative.outputTokens(),
                    new ReadingNarrative.Scope("body_text", page.comments().size(), page.images().size(), "not_requested"),page.context(),page.sourceUrls()));
                return;
            }
            if ("reader".equals(meta.mode()) || "original".equals(meta.mode())) {
                var imageInputs = new ArrayList<ImageInput>();
                int imageBytes = 0, imageFailures = 0;
                for (var image : page.images()) {
                    if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                    details.put(id, new WorkProgress("images", page.passages().size(), page.comments().size(), page.commentAreaDetected(), page.images().size(), imageInputs.size(), imageFailures, 0, 0, 0));
                    var data = selectedOriginal!=null&&!selectedOriginal.supportsImages()?new ImageInput(image,"","","현재 Groq 모델은 이미지 입력을 지원하지 않아 캡션만 분석했어요."):fetcher.fetchImage(image);
                    if (data.available() && imageBytes + data.base64().length() > 12_000_000) data = new ImageInput(image, "", "", "이번 요청의 전체 이미지 용량을 초과했어요");
                    if (data.available()) imageBytes += data.base64().length(); else imageFailures++;
                    imageInputs.add(data);
                }
                var allPassages = new ArrayList<>(page.passages()); allPassages.addAll(page.comments());
                for (var image : page.images()) allPassages.add(new Passage(image.id(), image.selector(), image.caption().isBlank() ? "본문 이미지" : image.caption()));
                details.put(id, new WorkProgress("requesting", page.passages().size(), page.comments().size(), page.commentAreaDetected(), page.images().size(), imageInputs.size(), imageFailures, 1, 1, 0));
                var documentInfo=new DocumentInfo(meta.url(),meta.title());
                var originalUpdates=selectedOriginal==null?null:updates(id,meta.snapshotId(),documentInfo,page.passages());
                var evaluationInput = new EvaluationInput(documentInfo, List.copyOf(allPassages), List.copyOf(documents), List.copyOf(imageInputs), event -> {
                    if (Thread.currentThread().isInterrupted()) throw new CancellationException();
                    details.computeIfPresent(id, (key, value) -> value.ai(event));
                }, page.context(),selectedOriginal==null?null:text->draft(id,meta.snapshotId(),text),originalUpdates);
                if (selectedOriginal != null) {
                    // Parsed source is usable immediately, even if the provider is rate limited.
                    originalUpdates.contextReady(ContextGuard.reviewUnavailable(evaluationInput));
                    // Include time already spent queued/extracting, leaving room to serialize the result.
                    long remaining=28_000-(System.currentTimeMillis()-find(id).createdAt);
                    var result=selectedOriginal.analyze(evaluationInput,originalUpdates::bodyReady,sources,remaining);
                    complete(id,new OriginalContentAnalysis.Result("1.0","original",id,meta.snapshotId(),evaluationInput.document(),
                        meta.htmlBytes(),page.passages(),page.comments(),page.commentAreaDetected(),
                        imageInputs.stream().map(image -> new ImageResult(image.material().id(),image.material().selector(),image.material().url(),
                            image.material().caption().isBlank()?"본문 이미지":image.material().caption(),image.available(),image.failure())).toList(),
                        result.readingUnits(),result.sourceBlocks(),result.perspectives(),result.commentInterpretations(),
                        OriginalContentAnalysis.opinionStatus(page.comments().size(),result.perspectives()),"not_requested",page.context(),page.sourceUrls(),
                        result.stages(),result.inputTokens(),result.outputTokens(),result.contextGuard(),result.overview(),selectedOriginal.selective()?"selective":"narrative",result.issues()));
                    return;
                }
                var completionResult = selectedReader.analyze(evaluationInput);
                ReaderContract.validate(completionResult.output(), evaluationInput);
                var output = ReaderContract.preserveParagraphs(completionResult.output(), evaluationInput);
                complete(id, new ReaderModels.Result("2.0", "reader", id, meta.snapshotId(), new DocumentInfo(meta.url(), meta.title()),
                    meta.htmlBytes(), page.passages(), output.blocks(), output.perspectives(), 0,
                    completionResult.model(), completionResult.inputTokens(), completionResult.outputTokens(), page.comments(), page.commentAreaDetected(),
                    imageInputs.stream().map(image -> new ImageResult(image.material().id(), image.material().selector(), image.material().url(), image.material().caption().isBlank() ? "본문 이미지" : image.material().caption(), image.available(), image.failure())).toList(), "not_requested", page.sourceUrls()));
                return;
            }
            Evaluation evaluation = evaluator.evaluate(new EvaluationInput(new DocumentInfo(meta.url(), meta.title()), page.passages(), List.copyOf(documents)));
            complete(id, assembler.assemble(id, meta, page, documents, evaluation));
        } catch (InterruptedException | CancellationException e) { Thread.currentThread().interrupt(); }
        catch (ApiFailure e) {
            if (e instanceof ReaderValidationFailure v) {
                org.slf4j.LoggerFactory.getLogger(AnalysisService.class).warn(
                    "AI validation failed job={} errorId={} stage=output_validation reason={} location={}", id, v.errorId, v.reason, v.location);
            } else {
                org.slf4j.LoggerFactory.getLogger(AnalysisService.class).warn("Analysis failed job={} code={} http={}", id, e.code, e.status);
            }
            fail(id, e);
        }
        catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(AnalysisService.class).error("Analysis failed job={} stage=internal exceptionType={}", id, e.getClass().getSimpleName());
            fail(id, new ApiFailure(500, "internal_error", "분석 중 내부 오류가 발생했습니다. 오류 번호 " + id + "로 서버 로그를 확인해 주세요."));
        }
        finally { pending.forEach(f -> f.cancel(true)); running.remove(id); originalJobs.remove(id); org.slf4j.MDC.remove("analysisId"); }
    }
    @EventListener(ApplicationReadyEvent.class)
    public synchronized void recoverInterrupted() {
        for (var entity : repository.findAll()) if (!terminal(entity)) fail(entity.id, new ApiFailure(503, "server_restarted", "서버가 재시작되어 분석이 중단되었습니다. 다시 분석해 주세요."));
    }
    @Scheduled(fixedDelay = 1_000)
    public synchronized void expire() {
        long now = System.currentTimeMillis();
        for (var entity : repository.findAll()) {
            if (!terminal(entity) && now - entity.createdAt > (originalJobs.contains(entity.id)?29_000:Duration.ofMinutes(10).toMillis())) {
                fail(entity.id, new ApiFailure(504, "analysis_timeout", originalJobs.contains(entity.id)?"분석 대기 시간이 길어져 중단했어요. 받은 내용은 화면에 남겨 뒀어요.":"분석 제한 시간 10분을 초과했습니다."));
                Future<?> task = running.remove(entity.id); if (task != null) task.cancel(true);
            } else if (entity.finishedAt != null && now - entity.finishedAt > Duration.ofMinutes(30).toMillis()) delete(entity.id);
        }
        workers.purge();
    }
    @PreDestroy public void shutdown() { workers.shutdownNow(); sources.shutdownNow(); }
}
