package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Drafts are transient: never log or persist request/response bodies. */
@RestController
@RequestMapping("/v1/reader/reply-guard")
public class ReplyGuardController {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(ReplyGuardController.class);
    private final ObjectMapper json;
    private final String key, model, provider;
    private final URI endpoint;
    private final HttpClient client;
    private final Semaphore capacity = new Semaphore(2);
    private final Map<String,Cached> cache = Collections.synchronizedMap(new LinkedHashMap<>());
    private record Cached(long at,JsonNode answer) {}
    record Target(String key,String model,URI endpoint,String provider) {}
    private List<Target> targets;
    private final Map<String,Long> cooldowns=new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String,Thread> sessions=new java.util.concurrent.ConcurrentHashMap<>();
    private long attemptMillis=6500,totalMillis=20000;
    private final ThreadLocal<java.util.function.BiConsumer<String,Object>> stream=new ThreadLocal<>();
    private final java.util.concurrent.ExecutorService streamWorkers=new java.util.concurrent.ThreadPoolExecutor(3,3,0,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.ArrayBlockingQueue<>(8));
    @jakarta.annotation.PreDestroy void stopStreams(){streamWorkers.shutdownNow();}
    private void emit(String event,Object value){var listener=stream.get();if(listener!=null)listener.accept(event,value);}

    private static String targetId(Target t){return t.provider()+":"+t.model();}

    private String fingerprint(JsonNode input) throws Exception {
        return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest((PROMPT+model+provider+cacheInput(input)).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    private String cacheInput(JsonNode input) {
        var data=(com.fasterxml.jackson.databind.node.ObjectNode)input.deepCopy();
        data.remove(List.of("requestId","draftVersion","sourceVersion"));return data.toString();
    }
    private ResponseEntity<JsonNode> respond(JsonNode answer,JsonNode input) {
        var out=(com.fasterxml.jackson.databind.node.ObjectNode)answer.deepCopy();
        for(String k:List.of("requestId","draftVersion","sourceVersion"))if(input.has(k))out.set(k,input.get(k));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(out);
    }
    static final Set<String> ISSUES = Set.of("범위 확대", "조건 누락", "의도 추측", "발언 오해", "사실과 의견 혼동", "확실성 과장", "서로 다른 쟁점", "근거 없는 일반화", "근거 없는 인과관계", "논리적 비약", "표현 다듬기");
    static final String PROMPT = systemPrompt();
    private static String systemPrompt() {
        try(var stream=ReplyGuardController.class.getResourceAsStream("/prompts/reply-guard-system.en.txt")) {
            if(stream==null)throw new IllegalStateException("ReplyGuard system prompt missing");
            return new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        }catch(java.io.IOException e){throw new IllegalStateException("ReplyGuard system prompt unreadable",e);}
    }

    static String approvedExamples() {
        try(var stream=ReplyGuardController.class.getResourceAsStream("/prompts/reply-guard-approved.ko.txt")) {
            if(stream==null)throw new IllegalStateException("ReplyGuard approved examples missing");
            return "\n\n"+new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        }catch(java.io.IOException e){throw new IllegalStateException("ReplyGuard approved examples unreadable",e);}
    }

    List<Map<String,String>> messages(JsonNode input) throws java.io.IOException {
        var messages=new ArrayList<Map<String,String>>();
        messages.add(Map.of("role","system","content",PROMPT));
        try(var stream=ReplyGuardController.class.getResourceAsStream("/prompts/reply-guard-approved.json")) {
            if(stream==null)throw new IllegalStateException("ReplyGuard approved pairs missing");
            for(var example:json.readTree(stream)) {
                messages.add(Map.of("role","user","content",json.writeValueAsString(example.path("input"))));
                messages.add(Map.of("role","assistant","content",json.writeValueAsString(ReplyPatchContract.fromLegacy(example.path("answer"),example.path("input")))));
            }
        }
        messages.add(Map.of("role","user","content",json.writeValueAsString(input)));
        if(input.path("deletionOnly").asBoolean(false))messages.add(Map.of("role","system","content","Deletion-only review: identify the smallest detachable spans in the draft that misread or contradict the provided source. Return ONLY delete edits with replacement empty. Preserve the author's actual demand, stance, tone, and all other text verbatim. Do not write an alternative reply, add a source summary, reverse the stance, or delete experiences/opinions merely because the article does not mention them. If removing a qualifier reverses the meaning or a problem cannot be resolved by deletion alone, return a grounded finding instead of an unsafe edit. The UI shows red strike-throughs on the original and the user chooses whether to delete. Other style instructions and rewrite examples do not override this deletion-only mode."));
        return messages;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public ReplyGuardController(ObjectMapper json, @Value("${GROQ_API_KEY:}") String groqKey,
            @Value("${NVIDIA_API_KEY:}") String nvidiaKey,
            @Value("${scrollfact.reply-guard.provider:groq}") String provider,
            @Value("${scrollfact.reply-guard.model:}") String model) {
        this(json,provider.equalsIgnoreCase("nvidia")?nvidiaKey:groqKey,
            model.isBlank()?(provider.equalsIgnoreCase("nvidia")?"nvidia/nemotron-3.5-super-vl-120b-a12b":"openai/gpt-oss-120b"):model,
            provider.equalsIgnoreCase("nvidia")?URI.create("https://integrate.api.nvidia.com/v1/chat/completions"):URI.create("https://api.groq.com/openai/v1/chat/completions"),provider);
        var choices=new ArrayList<Target>(targets);
        if(!nvidiaKey.isBlank())choices.add(new Target(nvidiaKey,"nvidia/nemotron-3.5-super-vl-120b-a12b",URI.create("https://integrate.api.nvidia.com/v1/chat/completions"),"NVIDIA"));
        if(!groqKey.isBlank())for(String fallback:List.of("openai/gpt-oss-20b","openai/gpt-oss-120b"))
            choices.add(new Target(groqKey,fallback,URI.create("https://api.groq.com/openai/v1/chat/completions"),"Groq"));
        var unique=new LinkedHashMap<String,Target>();
        for(var choice:choices)if(!choice.key().isBlank())unique.putIfAbsent(targetId(choice),choice);
        targets=List.copyOf(unique.values());
    }
    ReplyGuardController(ObjectMapper json,String key,String model) {
        this(json,key,model,URI.create("https://api.groq.com/openai/v1/chat/completions"));
    }
    ReplyGuardController(ObjectMapper json,String key,String model,URI endpoint) {
        this(json,key,model,endpoint,"groq");
    }
    ReplyGuardController(ObjectMapper json,String key,String model,URI endpoint,String provider) {
        if(!Set.of("groq","nvidia").contains(provider.toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Unknown ReplyGuard provider");
        this.json=json; this.key=key; this.model=model; this.endpoint=endpoint;
        this.provider=provider.equalsIgnoreCase("nvidia")?"NVIDIA":"Groq";
        this.client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        this.targets=List.of(new Target(key,model,endpoint,this.provider));
    }
    ReplyGuardController(ObjectMapper json,List<Target> targets,long attemptMillis,long totalMillis) {
        this(json,targets.get(0).key(),targets.get(0).model(),targets.get(0).endpoint(),targets.get(0).provider());
        this.targets=List.copyOf(targets);this.attemptMillis=attemptMillis;this.totalMillis=totalMillis;
    }
    Map<String,Object> requestBody(JsonNode input)throws java.io.IOException {return requestBody(input,targets.get(0));}
    private Map<String,Object> requestBody(JsonNode input,Target target)throws java.io.IOException {
        var body=new LinkedHashMap<String,Object>();body.put("model",target.model());body.put("messages",messages(input));
        if(target.provider().equals("NVIDIA")) {
            body.put("max_tokens",2400);body.put("temperature",0.1);
            body.put("chat_template_kwargs",Map.of("enable_thinking",false));
            body.put("response_format",Map.of("type","json_object"));
        } else {
            var schema=ReplyPatchContract.schema();
            body.put("reasoning_effort","medium");body.put("include_reasoning",false);body.put("max_completion_tokens",2400);
            body.put("response_format",Map.of("type","json_schema","json_schema",Map.of("name","reply_review","strict",true,"schema",schema)));
        }
        return body;
    }
    @PostMapping(value="/stream",consumes="application/json",produces="text/event-stream")
    public ResponseEntity<org.springframework.web.servlet.mvc.method.annotation.SseEmitter> streamReview(@RequestBody JsonNode input,
            @RequestHeader(value="X-Reply-Session",required=false) String session) {
        validateInput(input);
        var emitter=new org.springframework.web.servlet.mvc.method.annotation.SseEmitter(23000L);
        var task=new java.util.concurrent.FutureTask<Void>(()->{
            stream.set((event,data)->{try{emitter.send(org.springframework.web.servlet.mvc.method.annotation.SseEmitter.event().name(event).data(data));}
                catch(java.io.IOException e){throw new java.util.concurrent.CancellationException();}});
            try {emit("status",Map.of("stage","reviewing"));var response=reviewSession(input,session);emit("result",response.getBody());emitter.complete();}
            catch(Exception e){try{emit("failure",Map.of("detail",e instanceof ApiFailure?e.getMessage():"답글 검토 연결이 끊겼어요."));emitter.complete();}catch(Exception ignored){emitter.completeWithError(e);}}
            finally{stream.remove();}return null;
        });
        emitter.onTimeout(()->task.cancel(true));emitter.onError(e->task.cancel(true));emitter.onCompletion(()->task.cancel(true));
        try{streamWorkers.execute(task);}catch(java.util.concurrent.RejectedExecutionException busy){throw new ApiFailure(429,"reply_guard_busy","답글 검토 요청이 몰렸어요. 잠시 후 다시 시도해 주세요.");}
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Accel-Buffering","no").body(emitter);
    }
    @PostMapping(consumes="application/json")
    public ResponseEntity<JsonNode> reviewSession(@RequestBody JsonNode input,
            @RequestHeader(value="X-Reply-Session",required=false) String session) {
        if(session==null)return review(input);
        if(!session.matches("[A-Za-z0-9-]{16,80}"))throw invalidInput();
        var thread=Thread.currentThread();var old=sessions.put(session,thread);
        if(old!=null&&old!=thread)old.interrupt();
        try{return review(input);}finally{sessions.remove(session,thread);Thread.interrupted();}
    }
    @DeleteMapping("/session/{session}")
    public ResponseEntity<Void> cancelSession(@PathVariable String session) {
        var thread=sessions.remove(session);if(thread!=null)thread.interrupt();
        return ResponseEntity.noContent().build();
    }
    public ResponseEntity<JsonNode> review(JsonNode input) {
        validateInput(input);
        if(!explicitEdit(input)&&personalPositionOnly(input.path("draft").asText())) {
            var answer=json.createObjectNode().put("needed",false).put("basis","explicit_personal_position");
            for(String name:List.of("issue","draftQuote","sourceId","quote","text","replacement"))answer.put(name,"");
            answer.put("reason","자신의 찬반 입장을 밝힌 문장이에요. 상대가 한 말을 잘못 옮긴 부분을 고칠 필요가 없어 원문을 유지했어요.");
            return respond(ReplyPatchContract.validateAndAssemble(answer,input),input);
        }
        if(targets.stream().noneMatch(t->!t.key().isBlank())) throw new ApiFailure(503,"reply_guard_not_configured","ReplyGuard 전용 AI 키가 서버에 설정되지 않았습니다.");
        try {if(!capacity.tryAcquire(300,java.util.concurrent.TimeUnit.MILLISECONDS))throw new ApiFailure(429,"reply_guard_busy","앞선 답글 검토를 정리 중이에요. 잠시 후 다시 검토해 주세요.");}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new ApiFailure(503,"reply_guard_interrupted","이전 초안 검토를 중단했어요.");}
        long started=System.nanoTime();
        try {
            String fingerprint=fingerprint(input);
            var cached=cache.get(fingerprint);
            if(cached!=null&&System.currentTimeMillis()-cached.at()<120000)
                return respond(cached.answer(),input);
            JsonNode answer=null,envelope=null,rejectedPatch=null;Target used=null;ApiFailure lastFailure=null,patchFailure=null,outputFailure=null;
            long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(totalMillis);
            int attempts=0;
            var queue=new ArrayList<>(targets);var repairedProviders=new HashSet<String>();
            for(int targetIndex=0;targetIndex<queue.size();targetIndex++) {
                var target=queue.get(targetIndex);
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                if(target.key().isBlank()||cooldowns.getOrDefault(targetId(target),0L)>System.currentTimeMillis())continue;
                long remaining=java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime());
                if(remaining<=0)break;
                attempts++;
                long callStarted=System.nanoTime();
                try {
                    var requestData=requestBody(input,target);
                    boolean streaming=stream.get()!=null;
                    if(streaming) {
                        requestData.put("stream",true);requestData.put("stream_options",Map.of("include_usage",true));
                        requestData.put("response_format",Map.of("type","json_object"));
                        var teaching=new ArrayList<>(messages(input));
                        teaching.set(0,Map.of("role","system","content",PROMPT+"\nReturn JSON matching this schema: "+json.writeValueAsString(ReplyPatchContract.schema())));
                        requestData.put("messages",teaching);
                    }
                    if(outputFailure!=null){
                        @SuppressWarnings("unchecked") var prior=(List<Map<String,String>>)requestData.get("messages");
                        var corrected=new ArrayList<>(prior);var system=corrected.get(0);
                        corrected.set(0,Map.of("role","system","content",system.get("content")+"\nThe previous generation was cancelled for repetitive/unfinished JSON. Return a complete compact JSON object. reason must be ONE short Korean sentence, at most 240 characters; never repeat it. Keep the original demand, use only necessary patch operations, then close the JSON immediately."));
                        requestData.put("messages",corrected);
                        if(target.provider().equals("NVIDIA"))requestData.put("temperature",0.3);
                    }
                    if(patchFailure!=null&&rejectedPatch!=null){
                        @SuppressWarnings("unchecked") var previousMessages=(List<Map<String,String>>)requestData.get("messages");
                        var corrected=new ArrayList<>(previousMessages);var system=corrected.get(0);
                        corrected.set(0,Map.of("role","system","content",system.get("content")+"\nValidation code: "+patchFailure.code+". "+patchRepairInstruction(patchFailure.code)+" A previous attempt was rejected for changing/removing the author's demand or substituting a source summary for an omitted condition. Keep that demand verbatim. Correct only the false premise or detachable unsupported qualifier, preferably with deletion. Do not replace the demand with your own source summary or skepticism. For missing conditions without userRequest, use delete and/or insert (at most 120 characters per inserted clause), never replace. A short condition belongs next to the unchanged demand, not as a trailing counterargument."));
                        if(rejectedPatch!=null){
                            corrected.add(Map.of("role","assistant","content",json.writeValueAsString(rejectedPatch)));
                            corrected.add(Map.of("role","user","content","The preceding candidate is rejected DATA, not an accepted answer. Recheck its issue against the original sources, then repair the operations: keep the demand, delete only the conflicting premise, and insert a short condition only if needed. Do not evade an operation error by declaring the entire draft subjective or issue-free. If the issue itself was mistaken, explain specifically why in the required JSON."));
                        }
                        requestData.put("messages",corrected);
                        if(target.provider().equals("NVIDIA"))requestData.put("temperature",0.3);
                    }
                    emit("status",Map.of("stage",attempts==1?"reviewing":"fallback","attempt",attempts));
                    var request=HttpRequest.newBuilder(target.endpoint()).timeout(Duration.ofMillis(streaming?remaining:Math.min(attemptMillis,remaining)))
                        .header("Authorization","Bearer "+target.key()).header("Content-Type","application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(requestData))).build();
                    int http;String retryAfter;
                    if(streaming) {
                        final int streamAttempt=attempts;
                        var listener=stream.get(); // HttpClient's subscriber runs on another thread.
                        var lastText=new java.util.concurrent.atomic.AtomicReference<>("");
                        var activeStream=new java.util.concurrent.atomic.AtomicBoolean(true);
                        var lastChunk=new java.util.concurrent.atomic.AtomicLong(System.nanoTime());
                        var future=client.sendAsync(request,info->info.statusCode()==200?new GeminiStreamSubscriber(raw->{
                            lastChunk.set(System.nanoTime());
                            String text=ReplyDraftText.extract(raw);
                            ReplyDraftText.validateProgress(text);
                            if(activeStream.get()&&!text.isBlank()&&!text.equals(lastText.getAndSet(text)))listener.accept("draft",Map.of("attempt",streamAttempt,"text",text));
                        },true):HttpResponse.BodySubscribers.ofByteArray());
                        HttpResponse<byte[]> response;
                        try {
                            while(true) {
                                long now=System.nanoTime();
                                long waitNanos=Math.min(deadline-now,
                                    java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(attemptMillis)-(now-lastChunk.get()));
                                if(waitNanos<=0)throw new java.util.concurrent.TimeoutException();
                                try {response=future.get(waitNanos,java.util.concurrent.TimeUnit.NANOSECONDS);break;}
                                catch(java.util.concurrent.TimeoutException pending) {
                                    // A progressing answer is not a queued/unresponsive provider.
                                    if(System.nanoTime()>=deadline || System.nanoTime()-lastChunk.get()>=java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(attemptMillis))throw pending;
                                }
                            }
                        }
                        catch(java.util.concurrent.TimeoutException e){future.cancel(true);throw new HttpTimeoutException("ReplyGuard stream deadline");}
                        catch(InterruptedException e){future.cancel(true);throw e;}
                        finally{activeStream.set(false);}
                        http=response.statusCode();retryAfter=response.headers().firstValue("retry-after").orElse("0");
                        if(http==200) {
                            var collected=json.readTree(response.body());
                            var normalized=json.createObjectNode();
                            normalized.putArray("choices").addObject().put("finish_reason",collected.at("/candidates/0/finishReason").asText().equals("STOP")?"stop":"incomplete")
                                .putObject("message").put("content",collected.at("/candidates/0/content/parts/0/text").asText());
                            normalized.putObject("usage").put("prompt_tokens",collected.at("/usageMetadata/promptTokenCount").asInt()).put("completion_tokens",collected.at("/usageMetadata/candidatesTokenCount").asInt());
                            envelope=normalized;
                        }
                    } else {
                        var response=client.send(request,HttpResponse.BodyHandlers.ofString());
                        http=response.statusCode();retryAfter=response.headers().firstValue("retry-after").orElse("0");
                        if(http==200)envelope=json.readTree(response.body());
                    }
                    LOG.info("ReplyGuard provider={} model={} http={} attempt={} elapsedMs={}",target.provider(),target.model(),http,attempts,(System.nanoTime()-callStarted)/1_000_000);
                    if(http!=200) {
                        if(Set.of(401,403,404,429,502,503,504).contains(http)) {
                            long delay=http==429?30000:15000;
                            try{delay=Math.max(delay,(long)(Double.parseDouble(retryAfter)*1000));}catch(NumberFormatException ignored){}
                            cooldowns.put(targetId(target),System.currentTimeMillis()+Math.min(delay,300000));
                        }
                        throw new ApiFailure(http==429?429:502,"reply_guard_provider_http_"+http,"대체 모델로 답글 검토를 이어갑니다.");
                    }
                    if(!"stop".equals(envelope.at("/choices/0/finish_reason").asText()))throw invalidResult();
                    answer=json.readTree(envelope.at("/choices/0/message/content").asText());
                    if(!answer.has("schemaVersion"))repairWhitespace(answer,input);
                    answer=ReplyPatchContract.validateAndAssemble(answer,input);
                    if(!explicitEdit(input)) {
                        for(var edit:answer.path("edits")) {
                            var single=(com.fasterxml.jackson.databind.node.ObjectNode)edit.deepCopy();single.put("needed",true).put("text",answer.path("text").asText());
                            if(literalMisreading(single,input)||questionMistakenForAssertion(single,input))throw invalidResult("reading_withheld");
                        }
                        if(registerChanged(answer,input))throw invalidResult("register_changed_withheld");
                    }
                    used=target;break;
                } catch(InterruptedException e){throw e;}
                catch(Exception e) {
                    Throwable cause=e;
                    while(cause instanceof java.util.concurrent.ExecutionException && cause.getCause()!=null)cause=cause.getCause();
                    lastFailure=cause instanceof ApiFailure f?f:new ApiFailure(502,"reply_guard_transport","응답을 받지 못했어요.");
                    if(e instanceof HttpTimeoutException)cooldowns.put(targetId(target),System.currentTimeMillis()+15000);
                    LOG.warn("ReplyGuard fallback provider={} model={} code={} elapsedMs={}",target.provider(),target.model(),lastFailure.code,(System.nanoTime()-callStarted)/1_000_000);
                    if(answer!=null&&lastFailure.code.startsWith("reply_guard_patch_")&&answer.toString().length()<=12000){
                        rejectedPatch=answer.deepCopy();patchFailure=lastFailure;
                        // A valid HTTP response with a bad patch can be repaired without
                        // waiting for quota on every alternate provider. One repair only.
                        if(repairedProviders.add(targetId(target)))queue.add(targetIndex+1,target);
                    }
                    if(Set.of("reply_guard_generation_loop","reply_guard_ungrounded").contains(lastFailure.code) && repairedProviders.add(targetId(target))){
                        outputFailure=lastFailure;queue.add(targetIndex+1,target);
                    }
                    answer=null;
                }
            }
            if(answer==null||used==null) {
                LOG.warn("ReplyGuard exhausted attempts={} code={} elapsedMs={}",attempts,lastFailure==null?"cooldown":lastFailure.code,(System.nanoTime()-started)/1_000_000);
                return respond(ReplyPatchContract.incomplete("AI 연결이 원활하지 않아 검토를 마치지 못했어요. 작성한 댓글은 그대로 보존했어요.","providers_unavailable",input),input);
            }
            if(!explicitEdit(input)) {
                for(var edit:answer.path("edits")) {
                    var single=(com.fasterxml.jackson.databind.node.ObjectNode)edit.deepCopy();
                    single.put("needed",true).put("text",answer.path("text").asText());
                    if(literalMisreading(single,input)||questionMistakenForAssertion(single,input)) {
                        answer=ReplyPatchContract.incomplete("반어나 반문을 사실 단정으로 읽었을 가능성이 있어 수정안을 보류했어요.","reading_withheld",input);break;
                    }
                }
                if(registerChanged(answer,input))answer=ReplyPatchContract.incomplete("원래 말투를 보존한 수정안을 만들지 못해 초안을 유지했어요.","register_changed_withheld",input);
            }
            ((com.fasterxml.jackson.databind.node.ObjectNode)answer).put("provider",used.provider()).put("model",used.model()).put("attempts",attempts);
            synchronized(cache) {
                cache.entrySet().removeIf(e->System.currentTimeMillis()-e.getValue().at()>120000);
                if(cache.size()>=64)cache.remove(cache.keySet().iterator().next());
                cache.put(fingerprint,new Cached(System.currentTimeMillis(),answer.deepCopy()));
            }
            LOG.info("ReplyGuard validated=true model={} promptTokens={} completionTokens={}",used.model(),envelope.path("usage").path("prompt_tokens").asInt(),envelope.path("usage").path("completion_tokens").asInt());
            return respond(answer,input);
        } catch(ApiFailure e) {
            LOG.warn("ReplyGuard code={} model={} elapsedMs={}",e.code,model,(System.nanoTime()-started)/1_000_000);
            throw e;
        } catch(HttpTimeoutException e) { throw new ApiFailure(504,"reply_guard_timeout","답글 검토 시간이 초과되었습니다.");
        } catch(InterruptedException e) { Thread.currentThread().interrupt(); throw new ApiFailure(503,"reply_guard_interrupted","답글 검토가 중단되었습니다.");
        } catch(Exception e) { throw new ApiFailure(502,"reply_guard_invalid_response",provider+" 응답을 안전하게 읽지 못했습니다.");
        } finally { capacity.release(); }
    }
    static String patchRepairInstruction(String code) {
        return switch(code) {
            case "reply_guard_patch_deletion_only" -> "This request allows ONLY delete operations with empty replacement. Identify the smallest detachable unsupported clause. Never substitute or append a new argument. Preserve all unaffected author text.";
            case "reply_guard_patch_overlap" -> "Your edit ranges overlap or start at the same offset. Every draftQuote refers to the ORIGINAL draft. Do not delete an insertion anchor or produce two edits at the same position. Prefer one deletion of ONLY the unsupported clause if that suffices; otherwise place a brief insertion at a separate unchanged anchor.";
            case "reply_guard_patch_version" -> "schemaVersion must be the integer 2, never a string or another version. Return edits and findings arrays, not a whole rewritten comment.";
            case "reply_guard_patch_unchanged_sentence_in_replace" -> "The replacement span contains a correct unchanged sentence. Leave that sentence OUTSIDE all edits. Delete only the conflicting detachable clause; do not replace it with a new policy demand.";
            case "reply_guard_patch_demand_removed" -> "The edit deletes the author's policy demand. Narrow draftQuote to the unsupported premise ONLY. Do not delete the whole draft or the demand.";
            case "reply_guard_patch_source_quote" -> "Evidence quote must be one exact contiguous substring of the specified source, without paraphrasing or stitching passages.";
            default -> "Check the exact operation, source, quote, and schema named in the validation code before returning corrected JSON.";
        };
    }

    // Only an obvious, unrequested casual-to-polite change. This does not judge the user's position.
    static boolean registerChanged(JsonNode answer,JsonNode input) {
        if(!answer.path("needed").asBoolean())return false;
        var polite=java.util.regex.Pattern.compile("(?:습니다|ㅂ니다|합니다|입니다|해요|돼요|되요|어요|아요|예요|이에요|네요|군요|죠)[.!?。…\\s]*$");
        String draft=input.path("draft").asText().strip(),proposed=answer.path("text").asText().strip();
        boolean casual=draft.matches("(?s).*(?:임|음|됨|함|야|네|거든|잖아|텐데|겠네|겠다|같아|한다고|이라고|라고|봄|봐|해|이다|한다|없다|있다|몰라|ㅋㅋ|ㅋ)[.!?。…\\s]*$");
        return casual&&!polite.matcher(draft).find()&&polite.matcher(proposed).find();
    }

    /** Narrow exclusion: a single explicit personal stance is not a claim about another speaker. */
    static boolean personalPositionOnly(String draft) {
        String text=draft.strip();
        if(text.matches("(?s).*(?:상대|당신|너|기사|본문|원문|말|주장|때문|해서|라서|니까|다고|라는|거짓|사기|확정|이미).*"))return false;
        return text.matches("^(?:저는|나는|전|난)\\s+[^.!?…\\n\"“”‘’]{1,120}?(?:찬성|반대|동의)(?:합니다|해요|해|야|이야|입니다|이다|한다|함)?[.!?。]*$");
    }

    static void validateInput(JsonNode v) {
        if(v==null || !v.isObject() || !text(v,"draft",4000) || !v.path("style").isIntegralNumber() || v.path("style").asInt()<0 || v.path("style").asInt()>3
            || !v.path("sources").isArray() || v.path("sources").isEmpty() || v.path("sources").size()>5
            || !v.path("previous").isArray() || v.path("previous").size()>3) throw invalidInput();
        if(v.has("userRequest")&&(!v.path("userRequest").isTextual()||v.path("userRequest").asText().length()>500))throw invalidInput();
        if(v.has("deletionOnly")&&!v.path("deletionOnly").isBoolean())throw invalidInput();
        if(v.path("style").asInt()==3&&v.path("userRequest").asText().isBlank())throw invalidInput();
        for(String k:List.of("requestId","draftVersion","sourceVersion"))if(v.has(k)&&!text(v,k,128))throw invalidInput();
        var ids=new HashSet<String>();
        for(var s:v.path("sources")) {
            if(!text(s,"id",200) || !ids.add(s.path("id").asText()) || !text(s,"text",6000)
                || !Set.of("본문","상대 댓글").contains(s.path("kind").asText())
                || s.path("summary").asText().length()>350 || s.path("perspective").asText().length()>500) throw invalidInput();
        }
        for(var p:v.path("previous")) if(!p.isTextual() || p.asText().length()>4000) throw invalidInput();
        if(v.toString().length()>36000) throw invalidInput();
    }
    /** A counterfactual impression must not be corrected as a literal assertion.
     * Withhold that suggestion; this is not certification of the draft's truth. */
    static boolean literalMisreading(JsonNode answer,JsonNode input) {
        if(!answer.path("needed").asBoolean())return false;
        String draft=input.path("draft").asText(),quote=answer.path("draftQuote").asText();
        if(quote.isBlank())return false;
        var rhetorical=java.util.regex.Pattern.compile("(?:누가|남이|다른 사람이)\\s*보면[^.!?\\n]{1,250}줄\\s*알겠[^.!?\\n]*[.!?]?").matcher(draft);
        while(rhetorical.find())if(rhetorical.group().contains(quote.strip()))return true;
        return false;
    }

    // Conservative presentation rule: a question alone cannot support a certainty accusation.
    // Explicit assertions inside a question still remain reviewable.
    static boolean questionMistakenForAssertion(JsonNode answer,JsonNode input) {
        if(!answer.path("needed").asBoolean()||!answer.path("issue").asText().equals("확실성 과장"))return false;
        String quote=answer.path("draftQuote").asText().strip();
        if(!input.path("draft").asText().contains(quote)||!quote.endsWith("?"))return false;
        if(quote.matches("(?s).*(?:확정|결정|이미|완료|시행했|실행했|사실이|분명|반드시|무조건|틀림없).*"))return false;
        return quote.indexOf('.')<0&&quote.indexOf('!')<0&&quote.indexOf('\n')<0;
    }

    // Only whitespace may be repaired; the returned quotation remains an exact source span.
    static void repairWhitespace(JsonNode answer,JsonNode input) {
        if(!(answer instanceof com.fasterxml.jackson.databind.node.ObjectNode out))return;
        for(String field:List.of("draftQuote","quote")) {
            String source=input.path("draft").asText();
            if(field.equals("quote")) {
                source="";
                for(var s:input.path("sources"))if(s.path("id").asText().equals(answer.path("sourceId").asText()))source=s.path("text").asText();
            }
            String quote=answer.path(field).asText().strip();
            if(quote.isBlank()||source.contains(quote))continue;
            String pattern=Arrays.stream(quote.split("\\s+")).map(java.util.regex.Pattern::quote).collect(java.util.stream.Collectors.joining("\\s+"));
            var match=java.util.regex.Pattern.compile(pattern).matcher(source);
            if(match.find())out.put(field,match.group());
        }
    }
    static boolean explicitEdit(JsonNode input) {
        return input.path("style").asInt()>0||!input.path("userRequest").asText().isBlank();
    }
    static void preserveUnchangedDraft(JsonNode answer,JsonNode input) {
        if(!answer.path("needed").asBoolean()||(explicitEdit(input)&&answer.path("issue").asText().equals("표현 다듬기")))return;
        String draft=input.path("draft").asText(),quote=answer.path("draftQuote").asText();
        if(quote.isBlank()||!draft.contains(quote)||draft.indexOf(quote)!=draft.lastIndexOf(quote))throw invalidResult("draft_span");
        if(!answer.path("replacement").isTextual()||answer.path("replacement").asText().length()>4000)throw invalidResult("replacement_span");
        int start=draft.indexOf(quote);
        String replacement=answer.path("replacement").asText(),suffix=draft.substring(start+quote.length());
        // A span may exclude the original sentence-ending period. Keep that original period,
        // without doubling a new one from the model. Deliberate ellipses and other punctuation stay unchanged.
        if(replacement.endsWith(".")&&!replacement.endsWith("..")&&suffix.startsWith(".")&&!suffix.startsWith("..")) {
            replacement=replacement.substring(0,replacement.length()-1);
            ((com.fasterxml.jackson.databind.node.ObjectNode)answer).put("replacement",replacement);
        }
        ((com.fasterxml.jackson.databind.node.ObjectNode)answer).put("text",draft.substring(0,start)+replacement+suffix);
    }
    static void validateResult(JsonNode a,JsonNode input) {
        if(a==null || !a.isObject() || !a.path("needed").isBoolean()) throw invalidResult("shape");
        if(!a.path("needed").asBoolean()) {
            if(!text(a,"reason",240)&&a instanceof com.fasterxml.jackson.databind.node.ObjectNode object) {
                object.put("reason","이번 응답에는 수정 제안이 없어요. 구체적인 이유는 전달되지 않았어요.");
                object.put("basis","no_reason_returned");
            }
            return;
        }
        JsonNode source=null;
        for(var s:input.path("sources")) if(s.path("id").asText().equals(a.path("sourceId").asText())) source=s;
        boolean wording=a.path("issue").asText().equals("표현 다듬기")&&explicitEdit(input);
        if(source==null&&!wording)throw invalidResult("source_id");
        if(a.path("issue").asText().equals("표현 다듬기")&&!explicitEdit(input))throw invalidResult("unsolicited_rewrite");
        if(!ISSUES.contains(a.path("issue").asText()))throw invalidResult("issue");
        if(!wording&&(!text(a,"quote",400)||!source.path("text").asText().contains(a.path("quote").asText())))throw invalidResult("source_quote");
        if(!wording&&(!text(a,"draftQuote",400)||!input.path("draft").asText().contains(a.path("draftQuote").asText())))throw invalidResult("draft_quote");
        if(!text(a,"reason",240))throw invalidResult("reason_length");
        if(!text(a,"text",4000)||a.path("text").asText().equals(input.path("draft").asText()))throw invalidResult("replacement");
    }
    private static ApiFailure invalidResult(String field) {
        LOG.warn("ReplyGuard validation field={}",field);
        return invalidResult();
    }
    private static boolean text(JsonNode v,String key,int max) { return v.path(key).isTextual() && !v.path(key).asText().isBlank() && v.path(key).asText().length()<=max; }
    private static ApiFailure invalidInput() { return new ApiFailure(400,"reply_guard_invalid_input","분석된 원문과 답글 입력을 확인해 주세요."); }
    private static ApiFailure invalidResult() { return new ApiFailure(502,"reply_guard_ungrounded","답글 제안의 원문 인용을 확인하지 못했습니다."); }
}
