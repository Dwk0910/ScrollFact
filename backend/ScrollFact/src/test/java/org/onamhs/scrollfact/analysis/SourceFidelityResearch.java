package org.onamhs.scrollfact.analysis;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;

/** Diagnostic only: fidelity to supplied text, never external truth or automatic rewriting. */
final class SourceFidelityResearch {
    /** Evaluation annotations and unrelated draft versions must never reach the reviewer. */
    static JsonNode input(JsonNode input,com.fasterxml.jackson.databind.ObjectMapper mapper) {
        if(!input.path("passages").isArray()||!input.path("candidates").isArray())throw invalid();
        var sourceTexts=new LinkedHashMap<String,String>();
        for(var p:input.path("passages")) {
            if(!p.path("id").isTextual()||!p.path("text").isTextual())throw invalid();
            String id=p.path("id").asText(),text=p.path("text").asText();
            if(id.isBlank()||text.isBlank()||sourceTexts.putIfAbsent(id,text)!=null)throw invalid();
        }
        var result=mapper.createObjectNode();var candidates=result.putArray("candidates");
        var seen=new HashSet<String>();var usedSources=new LinkedHashSet<String>();
        for(var c:input.path("candidates")) {
            if(!c.path("id").isTextual()||!c.path("text").isTextual()||!c.path("sourceIds").isArray()||c.path("sourceIds").isEmpty())throw invalid();
            String id=c.path("id").asText(),text=c.path("text").asText();
            if(id.isBlank()||text.isBlank()||!seen.add(id))throw invalid();
            var refs=new LinkedHashSet<String>();
            for(var ref:c.path("sourceIds")) {
                if(!ref.isTextual()||!sourceTexts.containsKey(ref.asText())||!refs.add(ref.asText()))throw invalid();
            }
            usedSources.addAll(refs);
            var candidate=candidates.addObject().put("id",id).put("text",text);
            candidate.set("sourceIds",mapper.valueToTree(refs));
        }
        if(candidates.isEmpty())throw invalid();
        var passages=result.putArray("passages");
        sourceTexts.forEach((id,text)->{if(usedSources.contains(id))passages.addObject().put("id",id).put("text",text);});
        if(input.has("sourceAuthors")) {
            if(!input.path("sourceAuthors").isObject())throw invalid();
            var authors=result.putObject("sourceAuthors");
            for(String id:usedSources) {
                var author=input.path("sourceAuthors").path(id);
                if(author.isMissingNode())continue;
                if(!author.isTextual()||author.asText().isBlank())throw invalid();
                authors.put(id,author.asText());
            }
        }
        if(input.path("context").has("quotations")) {
            var quotes=input.path("context").path("quotations");
            if(!quotes.isArray())throw invalid();
            var selected=result.putObject("context").putArray("quotations");
            for(var quote:quotes) {
                String id=quote.path("sourceId").asText();
                if(!usedSources.contains(id))continue;
                if(!quote.path("text").isTextual()||quote.path("text").asText().isBlank()
                    ||!sourceTexts.get(id).contains(quote.path("text").asText()))throw invalid();
                selected.addObject().put("sourceId",id).put("text",quote.path("text").asText());
            }
        }
        return result;
    }
    /** Lossless internal review slices; never changes reading units or browser navigation. */
    static JsonNode sentenceInput(JsonNode input,com.fasterxml.jackson.databind.ObjectMapper mapper) {
        var clean=input(input,mapper);
        var result=mapper.createObjectNode();result.set("passages",clean.path("passages"));
        for(String field:List.of("sourceAuthors","context"))if(clean.has(field))result.set(field,clean.path(field).deepCopy());
        var candidates=result.putArray("candidates");
        for(var candidate:clean.path("candidates")) {
            String text=candidate.path("text").asText();
            var boundaries=java.text.BreakIterator.getSentenceInstance(Locale.KOREAN);boundaries.setText(text);
            var ends=new TreeSet<Integer>();
            for(int end=boundaries.next();end!=java.text.BreakIterator.DONE;end=boundaries.next())ends.add(end);
            // BreakIterator can retain Korean sentences followed by inline list markers as one span.
            // Supplement punctuation after Hangul only; do not guess boundaries inside Markdown code.
            if(!text.contains("`")) {
                var matcher=java.util.regex.Pattern.compile("[가-힣][.!?](?=\\s|$)").matcher(text);
                while(matcher.find())ends.add(matcher.end());
            }
            int start=0,index=0;com.fasterxml.jackson.databind.node.ObjectNode last=null;
            for(int end:ends) {
                if(text.substring(start,end).isBlank())continue;
                last=candidates.addObject().put("id",candidate.path("id").asText()+"/s"+(++index))
                    .put("text",text.substring(start,end));
                last.set("sourceIds",candidate.path("sourceIds").deepCopy());start=end;
            }
            if(start<text.length()&&last!=null)last.put("text",last.path("text").asText()+text.substring(start));
        }
        return result;
    }
    static Map<String,Object> schema() { return schema(false); }
    static Map<String,Object> schema(boolean relations) { return schema(relations,false); }
    static Map<String,Object> schema(boolean relations,boolean quotedEvidence) {
        var properties=new LinkedHashMap<String,Object>();
        properties.put("candidateId",Map.of("type","string"));
        if(relations) {
            var fields=new LinkedHashMap<String,Object>();
            for(String field:List.of("subject","relation","object","qualifiers"))fields.put(field,Map.of("type","string"));
            var tuple=Map.of("type","object","properties",fields,"required",new ArrayList<>(fields.keySet()),"additionalProperties",false);
            var list=Map.of("type","array","items",tuple);
            properties.put("sourceRelations",list);properties.put("candidateRelations",list);
        }
        if(quotedEvidence) {
            var fields=new LinkedHashMap<String,Object>();
            for(String field:List.of("sourceId","sourceQuote","candidateQuote"))fields.put(field,Map.of("type","string"));
            properties.put("evidence",Map.of("type","array","minItems",1,"items",Map.of("type","object","properties",fields,"required",new ArrayList<>(fields.keySet()),"additionalProperties",false)));
        }
        properties.put("verdict",Map.of("type","string","enum",List.of("consistent","meaning_changed","needs_review")));
        properties.put("reason",Map.of("type","string"));
        var assessment=Map.of("type","object","properties",properties,"required",new ArrayList<>(properties.keySet()),"additionalProperties",false);
        return Map.of("type","object","properties",Map.of("assessments",Map.of("type","array","items",assessment)),"required",List.of("assessments"),"additionalProperties",false);
    }
    static JsonNode validate(JsonNode output,JsonNode input) {
        var expected=new LinkedHashSet<String>();
        for(var candidate:input.path("candidates"))if(candidate.path("id").asText().isBlank()||!expected.add(candidate.path("id").asText()))throw invalid();
        var seen=new HashSet<String>();var rows=output.path("assessments");
        if(expected.isEmpty()||!rows.isArray())throw invalid();
        for(int index=0;index<rows.size();index++) {
            var row=rows.get(index);String path="/assessments/"+index;
            String id=row.path("candidateId").asText();
            if(!expected.contains(id)||!seen.add(id))throw new ReaderValidationFailure("REPAIR_CONTRACT",path+"/candidateId");
            if(!Set.of("consistent","meaning_changed","needs_review").contains(row.path("verdict").asText()))
                throw new ReaderValidationFailure("OUTPUT_SHAPE",path+"/verdict");
            if(!row.path("reason").isTextual()||row.path("reason").asText().isBlank())
                throw new ReaderValidationFailure("OUTPUT_SHAPE",path+"/reason");
        }
        if(!seen.equals(expected))throw invalid();
        return rows;
    }
    static JsonNode validate(JsonNode output,JsonNode input,boolean quotedEvidence) {
        var rows=validate(output,input);
        if(!quotedEvidence)return rows;
        var candidates=new HashMap<String,JsonNode>();input.path("candidates").forEach(c->candidates.put(c.path("id").asText(),c));
        var sources=new HashMap<String,String>();input.path("passages").forEach(p->sources.put(p.path("id").asText(),p.path("text").asText()));
        for(int i=0;i<rows.size();i++) {
            var row=rows.get(i);var candidate=candidates.get(row.path("candidateId").asText());
            var owned=new HashSet<String>();candidate.path("sourceIds").forEach(id->owned.add(id.asText()));
            var evidence=row.path("evidence");String path="/assessments/"+i+"/evidence";
            if(!evidence.isArray()||evidence.isEmpty())throw new ReaderValidationFailure("OUTPUT_SHAPE",path);
            for(int j=0;j<evidence.size();j++) {
                var e=evidence.get(j);String ep=path+"/"+j;
                if(!e.isObject()||e.size()!=3)throw new ReaderValidationFailure("OUTPUT_SHAPE",ep);
                for(String field:List.of("sourceId","sourceQuote","candidateQuote"))
                    if(!e.path(field).isTextual()||e.path(field).asText().isBlank())throw new ReaderValidationFailure("OUTPUT_SHAPE",ep+"/"+field);
                String id=e.path("sourceId").asText(),source=sources.get(id);
                if(!owned.contains(id)||source==null)throw new ReaderValidationFailure("UNKNOWN_BLOCK",ep+"/sourceId");
                if(!source.contains(e.path("sourceQuote").asText()))throw new ReaderValidationFailure("QUOTE_MISMATCH",ep+"/sourceQuote");
                if(!candidate.path("text").asText().contains(e.path("candidateQuote").asText()))throw new ReaderValidationFailure("QUOTE_MISMATCH",ep+"/candidateQuote");
            }
        }
        return rows;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("REPAIR_CONTRACT","/assessments");}
}
