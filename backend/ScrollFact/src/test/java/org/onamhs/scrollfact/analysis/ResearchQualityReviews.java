package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Explicit manual observations, bound to an exact request and response; never inferred from HTTP status. */
final class ResearchQualityReviews {
    static List<Map<String,Object>> rows(Path root, JsonNode ledger, JsonNode reviews) throws Exception {
        if(!reviews.isArray())throw new IllegalArgumentException("Quality reviews must be an array");
        var tasks=new HashMap<String,JsonNode>();
        for(var task:ledger)tasks.put(task.path("label").asText(),task);
        var rows=new ArrayList<Map<String,Object>>();var seen=new HashSet<String>();
        for(var review:reviews) {
            String label=review.path("label").asText(),criterion=review.path("criterion").asText();
            String verdict=review.path("verdict").asText(),rubric=review.path("rubric").asText();
            if(!label.matches("[a-zA-Z0-9_-]+")||criterion.isBlank()||rubric.isBlank()
                ||!Set.of("pass","fail","partial","not_assessed").contains(verdict)
                ||!seen.add(label+"\n"+rubric+"\n"+criterion))throw new IllegalArgumentException("Invalid or duplicate quality observation");
            for(String field:List.of("requestSha256","responseSha256","reviewer","evidence"))
                if(!review.path(field).isTextual()||review.path(field).asText().isBlank())throw new IllegalArgumentException("Missing review binding/evidence");
            var task=tasks.get(label);String state="matched";
            var response=root.resolve(label+"-response.json");
            if(task==null)state="missing_task";
            else if(!review.path("requestSha256").asText().equals(task.path("requestSha256").asText()))state="request_changed";
            else if(!Files.isRegularFile(response))state="missing_response";
            else if(!review.path("responseSha256").asText().equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(response)))))state="response_changed";
            var row=new LinkedHashMap<String,Object>();row.put("label",label);
            row.put("model",task==null?null:task.path("model").asText());row.put("contract",task==null?null:task.path("contract").asText());
            row.put("rubric",rubric);row.put("criterion",criterion);row.put("bindingStatus",state);
            row.put("verdict",state.equals("matched")?verdict:"not_assessed");
            for(String field:List.of("reviewer","evidence","requestSha256","responseSha256"))row.put(field,review.path(field).asText());
            rows.add(row);
        }
        return rows;
    }
}
