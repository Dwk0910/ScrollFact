package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReplyGuardTest {
    @Test void automaticReviewDoesNotTurnCasualCommentIntoFormalReport() throws Exception {
        var j=new ObjectMapper();var input=j.createObjectNode().put("draft","난 이 정책 반대야. 이유가 납득 안 됨.");
        var answer=j.createObjectNode().put("needed",true).put("text","해당 정책에는 추가적인 검토가 필요합니다.");
        assertTrue(ReplyGuardController.registerChanged(answer,input));
        answer.put("text","난 이 정책 반대야. 이유가 아직 납득 안 됨.");
        assertFalse(ReplyGuardController.registerChanged(answer,input));
        input.put("draft","저는 이 정책에 반대합니다.");
        answer.put("text","저는 이 정책의 시행에 반대합니다.");
        assertFalse(ReplyGuardController.registerChanged(answer,input));
        answer.put("needed",false);
        assertFalse(ReplyGuardController.registerChanged(answer,input));
    }
    final ObjectMapper json=new ObjectMapper();
    @Test void nvidiaUsesItsOwnWireContractAndStillValidatesSourceQuotes() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var received=new java.util.concurrent.atomic.AtomicReference<JsonNode>();
        var encodedAnswer=json.writeValueAsString(answer());
        server.createContext("/",e->{try{received.set(json.readTree(e.getRequestBody()));var bytes=json.writeValueAsBytes(java.util.Map.of("choices",java.util.List.of(java.util.Map.of("finish_reason","stop","message",java.util.Map.of("content",encodedAnswer)))));e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);}finally{e.close();}});server.start();
        try {
            var controller=new ReplyGuardController(json,"local-test","nvidia/test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/"),"nvidia");
            var response=controller.review(input()).getBody();
            assertEquals("NVIDIA",response.path("provider").asText());
            assertTrue(response.path("text").asText().contains("저는 수업 중 제한에 찬성합니다."));
            assertFalse(received.get().has("reasoning_effort"));assertFalse(received.get().has("include_reasoning"));
            assertFalse(received.get().at("/chat_template_kwargs/enable_thinking").asBoolean(true));
            assertEquals("json_object",received.get().at("/response_format/type").asText());
            assertEquals(12,received.get().path("messages").size());
            var bad=(com.fasterxml.jackson.databind.node.ObjectNode)answer();bad.put("quote","없는 근거");assertThrows(ApiFailure.class,()->ReplyGuardController.validateResult(bad,input()));
        } finally {server.stop(0);}
    }
    JsonNode input() throws Exception { return json.readTree("""
        {"draft":"당신은 모든 사용에 반대하네요. 저는 수업 중 제한에 찬성합니다.","style":0,"previous":[],
        "sources":[{"id":"c1","kind":"상대 댓글","text":"수업 중 제한에는 찬성하지만 쉬는 시간 금지에는 반대합니다."}]}
        """); }
    JsonNode answer() throws Exception { return json.readTree("""
        {"needed":true,"issue":"범위 확대","sourceId":"c1","quote":"수업 중 제한에는 찬성하지만",
        "draftQuote":"모든 사용에 반대하네요","replacement":"쉬는 시간 금지에 반대하네요","reason":"상대도 수업 중 제한에는 찬성해요. 반대하는 범위를 구분했어요.",
        "text":"저도 수업 중 제한에 찬성합니다. 쉬는 시간 금지에 반대하시는 건가요?"}
        """); }
    @Test void automaticCorrectionCannotRewriteTheRestOfTheDraft() throws Exception {
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input();
        in.put("draft","너는 모든 사용에 반대하네요. 난 제한 찬성이야. 내 경험도 빼지 마.");
        var a=(com.fasterxml.jackson.databind.node.ObjectNode)answer();
        a.put("text","저는 제한에 신중한 입장입니다.");
        ReplyGuardController.preserveUnchangedDraft(a,in);
        assertEquals("너는 쉬는 시간 금지에 반대하네요. 난 제한 찬성이야. 내 경험도 빼지 마.",a.path("text").asText());
        in.put("draft","모든 사용에 반대하네요. 모든 사용에 반대하네요.");
        assertThrows(ApiFailure.class,()->ReplyGuardController.preserveUnchangedDraft(a,in));
    }
    @Test void spanAssemblyDoesNotDuplicateOriginalPeriodOrEraseEllipses() throws Exception {
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input();var a=(com.fasterxml.jackson.databind.node.ObjectNode)answer();
        a.put("replacement","쉬는 시간 금지에 반대하네요.");ReplyGuardController.preserveUnchangedDraft(a,in);
        assertEquals("당신은 쉬는 시간 금지에 반대하네요. 저는 수업 중 제한에 찬성합니다.",a.path("text").asText());
        assertEquals("쉬는 시간 금지에 반대하네요",a.path("replacement").asText());
        in.put("draft","모든 사용에 반대하네요... 그래.");a.put("replacement","쉬는 시간 금지에 반대하네요..");
        ReplyGuardController.preserveUnchangedDraft(a,in);assertEquals("쉬는 시간 금지에 반대하네요..... 그래.",a.path("text").asText());
    }
    @Test void customRequestIsExplicitAndWordingEditsAreNeverAutomatic() throws Exception {
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input();
        in.put("style",3);
        assertThrows(ApiFailure.class,()->ReplyGuardController.validateInput(in));
        in.put("userRequest","내 경험과 말투는 그대로 둬");
        ReplyGuardController.validateInput(in);
        assertTrue(ReplyGuardController.explicitEdit(in));
        var a=(com.fasterxml.jackson.databind.node.ObjectNode)answer();
        a.put("issue","표현 다듬기");a.put("sourceId","");a.put("quote","");a.put("draftQuote","");
        ReplyGuardController.preserveUnchangedDraft(a,in);
        ReplyGuardController.validateResult(a,in);
        in.put("style",0);in.put("userRequest","");
        assertThrows(ApiFailure.class,()->ReplyGuardController.validateResult(a,in));
        in.put("userRequest","가".repeat(501));
        assertThrows(ApiFailure.class,()->ReplyGuardController.validateInput(in));
    }
    @Test void clearKeepsSpecificReasonButNeverInventsOne() throws Exception {
        var a=json.createObjectNode().put("needed",false).put("reason","초안이 자신의 의견으로 분리되어 있어요.");
        ReplyGuardController.validateResult(a,input());
        assertEquals("초안이 자신의 의견으로 분리되어 있어요.",a.path("reason").asText());
        a.remove("reason");ReplyGuardController.validateResult(a,input());
        assertEquals("no_reason_returned",a.path("basis").asText());
    }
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
    @Test void whitespaceRepairKeepsAnExactSourceAndLongerUsefulReasonsAreAllowed() throws Exception {
        var a=(com.fasterxml.jackson.databind.node.ObjectNode)answer();
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input();
        ((com.fasterxml.jackson.databind.node.ObjectNode)in.path("sources").get(0)).put("text","수업 중\n제한에는 찬성하지만 쉬는 시간 금지에는 반대합니다.");
        a.put("reason","원문에서 반대하는 범위는 쉬는 시간의 사용 금지입니다. 수업 중 제한에는 찬성한다는 조건이 있으므로, 모든 사용에 반대한다고 표현하면 상대의 입장과 달라집니다. 이 조건을 보존했습니다.");
        ReplyGuardController.repairWhitespace(a,in);
        assertTrue(a.path("quote").asText().contains("\n"));
        ReplyGuardController.validateResult(a,in);
        a.put("quote","수업 제한에 반대합니다");
        ReplyGuardController.repairWhitespace(a,in);
        assertThrows(ApiFailure.class,()->ReplyGuardController.validateResult(a,in));
    }
    @Test void rateLimitRecoversWithoutAnotherUserClick() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        server.createContext("/",exchange->{
            exchange.getRequestBody().readAllBytes();
            boolean limited=calls.incrementAndGet()==1;
            byte[] body;
            try {body=json.writeValueAsBytes(java.util.Map.of("choices",java.util.List.of(java.util.Map.of("finish_reason","stop","message",java.util.Map.of("content",json.writeValueAsString(answer()))))));}
            catch(Exception e){throw new java.io.IOException(e);}
            if(limited)exchange.getResponseHeaders().add("retry-after","0");
            exchange.sendResponseHeaders(limited?429:200,body.length);exchange.getResponseBody().write(body);exchange.close();
        });server.start();
        try {
            var uri=URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/");
            var controller=new ReplyGuardController(json,java.util.List.of(new ReplyGuardController.Target("test-only","primary",uri,"Groq"),new ReplyGuardController.Target("test-only","alternate",uri,"Groq")),1000,3000);
            assertTrue(controller.review(input()).getBody().path("needed").asBoolean());
            assertEquals(2,calls.get());
            assertTrue(controller.review(input()).getBody().path("needed").asBoolean());
            assertEquals(2,calls.get());
        }finally {server.stop(0);}
    }
    @Test void counterfactualImpressionIsNotALiteralClaimButOtherClaimsRemainReviewable() throws Exception {
        var a=(com.fasterxml.jackson.databind.node.ObjectNode)answer();
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input();
        in.put("draft","누가 보면 신기술이 벌써 상용화된 줄 알겠다. 저는 이런 투자에 반대합니다.");
        a.put("draftQuote","신기술이 벌써 상용화된");
        for(String issue:ReplyGuardController.ISSUES) {
            a.put("issue",issue);
            assertTrue(ReplyGuardController.literalMisreading(a,in));
        }
        a.put("draftQuote","저는 이런 투자에 반대합니다.");
        assertFalse(ReplyGuardController.literalMisreading(a,in));
        in.put("draft","기사에서는 신기술이 벌써 상용화됐다고 합니다.");
        a.put("draftQuote","신기술이 벌써 상용화됐다고");
        assertFalse(ReplyGuardController.literalMisreading(a,in));
    }
    @Test void questionsAloneDoNotEstablishCertaintyAndOtherClaimsRemainReviewable() throws Exception {
        var in=(com.fasterxml.jackson.databind.node.ObjectNode)input();
        var a=(com.fasterxml.jackson.databind.node.ObjectNode)answer();a.put("issue","확실성 과장");
        for(String question:java.util.List.of("요금부터 올린다고?","휴관부터 한다고?","배차 문제도 있는데 요금을 올린다고?")){
            in.put("draft","나는 반대야. "+question);a.put("draftQuote",question);
            assertTrue(ReplyGuardController.questionMistakenForAssertion(a,in));
        }
        for(String claim:java.util.List.of("인상이 확정됐다니 왜 그래?","이미 시행했다고?","요금 인상이 확정됐네.")){
            in.put("draft",claim);a.put("draftQuote",claim);
            assertFalse(ReplyGuardController.questionMistakenForAssertion(a,in));
        }
        in.put("draft","요금부터 올린다고?");a.put("draftQuote","요금부터 올린다고?");a.put("issue","발언 오해");
        assertFalse(ReplyGuardController.questionMistakenForAssertion(a,in));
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
            var uri=URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/");
            var controller=new ReplyGuardController(json,java.util.List.of(new ReplyGuardController.Target("test-only","primary",uri,"Groq"),new ReplyGuardController.Target("test-only","alternate",uri,"Groq")),1000,3000);
            assertTrue(controller.review(input()).getBody().path("needed").asBoolean());
            assertEquals("medium",seen.get().path("reasoning_effort").asText());
            assertEquals(12,seen.get().path("messages").size());
            assertEquals("assistant",seen.get().path("messages").get(2).path("role").asText());
            assertTrue(seen.get().path("messages").get(2).path("content").asText().contains("근거 없는 일반화"));
            assertFalse(json.readTree(seen.get().path("messages").get(6).path("content").asText()).path("needed").asBoolean());
            String prompt=seen.get().path("messages").get(0).path("content").asText();
            try(var resource=ReplyGuardController.class.getResourceAsStream("/prompts/reply-guard-system.en.txt")) {
                assertEquals(new String(resource.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8),prompt);
            }
            // Approved automatic and explicit-request versions are both on the actual wire.
            var requested=json.readTree(seen.get().path("messages").get(7).path("content").asText());
            var edited=json.readTree(seen.get().path("messages").get(8).path("content").asText());
            assertEquals(3,requested.path("style").asInt());
            assertTrue(edited.path("needed").asBoolean());
            assertEquals("표현 다듬기",edited.at("/edits/0/issue").asText());
            assertEquals(2,edited.path("schemaVersion").asInt());
            assertFalse(edited.has("text"));
            assertFalse(edited.path("text").asText().contains("먼저 검토하는"));
            assertEquals("json_schema",seen.get().path("response_format").path("type").asText());
            status.set(429);
            // The same complete input is served from the short-lived cache.
            assertTrue(controller.review(input()).getBody().path("needed").asBoolean());
            var changed=(com.fasterxml.jackson.databind.node.ObjectNode)input();changed.put("style",1);
            assertEquals("review_incomplete",controller.review(changed).getBody().path("status").asText());
        } finally { server.stop(0); }
    }
}
