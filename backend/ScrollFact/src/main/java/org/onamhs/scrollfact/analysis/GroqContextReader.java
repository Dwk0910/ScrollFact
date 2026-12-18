package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** One source-first inspection, independent of retelling. No generated narrative as evidence. */
final class GroqContextReader {
    record Completion(ContextGuard.Report report,String model,long inputTokens,long outputTokens,OriginalContentAnalysis.Issue issue) {
        Completion(ContextGuard.Report report,String model,long inputTokens,long outputTokens){this(report,model,inputTokens,outputTokens,null);}
    }
    @FunctionalInterface interface Reader {Completion analyze(EvaluationInput input)throws Exception;}
    static Completion analyze(String key,String model,URI endpoint,ObjectMapper mapper,GeminiCaller caller,EvaluationInput input)throws Exception {
        return analyze(key,model,endpoint,mapper,caller,input,System.getenv().getOrDefault("SCROLLFACT_CONTEXT_REASONING_EFFORT","low"));
    }
    static Completion analyze(String key,String model,URI endpoint,ObjectMapper mapper,GeminiCaller caller,EvaluationInput input,String effort)throws Exception {
        return analyze(key,model,endpoint,mapper,caller,input,effort,(stage,value)->{});
    }
    static Completion analyze(String key,String model,URI endpoint,ObjectMapper mapper,GeminiCaller caller,EvaluationInput input,String effort,java.util.function.BiConsumer<String,JsonNode> observer)throws Exception {
        var payload=ContextLinkContract.request(mapper,input,effort);
        var budget=caller.budget();
        try {
            var response=ContextGuardStreaming.call("context-review",caller,model,key,endpoint,mapper.writeValueAsBytes(payload),budget,input,observer);
            var candidate=response.path("candidates").path(0);
            if(!candidate.path("finishReason").asText().equals("STOP"))throw new ApiFailure(502,"context_incomplete","문맥 연결 검토가 끝나지 않았습니다.");
            var text=new StringBuilder();for(var part:candidate.path("content").path("parts"))if(!part.path("thought").asBoolean())text.append(part.path("text").asText(""));
            var answer=mapper.readTree(text.toString());observer.accept("context-answer",answer.deepCopy());
            var report=ContextLinkContract.read(answer,input);
            var issue=reviewIssue(report);
            if(issue!=null)org.slf4j.LoggerFactory.getLogger(GroqContextReader.class).warn(
                "Context review incomplete job={} model={} reviewed={} pending={} rejected={} cards={}",
                org.slf4j.MDC.get("analysisId"),model,report.coverage()==null?0:report.coverage().reviewedSourceIds().size(),
                report.coverage()==null?0:report.coverage().unreviewedSourceIds().size(),report.rejected(),report.cards().size());
            var usage=response.path("usageMetadata");return new Completion(report,model,usage.path("promptTokenCount").asLong(),usage.path("candidatesTokenCount").asLong(),issue);
        }catch(ApiFailure failure) {
            org.slf4j.LoggerFactory.getLogger(GroqContextReader.class).warn("Context inspection incomplete job={} provider=Groq model={} code={}",org.slf4j.MDC.get("analysisId"),model,failure.code);
            return new Completion(ContextGuard.reviewUnavailable(input),model,budget.attempts().stream().filter(a->a.inputTokens()!=null).mapToLong(GeminiCaller.Attempt::inputTokens).sum(),budget.attempts().stream().filter(a->a.outputTokens()!=null).mapToLong(GeminiCaller.Attempt::outputTokens).sum(),OriginalContentAnalysis.Issue.from("context",failure));
        }
    }
    static OriginalContentAnalysis.Issue reviewIssue(ContextGuard.Report report) {
        if("completed".equals(report.status()))return null;
        int pending=report.coverage()==null?0:report.coverage().unreviewedSourceIds().size();
        return new OriginalContentAnalysis.Issue("context","context_review_incomplete",
            pending>0?"아직 살펴보지 못한 원문이 "+pending+"곳 있어요. 확인된 연결부터 보여드려요.":"일부 연결의 원문 인용을 확인하지 못했어요. 확인된 연결부터 보여드려요.",null);
    }

}
