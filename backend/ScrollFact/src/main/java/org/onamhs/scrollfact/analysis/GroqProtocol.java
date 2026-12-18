package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Provider wire adapter only: existing source validation and prompt lessons remain mandatory. */
final class GroqProtocol {
    static ObjectNode request(JsonNode input,String model,boolean stream,ObjectMapper json) {
        var out=json.createObjectNode().put("model",model).put("stream",stream);
        var messages=out.putArray("messages");
        var config=input.path("generationConfig");
        String system=text(input.path("systemInstruction").path("parts"));
        var schema=config.path("responseJsonSchema");
        boolean teaching=system.contains(FailureLessons.MARKER);
        system=GroqLessons.adapt(system,schema);
        if(teaching) {
            GroqLessons.verify(system,schema);
            org.slf4j.LoggerFactory.getLogger(GroqProtocol.class).info("Groq wire lessons verified job={} examples={}",org.slf4j.MDC.get("analysisId"),GroqLessons.ids(schema));
        }
        // Streaming + strict structured outputs is not supported by Groq. JSON mode
        // plus the complete schema and the existing server validators are used instead.
        if(!schema.isMissingNode())system+="\nReturn only a JSON object matching this schema exactly:\n"+schema;
        if(!system.isBlank())messages.addObject().put("role","system").put("content",system);
        var calls=new HashMap<String,Deque<String>>();int serial=0;
        for(var content:input.path("contents")) {
            var parts=content.path("parts");
            var responses=new ArrayList<JsonNode>();var functions=new ArrayList<JsonNode>();
            var blocks=json.createArrayNode();
            for(var p:parts) {
                if(p.has("functionResponse")){responses.add(p.path("functionResponse"));continue;}
                if(p.has("functionCall")){functions.add(p.path("functionCall"));continue;}
                if(p.path("thought").asBoolean())continue;
                if(p.has("text"))blocks.addObject().put("type","text").put("text",p.path("text").asText());
                if(p.has("inlineData")) {
                    if(!model.contains("llama-4")&&!model.contains("muse-spark"))throw new ApiFailure(422,"groq_vision_unsupported","선택한 Groq 모델은 이미지 입력을 지원하지 않습니다. 이미지 분석용 모델을 선택해 주세요. 이미지를 누락한 분석은 진행하지 않았습니다.");
                    var image=p.path("inlineData");blocks.addObject().put("type","image_url").putObject("image_url").put("url","data:"+image.path("mimeType").asText()+";base64,"+image.path("data").asText());
                }
            }
            for(var response:responses) {
                var pending=calls.get(response.path("name").asText());
                String id=response.path("id").asText("");
                if(id.isBlank()&&(pending==null||pending.isEmpty()))throw new IllegalArgumentException("Unmatched tool response");
                if(id.isBlank())id=pending.removeFirst();else if(pending!=null)pending.remove(id);
                messages.addObject().put("role","tool").put("tool_call_id",id).put("content",response.path("response").toString());
            }
            if(blocks.isEmpty()&&functions.isEmpty())continue;
            var message=messages.addObject().put("role",content.path("role").asText().equals("model")?"assistant":"user");
            if(blocks.size()==1&&blocks.get(0).path("type").asText().equals("text"))message.put("content",blocks.get(0).path("text").asText());
            else if(!blocks.isEmpty())message.set("content",blocks);
            else message.putNull("content");
            if(!functions.isEmpty()) {
                var toolCalls=message.putArray("tool_calls");
                for(var fn:functions) {
                    String name=fn.path("name").asText(),id=fn.path("id").asText("");if(id.isBlank())id="sf_call_"+(++serial);
                    calls.computeIfAbsent(name,k->new ArrayDeque<>()).add(id);
                    toolCalls.addObject().put("id",id).put("type","function").putObject("function").put("name",name).put("arguments",fn.path("args").toString());
                }
            }
        }
        if(input.has("tools")) {
            var tools=out.putArray("tools");
            for(var group:input.path("tools"))for(var fn:group.path("functionDeclarations")) {
                var function=tools.addObject().put("type","function").putObject("function");
                function.put("name",fn.path("name").asText()).put("description",fn.path("description").asText());
                function.set("parameters",fn.has("parametersJsonSchema")?fn.get("parametersJsonSchema"):fn.path("parameters"));
            }
            String mode=input.path("toolConfig").path("functionCallingConfig").path("mode").asText("AUTO");
            var allowed=input.path("toolConfig").path("functionCallingConfig").path("allowedFunctionNames");
            if(mode.equals("ANY")&&allowed.size()==1)out.putObject("tool_choice").put("type","function").putObject("function").put("name",allowed.path(0).asText());
            else out.put("tool_choice",mode.equals("ANY")?"required":mode.equals("NONE")?"none":"auto");
        } else if(config.path("responseMimeType").asText().equals("application/json"))out.putObject("response_format").put("type","json_object");
        out.put("max_completion_tokens",Math.min(4096,config.path("maxOutputTokens").asInt(4096)));
        if(config.has("temperature"))out.set("temperature",config.get("temperature"));
        if(model.startsWith("openai/gpt-oss")) {
            String effort=config.path("reasoningEffort").asText("low");
            if(!Set.of("low","medium","high").contains(effort))throw new IllegalArgumentException("Invalid reasoning effort");
            out.put("reasoning_effort",effort);
        }
        if(stream)out.putObject("stream_options").put("include_usage",true);
        return out;
    }
    static String text(JsonNode parts) {var text=new StringBuilder();for(var p:parts)if(p.has("text"))text.append(p.path("text").asText()).append('\n');return text.toString();}
    static ObjectNode response(JsonNode input,ObjectMapper json) {
        var result=base(input,json);var choice=input.path("choices").path(0);var message=choice.path("message");
        var candidate=result.putArray("candidates").addObject().put("finishReason",finish(choice.path("finish_reason").asText()));
        var parts=candidate.putObject("content").put("role","model").putArray("parts");
        if(message.path("content").isTextual())parts.addObject().put("text",message.path("content").asText());
        for(var call:message.path("tool_calls")) {
            var fn=call.path("function");var node=parts.addObject().putObject("functionCall").put("name",fn.path("name").asText()).put("id",call.path("id").asText());
            try{node.set("args",json.readTree(fn.path("arguments").asText()));}catch(Exception e){throw new ApiFailure(502,"groq_tool_json","Groq 도구 인수 형식이 잘못됐습니다.");}
        }
        return result;
    }
    static ObjectNode chunk(JsonNode input,ObjectMapper json) {
        var result=base(input,json);var choice=input.path("choices").path(0);
        if(!choice.isMissingNode()) {
            var candidate=result.putArray("candidates").addObject();
            if(choice.path("finish_reason").isTextual())candidate.put("finishReason",finish(choice.path("finish_reason").asText()));
            String text=choice.path("delta").path("content").asText("");
            candidate.putObject("content").putArray("parts").addObject().put("text",text);
        }
        return result;
    }
    private static ObjectNode base(JsonNode input,ObjectMapper json) {
        var out=json.createObjectNode();var usage=input.has("usage")?input.path("usage"):input.path("x_groq").path("usage");
        if(usage.isObject())out.putObject("usageMetadata").put("promptTokenCount",usage.path("prompt_tokens").asLong()).put("candidatesTokenCount",usage.path("completion_tokens").asLong()).put("thoughtsTokenCount",0);
        return out;
    }
    private static String finish(String value) {return value.equals("stop")||value.equals("tool_calls")?"STOP":value.equals("length")?"MAX_TOKENS":value;}
}
