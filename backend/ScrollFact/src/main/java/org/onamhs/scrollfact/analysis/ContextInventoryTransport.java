package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** A wire-only source-keyed response. Stored inventories retain their existing array contract. */
final class ContextInventoryTransport {
    private ContextInventoryTransport() {}
    static final String INSTRUCTIONS="""
WIRE FORMAT FOR THIS CALL: inspections is an OBJECT, not an array. Its property names are the
source IDs listed in inspectionSourceIds. Fill each property's status, reason and items for ONLY
that exact source. Do not put sourceId inside a value, repeat a property, or write rows for the
other context passages. Do not continue the document after the last requested source. All original
passages remain context. These named slots ensure address identity, not semantic correctness.
Preserve uncertainty and the original quotes; never move a finding to a different slot to fill it.
inspectionSources repeats the exact requested sources at the end of the input. For each slot,
take quotes ONLY from that source's text. The full passages and structural context explain its
meaning but do not belong to its quote. A name, heading or signature does not inherit the prose
below it: collect only restrictions actually present in its own text, or return none/uncertain.
Likewise inspect the explanatory prose at its own ID even if its heading names the same subject.
Each item now contains startPart, endPart, kind and reason, NOT quote text. Select an inclusive,
contiguous range of quoteParts from that slot's inspectionSource only. The server restores the
unchanged original, including punctuation and code comments. Do not retype or paraphrase quotes,
use indices from another source, or add a sourceId to the item. Select all adjacent parts needed
to keep the condition and effect together, at most 1200 UTF-16 characters. These mechanical parts
are addresses, not new semantic paragraphs. An exact address does not prove a correct explanation.
""";

    static JsonNode request(JsonNode original,ObjectMapper mapper)throws Exception {
        var result=(ObjectNode)original.deepCopy();
        var data=(ObjectNode)mapper.readTree(result.at("/contents/0/parts/0/text").asText());
        var sources=new LinkedHashMap<String,JsonNode>();
        for(var source:data.path("passages")) {
            if(!source.path("id").isTextual()||!source.path("text").isTextual()
                ||sources.putIfAbsent(source.path("id").asText(),source)!=null)throw invalid("request_sources");
        }
        var focus=data.putArray("inspectionSources");
        for(var id:data.path("inspectionSourceIds")) {
            if(!sources.containsKey(id.asText()))throw invalid("request_source_missing");
            var source=(ObjectNode)sources.get(id.asText()).deepCopy();
            source.set("quoteParts",mapper.valueToTree(ContextGuardQuoteReferences.addresses(source.path("text").asText())));
            focus.add(source);
        }
        ((ObjectNode)result.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(data));
        var schema=(ObjectNode)result.at("/generationConfig/responseJsonSchema/properties");
        var row=(ObjectNode)schema.at("/inspections/items").deepCopy();
        if(!row.isObject()||!row.path("properties").has("sourceId"))throw invalid("request_shape");
        ((ObjectNode)row.path("properties")).remove("sourceId");
        // Repeating enum branches for every named source exceeds Gemini's schema state
        // budget. The server still validates status/kind against the canonical contract.
        ((ObjectNode)row.at("/properties/status")).remove("enum");
        ((ObjectNode)row.at("/properties/items/items/properties/kind")).remove("enum");
        var item=(ObjectNode)row.at("/properties/items/items");
        var itemFields=(ObjectNode)item.path("properties");itemFields.remove("quote");
        itemFields.set("startPart",mapper.createObjectNode().put("type","integer").put("minimum",0));
        itemFields.set("endPart",mapper.createObjectNode().put("type","integer").put("minimum",0));
        item.putArray("required").add("startPart").add("endPart").add("kind").add("reason");
        var required=row.putArray("required");required.add("status").add("reason").add("items");
        var keyed=mapper.createObjectNode().put("type","object").put("additionalProperties",false);
        var fields=keyed.putObject("properties");var keys=keyed.putArray("required");
        for(var id:data.path("inspectionSourceIds")) {
            if(!id.isTextual()||fields.has(id.asText()))throw invalid("request_ids");
            fields.set(id.asText(),row.deepCopy());keys.add(id.asText());
        }
        if(fields.isEmpty())throw invalid("request_ids");
        schema.set("inspections",keyed);
        var system=(ObjectNode)result.at("/systemInstruction/parts/0");
        system.put("text",system.path("text").asText()+"\n"+INSTRUCTIONS);
        return result;
    }

    static JsonNode restore(JsonNode output,ObjectMapper mapper) {
        return restore(output,Map.of(),mapper);
    }
    static JsonNode restore(JsonNode output,Map<String,String> sourceTexts,ObjectMapper mapper) {
        // Recorded legacy arrays remain supported; no ID is repaired or reassigned.
        if(output==null||!output.isObject()||!output.path("inspections").isObject())return output;
        var restored=(ObjectNode)output.deepCopy();var rows=restored.putArray("inspections");
        output.path("inspections").fields().forEachRemaining(entry->{
            var value=entry.getValue();var fields=new HashSet<String>();value.fieldNames().forEachRemaining(fields::add);
            ObjectNode row=value.isObject()?(ObjectNode)value.deepCopy():mapper.createObjectNode();
            row.put("sourceId",entry.getKey());
            // Extra identity/history fields must not override a slot's identity or certify it.
            if(!value.isObject()||!fields.equals(Set.of("status","reason","items"))) {
                row.remove("latestInspection");row.put("status","invalid_wire_row");
            }
            // These are narrower names for categories explicitly requested by the inventory
            // prompt, not new findings. Keep every quotation and reason byte-for-byte; all
            // other values still fail the canonical validator. Raw provider output is logged.
            var rangedQuotes=new LinkedHashMap<String,ObjectNode>();
            var duplicateItems=new HashSet<JsonNode>();
            if(row.path("items").isArray())for(var item:row.path("items"))if(item.isObject()&&item.path("kind").isTextual()) {
                boolean ranged=item.has("startPart")||item.has("endPart");
                if(ranged) {
                    var names=new HashSet<String>();item.fieldNames().forEachRemaining(names::add);
                    try {
                        if(!names.equals(Set.of("startPart","endPart","kind","reason")))throw invalid("range_fields");
                        var reference=mapper.createObjectNode().put("sourceId",entry.getKey());
                        reference.set("startPart",item.path("startPart"));reference.set("endPart",item.path("endPart"));
                        var exact=ContextGuardQuoteReferences.restoreQuote(reference,sourceTexts);
                        ((ObjectNode)item).set("quote",exact.path("quote"));
                    } catch(ReaderValidationFailure|IllegalArgumentException invalidRange) {
                        // Quarantine this receipt through the canonical quote validator.
                        // Never fall back to another source or to a supplied quote string.
                        ((ObjectNode)item).put("quote","");
                    }
                    ((ObjectNode)item).remove(List.of("startPart","endPart","sourceId"));
                }
                String kind=item.path("kind").asText();
                if(kind.equals("version"))((ObjectNode)item).put("kind","limit");
                else if(kind.equals("alternatives"))((ObjectNode)item).put("kind","condition");
                // Mechanical parts can contain several qualifications. Two readings of
                // exactly the same source span are one quote candidate, not bad evidence.
                // Keep the first stable category and retain every original reading; these
                // reasons are diagnostic hypotheses and are not passed on as source facts.
                if(ranged&&!item.path("quote").asText().isBlank()
                    &&ContextGuardConditionInventory.nonblank(item,"reason")
                    &&Set.of("condition","exception","limit","uncertainty","attribution","definition").contains(item.path("kind").asText())) {
                    var prior=rangedQuotes.putIfAbsent(item.path("quote").asText(),(ObjectNode)item);
                    if(prior!=null) {
                        ArrayNode readings;
                        if(prior.path("rangeReadings").isArray())readings=(ArrayNode)prior.path("rangeReadings");
                        else {
                            readings=prior.putArray("rangeReadings");
                            readings.addObject().setAll(Map.of("kind",prior.path("kind").deepCopy(),"reason",prior.path("reason").deepCopy()));
                        }
                        readings.addObject().setAll(Map.of("kind",item.path("kind").deepCopy(),"reason",item.path("reason").deepCopy()));
                        prior.put("reason",prior.path("reason").asText()+"\n"+item.path("reason").asText());
                        duplicateItems.add(item);
                    }
                }
            }
            if(!duplicateItems.isEmpty()) {
                var originalItems=row.path("items");var unique=row.putArray("items");
                for(var item:originalItems)if(!duplicateItems.contains(item))unique.add(item);
            }
            rows.add(row);
        });
        return restored;
    }
    private static IllegalArgumentException invalid(String reason){return new IllegalArgumentException("Condition wire format: "+reason);}
}
