package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResearchThinkingMetadataTest {
    final ObjectMapper mapper=new ObjectMapper();
    ObjectNode request(String level) {
        var request=mapper.createObjectNode();request.putArray("contents");
        var generation=request.putObject("generationConfig");
        if(level!=null)generation.putObject("thinkingConfig").put("thinkingLevel",level);
        return request;
    }

    @Test void finalCapturedHighIsRecordedEvenWhenPlanOmitsThinking()throws Exception {
        var record=mapper.createObjectNode();var observed=new ResearchThinkingMetadata(record,"",false);
        byte[] wire=ResearchRequestOrder.normalize(mapper.writeValueAsBytes(request("HIGH")),mapper);
        byte[] before=wire.clone();observed.finalRequest(wire,mapper);
        assertEquals("unspecified",record.path("requestedThinkingLevel").asText());
        assertEquals("HIGH",record.path("thinkingLevel").asText());
        assertEquals("final_request_bytes",record.path("thinkingLevelProvenance").asText());
        assertEquals(1,record.at("/thinkingRequests/0/sequence").asInt());
        assertTrue(record.path("thinkingObservationComplete").asBoolean());
        assertArrayEquals(before,wire);
    }

    @Test void anExplicitPlanDoesNotOverrideWhatTheFinalRequestActuallySends()throws Exception {
        var record=mapper.createObjectNode();var observed=new ResearchThinkingMetadata(record,"HIGH",false);
        observed.finalRequest(mapper.writeValueAsBytes(request(null)),mapper);
        assertEquals("HIGH",record.path("requestedThinkingLevel").asText());
        assertEquals("provider_default",record.path("thinkingLevel").asText());
        assertTrue(record.path("thinkingConfiguration").isObject());
        assertTrue(record.path("thinkingConfiguration").isEmpty());
    }

    @Test void allProductionRequestStagesRetainMixedSettingsWithoutLastStageWinning() {
        var record=mapper.createObjectNode();var observed=new ResearchThinkingMetadata(record,"",true);
        observed.productionEvent("context-inventory-request",request(null));
        var high=request("HIGH");observed.productionEvent("context-graph-request",high);
        ((ObjectNode)high.at("/generationConfig/thinkingConfig")).put("thinkingLevel","LOW");
        observed.productionEvent("context-graph-output",high);
        observed.productionEvent("context-anchor-request",request("HIGH"));
        assertEquals("mixed",record.path("thinkingLevel").asText());
        assertEquals("production_request_observer",record.path("thinkingLevelProvenance").asText());
        assertEquals(3,record.path("thinkingRequests").size());
        assertEquals("HIGH",record.at("/thinkingRequests/1/thinkingConfig/thinkingLevel").asText());
        assertEquals(3,record.at("/thinkingRequests/2/sequence").asInt());
        assertFalse(record.has("thinkingConfiguration"));
    }

    @Test void noObserverAndPartlyObservedCoordinatorsDoNotInventACompleteSetting() {
        var record=mapper.createObjectNode();var observed=new ResearchThinkingMetadata(record,"HIGH",false);
        assertEquals("not_observed",record.path("thinkingLevel").asText());
        observed.productionEvent("body-initial-request",request("HIGH"));
        assertEquals("not_observed_for_all_stages",record.path("thinkingLevel").asText());
        assertEquals("partial_production_requests",record.path("thinkingObservationScope").asText());
        assertFalse(record.path("thinkingObservationComplete").asBoolean());
        assertEquals("HIGH",record.at("/observedThinkingLevels/0").asText());
        assertFalse(record.has("thinkingConfiguration"));
    }

    @Test void repairChangesCannotBeHiddenBehindTheInitialRequestSetting() {
        var record=mapper.createObjectNode();var observed=new ResearchThinkingMetadata(record,"",true);
        observed.productionEvent("initial-request",request("HIGH"));
        observed.productionEvent("boundary-repair-request",request("LOW"));
        assertEquals("mixed",record.path("thinkingLevel").asText());
        assertEquals("LOW",record.at("/thinkingRequests/1/thinkingLevel").asText());
        assertEquals("boundary-repair-request",record.at("/thinkingRequests/1/stage").asText());
    }

    @Test void budgetSettingsRemainDistinctFromProviderDefaultAndFromEachOther()throws Exception {
        var record=mapper.createObjectNode();var observed=new ResearchThinkingMetadata(record,"",true);
        var request=request(null);
        ((ObjectNode)request.path("generationConfig")).putObject("thinkingConfig").put("thinkingBudget",-1);
        observed.productionEvent("initial-request",request);
        assertEquals("budget_configured",record.path("thinkingLevel").asText());
        assertEquals(-1,record.at("/thinkingConfiguration/thinkingBudget").asInt());
        ((ObjectNode)request.at("/generationConfig/thinkingConfig")).put("thinkingBudget",0);
        observed.productionEvent("repair-request",request);
        assertEquals("mixed",record.path("thinkingLevel").asText());
        assertEquals(-1,record.at("/thinkingRequests/0/thinkingConfig/thinkingBudget").asInt());
    }
}
