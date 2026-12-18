package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Map;

/** Opt-in control for matched research: preserve even an absent thinking configuration. */
final class ResearchCapturedThinking {
    static boolean enabled(JsonNode task,boolean capturedContract) {
        if(!task.has("useCapturedThinking"))return false;
        if(!capturedContract||!task.path("useCapturedThinking").isBoolean())
            throw new IllegalArgumentException("useCapturedThinking requires a boolean on a captured research contract");
        boolean enabled=task.path("useCapturedThinking").asBoolean();
        if(enabled&&task.has("thinkingLevel"))
            throw new IllegalArgumentException("Captured thinking and thinkingLevel cannot both be specified");
        return enabled;
    }

    static JsonNode configure(JsonNode request,String model,String requested,boolean preserve,ObjectMapper mapper) {
        var copy=request.deepCopy();
        if(!preserve&&QualityResearchRunnerTest.researchThinkingModel(model))
            ((ObjectNode)copy.path("generationConfig")).set("thinkingConfig",
                mapper.valueToTree(Map.of("thinkingLevel",requested.isEmpty()?"HIGH":requested)));
        return copy;
    }
}
