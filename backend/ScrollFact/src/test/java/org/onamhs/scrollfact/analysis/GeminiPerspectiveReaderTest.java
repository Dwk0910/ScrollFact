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
    @Test void overviewWirePreserves75OriginalCommentsWithoutDuplicatingGeneratedInterpretations()throws Exception {
        var gs=new ArrayList<ReaderModels.Perspective>();
        for(int i=0;i<25;i++){
            var es=new ArrayList<ReaderModels.Entry>();
            for(int j=0;j<3;j++)es.add(new ReaderModels.Entry("comment-"+(i*3+j),"주말 학습실을 확대하면 평일에 방문하기 어려운 학생도 이용할 수 있겠어요. 의견 "+(i*3+j),"DO_NOT_RESEND_GENERATED_INTERPRETATION_"+"해석".repeat(60)));
            gs.add(new ReaderModels.Perspective("세부 관점 "+i,es));
        }
        var previous=new ReaderModels.PerspectiveCompletion(gs,"saved",0,0);
        var captured=new java.util.concurrent.atomic.AtomicReference<JsonNode>();var stop=new RuntimeException("capture only");
        var caller=new GeminiCaller(new GeminiCallPolicy(1,1,1000,1000,30,0,8000,1),true);
        var reader=new GeminiPerspectiveReader("unused","openai/gpt-oss-120b",URI.create("http://127.0.0.1:1"),mapper,caller,(stage,request)->{captured.set(request);throw stop;});
        var budget=caller.budget();
        assertThatThrownBy(()->reader.group(input,previous,budget)).isSameAs(stop);assertThat(budget.calls).isZero();
        var request=captured.get();var data=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        assertThat(data.toString()).doesNotContain("DO_NOT_RESEND_GENERATED_INTERPRETATION");
        var quotes=new ArrayList<String>();data.path("groups").forEach(g->g.path("comments").forEach(q->quotes.add(q.asText())));
        assertThat(quotes).containsExactlyElementsOf(gs.stream().flatMap(g->g.entries().stream()).map(ReaderModels.Entry::quote).toList());
        assertThat(data.path("article").get(0).asText()).isEqualTo(input.passages().get(0).text());
        assertThat(request.at("/generationConfig/responseJsonSchema/properties/groups/additionalProperties/type").asText()).isEqualTo("string");
        var wire=GroqProtocol.request(request,"openai/gpt-oss-120b",false,mapper);long bytes=mapper.writeValueAsBytes(wire).length;
        assertThat((bytes+3)/4+Math.min(768,wire.path("max_completion_tokens").asLong())).isLessThan(8000);
    }
    @Test void groupingAndReadingReceiveExactParentsWithoutCountingThemAgain()throws Exception {
        var passages=List.of(new Passage("section-1","p","주말 학습실 개방을 검토합니다."),
            new Passage("comment-1","c1","운영 근거를 공개해야 한다."),
            new Passage("comment-2","c2","그럴 필요 없죠."),new Passage("comment-3","c3","왜 없어요?"));
        var context=new DocumentContext("",Map.of(),List.of(),List.of(),Map.of(),Map.of("comment-2","comment-1","comment-3","comment-2"));
        var threaded=new EvaluationInput(input.document(),passages,List.of(),List.of(),p->{},context);
        var previous=new ReaderModels.PerspectiveCompletion(List.of(new ReaderModels.Perspective("근거 요구",List.of(new ReaderModels.Entry("comment-3","왜 없어요?","해석")))),"saved",0,0);
        var captured=new java.util.concurrent.atomic.AtomicReference<JsonNode>();var stop=new RuntimeException("capture only");
        var caller=new GeminiCaller(new GeminiCallPolicy(1,1,1000,1000,30,0,8000,1),true);
        var reader=new GeminiPerspectiveReader("unused","openai/gpt-oss-120b",URI.create("http://127.0.0.1:1"),mapper,caller,(stage,request)->{captured.set(request);throw stop;});
        var budget=caller.budget();
        assertThatThrownBy(()->reader.group(threaded,previous,budget)).isSameAs(stop);
        var data=mapper.readTree(captured.get().at("/contents/0/parts/0/text").asText());
        assertThat(data.path("groups")).hasSize(1);
        assertThat(data.at("/groups/0/sourceId").asText()).isEqualTo("comment-3");
        assertThat(data.at("/threadContext/commentParents/comment-3").asText()).isEqualTo("comment-2");
        assertThat(data.at("/threadContext/parentComments/comment-2").asText()).isEqualTo("그럴 필요 없죠.");
        assertThat(data.at("/threadContext/parentComments/comment-1").asText()).isEqualTo("운영 근거를 공개해야 한다.");
        assertThatThrownBy(()->reader.analyze(threaded,budget)).isSameAs(stop);
        var reading=mapper.readTree(captured.get().at("/contents/0/parts/0/text").asText());
        assertThat(reading.path("threadContext")).isEqualTo(data.path("threadContext"));
        assertThat(budget.calls).isZero();
        var absent=new EvaluationInput(input.document(),passages.subList(2,4),List.of(),List.of(),p->{},context);
        assertThat(mapper.valueToTree(GeminiPerspectiveReader.threadContext(absent)).at("/parentComments/comment-1").isMissingNode()).isTrue();
    }

    @Test void undeterminedIsSeparateFromQuestionsAndDoesNotBecomeOffTopic()throws Exception {
        var previous=new ReaderModels.PerspectiveCompletion(List.of(new ReaderModels.Perspective("짧은 반응",List.of(new ReaderModels.Entry("comment-1","음...","입장 불명확")))),"saved",0,0);
        var output=mapper.readTree("{\"target\":\"운영 시간\",\"categories\":{},\"offTopicSubjects\":{},\"groups\":{\"g0\":\"undetermined\"}}");
        var group=GeminiPerspectiveReader.regroup(output,previous,"group",0,0).perspectives().get(0);
        assertThat(group.overview()).isEqualTo("판단 보류");assertThat(group.stance()).isNull();
        assertThat(group.entries()).containsExactlyElementsOf(previous.perspectives().get(0).entries());
        assertThat(mapper.readValue(mapper.writeValueAsString(group),ReaderModels.Perspective.class)).isEqualTo(group);
    }

    @Test void compactWireKeepsAllRequiredCommentIdsAndRestorationValidation() throws Exception {
        var schema=(com.fasterxml.jackson.databind.node.ObjectNode)GeminiCommentPlan.schema(
            new GeminiQuoteReferences(input).schema(mapper,input),input,mapper);
        var before=schema.at("/properties/commentAssignments/required").deepCopy();
        GeminiPerspectiveReader.compactAssignments(schema,mapper);
        var assignment=schema.at("/properties/commentAssignments");
        assertThat(assignment.path("required")).isEqualTo(before);
        assertThat(assignment.path("propertyNames").path("enum")).isEqualTo(before);
        assertThat(assignment.has("properties")).isFalse();
        assertThat(assignment.path("additionalProperties").path("required").size()).isEqualTo(2);
        assertThat(assignment.at("/additionalProperties/properties/quoteRef/enum").isMissingNode()).isTrue();
    }
    @Test void compactRestoresWholeCommentWithoutGeneratedQuoteReferences()throws Exception {
        var raw=mapper.readTree("{\"perspectiveGroups\":[{\"groupId\":\"g\",\"label\":\"입장\"}],\"commentAssignments\":{\"comment-1\":{\"groupId\":\"g\",\"reason\":\"공부 공간 필요\"},\"comment-2\":{\"groupId\":\"g\",\"reason\":\"개방 제안에 반대해요.\"}}}");
        var result=GeminiPerspectiveReader.restoreCompact(raw,input,mapper);
        assertThat(result.at("/perspectives/0/entries/0/quote").asText()).isEqualTo(input.passages().get(1).text());
        assertThat(result.at("/perspectives/0/entries/1/reason").asText()).isEqualTo("개방 제안에 반대해요.");
        ((com.fasterxml.jackson.databind.node.ObjectNode)raw.path("commentAssignments")).remove("comment-2");
        assertThatThrownBy(()->GeminiPerspectiveReader.restoreCompact(raw,input,mapper)).isInstanceOf(ApiFailure.class);
    }

    @Test void dynamicOverviewPreservesEveryCommentAndSplitsAnOldMixedGroup()throws Exception {
        var a=new ReaderModels.Entry("comment-1","원문 A","해석 A");var b=new ReaderModels.Entry("comment-2","원문 B","해석 B");
        var previous=new ReaderModels.PerspectiveCompletion(List.of(new ReaderModels.Perspective("옛 묶음",List.of(a,b))),"model",10,20);
        var output=mapper.readTree("{\"target\":\"운영 시간\",\"categories\":{\"a\":\"주말 개방 요구\",\"b\":\"인력 확보 우선\"},\"groups\":{\"g0\":\"a\",\"g1\":\"b\"}}");
        var result=GeminiPerspectiveReader.regroup(output,previous,"group-model",3,4);
        assertThat(result.perspectives()).hasSize(2);assertThat(result.perspectives().get(0).entries()).containsExactly(a);assertThat(result.perspectives().get(1).entries()).containsExactly(b);
        assertThat(result.perspectives().get(0).overview()).isEqualTo("주말 개방 요구");assertThat(result.perspectives().get(0).stance()).isNull();assertThat(result.inputTokens()).isEqualTo(13);
        assertThat(mapper.readValue(mapper.writeValueAsString(result.perspectives().get(0)),ReaderModels.Perspective.class)).isEqualTo(result.perspectives().get(0));
        var missing=output.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)missing.path("groups")).remove("g1");
        assertThatThrownBy(()->GeminiPerspectiveReader.regroup(missing,previous,"m",0,0)).isInstanceOf(ApiFailure.class);
        var unknown=output.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)unknown.path("groups")).set("g0",mapper.getNodeFactory().textNode("support"));
        assertThatThrownBy(()->GeminiPerspectiveReader.regroup(unknown,previous,"m",0,0)).isInstanceOf(ApiFailure.class);
        var off=output.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)off.path("groups")).set("g0",mapper.getNodeFactory().textNode("off_topic"));
        assertThat(GeminiPerspectiveReader.regroup(off,previous,"m",0,0).perspectives().get(0).stance()).isEqualTo("off_topic");
        ((com.fasterxml.jackson.databind.node.ObjectNode)off).set("offTopicSubjects",mapper.createObjectNode());
        assertThatThrownBy(()->GeminiPerspectiveReader.regroup(off,previous,"m",0,0)).isInstanceOf(ApiFailure.class);
        ((com.fasterxml.jackson.databind.node.ObjectNode)off.path("offTopicSubjects")).put("g0","오늘 저녁 메뉴");
        assertThat(GeminiPerspectiveReader.regroup(off,previous,"m",0,0).perspectives().get(0).stance()).isEqualTo("off_topic");
    }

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
        FailureLessonsTest.assertAllLessons(requests.get(0).at("/systemInstruction/parts/0/text").asText());
        // Both stages receive every accumulated lesson exactly once, as requested.
        try(var stream=getClass().getResourceAsStream("/prompts/perspective-clustering.en.txt")) {
            assertThat(requests.get(1).at("/systemInstruction/parts/0/text").asText())
                .isEqualTo(FailureLessons.appendTo(new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)));
            FailureLessonsTest.assertAllLessons(requests.get(1).at("/systemInstruction/parts/0/text").asText());
        }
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
            // This fixture tests retry/aggregation, not TPM throttling. Full teaching material
            // reserves tokens on a simulated 503; keep fixture capacity out of its way.
            // Production limits and GeminiRateGate limit tests remain unchanged.
            var caller = new GeminiCaller(new GeminiCallPolicy(2, 4, 3000, 15000, 1000, 0, 1_000_000, 1));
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
            .contains("Write group labels in Korean", "Name the judgment target in each label", "Do not turn permission into preference or obligation");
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
        // This fixture tests retry/aggregation, not TPM throttling. Full teaching material
            // reserves tokens on a simulated 503; keep fixture capacity out of its way.
            // Production limits and GeminiRateGate limit tests remain unchanged.
            var caller = new GeminiCaller(new GeminiCallPolicy(2, 4, 3000, 15000, 1000, 0, 1_000_000, 1));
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
