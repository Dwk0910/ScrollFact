package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.io.IOException;
import java.util.*;

/** Stable research transport only. Never reorder source arrays or alter text values. */
final class ResearchRequestOrder {
    static byte[] normalize(byte[] bytes, ObjectMapper mapper) throws IOException {
        var root=mapper.readTree(bytes);
        for(var content:root.path("contents")) for(var part:content.path("parts")) {
            if(part.has("text")) {
                if(!part.path("text").isTextual())throw new IllegalArgumentException("Research data must be JSON text");
                var payload=mapper.readTree(part.path("text").asText());
                if(payload==null)throw new IllegalArgumentException("Missing research JSON data");
                ((ObjectNode)part).put("text",mapper.writeValueAsString(ordered(payload,mapper,false)));
            }
        }
        var config=root.path("generationConfig");
        for(String field:List.of("responseJsonSchema","responseSchema"))
            if(config.has(field))((ObjectNode)config).set(field,ordered(config.path(field),mapper,true));
        return mapper.writeValueAsBytes(ordered(root,mapper,false));
    }

    private static JsonNode ordered(JsonNode node,ObjectMapper mapper,boolean schema) {
        if(node.isObject()) {
            var result=mapper.createObjectNode();var names=new ArrayList<String>();
            node.fieldNames().forEachRemaining(names::add);Collections.sort(names);
            for(String name:names) {
                var value=node.path(name);
                if(schema && name.equals("required") && value.isArray()) {
                    var fields=new ArrayList<String>();
                    for(var field:value) {
                        if(!field.isTextual())throw new IllegalArgumentException("Invalid required field");
                        fields.add(field.asText());
                    }
                    Collections.sort(fields);result.set(name,mapper.valueToTree(fields));
                } else result.set(name,ordered(value,mapper,schema));
            }
            return result;
        }
        if(node.isArray()) {
            var result=mapper.createArrayNode();
            node.forEach(value->result.add(ordered(value,mapper,schema)));return result;
        }
        return node.deepCopy();
    }
}
