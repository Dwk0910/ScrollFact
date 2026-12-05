package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
/** Local research provenance guard, not authentication or semantic validation. Bind when diagnostics are created. */
final class NarrativeReviewSnapshot {
    private static final ObjectMapper M=new ObjectMapper();
    static JsonNode bind(JsonNode input,List<Passage> passages) {
        if(!input.isObject()||input.has("reviewSnapshot"))throw invalid("REVIEW_SNAPSHOT_EXISTS");
        NarrativeRevisionResearch.targets(input,passages);
        var copy=(ObjectNode)input.deepCopy();copy.put("reviewSnapshotRequired",true);
        copy.putObject("reviewSnapshot").put("version",1).put("digest",digest(input,passages));
        return copy;
    }
    static void verify(JsonNode input,List<Passage> passages) {
        if(!input.has("reviewSnapshot")&&!input.path("reviewSnapshotRequired").asBoolean())return;
        var stamp=input.path("reviewSnapshot");
        if(!stamp.isObject()||stamp.size()!=2||!stamp.path("version").isInt()||stamp.path("version").asInt()!=1||!stamp.path("digest").isTextual())throw invalid("REVIEW_SNAPSHOT_INVALID");
        if(!stamp.path("digest").asText().equals(digest(input,passages)))throw invalid("REVIEW_SNAPSHOT_STALE");
    }
    private static String digest(JsonNode input,List<Passage> passages) {
        var state=M.createObjectNode();state.set("passages",M.valueToTree(passages));
        for(String field:List.of("document","sources","context","preparedUnits","draft","reviewUnitIds","questionGaps","reviewHints"))
            if(input.has(field))state.set(field,input.get(field));
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical(state).toString().getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static JsonNode canonical(JsonNode node) {
        if(node.isObject()) {
            var result=M.createObjectNode();var keys=new TreeSet<String>();node.fieldNames().forEachRemaining(keys::add);
            for(var key:keys)result.set(key,canonical(node.get(key)));return result;
        }
        if(node.isArray()) {var result=M.createArrayNode();node.forEach(x->result.add(canonical(x)));return result;}
        return node.deepCopy();
    }
    private static ReaderValidationFailure invalid(String reason){return new ReaderValidationFailure(reason,"/reviewSnapshot");}
}
