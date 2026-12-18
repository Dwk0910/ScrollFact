package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Scope/address regressions, not a claim that quoted replies are semantically correct. */
class ContextGuardConversationConnectionsTest {
    final ObjectMapper json=new ObjectMapper();
    final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org/discussion","Sharing files"),List.of(
        new Passage("claim","#question","All files are private."),
        new Passage("other","#question p","You can edit file names."),
        new Passage("comment-1","#reply-a","Files shared by public link are visible to anyone holding the link."),
        new Passage("comment-2","#reply-b","Only administrators can export files."),
        new Passage("image-1","img","An image caption.")),List.of(),List.of(),null,
        new DocumentContext("",Map.of(),List.of(),List.of(new SourceQuotation("comment-1","All files are private.")),
            Map.of("claim","Question author","other","Question author","comment-1","Reply author A","comment-2","Reply author B")));
    final ContextGuardSourceScope scope=ContextGuardSourceScope.conversation(input);

    ObjectNode data() {
        var root=json.createObjectNode().put("contextScope","conversation-v1");
        root.put("conditionInventoryFingerprint",ContextInventoryCheckpoint.fingerprint(input,scope,json));
        var rows=root.putObject("conditionInventory").putArray("inspections");
        scope.texts().forEach((id,text)->{
            var row=rows.addObject().put("sourceId",id).put("status",id.startsWith("comment-")?"found":"none").put("reason","원문에 쓰인 범위입니다.");
            var items=row.putArray("items");
            if(id.startsWith("comment-"))items.addObject().put("quote",text).put("kind","condition").put("reason","답글 작성자가 설명한 조건입니다.");
        });return root;
    }
    ObjectNode graph() {
        var root=json.createObjectNode();var rows=root.putArray("resolutions");
        var first=rows.addObject().put("candidateId","comment-1:condition-1").put("status","proposed");
        first.putArray("targets").addObject().put("sourceId","claim").put("startPart",0).put("endPart",0);first.putArray("considered");
        var second=rows.addObject().put("candidateId","comment-2:condition-1").put("status","no_target_proposed");second.putArray("targets");
        second.putArray("considered").addObject().put("sourceId","other").put("startPart",0).put("endPart",0);
        return root;
    }
    ObjectNode impact() {
        return json.createObjectNode().put("claimSourceId","claim").put("claimQuote",scope.texts().get("claim"))
            .put("claimRole","assertion").put("target","파일 열람").put("time","공개 링크가 있는 상태")
            .put("scope","링크를 가진 사람").put("relation","답글 작성자는 공개 링크 파일의 열람 범위를 설명합니다.")
            .put("claimAction","원글 작성자의 비공개 설명").put("qualifierAction","답글 작성자의 공개 링크 열람 설명").put("applicability","narrows_general");
    }
    ObjectNode audit() {
        var root=json.createObjectNode();var rows=root.putArray("inspections");
        scope.texts().forEach((id,text)->{
            var row=rows.addObject().put("sourceId",id).put("status",id.equals("comment-1")?"qualifies":"none").put("reason","원문 내 대조 후보입니다.");
            var impacts=row.putArray("impacts");if(id.equals("comment-1"))impacts.add(impact());
        });return root;
    }
    JsonNode body(JsonNode request)throws Exception {return json.readTree(request.at("/contents/0/parts/0/text").asText());}
    Set<String> strings(JsonNode array){var ids=new LinkedHashSet<String>();array.forEach(x->ids.add(x.asText()));return ids;}

    @Test void allRequestsRetainReplyOwnersAndQuotesWithoutTurningThemIntoOriginalAuthorFacts()throws Exception {
        for(var request:List.of(ContextGuardConnectionGraph.request(data(),input,scope,json),
                ContextGuardConditionLinker.request(data(),input,scope,json),ContextGuardQualificationAudit.request(input,scope,json))) {
            var supplied=body(request);var texts=new LinkedHashMap<String,String>();
            supplied.path("passages").forEach(p->texts.put(p.path("id").asText(),p.path("text").asText()));
            assertEquals(scope.texts(),texts);assertFalse(texts.containsKey("image-1"));
            assertEquals("conversation-v1",supplied.path("contextScope").asText());
            var registry=supplied.path("sourceRegistry");assertEquals(5,registry.size());
            assertEquals("Reply author A",registry.get(3).path("sourceOwner").asText());
            assertEquals("comment",registry.get(3).path("kind").asText());
            assertTrue(registry.get(3).at("/quotations/0/speaker").isNull());
            assertEquals("All files are private.",registry.get(3).at("/quotations/0/text").asText());
            assertTrue(request.at("/systemInstruction/parts/0/text").asText().contains(ContextGuardSourceScope.CONVERSATION_PROMPT));
            FailureLessons.verifyPayload(json.writeValueAsBytes(request));
        }
    }
    @Test void graphUsesExplicitReplyIdsAndKeepsMissingReceiptsUnreviewed() {
        var result=ContextGuardConnectionGraph.validate(graph(),data(),input,scope,json);
        assertEquals("graph_proposed_not_quality_proof",result.path("status").asText());
        assertEquals("comment-1",result.at("/proposedLinks/0/qualifierSourceId").asText());
        assertEquals("claim",result.at("/proposedLinks/0/claimSourceId").asText());
        assertEquals(2,result.path("unverifiedCandidateIds").size());
        assertEquals("conversation-v1",result.path("contextScope").asText());
        var missing=graph();((ArrayNode)missing.path("resolutions")).remove(1);
        assertEquals(Set.of("comment-2:condition-1"),strings(ContextGuardConnectionGraph.validate(missing,data(),input,scope,json).path("unreviewedCandidateIds")));
        var omitted=data();((ArrayNode)omitted.at("/conditionInventory/inspections")).remove(4);
        assertEquals(Set.of("comment-2"),strings(ContextGuardConnectionGraph.validate(missing,omitted,input,scope,json).path("collectionUnreviewedSourceIds")));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.validate(graph(),data(),input,json));
    }
    @Test void batchesCannotChangeScopeOrOriginalCandidateSnapshot() {
        var data=data();var batches=ContextGuardConnectionGraph.batches(data,input,1,scope,json);
        var outputs=new ArrayList<JsonNode>();
        for(int i=0;i<2;i++){var row=json.createObjectNode();row.putArray("resolutions").add(graph().path("resolutions").get(i));outputs.add(row);}
        var result=ContextGuardConnectionGraph.merge(data,batches,outputs,input,scope,json);
        assertTrue(result.path("unreviewedCandidateIds").isEmpty());
        var changed=new ArrayList<>(batches);var batch=(ObjectNode)batches.get(1).deepCopy();batch.put("contextScope","body-v1");changed.set(1,batch);
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.merge(data,changed,outputs,input,scope,json));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.batches(data,input,1,json));
        var selected=data();selected.putArray("selectedCandidateIds").add("image-1:condition-1");
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.validate(graph(),selected,input,scope,json));
    }
    @Test void qualificationIsScopeBoundAndDoesNotPublishDifferentActionsOrWrongSourceQuotes() {
        var result=ContextGuardQualificationAudit.validate(audit(),input,scope,json);
        assertEquals("inspected_not_quality_proof",result.path("status").asText());
        assertEquals("comment-1",result.at("/proposedLinks/0/qualifierSourceId").asText());
        var held=audit();((ObjectNode)held.at("/inspections/3/impacts/0")).put("applicability","different_action");
        var pending=ContextGuardQualificationAudit.validate(held,input,scope,json);
        assertTrue(pending.path("proposedLinks").isEmpty());assertEquals(1,pending.path("heldLinks").size());
        assertTrue(strings(pending.path("unreviewedSourceIds")).containsAll(Set.of("claim","comment-1")));
        var bad=audit();((ObjectNode)bad.at("/inspections/3/impacts/0")).put("claimQuote",scope.texts().get("comment-2"));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(bad,input,scope,json));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(audit(),input,json));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.repairTargets(audit(),json.createObjectNode(),input,scope,json));
    }
    @Test void linkerMaintainsReplyCandidateIdentityAndHoldsMalformedSibling() {
        var output=json.createObjectNode();var rows=output.putArray("resolutions");
        var first=rows.addObject().put("candidateId","comment-1:condition-1").put("status","linked").put("reason","答글과 원글의 열람 범위 대조");
        var targets=first.putArray("targets");targets.add(impact());
        var malformed=impact();malformed.put("claimSourceId","comment-2");targets.add(malformed);
        var second=rows.addObject().put("candidateId","comment-2:condition-1").put("status","unresolved").put("reason","적용 대상이 불분명합니다.");second.putArray("targets");
        var result=ContextGuardConditionLinker.validate(output,data(),input,scope,json);
        assertEquals(1,result.path("proposedLinks").size());assertEquals(1,result.path("rejectedTargets").size());
        assertEquals("comment-1:condition-1",result.at("/proposedLinks/0/candidateId").asText());
        assertEquals(Set.of("comment-1:condition-1","comment-2:condition-1"),strings(result.path("unlinkedCandidateIds")));
        assertEquals("conversation-v1",result.path("contextScope").asText());
        var collected=ContextGuardConditionLinker.inventory(data(),input,scope,json);
        var references=ContextGuardConditionLinker.linkReferences(collected,input,scope,json);
        assertTrue(java.util.stream.StreamSupport.stream(references.spliterator(),false).anyMatch(r->r.path("candidateId").asText().equals("comment-1:condition-1")&&r.path("claimSourceId").asText().equals("comment-2")));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionLinker.validate(output,data(),input,json));
    }
    @Test void bodyDefaultsMatchExplicitBodyAndRejectChangedConversationSnapshot()throws Exception {
        var fixture=new ContextGuardConditionLinkerTest();var data=fixture.data();var input=fixture.f.input;var body=ContextGuardSourceScope.body(input);
        assertEquals(ContextGuardConnectionGraph.request(data,input,json),ContextGuardConnectionGraph.request(data,input,body,json));
        assertEquals(ContextGuardConditionLinker.request(data,input,json),ContextGuardConditionLinker.request(data,input,body,json));
        assertEquals(ContextGuardQualificationAudit.request(input,json),ContextGuardQualificationAudit.request(input,body,json));
        assertEquals(ContextGuardConditionLinker.validate(fixture.output(),data,input,json),ContextGuardConditionLinker.validate(fixture.output(),data,input,body,json));
        assertFalse(body(ContextGuardConnectionGraph.request(data,input,json)).has("contextScope"));
        var changed=new ArrayList<>(this.input.passages());changed.set(2,new Passage("comment-1","#reply-a","The reply changed."));
        var changedInput=new EvaluationInput(this.input.document(),changed,List.of(),List.of(),null,this.input.context());
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConnectionGraph.request(data(),changedInput,scope,json));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationAudit.validate(audit(),changedInput,scope,json));
        assertThrows(ReaderValidationFailure.class,()->ContextCrossSourceComparison.checked(json.createObjectNode(),changedInput,scope,json));
    }
    @Test void comparisonUsesConversationSourceMapAndDoesNotExpandBodyRequestsSilently()throws Exception {
        var root=json.createObjectNode();var row=root.putArray("inspections").addObject().put("sourceId","claim").put("status","reviewed").put("finding","needs_link");
        row.putArray("relatedSourceIds").add("comment-1");row.putArray("comparisons").addObject().put("sourceId","comment-1").put("quote",scope.texts().get("comment-1")).put("effect","qualifies").put("reason","答글 작성자의 설명과 원글의 표현을 대조합니다.");
        assertEquals("needs_link",ContextCrossSourceComparison.checked(root,input,scope,json).at("/inspections/0/finding").asText());
        assertEquals("uncertain",ContextCrossSourceComparison.checked(root,input).at("/inspections/0/finding").asText());
        var reviewer=new ContextGuardReviewer("unused","gemini-test",java.net.URI.create("https://example.invalid"),json,null,(s,n)->{});
        var request=(ObjectNode)json.readTree(reviewer.request(input,ContextGuard.unavailable()));
        assertThrows(ReaderValidationFailure.class,()->ContextCrossSourceComparison.request(request.deepCopy(),scope,json));
        var payload=(ObjectNode)body(request);var passages=payload.putArray("passages");scope.texts().forEach((id,text)->passages.addObject().put("id",id).put("text",text));
        ((ObjectNode)request.at("/contents/0/parts/0")).put("text",json.writeValueAsString(payload));
        ContextCrossSourceComparison.request(request,scope,json);
        assertEquals("conversation-v1",body(request).path("contextScope").asText());
        assertThrows(ReaderValidationFailure.class,()->ContextCrossSourceComparison.request(request.deepCopy(),json));
        assertThrows(ReaderValidationFailure.class,()->ContextCrossSourceComparison.checked(ContextCrossSourceComparison.checked(root,input,scope,json),input));
    }
}
