package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReplyGuardTest {
    final ObjectMapper json=new ObjectMapper();
    JsonNode input() throws Exception { return json.readTree("""
        {"draft":"당신은 모든 사용에 반대하네요. 저는 수업 중 제한에 찬성합니다.","style":0,"previous":[],
        "sources":[{"id":"c1","kind":"상대 댓글","text":"수업 중 제한에는 찬성하지만 쉬는 시간 금지에는 반대합니다."}]}
        """); }
    JsonNode answer() throws Exception { return json.readTree("""
        {"needed":true,"issue":"범위 확대","sourceId":"c1","quote":"수업 중 제한에는 찬성하지만",
        "draftQuote":"모든 사용에 반대하네요","reason":"상대도 수업 중 제한에는 찬성해요. 반대하는 범위를 구분했어요.",
        "text":"저도 수업 중 제한에 찬성합니다. 쉬는 시간 금지에 반대하시는 건가요?"}
        """); }
    @Test void explicitPersonalStanceNeverTurnsIntoAnAttributionErrorOrCallsTheProvider() throws Exception {
        for(String draft:java.util.List.of("나는 실명 공개 의무에도 찬성이야.","저는 선택 참여에도 반대합니다.","난 무료 이용에는 동의해요.")) {
            assertTrue(ReplyGuardController.personalPositionOnly(draft));
            var value=input().deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)value).put("draft",draft);
            var controller=new ReplyGuardController(json,"","unused",URI.create("http://127.0.0.1:1/unreachable"));
            assertFalse(controller.review(value).getBody().path("needed").asBoolean());
        }
        for(String draft:java.util.List.of("나는 상대가 무료 이용도 반대한다고 해서 반대야.","당신은 무료 이용도 반대하네요.","나는 인상이 확정이라서 반대야.","나는 찬성이야. 상대도 찬성한다는 뜻이네."))
            assertFalse(ReplyGuardController.personalPositionOnly(draft));
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="SCROLLFACT_REPLY_GUARD_LIVE",matches="true")
    void liveGroqSmoke() throws Exception {
        long started=System.nanoTime();
        var controller=new ReplyGuardController(json,System.getenv("GROQ_API_KEY"),"openai/gpt-oss-120b");
        var response=controller.review(input());
        var report=json.createObjectNode();
        report.put("model","openai/gpt-oss-120b");report.put("elapsedMs",(System.nanoTime()-started)/1_000_000);
        report.set("answer",response.getBody());
        java.nio.file.Files.writeString(java.nio.file.Path.of("/private/tmp/scrollfact-reply-guard-smoke.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(report));
        assertEquals(200,response.getStatusCode().value());
    }
    @Test void exactQuotesRequired() throws Exception {
        ReplyGuardController.validateInput(input());
        ReplyGuardController.validateResult(answer(),input());
        var wrong=answer().deepCopy(); ((com.fasterxml.jackson.databind.node.ObjectNode)wrong).put("quote","공부하기 싫어서 반대합니다.");
        assertEquals("reply_guard_ungrounded",assertThrows(ApiFailure.class,()->ReplyGuardController.validateResult(wrong,input())).code);
    }
    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="SCROLLFACT_REPLY_GUARD_ATTRIBUTION_LIVE",matches="true")
    void liveAttributionAndDisagreementReview() throws Exception {
        var controller=new ReplyGuardController(json,System.getenv("GROQ_API_KEY"),"openai/gpt-oss-120b");
        var cases=java.util.List.of(
            "기업이 자사주를 전혀 사지 않았다는 말이군요. 저는 기업의 주주환원 정책이 필요하다고 생각해요.",
            "기사에서 자사주 매입이 늘어난 결과로 보지만, 저는 이런 정책에 반대합니다.",
            "기사에서 늘었다고 보지만 저는 직접 공시를 확인했어요. 제 판단으로는 정책의 효과를 더 지켜봐야 합니다.");
        var reports=json.createArrayNode();
        for(int i=0;i<cases.size();i++) {
            var request=json.createObjectNode();request.put("draft",cases.get(i));request.put("style",0);request.putArray("previous");
            var source=request.putArray("sources").addObject();source.put("id","p1");source.put("kind","본문");
            source.put("text","지난 2024년부터 주주환원 요구가 커지자, 기업의 자사주 매입이 늘어난 결과로 보인다.");
            long started=System.nanoTime();
            var response=controller.review(request);
            var report=reports.addObject();report.put("case",i+1);report.set("request",request);report.set("answer",response.getBody());
            report.put("elapsedMs",(System.nanoTime()-started)/1_000_000);
            // Save before assessing semantics: a failed expectation must remain reviewable.
            java.nio.file.Files.writeString(java.nio.file.Path.of(System.getenv("SCROLLFACT_REPLY_GUARD_ATTRIBUTION_REPORT")),json.writerWithDefaultPrettyPrinter().writeValueAsString(reports));
        }
        assertTrue(reports.get(0).path("answer").path("needed").asBoolean());
        assertFalse(reports.get(1).path("answer").path("needed").asBoolean());
        assertFalse(reports.get(2).path("answer").path("needed").asBoolean());
        // Attribution, stance preservation and invented effects still require human review.
    }
    @Test void noEvidenceAndOversizedDraftRejected() throws Exception {
        var request=(com.fasterxml.jackson.databind.node.ObjectNode)input();
        request.putArray("sources");
        final var empty=request; assertThrows(ApiFailure.class,()->ReplyGuardController.validateInput(empty));
        request=(com.fasterxml.jackson.databind.node.ObjectNode)input(); request.put("draft","a".repeat(4001));
        final var large=request; assertThrows(ApiFailure.class,()->ReplyGuardController.validateInput(large));
    }
    @Test void unavailableNeverMeansClear() throws Exception {
        var controller=new ReplyGuardController(json,"","openai/gpt-oss-120b");
        assertEquals("reply_guard_not_configured",assertThrows(ApiFailure.class,()->controller.review(input())).code);
    }
    @Test void groqRequestAndFailureAreSeparate() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var seen=new java.util.concurrent.atomic.AtomicReference<JsonNode>();
        var status=new java.util.concurrent.atomic.AtomicInteger(200);
        server.createContext("/",exchange->{
            seen.set(json.readTree(exchange.getRequestBody()));
            byte[] body;
            try { body=json.writeValueAsBytes(java.util.Map.of("choices",java.util.List.of(java.util.Map.of("finish_reason","stop","message",java.util.Map.of("content",json.writeValueAsString(answer())))))); }
            catch(Exception e) { throw new java.io.IOException(e); }
            exchange.sendResponseHeaders(status.get(),body.length); exchange.getResponseBody().write(body);exchange.close();
        }); server.start();
        try {
            var controller=new ReplyGuardController(json,"test-only","openai/gpt-oss-120b",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/"));
            assertTrue(controller.review(input()).getBody().path("needed").asBoolean());
            assertEquals("low",seen.get().path("reasoning_effort").asText());
            assertEquals("json_schema",seen.get().path("response_format").path("type").asText());
            status.set(429);
            assertEquals("reply_guard_provider_http_429",assertThrows(ApiFailure.class,()->controller.review(input())).code);
        } finally { server.stop(0); }
    }
}
