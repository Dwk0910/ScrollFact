package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

class ContextRepairRepeatTest {
    final ObjectMapper json=new ObjectMapper();
    final ContextGuardTest f=new ContextGuardTest();
    ObjectNode patch(JsonNode original) {
        var patch=json.createObjectNode();
        patch.putArray("inspections").add(original.path("inspections").get(1).deepCopy());
        var repeat=(ObjectNode)original.path("decisions").get(0).deepCopy();
        repeat.put("replacesDecisionIndex",0);
        ((ObjectNode)repeat.at("/card/anchor")).put("quote",f.input.document().title());
        patch.putArray("decisions").add(repeat);
        var added=repeat.deepCopy();added.put("replacesDecisionIndex",-1);
        ((ObjectNode)added.at("/card/anchor")).put("sourceId","p1").put("quote","사용을 제한합니다.");
        ((ObjectNode)added.path("card")).put("explanation","제한은 정규 수업에만 적용되며 긴급 연락은 허용돼요.");
        ((ArrayNode)patch.path("decisions")).add(added);return patch;
    }
    @Test void expandedRepeatLeavesOriginalUntouchedAndDoesNotDiscardIndependentRepair()throws Exception {
        var original=f.review("supported");var before=original.deepCopy();
        var result=ContextGuard.checkedRepair(original,patch(original),Set.of("p1"),f.input);
        assertEquals(before,original);
        assertEquals(2,result.path("decisions").size());
        assertEquals(original.path("decisions").get(0),result.path("decisions").get(0));
        assertEquals(2,ContextGuard.reviewed(result,f.input).cards().size());
    }
    @Test void changedMeaningScopeOrNarrowedEvidenceIsNotAnIgnoredRepeat()throws Exception {
        for(String change:List.of("explanation","scope","quote","sourceId")) {
            var original=f.review("supported");var patch=patch(original);var repeat=(ObjectNode)patch.at("/decisions/0");
            switch(change) {
                case "explanation" -> ((ObjectNode)repeat.path("card")).put("explanation","모든 상황에서 금지돼요.");
                case "scope" -> repeat.put("scope","모든 시간");
                case "quote" -> ((ObjectNode)repeat.at("/card/anchor")).put("quote","금지");
                case "sourceId" -> ((ObjectNode)repeat.at("/card/anchor")).put("sourceId","p8").put("quote","정규 수업");
            }
            assertThrows(IllegalArgumentException.class,()->ContextGuard.checkedRepair(original,patch,Set.of("p1"),f.input),change);
        }
    }
    @Test
    @EnabledIfEnvironmentVariable(named="SCROLLFACT_REPAIR_REPEAT_REPLAY",matches=".+")
    void replayCompleteCapturedRepairWithoutAdditionalAi()throws Exception {
        var path=Path.of(System.getenv("SCROLLFACT_REPAIR_REPEAT_REPLAY")).toAbsolutePath();var root=path.getParent();
        var plan=json.readTree(Files.readString(path));
        var data=json.readTree(Files.readString(root.resolve(plan.path("case").asText())));
        var input=ReferenceReaderResearch.input(data,ResearchPassages.read(data,json),json);
        var original=json.readTree(Files.readString(root.resolve(plan.path("original").asText())));
        var patch=json.readTree(Files.readString(root.resolve(plan.path("patch").asText())));
        var request=json.readTree(Files.readString(root.resolve(plan.path("request").asText())));
        var requestData=json.readTree(request.at("/contents/0/parts/0/text").asText());
        var targets=new LinkedHashSet<String>();requestData.path("repairSourceIds").forEach(x->targets.add(x.asText()));
        var merged=ContextGuard.checkedRepair(original,patch,targets,input);
        var result=ContextGuard.reviewed(merged,input);
        var inventory=json.readTree(Files.readString(root.resolve(plan.path("inventory").asText())));
        inventory=ContextGuardConditionReview.checked(original,inventory,input,json);
        inventory=ContextGuardConditionReview.checked(merged,inventory,input,json);
        result=ContextGuard.withConditionInventory(result,inventory);
        assertEquals(plan.path("expectedCards").asInt(),result.cards().size());
        assertEquals(plan.path("expectedStatus").asText(),result.status());
        assertEquals(original.at("/decisions/0"),merged.at("/decisions/0"));
        assertEquals(plan.path("expectedSourceReceipts").asInt(),result.coverage().reviewedSourceIds().size());
        var output=root.resolve(plan.path("output").asText());
        if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite replay evidence");
        var artifact=json.createObjectNode().put("externalAiCalls",0).put("semanticAccuracyVerified",false);
        artifact.set("report",json.valueToTree(result));artifact.set("merged",merged);
        Files.writeString(output,json.writerWithDefaultPrettyPrinter().writeValueAsString(artifact));
    }
}
