package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResearchCapturedThinkingTest {
    final ObjectMapper json=new ObjectMapper();
    ObjectNode request() {
        var r=json.createObjectNode();r.putObject("generationConfig").put("maxOutputTokens",16000);
        r.putObject("systemInstruction").put("unchanged","instruction");return r;
    }
    @Test void absentConfigurationStaysAbsentAndMetadataReportsProviderDefault()throws Exception {
        var r=request();var copy=ResearchCapturedThinking.configure(r,"gemini-3.5-flash-lite","",true,json);
        assertEquals(r,copy);assertFalse(copy.path("generationConfig").has("thinkingConfig"));
        var record=json.createObjectNode();new ResearchThinkingMetadata(record,"",false).finalRequest(json.writeValueAsBytes(copy),json);
        assertEquals("provider_default",record.path("thinkingLevel").asText());
        assertEquals("unspecified",record.path("requestedThinkingLevel").asText());
    }
    @Test void existingConfigurationAndOtherFieldsAreKeptExactly() {
        var r=request();((ObjectNode)r.path("generationConfig")).putObject("thinkingConfig")
            .put("thinkingBudget",1024).put("includeThoughts",false);
        var copy=ResearchCapturedThinking.configure(r,"gemini-4-hydrogen","",true,json);
        assertEquals(r,copy);assertNotSame(r,copy);
    }
    @Test void defaultStillUsesHighAndExplicitSettingStillWorksWithoutMutatingInput() {
        var r=request();
        assertEquals("HIGH",ResearchCapturedThinking.configure(r,"gemini-3.5-flash-lite","",false,json).at("/generationConfig/thinkingConfig/thinkingLevel").asText());
        assertEquals("MEDIUM",ResearchCapturedThinking.configure(r,"gemini-4-hydrogen","MEDIUM",false,json).at("/generationConfig/thinkingConfig/thinkingLevel").asText());
        assertEquals(r,ResearchCapturedThinking.configure(r,"other-model","",false,json));
        assertFalse(r.path("generationConfig").has("thinkingConfig"));
    }
    @Test void optionIsStrictAndCannotSilentlyOverrideAPlanSetting() {
        var task=json.createObjectNode();assertFalse(ResearchCapturedThinking.enabled(task,true));
        task.put("useCapturedThinking",true);assertTrue(ResearchCapturedThinking.enabled(task,true));
        assertThrows(IllegalArgumentException.class,()->ResearchCapturedThinking.enabled(task,false));
        task.put("thinkingLevel","");assertThrows(IllegalArgumentException.class,()->ResearchCapturedThinking.enabled(task,true));
        task.remove("thinkingLevel");task.put("useCapturedThinking","true");
        assertThrows(IllegalArgumentException.class,()->ResearchCapturedThinking.enabled(task,true));
        task.put("useCapturedThinking",false);assertFalse(ResearchCapturedThinking.enabled(task,true));
    }
}
