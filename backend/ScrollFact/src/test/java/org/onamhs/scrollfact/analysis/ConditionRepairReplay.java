package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Offline saved-stage replay. Revalidates source quotes; never trusts saved links as facts. */
final class ConditionRepairReplay {
    static JsonNode inventory(JsonNode data,EvaluationInput input,ObjectMapper mapper) {
        if(!data.has("conditionInventory"))return null;
        var raw=ContextGuardConditionInventory.validate(mapper.createObjectNode().set("inspections",data.at("/conditionInventory/inspections")),input,mapper);
        return ContextGuardConditionReview.checked(data.path("previousReview"),raw,input,mapper);
    }
    static Set<String> targets(JsonNode data,EvaluationInput input,ObjectMapper mapper) {
        var prior=data.path("previousReview");
        var targets=new LinkedHashSet<>(ContextGuard.repairTargets(prior,input));
        for(var link:ContextGuard.missingConditionLinks(ContextGuard.reviewed(prior,input),inventory(data,input,mapper))) {
            targets.add(link.path("claimSourceId").asText());targets.add(link.path("qualifierSourceId").asText());
        }
        return targets;
    }
    static JsonNode request(ContextGuardReviewer reviewer,JsonNode data,EvaluationInput input,ObjectMapper mapper)throws Exception {
        var inventory=inventory(data,input,mapper);var prior=data.path("previousReview");
        var missing=ContextGuard.missingConditionLinks(ContextGuard.reviewed(prior,input),inventory);
        var payload=reviewer.repairRequest(reviewer.request(input,ContextGuard.unavailable(),inventory),prior,input,targets(data,input,mapper),missing);
        if(data.path("repairEvidenceOnly").asBoolean()) {
            var body=(com.fasterxml.jackson.databind.node.ObjectNode)mapper.readTree(payload.at("/contents/0/parts/0/text").asText());
            body.set("previousReview",evidenceOnly(prior,mapper));
            for(var link:body.path("unrepresentedConditionLinks"))
                ((com.fasterxml.jackson.databind.node.ObjectNode)link).set("assessment",mapper.createObjectNode().put("claimQuote",link.at("/assessment/claimQuote").asText()));
            ((com.fasterxml.jackson.databind.node.ObjectNode)payload.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(body));
            var system=(com.fasterxml.jackson.databind.node.ObjectNode)payload.at("/systemInstruction/parts/0");
            system.put("text",system.path("text").asText()+"\nSAVED EVIDENCE VIEW: previousReview retains only existing decision indices and original quotations, not generated explanations or source verdicts. Do not regenerate unchanged cards. Re-evaluate the missing condition relations from the original passages. Relation candidates are hypotheses, not verdicts. Use the preserved zero-based decision index only when expanding that exact existing card.");
        }
        return payload;
    }
    static JsonNode evidenceOnly(JsonNode prior,ObjectMapper mapper) {
        var evidence=mapper.createObjectNode();var rows=evidence.putArray("decisions");
        for(var decision:prior.path("decisions")) {
            var card=rows.addObject().putObject("card");
            for(String field:List.of("kind","anchor","related"))card.set(field,decision.path("card").path(field).deepCopy());
        }
        return evidence;
    }
    static ContextGuard.Report result(JsonNode data,JsonNode patch,EvaluationInput input,ObjectMapper mapper) {
        var merged=ContextGuard.checkedRepair(data.path("previousReview"),patch,targets(data,input,mapper),input);
        var report=ContextGuard.reviewed(merged,input);var inventory=inventory(data,input,mapper);
        return inventory==null?report:ContextGuard.withConditionInventory(report,inventory);
    }
}
