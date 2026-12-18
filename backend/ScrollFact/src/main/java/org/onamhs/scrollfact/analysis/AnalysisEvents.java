package org.onamhs.scrollfact.analysis;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Read-only SSE subscription. Disconnecting never cancels or recreates the analysis. */
@Component
final class AnalysisEvents {
    private final AnalysisService analyses;
    private final ScheduledExecutorService scheduler=Executors.newScheduledThreadPool(2);
    private final Semaphore capacity=new Semaphore(32);
    AnalysisEvents(AnalysisService analyses){this.analyses=analyses;}
    SseEmitter open(String id){
        analyses.get(id); // Return an ordinary 404 before committing an event stream.
        if(!capacity.tryAcquire())throw new ApiFailure(429,"stream_capacity","실시간 연결이 많아 일반 조회로 진행합니다.");
        var emitter=new SseEmitter(600_000L);
        var closed=new AtomicBoolean();
        var task=new AtomicReference<ScheduledFuture<?>>();
        Runnable close=()->{if(closed.compareAndSet(false,true)){capacity.release();var future=task.get();if(future!=null)future.cancel(false);}};
        emitter.onCompletion(close);emitter.onTimeout(close);emitter.onError(error->close.run());
        var last=new AtomicReference<AnalysisService.StreamFrame>();
        var ticks=new AtomicInteger();
        var future=scheduler.scheduleWithFixedDelay(()->{
            if(closed.get())return;
            try{
                var frame=analyses.frame(id);
                if(!frame.equals(last.get())){
                    var previous=last.get();
                    // Re-send the body only on the first connection frame or when it changes.
                    var wire=previous!=null && java.util.Objects.equals(previous.preview(),frame.preview())
                        ? new AnalysisService.StreamFrame(frame.job(),null,frame.draft(),frame.contextDraft()) : frame;
                    emitter.send(SseEmitter.event().name("analysis").data(wire));last.set(frame);
                }else if(ticks.incrementAndGet()%150==0)emitter.send(SseEmitter.event().comment("keepalive"));
                if("completed".equals(frame.job().status())||"failed".equals(frame.job().status())){close.run();emitter.complete();}
            }catch(Exception error){close.run();emitter.completeWithError(error);}
        },0,100,TimeUnit.MILLISECONDS);
        task.set(future);if(closed.get())future.cancel(false);
        return emitter;
    }
    @PreDestroy void shutdown(){scheduler.shutdownNow();}
}
