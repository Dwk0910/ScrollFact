package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class SourceInspectionContractTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private EvaluationInput input() {
        return new EvaluationInput(new DocumentInfo("https://example.com","안내"),List.of(
            new Passage("section-1","p","다음 달 3일부터 시행한다."),
            new Passage("comment-1","c","조건이 유지된다면 찬성해요."),new Passage("image-1","img","사용량 표")),
            List.of(new SourceDocument("https://outside.example","외부","작성자","외부 내용",null)),
            List.of(new ImageInput(new ImageMaterial("image-1","img","https://example.com/chart.png","사용량 표"),"","","접근 실패")),p->{});
    }
    private JsonNode response() throws Exception {
        return mapper.readTree("""
            {"blocks":[
              {"id":"section-1","imageDescription":"","checks":[{"quoteRef":"all","status":"needs_verification","evidence":[]}]},
              {"id":"comment-1","imageDescription":"","checks":[{"quoteRef":"all","status":"opinion","evidence":[]}]},
              {"id":"image-1","imageDescription":"이미지는 접근하지 못했고 사용량 표라는 캡션만 제공됐어요.","checks":[]}
            ],"perspectives":[]}
            """);
    }
    @Test void requestsChecksAndImageDescriptionWithoutRegeneratingNarrativeOrOpinions() throws Exception {
        var request=new AtomicReference<JsonNode>();var count=new AtomicInteger();
        byte[] bytes=mapper.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",mapper.writeValueAsString(response()))))))));
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",e->{request.set(mapper.readTree(e.getRequestBody()));count.incrementAndGet();e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);e.close();});server.start();
        try {
            var result=new GeminiReader("fake","test-model",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),mapper).analyzeSources(input());
            assertThat(count.get()).isEqualTo(1);
            FailureLessonsTest.assertAllLessons(request.get().at("/systemInstruction/parts/0/text").asText());
            assertThat(result.output().blocks().get(0).summary()).isEqualTo(input().passages().get(0).text());
            assertThat(result.output().blocks().get(1).summary()).isEqualTo(input().passages().get(1).text());
            assertThat(result.output().blocks().get(0).checks().get(0).quote()).isEqualTo(input().passages().get(0).text());
            assertThat(result.output().blocks().get(2).summary()).contains("접근하지 못했고");
            assertThat(result.output().perspectives()).isEmpty();
            assertThat(result.output().blocks().get(0).checks().get(0).reason()).isEqualTo("외부 자료와 아직 대조하지 않은 구절이에요.");
            assertThat(result.output().blocks().get(1).checks().get(0).reason()).isEqualTo("견해나 입장으로 분류한 구절이에요.");
            var schema=request.get().at("/generationConfig/responseJsonSchema");
            assertThat(schema.at("/properties/blocks/items/properties").has("summary")).isFalse();
            assertThat(schema.at("/properties/blocks/items/properties").has("title")).isFalse();
            assertThat(schema.at("/properties/blocks/items/properties").has("imageDescription")).isTrue();
            assertThat(schema.path("properties").has("commentAssignments")).isFalse();
            assertThat(schema.at("/properties/blocks/items/properties/checks/items/properties").has("reason")).isFalse();
            assertThat(mapper.convertValue(schema.at("/properties/blocks/items/properties/checks/items/properties/status/enum"), String[].class))
                .containsExactly("needs_verification", "opinion");
            assertThat(schema.at("/properties/perspectives/maxItems").asInt()).isZero();
            assertThat(request.get().toString()).doesNotContain("외부 내용");
            assertThat(input().sources()).hasSize(1);
        } finally {server.stop(0);}
    }
    @Test void inspectionSendsAvailableImageBytesAndKeepsFailedImageSeparate() throws Exception {
        var available=new ImageInput(new ImageMaterial("image-1","img.first","https://example.com/chart.png","사용량 표"),
            "image/png","aW1hZ2U=",null);
        var failed=new ImageInput(new ImageMaterial("image-2","img.second","https://example.com/missing.png","비교 사진"),
            "","","접근 실패");
        var passages=new ArrayList<>(input().passages());
        passages.add(new Passage("image-2","img.second","비교 사진"));
        var mixed=new EvaluationInput(input().document(),passages,input().sources(),List.of(available,failed),p->{});
        var draft=response();
        ((com.fasterxml.jackson.databind.node.ObjectNode)draft.path("blocks").get(2))
            .put("imageDescription","제공된 사용량 표의 내용이에요.");
        ((com.fasterxml.jackson.databind.node.ArrayNode)draft.path("blocks")).addObject()
            .put("id","image-2").put("imageDescription","접근 실패로 비교 사진이라는 캡션만 확인할 수 있어요.")
            .putArray("checks");
        byte[] bytes=mapper.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP",
            "content",Map.of("parts",List.of(Map.of("text",mapper.writeValueAsString(draft))))))));
        var request=new AtomicReference<JsonNode>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",e->{request.set(mapper.readTree(e.getRequestBody()));e.sendResponseHeaders(200,bytes.length);
            e.getResponseBody().write(bytes);e.close();});server.start();
        try {
            var result=new GeminiReader("fake","test-model",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),mapper)
                .analyzeSources(mixed);
            var parts=request.get().at("/contents/0/parts");
            assertThat(parts.size()).isEqualTo(4);
            assertThat(parts.get(1).path("text").asText()).contains("blockId=image-1");
            assertThat(parts.get(2).at("/inlineData/mimeType").asText()).isEqualTo("image/png");
            assertThat(parts.get(2).at("/inlineData/data").asText()).isEqualTo(available.base64());
            assertThat(parts.get(3).path("text").asText()).contains("blockId=image-2","이미지 접근 실패","추정하지 마세요");
            assertThat(request.get().toString()).doesNotContain("외부 내용");
            assertThat(result.output().blocks()).extracting(ReaderModels.Block::id)
                .containsExactly("section-1","comment-1","image-1","image-2");
            assertThat(result.output().blocks().get(2).summary()).isEqualTo("제공된 사용량 표의 내용이에요.");
            assertThat(result.output().blocks().get(3).summary()).contains("접근 실패");
            assertThat(result.output().perspectives()).isEmpty();
        } finally {server.stop(0);}
    }

    @Test void rejectsExtraGeneratedProseOrMissingImageDescription() throws Exception {
        var prose=response();((com.fasterxml.jackson.databind.node.ObjectNode)prose.path("blocks").get(0)).put("imageDescription","추측으로 새 해설");
        assertThatThrownBy(()->SourceInspectionContract.restore(prose,input())).isInstanceOf(ReaderValidationFailure.class);
        var missing=response();((com.fasterxml.jackson.databind.node.ObjectNode)missing.path("blocks").get(2)).put("imageDescription","");
        assertThatThrownBy(()->SourceInspectionContract.restore(missing,input())).isInstanceOf(ReaderValidationFailure.class);
        var unsupported=response();((com.fasterxml.jackson.databind.node.ObjectNode)unsupported.path("blocks").get(0)).put("summary","임의 해설");
        assertThatThrownBy(()->SourceInspectionContract.restore(unsupported,input())).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void sourceValidationStillRejectsUnverifiedCertificationAndUnknownQuotes() throws Exception {
        var draft=response();SourceInspectionContract.restore(draft,input());new GeminiQuoteReferences(input()).restore(draft);
        var output=mapper.treeToValue(draft,ReaderModels.Output.class);
        ReaderContract.validateSourceBlocks(output,new EvaluationInput(input().document(),input().passages(),List.of()));
        var check=(com.fasterxml.jackson.databind.node.ObjectNode)draft.path("blocks").get(0).path("checks").get(0);
        check.put("status","supported");
        assertThatThrownBy(()->ReaderContract.validateSourceBlocks(mapper.treeToValue(draft,ReaderModels.Output.class),
            new EvaluationInput(input().document(),input().passages(),List.of()))).isInstanceOfSatisfying(ReaderValidationFailure.class,
                failure->assertThat(failure.reason).isEqualTo("EVIDENCE_REQUIRED"));
        check.put("status","needs_verification").put("quote","없는 문장");
        assertThatThrownBy(()->ReaderContract.validateSourceBlocks(mapper.treeToValue(draft,ReaderModels.Output.class),input()))
            .isInstanceOfSatisfying(ReaderValidationFailure.class,failure->assertThat(failure.reason).isEqualTo("QUOTE_MISMATCH"));
    }
    @Test void inspectionCannotIntroduceAnUnrequestedStanceParaphraseOrVerificationClaim() throws Exception {
        var extra=response();
        ((com.fasterxml.jackson.databind.node.ObjectNode)extra.path("blocks").get(1).path("checks").get(0))
            .put("reason","발언자는 이전에도 모두 허락한 적이 없어요.");
        assertThatThrownBy(()->SourceInspectionContract.restore(extra,input()))
            .isInstanceOfSatisfying(ReaderValidationFailure.class,f->assertThat(f.reason).isEqualTo("INVALID_CHECK"));
        var confirmed=response();
        ((com.fasterxml.jackson.databind.node.ObjectNode)confirmed.path("blocks").get(0).path("checks").get(0)).put("status","supported");
        assertThatThrownBy(()->SourceInspectionContract.restore(confirmed,input())).isInstanceOf(ReaderValidationFailure.class);
    }
}
