package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardSignalReviewTest {
    final ObjectMapper json=new ObjectMapper();
    final ContextGuardSourceSignalsTest f=new ContextGuardSourceSignalsTest();
    ObjectNode review(EvaluationInput input,String sourceId,String disposition) {
        var signal=ContextGuardSourceSignals.scan(input,Set.of(sourceId)).get(0);
        return json.createObjectNode().put("signalId",signal.id()).put("sourceId",sourceId)
            .put("quote",ContextGuardQuoteReferences.sources(input).get(sourceId)).put("disposition",disposition)
            .put("reason","이 표식은 수학 기호나 용어 자체를 설명하며 다른 주장의 적용 범위를 한정하지 않습니다.");
    }
    ObjectNode reviewed(ObjectNode raw,ObjectNode... reviews) {
        var receipts=raw.putArray("signalReviews");for(var review:reviews)receipts.add(review);return raw;
    }
    JsonNode validate(JsonNode raw,EvaluationInput input) {return ContextGuardConditionInventory.validate(raw,input,json);}
    Set<String> strings(JsonNode values) {return f.strings(values);}

    @Test void explicitNonQualificationReviewClosesOnlyTheSignalAndRemainsAModelJudgment() {
        for(String text:List.of("The solutions are x = ±3.","The term plus or minus names this mathematical symbol.","오차 범위라는 용어를 설명합니다.")) {
            var input=f.input(text);var raw=reviewed(f.output(f.none("s0")),review(input,"s0","no_qualification"));
            String before=raw.toString();var result=validate(raw,input);
            assertEquals(before,raw.toString());assertEquals(raw.path("inspections"),result.path("inspections"));
            assertEquals(raw.path("signalReviews"),result.path("signalReviews"));
            assertEquals("reviewed_no_qualification",result.at("/sourceSignals/0/status").asText());
            assertEquals("model_signal_review",result.at("/sourceSignals/0/review/provenance").asText());
            assertFalse(result.at("/sourceSignals/0/semanticValidated").asBoolean());
            assertFalse(result.at("/sourceSignals/0/review/semanticValidated").asBoolean());
            assertTrue(result.path("unreviewedSignalIds").isEmpty());assertTrue(result.path("unreviewedSourceIds").isEmpty());
            assertTrue(result.path("candidates").isEmpty());assertFalse(result.has("cards"));assertFalse(result.has("links"));
        }
    }

    @Test void MissingEmptyAndUncertainReceiptsDoNotTreatNoneAsAnExplicitReview() {
        var input=f.input("The solutions are x = ±3.");
        for(var raw:List.of(f.output(f.none("s0")),reviewed(f.output(f.none("s0"))),
            reviewed(f.output(f.none("s0")),review(input,"s0","uncertain")))) {
            var result=validate(raw,input);
            assertEquals(Set.of("s0"),strings(result.path("unreviewedSourceIds")));
            assertEquals("unreviewed",result.at("/sourceSignals/0/status").asText());
        }
        var uncertainSource=f.none("s0").put("status","uncertain");
        var result=validate(reviewed(f.output(uncertainSource),review(input,"s0","no_qualification")),input);
        assertTrue(result.path("unreviewedSignalIds").isEmpty());
        assertEquals(Set.of("s0"),strings(result.path("unreviewedSourceIds"))); // Does not clear the source inspection.
    }

    @Test void explicitReviewTakesPriorityOverCandidateContainmentWithoutRemovingThatCandidate() {
        String text="Measurements are 33 ± 1 minutes.";var input=f.input(text);
        for(String disposition:List.of("no_qualification","uncertain")) {
            var result=validate(reviewed(f.output(f.found("s0",text)),review(input,"s0",disposition)),input);
            assertEquals(1,result.path("candidates").size());assertEquals(text,result.at("/candidates/0/quote").asText());
            assertEquals("s0:condition-1",result.at("/sourceSignals/0/representedCandidateIds/0").asText());
            assertEquals(disposition.equals("uncertain")?"unreviewed":"reviewed_no_qualification",result.at("/sourceSignals/0/status").asText());
            assertEquals(disposition.equals("uncertain")?1:0,result.path("unreviewedSignalIds").size());
            assertEquals(1,result.path("unlinkedCandidateIds").size());
        }
        var bad=review(input,"s0","no_qualification").put("quote","±");
        var result=validate(reviewed(f.output(f.found("s0",text)),bad),input);
        assertEquals(1,result.path("candidates").size());assertEquals(1,result.path("unreviewedSignalIds").size());
    }

    @Test void forgedPartialAndDuplicateReceiptsLeaveTheirSignalPendingAndPreserveIndependentWork() {
        var input=f.input("x = ±3.","오차 범위라는 용어 설명입니다.","Members may reserve two rooms.");
        var variants=new ArrayList<ObjectNode>();
        variants.add(review(input,"s0","no_qualification").put("sourceId","s1"));
        variants.add(review(input,"s0","no_qualification").put("sourceId","unknown"));
        variants.add(review(input,"s0","no_qualification").put("signalId","invented"));
        variants.add(review(input,"s0","no_qualification").put("quote","±"));
        variants.add(review(input,"s0","no_qualification").put("quote","x = ±4."));
        variants.add(review(input,"s0","no_qualification").put("reason"," "));
        variants.add(review(input,"s0","no_qualification").put("disposition","none"));
        var missing=review(input,"s0","no_qualification");missing.remove("quote");variants.add(missing);
        for(var bad:variants) {
            var raw=reviewed(f.output(f.none("s0"),f.none("s1"),f.found("s2","Members may reserve two rooms.")),bad,review(input,"s1","no_qualification"));
            var result=validate(raw,input);
            assertEquals(Set.of("s0"),strings(result.path("unreviewedSignalSourceIds")));
            assertEquals("reviewed_no_qualification",result.at("/sourceSignals/1/status").asText());
            assertEquals(1,result.path("candidates").size());assertFalse(result.path("signalReviewIssues").isEmpty());
        }
        var duplicate=reviewed(f.output(f.none("s0"),f.none("s1"),f.none("s2")),
            review(input,"s0","no_qualification"),review(input,"s0","uncertain"),review(input,"s1","no_qualification"));
        var checked=validate(duplicate,input);
        assertEquals(2,checked.path("signalReviewIssues").size());assertEquals(3,checked.path("signalReviews").size());
        assertEquals(Set.of("s0"),strings(checked.path("unreviewedSignalSourceIds")));
        assertEquals(checked.path("sourceSignals"),validate(ContextGuardSourceSignals.envelope(checked,json),input).path("sourceSignals"));
    }

    @Test void malformedIndividualReceiptCannotEraseAnIndependentExplicitReview() {
        var input=f.input("x = ±3.","오차 범위라는 용어 설명입니다.");
        for(JsonNode malformed:List.of(json.getNodeFactory().nullNode(),json.getNodeFactory().textNode("none"))) {
            var raw=reviewed(f.output(f.none("s0"),f.none("s1")),review(input,"s1","no_qualification"));
            ((ArrayNode)raw.path("signalReviews")).add(malformed);
            var checked=validate(raw,input);
            assertEquals(Set.of("s0"),strings(checked.path("unreviewedSignalSourceIds")));
            assertEquals("reviewed_no_qualification",checked.at("/sourceSignals/1/status").asText());
        }
        var raw=f.output(f.none("s0"),f.none("s1"));raw.put("signalReviews","none");
        var checked=validate(raw,input);
        assertEquals(2,checked.path("unreviewedSignalIds").size());assertFalse(checked.path("signalReviewIssues").isEmpty());
    }

    @Test void longSourceRequiresUniqueExactContextContainingTheEntireLocatedMarker() {
        String context="The expression x = ±3 denotes two mathematical roots.";
        String text="a".repeat(1300)+". "+context+" "+"z".repeat(1300);
        var input=f.input(text);
        var receipt=review(input,"s0","no_qualification").put("quote",context);
        assertTrue(validate(reviewed(f.output(f.none("s0")),receipt),input).path("unreviewedSignalIds").isEmpty());
        for(String quote:List.of("±",context.replace("±3","±4"),"The expression x =")) {
            var bad=review(input,"s0","no_qualification").put("quote",quote);
            assertEquals(1,validate(reviewed(f.output(f.none("s0")),bad),input).path("unreviewedSignalIds").size());
        }
        var repeated=f.input(text+" "+context);
        assertEquals(2,validate(reviewed(f.output(f.none("s0")),review(repeated,"s0","no_qualification").put("quote",context)),repeated).path("unreviewedSignalIds").size());
    }

    @Test void whitespaceAroundALongSourceMarkerIsNotContextIncludingUnicodeSpaces() {
        for(String padding:List.of("± "," \t±\n","\u00a0±\u2009")) {
            String context="A "+padding+" B";
            var input=f.input("a".repeat(1300)+context+"z".repeat(1300));
            var bare=review(input,"s0","no_qualification").put("quote",padding);
            assertEquals(1,validate(reviewed(f.output(f.none("s0")),bare),input).path("unreviewedSignalIds").size());
            var withContext=review(input,"s0","no_qualification").put("quote",context);
            assertTrue(validate(reviewed(f.output(f.none("s0")),withContext),input).path("unreviewedSignalIds").isEmpty());
        }
    }

    @Test void checkpointAndDownstreamReconstructionPreserveAndRevalidateEveryReview()throws Exception {
        var input=f.input("x = ±3.","Members may reserve two rooms.");
        var raw=reviewed(f.output(f.none("s0"),f.found("s1","Members may reserve two rooms.")),review(input,"s0","no_qualification"));
        var inventory=(ObjectNode)validate(raw,input);inventory.put("inputFingerprint",ContextInventoryCheckpoint.fingerprint(input,json));
        var restored=ContextInventoryCheckpoint.checked(inventory,input,json);
        assertEquals(inventory.path("signalReviews"),restored.path("signalReviews"));
        assertTrue(restored.path("unreviewedSignalIds").isEmpty());
        var recorded=ContextInventoryCheckpoint.fromRecordedRequest(ContextGuardConditionInventory.request(input,json),inventory,input,json);
        assertEquals(restored.path("signalReviews"),recorded.path("signalReviews"));
        var data=ContextGuardConditionReview.data(inventory,json);
        var linked=ContextGuardConditionLinker.validate(json.createObjectNode().set("resolutions",json.createArrayNode()),data,input,json);
        assertEquals(inventory.path("signalReviews"),linked.path("signalReviews"));
        assertEquals("reviewed_no_qualification",linked.at("/sourceSignals/0/status").asText());
        assertFalse(strings(linked.path("unreviewedSourceIds")).contains("s0"));
        assertEquals(inventory.path("signalReviews"),ContextGuardConnectionGraph.inventory(data,input,json).path("signalReviews"));
        var result=ContextGuardConditionReview.checked(json.createObjectNode().set("conditionResolutions",json.createArrayNode()),inventory,input,json);
        assertEquals(inventory.path("signalReviews"),result.path("signalReviews"));
        assertEquals("reviewed_no_qualification",result.at("/sourceSignals/0/status").asText());
        ((ObjectNode)inventory.at("/signalReviews/0")).put("quote","x = ±4.");
        assertEquals(Set.of("s0"),strings(ContextInventoryCheckpoint.checked(inventory,input,json).path("unreviewedSignalSourceIds")));
    }

    @Test void unrequestedReceiptCannotBecomeAcceptedWhenBatchesAreCombined() {
        var input=f.input("x = ±3.","오차 범위라는 용어 설명입니다.");
        var raw=reviewed(f.output(f.none("s0")),review(input,"s1","no_qualification"));
        var batch=ContextInventoryIsolation.checked(raw,input,Set.of("s0"),json);
        assertEquals("unrequested_signal",batch.at("/signalReviews/0/rejectedAtCollectionScope").asText());
        var combined=ContextGuardSourceSignals.envelope(batch,json);((ArrayNode)combined.path("inspections")).add(f.none("s1"));
        var result=validate(combined,input);
        assertEquals(Set.of("s0","s1"),strings(result.path("unreviewedSignalSourceIds")));
        assertEquals("unreviewed",result.at("/sourceSignals/1/status").asText());
        assertFalse(result.path("signalReviewIssues").isEmpty());
    }

    @Test void newerDuplicateReviewsNeverBecomeFirstWinsAndMissingReviewDoesNotWithdrawEarlierReview() {
        var input=f.input("x = ±3.");var previous=json.createArrayNode().add(review(input,"s0","no_qualification"));
        assertEquals(previous,ContextGuardSourceSignals.mergeReviews(previous,json.createArrayNode(),json));
        var newer=json.createArrayNode().add(review(input,"s0","no_qualification")).add(review(input,"s0","uncertain"));
        var merged=ContextGuardSourceSignals.mergeReviews(previous,newer,json);
        assertEquals(2,merged.size());
        var raw=f.output(f.none("s0"));raw.set("signalReviews",merged);
        assertEquals(1,validate(raw,input).path("unreviewedSignalIds").size());
    }

    ObjectNode checkpoint(EvaluationInput input,ObjectNode raw) {
        var checked=(ObjectNode)validate(raw,input);checked.put("inputFingerprint",ContextInventoryCheckpoint.fingerprint(input,json));return checked;
    }
    JsonNode resumeOnce(EvaluationInput input,JsonNode checkpoint,ObjectNode response)throws Exception {
        var requests=new ArrayList<JsonNode>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            requests.add(json.readTree(exchange.getRequestBody()));
            byte[] reply=json.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",json.writeValueAsString(response)))))),
                "usageMetadata",Map.of("promptTokenCount",10,"candidatesTokenCount",5)));
            exchange.sendResponseHeaders(200,reply.length);exchange.getResponseBody().write(reply);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,1,10000,30000,1000,0,1000000,1));
            var result=new ContextGuardInventoryCollector(json,caller).collect(input,"test","gemini-test",
                URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate"),caller.budget(),(s,n)->{},checkpoint);
            assertNull(result.failureCode());assertEquals(1,requests.size());
            assertEquals(Set.of("s0"),strings(json.readTree(requests.get(0).at("/contents/0/parts/0/text").asText()).path("inspectionSourceIds")));
            return result.inventory();
        } finally {server.stop(0);}
    }

    @Test void resumedValidCandidateCanFinishOlderUncertainInvalidAndOutOfScopeSignalReviews()throws Exception {
        String old="Members may reserve two rooms.";String measure="Measurements are 33 ± 1 minutes.";
        var input=f.input(old+" "+measure);
        for(var prior:List.of(review(input,"s0","uncertain"),review(input,"s0","no_qualification").put("quote","invented"),
            review(input,"s0","no_qualification").put("rejectedAtCollectionScope","unrequested_signal"))) {
            var before=checkpoint(input,reviewed(f.output(f.found("s0",old)),prior));
            assertEquals(1,before.path("unreviewedSignalIds").size());
            var result=resumeOnce(input,before,reviewed(f.output(f.found("s0",measure))));
            assertTrue(result.path("unreviewedSignalIds").isEmpty());assertTrue(result.path("unreviewedSourceIds").isEmpty());
            assertTrue(result.path("signalReviews").isEmpty());assertEquals(2,result.path("candidates").size());
            assertEquals(before.at("/candidates/0"),result.at("/candidates/0"));
            assertEquals("represented_by_candidate",result.at("/sourceSignals/0/status").asText());
            assertTrue(ContextInventoryCheckpoint.checked(result,input,json).path("unreviewedSignalIds").isEmpty());
            assertTrue(ContextGuardConditionLinker.inventory(ContextGuardConditionReview.data(result,json),input,json).path("unreviewedSourceIds").isEmpty());
        }
    }

    @Test void unknownAndNullPriorReviewsAreScopedAndRecoverOnAValidatedCandidateResume()throws Exception {
        String old="Members may reserve two rooms.";String measurement="Measurements are 33 ± 1 minutes.";
        var input=f.input(old+" "+measurement);
        for(JsonNode prior:List.of(review(input,"s0","no_qualification").put("signalId","invented"),json.getNodeFactory().nullNode())) {
            var raw=f.output(f.found("s0",old));raw.putArray("signalReviews").add(prior.deepCopy());String original=raw.toString();
            var before=checkpoint(input,raw);
            assertEquals(original,raw.toString());
            assertEquals(prior,before.at("/signalReviews/0/rejectedReceipt/original"));
            assertEquals("server_unidentified_review_scope_v1",before.at("/signalReviews/0/rejectedReceipt/provenance").asText());
            assertEquals("s0",before.at("/signalReviews/0/sourceId").asText());
            assertTrue(before.at("/signalReviews/0/disposition").isMissingNode());
            assertEquals(1,before.path("unreviewedSignalIds").size());
            String saved=before.toString();
            var result=resumeOnce(input,before,reviewed(f.output(f.found("s0",measurement))));
            assertEquals(saved,before.toString()); // The previous diagnostic/raw receipt is not rewritten.
            assertTrue(result.path("signalReviews").isEmpty());assertTrue(result.path("unreviewedSourceIds").isEmpty());
            assertEquals(2,result.path("candidates").size());assertEquals(before.at("/candidates/0"),result.at("/candidates/0"));
            assertTrue(ContextInventoryCheckpoint.checked(result,input,json).path("unreviewedSignalIds").isEmpty());
            assertTrue(ContextGuardConditionLinker.inventory(ContextGuardConditionReview.data(result,json),input,json).path("unreviewedSignalIds").isEmpty());
            // A new malformed receipt must still hold a new candidate; only older scoped rejection effects are removed.
            var fresh=f.output(f.found("s0",measurement));fresh.putArray("signalReviews").add(prior.deepCopy());
            assertEquals(1,validate(fresh,input).path("unreviewedSignalIds").size());
        }
    }

    @Test void unidentifiedReviewScopeNeverSpreadsAcrossBatchesOrErasesAnIndependentValidReview() {
        var input=f.input("Measurements are 33 ± 1 minutes.","Other measurements are 5 ± 2 minutes.","오차 범위라는 용어 설명입니다.");
        var firstRaw=reviewed(f.output(f.none("s0"),f.none("s2")),review(input,"s2","no_qualification"));
        ((ArrayNode)firstRaw.path("signalReviews")).addNull();
        var first=ContextInventoryIsolation.checked(firstRaw,input,Set.of("s0","s2"),json);
        assertEquals(Set.of("s0"),strings(first.path("unreviewedSignalSourceIds")));
        var secondRaw=f.output(f.none("s1"));secondRaw.putArray("signalReviews").addNull();
        var second=ContextInventoryIsolation.checked(secondRaw,input,Set.of("s1"),json);
        var combined=f.output(f.none("s0"),f.none("s1"),f.none("s2"));
        combined.set("signalReviews",ContextGuardSourceSignals.mergeReviews(first.path("signalReviews"),second.path("signalReviews"),json));
        var checked=validate(combined,input);
        assertEquals(Set.of("s0","s1"),strings(checked.path("unreviewedSignalSourceIds")));
        assertEquals("reviewed_no_qualification",checked.at("/sourceSignals/2/status").asText());
        var fresh=ContextInventoryIsolation.checked(reviewed(f.output(f.found("s0",input.passages().get(0).text()))),input,Set.of("s0"),json);
        var recovered=f.output(f.found("s0",input.passages().get(0).text()),f.none("s1"),f.none("s2"));
        recovered.set("signalReviews",ContextGuardSourceSignals.mergeReviewedBatch(checked.path("signalReviews"),fresh,input,json));
        var result=checkpoint(input,recovered);
        assertEquals(Set.of("s1"),strings(result.path("unreviewedSignalSourceIds")));
        assertEquals("represented_by_candidate",result.at("/sourceSignals/0/status").asText());
        assertEquals("reviewed_no_qualification",result.at("/sourceSignals/2/status").asText());
        assertEquals(Set.of("s1"),strings(ContextInventoryCheckpoint.checked(result,input,json).path("unreviewedSignalSourceIds")));
        var pending=result.path("signalReviews").findValues("sourceId");
        assertTrue(pending.stream().anyMatch(id->id.asText().equals("s1")));
        // No signal-bearing source means an unknown receipt remains diagnostic only; it cannot create a signal.
        var noSignal=f.input("Read more.");var malformed=f.output(f.none("s0"));malformed.putArray("signalReviews").addNull();
        var none=validate(malformed,noSignal);
        assertTrue(none.path("sourceSignals").isEmpty());assertTrue(none.path("candidates").isEmpty());
        assertFalse(none.path("signalReviewIssues").isEmpty());
        assertEquals(none.path("signalReviews"),validate(ContextGuardSourceSignals.envelope(none,json),noSignal).path("signalReviews"));
    }

    @Test void resumedCandidateCannotOverrideIncomingUncertainOrInvalidReview()throws Exception {
        String old="Members may reserve two rooms.";String measure="Measurements are 33 ± 1 minutes.";
        var input=f.input(old+" "+measure);
        for(var latest:List.of(review(input,"s0","uncertain"),review(input,"s0","no_qualification").put("quote","±"))) {
            var before=checkpoint(input,reviewed(f.output(f.found("s0",old)),review(input,"s0","uncertain")));
            var result=resumeOnce(input,before,reviewed(f.output(f.found("s0",measure)),latest));
            assertEquals(1,result.path("unreviewedSignalIds").size());assertEquals(2,result.path("candidates").size());
            assertEquals("unreviewed",result.at("/sourceSignals/0/status").asText());
            assertEquals(latest,result.at("/signalReviews/0"));
        }
    }

    @Test void missingReviewOnResumeDoesNotWithdrawAnEarlierValidNonQualificationReview()throws Exception {
        var input=f.input("The solutions are x = ±3.");
        for(var response:List.of(f.output(f.none("s0")),reviewed(f.output(f.none("s0"))))) {
            var before=checkpoint(input,reviewed(f.output(f.none("s0").put("status","uncertain")),review(input,"s0","no_qualification")));
            var result=resumeOnce(input,before,response);
            assertEquals(before.path("signalReviews"),result.path("signalReviews"));
            assertEquals("reviewed_no_qualification",result.at("/sourceSignals/0/status").asText());
            assertTrue(result.path("unreviewedSourceIds").isEmpty());
        }
    }

    @Test void latestSourceUncertaintySurvivesAccumulatedCandidatesAndANonQualificationReview()throws Exception {
        String old="Members may reserve two rooms.";var input=f.input(old+" The expression x = ±3 has two roots.");
        var before=checkpoint(input,f.output(f.found("s0",old)));
        var latest=f.none("s0").put("status","uncertain").put("reason","이 원문의 역할은 아직 판단하지 못했습니다.");
        var result=resumeOnce(input,before,reviewed(f.output(latest),review(input,"s0","no_qualification")));
        assertEquals(before.path("candidates"),result.path("candidates"));
        assertEquals("found",result.at("/inspections/0/status").asText());
        assertEquals(latest,result.at("/inspections/0/latestInspection"));
        assertTrue(result.path("unreviewedSignalIds").isEmpty());
        assertEquals(Set.of("s0"),strings(result.path("unreviewedSourceIds")));
        assertEquals(Set.of("s0"),strings(ContextInventoryCheckpoint.checked(result,input,json).path("unreviewedSourceIds")));
        var resolution=json.createObjectNode();var row=resolution.putArray("resolutions").addObject()
            .put("candidateId","s0:condition-1").put("status","no_applicable_claim").put("reason","다른 원문 주장이 없습니다.");
        row.putArray("targets");row.putArray("consideredClaims");
        var linked=ContextGuardConditionLinker.validate(resolution,ContextGuardConditionReview.data(result,json),input,json);
        assertTrue(linked.path("unlinkedCandidateIds").isEmpty());
        assertEquals(Set.of("s0"),strings(linked.path("unreviewedSourceIds")));assertEquals("partial",linked.path("status").asText());
        var repaired=resumeOnce(input,result,f.output(f.none("s0")));
        assertEquals(before.path("candidates"),repaired.path("candidates"));
        assertEquals("none",repaired.at("/inspections/0/latestInspection/status").asText());
        assertTrue(repaired.path("unreviewedSourceIds").isEmpty());
    }

    @Test void malformedOrRecursiveLatestInspectionCannotDisappearDuringCheckpointOrLinkerRestoration() {
        String text="Members may reserve two rooms. x = ±3.";var input=f.input(text);
        var variants=new ArrayList<ObjectNode>();
        variants.add(f.none("foreign"));variants.add(f.none("s0").put("reason",""));
        variants.add(f.none("s0").put("status","invalid"));variants.add(f.found("s0","invented quote"));
        variants.add(f.found("s0",text).put("status","uncertain"));
        var recursive=f.none("s0");recursive.set("latestInspection",f.none("s0"));variants.add(recursive);
        for(var latest:variants) {
            var before=checkpoint(input,reviewed(f.output(f.found("s0",text)),review(input,"s0","no_qualification")));
            ((ObjectNode)before.at("/inspections/0")).set("latestInspection",latest);
            assertThrows(ReaderValidationFailure.class,()->ContextInventoryCheckpoint.checked(before,input,json));
            assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionLinker.inventory(ContextGuardConditionReview.data(before,json),input,json));
        }
    }

    @Test void collectorPreservesReviewsAcrossBatchesAndOnlyReopensAnInvalidReviewOnResume()throws Exception {
        var input=f.input("x = ±3.","오차 범위라는 용어 설명입니다.");
        var inspected=new ArrayList<String>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/generate",exchange->{
            var request=json.readTree(exchange.getRequestBody());var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
            var sourceId=data.at("/inspectionSourceIds/0").asText();inspected.add(sourceId);
            var raw=reviewed(f.output(f.none(sourceId)),review(input,sourceId,"no_qualification"));
            byte[] reply=json.writeValueAsBytes(Map.of("candidates",List.of(Map.of("finishReason","STOP","content",Map.of("parts",List.of(Map.of("text",json.writeValueAsString(raw)))))),
                "usageMetadata",Map.of("promptTokenCount",10,"candidatesTokenCount",5)));
            exchange.sendResponseHeaders(200,reply.length);exchange.getResponseBody().write(reply);exchange.close();
        });server.start();
        try {
            var caller=new GeminiCaller(new GeminiCallPolicy(1,4,10000,30000,1000,0,1000000,1));
            var collector=new ContextGuardInventoryCollector(json,caller,1);var endpoint=URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/generate");
            var first=collector.collect(input,"test","gemini-test",endpoint,caller.budget(),(s,n)->{});
            assertNull(first.failureCode());assertEquals(List.of("s0","s1"),inspected);
            assertEquals(2,first.inventory().path("signalReviews").size());assertTrue(first.inventory().path("unreviewedSourceIds").isEmpty());
            var resumed=collector.collect(input,"test","gemini-test",endpoint,caller.budget(),(s,n)->{},first.inventory());
            assertEquals(List.of("s0","s1"),inspected);assertEquals(first.inventory().path("signalReviews"),resumed.inventory().path("signalReviews"));
            var corrupted=first.inventory().deepCopy();((ObjectNode)corrupted.at("/signalReviews/1")).put("quote","invented");
            var repaired=collector.collect(input,"test","gemini-test",endpoint,caller.budget(),(s,n)->{},corrupted);
            assertEquals(List.of("s0","s1","s1"),inspected);assertTrue(repaired.inventory().path("unreviewedSourceIds").isEmpty());
            assertEquals(2,repaired.inventory().path("signalReviews").size());
            assertEquals(first.inventory().at("/signalReviews/0"),repaired.inventory().at("/signalReviews/0"));
        } finally {server.stop(0);}
    }
}
