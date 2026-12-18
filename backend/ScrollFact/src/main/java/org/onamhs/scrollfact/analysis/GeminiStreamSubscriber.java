package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.io.*;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Bounded SSE decoder. Only answer text is published; thoughts and signatures never leave this adapter. */
final class GeminiStreamSubscriber implements HttpResponse.BodySubscriber<byte[]> {
    private final ObjectMapper json=new ObjectMapper();
    private final CompletableFuture<byte[]> result=new CompletableFuture<>();
    private final ByteArrayOutputStream line=new ByteArrayOutputStream();
    private final StringBuilder frame=new StringBuilder(),answer=new StringBuilder();
    private final ObjectNode envelope=json.createObjectNode(),candidate=json.createObjectNode();
    private final Consumer<String> update;
    private final boolean groq;
    private Flow.Subscription subscription;
    private int received;
    GeminiStreamSubscriber(Consumer<String> update){this(update,false);}
    GeminiStreamSubscriber(Consumer<String> update,boolean groq){this.update=update;this.groq=groq;}
    public CompletionStage<byte[]> getBody(){return result;}
    public void onSubscribe(Flow.Subscription value){subscription=value;value.request(1);}
    public void onNext(List<ByteBuffer> buffers){
        try {
            for(var buffer:buffers)while(buffer.hasRemaining()) {
                if(++received>4*1024*1024)throw new ApiFailure(502,"evaluation_too_large","AI 분석 결과 크기 상한을 초과했습니다.");
                int b=buffer.get()&255;
                if(b==10)readLine();else line.write(b);
            }
            subscription.request(1);
        }catch(Exception failure){subscription.cancel();result.completeExceptionally(failure);}
    }
    private void readLine() throws IOException {
        String text=line.toString(StandardCharsets.UTF_8);line.reset();
        if(text.endsWith("\r"))text=text.substring(0,text.length()-1);
        if(text.isEmpty()){dispatch();return;}
        if(text.startsWith("data:")) {
            String data=text.substring(5);if(data.startsWith(" "))data=data.substring(1);
            if(!frame.isEmpty())frame.append('\n');frame.append(data);
        }
    }
    private void dispatch() throws IOException {
        if(frame.isEmpty())return;
        String data=frame.toString();frame.setLength(0);
        if(data.equals("[DONE]"))return;
        JsonNode chunk=json.readTree(data);
        if(chunk==null||!chunk.isObject()||chunk.has("error"))throw new IOException("Invalid Gemini stream event");
        if(groq)chunk=GroqProtocol.chunk(chunk,json);
        if(chunk.has("usageMetadata"))envelope.set("usageMetadata",chunk.get("usageMetadata"));
        if(chunk.has("promptFeedback"))envelope.set("promptFeedback",chunk.get("promptFeedback"));
        var item=chunk.path("candidates").path(0);
        if(item.has("finishReason"))candidate.set("finishReason",item.get("finishReason"));
        boolean changed=false;
        for(var part:item.path("content").path("parts")) {
            if(!part.path("thought").asBoolean()&&part.path("text").isTextual()) {
                answer.append(part.get("text").asText());changed=true;
            }
        }
        if(changed)update.accept(answer.toString());
    }
    public void onError(Throwable error){result.completeExceptionally(error);}
    public void onComplete(){
        try {
            if(line.size()>0)readLine();dispatch();
            if(!candidate.has("finishReason")&&!envelope.has("promptFeedback"))throw new IOException("Truncated Gemini stream");
            candidate.set("content",json.createObjectNode().set("parts",json.createArrayNode().add(json.createObjectNode().put("text",answer.toString()))));
            envelope.set("candidates",json.createArrayNode().add(candidate));
            result.complete(json.writeValueAsBytes(envelope));
        }catch(Exception failure){result.completeExceptionally(failure);}
    }
}
