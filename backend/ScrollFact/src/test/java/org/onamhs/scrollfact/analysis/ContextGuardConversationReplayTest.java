package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Offline request/result identity checks; no model call or semantic quality claim. */
class ContextGuardConversationReplayTest {
    final ObjectMapper json=new ObjectMapper();
    final ContextGuardConversationConnectionsTest f=new ContextGuardConversationConnectionsTest();

    ObjectNode data() {
        var data=f.data();data.set("document",json.valueToTree(f.input.document()));
        data.set("context",json.valueToTree(f.input.context()));
        data.putArray("sources");var body=data.putArray("passages");var comments=data.putArray("comments");
        f.input.passages().forEach(p->{if(p.id().startsWith("comment-"))comments.add(json.valueToTree(p));else body.add(json.valueToTree(p));});
        return data;
    }
    @Test void fourSupportedReplayContractsPreserveSeparateCommentsAndMatchScopedProductionRequests()throws Exception {
        var data=data();var before=data.deepCopy();var passages=ResearchPassages.read(data,json);
        var input=ReferenceReaderResearch.input(data,passages,json);var scope=ContextGuardSourceScope.from(data,input);
        assertEquals(5,input.passages().size());assertTrue(scope.texts().containsKey("comment-2"));
        var requests=new LinkedHashMap<String,JsonNode>();
        requests.put("context-condition-inventory",ContextGuardStatementInventory.request(data,input,json));
        requests.put("context-connection-graph",ContextGuardConnectionGraph.request(data,input,scope,json));
        requests.put("context-condition-linker",ContextGuardConditionLinker.request(data,input,scope,json));
        requests.put("context-qualification-audit",ContextGuardQualificationAudit.request(input,scope,json));
        for(var entry:requests.entrySet()) {
            GroqResearchReplay.validateCaptured(entry.getKey(),data,entry.getValue(),passages,json);
            var payload=json.readTree(entry.getValue().at("/contents/0/parts/0/text").asText());
            assertEquals("conversation-v1",payload.path("contextScope").asText());
            assertEquals(5,payload.path("sourceRegistry").size());
            assertEquals("Reply author A",payload.at("/sourceRegistry/3/sourceOwner").asText());
            FailureLessons.verifyPayload(json.writeValueAsBytes(entry.getValue()));
        }
        var missingLinks=json.createObjectNode();missingLinks.putArray("resolutions");
        var outputs=Map.of("context-condition-inventory",data.path("conditionInventory"),
            "context-connection-graph",f.graph(),"context-condition-linker",missingLinks,"context-qualification-audit",f.audit());
        for(var entry:outputs.entrySet()) {
            var result=GroqResearchReplay.validateOutput(entry.getKey(),entry.getValue(),data,passages,json);
            assertEquals("conversation-v1",result.path("contextScope").asText());
            assertEquals(5,result.path("sourceRegistry").size());
        }
        assertEquals(before,data);
        var changed=before.deepCopy();((ObjectNode)changed.at("/context/sourceAuthors")).put("comment-1","Changed author");
        assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured("context-condition-inventory",changed,requests.get("context-condition-inventory"),passages,json));
    }

    @Test void statementInventoryIncludesReplySpansAndKeepsMissingReplyReceiptsPending()throws Exception {
        var data=data().put("statementInventory",true);var passages=ResearchPassages.read(data,json);
        var input=ReferenceReaderResearch.input(data,passages,json);
        var request=ContextGuardStatementInventory.request(data,input,json);
        GroqResearchReplay.validateCaptured("context-condition-inventory",data,request,passages,json);
        var payload=json.readTree(request.at("/contents/0/parts/0/text").asText());
        assertFalse(payload.at("/sourceStatements/comment-1").isEmpty());
        assertFalse(payload.at("/sourceStatements/comment-2").isEmpty());
        var result=GroqResearchReplay.validateOutput("context-condition-inventory",data.path("conditionInventory"),data,passages,json);
        var pending=new HashSet<String>();result.path("unreviewedSourceIds").forEach(id->pending.add(id.asText()));
        assertTrue(pending.containsAll(Set.of("comment-1","comment-2")));
        assertEquals(2,result.path("candidates").size());
        assertEquals("conversation-v1",result.path("contextScope").asText());
    }

    @Test void unsupportedConversationContractsFailBeforeRequestOrResponseCanFallBackToBody()throws Exception {
        var data=data();var passages=ResearchPassages.read(data,json);
        for(String contract:List.of("context-pair-probe","context-graph-review","context-graph-anchor-review",
                "context-condition-claim-review","context-review-replay","context-card-audit","context-claim-audit","perspective-reading-replay")) {
            var error=assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateCaptured(contract,data,json.createObjectNode(),passages,json));
            assertTrue(error.getMessage().contains("Conversation scope is not supported"));
            assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.validateOutput(contract,json.createObjectNode(),data,passages,json));
        }
        data.put("contextScope","unknown");
        assertThrows(ReaderValidationFailure.class,()->GroqResearchReplay.validateOutput("context-condition-inventory",json.createObjectNode(),data,passages,json));
    }

    @Test void preparationAndReplayCheckTheBranchThatWillActuallyExecute()throws Exception {
        var data=data();var input=ReferenceReaderResearch.input(data,ResearchPassages.read(data,json),json);
        var plan=json.createObjectNode().put("conditionInventory",true).put("graphReview",true);
        assertEquals("context-graph-review",ContextGuardPreparationResearchTest.selectedScopeContract(plan));
        assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.scope(ContextGuardPreparationResearchTest.selectedScopeContract(plan),data,input));
        plan.remove("graphReview");assertTrue(GroqResearchReplay.scope(ContextGuardPreparationResearchTest.selectedScopeContract(plan),data,input).isConversation());
        var replay=json.createObjectNode().put("contract","context-condition-inventory");replay.putArray("graphAnchorBatches");
        assertEquals("context-graph-anchor-review",ContextGuardReplayResearchTest.selectedScopeContract(replay));
        assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.scope(ContextGuardReplayResearchTest.selectedScopeContract(replay),data,input));
        replay.remove("graphAnchorBatches");assertTrue(GroqResearchReplay.scope(ContextGuardReplayResearchTest.selectedScopeContract(replay),data,input).isConversation());
        replay.remove("contract");assertThrows(IllegalArgumentException.class,()->GroqResearchReplay.scope(ContextGuardReplayResearchTest.selectedScopeContract(replay),data,input));
    }
}
