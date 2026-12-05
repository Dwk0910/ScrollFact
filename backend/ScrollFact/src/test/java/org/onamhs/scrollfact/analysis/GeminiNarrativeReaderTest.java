package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class GeminiNarrativeReaderTest {
    final ObjectMapper mapper=new ObjectMapper();
    final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org/post","관찰 기록"),List.of(new Passage("s1","#one","문제가 세 번 나타났어요."),new Passage("s2","#two","원인은 미정이에요."),new Passage("comment-1","#comment","공개 댓글"),new Passage("image-1","img","이미지 설명")),List.of(new SourceDocument("https://example.org/report","운영 기록","example.org","조사 중이에요.",null)));
    String valid() throws Exception {return mapper.writeValueAsString(Map.of("readingUnits",List.of(Map.of("endSourceId","s2","title","관찰과 조사 상태","paragraphs",List.of(Map.of("sourceIds",List.of("s1","s2"),"text","문제는 세 번 나타났지만 원인은 아직 미정이에요."))))));}
    @Test void optInReaderRetriesAndPreservesAllBodyAnchorsWithoutSendingSelectors() throws Exception {
        var received=new AtomicReference<String>();var text=new AtomicReference<>(valid());var finish=new AtomicReference<>("STOP");var calls=new AtomicInteger();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            received.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            byte[] bytes=mapper.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason",finish.get(),"content",Map.of("parts",List.of(Map.of("text",text.get()))))),"usageMetadata",Map.of("promptTokenCount",123,"candidatesTokenCount",30,"thoughtsTokenCount",10)));
            exchange.sendResponseHeaders(calls.incrementAndGet()==1?503:200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var reader=new GeminiReader("test-secret","gemini-3-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),mapper);
            var completion=reader.analyzeNarrative(input);
            assertThat(calls.get()).isEqualTo(2);
            assertThat(completion.readingUnits().get(0).sourceIds()).containsExactly("s1","s2");
            assertThat(completion.inputTokens()).isEqualTo(123);assertThat(completion.outputTokens()).isEqualTo(40);
            var request=mapper.readTree(received.get());FailureLessonsTest.assertAllLessons(request.at("/systemInstruction/parts/0/text").asText());var data=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
            assertThat(data.toString()).doesNotContain("#one","#two","#comment","comment-1","image-1","selector","test-secret");
            assertThat(data.path("sources").isArray()).isTrue();
            assertThat(data.path("sources")).isEmpty();
            assertThat(data.toString()).doesNotContain("운영 기록", "https://example.org/report", "조사 중이에요.");
            assertThat(request.at("/generationConfig/thinkingConfig/thinkingLevel").asText()).isEqualTo("HIGH");
            text.set(valid()+" {}");assertThatThrownBy(()->reader.analyzeNarrative(input)).isInstanceOf(ReaderValidationFailure.class);
            text.set(valid().replace("\"s2\"","\"unknown\""));assertThatThrownBy(()->reader.analyzeNarrative(input)).isInstanceOf(ReaderValidationFailure.class);
            finish.set("MAX_TOKENS");assertThatThrownBy(()->reader.analyzeNarrative(input)).isInstanceOf(ApiFailure.class);
        } finally {server.stop(0);}
    }
    @Test void structuralRepairSharesRetryBudgetAndAddsUsageWithoutRewritingGoodUnits() throws Exception {
        var calls=new AtomicInteger();var requests=new ArrayList<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        String first=mapper.writeValueAsString(Map.of("readingUnits",List.of(
            Map.of("endSourceId","s1","title","그대로 유지","paragraphs",List.of(Map.of("sourceIds",List.of("s1"),"text","세 번 관찰했어요."))),
            Map.of("endSourceId","s2","title","조사 중","paragraphs",List.of(Map.of("sourceIds",List.of("wrong"),"text","원인은 미정이에요."))))));
        String corrected=mapper.writeValueAsString(Map.of("repairs",List.of(Map.of("unitId","reading-unit-2","edits",List.of(Map.of("paragraphIndex",0,"paragraphs",List.of(Map.of("sourceIds",List.of("s2"),"text","원인은 아직 정해지지 않았어요.")))),"additions",List.of()))));
        server.createContext("/generate",exchange->{
            requests.add(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));int n=calls.incrementAndGet();
            byte[] bytes=mapper.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text","PRIVATE_REASONING","thought",true),Map.of("text",n<3?first:corrected,"thoughtSignature","PRIVATE_SIGNATURE"))))),"usageMetadata",Map.of("promptTokenCount",10,"candidatesTokenCount",20,"thoughtsTokenCount",5)));
            exchange.sendResponseHeaders(n==1?503:200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var observations=new LinkedHashMap<String,JsonNode>();
            var reader=new GeminiNarrativeReader("test-key","gemini-3-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),mapper,
                new GeminiCaller(new GeminiCallPolicy(2,4,30_000,90_000,1000,0,10_000_000,2)),(stage,node)->{
                    observations.put(stage,node.deepCopy());
                    // An observer cannot modify the actual request or the parsed answer.
                    if(node.isObject())((com.fasterxml.jackson.databind.node.ObjectNode)node).removeAll();
                });
            var result=reader.analyze(input);
            assertThat(observations.keySet()).containsExactly("initial-request","initial-output","initial-validation","repair-request","repair-output","final-units","literal-review");
            assertThat(observations.get("literal-review").path("assessment").asText()).isEqualTo("missing_literal_candidates_not_semantic_verdict");
            assertThat(observations.get("initial-output")).isEqualTo(mapper.readTree(first));
            assertThat(observations.get("repair-output")).isEqualTo(mapper.readTree(corrected));
            assertThat(observations.get("initial-request")).isEqualTo(mapper.readTree(requests.get(0)));
            assertThat(observations.get("repair-request")).isEqualTo(mapper.readTree(requests.get(2)));
            assertThat(observations.get("final-units")).isEqualTo(mapper.valueToTree(result.readingUnits()));
            assertThat(observations.toString()).doesNotContain("test-key","thoughtSignature","usageMetadata","PRIVATE_REASONING","PRIVATE_SIGNATURE");
            assertThat(calls.get()).isEqualTo(3);assertThat(result.inputTokens()).isEqualTo(20);assertThat(result.outputTokens()).isEqualTo(50);
            assertThat(result.readingUnits().get(0).title()).isEqualTo("그대로 유지");assertThat(result.readingUnits().get(0).text()).isEqualTo("세 번 관찰했어요.");
            var data=mapper.readTree(mapper.readTree(requests.get(2)).at("/contents/0/parts/0/text").asText());
            assertThat(data.path("repairTargets").size()).isEqualTo(1);
            assertThat(data.at("/repairTargets/0/unitId").asText()).isEqualTo("reading-unit-2");
            for (String sent : requests) {
                var payload = mapper.readTree(mapper.readTree(sent).at("/contents/0/parts/0/text").asText());
                assertThat(payload.path("sources")).isEmpty();
                assertThat(payload.toString()).doesNotContain("운영 기록", "https://example.org/report", "조사 중이에요.");
            }
        } finally {server.stop(0);}
    }
    @Test void noBodyMakesNoNetworkRequestAndMissingKeyDoesNotFabricateAnalysis() throws Exception {
        var reader=new GeminiReader("key","test",URI.create("http://127.0.0.1:1/never"),mapper);
        var onlyComments=new EvaluationInput(input.document(),List.of(input.passages().get(2)),List.of());
        assertThat(reader.analyzeNarrative(onlyComments).readingUnits()).isEmpty();
        assertThatThrownBy(()->new GeminiReader("","",mapper).analyzeNarrative(input)).isInstanceOf(ApiFailure.class);
    }
    @Test void reversedKnownBoundariesGetOneRegenerationWithShared503BudgetAndFailClosedIfStillInvalid() throws Exception {
        var calls=new AtomicInteger();var stubborn=new AtomicBoolean();var requests=new ArrayList<JsonNode>();
        String reversed=mapper.writeValueAsString(Map.of("readingUnits",List.of(
            Map.of("endSourceId","s2","title","조사","paragraphs",List.of(Map.of("sourceIds",List.of("s2"),"text","원인은 미정이에요."))),
            Map.of("endSourceId","s1","title","관찰","paragraphs",List.of(Map.of("sourceIds",List.of("s1"),"text","세 번 관찰했어요."))))));
        String corrected=valid();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            requests.add(mapper.readTree(exchange.getRequestBody()));int n=calls.incrementAndGet();
            byte[] bytes=mapper.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",stubborn.get()||n==1?reversed:corrected))))),
                "usageMetadata",Map.of("promptTokenCount",10,"candidatesTokenCount",20,"thoughtsTokenCount",5)));
            exchange.sendResponseHeaders(!stubborn.get()&&n==2?503:200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var stages=new ArrayList<String>();
            var caller=new GeminiCaller(new GeminiCallPolicy(2,4,30_000,90_000,1000,0,10_000_000,2));
            var reader=new GeminiNarrativeReader("test-key","gemini-3-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),mapper,
                caller,(stage,node)->stages.add(stage));
            var result=reader.analyze(input);
            assertThat(calls.get()).isEqualTo(3);
            assertThat(result.readingUnits().get(0).sourceIds()).containsExactly("s1","s2");
            assertThat(result.inputTokens()).isEqualTo(20);assertThat(result.outputTokens()).isEqualTo(50);
            assertThat(stages).contains("initial-validation","boundary-repair-request","boundary-repair-output","final-units");
            var data=mapper.readTree(requests.get(1).at("/contents/0/parts/0/text").asText());
            assertThat(data.path("boundaryRetry").path("previousDraft")).isEqualTo(mapper.readTree(reversed).path("readingUnits"));
            assertThat(data.path("passages").size()).isEqualTo(2);assertThat(data.path("sources")).isEmpty();
            assertThat(data.has("repairTargets")).isFalse();
            assertThat(data.toString()).doesNotContain("selector","#one","comment-1","image-1","test-key","https://example.org/report");
            assertThat(requests.get(1)).isEqualTo(requests.get(2));
            stubborn.set(true);calls.set(0);
            var failure=catchThrowableOfType(ReaderValidationFailure.class,()->reader.analyze(input));
            assertThat(failure.reason).isEqualTo("UNIT_COVERAGE");
            assertThat(failure.location).isEqualTo("/readingUnits/1/endSourceId");
            assertThat(calls.get()).isEqualTo(2);
            calls.set(0);stages.clear();
            var drafts=Arrays.asList(mapper.treeToValue(mapper.readTree(reversed).path("readingUnits"),ReadingNarrative.Draft[].class));
            assertThatThrownBy(()->reader.repairDraft(input,drafts,caller.budget())).isInstanceOf(ReaderValidationFailure.class);
            assertThat(calls.get()).isEqualTo(1);
            assertThat(stages).containsExactly("boundary-repair-request","boundary-repair-output","boundary-repair-validation");
        } finally {server.stop(0);}
    }
}
