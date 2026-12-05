package org.onamhs.scrollfact.analysis;

import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AnalysisApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired AnalysisRepository repository;
    @Autowired AnalysisService service;
    @MockitoBean AnalysisEvaluator evaluator;
    @MockitoBean OpenAiReader reader;
    @MockitoBean PublicSourceFetcher fetcher;
    private static final String HTML = "<html><body><nav><p>메뉴</p></nav><article><p>검증할 주장 <a href='https://evidence.example/report'>출처</a></p><p>두 번째 문단 <a href='https://evidence.example/report#part'>같은 출처</a></p></article></body></html>";
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) throws Exception {
        String db = Files.createTempDirectory("scrollfact-api-test-").resolve("test.db").toString();
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + db);
    }
    @BeforeEach void setup() throws Exception {
        when(evaluator.configured()).thenReturn(true);
        when(evaluator.evaluate(any())).thenAnswer(invocation -> evaluation(invocation.getArgument(0)));
        when(fetcher.fetch(anyString())).thenAnswer(invocation -> new SourceDocument(invocation.getArgument(0), "실제 출처", "evidence.example", "검증에 사용할 근거", null));
    }
    private Evaluation evaluation(EvaluationInput input) {
        return new Evaluation(new Assessment(78, "good", "종합 판단"), input.passages().stream().map(p ->
            new EvaluatedSection(p.id(), "문단 제목", 78, "good", "근거와 비교한 판단",
                List.of(new Reason("검증 이유", "테스트 분석기에서 반환한 근거")),
                input.sources().stream().filter(SourceDocument::available).map(SourceDocument::url).toList())).toList());
    }
    private JsonNode create(String snapshot, String html) throws Exception {
        return create(snapshot, html, "analysis");
    }
    private JsonNode create(String snapshot, String html, String mode) throws Exception {
        byte[] raw = html.getBytes(StandardCharsets.UTF_8);
        var metadata = new Metadata(snapshot, "https://article.example/post", "한글 제목", raw.length, "gzip", mode);
        var result = mvc.perform(multipart("/v1/analyses")
            .file(new MockMultipartFile("metadata", "metadata.json", "application/json", mapper.writeValueAsBytes(metadata)))
            .file(new MockMultipartFile("document", "document.html.gz", "application/gzip", gzip(raw)))
            .header("Idempotency-Key", snapshot))
            .andExpect(status().isAccepted()).andExpect(header().exists("Location"))
            .andExpect(header().string("Cache-Control", "no-store")).andReturn();
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }
    private JsonNode waitFor(String id, String status) throws Exception {
        for (int i = 0; i < 100; i++) {
            JsonNode value = mapper.readTree(mvc.perform(get("/v1/analyses/" + id)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
            if (value.path("status").asText().equals(status)) return value;
            Thread.sleep(30);
        }
        throw new AssertionError("Analysis never reached " + status);
    }
    @Test void readerModePreservesEveryParagraphEvenIfAiCallsItAuxiliary() throws Exception {
        when(reader.configured()).thenReturn(true);
        when(reader.analyze(any())).thenAnswer(invocation -> {
            EvaluationInput input = invocation.getArgument(0);
            var blocks = List.of(new ReaderModels.Block(input.passages().get(0).id(), "auxiliary", "", "", List.of()),
                new ReaderModels.Block(input.passages().get(1).id(), "body", "본문 제목", "문단 해설", List.of()));
            return new ReaderModels.Completion(new ReaderModels.Output(blocks, List.of()), "test-model", 123, 45);
        });
        String id = create(UUID.randomUUID().toString(), HTML, "reader").path("analysisId").asText();
        waitFor(id, "completed");
        mvc.perform(get("/v1/analyses/" + id + "/result")).andExpect(status().isOk())
            .andExpect(jsonPath("$.kind").value("reader")).andExpect(jsonPath("$.schemaVersion").value("2.0"))
            .andExpect(jsonPath("$.passages.length()").value(2)).andExpect(jsonPath("$.excludedBlocks").value(0))
            .andExpect(jsonPath("$.passages[0].selector").value("html > body > article > p:nth-of-type(1)"))
            .andExpect(jsonPath("$.blocks[0].title").value("원문 보존 · AI 해설 없음"))
            .andExpect(jsonPath("$.blocks[1].summary").value("문단 해설"))
            .andExpect(jsonPath("$.inputTokens").value(123)).andExpect(jsonPath("$.overview").doesNotExist());
        verify(evaluator, never()).evaluate(any());
    }

    @Test void createsPollsAndReadsResultWithDeduplicatedSources() throws Exception {
        String snapshot = UUID.randomUUID().toString();
        JsonNode created = create(snapshot, HTML);
        String id = created.path("analysisId").asText();
        JsonNode completed = waitFor(id, "completed");
        assertThat(completed.has("result")).isFalse();
        assertThat(completed.path("sources").path("total").asInt()).isEqualTo(1);
        mvc.perform(get("/v1/analyses/" + id + "/result")).andExpect(status().isOk())
            .andExpect(jsonPath("$.snapshotId").value(snapshot)).andExpect(jsonPath("$.sections.length()").value(2))
            .andExpect(jsonPath("$.sections[0].selector").value("html > body > article > p:nth-of-type(1)"))
            .andExpect(jsonPath("$.sections[0].sources[0].url").value("https://evidence.example/report"));
        verify(fetcher, times(1)).fetch("https://evidence.example/report");
    }
    @Test void sameKeyReusesJobAndChangedContentConflicts() throws Exception {
        String snapshot = UUID.randomUUID().toString();
        String id = create(snapshot, HTML).path("analysisId").asText();
        waitFor(id, "completed");
        assertThat(create(snapshot, HTML).path("analysisId").asText()).isEqualTo(id);
        byte[] raw = "<p>다른 내용</p>".getBytes(StandardCharsets.UTF_8);
        mvc.perform(multipart("/v1/analyses")
            .file(new MockMultipartFile("metadata", "m.json", "application/json", mapper.writeValueAsBytes(new Metadata(snapshot, "https://article.example/post", "한글 제목", raw.length, "gzip"))))
            .file(new MockMultipartFile("document", "d.gz", "application/gzip", gzip(raw))).header("Idempotency-Key", snapshot))
            .andExpect(status().isConflict()).andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("idempotency_conflict"));
    }
    @Test void pendingResultIsConflictAndDeleteCancelsAndRemovesResource() throws Exception {
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        doAnswer(invocation -> { entered.countDown(); release.await(); return evaluation(invocation.getArgument(0)); }).when(evaluator).evaluate(any());
        String id = create(UUID.randomUUID().toString(), HTML).path("analysisId").asText();
        try {
            assertThat(entered.await(3, TimeUnit.SECONDS)).isTrue();
            mvc.perform(get("/v1/analyses/" + id + "/result")).andExpect(status().isConflict());
            mvc.perform(delete("/v1/analyses/" + id)).andExpect(status().isNoContent());
            mvc.perform(delete("/v1/analyses/" + id)).andExpect(status().isNoContent());
            mvc.perform(get("/v1/analyses/" + id)).andExpect(status().isNotFound());
        } finally { release.countDown(); }
    }
    @Test void readerPublishesRealMaterialCountsAndRetryProgressWithSeparateCommentAnchors() throws Exception {
        var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        when(reader.configured()).thenReturn(true);
        when(fetcher.fetchImage(any())).thenAnswer(invocation->new ImageInput(invocation.getArgument(0),"image/png","aW1hZ2U=",null));
        when(reader.analyze(any())).thenAnswer(invocation->{
            EvaluationInput in=invocation.getArgument(0);
            in.progress().accept(new AiProgress("retry_wait",2,6,System.currentTimeMillis()+2000));entered.countDown();release.await();
            var blocks=in.passages().stream().map(p->new ReaderModels.Block(p.id(),p.id().startsWith("comment-")?"opinion":"body","제목","해설",List.of())).toList();
            var entries = in.passages().stream().filter(p -> p.id().startsWith("comment-")).map(p ->
                new ReaderModels.Entry(p.id(), p.text(), "이유가 명시되지 않았습니다.")).toList();
            return new ReaderModels.Completion(new ReaderModels.Output(blocks,
                List.of(new ReaderModels.Perspective("실제 댓글", entries))),"test-model",10,20);
        });
        String html="<article><p>원문</p><img src='https://example.org/chart.png' alt='차트 설명'></article><div class='comments'><div data-comment-id='a'><div data-comment-body>실제 댓글</div></div></div>";
        String id=create(UUID.randomUUID().toString(),html,"reader").path("analysisId").asText();
        try {
            assertThat(entered.await(3,TimeUnit.SECONDS)).isTrue();
            mvc.perform(get("/v1/analyses/"+id)).andExpect(jsonPath("$.progress.stage").value("retry_wait"))
                .andExpect(jsonPath("$.progress.attempt").value(2)).andExpect(jsonPath("$.progress.comments").value(1))
                .andExpect(jsonPath("$.progress.imagesCompleted").value(1)).andExpect(jsonPath("$.sources").doesNotExist());
        } finally {release.countDown();}
        waitFor(id,"completed");
        mvc.perform(get("/v1/analyses/"+id+"/result")).andExpect(jsonPath("$.passages.length()").value(1))
            .andExpect(jsonPath("$.comments.length()").value(1)).andExpect(jsonPath("$.comments[0].text").value("실제 댓글"))
            .andExpect(jsonPath("$.images[0].included").value(true)).andExpect(jsonPath("$.blocks.length()").value(3));
    }
    @Test void unconfiguredEvaluatorReturns503WithoutFabricatingResults() throws Exception {
        when(evaluator.configured()).thenReturn(false);
        String id = UUID.randomUUID().toString(); byte[] raw = HTML.getBytes(StandardCharsets.UTF_8);
        mvc.perform(multipart("/v1/analyses")
            .file(new MockMultipartFile("metadata", "m.json", "application/json", mapper.writeValueAsBytes(new Metadata(id, "https://example.com", "제목", raw.length, "gzip"))))
            .file(new MockMultipartFile("document", "d.gz", "application/gzip", gzip(raw))).header("Idempotency-Key", id))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("evaluator_unconfigured"));
        assertThat(repository.findBySnapshotId(id)).isEmpty();
    }
    @Test void invalidEvaluationFailsInsteadOfPublishingInventedCitations() throws Exception {
        doAnswer(invocation -> {
            EvaluationInput input = invocation.getArgument(0);
            return new Evaluation(new Assessment(78, "good", "요약"), input.passages().stream().map(p -> new EvaluatedSection(p.id(), "제목", 78, "good", "요약", List.of(), List.of("https://invented.example"))).toList());
        }).when(evaluator).evaluate(any());
        String id = create(UUID.randomUUID().toString(), HTML).path("analysisId").asText();
        JsonNode job = waitFor(id, "failed");
        assertThat(job.path("error").asText()).contains("형식");
        mvc.perform(get("/v1/analyses/" + id + "/result")).andExpect(status().isConflict());
    }
    @Test void providerStatusAndRecoveryAreStoredWithoutParsingHumanMessage() throws Exception {
        doThrow(new ApiFailure(502,"provider_failed","안내 문구",429)).when(evaluator).evaluate(any());
        String id = create(UUID.randomUUID().toString(), HTML).path("analysisId").asText();
        var job = waitFor(id,"failed");
        assertThat(job.path("failure").path("code").asText()).isEqualTo("provider_failed");
        assertThat(job.path("failure").path("httpStatus").asInt()).isEqualTo(502);
        assertThat(job.path("failure").path("providerHttpStatus").asInt()).isEqualTo(429);
        assertThat(job.path("failure").path("action").asText()).isEqualTo("retry_later");
        assertThat(job.path("error").asText()).isEqualTo("안내 문구");
        assertThat(repository.findById(id).orElseThrow().failureJson).contains("retry_later");
        service.recoverInterrupted();
        assertThat(service.get(id).failure().providerHttpStatus()).isEqualTo(429);
    }
    @Test void olderStoredFailuresRemainReadableWithoutStructuredDetails() {
        var entity = new AnalysisEntity(); entity.id = UUID.randomUUID().toString();
        entity.snapshotId = UUID.randomUUID().toString(); entity.digest = "legacy";
        entity.status = "failed"; entity.error = "이전 오류"; entity.createdAt = System.currentTimeMillis();
        repository.saveAndFlush(entity);
        assertThat(service.get(entity.id).error()).isEqualTo("이전 오류");
        assertThat(service.get(entity.id).failure()).isNull();
    }
    @Test void restartMarksInterruptedJobsAndExpiryRemovesOldResults() {
        var entity = new AnalysisEntity(); entity.id = UUID.randomUUID().toString(); entity.snapshotId = UUID.randomUUID().toString();
        entity.digest = "test"; entity.status = "running"; entity.phase = "extracting"; entity.createdAt = System.currentTimeMillis();
        repository.saveAndFlush(entity);
        service.recoverInterrupted();
        assertThat(service.get(entity.id).status()).isEqualTo("failed");
        assertThat(service.get(entity.id).failure().code()).isEqualTo("server_restarted");
        assertThat(service.get(entity.id).failure().action()).isEqualTo("retry_manually");
        entity = repository.findById(entity.id).orElseThrow(); entity.finishedAt = System.currentTimeMillis() - 31 * 60_000;
        repository.saveAndFlush(entity); service.expire();
        assertThat(repository.findById(entity.id)).isEmpty();
    }
    @Test void diagnosticWithoutAiReportsRealProgressFailuresAndSelectors() throws Exception {
        when(evaluator.configured()).thenReturn(false);
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        when(fetcher.fetch(anyString())).thenAnswer(invocation -> {
            entered.countDown(); release.await();
            return new SourceDocument(invocation.getArgument(0), "", "", "", "출처 접근 실패");
        });
        String snapshot = UUID.randomUUID().toString();
        String id = create(snapshot, HTML, "diagnostic").path("analysisId").asText();
        try {
            assertThat(entered.await(3, TimeUnit.SECONDS)).isTrue();
            mvc.perform(get("/v1/analyses/" + id)).andExpect(jsonPath("$.phase").value("checking_sources"))
                .andExpect(jsonPath("$.sources.total").value(1)).andExpect(jsonPath("$.sources.completed").value(0));
            mvc.perform(get("/v1/analyses/" + id + "/result")).andExpect(status().isConflict());
        } finally { release.countDown(); }
        JsonNode completed = waitFor(id, "completed");
        assertThat(completed.path("sources").path("completed").asInt()).isEqualTo(1);
        assertThat(completed.path("sources").path("failed").asInt()).isEqualTo(1);
        mvc.perform(get("/v1/analyses/" + id + "/result")).andExpect(status().isOk())
            .andExpect(jsonPath("$.kind").value("diagnostic"))
            .andExpect(jsonPath("$.passages.length()").value(2))
            .andExpect(jsonPath("$.passages[0].selector").value("html > body > article > p:nth-of-type(1)"))
            .andExpect(jsonPath("$.sources[0].failure").value("출처 접근 실패"))
            .andExpect(jsonPath("$.overview").doesNotExist()).andExpect(jsonPath("$.score").doesNotExist());
        verify(evaluator, never()).evaluate(any());
        verify(fetcher, times(1)).fetch(anyString());
        assertThat(create(snapshot, HTML, "diagnostic").path("analysisId").asText()).isEqualTo(id);
        byte[] raw = HTML.getBytes(StandardCharsets.UTF_8);
        mvc.perform(multipart("/v1/analyses")
            .file(new MockMultipartFile("metadata", "m.json", "application/json", mapper.writeValueAsBytes(new Metadata(snapshot, "https://article.example/post", "한글 제목", raw.length, "gzip"))))
            .file(new MockMultipartFile("document", "d.gz", "application/gzip", gzip(raw))).header("Idempotency-Key", snapshot))
            .andExpect(status().isConflict());
        mvc.perform(delete("/v1/analyses/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/v1/analyses/" + id)).andExpect(status().isNotFound());
    }
    @Test void rejectsUnknownProcessingMode() throws Exception {
        String snapshot = UUID.randomUUID().toString(); byte[] raw = HTML.getBytes(StandardCharsets.UTF_8);
        mvc.perform(multipart("/v1/analyses")
            .file(new MockMultipartFile("metadata", "m.json", "application/json", mapper.writeValueAsBytes(new Metadata(snapshot, "https://article.example/post", "제목", raw.length, "gzip", "fake"))))
            .file(new MockMultipartFile("document", "d.gz", "application/gzip", gzip(raw))).header("Idempotency-Key", snapshot))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("invalid_mode"));
    }
    @Test void malformedMultipartUsesProblemDetails() throws Exception {
        mvc.perform(multipart("/v1/analyses").header("Idempotency-Key", UUID.randomUUID().toString()))
            .andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(post("/v1/analyses").contentType("application/json").content("{}"))
            .andExpect(status().isUnsupportedMediaType());
    }
    static byte[] gzip(byte[] raw) throws Exception {
        var buffer = new ByteArrayOutputStream();
        try (var gzip = new GZIPOutputStream(buffer)) { gzip.write(raw); }
        return buffer.toByteArray();
    }
}
