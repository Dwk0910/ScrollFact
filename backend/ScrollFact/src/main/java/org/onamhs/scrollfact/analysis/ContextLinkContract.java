package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Compact source-grounded link contract; public API cards keep their existing shape. */
final class ContextLinkContract {
    static final String INSTRUCTIONS=load();
    static final String EXAMPLES=loadExamples();
    private static String loadExamples() {
        try(var stream=ContextLinkContract.class.getResourceAsStream("/prompts/context-guard-selective-examples.en.json")) {
            if(stream==null)throw new IllegalStateException("Missing ContextGuard contrast examples");
            var examples=new ObjectMapper().readTree(stream);
            if(!examples.isArray()||examples.size()!=3)throw new IllegalStateException("Invalid ContextGuard examples");
            return "\n[CONTEXT_BENEFIT_EXAMPLES]\n"+examples+"\n[END_CONTEXT_BENEFIT_EXAMPLES]\n";
        }catch(java.io.IOException e){throw new IllegalStateException(e);}
    }
    private static String load() {
        try(var stream=ContextLinkContract.class.getResourceAsStream("/prompts/context-guard-selective.en.txt")) {
            if(stream==null)throw new IllegalStateException("Missing ContextGuard instructions");
            return new String(stream.readAllBytes(),StandardCharsets.UTF_8);
        }catch(java.io.IOException e){throw new IllegalStateException(e);}
    }
    static Map<String,Object> schema() {
        var string=Map.of("type","string");var quote=ContextGuard.object("sourceId",string,"quote",string);
        var point=ContextGuard.object("label",Map.of("type","string","maxLength",24),"text",Map.of("type","string","maxLength",160),"sourceId",string);
        var layout=ContextGuard.object("comparison",Map.of("type","array","items",point,"maxItems",2),
            "conditions",Map.of("type","array","items",point,"maxItems",4));
        var card=ContextGuard.object("kind",Map.of("type","string","enum",ContextGuard.KINDS.stream().sorted().toList()),
            "heading",string,"explanation",string,"anchor",quote,"related",Map.of("type","array","items",quote),"layout",layout);
        return ContextGuard.object("cards",Map.of("type","array","items",card),
            "reviewedSourceIds",Map.of("type","array","items",string,"uniqueItems",true));
    }
    static int outputBudget(EvaluationInput input) {
        long chars=ReadingNarrative.body(input.passages()).stream().mapToLong(p->p.text().length()).sum();
        return (int)Math.min(4096,Math.max(2048,1536+ContextGuard.sourceIds(input).size()*16L+chars/6));
    }
    static JsonNode request(ObjectMapper mapper,EvaluationInput input,String effort) throws Exception {
        if(!Set.of("low","medium","high").contains(effort))throw new IllegalArgumentException("Invalid context reasoning effort");
        var sources=new ArrayList<Map<String,String>>();
        if(!input.document().title().isBlank())sources.add(Map.of("id","$title","text",input.document().title()));
        ReadingNarrative.body(input.passages()).forEach(p->sources.add(Map.of("id",p.id(),"text",p.text())));
        var data=new LinkedHashMap<String,Object>();data.put("document",input.document());data.put("passages",sources);
        if(input.reviewSourceIds()!=null){
            data.put("reviewOnlySourceIds",input.reviewSourceIds());
            data.put("continuationInstruction","Previously reviewed passages remain as reference context. Review ONLY reviewOnlySourceIds now, return their reviewedSourceIds receipt, and add cards only when these passages need clarification. Related quotations may refer to any supplied passage. Do not re-explain already reviewed passages.");
        }
        data.put("context",input.context()==null?null:input.context().forSourceIds(new HashSet<>(ContextGuard.sourceIds(input))));
        return mapper.valueToTree(Map.of("systemInstruction",Map.of("parts",List.of(Map.of("text",FailureLessons.appendEnglishTo(INSTRUCTIONS+EXAMPLES)))),
            "contents",List.of(Map.of("role","user","parts",List.of(Map.of("text",mapper.writeValueAsString(data))))),
            "generationConfig",Map.of("responseMimeType","application/json","responseJsonSchema",schema(),
                "maxOutputTokens",outputBudget(input),"reasoningEffort",effort)));
    }
    static ContextGuard.Report read(JsonNode root,EvaluationInput input) {
        var expected=ContextGuard.sourceIds(input);var known=new HashSet<>(expected);var reviewed=new LinkedHashSet<String>();
        int rejected=0;
        if(!root.isObject()||!root.path("cards").isArray())
            return new ContextGuard.Report("partial",List.of(),1,new ContextGuard.Coverage("model_review",List.of(),expected));
        if(!root.path("reviewedSourceIds").isArray())rejected++;
        for(var id:root.path("reviewedSourceIds")) {
            if(!id.isTextual()||!known.contains(id.asText())||!reviewed.add(id.asText()))rejected++;
        }
        var nodes=JsonNodeFactory.instance.arrayNode();var invalidSources=new HashSet<String>();
        for(var card:root.path("cards")) {
            if(!card.isObject()){rejected++;invalidSources.addAll(input.reviewSourceIds()==null?expected:input.reviewSourceIds());continue;}
            // boundary is compatibility data, never a task for the model to generate.
            var adapted=card.deepCopy();((ObjectNode)adapted).put("boundary","");nodes.add(adapted);
            var single=ContextGuard.readBatches(JsonNodeFactory.instance.arrayNode().add(adapted),input);
            if(single.rejected()>0){
                String anchor=card.path("anchor").path("sourceId").asText();
                if(known.contains(anchor))invalidSources.add(anchor);
                else invalidSources.addAll(input.reviewSourceIds()==null?expected:input.reviewSourceIds());
            }
        }
        var checked=ContextGuard.readBatches(nodes,input);rejected+=checked.rejected();
        // A missing inspection receipt makes coverage partial, not an otherwise exact quote invalid.
        var cards=checked.cards();
        reviewed.removeAll(invalidSources);
        var missing=expected.stream().filter(id->!reviewed.contains(id)).toList();
        return new ContextGuard.Report(rejected==0&&missing.isEmpty()?"completed":"partial",List.copyOf(cards),rejected,
            new ContextGuard.Coverage("model_review",expected.stream().filter(reviewed::contains).toList(),missing));
    }
}
