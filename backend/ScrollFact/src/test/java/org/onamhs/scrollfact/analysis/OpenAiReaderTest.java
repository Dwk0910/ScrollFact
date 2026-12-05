package org.onamhs.scrollfact.analysis;

import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;

class OpenAiReaderTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final EvaluationInput input = new EvaluationInput(new DocumentInfo("https://example.com/article", "제목"),
        List.of(new Passage("p1", "article > p", "학생은 발표 기회가 필요하다고 말했다.")),
        List.of(new SourceDocument("https://example.org/source", "자료", "기관", "발표 기회가 제공되었다.", null)));
    private Output valid() { return new Output(List.of(new Block("p1", "body", "발표 기회", "학생은 발표 기회가 필요하다고 말합니다.",
        List.of(new Check("발표 기회가 필요", "opinion", "필요성에 대한 의견입니다.", List.of())))),
        List.of(new Perspective("발표 기회 요청", List.of(new Entry("p1", "발표 기회가 필요", "이유가 명시되지 않았습니다."))))); }

    @Test void structuredResponsesRequestAndUsageAreHandledWithoutSendingSelectors() throws Exception {
        var received = new AtomicReference<String>(); var auth = new AtomicReference<String>();
        var httpStatus = new AtomicInteger(200);
        var output = new AtomicReference<>(mapper.writeValueAsString(Map.of("status", "completed", "output",
            List.of(Map.of("type", "message", "content", List.of(Map.of("type", "output_text", "text", mapper.writeValueAsString(valid()))))),
            "usage", Map.of("input_tokens", 123, "output_tokens", 45))));
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/responses", exchange -> {
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = output.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(httpStatus.get(), bytes.length); exchange.getResponseBody().write(bytes); exchange.close();
        }); server.start();
        try {
            var reader = new OpenAiReader("test-secret", "test-model", URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/responses"), mapper);
            var result = reader.analyze(input);
            assertThat(result.inputTokens()).isEqualTo(123); assertThat(result.outputTokens()).isEqualTo(45);
            var request = mapper.readTree(received.get());
            FailureLessonsTest.assertAllLessons(request.path("instructions").asText());
            assertThat(request.path("store").asBoolean()).isFalse();
            assertThat(request.at("/text/format/strict").asBoolean()).isTrue();
            assertThat(request.path("input").asText()).doesNotContain("selector", "article > p");
            var sourceData=mapper.readTree(request.path("input").asText()).at("/sources/0");
            assertThat(sourceData.path("title").asText()).isEqualTo("자료");
            assertThat(sourceData.path("publisher").asText()).isEqualTo("기관");
            assertThat(auth.get()).isEqualTo("Bearer test-secret");
            assertThat(mapper.writeValueAsString(reader.status())).doesNotContain("test-secret");
            var context=new DocumentContext("",Map.of(),List.of(),
                List.of(new SourceQuotation("p1","발표 기회가 필요"),new SourceQuotation("other","다른 글")),
                Map.of("p1","writer","other","unrelated"));
            reader.analyze(new EvaluationInput(input.document(),input.passages(),input.sources(),List.of(),p->{},context));
            var contextual=mapper.readTree(mapper.readTree(received.get()).path("input").asText());
            assertThat(contextual.at("/context/sourceAuthors/p1").asText()).isEqualTo("writer");
            assertThat(contextual.at("/context/quotations/0/text").asText()).isEqualTo("발표 기회가 필요");
            assertThat(contextual.toString()).doesNotContain("unrelated","다른 글");
            var image = new ImageInput(new ImageMaterial("image-1", "img", "https://example.org/a.png", "설명"), "image/png", "aW1hZ2U=", null);
            reader.analyze(new EvaluationInput(input.document(), input.passages(), input.sources(), List.of(image), event -> {}));
            assertThat(mapper.readTree(received.get()).at("/input/0/content/2/image_url").asText()).isEqualTo("data:image/png;base64,aW1hZ2U=");
            for (String invalidJson : List.of(mapper.writeValueAsString(valid())+" {}", mapper.writeValueAsString(valid())+" trailing-private-text", "{\"blocks\":[],"+mapper.writeValueAsString(valid()).substring(1))) {
                output.set(mapper.writeValueAsString(Map.of("status", "completed", "output", List.of(Map.of("type", "message", "content", List.of(Map.of("type", "output_text", "text", invalidJson)))))));
                assertThatThrownBy(() -> reader.analyze(input)).isInstanceOf(ReaderValidationFailure.class).hasMessageNotContaining("trailing-private-text");
            }
            output.set("{\"status\":\"incomplete\",\"output\":[]}");
            assertThatThrownBy(() -> reader.analyze(input)).isInstanceOf(ApiFailure.class);
            output.set("{\"status\":\"completed\",\"output\":[{\"content\":[{\"type\":\"refusal\"}]}]}");
            assertThatThrownBy(() -> reader.analyze(input)).isInstanceOf(ApiFailure.class);
            httpStatus.set(429); output.set("secret upstream detail test-secret");
            assertThatThrownBy(() -> reader.analyze(input)).isInstanceOf(ApiFailure.class).hasMessageNotContaining("test-secret");
        } finally { server.stop(0); }
    }
    @Test void rejectsMissingIdsUnknownIdsInventedQuotesAndUnsupportedVerdicts() {
        assertThatCode(() -> ReaderContract.validate(valid(), input)).doesNotThrowAnyException();
        assertThatThrownBy(() -> ReaderContract.validate(new Output(List.of(), List.of()), input)).isInstanceOf(ApiFailure.class);
        for (String id : List.of("p1", "invented")) {
            var output = new Output(List.of(new Block(id, "body", "제목", "해설", List.of(new Check("없는 구절", "opinion", "이유", List.of())))), List.of());
            assertThatThrownBy(() -> ReaderContract.validate(output, input)).isInstanceOf(ApiFailure.class);
        }
        var unsupported = new Output(List.of(new Block("p1", "body", "제목", "해설", List.of(new Check("발표 기회", "supported", "이유", List.of())))), List.of());
        assertThatThrownBy(() -> ReaderContract.validate(unsupported, input)).isInstanceOf(ApiFailure.class);
        var fabricated = new Output(List.of(new Block("p1", "body", "제목", "해설", List.of(new Check("발표 기회", "supported", "이유", List.of(new Evidence("https://example.org/source", "없는 인용")))))), List.of());
        assertThatThrownBy(() -> ReaderContract.validate(fabricated, input)).isInstanceOf(ApiFailure.class);
    }
    @Test void rejectsDuplicateOpinionsAndKeepsAuxiliaryOutOfPerspectives() {
        var v = valid();
        assertThatThrownBy(() -> ReaderContract.validate(new Output(v.blocks(), List.of(v.perspectives().get(0), v.perspectives().get(0))), input)).isInstanceOf(ApiFailure.class);
        assertThatThrownBy(() -> ReaderContract.validate(new Output(List.of(new Block("p1", "auxiliary", "", "", List.of())), v.perspectives()), input)).isInstanceOf(ApiFailure.class);
        assertThatCode(() -> ReaderContract.validate(new Output(List.of(new Block("p1", "auxiliary", "", "", List.of())), List.of()), input)).doesNotThrowAnyException();
    }
    @Test void noKeyMeansNoCallAndNoFabricatedResult() {
        var reader = new OpenAiReader("", "", mapper);
        assertThat(reader.configured()).isFalse();
        assertThatThrownBy(() -> reader.analyze(input)).isInstanceOf(ApiFailure.class);
    }
}
