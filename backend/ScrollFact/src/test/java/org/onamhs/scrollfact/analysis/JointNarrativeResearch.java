package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research runner adapter around the production semantic-unit contract. */
final class JointNarrativeResearch {
    static Map<String,Object> schema(List<Passage> passages) {return ReadingNarrative.schema(passages);}
    static JsonNode discourseSchema(List<Passage> passages,ObjectMapper mapper) {
        var schema=(com.fasterxml.jackson.databind.node.ObjectNode)mapper.valueToTree(ReadingNarrative.schema(passages));
        var item=(com.fasterxml.jackson.databind.node.ObjectNode)schema.path("items");
        var old=item.path("properties");var properties=mapper.createObjectNode();
        properties.set("endSourceId",old.path("endSourceId"));
        for(String name:List.of("readerQuestion","connection")) properties.set(name,mapper.valueToTree(Map.of("type","string")));
        properties.set("title",old.path("title"));properties.set("paragraphs",old.path("paragraphs"));
        item.set("properties",properties);item.set("required",mapper.valueToTree(List.of("endSourceId","readerQuestion","connection","title","paragraphs")));
        return schema;
    }
    static JsonNode removeDiscourse(JsonNode output) {
        var clean=output.deepCopy();
        if(!clean.isArray())throw new ReaderValidationFailure("UNIT_SHAPE","/readingUnits");
        for(var unit:clean) for(String name:List.of("readerQuestion","connection")) {
            if(!unit.path(name).isTextual()||unit.path(name).asText().isBlank())throw new ReaderValidationFailure("UNIT_SHAPE","/readingUnits/"+name);
            ((com.fasterxml.jackson.databind.node.ObjectNode)unit).remove(name);
        }
        return clean;
    }
    static List<ReadingUnitContract.Unit> validate(JsonNode output,List<Passage> passages) {
        if(!output.isArray()) throw new ReaderValidationFailure("UNIT_SHAPE","/readingUnits");
        var drafts=new ArrayList<ReadingNarrative.Draft>();var mapper=new ObjectMapper();
        try {for(var unit:output) drafts.add(mapper.treeToValue(unit,ReadingNarrative.Draft.class));}
        catch(Exception failure){throw new ReaderValidationFailure("UNIT_SHAPE","/readingUnits");}
        return ReadingNarrative.validate(drafts,passages).stream().map(u->new ReadingUnitContract.Unit(u.id(),u.sourceIds(),u.title(),u.text())).toList();
    }
}
