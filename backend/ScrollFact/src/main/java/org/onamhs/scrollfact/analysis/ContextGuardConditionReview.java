package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Candidate-specific receipts augment, rather than replace, original passage coverage. */
final class ContextGuardConditionReview {
    static ObjectNode data(JsonNode inventory,ObjectMapper mapper) {
        var data=mapper.createObjectNode();
        data.set("conditionInventory",ContextGuardSourceSignals.envelope(inventory,mapper));
        if(inventory.has("contextScope")) {
            data.set("contextScope",inventory.path("contextScope").deepCopy());
            data.set("conditionInventoryFingerprint",inventory.path("inputFingerprint").deepCopy());
        }
        data.put("omitCandidateReasons",true);
        return data;
    }
    static void request(ObjectNode payload,JsonNode inventory,EvaluationInput input,ObjectMapper mapper)throws Exception {
        if(inventory==null||inventory.path("candidates").isEmpty())return;
        var linker=ContextGuardConditionLinker.request(data(inventory,mapper),input,mapper);
        var schema=(ObjectNode)payload.at("/generationConfig/responseJsonSchema");
        ((ObjectNode)schema.path("properties")).set("conditionResolutions",linker.at("/generationConfig/responseJsonSchema/properties/resolutions").deepCopy());
        ((ArrayNode)schema.path("required")).add("conditionResolutions");
        var comparison=(ObjectNode)schema.at("/properties/conditionResolutions/items/properties/consideredClaims/items");
        var fields=(ObjectNode)comparison.path("properties");
        for(String field:java.util.List.of("claimMeaning","conditionEffectOnClaim")) {
            fields.set(field,mapper.createObjectNode().put("type","string"));
            ((ArrayNode)comparison.path("required")).add(field);
        }
        var system=(ObjectNode)payload.at("/systemInstruction/parts/0");
        system.put("text",system.path("text").asText()+"\nCONDITION-SPECIFIC REVIEW:\n"+
            ContextGuardConditionLinker.PROMPT+"\n"+ContextGuardConditionLinker.NEGATIVE_REVIEW+
            "\nRead the supplied conditionCandidates. Return their receipts in conditionResolutions alongside inspections and decisions. A source inspection marked self_contained does not resolve a condition candidate. Each linked target must also have a supported decision/card quoting that actual claim and this condition. No_applicable_claim requires comparing other claims, not merely repeating the condition. Keep all candidate IDs, including unresolved candidates."+
            "\nDIRECTION OF COMPARISON: In every consideredClaims entry, claimMeaning states what the OTHER claim asserts or tells the reader to do. conditionEffectOnClaim asks whether applying the CANDIDATE CONDITION changes the eligibility, method, certainty or scope of THAT CLAIM. Do not ask whether the claim changes the condition: that reverses the test. A condition and an action can occur at different numbered steps of the SAME operation. That alone is not a different operation. Quote the WHOLE compared source if it is at most 1200 characters; do not quote just its opening words and omit its action. For longer sources quote a complete assertion/action, preserving its scope."+
            "\nContrast: Claim 'Click Export' and condition 'Only workspace owners may export' concern the same export operation; the condition applies even though the instruction does not contradict it. 'Click Export does not change the owner rule' is an invalid negative explanation because its direction is reversed. Claim 'Rename the folder' and that export condition concern different operations; explain that the condition controls exporting, not renaming. Ordinary sequence alone does not require a warning, but an explicit eligibility/authentication/platform requirement on the operation is not merely navigation.");
    }
    static JsonNode checked(JsonNode root,JsonNode inventory,EvaluationInput input,ObjectMapper mapper) {
        if(inventory==null||inventory.path("candidates").isEmpty())return inventory;
        // Missing field is a missing review, never an implicit negative result.
        if(!root.path("conditionResolutions").isArray())return inventory;
        var rows=root.path("conditionResolutions").deepCopy();
        var sources=ContextGuardQuoteReferences.sources(input);
        for(var row:rows)if(row.path("status").asText().equals("no_applicable_claim")) {
            boolean complete=true;
            for(var comparison:row.path("consideredClaims")) {
                String original=sources.get(comparison.path("claimSourceId").asText());
                complete &= ContextGuardConditionInventory.nonblank(comparison,"claimMeaning")
                    &&ContextGuardConditionInventory.nonblank(comparison,"conditionEffectOnClaim");
                if(original!=null&&original.length()<=1200)
                    complete &= original.equals(comparison.path("claimQuote").asText());
            }
            if(!complete)((ObjectNode)row).put("status","unresolved");
        }
        var envelope=mapper.createObjectNode().set("resolutions",rows);
        try {
            var result=(ObjectNode)ContextGuardConditionLinker.validate(envelope,data(inventory,mapper),input,mapper);
            result.set("inspections",inventory.path("inspections").deepCopy());
            return result;
        } catch(ReaderValidationFailure failure) {
            var retained=(ObjectNode)inventory.deepCopy();
            retained.put("resolutionFailure",failure.reason+":"+failure.location);
            return retained;
        }
    }
}
