package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
/** Separate source/draft question answering for evaluation, not a truth certification. */
final class ReadingQuestionResearch {
    /** Initial source-only planning must not see a draft, answer key or prior diagnostic plan. */
    static JsonNode sourceOnlyPlanInput(JsonNode input,ObjectMapper mapper) {
        if(input.has("previousQuestions")||input.has("reviewSourceIds"))throw invalid();
        var result=(com.fasterxml.jackson.databind.node.ObjectNode)PropositionStanceResearch.input(input,mapper);
        var focus=focusIds(input);
        if(!focus.isEmpty())result.set("focusSourceIds",mapper.valueToTree(focus));
        if(input.path("separateFocusContext").asBoolean(false)) {
            if(focus.isEmpty())throw new ReaderValidationFailure("QUESTION_FOCUS_INPUT","/focusSourceIds");
            var passages=result.remove("passages");
            var target=result.putArray("targetPassages");var context=result.putArray("contextPassages");
            for(var passage:passages)(focus.contains(passage.path("id").asText())?target:context).add(passage);
        }
        return result;
    }
    /** Focus selects reading scope only; all source context remains available. */
    private static Set<String> focusIds(JsonNode input) {
        var focus=new LinkedHashSet<String>();if(!input.has("focusSourceIds"))return focus;
        if(!input.path("focusSourceIds").isArray()||input.path("focusSourceIds").isEmpty())throw new ReaderValidationFailure("QUESTION_FOCUS_INPUT","/focusSourceIds");
        var known=new HashSet<String>();input.path("passages").forEach(p->known.add(p.path("id").asText()));
        for(var id:input.path("focusSourceIds"))if(!id.isTextual()||!known.contains(id.asText())||!focus.add(id.asText()))throw new ReaderValidationFailure("QUESTION_FOCUS_INPUT","/focusSourceIds");
        return focus;
    }
    /** Keep expected answers, source plans and review notes out of independent answering calls. */
    static JsonNode probeInput(JsonNode input,com.fasterxml.jackson.databind.ObjectMapper mapper) {
        var result=mapper.createObjectNode();var questions=result.putArray("questions");
        var questionIds=new HashSet<String>();
        if(!input.path("passages").isArray()||!input.path("questions").isArray())throw invalid();
        result.set("passages",PropositionStanceResearch.input(input,mapper).path("passages"));
        for(var q:input.path("questions")) {
            String id=q.path("id").asText(),text=q.path("text").asText();
            if(id.isBlank()||text.isBlank()||!questionIds.add(id))throw invalid();
            var question=questions.addObject().put("id",id).put("text",text);
            var scope=questionBlocks(q,input);
            if(!scope.isEmpty())question.set("blockIds",mapper.valueToTree(scope));
        }
        if(questions.isEmpty())throw invalid();
        return result;
    }
    /** Optional evidence scope; this cannot prevent semantic leakage from visible context. */
    private static Set<String> questionBlocks(JsonNode question,JsonNode input) {
        var result=new LinkedHashSet<String>();
        if(!question.has("blockIds"))return result;
        var known=new HashSet<String>();input.path("passages").forEach(p->known.add(p.path("id").asText()));
        var ids=question.path("blockIds");
        if(!ids.isArray()||ids.isEmpty())throw invalid();
        for(var id:ids)if(!id.isTextual()||!known.contains(id.asText())||!result.add(id.asText()))throw invalid();
        return result;
    }
    static Map<String,Object> schema(JsonNode input) {
        var props=new LinkedHashMap<String,Object>();props.put("questionId",Map.of("type","string"));props.put("status",Map.of("type","string","enum",List.of("answered","not_stated")));props.put("answer",Map.of("type","string","minLength",1));
        props.put("excerpts",Map.of("type","array","items",Map.of("type","object","properties",Map.of("blockId",Map.of("type","string"),"quote",Map.of("type","string")),"required",List.of("blockId","quote"),"additionalProperties",false)));
        return Map.of("type","object","properties",Map.of("answers",Map.of("type","array","items",Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false))),"required",List.of("answers"),"additionalProperties",false);
    }
    static Map<String,Object> planSchema() {
        var props=new LinkedHashMap<String,Object>();
        for(String name:List.of("id","text","sourceAnswer")) props.put(name,Map.of("type","string"));
        props.put("excerpts",Map.of("type","array","items",Map.of("type","object","properties",Map.of("blockId",Map.of("type","string"),"quote",Map.of("type","string")),"required",List.of("blockId","quote"),"additionalProperties",false)));
        return Map.of("type","object","properties",Map.of("questions",Map.of("type","array","items",Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false))),"required",List.of("questions"),"additionalProperties",false);
    }
    static JsonNode validatePlan(JsonNode output,JsonNode input) {
        var focus=focusIds(input);
        var result=output.path("questions");if(!result.isArray()||result.isEmpty())throw invalid();
        var ids=new HashSet<String>();var blocks=new HashMap<String,String>();
        input.path("passages").forEach(p->blocks.put(p.path("id").asText(),p.path("text").asText()));
        for(int questionIndex=0;questionIndex<result.size();questionIndex++) {
            var q=result.get(questionIndex);
            for(String field:List.of("id","text","sourceAnswer")) if(!q.path(field).isTextual()||q.path(field).asText().isBlank())throw invalid();
            if(!ids.add(q.path("id").asText())||!q.path("excerpts").isArray()||q.path("excerpts").isEmpty())throw invalid();
            for(var e:q.path("excerpts")) {
                String original=blocks.get(e.path("blockId").asText()),quote=e.path("quote").asText();
                if(original==null||quote.isBlank()||!original.contains(quote))throw invalid();
            }
            if(!focus.isEmpty()) {
                boolean anchored=false;
                for(var e:q.path("excerpts"))if(focus.contains(e.path("blockId").asText()))anchored=true;
                if(!anchored)throw new ReaderValidationFailure("QUESTION_OUTSIDE_FOCUS","/questions/"+questionIndex);
            }
        }
        return result.deepCopy();
    }
    static JsonNode validate(JsonNode output,JsonNode input) {
        var expected=new HashSet<String>();input.path("questions").forEach(q->expected.add(q.path("id").asText()));
        var scopes=new HashMap<String,Set<String>>();
        input.path("questions").forEach(q->scopes.put(q.path("id").asText(),questionBlocks(q,input)));
        var blocks=new HashMap<String,String>();input.path("passages").forEach(p->blocks.put(p.path("id").asText(),p.path("text").asText()));
        var answers=output.path("answers");if(!answers.isArray()||answers.size()!=expected.size()) throw invalid();
        for(int index=0;index<answers.size();index++) {
            var answer=answers.get(index);String path="/answers/"+index;
            if(!expected.remove(answer.path("questionId").asText()))
                throw new ReaderValidationFailure("REPAIR_CONTRACT",path+"/questionId");
            if(!answer.path("answer").isTextual()||answer.path("answer").asText().isBlank())
                throw new ReaderValidationFailure("OUTPUT_SHAPE",path+"/answer");
            if(!answer.path("excerpts").isArray())
                throw new ReaderValidationFailure("OUTPUT_SHAPE",path+"/excerpts");
            String status=answer.path("status").asText();
            if(!Set.of("answered","not_stated").contains(status))
                throw new ReaderValidationFailure("OUTPUT_SHAPE",path+"/status");
            if(status.equals("answered")&&answer.path("excerpts").isEmpty())
                throw new ReaderValidationFailure("REPAIR_CONTRACT",path+"/excerpts");
            for(int excerptIndex=0;excerptIndex<answer.path("excerpts").size();excerptIndex++) {
                var excerpt=answer.path("excerpts").get(excerptIndex);
                String excerptPath=path+"/excerpts/"+excerptIndex;
                var scope=scopes.get(answer.path("questionId").asText());
                if(!scope.isEmpty()&&!scope.contains(excerpt.path("blockId").asText()))
                    throw new ReaderValidationFailure("QUESTION_OUTSIDE_FOCUS",excerptPath+"/blockId");
                var text=blocks.get(excerpt.path("blockId").asText());var quote=excerpt.path("quote").asText();
                if(text==null)throw new ReaderValidationFailure("UNKNOWN_BLOCK",excerptPath+"/blockId");
                if(quote.isBlank()||!text.contains(quote))
                    throw new ReaderValidationFailure("QUOTE_MISMATCH",excerptPath+"/quote");
            }
        }
        return answers.deepCopy();
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("REPAIR_CONTRACT","/answers");}
}
