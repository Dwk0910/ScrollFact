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
    record Preview(List<ReadingNarrative.Unit> readingUnits) {}
    record Draft(long revision,String text) {}
    record StreamFrame(JobView job, Preview preview, Draft draft) {
        StreamFrame(JobView job,Preview preview){this(job,preview,null);}
    }
    private final ConcurrentMap<String,Draft> drafts=new ConcurrentHashMap<>();
    private synchronized void draft(String id,String text) {
        if(Thread.currentThread().isInterrupted() || terminal(find(id)))throw new CancellationException();
        drafts.compute(id,(key,previous)->new Draft(previous==null?1:previous.revision()+(text.isEmpty()?1:0),text));
    }
    private final ConcurrentMap<String, Preview> previews = new ConcurrentHashMap<>();
    private synchronized void preview(String id,List<ReadingNarrative.Unit> units) {
        if(Thread.currentThread().isInterrupted() || terminal(find(id))) throw new CancellationException();
        previews.put(id,new Preview(List.copyOf(units))); drafts.remove(id);
    }
    public synchronized StreamFrame frame(String id) {
        var job=get(id);
        return new StreamFrame(job, previews.get(id),drafts.get(id));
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
        try { workers.execute(task); }
        catch (RejectedExecutionException e) {
            running.remove(entity.id); repository.deleteById(entity.id);
            throw new ApiFailure(429, "queue_full", "분석 대기열이 가득 찼습니다. 잠시 후 다시 시도해 주세요.");
        }
        return view(entity);
    }
    public synchronized JobView get(String id) { return view(find(id)); }
    public synchronized com.fasterxml.jackson.databind.JsonNode result(String id) {
        var entity = find(id);
        if (!"completed".equals(entity.status)) throw new ApiFailure(409, "result_not_ready", "완료된 분석 결과가 아직 없습니다.");
        try { return mapper.readTree(entity.resultJson); }
        catch (Exception e) { throw new ApiFailure(500, "invalid_stored_result", "저장된 결과를 읽지 못했습니다."); }
    }
    public synchronized void delete(String id) {
        details.remove(id); previews.remove(id); drafts.remove(id);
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
    }
    private synchronized void fail(String id, ApiFailure failure) {
        drafts.remove(id);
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
                    var data = fetcher.fetchImage(image);
                    if (data.available() && imageBytes + data.base64().length() > 12_000_000) data = new ImageInput(image, "", "", "이번 요청의 전체 이미지 용량을 초과했어요");
                    if (data.available()) imageBytes += data.base64().length(); else imageFailures++;
                    imageInputs.add(data);
                }
                var allPassages = new ArrayList<>(page.passages()); allPassages.addAll(page.comments());
                for (var image : page.images()) allPassages.add(new Passage(image.id(), image.selector(), image.caption().isBlank() ? "본문 이미지" : image.caption()));
                details.put(id, new WorkProgress("requesting", page.passages().size(), page.comments().size(), page.commentAreaDetected(), page.images().size(), imageInputs.size(), imageFailures, 1, 1, 0));
                var evaluationInput = new EvaluationInput(new DocumentInfo(meta.url(), meta.title()), List.copyOf(allPassages), List.copyOf(documents), List.copyOf(imageInputs), event -> {
                    if (Thread.currentThread().isInterrupted()) throw new CancellationException();
                    details.computeIfPresent(id, (key, value) -> value.ai(event));
                }, page.context(),selectedOriginal==null?null:text->draft(id,text));
                if (selectedOriginal != null) {
                    var result=selectedOriginal.analyze(evaluationInput, units -> preview(id,units), sources);
                    complete(id,new OriginalContentAnalysis.Result("1.0","original",id,meta.snapshotId(),evaluationInput.document(),
                        meta.htmlBytes(),page.passages(),page.comments(),page.commentAreaDetected(),
                        imageInputs.stream().map(image -> new ImageResult(image.material().id(),image.material().selector(),image.material().url(),
                            image.material().caption().isBlank()?"본문 이미지":image.material().caption(),image.available(),image.failure())).toList(),
                        result.readingUnits(),result.sourceBlocks(),result.perspectives(),result.commentInterpretations(),
                        page.comments().isEmpty()?"no_comments":"analyzed","not_requested",page.context(),page.sourceUrls(),
                        result.stages(),result.inputTokens(),result.outputTokens(),result.contextGuard()));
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
        finally { pending.forEach(f -> f.cancel(true)); running.remove(id); org.slf4j.MDC.remove("analysisId"); }
    }
    @EventListener(ApplicationReadyEvent.class)
    public synchronized void recoverInterrupted() {
        for (var entity : repository.findAll()) if (!terminal(entity)) fail(entity.id, new ApiFailure(503, "server_restarted", "서버가 재시작되어 분석이 중단되었습니다. 다시 분석해 주세요."));
    }
    @Scheduled(fixedDelay = 30_000)
    public synchronized void expire() {
        long now = System.currentTimeMillis();
        for (var entity : repository.findAll()) {
            if (!terminal(entity) && now - entity.createdAt > Duration.ofMinutes(10).toMillis()) {
                fail(entity.id, new ApiFailure(504, "analysis_timeout", "분석 제한 시간 10분을 초과했습니다."));
                Future<?> task = running.remove(entity.id); if (task != null) task.cancel(true);
            } else if (entity.finishedAt != null && now - entity.finishedAt > Duration.ofMinutes(30).toMillis()) delete(entity.id);
        }
        workers.purge();
    }
    @PreDestroy public void shutdown() { workers.shutdownNow(); sources.shutdownNow(); }
}
