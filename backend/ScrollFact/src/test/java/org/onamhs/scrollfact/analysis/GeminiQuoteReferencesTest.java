package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Synthetic independent topics, not a measurement of live model accuracy/availability. */
class GeminiQuoteReferencesTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private EvaluationInput input(String article, List<SourceDocument> sources) {
        return new EvaluationInput(new DocumentInfo("https://example.com/article", "테스트 기사"), List.of(
            new Passage("section-7", "p", article),
            new Passage("comment-42", "aside", "비용 때문에 단계적으로 시행해야 한다."),
            new Passage("image-9", "figure", "연도별 변화 그래프")), sources);
    }
    private List<SourceDocument> sources() {
        return List.of(new SourceDocument("https://example.org/report", "보고서", "기관", "측정값은 12다. 조건은 실내다.", null),
            new SourceDocument("https://example.net/report", "별도 보고서", "기관", "측정값은 15다.", null));
    }
    private ObjectNode wire(EvaluationInput input, String status) {
        var root = mapper.createObjectNode(); var blocks = root.putArray("blocks");
        for (var p : input.passages()) {
            var b = blocks.addObject().put("id", p.id()).put("kind", p.id().startsWith("comment-") ? "opinion" : "body")
                .put("title", "내용").put("summary", p.text());
            var c = b.putArray("checks").addObject().put("quoteRef", "all")
                .put("status", p.id().equals("section-7") ? status : "opinion").put("reason", "분류 이유예요.");
            var evidence = c.putArray("evidence");
            if (p.id().equals("section-7") && Set.of("supported", "contradicted", "contested").contains(status)) {
                evidence.addObject().put("sourceRef", "source-1:s1");
                if (status.equals("contested")) evidence.addObject().put("sourceRef", "source-2:s1");
            }
        }
        if (input.passages().stream().anyMatch(p -> p.id().startsWith("comment-"))) {
            root.putArray("perspectiveGroups").addObject().put("groupId", "staged").put("label", "단계적 시행");
            var assignments=root.putObject("commentAssignments");
            input.passages().stream().filter(p -> p.id().startsWith("comment-")).forEach(p -> assignments.putObject(p.id())
                .put("groupId","staged").put("quoteRef","all").put("reasonKind","stated").put("reason","비용을 우려해요."));
        } else root.putArray("perspectives");
        return root;
    }
    private ReaderModels.Completion call(EvaluationInput input, JsonNode output, AtomicReference<JsonNode> request) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var bytes = mapper.writeValueAsBytes(Map.of("candidates", List.of(Map.of("finishReason", "STOP", "content",
            Map.of("parts", List.of(Map.of("text", mapper.writeValueAsString(output))))))));
        server.createContext("/generate", e -> {
            request.set(mapper.readTree(e.getRequestBody()));
            e.sendResponseHeaders(200, bytes.length); e.getResponseBody().write(bytes); e.close();
        }); server.start();
        try {
            return new GeminiReader("fake-key", "test-model", URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/generate"), mapper).analyze(input);
        } finally { server.stop(0); }
    }
    @ParameterizedTest @ValueSource(strings = {
        "연구진은 3.5% 증가했다고 밝혔다. 다만 실내 측정에 한정된다.",
        "시의회는 “예산 12억 원을 배정한다”고 말했다.\n내년부터 적용한다.",
        "A.I. 연구의 결과는 미정이다.\n\n지원 대상은 학생·교사다. 🚀"
    }) void differentTopicsPreserveExactOriginalAndCommentImageIds(String text) throws Exception {
        var input = input(text, List.of()); var request = new AtomicReference<JsonNode>();
        var result = call(input, wire(input, "needs_verification"), request);
        assertThat(result.output().blocks()).extracting(ReaderModels.Block::id).containsExactly("section-7", "comment-42", "image-9");
        assertThat(result.output().blocks().get(0).checks().get(0).quote()).isEqualTo(text);
        assertThat(result.output().perspectives().get(0).entries().get(0).quote()).isEqualTo(input.passages().get(1).text());
        var schema = request.get().at("/generationConfig/responseJsonSchema");
        assertThat(schema.at("/properties/blocks/items/properties/id/enum").toString()).isEqualTo("[\"section-7\",\"comment-42\",\"image-9\"]");
        assertThat(schema.at("/properties/commentAssignments/required").toString()).isEqualTo("[\"comment-42\"]");
        assertThat(schema.at("/properties/blocks/items/properties/checks/items/properties/status/enum").toString()).isEqualTo("[\"needs_verification\",\"opinion\"]");
        assertThat(schema.at("/properties/blocks/items/properties/checks/items/required").toString()).contains("quoteRef").doesNotContain("\"quote\"");
        assertThat(schema.at("/properties/blocks/items/properties/checks/items/properties/evidence/items/properties/sourceRef/type").asText()).isEqualTo("string");
        var refs = new GeminiQuoteReferences(input);
        refs.values().values().forEach(ref -> assertThat(input.passages().stream().filter(p -> p.id().equals(ref.blockId())).findFirst().orElseThrow().text()).contains(ref.text()));
        var sentenceWire = wire(input, "needs_verification");
        ((ObjectNode) sentenceWire.at("/blocks/0/checks/0")).put("quoteRef", "s1");
        assertThat(call(input, sentenceWire, request).output().blocks().get(0).checks().get(0).quote()).isEqualTo(refs.values().get("section-7:s1").text());
    }
    @Test void providerReceivesDocumentRelationsWithoutChangingOriginalAnchors() throws Exception {
        var parsed = new HtmlParser().parse("<head><meta property='article:published_time' content='2024-01-09'></head><body><article><h2>사용 조건</h2><p>다음 항목은 예약이 필요해요.</p><ul><li>체육관</li><li>수영장</li></ul><p>운동장은 자유롭게 이용해요.</p></article></body>", "https://example.com/article");
        var input = new EvaluationInput(new DocumentInfo("https://example.com/article", "시설 안내"), parsed.passages(), List.of(), List.of(), p -> {}, parsed.context());
        var request = new AtomicReference<JsonNode>();
        var completion = call(input, wire(input, "needs_verification"), request);
        var data = mapper.readTree(request.get().at("/contents/0/parts/0/text").asText());
        assertThat(data.at("/context/publishedAt").asText()).isEqualTo("2024-01-09");
        assertThat(data.at("/context/headings/section-2/0").asText()).isEqualTo("사용 조건");
        assertThat(data.at("/context/lists/0/sourceIds").toString()).isEqualTo("[\"section-2\",\"section-3\"]");
        assertThat(data.at("/context/lists/0/precedingSourceId").asText()).isEqualTo("section-1");
        assertThat(data.toString()).doesNotContain("nth-of-type", "selector");
        assertThat(completion.output().blocks()).extracting(ReaderModels.Block::id).containsExactlyElementsOf(parsed.passages().stream().map(Passage::id).toList());
        assertThat(completion.output().blocks()).extracting(b -> b.checks().get(0).quote()).containsExactlyElementsOf(parsed.passages().stream().map(Passage::text).toList());
    }
    @ParameterizedTest @ValueSource(strings = {"supported", "contradicted", "contested", "needs_verification", "opinion"})
    void availableExternalEvidenceKeepsAllFiveStatusesAndExactEvidence(String status) throws Exception {
        var input = input("측정 결과를 발표했다.", sources()); var request = new AtomicReference<JsonNode>();
        var result = call(input, wire(input, status), request);
        assertThat(result.output().blocks().get(0).checks().get(0).status()).isEqualTo(status);
        assertThat(request.get().at("/generationConfig/responseJsonSchema/properties/blocks/items/properties/checks/items/properties/status/enum").size()).isEqualTo(5);
        if (Set.of("supported", "contradicted", "contested").contains(status))
            assertThat(result.output().blocks().get(0).checks().get(0).evidence().get(0).quote()).isEqualTo("측정값은 12다.");
    }
    @ParameterizedTest @ValueSource(strings = {"unknown-ref", "cross-block", "unknown-id", "missing-block", "duplicate-block", "raw-quote", "missing-ref", "bad-evidence", "unknown-source", "no-evidence", "one-source-contested", "image-perspective", "cross-perspective", "null-result"})
    void rejectsInvalidResultsEvenIfProviderIgnoresSchema(String mutation) throws Exception {
        var input = input("측정 결과를 발표했다. Measurements follow.", sources());
        var output = wire(input, mutation.equals("one-source-contested") ? "contested" : "supported");
        var c = (ObjectNode) output.at("/blocks/0/checks/0");
        switch (mutation) {
            case "unknown-ref" -> c.put("quoteRef", "missing:all");
            case "cross-block" -> c.put("quoteRef", "comment-42:all");
            case "unknown-id" -> ((ObjectNode) output.at("/blocks/0")).put("id", "section-999");
            case "missing-block" -> ((ArrayNode) output.path("blocks")).remove(0);
            case "duplicate-block" -> ((ArrayNode) output.path("blocks")).add(output.at("/blocks/0").deepCopy());
            case "raw-quote" -> c.put("quote", "AI가 바꾼 문장이에요.");
            case "missing-ref" -> c.remove("quoteRef");
            case "bad-evidence" -> ((ObjectNode) c.at("/evidence/0")).put("quote", "근거에 없는 내용");
            case "unknown-source" -> ((ObjectNode) c.at("/evidence/0")).put("url", "https://unknown.example/");
            case "no-evidence" -> c.putArray("evidence");
            case "one-source-contested" -> ((ArrayNode) c.path("evidence")).remove(1);
            case "image-perspective" -> ((ObjectNode) output.path("commentAssignments")).set("image-9", output.at("/commentAssignments/comment-42").deepCopy());
            case "cross-perspective" -> ((ObjectNode) output.at("/commentAssignments/comment-42")).put("quoteRef", "section-7:all");
            case "null-result" -> { }
        }
        assertThatThrownBy(() -> call(input, mutation.equals("null-result") ? NullNode.instance : output, new AtomicReference<>())).isInstanceOf(ApiFailure.class);
    }
    @ParameterizedTest @ValueSource(strings = {"SCROLLFACT_ETNEWS_HTML", "SCROLLFACT_NAVER_HTML"})
    void optionalSavedRealArticlesRoundTripThroughProviderContract(String variable) throws Exception {
        String path = System.getenv(variable);
        org.junit.jupiter.api.Assumptions.assumeTrue(path != null);
        var page = new HtmlParser().parse(java.nio.file.Files.readString(java.nio.file.Path.of(path)), "https://example.com/article");
        var passages = new ArrayList<>(page.passages()); passages.addAll(page.comments());
        page.images().forEach(i -> passages.add(new Passage(i.id(), i.selector(), i.caption().isBlank() ? "본문 이미지" : i.caption())));
        var input = new EvaluationInput(new DocumentInfo("https://example.com/article", "저장 기사"), passages, List.of());
        var output = wire(input, "needs_verification");
        for (var b : output.path("blocks")) ((ObjectNode) b.at("/checks/0")).put("status", "needs_verification");
        if (page.comments().isEmpty()) output.putArray("perspectives");
        var result = call(input, output, new AtomicReference<>());
        assertThat(result.output().blocks()).hasSize(passages.size());
        for (int i = 0; i < passages.size(); i++) assertThat(result.output().blocks().get(i).checks().get(0).quote()).isEqualTo(passages.get(i).text());
        if (variable.equals("SCROLLFACT_ETNEWS_HTML")) {
            assertThat(page.passages()).hasSize(10);
            assertThat(page.passages().get(9).text()).contains("정우성");
        }
        System.out.println("QUOTE_REFERENCE_FIXTURE " + variable + " paragraphs=" + page.passages().size()
            + " comments=" + page.comments().size() + " images=" + page.images().size());
    }

    @Test void longMultiParagraphArticleAndImageOnlyInputRemainRepresentable() throws Exception {
        var passages = new ArrayList<Passage>();
        for (int i = 1; i <= 80; i++) passages.add(new Passage("section-" + i, "p", "제" + i + "차 조사 결과다. 조건과 일정을 확인해야 한다."));
        var input = new EvaluationInput(new DocumentInfo("https://example.com/long", "긴 기사"), passages, List.of());
        var output = wire(input, "needs_verification");
        // This fixture has no comments, hence no invented perspectives.
        output.putArray("perspectives");
        for (var b : output.path("blocks")) ((ObjectNode) b.at("/checks/0")).put("status", "needs_verification");
        assertThat(call(input, output, new AtomicReference<>()).output().blocks()).hasSize(80);
        var imageOnly = new EvaluationInput(input.document(), List.of(new Passage("image-1", "img", "표 설명")), List.of());
        var imageOutput = wire(imageOnly, "needs_verification"); imageOutput.putArray("perspectives");
        var request = new AtomicReference<JsonNode>();
        assertThat(call(imageOnly, imageOutput, request).output().blocks()).hasSize(1);
        assertThat(request.get().at("/generationConfig/responseJsonSchema/properties/perspectives/maxItems").asInt()).isZero();
    }

    @ParameterizedTest @ValueSource(strings = {"  문장 하나.  다음 문장!\n끝\n", "🚀 é 한글 3.14%\r\n• 항목\t인용 ‘말’", "   ", ""})
    void compactSegmentsReconstructEveryOriginalCharacter(String text) {
        var input = input(text, List.of());
        var refs = new GeminiQuoteReferences(input);
        var blocks = mapper.valueToTree(refs.blocks(input));
        StringBuilder joined = new StringBuilder();
        for (var segment : blocks.at("/0/segments")) {
            joined.append(segment.path("text").asText());
            if (segment.has("quoteRef")) assertThat(refs.values().get("section-7:" + segment.path("quoteRef").asText()).text())
                .isEqualTo(segment.path("text").asText().strip());
        }
        assertThat(joined.toString()).isEqualTo(text);
        assertThat(blocks.at("/0").has("text")).isFalse();
    }

    @Test void previouslyRejectedLongInputNowFitsWithoutTruncation() throws Exception {
        var input = input("가".repeat(45_000), List.of());
        var request = new AtomicReference<JsonNode>();
        var result = call(input, wire(input, "needs_verification"), request);
        assertThat(result.output().blocks().get(0).checks().get(0).quote()).hasSize(45_000);
        assertThat(request.get().at("/contents/0/parts/0/text").asText().length()).isLessThan(50_000);
    }

    @Test void unavailableSourcesCannotCertifyFactsAndInputLimitNeverSilentlyTruncates() throws Exception {
        var input = input("조사 결과다.", List.of(new SourceDocument("https://example.org/report", "", "", "측정값", "download_failed")));
        var request = new AtomicReference<JsonNode>();
        call(input, wire(input, "needs_verification"), request);
        assertThat(request.get().at("/generationConfig/responseJsonSchema/properties/blocks/items/properties/checks/items/properties/status/enum").size()).isEqualTo(2);
        assertThatThrownBy(() -> call(input, wire(input, "supported"), request)).isInstanceOf(ApiFailure.class);
        var longInput = input("가".repeat(125_000), List.of());
        assertThatThrownBy(() -> new GeminiReader("fake", "test-model", URI.create("http://127.0.0.1:1/never"), mapper).analyze(longInput))
            .isInstanceOf(ApiFailure.class).hasMessageContaining("처리 범위");
    }
}
