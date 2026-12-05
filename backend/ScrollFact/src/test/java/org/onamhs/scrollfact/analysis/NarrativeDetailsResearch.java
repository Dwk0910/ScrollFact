package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Research transport only. Anchored detail rows render deterministically; meaning remains unverified. */
final class NarrativeDetailsResearch {
    static JsonNode schema(JsonNode base, ObjectMapper mapper) {
        var result=base.deepCopy();
        var paragraph=(ObjectNode)result.at("/properties/readingUnits/items/properties/paragraphs/items");
        var detail=paragraph.deepCopy();
        ((ObjectNode)paragraph.path("properties")).putObject("details").put("type","array").set("items",detail);
        ((ArrayNode)paragraph.path("required")).add("details");
        return result;
    }
    static JsonNode restore(JsonNode output,ObjectMapper mapper) {
        if(!output.path("readingUnits").isArray())throw invalid("/readingUnits");
        var result=output.deepCopy();int i=0;
        for(var unit:result.path("readingUnits")) {
            String path="/readingUnits/"+(i++)+"/paragraphs";
            if(!unit.path("paragraphs").isArray())throw invalid(path);
            var paragraphs=mapper.createArrayNode();int j=0;
            for(var p:unit.path("paragraphs")) {
                String pp=path+"/"+(j++);
                if(!p.isObject()||!p.path("details").isArray())throw invalid(pp);
                var lead=(ObjectNode)p.deepCopy();lead.remove("details");
                if(!lead.path("text").asText().isBlank())paragraphs.add(lead);
                else if(!lead.path("sourceIds").isArray()||!lead.path("sourceIds").isEmpty())throw invalid(pp+"/sourceIds");
                for(var detail:p.path("details")) {
                    if(!detail.isObject()||!detail.path("text").isTextual()||detail.path("text").asText().isBlank())throw invalid(pp+"/details");
                    var row=(ObjectNode)detail.deepCopy();
                    // Indent continuation lines, keeping multi-line content inside its own Markdown item.
                    row.put("text","- "+detail.path("text").asText().replace("\r\n","\n").replace("\r","\n").replace("\n","\n  "));
                    paragraphs.add(row);
                }
            }
            ((ObjectNode)unit).set("paragraphs",paragraphs);
        }
        return result;
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("UNIT_SHAPE",path);}
}
