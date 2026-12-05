package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Research-only, source-bound observations. No semantic approval or external verification. */
final class ContextObservationResearch {
    static final Set<String> CONTEXT=Set.of("additional_context","different_subject_comparison","none","unclear");
    static final Set<String> OBSERVATION=Set.of("internal_mismatch","no_internal_mismatch","insufficient_internal_context");
    static JsonNode schema(ObjectMapper mapper)throws Exception {
        try(var stream=ContextObservationResearch.class.getResourceAsStream("/quality/context-observations-schema.json")) {
            if(stream==null)throw new IllegalStateException("Research schema missing");
            return mapper.readTree(stream);
        }
    }
    static JsonNode singleAnchorSchema(JsonNode data,ObjectMapper mapper)throws Exception {
        var clean=input(data,mapper);
        if(clean.path("anchorSourceIds").size()!=1)throw invalid();
        String anchor=clean.path("anchorSourceIds").get(0).asText();
        var result=schema(mapper);var assessments=(ObjectNode)result.at("/properties/assessments");
        // Keep cardinality enforcement in restore; wire only needs ID enums.
        var properties=assessments.at("/items/properties");
        ((ObjectNode)properties.path("sourceId")).putArray("enum").add(anchor);
        var candidates=mapper.createArrayNode();
        for(var passage:clean.path("passages"))if(!passage.path("id").asText().equals(anchor))candidates.add(passage.path("id").asText());
        var related=(ObjectNode)properties.path("relatedSourceIds");
        if(candidates.isEmpty())related.put("maxItems",0);
        else ((ObjectNode)related.path("items")).set("enum",candidates);
        return result;
    }
    static JsonNode input(JsonNode data,ObjectMapper mapper) {
        var result=mapper.createObjectNode();var passages=result.putArray("passages");
        if(!data.path("passages").isArray()||data.path("passages").isEmpty())throw invalid();
        var known=new HashSet<String>();
        for(var p:data.path("passages")) {
            String id=p.path("id").asText();
            if(!text(p.path("id"))||!text(p.path("text"))||!known.add(id))throw invalid();
            passages.addObject().put("id",id).put("text",p.path("text").asText());
        }
        var selected=result.putArray("anchorSourceIds");var seen=new HashSet<String>();
        if(!data.path("anchorSourceIds").isArray()||data.path("anchorSourceIds").isEmpty())throw invalid();
        for(var id:data.path("anchorSourceIds")) {
            if(!text(id)||!known.contains(id.asText())||!seen.add(id.asText()))throw invalid();
            selected.add(id.asText());
        }
        // Use the existing source-only whitelist and exact quotation validation.
        // Do not forward arbitrary context fields or expected answers from research fixtures.
        var sourceInput=mapper.createObjectNode();
        sourceInput.set("passages",passages.deepCopy());
        if(data.has("context"))sourceInput.set("context",data.path("context"));
        var sourceContext=ReadingRelationsResearch.input(sourceInput,mapper).get("context");
        if(sourceContext!=null)result.set("context",sourceContext);
        return result;
    }
    static JsonNode restore(JsonNode output,JsonNode original,ObjectMapper mapper) {
        var clean=input(original,mapper);var sources=new HashMap<String,String>();
        clean.path("passages").forEach(p->sources.put(p.path("id").asText(),p.path("text").asText()));
        var selected=new LinkedHashSet<String>();clean.path("anchorSourceIds").forEach(id->selected.add(id.asText()));
        if(!output.isObject()||output.size()!=1||!output.path("assessments").isArray())throw invalid();
        var rows=new HashMap<String,ObjectNode>();
        var fields=Set.of("sourceId","contextUse","observation","relatedSourceIds","explanation");
        for(var row:output.path("assessments")) {
            var actual=new HashSet<String>();row.fieldNames().forEachRemaining(actual::add);
            if(!row.isObject()||!actual.equals(fields))throw invalid();
            String id=row.path("sourceId").asText(),context=row.path("contextUse").asText(),observation=row.path("observation").asText();
            if(!text(row.path("sourceId"))||!selected.contains(id)||rows.containsKey(id)||!CONTEXT.contains(context)||!OBSERVATION.contains(observation)||!text(row.path("explanation")))throw invalid();
            var refs=row.path("relatedSourceIds");var seen=new HashSet<String>();
            if(!refs.isArray())throw invalid();
            for(var ref:refs)if(!text(ref)||!sources.containsKey(ref.asText())||ref.asText().equals(id)||!seen.add(ref.asText()))throw invalid();
            if(refs.isEmpty()&&(observation.equals("internal_mismatch")||context.equals("additional_context")||context.equals("different_subject_comparison")))throw invalid();
            ObjectNode restored=row.deepCopy();
            var authors=clean.path("context").path("sourceAuthors");
            endpoint(restored.putObject("anchor"),id,sources,authors);
            var related=restored.putArray("related");
            for(var ref:refs)endpoint(related.addObject(),ref.asText(),sources,authors);
            restored.put("classificationBasis","model_interpretation_not_verified");rows.put(id,restored);
        }
        if(!rows.keySet().equals(selected))throw invalid();
        var result=mapper.createObjectNode().put("verificationStatus","not_requested").put("semanticQuality","not_assessed");
        var assessments=result.putArray("assessments");selected.forEach(id->assessments.add(rows.get(id)));
        return result;
    }
    private static void endpoint(ObjectNode node,String id,Map<String,String> sources,JsonNode authors) {
        node.put("sourceId",id).put("quote",sources.get(id));
        // Source author is not necessarily the speaker of a quotation contained in that source.
        // Restore it from validated input only, never from generated explanation text.
        if(text(authors.path(id)))node.put("sourceAuthor",authors.path(id).asText());
    }
    static boolean text(JsonNode node){return node.isTextual()&&!node.asText().isBlank();}
    static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid context observation structure");}
}
