package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.io.IOException;
import java.util.*;

/** Observes request configuration only; never changes a request or infers provider execution. */
final class ResearchThinkingMetadata {
    private final ObjectNode record;
    private final boolean allProductionRequestsObservable;

    ResearchThinkingMetadata(ObjectNode record,String requested,boolean allProductionRequestsObservable) {
        this.record=record;this.allProductionRequestsObservable=allProductionRequestsObservable;
        record.put("requestedThinkingLevel",requested==null||requested.isBlank()?"unspecified":requested);
        record.put("thinkingLevel","not_observed");
        record.put("thinkingLevelProvenance","no_request_observed");
        record.put("thinkingObservationScope","none");
        record.put("thinkingObservationComplete",false);
        record.putArray("thinkingRequests");
    }

    void finalRequest(byte[] bytes,ObjectMapper mapper)throws IOException {
        if(!record.path("thinkingRequests").isEmpty())throw new IllegalStateException("Direct request already observed");
        append("direct-request",mapper.readTree(bytes),"final_request_bytes",true);
    }

    void productionEvent(String stage,JsonNode data) {
        if(stage.endsWith("-request"))append(stage,data,"production_request_observer",allProductionRequestsObservable);
    }

    private void append(String stage,JsonNode request,String provenance,boolean complete) {
        var config=request.at("/generationConfig/thinkingConfig");
        String level;
        if(config.has("thinkingLevel")) {
            level=config.path("thinkingLevel").isTextual()&&!config.path("thinkingLevel").asText().isBlank()
                ?config.path("thinkingLevel").asText():"invalid_configuration";
        } else if(config.has("thinkingBudget")) {
            level=config.path("thinkingBudget").isIntegralNumber()?"budget_configured":"invalid_configuration";
        } else level=config.isMissingNode()||config.isObject()?"provider_default":"invalid_configuration";
        var requests=(ArrayNode)record.path("thinkingRequests");
        int sequence=requests.size()+1;
        var observed=requests.addObject().put("sequence",sequence).put("stage",stage)
            .put("thinkingLevel",level).put("thinkingLevelProvenance",provenance);
        var recordedConfig=observed.putObject("thinkingConfig");
        for(String field:List.of("thinkingLevel","thinkingBudget","includeThoughts"))
            if(config.has(field))recordedConfig.set(field,config.path(field).deepCopy());
        var configurations=new LinkedHashSet<JsonNode>();var levels=new LinkedHashSet<String>();
        for(var item:requests) {
            // Outputting thoughts is separate from the configured reasoning level/budget.
            var effective=(ObjectNode)item.path("thinkingConfig").deepCopy();effective.remove("includeThoughts");
            configurations.add(effective);levels.add(item.path("thinkingLevel").asText());
        }
        var observedLevels=record.putArray("observedThinkingLevels");levels.forEach(observedLevels::add);
        record.put("thinkingLevel",!complete?"not_observed_for_all_stages":configurations.size()==1?levels.iterator().next():"mixed");
        record.put("thinkingLevelProvenance",provenance);
        record.put("thinkingObservationScope",provenance.equals("final_request_bytes")?"single_request":complete?"observed_production_requests":"partial_production_requests");
        record.put("thinkingObservationComplete",complete);
        if(complete&&configurations.size()==1)record.set("thinkingConfiguration",configurations.iterator().next().deepCopy());
        else record.remove("thinkingConfiguration");
    }
}
