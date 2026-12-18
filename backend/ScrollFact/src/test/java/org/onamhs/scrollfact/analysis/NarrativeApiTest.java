package org.onamhs.scrollfact.analysis;

import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties="scrollfact.ai.provider=gemini")
@AutoConfigureMockMvc
class NarrativeApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired AnalysisRepository repository;
    @MockitoBean GeminiReader reader;
    @MockitoBean PublicSourceFetcher fetcher;
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) throws Exception {
        String db=Files.createTempDirectory("scrollfact-narrative-api-").resolve("test.db").toString();
        registry.add("spring.datasource.url",()->"jdbc:sqlite:"+db);
    }
    private static final String HTML="<article><p>앞의 주장입니다.</p><p>그 주장의 조건입니다. <a href='https://evidence.example/report'>자료</a></p><img src='https://example.org/chart.png' alt='표'></article><div class='comments'><div data-comment-id='a'><div data-comment-body>댓글입니다.</div></div></div>";
    @BeforeEach void setup() {
        when(reader.configured()).thenReturn(true);
        when(reader.supportsImages()).thenReturn(true);
        try {when(reader.analyzeOverview(any())).thenReturn(new DocumentOverview.Completion("짧은 전체 요약이에요.","mock",0,0));}catch(Exception e){throw new AssertionError(e);}
        when(fetcher.fetch(anyString())).thenReturn(new SourceDocument("https://evidence.example/report","자료","출처","조건이 적힌 자료",null));
    }
    private MockHttpServletRequestBuilder request(String id,String mode) throws Exception {
        return request(id,mode,HTML);
    }
    private MockHttpServletRequestBuilder request(String id,String mode,String html) throws Exception {
        byte[] raw=html.getBytes(StandardCharsets.UTF_8);
        var out=new ByteArrayOutputStream();try(var gzip=new GZIPOutputStream(out)){gzip.write(raw);}
        return multipart("/v1/analyses")
            .file(new MockMultipartFile("metadata","metadata.json","application/json",mapper.writeValueAsBytes(new Metadata(id,"https://article.example/post","제목",raw.length,"gzip",mode))))
            .file(new MockMultipartFile("document","document.gz","application/gzip",out.toByteArray()))
            .header("Idempotency-Key",id);
    }
    private String completedPerspective(String snapshot,String html) throws Exception {
        var created=mvc.perform(request(snapshot,"perspectives",html)).andExpect(status().isAccepted()).andReturn();
        String id=mapper.readTree(created.getResponse().getContentAsByteArray()).path("analysisId").asText();
        for(int i=0;i<100;i++) {
            var state=mapper.readTree(mvc.perform(get("/v1/analyses/"+id)).andReturn().getResponse().getContentAsByteArray());
            if(state.path("status").asText().equals("completed"))return id;
            assertThat(state.path("status").asText()).isNotEqualTo("failed");
            Thread.sleep(30);
        }
        throw new AssertionError("Perspective job did not complete");
    }
    @Test void optInPerspectivesReturnsQualificationsAndOriginalCommentsWithoutExternalRequests() throws Exception {
        when(reader.analyzePerspectives(any())).thenAnswer(call->{
            EvaluationInput input=call.getArgument(0);
            assertThat(input.passages()).hasSize(3);
            assertThat(input.sources()).isEmpty();assertThat(input.images()).isEmpty();
            assertThat(input.context().sourceAuthors().get("comment-1")).isEqualTo("작성자");
            return new ReaderModels.PerspectiveCompletion(
                List.of(new ReaderModels.Perspective("조건부 제안",List.of(new ReaderModels.Entry("comment-1","댓글입니다.","")))),
                "mock-gemini",11,22,List.of(new ReaderModels.CommentInterpretation("comment-1","제안","검토","","조건은 별도 보존")));
        });
        String snapshot=UUID.randomUUID().toString();
        String html=HTML.replace("<div data-comment-body>","<span data-comment-author='작성자'></span><div data-comment-body>");
        String id=completedPerspective(snapshot,html);
        mvc.perform(get("/v1/analyses/"+id+"/result")).andExpect(status().isOk())
            .andExpect(jsonPath("$.kind").value("perspectives"))
            .andExpect(jsonPath("$.analysisStatus").value("analyzed"))
            .andExpect(jsonPath("$.comments[0].text").value("댓글입니다."))
            .andExpect(jsonPath("$.perspectives[0].entries[0].reason").value(""))
            .andExpect(jsonPath("$.commentInterpretations[0].qualification").value("조건은 별도 보존"))
            .andExpect(jsonPath("$.context.sourceAuthors.comment-1").value("작성자"))
            .andExpect(jsonPath("$.verificationStatus").value("not_requested"))
            .andExpect(jsonPath("$.inputTokens").value(11)).andExpect(jsonPath("$.outputTokens").value(22));
        mvc.perform(request(snapshot,"reader",html)).andExpect(status().isConflict());
        verify(reader,never()).analyze(any());verify(reader,never()).analyzeNarrative(any());
        verify(fetcher,never()).fetch(anyString());verify(fetcher,never()).fetchImage(any());
    }
    @Test void emptyCommentAreaReturnsNoCommentsWithoutCallingAi() throws Exception {
        String id=completedPerspective(UUID.randomUUID().toString(),"<article><p>본문</p><img src='https://example.org/image'></article><div class='comments'></div>");
        mvc.perform(get("/v1/analyses/"+id+"/result")).andExpect(status().isOk())
            .andExpect(jsonPath("$.analysisStatus").value("no_comments"))
            .andExpect(jsonPath("$.commentAreaDetected").value(true))
            .andExpect(jsonPath("$.comments.length()").value(0))
            .andExpect(jsonPath("$.perspectives.length()").value(0))
            .andExpect(jsonPath("$.commentInterpretations.length()").value(0))
            .andExpect(jsonPath("$.inputTokens").value(0)).andExpect(jsonPath("$.outputTokens").value(0));
        verify(reader,never()).analyzePerspectives(any());verify(fetcher,never()).fetch(anyString());verify(fetcher,never()).fetchImage(any());
    }
    @Test void explicitModeGroupsBodyWithoutChangingAnchorsOrAnalyzingCommentsAndImages() throws Exception {
        var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        when(reader.analyzeNarrative(any())).thenAnswer(call->{
            EvaluationInput input=call.getArgument(0);
            assertThat(input.passages()).hasSize(2);
            assertThat(input.images()).isEmpty();
            assertThat(input.sources()).isEmpty();
            input.progress().accept(new AiProgress("retry_wait",2,2,System.currentTimeMillis()+1000));
            entered.countDown();release.await();
            var ids=input.passages().stream().map(Passage::id).toList();
            var units=ReadingNarrative.validate(List.of(new ReadingNarrative.Draft(ids.get(1),"주장과 조건",List.of(new ReadingNarrative.Paragraph(ids,"주장은 이 조건 안에서 이해해야 해요.")))),input.passages());
            return new ReadingNarrative.Completion(units,"mock-gemini",30,50);
        });
        String snapshot=UUID.randomUUID().toString();
        var created=mvc.perform(request(snapshot,"narrative")).andExpect(status().isAccepted()).andReturn();
        String id=mapper.readTree(created.getResponse().getContentAsByteArray()).path("analysisId").asText();
        try {
            assertThat(entered.await(3,TimeUnit.SECONDS)).isTrue();
            mvc.perform(get("/v1/analyses/"+id)).andExpect(jsonPath("$.progress.stage").value("retry_wait"))
                .andExpect(jsonPath("$.progress.comments").value(1)).andExpect(jsonPath("$.progress.images").value(1));
        } finally {release.countDown();}
        boolean completed=false;
        for(int i=0;i<100;i++){
            var state=mapper.readTree(mvc.perform(get("/v1/analyses/"+id)).andReturn().getResponse().getContentAsByteArray());
            if(state.path("status").asText().equals("completed")){completed=true;break;}
            Thread.sleep(30);
        }
        assertThat(completed).isTrue();
        mvc.perform(get("/v1/analyses/"+id+"/result")).andExpect(status().isOk())
            .andExpect(jsonPath("$.kind").value("narrative")).andExpect(jsonPath("$.readingUnits.length()").value(1))
            .andExpect(jsonPath("$.readingUnits[0].sourceIds.length()").value(2))
            .andExpect(jsonPath("$.passages[1].selector").value("html > body > article > p:nth-of-type(2)"))
            .andExpect(jsonPath("$.scope.analyzedContent").value("body_text"))
            .andExpect(jsonPath("$.scope.verificationStatus").value("not_requested"))
            .andExpect(jsonPath("$.linkedSourceUrls[0]").value("https://evidence.example/report"))
            .andExpect(jsonPath("$.scope.commentsNotAnalyzed").value(1)).andExpect(jsonPath("$.scope.imagesNotAnalyzed").value(1))
            .andExpect(jsonPath("$.inputTokens").value(30)).andExpect(jsonPath("$.outputTokens").value(50));
        mvc.perform(request(snapshot,"reader")).andExpect(status().isConflict());
        verify(reader,never()).analyze(any());verify(fetcher,never()).fetchImage(any());verify(fetcher,never()).fetch(anyString());
    }
    @Test void ordinaryReaderReadsOriginalImagesAndCommentsWithoutExternalEvidence() throws Exception {
        when(fetcher.fetchImage(any())).thenAnswer(call -> new ImageInput(call.getArgument(0), "", "", "이미지 수집 실패"));
        when(reader.analyze(any())).thenAnswer(call -> {
            EvaluationInput input = call.getArgument(0);
            assertThat(input.sources()).isEmpty();
            assertThat(input.images()).hasSize(1);
            assertThat(input.passages()).anyMatch(p -> p.id().startsWith("comment-"));
            assertThat(input.context()).isNotNull();
            var blocks = input.passages().stream().map(p -> new ReaderModels.Block(p.id(),
                p.id().startsWith("comment-") ? "opinion" : "body", "원문 내용", p.text(),
                List.of(new ReaderModels.Check(p.text(), "needs_verification", "외부 근거 판단을 실행하지 않았어요.", List.of())))).toList();
            var comments = input.passages().stream().filter(p -> p.id().startsWith("comment-")).map(p ->
                new ReaderModels.Entry(p.id(), p.text(), "이유가 명시되지 않았습니다.")).toList();
            return new ReaderModels.Completion(new ReaderModels.Output(blocks,
                List.of(new ReaderModels.Perspective("원문 댓글", comments))), "mock", 1, 2);
        });
        String snapshot = UUID.randomUUID().toString();
        var created = mvc.perform(request(snapshot, "reader")).andExpect(status().isAccepted()).andReturn();
        String id = mapper.readTree(created.getResponse().getContentAsByteArray()).path("analysisId").asText();
        boolean complete = false;
        for (int i = 0; i < 100; i++) {
            var state = mapper.readTree(mvc.perform(get("/v1/analyses/" + id)).andReturn().getResponse().getContentAsByteArray());
            if (state.path("status").asText().equals("completed")) { complete = true; break; }
            Thread.sleep(30);
        }
        assertThat(complete).isTrue();
        mvc.perform(get("/v1/analyses/" + id + "/result")).andExpect(status().isOk())
            .andExpect(jsonPath("$.verificationStatus").value("not_requested"))
            .andExpect(jsonPath("$.linkedSourceUrls[0]").value("https://evidence.example/report"))
            .andExpect(jsonPath("$.blocks[0].checks[0].status").value("needs_verification"))
            .andExpect(jsonPath("$.comments.length()").value(1));
        verify(fetcher, never()).fetch(anyString());
        verify(fetcher).fetchImage(any());
    }

    @Test void missingConfigurationFailsBeforeQueueing() throws Exception {
        when(reader.configured()).thenReturn(false);String id=UUID.randomUUID().toString();
        mvc.perform(request(id,"narrative")).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("reader_unconfigured"));
        assertThat(repository.findBySnapshotId(id)).isEmpty();verify(fetcher,never()).fetch(anyString());
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans={false,true})
    void originalModeCombinesReadingUnitsCommentsAndImagesWithoutReplacingAnchors(boolean compact) throws Exception {
        when(fetcher.fetchImage(any())).thenAnswer(call->new ImageInput(call.getArgument(0),"","","다운로드 실패"));
        when(reader.analyzeNarrative(any())).thenAnswer(call->{
            EvaluationInput input=call.getArgument(0);
            assertThat(input.passages()).hasSize(2); assertThat(input.images()).isEmpty(); assertThat(input.sources()).isEmpty();
            var ids=input.passages().stream().map(Passage::id).toList();
            return new ReadingNarrative.Completion(ReadingNarrative.validate(List.of(new ReadingNarrative.Draft(ids.get(1),"주장과 조건",
                List.of(new ReadingNarrative.Paragraph(ids,"조건 안에서 주장을 읽어요.")))),input.passages()),"mock",30,50);
        });
        when(reader.analyzeSources(any())).thenAnswer(call->{
            EvaluationInput input=call.getArgument(0);
            assertThat(input.passages()).hasSize(4); assertThat(input.sources()).isEmpty(); assertThat(input.images()).hasSize(1);
            var blocks=input.passages().stream().map(p->new ReaderModels.Block(p.id(),p.id().startsWith("comment-")?"opinion":"body",
                "구절 분석",p.text(),List.of())).toList();
            // Source inspection does not generate a second opinion grouping.
            return new ReaderModels.Completion(new ReaderModels.Output(blocks,List.of()),"mock",10,20);
        });
        when(reader.analyzePerspectives(any())).thenAnswer(call->{
            EvaluationInput input=call.getArgument(0); assertThat(input.sources()).isEmpty();
            return new ReaderModels.PerspectiveCompletion(List.of(new ReaderModels.Perspective("댓글의 조건부 제안",
                List.of(new ReaderModels.Entry("comment-1","댓글입니다.","명시된 이유 없음")))),"mock",3,4,
                compact?List.of():List.of(new ReaderModels.CommentInterpretation("comment-1","주장","제안","","조건 유지")));
        });
        String snapshot=UUID.randomUUID().toString();
        String id=completedOriginal(snapshot,HTML);
        mvc.perform(get("/v1/analyses/"+id+"/result"))
            .andExpect(jsonPath("$.kind").value("original"))
            .andExpect(jsonPath("$.readingUnits.length()").value(1))
            .andExpect(jsonPath("$.readingUnits[0].sourceIds.length()").value(2))
            .andExpect(jsonPath("$.passages[1].selector").value("html > body > article > p:nth-of-type(2)"))
            .andExpect(jsonPath("$.sourceBlocks.length()").value(4))
            .andExpect(jsonPath("$.comments.length()").value(1))
            .andExpect(jsonPath("$.images[0].included").value(false))
            .andExpect(jsonPath("$.images[0].failure").value("다운로드 실패"))
            .andExpect(jsonPath("$.perspectives[0].label").value("댓글의 조건부 제안"))
            .andExpect(jsonPath("$.commentInterpretations.length()").value(1))
            .andExpect(jsonPath("$.opinionStatus").value("analyzed"))
            .andExpect(jsonPath("$.verificationStatus").value("not_requested"))
            .andExpect(jsonPath("$.linkedSourceUrls[0]").value("https://evidence.example/report"))
            .andExpect(jsonPath("$.stages.length()").value(4))
            .andExpect(jsonPath("$.inputTokens").value(43)).andExpect(jsonPath("$.outputTokens").value(74));
        mvc.perform(request(snapshot,"reader")).andExpect(status().isConflict());
        verify(fetcher,never()).fetch(anyString());
    }

    @Test void originalModeDoesNotCreateOpinionGaugeFromArticleQuotesWhenCommentsAreAbsent() throws Exception {
        when(reader.analyzeNarrative(any())).thenAnswer(call->{
            EvaluationInput input=call.getArgument(0); var p=input.passages().get(0);
            return new ReadingNarrative.Completion(List.of(new ReadingNarrative.Unit("unit-1",List.of(p.id()),"발언",
                List.of(new ReadingNarrative.Paragraph(List.of(p.id()),"글쓴이가 전한 말이에요.")))),"mock",1,2);
        });
        when(reader.analyzeSources(any())).thenAnswer(call->{
            EvaluationInput input=call.getArgument(0); var p=input.passages().get(0);
            return new ReaderModels.Completion(new ReaderModels.Output(List.of(new ReaderModels.Block(p.id(),"body","발언",p.text(),List.of())),
                List.of()),"mock",3,4);
        });
        String id=completedOriginal(UUID.randomUUID().toString(),"<article><p>누군가는 반대한다고 말했다.</p></article>");
        mvc.perform(get("/v1/analyses/"+id+"/result"))
            .andExpect(jsonPath("$.opinionStatus").value("no_comments"))
            .andExpect(jsonPath("$.perspectives.length()").value(0))
            .andExpect(jsonPath("$.commentInterpretations.length()").value(0))
            .andExpect(jsonPath("$.stages.length()").value(3));
        verify(reader,never()).analyzePerspectives(any()); verify(fetcher,never()).fetchImage(any());
    }

    /** Replays captured model data through upload/parsing/persistence/HTTP, not a new quality approval. */
    @Test void recordedOriginalResponseSurvivesUploadAndResultRoundTrip() throws Exception {
        com.fasterxml.jackson.databind.JsonNode recorded;
        try (var stream = getClass().getResourceAsStream("/analysis/original-recorded-response.json")) {
            recorded = mapper.readTree(stream);
        }
        var blocks = mapper.readerForListOf(ReaderModels.Block.class)
            .<List<ReaderModels.Block>>readValue(recorded.path("sourceBlocks"));
        var units = mapper.readerForListOf(ReadingNarrative.Unit.class)
            .<List<ReadingNarrative.Unit>>readValue(recorded.path("readingUnits"));
        var html = new StringBuilder("<article>");
        for (var block : blocks) {
            html.append("<p>").append(org.jsoup.nodes.Entities.escape(block.summary())).append("</p>");
        }
        html.append("</article>");
        when(reader.analyzeNarrative(any())).thenAnswer(call -> {
            EvaluationInput input = call.getArgument(0);
            assertThat(input.passages().stream().map(Passage::text).toList())
                .containsExactlyElementsOf(blocks.stream().map(ReaderModels.Block::summary).toList());
            assertThat(input.passages().stream().map(Passage::id).toList())
                .containsExactlyElementsOf(blocks.stream().map(ReaderModels.Block::id).toList());
            return new ReadingNarrative.Completion(units, "recorded-model", 1, 2);
        });
        when(reader.analyzeSources(any())).thenReturn(new ReaderModels.Completion(
            new ReaderModels.Output(blocks, List.of()), "recorded-model", 3, 4));
        String id = completedOriginal(UUID.randomUUID().toString(), html.toString());
        var response = mvc.perform(get("/v1/analyses/" + id + "/result"))
            .andExpect(status().isOk()).andReturn();
        var result = mapper.readTree(response.getResponse().getContentAsByteArray());
        assertThat(result.path("readingUnits")).isEqualTo(recorded.path("readingUnits"));
        assertThat(result.path("sourceBlocks")).isEqualTo(recorded.path("sourceBlocks"));
        assertThat(result.path("verificationStatus").asText()).isEqualTo("not_requested");
        assertThat(result.path("opinionStatus").asText()).isEqualTo("no_comments");
        assertThat(result.path("passages").size()).isEqualTo(18);
        assertThat(result.path("perspectives").isEmpty()).isTrue();
        verify(reader, never()).analyzePerspectives(any());
        verify(fetcher, never()).fetch(anyString());
    }

    private String completedOriginal(String snapshot,String html) throws Exception {
        var created=mvc.perform(request(snapshot,"original",html)).andExpect(status().isAccepted()).andReturn();
        String id=mapper.readTree(created.getResponse().getContentAsByteArray()).path("analysisId").asText();
        for(int i=0;i<100;i++) {
            var state=mapper.readTree(mvc.perform(get("/v1/analyses/"+id)).andReturn().getResponse().getContentAsByteArray());
            if(state.path("status").asText().equals("completed"))return id;
            assertThat(state.path("status").asText()).isNotEqualTo("failed"); Thread.sleep(30);
        }
        throw new AssertionError("Original-content job did not complete");
    }
}
