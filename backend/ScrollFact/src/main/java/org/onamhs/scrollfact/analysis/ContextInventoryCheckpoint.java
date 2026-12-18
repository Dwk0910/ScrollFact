package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import java.security.MessageDigest;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Internal, source-bound collection checkpoint; never a proof of semantic correctness. */
final class ContextInventoryCheckpoint {
    private ContextInventoryCheckpoint() {}
    static String fingerprint(EvaluationInput input,ObjectMapper mapper) {
        return fingerprint(input,ContextGuardSourceScope.body(input),mapper);
    }
    static String fingerprint(EvaluationInput input,ContextGuardSourceScope scope,ObjectMapper mapper) {
        scope.requireInput(input);
        try {
            var request=ContextGuardConditionInventory.request(input,scope,mapper);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(normalized(request,mapper))));
        } catch(Exception failure) {throw new IllegalStateException("Cannot fingerprint condition input",failure);}
    }
    static JsonNode checked(JsonNode checkpoint,EvaluationInput input,ObjectMapper mapper) {
        return checked(checkpoint,input,ContextGuardSourceScope.body(input),mapper);
    }
    static JsonNode checked(JsonNode checkpoint,EvaluationInput input,ContextGuardSourceScope scope,ObjectMapper mapper) {
        scope.requireInput(input);
        if(!fingerprint(input,scope,mapper).equals(checkpoint.path("inputFingerprint").asText()))
            throw new IllegalArgumentException("Condition checkpoint input or instructions changed");
        var raw=ContextGuardSourceSignals.envelope(checkpoint,mapper);
        return ContextGuardConditionInventory.validate(raw,input,scope,mapper);
    }
    /** Import a historical local snapshot only after checking its actual request against current input. */
    static JsonNode fromRecordedRequest(JsonNode request,JsonNode inventory,EvaluationInput input,ObjectMapper mapper)throws Exception {
        return fromRecordedRequest(request,inventory,input,ContextGuardSourceScope.body(input),mapper);
    }
    static JsonNode fromRecordedRequest(JsonNode request,JsonNode inventory,EvaluationInput input,ContextGuardSourceScope scope,ObjectMapper mapper)throws Exception {
        scope.requireInput(input);
        var data=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        var selected=new LinkedHashSet<String>();
        if(!data.path("inspectionSourceIds").isArray())throw new IllegalArgumentException("Missing inspection IDs");
        for(var id:data.path("inspectionSourceIds"))if(!id.isTextual()||!selected.add(id.asText()))throw new IllegalArgumentException("Invalid inspection IDs");
        var canonical=ContextGuardConditionInventory.request(input,selected,scope,mapper);
        if(!normalized(request,mapper).equals(normalized(canonical,mapper))
            &&!normalized(request,mapper).equals(normalized(ContextInventoryTransport.request(canonical,mapper),mapper)))
            throw new IllegalArgumentException("Recorded condition request does not match current input");
        var result=ContextGuardConditionInventory.validate(ContextGuardSourceSignals.envelope(inventory,mapper),input,selected,scope,mapper);
        ((ObjectNode)result).put("inputFingerprint",fingerprint(input,scope,mapper));
        return result;
    }
    private static JsonNode normalized(JsonNode request,ObjectMapper mapper)throws Exception {
        var copy=request.deepCopy();
        var body=mapper.readTree(copy.at("/contents/0/parts/0/text").asText());
        ((ObjectNode)copy.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(sorted(body,mapper)));
        return sorted(copy,mapper);
    }
    private static JsonNode sorted(JsonNode value,ObjectMapper mapper) {
        if(value.isArray()) {var a=mapper.createArrayNode();value.forEach(v->a.add(sorted(v,mapper)));return a;}
        if(value.isObject()) {var o=mapper.createObjectNode();var names=new TreeSet<String>();value.fieldNames().forEachRemaining(names::add);names.forEach(k->o.set(k,sorted(value.get(k),mapper)));return o;}
        return value;
    }
}
