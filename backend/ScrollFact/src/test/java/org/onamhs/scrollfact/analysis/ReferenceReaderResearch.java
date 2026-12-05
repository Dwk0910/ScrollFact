package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Uses the production source/quote contract, without claiming to run its temporal repair flow. */
final class ReferenceReaderResearch {
    static EvaluationInput input(JsonNode data,List<Passage> passages,ObjectMapper mapper) throws Exception {
        var sources=new ArrayList<SourceDocument>();
        for(var source:data.path("sources")) sources.add(mapper.treeToValue(source,SourceDocument.class));
        var context=data.has("context")?mapper.treeToValue(data.path("context"),DocumentContext.class):DocumentContext.empty();
        return new EvaluationInput(mapper.treeToValue(data.path("document"),DocumentInfo.class),passages,sources,List.of(),p->{},context);
    }
    static Map<String,Object> data(EvaluationInput input) {
        return Map.of("document",input.document(),"blocks",new GeminiQuoteReferences(input).blocks(input),
            "sources",ReaderContract.sourceData(input));
    }
    static JsonNode schema(EvaluationInput input,ObjectMapper mapper,String order) {
        var schema=new GeminiQuoteReferences(input).schema(mapper,input);
        if(order.isEmpty()) return schema;
        if(!Set.of("evidence-first","status-first","nature-first","atomic-first").contains(order)) throw new IllegalArgumentException("Unknown judgment order");
        var check=(com.fasterxml.jackson.databind.node.ObjectNode)schema.at("/properties/blocks/items/properties/checks/items");
        var old=check.path("properties");var properties=mapper.createObjectNode();
        if(order.equals("nature-first")||order.equals("atomic-first")) ((com.fasterxml.jackson.databind.node.ObjectNode)old).set("claimNature",mapper.valueToTree(Map.of("type","string","enum",List.of("factual","value","mixed"))));
        if(order.equals("atomic-first")) ((com.fasterxml.jackson.databind.node.ObjectNode)old).set("claim",mapper.valueToTree(Map.of("type","string")));
        var names=order.equals("atomic-first")?List.of("quoteRef","claim","claimNature","evidence","reason","status"):order.equals("nature-first")?List.of("quoteRef","claimNature","evidence","reason","status"):order.equals("evidence-first")?List.of("quoteRef","evidence","reason","status"):List.of("quoteRef","status","evidence","reason");
        for(String name:names) properties.set(name,old.path(name));
        check.set("properties",properties);check.set("required",mapper.valueToTree(names));
        return schema;
    }
    static ReaderModels.Output validate(JsonNode output,EvaluationInput input,ObjectMapper mapper) throws Exception {
        for(var block:output.path("blocks")) for(var check:block.path("checks")) if(check.has("claimNature")) {
            if(!Set.of("factual","value","mixed").contains(check.path("claimNature").asText())) throw ReaderContract.invalid("INVALID_CHECK","/checks/claimNature");
            ((com.fasterxml.jackson.databind.node.ObjectNode)check).remove("claimNature");
            if(check.has("claim")) {
                if(!check.path("claim").isTextual()||check.path("claim").asText().isBlank())throw ReaderContract.invalid("INVALID_CHECK","/checks/claim");
                ((com.fasterxml.jackson.databind.node.ObjectNode)check).remove("claim");
            }
        }
        new GeminiQuoteReferences(input).restore(output);
        var result=mapper.treeToValue(output,ReaderModels.Output.class);
        ReaderContract.validate(result,input);
        return result;
    }
}
