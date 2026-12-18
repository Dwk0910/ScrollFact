package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Candidate inspection contract. Exact grounding does not prove semantic adequacy. */
final class ContextInspectionEvidence {
    static final String INSTRUCTION="""
        For EVERY inspection, supply basis, claimQuote and localScopeQuote BEFORE its finding.
        basis is no_assertion, independent, local_qualification, external_qualification, or uncertain.
        claimQuote must be an exact nonempty quote from THIS source containing the assertion,
        except for no_assertion/uncertain where it may be empty. For local_qualification,
        localScopeQuote must quote the actual limiting words IN THIS SAME SOURCE.
        Never quote a different passage to justify local completeness. Other bases use an empty
        localScopeQuote. no_assertion maps to no_claim, independent/local_qualification to
        self_contained, external_qualification to needs_link, uncertain to uncertain.
        A title, caption, summary or speaker quotation may assert a result: its format is not
        a reason for no_assertion. independent means no qualification elsewhere changes the
        assertion; do not silently import another source's population or conditions.
        Do not invent a condition or a warning just to fill these fields.
        """;
    static void request(ObjectNode request,ObjectMapper mapper) {
        var schema=(ObjectNode)request.at("/generationConfig/responseJsonSchema/properties/inspections/items");
        var old=(ObjectNode)schema.path("properties");var properties=mapper.createObjectNode();
        properties.set("sourceId",old.path("sourceId"));
        properties.set("basis",mapper.valueToTree(Map.of("type","string","enum",List.of("no_assertion","independent","local_qualification","external_qualification","uncertain"))));
        properties.set("claimQuote",mapper.valueToTree(Map.of("type","string")));
        properties.set("localScopeQuote",mapper.valueToTree(Map.of("type","string")));
        old.fields().forEachRemaining(e->{if(!e.getKey().equals("sourceId"))properties.set(e.getKey(),e.getValue());});
        schema.set("properties",properties);
        ((ArrayNode)schema.path("required")).add("basis").add("claimQuote").add("localScopeQuote");
        var system=(ObjectNode)request.at("/systemInstruction/parts/0");
        system.put("text",system.path("text").asText()+"\n"+INSTRUCTION);
    }
    static JsonNode checked(JsonNode root,EvaluationInput input) {
        var result=root.deepCopy();var texts=ContextGuardQuoteReferences.sources(input);
        for(var row:result.path("inspections")) {
            String text=texts.get(row.path("sourceId").asText());
            String basis=row.path("basis").asText(),claim=row.path("claimQuote").asText(),scope=row.path("localScopeQuote").asText();
            String expected=switch(basis){case "no_assertion"->"no_claim";case "independent","local_qualification"->"self_contained";case "external_qualification"->"needs_link";default->"uncertain";};
            boolean valid=text!=null && row.path("claimQuote").isTextual() && row.path("localScopeQuote").isTextual()
                && expected.equals(row.path("finding").asText()) && !expected.equals("uncertain")
                && (claim.isEmpty()?basis.equals("no_assertion"):!claim.isBlank()&&claim.length()<=1200&&text.contains(claim))
                && (basis.equals("local_qualification")?!scope.isBlank()&&scope.length()<=1200&&text.contains(scope):scope.isEmpty());
            if(!valid && row instanceof ObjectNode object) {
                object.put("status","uncertain");object.put("finding","uncertain");object.putArray("relatedSourceIds");
                object.put("reason","동일 원문에 근거한 주장·조건 판단을 검증하지 못했습니다.");
            }
        }
        return result;
    }
}
