package org.onamhs.scrollfact.analysis;

import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research candidate: protect markup list boundaries without interpreting list membership as truth. */
final class ListBoundaryNarrativeResearch {
    static List<String> allowedEnds(EvaluationInput input) {
        var body = ReadingNarrative.body(input.passages());
        var positions = new HashMap<String,Integer>();
        for (int i=0;i<body.size();i++) positions.put(body.get(i).id(),i);
        var forbidden = new HashSet<String>();
        for (var list : input.context().lists()) {
            var indexes = list.sourceIds().stream().filter(positions::containsKey).map(positions::get).distinct().sorted().toList();
            if (indexes.isEmpty()) continue;
            int start = indexes.get(0), end = indexes.get(indexes.size()-1);
            // Only adjacent preceding text is protected. It is not certified to be the list's semantic condition.
            if (positions.getOrDefault(list.precedingSourceId(), -2) == start-1) start--;
            for (int i=start;i<end;i++) forbidden.add(body.get(i).id());
        }
        return body.stream().map(Passage::id).filter(id -> !forbidden.contains(id)).toList();
    }
    static JsonNode schema(EvaluationInput input, ObjectMapper mapper) {
        return schema(input,mapper,true);
    }
    static JsonNode schema(EvaluationInput input, ObjectMapper mapper, boolean enforceBoundary) {
        var root = mapper.createObjectNode().put("type","object").put("additionalProperties",false);
        root.putArray("required").add("readingUnits");
        var units = (ObjectNode) mapper.valueToTree(ReadingNarrative.schema(input.passages()));
        if (enforceBoundary) ((ObjectNode) units.at("/items/properties/endSourceId")).set("enum",mapper.valueToTree(allowedEnds(input)));
        root.putObject("properties").set("readingUnits",units);
        return root;
    }
    // Opt-in experiment only: bounded reference decoding may cost provider complexity.
    static JsonNode localReferenceSchema(EvaluationInput input, ObjectMapper mapper, boolean enforceBoundary) {
        var root=schema(input,mapper,enforceBoundary);
        var ids=ReadingNarrative.body(input.passages()).stream().map(Passage::id).toList();
        if(ids.isEmpty() || new HashSet<>(ids).size()!=ids.size()) throw invalid();
        var unit=root.at("/properties/readingUnits/items/properties");
        ((ObjectNode)unit.path("endSourceId")).set("enum",mapper.valueToTree(enforceBoundary?allowedEnds(input):ids));
        ((ObjectNode)unit.at("/paragraphs/items/properties/sourceIds/items")).set("enum",mapper.valueToTree(ids));
        return root;
    }
    static List<ReadingNarrative.Unit> validate(JsonNode output, EvaluationInput input, ObjectMapper mapper) throws Exception {
        return validate(output,input,mapper,true);
    }
    static List<ReadingNarrative.Unit> validate(JsonNode output, EvaluationInput input, ObjectMapper mapper, boolean enforceBoundary) throws Exception {
        if (!output.isObject() || output.size()!=1 || !output.path("readingUnits").isArray()) throw invalid();
        var drafts = new ArrayList<ReadingNarrative.Draft>();
        var allowed = new HashSet<>(allowedEnds(input));
        for (var unit : output.path("readingUnits")) {
            var draft = mapper.treeToValue(unit,ReadingNarrative.Draft.class);
            if (enforceBoundary && !allowed.contains(draft.endSourceId())) throw invalid();
            drafts.add(draft);
        }
        return ReadingNarrative.validate(drafts,input.passages());
    }
    private static ReaderValidationFailure invalid() { return new ReaderValidationFailure("UNIT_COVERAGE","/readingUnits/listBoundary"); }
}
