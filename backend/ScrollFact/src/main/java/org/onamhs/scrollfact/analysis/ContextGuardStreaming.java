package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.util.concurrent.CancellationException;
import java.util.function.BiConsumer;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Uses the existing bounded SSE caller, retry policy and full lesson verification.
 * Provisional prose is a separate UI channel; validation remains after complete STOP. */
final class ContextGuardStreaming {
    static JsonNode call(String stage,GeminiCaller caller,String model,String key,URI endpoint,byte[] payload,
                         GeminiCaller.Budget budget,EvaluationInput input,BiConsumer<String,JsonNode> observer)throws Exception {
        if(input.updates()==null)return caller.callWithLessons(model,key,endpoint,payload,budget,input.progress());
        long started=System.nanoTime();boolean[] first={true};String[] displayed={null};
        var mapper=new ObjectMapper();
        try {
            return caller.callWithLessons(model,key,endpoint,payload,budget,input.progress(),raw->{
                if(raw.isEmpty()){displayed[0]=null;first[0]=true;}
                if(!raw.isEmpty()&&first[0]) {
                    first[0]=false;
                    observer.accept(stage+"-stream-first-answer",mapper.createObjectNode()
                        .put("elapsedMs",(System.nanoTime()-started)/1_000_000).put("characters",raw.length()));
                }
                String text=ContextDraftText.extract(raw);
                if(!text.equals(displayed[0])){displayed[0]=text;input.updates().contextDraft(stage,text);}
            });
        } catch(Exception failure) {
            // Successful prose remains provisional until the checked report replaces it.
            // A failed transport must clear its unfinished output.
            try{input.updates().contextDraft(null,"");}catch(CancellationException ignored){}
            throw failure;
        }
    }
}
