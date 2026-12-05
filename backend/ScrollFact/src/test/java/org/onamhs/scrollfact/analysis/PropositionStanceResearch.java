package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Experimental separation of a proposition from the speaker's attitude; not a truth judgment. */
final class PropositionStanceResearch {
    private static final List<String> ATTITUDES=List.of("asserts","supports","opposes","not_asserting","asks","unclear");
    private static final List<String> MODES=List.of("required","permitted","forbidden","recommended","not_required","unspecified");
    private static Map<String,Object> text(){return Map.of("type","string");}
    private static Map<String,Object> enumeration(List<String> values){return Map.of("type","string","enum",values);}
    private static Map<String,Object> object(Map<String,Object> fields){return Map.of("type","object","properties",fields,"required",new ArrayList<>(fields.keySet()),"additionalProperties",false);}
    static Map<String,Object> schema() {
        var proposition=object(Map.of("actor",text(),"action",text(),"modality",enumeration(MODES)));
        var condition=object(Map.of("text",text(),"appliesTo",enumeration(List.of("attitude","proposition")),"role",enumeration(List.of("only_if","if","scope","unclear"))));
        var fields=new LinkedHashMap<String,Object>();
        for(var f:List.of("sourceId","sourceQuote","speaker"))fields.put(f,text());
        fields.put("attitude",enumeration(ATTITUDES));fields.put("proposition",proposition);
        fields.put("conditions",Map.of("type","array","items",condition));
        return object(Map.of("statements",Map.of("type","array","items",object(fields))));
    }
    static JsonNode input(JsonNode input,ObjectMapper mapper) {
        var out=mapper.createObjectNode();var rows=out.putArray("passages");var ids=new HashSet<String>();
        if(!input.path("passages").isArray())throw invalid("/passages");
        for(var p:input.path("passages")) {
            if(!p.path("id").isTextual()||p.path("id").asText().isBlank()||!ids.add(p.path("id").asText())||!p.path("text").isTextual()||p.path("text").asText().isBlank())throw invalid("/passages");
            String id=p.path("id").asText(),text=p.path("text").asText();
            var row=rows.addObject().put("id",id).put("text",text);
            if(input.has("sourceAuthors")) {
                if(!input.path("sourceAuthors").isObject())throw invalid("/sourceAuthors");
                var author=input.path("sourceAuthors").path(id);
                if(!author.isMissingNode()) {
                    if(!author.isTextual()||author.asText().isBlank())throw invalid("/sourceAuthors");
                    row.put("author",author.asText());
                }
            }
            if(input.path("context").has("quotations")) {
                var quotations=input.path("context").path("quotations");
                if(!quotations.isArray())throw invalid("/context/quotations");
                var selected=row.putArray("quotedTexts");
                for(var q:quotations)if(q.path("sourceId").asText().equals(id)) {
                    if(!q.path("text").isTextual()||q.path("text").asText().isBlank()||!text.contains(q.path("text").asText()))throw invalid("/context/quotations");
                    selected.add(q.path("text").asText());
                }
            }
        }
        return out;
    }
    static JsonNode validate(JsonNode output,JsonNode input) {
        var sources=new HashMap<String,String>();input.path("passages").forEach(p->sources.put(p.path("id").asText(),p.path("text").asText()));
        if(!output.isObject()||output.size()!=1||!output.path("statements").isArray())throw invalid("/statements");
        var rows=output.path("statements");
        for(int i=0;i<rows.size();i++) {
            var row=rows.get(i);String path="/statements/"+i;
            if(!row.isObject()||row.size()!=6)throw invalid(path);
            for(var f:List.of("sourceId","sourceQuote","speaker","attitude"))if(!row.path(f).isTextual())throw invalid(path+"/"+f);
            if(!ATTITUDES.contains(row.path("attitude").asText()))throw invalid(path+"/attitude");
            String source=sources.get(row.path("sourceId").asText()),quote=row.path("sourceQuote").asText();
            if(source==null)throw invalid(path+"/sourceId");
            if(quote.isBlank()||!source.contains(quote))throw new ReaderValidationFailure("QUOTE_MISMATCH",path+"/sourceQuote");
            var prop=row.path("proposition");if(!prop.isObject()||prop.size()!=3)throw invalid(path+"/proposition");
            for(var f:List.of("actor","action","modality"))if(!prop.path(f).isTextual())throw invalid(path+"/proposition/"+f);
            if(prop.path("action").asText().isBlank()||!MODES.contains(prop.path("modality").asText()))throw invalid(path+"/proposition");
            if(!row.path("conditions").isArray())throw invalid(path+"/conditions");
            for(var c:row.path("conditions")) {
                if(!c.isObject()||c.size()!=3||!c.path("text").isTextual()||c.path("text").asText().isBlank()
                    ||!List.of("attitude","proposition").contains(c.path("appliesTo").asText())
                    ||!List.of("only_if","if","scope","unclear").contains(c.path("role").asText()))throw invalid(path+"/conditions");
            }
        }
        return output.deepCopy();
    }
    private static ReaderValidationFailure invalid(String path){return new ReaderValidationFailure("REPAIR_CONTRACT",path);}
}
