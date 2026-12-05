package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class GeminiPerspectiveReaderTest {
    @Test void htmlCodeReferenceInCommentRequestMatchesServerRestoration() throws Exception {
        String code="value ? left : right";
        var passages=new ArrayList<>(input.passages());
        passages.set(1,new Passage("comment-1","#c1",code+". 끝입니다."));
        var context=new DocumentContext("",Map.of(),List.of(),List.of(),Map.of(),Map.of(),List.of(),
            List.of(new SourceMarkup("comment-1","code",code,0,code.length())));
        var marked=new EvaluationInput(input.document(),passages,List.of(),List.of(),p->{},context);
        var requests=new ArrayList<JsonNode>();
        var completion=run(marked,List.of(new Reply(200,readings.replace("\"ownQuoteRef\":\"all\"","\"ownQuoteRef\":\"s1\"")),
            new Reply(200,groups)),requests,(stage,data)->{});
        for(var request:requests) {
            var data=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
            var block=data.path("blocks").get(1);
            assertThat(block.at("/segments/0/text").asText()).contains(code);
            assertThat(block.at("/segments/0/quoteRef").asText()).isEqualTo("s1");
            assertThat(completion.perspectives().get(0).entries().get(0).quote())
                .isEqualTo(block.at("/segments/0/text").asText().strip());
        }
    }

    @Test void preservesQualificationsSeparatelyFromReasonsInCompletion() throws Exception {
        var requests=new ArrayList<JsonNode>();
        var qualified=readings.replace("\"qualification\":\"\",\"ownQuoteRef\":\"all\"",
            "\"qualification\":\"다른 대안도 허용\",\"ownQuoteRef\":\"all\"");
        var completion=run(List.of(new Reply(200,qualified),new Reply(200,groups)),requests);
        requests.forEach(request -> FailureLessonsTest.assertAllLessons(request.at("/systemInstruction/parts/0/text").asText()));
        assertThat(completion.commentInterpretations()).hasSize(2);
        assertThat(completion.commentInterpretations().get(0).blockId()).isEqualTo("comment-1");
        assertThat(completion.commentInterpretations().get(0).qualification()).isEqualTo("다른 대안도 허용");
        assertThat(completion.commentInterpretations().get(0).reason()).isEqualTo("공부 공간 필요");
        assertThat(completion.commentInterpretations().get(1).reason()).isEmpty();
        assertThat(completion.perspectives().get(0).entries().get(0).reason()).isEqualTo("공부 공간 필요");
        assertThatThrownBy(()->completion.commentInterpretations().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
    private final ObjectMapper mapper = new ObjectMapper();
    private final EvaluationInput input = new EvaluationInput(new DocumentInfo("https://example.com", "도서관"),
        List.of(new Passage("section-1", "#body", "폐관 연장 논의"),
            new Passage("comment-1", "#c1", "공부할 공간이 필요해서 연장을 원해요."),
            new Passage("comment-2", "#c2", "언제 시행하나요?"),
            new Passage("image-1", "#image", "이미지 비전 입력 제외")),
        List.of(new SourceDocument("https://example.org", "외부 근거", "기관", "외부 근거는 의견 읽기에 보내지 않음", null)));
    private final String readings = """
        {"commentReadings":{
          "comment-1":{"target":"폐관 연장","position":"찬성","reason":"공부 공간 필요","qualification":"","ownQuoteRef":"all"},
          "comment-2":{"target":"시행 시점","position":"질문","reason":"","qualification":"","ownQuoteRef":"all"}
        }}
        """;
    private final String groups = """
        {"perspectiveGroups":[{"groupId":"study","label":"공부 공간 필요"},{"groupId":"question","label":"시행 시점 문의"}],
          "commentAssignments":{
            "comment-1":{"groupId":"study"},
            "comment-2":{"groupId":"question"}
          }}
        """;

    private record Reply(int status, String text) {}
    private ReaderModels.PerspectiveCompletion run(List<Reply> replies, List<JsonNode> requests) throws Exception {
        return run(replies, requests, (stage, data) -> {});
    }

    private ReaderModels.PerspectiveCompletion run(List<Reply> replies, List<JsonNode> requests,
            java.util.function.BiConsumer<String, JsonNode> observer) throws Exception {
        return run(input, replies, requests, observer);
    }

    private ReaderModels.PerspectiveCompletion run(EvaluationInput input, List<Reply> replies, List<JsonNode> requests,
            java.util.function.BiConsumer<String, JsonNode> observer) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var index = new AtomicInteger();
        server.createContext("/generate", e -> {
            requests.add(mapper.readTree(e.getRequestBody()));
            var reply = replies.get(Math.min(index.getAndIncrement(), replies.size() - 1));
            byte[] bytes = mapper.writeValueAsBytes(reply.status() == 200
                ? Map.of("candidates", List.of(Map.of("finishReason", "STOP", "content", Map.of("parts", List.of(Map.of("text", reply.text()))))),
                    "usageMetadata", Map.of("promptTokenCount", 10, "candidatesTokenCount", 20, "thoughtsTokenCount", 3))
                : Map.of("error", Map.of("code", 503, "status", "UNAVAILABLE")));
            e.sendResponseHeaders(reply.status(), bytes.length); e.getResponseBody().write(bytes); e.close();
        });
        server.start();
        try {
            var caller = new GeminiCaller(new GeminiCallPolicy(2, 4, 3000, 15000, 1000, 0, 100000, 1));
            var reader = new GeminiPerspectiveReader("fake-key", "test-model",
                URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/generate"), mapper, caller, observer);
            return reader.analyze(input, caller.budget());
        } finally { server.stop(0); }
    }

    @Test void twoStagesShareRetriesPreserveOriginalQuotesAndCountUsage() throws Exception {
        var requests = new CopyOnWriteArrayList<JsonNode>();
        var completion = run(List.of(new Reply(503, ""), new Reply(200, readings), new Reply(503, ""), new Reply(200, groups)), requests);
        assertThat(requests).hasSize(4);
        assertThat(completion.perspectives()).hasSize(2);
        assertThat(completion.perspectives().get(0).entries().get(0).quote()).isEqualTo(input.passages().get(1).text());
        assertThat(completion.perspectives().get(0).entries().get(0).reason()).isEqualTo("공부 공간 필요");
        assertThat(completion.perspectives().get(1).entries().get(0).reason()).isEqualTo("이유가 명시되지 않았습니다.");
        assertThat(completion.inputTokens()).isEqualTo(20);
        assertThat(completion.outputTokens()).isEqualTo(46);
        var first = mapper.readTree(requests.get(1).at("/contents/0/parts/0/text").asText());
        var second = mapper.readTree(requests.get(3).at("/contents/0/parts/0/text").asText());
        assertThat(first.has("commentReadings")).isFalse();
        assertThat(second.path("commentReadings").size()).isEqualTo(2);
        assertThat(requests.get(3).at("/systemInstruction/parts/0/text").asText())
            .contains("label은 한국어로 작성", "판단 대상을 제목에 명시", "허용을 선호나 의무로 바꾸지 않는다");
        assertThat(first.toString()).doesNotContain("#c1", "외부 근거는", "이미지 비전 입력 제외");
    }

    @Test void malformedInterpretationStopsBeforeGroupingAndInvalidAssignmentsNeverEscape() throws Exception {
        var requests = new CopyOnWriteArrayList<JsonNode>();
        assertThatThrownBy(() -> run(List.of(new Reply(200, readings.replace("comment-2", "comment-99"))), requests))
            .isInstanceOf(ReaderValidationFailure.class);
        assertThat(requests).hasSize(1);
        requests.clear();
        assertThatThrownBy(() -> run(List.of(new Reply(200, readings), new Reply(200, groups.replace("\"groupId\":\"study\"}", "\"groupId\":\"unknown\"}"))), requests))
            .isInstanceOf(ReaderValidationFailure.class);
        assertThat(requests).hasSize(2);
    }

    @Test void optInCaptureKeepsOriginalStageOutputAfterServerRestoration() throws Exception {
        var captured = new LinkedHashMap<String, JsonNode>();
        run(List.of(new Reply(200, readings), new Reply(200, groups)), new CopyOnWriteArrayList<>(), captured::put);
        assertThat(captured.keySet()).containsExactly("reading-request", "reading-output", "clustering-request", "clustering-output");
        assertThat(captured.get("reading-output").path("commentReadings").size()).isEqualTo(2);
        assertThat(captured.get("clustering-output").at("/commentAssignments/comment-1").size()).isEqualTo(1);
        assertThat(captured.values().toString()).doesNotContain("fake-key");
    }

    @Test void noCommentsProducesNoOpinionsAndMakesNoNetworkCall() throws Exception {
        var caller = new GeminiCaller(new GeminiCallPolicy(2, 4, 3000, 15000, 1000, 0, 100000, 1));
        var reader = new GeminiPerspectiveReader("fake-key", "test-model", URI.create("http://127.0.0.1:1"), mapper, caller);
        var budget = caller.budget();
        var bodyOnly = new EvaluationInput(input.document(), List.of(input.passages().get(0)), List.of());
        assertThat(reader.analyze(bodyOnly, budget).perspectives()).isEmpty();
        assertThat(budget.calls).isZero();
    }

    @Test void parsedNestedRepliesKeepOwnershipAndQuoteContextThroughBothRequests() throws Exception {
        var page = new HtmlParser().parse("""
            <article><p>기록 공개 여부를 논의합니다.</p></article>
            <div data-comment-id='parent'><a rel='author'>은재</a>
              <div data-comment-body>동의한 기록만 공개하자.
                <div data-comment-id='reply'><a rel='author'>도윤</a>
                  <div data-comment-body><blockquote>동의한 기록만 공개하자.</blockquote>
                    날짜도 지운다면 찬성한다. 날짜를 그대로 공개하는 것에는 반대한다.</div>
                </div>
              </div>
            </div>
            """, "https://example.org/thread");
        var passages = new ArrayList<>(page.passages()); passages.addAll(page.comments());
        var parsed = new EvaluationInput(new DocumentInfo("https://example.org/thread", "공개 조건"),
            passages, List.of(), List.of(), progress -> {}, page.context());
        // Scripted responses verify transport/restoration, not model understanding.
        String interpretations = """
            {"commentReadings":{
              "comment-1":{"target":"기록 공개","position":"조건부 찬성","reason":"","qualification":"동의한 기록만","ownQuoteRef":"all"},
              "comment-2":{"target":"날짜 공개","position":"날짜 그대로 공개에는 반대","reason":"","qualification":"날짜도 지우면 공개 찬성","ownQuoteRef":"all"}
            }}
            """;
        var requests = new ArrayList<JsonNode>();
        String qualifiedGroups = groups.replace("공부 공간 필요", "동의한 기록 공개 제안")
            .replace("시행 시점 문의", "날짜 삭제를 조건으로 공개 찬성");
        var result = run(parsed, List.of(new Reply(200, interpretations), new Reply(200, qualifiedGroups)), requests, (s,d) -> {});
        assertThat(requests).hasSize(2);
        for (var request : requests) {
            var data = mapper.readTree(request.at("/contents/0/parts/0/text").asText());
            var texts = new LinkedHashMap<String,String>();
            for (var block : data.path("blocks")) {
                var text = new StringBuilder();
                block.path("segments").forEach(segment -> text.append(segment.path("text").asText()));
                texts.put(block.path("id").asText(), text.toString());
            }
            assertThat(texts.get("comment-1")).isEqualTo("동의한 기록만 공개하자.");
            assertThat(texts.get("comment-2")).isEqualTo(page.comments().get(1).text());
            assertThat(data.at("/context/sourceAuthors/comment-1").asText()).isEqualTo("은재");
            assertThat(data.at("/context/sourceAuthors/comment-2").asText()).isEqualTo("도윤");
            assertThat(data.at("/context/commentParents/comment-2").asText()).isEqualTo("comment-1");
            assertThat(data.at("/context/commentParents")).hasSize(1);
            assertThat(data.at("/context/quotations")).hasSize(1);
            assertThat(data.at("/context/quotations/0/sourceId").asText()).isEqualTo("comment-2");
            assertThat(data.at("/context/quotations/0/text").asText()).isEqualTo("동의한 기록만 공개하자.");
        }
        var grouping = mapper.readTree(requests.get(1).at("/contents/0/parts/0/text").asText());
        assertThat(grouping.at("/commentReadings/comment-2/qualification").asText()).isEqualTo("날짜도 지우면 공개 찬성");
        assertThat(result.commentInterpretations().get(1).qualification()).isEqualTo("날짜도 지우면 공개 찬성");
        assertThat(result.perspectives().get(0).entries().get(0).quote()).isEqualTo("동의한 기록만 공개하자.");
        assertThat(result.perspectives().get(1).entries().get(0).quote()).isEqualTo(page.comments().get(1).text());
    }
}
