package org.onamhs.scrollfact.analysis;

import java.util.*;
import java.util.concurrent.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

/** Each comment owns one assignment; parent comments are retained as context, never extra votes. */
final class OpinionBatches {
    record Batch(EvaluationInput input,Set<String> owned) {}
    @FunctionalInterface interface Reader {PerspectiveCompletion read(EvaluationInput input)throws Exception;}
    private static final ExecutorService WORKERS=new ThreadPoolExecutor(3,3,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(32),r->{var t=new Thread(r,"opinion-batch");t.setDaemon(true);return t;});
    static List<Batch> split(EvaluationInput input) {
        var comments=input.passages().stream().filter(p->p.id().startsWith("comment-")).toList();
        var known=new HashSet<>(comments.stream().map(Passage::id).toList());
        var parents=input.context()==null?Map.<String,String>of():input.context().commentParents();
        var batches=new ArrayList<Batch>();
        for(int offset=0;offset<comments.size();){
            int end=offset,bytes=0;
            while(end<comments.size()&&end-offset<24){
                int next=comments.get(end).text().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                if(end>offset&&bytes+next>5000)break;
                bytes+=next;end++;
            }
            var owned=new LinkedHashSet<>(comments.subList(offset,end).stream().map(Passage::id).toList());offset=end;
            var included=new HashSet<>(owned);var queue=new ArrayDeque<>(owned);
            while(!queue.isEmpty()){String parent=parents.get(queue.removeFirst());if(parent!=null&&known.contains(parent)&&included.add(parent))queue.addLast(parent);}
            var passages=input.passages().stream().filter(p->!p.id().startsWith("comment-")||included.contains(p.id())).toList();
            var ids=new HashSet<>(passages.stream().map(Passage::id).toList());
            batches.add(new Batch(new EvaluationInput(input.document(),passages,List.of(),List.of(),input.progress(),input.context()==null?null:input.context().forSourceIds(ids),null,null),Set.copyOf(owned)));
        }
        return batches;
    }
    private record Finished(int index,PerspectiveCompletion result) {}
    static PerspectiveCompletion analyze(EvaluationInput input,Reader reader)throws Exception {return analyze(input,reader,24_000);}
    static PerspectiveCompletion analyze(EvaluationInput input,Reader reader,long budgetMillis)throws Exception {
        var batches=split(input);
        if(batches.size()<=1)return reader.read(input);
        var service=new ExecutorCompletionService<Finished>(WORKERS);
        var tasks=new ArrayList<Future<Finished>>();var logging=org.slf4j.MDC.getCopyOfContextMap();
        var completed=new TreeMap<Integer,PerspectiveCompletion>();
        long deadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(budgetMillis);
        try{
            for(int index=0;index<batches.size();index++){
                int ownedIndex=index;var batch=batches.get(index);
                tasks.add(service.submit(()->{
                    if(logging!=null)org.slf4j.MDC.setContextMap(logging);
                    try{
                        var result=reader.read(batch.input());
                        ReaderContract.validatePerspectives(result.perspectives(),batch.input(),new HashSet<>(batch.input().passages().stream().filter(p->p.id().startsWith("comment-")).map(Passage::id).toList()));
                        return new Finished(ownedIndex,result);
                    }finally{org.slf4j.MDC.clear();}
                }));
            }
            for(int done=0;done<tasks.size();done++){
                long remaining=deadline-System.nanoTime();if(remaining<=0)break;
                var task=service.poll(remaining,TimeUnit.NANOSECONDS);if(task==null)break;
                try{var value=task.get();completed.put(value.index(),value.result());}
                catch(ExecutionException failure){
                    if(failure.getCause() instanceof Error error)throw error;
                    if(failure.getCause() instanceof InterruptedException)throw new InterruptedException();
                    org.slf4j.LoggerFactory.getLogger(OpinionBatches.class).warn("Opinion batch retained completed={} total={} failure={}",completed.size(),batches.size(),failure.getCause() instanceof ApiFailure api?api.code:"batch_failed");
                }
                if(input.updates()!=null)input.updates().opinionsReady(merge(input,batches,completed));
            }
            return merge(input,batches,completed);
        }finally{tasks.forEach(task->task.cancel(true));}
    }
    private static PerspectiveCompletion merge(EvaluationInput input,List<Batch> batches,Map<Integer,PerspectiveCompletion> completed){
        var interpretations=new ArrayList<CommentInterpretation>();var groups=new LinkedHashMap<String,List<Entry>>();var models=new LinkedHashSet<String>();long in=0,out=0;
        for(var item:completed.entrySet()){
            var result=item.getValue();var owned=batches.get(item.getKey()).owned();
            models.add(result.model());in+=result.inputTokens();out+=result.outputTokens();
            interpretations.addAll((result.commentInterpretations().isEmpty()?ReaderModels.compactInterpretations(result.perspectives()):result.commentInterpretations()).stream().filter(c->owned.contains(c.blockId())).toList());
            for(var group:result.perspectives()){
                var entries=group.entries().stream().filter(e->owned.contains(e.blockId())).toList();
                if(!entries.isEmpty())groups.computeIfAbsent(group.label().strip().replaceAll("\\s+"," "),k->new ArrayList<>()).addAll(entries);
            }
        }
        var perspectives=groups.entrySet().stream().map(e->new Perspective(e.getKey(),List.copyOf(e.getValue()))).toList();
        var assigned=new HashSet<>(perspectives.stream().flatMap(p->p.entries().stream()).map(Entry::blockId).toList());
        var covered=input.passages().stream().filter(p->!p.id().startsWith("comment-")||assigned.contains(p.id())).toList();
        ReaderContract.validatePerspectives(perspectives,new EvaluationInput(input.document(),covered,List.of()),assigned);
        return new PerspectiveCompletion(perspectives,models.isEmpty()?"unavailable":String.join(" + ",models),in,out,List.copyOf(interpretations));
    }
}
