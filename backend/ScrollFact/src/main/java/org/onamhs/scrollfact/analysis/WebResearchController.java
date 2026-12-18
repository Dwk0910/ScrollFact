package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.http.*;

/** Explicit second-stage research. Original results are immutable and never silently upgraded. */
@RestController
@RequestMapping("/v1/analyses")
public class WebResearchController {
    private final AnalysisService analyses;
    private final ActiveReader reader;
    private final ObjectMapper mapper;
    private final ExecutorService workers=Executors.newFixedThreadPool(2);
    private final ScheduledExecutorService deadlines=Executors.newSingleThreadScheduledExecutor();
    private final Semaphore capacity=new Semaphore(2);
    public WebResearchController(AnalysisService analyses,ActiveReader reader,ObjectMapper mapper){this.analyses=analyses;this.reader=reader;this.mapper=mapper;}
    public record Request(String sourceId,String quote){}
    static String claim(JsonNode original,Request request){
        if(!original.path("kind").asText().equals("original")||request==null||request.sourceId()==null||request.quote()==null||request.quote().isBlank()||request.quote().length()>8000)
            throw new ApiFailure(422,"research_invalid_claim","검증할 원문 구절을 선택해 주세요.");
        boolean linked=false;
        for(var passage:original.path("passages"))if(passage.path("id").asText().equals(request.sourceId())&&passage.path("text").asText().contains(request.quote()))linked=true;
        for(var block:original.path("sourceBlocks"))if(linked&&block.path("id").asText().equals(request.sourceId()))for(var check:block.path("checks"))
            if(check.path("quote").asText().equals(request.quote())&&check.path("status").asText().equals("needs_verification"))return request.quote();
        // Dashboard quotes are validated context-card excerpts, not necessarily whole check quotes.
        if(linked)for(var card:original.path("contextGuard").path("cards")){
            var refs=new ArrayList<JsonNode>();refs.add(card.path("anchor"));card.path("related").forEach(refs::add);
            for(var ref:refs)if(ref.path("sourceId").asText().equals(request.sourceId())&&ref.path("quote").asText().equals(request.quote()))return request.quote();
        }
        throw new ApiFailure(422,"research_unlinked_claim","원문에 연결된 미확인 구절만 검증할 수 있어요.");
    }
    @PostMapping(value="/{id}/research",consumes="application/json",produces=MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> research(@PathVariable String id,@RequestBody Request request){
        var original=analyses.result(id);var quote=claim(original,request);
        var call=reader.snapshotResearch(); // Capture account/model before work starts.
        Path script=workerPath();
        if(!Files.isRegularFile(script))throw new ApiFailure(503,"research_worker_missing","검색 모듈을 찾지 못했어요. 서버의 SCROLLFACT_SEARCH_WORKER 경로를 확인해 주세요.");
        if(!capacity.tryAcquire())throw new ApiFailure(429,"research_busy","진행 중인 리서치가 있어요. 완료 후 다시 실행해 주세요.");
        var emitter=new SseEmitter(185_000L);
        var process=new AtomicReference<Process>();var running=new AtomicReference<Thread>();var cancelled=new AtomicBoolean();var finished=new AtomicBoolean();
        Runnable stop=()->{if(finished.get())return;cancelled.set(true);var p=process.get();if(p!=null)terminate(p);var thread=running.get();if(thread!=null)thread.interrupt();};
        emitter.onCompletion(()->{if(!finished.get())stop.run();});emitter.onTimeout(stop);emitter.onError(e->stop.run());
        workers.submit(()->{
            running.set(Thread.currentThread());
            String errorId=UUID.randomUUID().toString();
            Path temporary=null;
            var timeout=deadlines.schedule(()->{if(!finished.get()){try{send(emitter,"failure",Map.of("code","research_deadline","detail","리서치 시간이 초과됐어요. 검증을 완료하지 못한 부분은 미확인 상태를 유지해요.","errorId",errorId));}catch(Exception ignored){}stop.run();}},65,TimeUnit.SECONDS);
            try{
                if(cancelled.get())return;
                var pb=new ProcessBuilder(System.getenv().getOrDefault("SCROLLFACT_NODE","node"),script.toString());
                // Keys remain in Java's existing encrypted profile/caller, never argv/stdin/environment of worker.
                pb.environment().keySet().removeIf(k->k.matches("(?i).*(KEY|TOKEN|SECRET|PASSWORD).*"));
                temporary=Files.createTempDirectory("scrollfact-research-");
                pb.environment().put("TMPDIR",temporary.toString());pb.environment().put("TEMP",temporary.toString());pb.environment().put("TMP",temporary.toString());
                pb.redirectError(ProcessBuilder.Redirect.DISCARD);
                var p=pb.start();process.set(p);if(cancelled.get()){terminate(p);return;}
                try(var input=new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.UTF_8));var output=new BufferedWriter(new OutputStreamWriter(p.getOutputStream(),StandardCharsets.UTF_8))){
                    write(output,Map.of("claim",quote,"title",original.path("document").path("title").asText(),"url",original.path("document").path("url").asText(),"articleText",java.util.stream.StreamSupport.stream(original.path("passages").spliterator(),false).map(v->v.path("text").asText()).collect(java.util.stream.Collectors.joining("\n")),"timeoutMs",60000));
                    String line;boolean received=false;
                    while((line=input.readLine())!=null){
                        if(Thread.currentThread().isInterrupted()||cancelled.get())throw new InterruptedException();
                        if(line.length()>2_000_000)throw new ApiFailure(502,"research_protocol_limit","검색 모듈의 응답 크기를 초과했어요.");
                        var event=mapper.readTree(line);
                        switch(event.path("type").asText()){
                            case "progress" -> send(emitter,"progress",Map.of("message",event.path("message").asText()));
                            case "model" -> {
                                try{write(output,Map.of("envelope",call.call(event.path("payload"),progress->{try{send(emitter,"progress",Map.of("message",progress.stage().equals("model_fallback")?"다른 AI로 같은 근거 검토를 이어가고 있어요.":"읽은 자료를 대조하고 있어요."));}catch(IOException e){throw new UncheckedIOException(e);}})));}
                                catch(ApiFailure failure){if(!Integer.valueOf(413).equals(failure.providerHttpStatus))throw failure;write(output,Map.of("error",Map.of("status",413,"code","research_request_too_large")));}
                            }
                            case "result" -> {var result=event.path("result").deepCopy();if(!result.isObject())throw new IOException("Invalid research result");((com.fasterxml.jackson.databind.node.ObjectNode)result).put("analysisId",id).put("sourceId",request.sourceId()).put("quote",quote);send(emitter,"result",result);received=true;}
                            case "error" -> throw new ApiFailure(502,event.path("code").asText(),"검색 또는 근거 검증을 완료하지 못했어요. 미확인 상태를 유지해요.");
                            default -> throw new IOException("Unknown research worker event");
                        }
                        if(received)break;
                    }
                    if(!received&&!cancelled.get())throw new IOException("Research worker closed without result");
                }
            }catch(Exception e){
                if(!cancelled.get()){
                    String code=e instanceof ApiFailure a?a.code:"research_failed";
                    String detail=e instanceof ApiFailure?e.getMessage():"검색 모듈 실행을 완료하지 못했어요. Node.js 22 이상과 Chrome/Edge 설치를 확인해 주세요.";
                    org.slf4j.LoggerFactory.getLogger(WebResearchController.class).warn("Research failure id={} analysis={} code={} type={}",errorId,id,code,e.getClass().getSimpleName());
                    try{send(emitter,"failure",Map.of("code",code,"detail",detail,"errorId",errorId));}catch(Exception ignored){}
                }
            }finally{finished.set(true);running.set(null);timeout.cancel(false);var p=process.get();if(p!=null)terminate(p);if(temporary!=null)clean(temporary);capacity.release();emitter.complete();}
        });
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Accel-Buffering","no").body(emitter);
    }
    private void write(BufferedWriter output,Object value)throws IOException{output.write(mapper.writeValueAsString(value));output.newLine();output.flush();}
    private static void send(SseEmitter emitter,String event,Object value)throws IOException{emitter.send(SseEmitter.event().name(event).data(value));}
    static Path workerPath(){String configured=System.getenv("SCROLLFACT_SEARCH_WORKER");if(configured!=null&&!configured.isBlank())return Path.of(configured).toAbsolutePath();for(String path:List.of("backend/search/worker.mjs","../search/worker.mjs","search/worker.mjs")){Path p=Path.of(path).toAbsolutePath().normalize();if(Files.isRegularFile(p))return p;}return Path.of("backend/search/worker.mjs").toAbsolutePath();}
    private static void clean(Path root){try(var paths=Files.walk(root)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(IOException ignored){}});}catch(IOException ignored){}}
    private static void terminate(Process process){var children=process.descendants().toList();children.forEach(ProcessHandle::destroy);process.destroy();children.forEach(p->{if(p.isAlive())p.destroyForcibly();});if(process.isAlive())process.destroyForcibly();}
    @jakarta.annotation.PreDestroy void close(){workers.shutdownNow();deadlines.shutdownNow();}
}
