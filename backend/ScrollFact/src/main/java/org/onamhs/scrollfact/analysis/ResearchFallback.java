package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import java.util.concurrent.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Hedge slow turns without discarding evidence or excluding the only usable provider. */
final class ResearchFallback {
    private static final ExecutorService WORKERS=new ThreadPoolExecutor(6,6,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(12),r->{var t=new Thread(r,"research-fallback");t.setDaemon(true);return t;});
    private record Answer(int candidate,JsonNode value) {}
    static ActiveReader.ResearchCall session(List<ActiveReader.ResearchCall> calls,long attemptMillis){
        if(calls.isEmpty()||attemptMillis<=0)throw new IllegalArgumentException();
        var preferred=new java.util.concurrent.atomic.AtomicInteger();
        var cooldown=new java.util.concurrent.atomic.AtomicLongArray(calls.size());
        return (payload,progress)->{
            var order=new ArrayList<Integer>();int first=preferred.get();long now=System.nanoTime();
            // Cooldown changes priority, never eligibility. Another provider can fail on the next tool turn.
            for(boolean cooling:List.of(false,true))for(int n=0;n<calls.size();n++){
                int index=(first+n)%calls.size();if((cooldown.get(index)>now)==cooling)order.add(index);
            }
            var completed=new ExecutorCompletionService<Answer>(WORKERS);
            var pending=new HashMap<Future<Answer>,Integer>();
            var active=new java.util.concurrent.atomic.AtomicBoolean(true);
            long deadline=now+TimeUnit.MILLISECONDS.toNanos(attemptMillis);
            long hedge=TimeUnit.MILLISECONDS.toNanos(Math.min(1500,Math.max(1,attemptMillis/2)));
            long launchAt=now;int next=0;Exception last=null;
            try{
                while(next<order.size()||!pending.isEmpty()){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                    now=System.nanoTime();if(now>=deadline)break;
                    if(next<order.size()&&(pending.isEmpty()||now>=launchAt)){
                        final int candidate=order.get(next++);
                        if(next>1)progress.accept(new AiProgress("model_fallback",next,calls.size(),0));
                        try{
                            var future=completed.submit(()->new Answer(candidate,calls.get(candidate).call(payload.deepCopy(),p->{
                                if(!active.get())return;
                                if("rate_wait".equals(p.stage())||"retry_wait".equals(p.stage()))throw new ApiFailure(429,"research_provider_wait","Provider is waiting");
                                progress.accept(p);
                            })));
                            pending.put(future,candidate);
                        }catch(RejectedExecutionException e){last=e;}
                        launchAt=System.nanoTime()+hedge;
                    }
                    if(pending.isEmpty())continue;
                    long wait=deadline-System.nanoTime();
                    if(next<order.size())wait=Math.min(wait,launchAt-System.nanoTime());
                    var done=completed.poll(Math.max(0,wait),TimeUnit.NANOSECONDS);
                    if(done==null)continue;
                    int candidate=pending.remove(done);
                    try{
                        var answer=done.get();preferred.set(answer.candidate());cooldown.set(answer.candidate(),0);return answer.value();
                    }catch(ExecutionException e){
                        if(e.getCause() instanceof Error error)throw error;
                        last=e.getCause() instanceof Exception x?x:e;
                        cooldown.set(candidate,System.nanoTime()+TimeUnit.SECONDS.toNanos(30));
                        launchAt=0; // Known failure: launch the next candidate immediately, not after the hedge delay.
                    }
                }
                if(last instanceof ApiFailure failure&&!failure.code.equals("research_provider_wait"))throw failure;
                throw new ApiFailure(503,"research_providers_unavailable","현재 연결된 AI 모두 응답하지 않아 검증을 완료하지 못했어요.");
            }finally{active.set(false);pending.keySet().forEach(f->f.cancel(true));}
        };
    }
}
