package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Set;

/** Offline adapter for matched text-only experiments; no credentials or network calls. */
final class GroqResearchContract {
    static final class Failure extends IllegalArgumentException {
        final String code;
        Failure(String code){super("Groq research contract: "+code);this.code=code;}
    }
    static ObjectNode hiddenReasoning(ObjectNode request) {
        if(!request.path("model").asText().equals("qwen/qwen3.8-27b"))throw invalid("REASONING_FORMAT_MODEL");
        var result=request.deepCopy();result.put("reasoning_format","hidden");return result;
    }
    static ObjectNode request(JsonNode gemini, String model, String effort, ObjectMapper mapper) {
        if(model == null || !model.matches("[A-Za-z0-9._/-]+")) throw invalid("MODEL");
        fields(gemini, Set.of("systemInstruction", "contents", "generationConfig"));
        fields(gemini.path("systemInstruction"), Set.of("parts"));
        var contents=gemini.path("contents");
        if(!contents.isArray() || contents.size()!=1) throw invalid("CONTENTS");
        var user=contents.get(0); fields(user,Set.of("role","parts"));
        if(!user.path("role").asText().equals("user")) throw invalid("ROLE");
        var config=gemini.path("generationConfig");
        fields(config,Set.of("responseMimeType","responseJsonSchema","maxOutputTokens","candidateCount","temperature","thinkingConfig"));
        if(!config.path("responseMimeType").asText().equals("application/json") || (config.has("candidateCount")&&config.path("candidateCount").asInt()!=1))
            throw invalid("GENERATION");
        if(!config.path("maxOutputTokens").isIntegralNumber() || config.path("maxOutputTokens").asInt()<1) throw invalid("TOKEN_LIMIT");
        // Do not claim Gemini HIGH and another model's high have equivalent compute budgets.
        if(effort==null || !Set.of("provider_default","none","low","medium","high").contains(effort)) throw invalid("EFFORT");
        if(effort.equals("none") && !model.equals("qwen/qwen3.8-27b")) throw invalid("EFFORT_MODEL");
        var result=mapper.createObjectNode().put("model",model).put("max_completion_tokens",config.path("maxOutputTokens").asInt());
        var messages=result.putArray("messages");
        messages.addObject().put("role","system").put("content",text(gemini.path("systemInstruction")));
        messages.addObject().put("role","user").put("content",text(user));
        var format=result.putObject("response_format");
        if(config.has("responseJsonSchema")) {
            if(!config.path("responseJsonSchema").isObject())throw invalid("SCHEMA");
            format.put("type","json_schema");
            format.putObject("json_schema").put("name","scrollfact_research").put("strict",true)
                .set("schema",config.path("responseJsonSchema").deepCopy());
        } else format.put("type","json_object");
        if(!effort.equals("provider_default"))result.put("reasoning_effort",effort);
        if(config.has("temperature")) {
            if(!config.path("temperature").isNumber() || config.path("temperature").asDouble()<0 || config.path("temperature").asDouble()>2)throw invalid("TEMPERATURE");
            result.set("temperature",config.path("temperature").deepCopy());
        }
        return result;
    }

    /** Validate the actual provider-shaped request, after conversion and all options. */
    static String verifyRequiredLessons(JsonNode request, ObjectMapper mapper)throws java.io.IOException {
        var messages=request.path("messages");
        if(!messages.isArray() || messages.size()!=2 || !messages.get(0).path("role").asText().equals("system")
                || !messages.get(1).path("role").asText().equals("user")
                || !messages.get(0).path("content").isTextual())throw invalid("LESSON_MESSAGE_SHAPE");
        FailureLessons.requireComplete(messages.get(0).path("content").asText());
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(mapper.writeValueAsBytes(request)));
        }catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }

    static String finalContent(JsonNode response) {
        var choices=response.path("choices");
        if(!choices.isArray()||choices.size()!=1)throw invalid("CHOICES");
        var choice=choices.get(0);var message=choice.path("message");
        if(!choice.path("finish_reason").asText().equals("stop"))throw invalid("INCOMPLETE");
        if(!message.path("refusal").isMissingNode()&&!message.path("refusal").isNull())throw invalid("REFUSAL");
        if(message.has("tool_calls"))throw invalid("TOOL_CALLS");
        if(!message.path("content").isTextual()||message.path("content").asText().isBlank())throw invalid("CONTENT");
        return message.path("content").asText();
    }
    static JsonNode output(JsonNode response,ObjectMapper mapper)throws java.io.IOException {
        // Only final content is parsed. Provider reasoning fields are never read or returned.
        return mapper.copy().enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .readTree(finalContent(response));
    }

    static ObjectNode usage(JsonNode response,ObjectMapper mapper) {
        var out=mapper.createObjectNode();var usage=response.path("usage");
        for(String name:Set.of("prompt_tokens","completion_tokens","total_tokens")) {
            var value=usage.path(name);
            if(value.isIntegralNumber()&&value.canConvertToLong()&&value.asLong()>=0)out.set(name,value.deepCopy());
        }
        var reasoning=usage.path("completion_tokens_details").path("reasoning_tokens");
        if(reasoning.isIntegralNumber()&&reasoning.canConvertToLong()&&reasoning.asLong()>=0)out.set("reasoning_tokens",reasoning.deepCopy());
        // Keep provider-native fields: do not add reasoning to completion and double-count.
        return out;
    }
    private static String text(JsonNode message) {
        var parts=message.path("parts");
        if(!parts.isArray()||parts.size()!=1)throw invalid("TEXT_ONLY");
        fields(parts.get(0),Set.of("text"));
        if(!parts.get(0).path("text").isTextual())throw invalid("TEXT_ONLY");
        return parts.get(0).path("text").asText();
    }
    private static void fields(JsonNode node,Set<String> allowed) {
        if(!node.isObject())throw invalid("SHAPE");
        node.fieldNames().forEachRemaining(name->{if(!allowed.contains(name))throw invalid("UNSUPPORTED_FIELD");});
    }
    private static Failure invalid(String code){return new Failure(code);}
}
