package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContextGuardConditionReviewTest {
    final ObjectMapper json=new ObjectMapper();
    final ContextGuardConditionLinkerTest f=new ContextGuardConditionLinkerTest();
    JsonNode inventory(){return ContextGuardConditionLinker.inventory(f.data(),f.f.input,json);}
    ObjectNode root(){var root=json.createObjectNode();root.set("conditionResolutions",f.output().path("resolutions"));return root;}

    @Test void missingConditionCardTriggersRepairEvenWhenAllSourceInspectionsSaySelfContained()throws Exception {
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        var server=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        var review=root();var rows=review.putArray("inspections");review.putArray("decisions");
        var ids=ContextGuard.sourceIds(f.f.input);
        for(String id:ids) {
            var row=rows.addObject().put("sourceId",id).put("status","reviewed").put("finding","self_contained").put("reason","원문 비교");
            row.putArray("relatedSourceIds");
        }
        server.createContext("/generate",exchange->{
            exchange.getRequestBody().readAllBytes();
            JsonNode answer=calls.incrementAndGet()==1?f.data().path("conditionInventory"):review;
            byte[] bytes=json.writeValueAsBytes(java.util.Map.of("candidates",List.of(java.util.Map.of("finishReason","STOP","content",java.util.Map.of("parts",List.of(java.util.Map.of("text",json.writeValueAsString(answer)))))),"usageMetadata",java.util.Map.of("promptTokenCount",10,"candidatesTokenCount",5)));
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,2,10000,30000,1000,0,1000000,1));
            var observed=new java.util.HashMap<String,JsonNode>();
            var reviewer=new ContextGuardReviewer("test","gemini-test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),json,caller,observed::put).withConditionInventory();
            var result=reviewer.review(f.f.input,ContextGuard.unavailable(),caller.budget());
            assertEquals(2,calls.get());assertEquals("partial",result.report().status());
            assertTrue(observed.containsKey("context-repair-request"));
            var repair=observed.get("context-repair-request");
            FailureLessons.verifyPayload(json.writeValueAsBytes(repair));
            var repairData=json.readTree(repair.at("/contents/0/parts/0/text").asText());
            assertEquals(1,repairData.path("unrepresentedConditionLinks").size());
            var missing=repairData.at("/unrepresentedConditionLinks/0");
            assertTrue(repairData.path("repairSourceIds").toString().contains(missing.path("claimSourceId").asText()));
            assertTrue(repairData.path("repairSourceIds").toString().contains(missing.path("qualifierSourceId").asText()));
            assertTrue(result.report().cards().isEmpty());
            assertEquals(1,result.report().conditionInventory().path("resolutions").size());
            assertEquals(1,result.report().conditionInventory().path("unlinkedCandidateIds").size());
            assertEquals(20,result.inputTokens());assertEquals(10,result.outputTokens());
        } finally {server.stop(0);}
    }

    @Test void finalReviewRequestContainsAllCandidatesFullLessonsAndCandidateReceipts()throws Exception {
        var reviewer=new ContextGuardReviewer("unused","gemini-test",URI.create("https://example.invalid"),json,null,(s,n)->{});
        var request=reviewer.request(f.f.input,ContextGuard.unavailable(),inventory());
        FailureLessons.verifyPayload(request);
        var payload=json.readTree(request);var data=json.readTree(payload.at("/contents/0/parts/0/text").asText());
        assertEquals(inventory().path("candidates").size(),data.path("conditionCandidates").size());
        assertEquals("exception:condition-1",data.at("/conditionCandidates/0/id").asText());
        assertTrue(payload.at("/generationConfig/responseJsonSchema/properties/conditionResolutions/items/properties/targets/items/properties/scope").isObject());
        assertFalse(data.at("/conditionCandidates/0").has("reason"));
        var prior=json.createObjectNode();prior.putArray("inspections");prior.putArray("decisions");
        var repair=reviewer.repairRequest(request,prior,f.f.input);
        assertTrue(repair.at("/generationConfig/responseJsonSchema/properties/conditionResolutions").isMissingNode());
        assertEquals(data.path("conditionCandidates"),json.readTree(repair.at("/contents/0/parts/0/text").asText()).path("conditionCandidates"));
    }

    @Test void absentDuplicateAndInvalidCandidateReceiptsCannotClearPendingInventory() {
        assertEquals(inventory(),ContextGuardConditionReview.checked(json.createObjectNode(),inventory(),f.f.input,json));
        var duplicate=root();((ArrayNode)duplicate.path("conditionResolutions")).add(duplicate.at("/conditionResolutions/0").deepCopy());
        var checked=ContextGuardConditionReview.checked(duplicate,inventory(),f.f.input,json);
        assertEquals(1,checked.path("unlinkedCandidateIds").size());assertTrue(checked.has("resolutionFailure"));
        var empty=json.createObjectNode();empty.putArray("conditionResolutions");
        assertEquals(1,ContextGuardConditionReview.checked(empty,inventory(),f.f.input,json).path("unlinkedCandidateIds").size());
    }

    @Test void proposedLinkStaysPendingUntilExactConditionAndClaimReachReturnedCard() {
        var checked=ContextGuardConditionReview.checked(root(),inventory(),f.f.input,json);
        assertTrue(checked.path("unlinkedCandidateIds").isEmpty());
        var empty=new ContextGuard.Report("completed",List.of(),0);
        assertEquals("partial",ContextGuard.withConditionInventory(empty,checked).status());
        var link=checked.at("/proposedLinks/0");
        var anchor=new ContextGuard.Quote(link.path("claimSourceId").asText(),link.at("/assessment/claimQuote").asText());
        var correct=new ContextGuard.Quote(link.path("qualifierSourceId").asText(),link.path("qualifierQuote").asText());
        for(String quote:List.of("unrelated span",correct.quote())) {
            var card=new ContextGuard.Card("c","condition","조건",anchor,List.of(new ContextGuard.Quote(correct.sourceId(),quote)),"해설","범위");
            var report=ContextGuard.withConditionInventory(new ContextGuard.Report("completed",List.of(card),0),checked);
            assertEquals(quote.equals(correct.quote())?"completed":"partial",report.status());
            assertEquals(quote.equals(correct.quote())?0:1,ContextGuard.missingConditionLinks(report,checked).size());
        }
        assertTrue(checked.path("unlinkedCandidateIds").isEmpty()); // no mutation of audit input
    }

    @Test void negativeReceiptNeedsExplicitDirectionAndCompleteComparedShortSource() {
        var root=root();var row=(ObjectNode)root.at("/conditionResolutions/0");
        row.put("status","no_applicable_claim");row.putArray("targets");
        String text=f.f.input.passages().get(1).text();
        var comparison=row.putArray("consideredClaims").addObject().put("claimSourceId","other")
            .put("claimQuote",text).put("reason","별도 작업을 비교했습니다.");
        var absent=ContextGuardConditionReview.checked(root,inventory(),f.f.input,json);
        assertEquals(1,absent.path("unlinkedCandidateIds").size());
        comparison.put("claimMeaning","다른 작업을 안내합니다.").put("conditionEffectOnClaim","해당 조건은 이 작업의 범위를 제한하지 않는다고 판단했습니다.");
        var complete=ContextGuardConditionReview.checked(root,inventory(),f.f.input,json);
        assertEquals(1,complete.path("noApplicableClaimCandidateIds").size());
        comparison.put("claimQuote",text.substring(0,Math.min(5,text.length()-1)));
        var truncated=ContextGuardConditionReview.checked(root,inventory(),f.f.input,json);
        assertEquals(1,truncated.path("unlinkedCandidateIds").size());
        assertTrue(truncated.path("noApplicableClaimCandidateIds").isEmpty());
        assertEquals("no_applicable_claim",row.path("status").asText());
    }
}
