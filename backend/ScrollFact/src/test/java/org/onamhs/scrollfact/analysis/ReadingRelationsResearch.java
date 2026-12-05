package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Source-quoted relationships for research; not a factual or semantic certification. */
final class ReadingRelationsResearch {
    static final List<String> KINDS=List.of("contrast","condition","qualification","time","attribution","scope","reason");
    static JsonNode input(JsonNode input,ObjectMapper mapper) {
        if(!input.path("passages").isArray())throw invalid("/passages");
        var clean=mapper.createObjectNode();var rows=clean.putArray("passages");var seen=new HashSet<String>();
        for(var p:input.path("passages")) {
            if(!p.path("id").isTextual()||!p.path("text").isTextual()||p.path("text").asText().isBlank()||p.path("id").asText().isBlank()||!seen.add(p.path("id").asText()))throw invalid("/passages");
            rows.addObject().put("id",p.path("id").asText()).put("text",p.path("text").asText());
        }
        // Keep only source-owned public authors and literal quotations; never forward evaluation hints.
        var suppliedContext=input.path("context");
        if(suppliedContext.has("sourceAuthors")||suppliedContext.has("quotations")) {
            var context=clean.putObject("context");
            if(suppliedContext.has("sourceAuthors")) {
                var authors=suppliedContext.path("sourceAuthors");
                if(!authors.isObject())throw invalid("/context/sourceAuthors");
                var selected=context.putObject("sourceAuthors");
                for(String id:seen) if(authors.has(id)) {
                    if(!authors.path(id).isTextual()||authors.path(id).asText().isBlank())throw invalid("/context/sourceAuthors");
                    selected.put(id,authors.path(id).asText());
                }
            }
            if(suppliedContext.has("quotations")) {
                if(!suppliedContext.path("quotations").isArray())throw invalid("/context/quotations");
                var texts=new HashMap<String,String>();rows.forEach(p->texts.put(p.path("id").asText(),p.path("text").asText()));
                var selected=context.putArray("quotations");
                for(var quote:suppliedContext.path("quotations")) {
                    String id=quote.path("sourceId").asText();
                    if(!texts.containsKey(id))continue;
                    if(!quote.path("text").isTextual()||quote.path("text").asText().isBlank()
                        ||!texts.get(id).contains(quote.path("text").asText()))throw invalid("/context/quotations");
                    selected.addObject().put("sourceId",id).put("text",quote.path("text").asText());
                }
            }
        }
        if(input.has("controlledRegions")) {
            var regions=input.path("controlledRegions");
            if(!regions.isArray())throw invalid("/controlledRegions");
            var projected=clean.putArray("controlledRegions");var assigned=new HashSet<String>();
            for(int i=0;i<regions.size();i++) {
                var region=regions.get(i);String path="/controlledRegions/"+i;
                String control=region.path("controlSourceId").asText();
                if(!region.path("controlSourceId").isTextual()||!seen.contains(control)
                    ||!region.path("kind").asText().equals("explicit_controlled_region")
                    ||!region.path("sourceIds").isArray()||region.path("sourceIds").isEmpty())throw invalid(path);
                var members=new LinkedHashSet<String>();members.add(control);
                for(var member:region.path("sourceIds"))
                    if(!member.isTextual()||!seen.contains(member.asText())||!members.add(member.asText()))throw invalid(path+"/sourceIds");
                for(var id:members)if(!assigned.add(id))throw invalid(path+"/overlap");
                var row=projected.addObject().put("kind","explicit_controlled_region").put("controlSourceId",control);
                var ids=row.putArray("sourceIds");region.path("sourceIds").forEach(ids::add);
            }
        }
        return clean;
    }
    static Map<String,Object> schema() {
        var ref=Map.of("type","object","properties",Map.of("sourceId",Map.of("type","string"),"quote",Map.of("type","string")),"required",List.of("sourceId","quote"),"additionalProperties",false);
        var row=Map.of("type","object","properties",Map.of("kind",Map.of("type","string","enum",KINDS),"left",ref,"right",ref),"required",List.of("kind","left","right"),"additionalProperties",false);
        return Map.of("type","object","properties",Map.of("relations",Map.of("type","array","items",row)),"required",List.of("relations"),"additionalProperties",false);
    }
    static JsonNode validate(JsonNode output,JsonNode input) {
        var sources=new HashMap<String,String>();
        for(var p:input.path("passages")) sources.put(p.path("id").asText(),p.path("text").asText());
        var rows=output.path("relations");if(!rows.isArray())throw invalid("/relations");
        var seen=new HashSet<String>();
        for(int i=0;i<rows.size();i++) {
            var row=rows.get(i);String path="/relations/"+i;
            if(!KINDS.contains(row.path("kind").asText()))throw invalid(path+"/kind");
            for(String side:List.of("left","right")) {
                var ref=row.path(side);String original=sources.get(ref.path("sourceId").asText()),quote=ref.path("quote").asText();
                if(original==null||quote.isBlank()||!original.contains(quote))throw invalid(path+"/"+side);
            }
            String key=row.path("kind").asText()+"|"+row.path("left").path("sourceId").asText()+"|"+row.path("left").path("quote").asText()+"|"+row.path("right").path("sourceId").asText()+"|"+row.path("right").path("quote").asText();
            if(!seen.add(key))throw invalid(path);
        }
        return rows.deepCopy();
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("REPAIR_CONTRACT",path);}
}
