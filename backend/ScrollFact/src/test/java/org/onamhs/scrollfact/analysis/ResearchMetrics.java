package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Research ledger projections. Structural success is never a semantic quality score. */
final class ResearchMetrics {
    static Map<String,Object> report(JsonNode ledger) {
        var report=new LinkedHashMap<String,Object>(totals(ledger));
        var groups=new TreeMap<String,com.fasterxml.jackson.databind.node.ArrayNode>();
        for(var task:ledger) {
            String contract=task.path("contract").asText("");
            if(contract.isBlank())contract="unknown";
            groups.computeIfAbsent(contract,k->com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.arrayNode()).add(task);
        }
        var rows=new ArrayList<Map<String,Object>>();
        for(var group:groups.entrySet()) {
            @SuppressWarnings("unchecked") var models=(List<Map<String,Object>>)totals(group.getValue()).get("models");
            for(var model:models) {
                var row=new LinkedHashMap<String,Object>();row.put("contract",group.getKey());row.putAll(model);rows.add(row);
            }
        }
        report.put("modelContracts",rows);
        var configurations=new LinkedHashMap<List<String>,com.fasterxml.jackson.databind.node.ArrayNode>();
        for(var task:ledger) {
            var key=List.of(textOr(task,"contract","unknown"),textOr(task,"thinkingLevel","unknown"),
                textOr(task,"thinkingLevelProvenance","legacy_unverified"),textOr(task,"thinkingObservationScope","unknown"),
                task.path("thinkingConfiguration").isObject()?task.path("thinkingConfiguration").toString():"unknown");
            configurations.computeIfAbsent(key,k->com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.arrayNode()).add(task);
        }
        var configurationRows=new ArrayList<Map<String,Object>>();
        for(var group:configurations.entrySet()) {
            @SuppressWarnings("unchecked") var models=(List<Map<String,Object>>)totals(group.getValue()).get("models");
            for(var model:models) {
                var row=new LinkedHashMap<String,Object>();var key=group.getKey();
                row.put("contract",key.get(0));row.put("thinkingLevel",key.get(1));
                row.put("thinkingLevelProvenance",key.get(2));row.put("thinkingObservationScope",key.get(3));
                row.put("thinkingConfiguration",key.get(4));
                row.putAll(model);configurationRows.add(row);
            }
        }
        report.put("modelThinkingConfigurations",configurationRows);
        report.put("schemaVersion","1.2");
        return report;
    }
    private static Map<String,Object> totals(JsonNode ledger) {
        var tasks=new ArrayList<Map<String,Object>>();var attempts=new ArrayList<Map<String,Object>>();
        var models=new TreeMap<String,Stats>();
        for(var task:ledger) {
            String model=task.path("model").asText("unknown"),status=task.path("status").asText("pending");
            var stats=models.computeIfAbsent(model,k->new Stats());stats.tasks++;
            boolean validated=status.equals("validated")||status.endsWith("_validated")
                ||Set.of("review_completed_not_quality_pass","inventory_collected_not_quality_pass").contains(status);
            // Completed partial/timeout tasks must remain in latency and outcome denominators.
            // Excluding them would make the slowest unsuccessful service calls disappear.
            boolean terminal=number(task,"finishedAt")!=null||status.equals("failed")||validated
                ||Set.of("review_partial","inventory_partial").contains(status);
            if(terminal)stats.completed++;if(validated)stats.validated++;
            Long calls=number(task,"httpCalls");if(calls!=null)stats.declaredCalls+=calls;
            if(calls!=null&&calls>1)stats.multiCallTasks++;
            if(terminal&&number(task,"elapsedMs")!=null)stats.taskTimes.add(number(task,"elapsedMs"));
            var row=new LinkedHashMap<String,Object>();
            for(String key:List.of("label","model","resolvedModel","contract","caseSha256","promptSha256","requestSha256","requestOrderingVersion","transportMode","generationScope","replayDraftSha256","thinkingLevel","requestedThinkingLevel","thinkingLevelProvenance","thinkingObservationScope","schemaMode","status","reviewStatus","code","reason","location","errorType","providerStatus"))
                row.put(key,task.path(key).isTextual()?task.path(key).asText():null);
            for(String key:List.of("startedAt","finishedAt","elapsedMs","httpCalls","attemptMs","budgetMs","sourceCount","sourceCharacters","providerHttp","maximumHttpCalls","selectedAnchorCount","graphAnchorCount","graphProposalCount","reviewedAnchorCount","pendingGraphProposalCount","renderableCardCount",
                "streamFirstContentAt","streamFirstContentMs","streamFirstContentFromCallMs","streamTransportCompletedAt","streamTransportElapsedMs","streamCompletedAt","streamElapsedMs","streamAttemptCount","streamValidSnapshotCount","streamResetCount","streamLastSnapshotCharacters","streamPartialTextAttempt"))row.put(key,number(task,key));
            row.put("streamResponse",task.path("streamResponse").isBoolean()?task.path("streamResponse").asBoolean():null);
            row.put("thinkingObservationComplete",task.path("thinkingObservationComplete").isBoolean()?task.path("thinkingObservationComplete").asBoolean():null);
            row.put("thinkingRequestCount",task.path("thinkingRequests").isArray()?task.path("thinkingRequests").size():null);
            row.put("thinkingConfiguration",task.path("thinkingConfiguration").isObject()?task.path("thinkingConfiguration").toString():null);
            row.put("semanticQuality","not_scored");tasks.add(row);
            int recorded=0;
            for(var attempt:task.path("attempts")) {
                recorded++;String actual=attempt.path("model").asText(model);
                // Calls belong to the attempted model; task-level results remain requested-model totals.
                var ms=models.computeIfAbsent(actual,k->new Stats());ms.recordedCalls++;
                Long http=number(attempt,"http");if(http!=null&&http>=200&&http<300)ms.http2xx++;
                if(http!=null&&http==503)ms.http503++;
                var ar=new LinkedHashMap<String,Object>();ar.put("label",task.path("label").asText());ar.put("requestedModel",model);ar.put("model",actual);
                for(String key:List.of("number","http","elapsedMs","inputTokens","outputTokens","thinkingTokens"))ar.put(key,number(attempt,key));
                ar.put("classification",attempt.path("classification").asText("unknown"));attempts.add(ar);
                Long elapsed=number(attempt,"elapsedMs");if(elapsed!=null)ms.callTimes.add(elapsed);
                String[] names={"inputTokens","outputTokens","thinkingTokens"};
                for(int i=0;i<names.length;i++){Long value=number(attempt,names[i]);if(value!=null){ms.tokenSums[i]+=value;ms.tokenKnown[i]++;}}
            }
            if(calls!=null)stats.missingAttemptRecords+=Math.max(0,calls-recorded);
            if(!task.has("attempts"))stats.tasksWithoutAttempts++;
        }
        var summary=new ArrayList<Map<String,Object>>();
        for(var entry:models.entrySet()) {
            var s=entry.getValue();var row=new LinkedHashMap<String,Object>();row.put("model",entry.getKey());
            row.put("tasks",s.tasks);row.put("completedTasks",s.completed);row.put("structurallyValidatedTasks",s.validated);
            row.put("structuralPassRate",ratio(s.validated,s.completed));row.put("declaredHttpCalls",s.declaredCalls);
            row.put("recordedAttempts",s.recordedCalls);row.put("missingAttemptRecords",s.missingAttemptRecords);
            row.put("tasksWithoutAttemptDetails",s.tasksWithoutAttempts);row.put("tasksWithMultipleCalls",s.multiCallTasks);
            row.put("http2xxAttempts",s.http2xx);row.put("http2xxRateObserved",ratio(s.http2xx,s.recordedCalls));row.put("http503Attempts",s.http503);
            row.put("taskLatencyP50Ms",percentile(s.taskTimes,.5));row.put("taskLatencyP95Ms",percentile(s.taskTimes,.95));row.put("taskLatencySamples",s.taskTimes.size());
            row.put("attemptLatencyP50Ms",percentile(s.callTimes,.5));row.put("attemptLatencyP95Ms",percentile(s.callTimes,.95));
            String[] names={"inputTokens","outputTokens","thinkingTokens"};
            for(int i=0;i<names.length;i++){row.put(names[i]+"KnownSum",s.tokenKnown[i]==0?null:s.tokenSums[i]);row.put(names[i]+"ReportedAttempts",s.tokenKnown[i]);row.put(names[i]+"UnknownAttempts",s.recordedCalls-s.tokenKnown[i]);}
            row.put("semanticQuality","not_scored");summary.add(row);
        }
        return Map.of("schemaVersion","1.0","models",summary,"tasks",tasks,"attempts",attempts,
            "notes",List.of("Research tasks differ in corpus, prompt, contract and date; model totals are descriptive, not a controlled ranking.",
                "Structural validation is not semantic correctness. Human quality scores require a separate fixed rubric and matched cases.",
                "Token sums include only per-attempt provider-reported usage; unknown is not zero. Task-level usage is not added to avoid double counting.",
                "outputTokens means candidate tokens; thinkingTokens is separate. No cost estimate or free-tier assertion is inferred.",
                "Multiple-call tasks may contain planned stages or repair as well as retries. Do not label this count retry rate.",
                "Latency percentiles use nearest rank. Missing historical attempt records are not imputed.",
                "Thinking configuration is observed request configuration, not provider-internal execution. Unobserved stages and legacy entries remain distinct; requestedThinkingLevel is only the research plan's choice. Request observations do not count HTTP retries.",
                "Stream first-content timing observes unvalidated answer-text snapshots, not first network byte or final UI publication. No-output timings remain null; transport completion and task completion are separate."));
    }
    static void write(Path root,JsonNode ledger,ObjectMapper mapper) throws Exception {
        var report=report(ledger);var dir=root.resolve("metrics");Files.createDirectories(dir);
        atomic(dir.resolve("research-metrics.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(report));
        for(String key:List.of("models","modelContracts","modelThinkingConfigurations","tasks","attempts")) {
            @SuppressWarnings("unchecked") var rows=(List<Map<String,Object>>)report.get(key);
            atomic(dir.resolve(key+".csv"),csv(rows));
        }
        var reviewPath=root.resolve("quality-reviews.json");
        var reviews=Files.exists(reviewPath)?mapper.readTree(Files.readString(reviewPath)):mapper.createArrayNode();
        var quality=ResearchQualityReviews.rows(root,ledger,reviews);
        atomic(dir.resolve("quality-reviews.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(quality));
        atomic(dir.resolve("quality-reviews.csv"),csv(quality));
    }
    private static void atomic(Path path,String value)throws Exception {
        var temp=Files.createTempFile(path.getParent(),"metrics-",".tmp");
        try {Files.writeString(temp,value,StandardCharsets.UTF_8);try{Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);}}
        finally{Files.deleteIfExists(temp);}
    }
    static String csv(List<Map<String,Object>> rows){
        if(rows.isEmpty())return "";var keys=rows.get(0).keySet();var out=new StringBuilder("\ufeff");out.append(String.join(",",keys)).append('\n');
        for(var row:rows){var values=new ArrayList<String>();for(var key:keys){Object value=row.get(key);String text=value==null?"":value.toString();if(value instanceof String&&text.matches("^[=+@\\-].*"))text="'"+text;values.add("\""+text.replace("\"","\"\"")+"\"");}out.append(String.join(",",values)).append('\n');}return out.toString();
    }
    private static Long number(JsonNode node,String key){var v=node.path(key);return v.isIntegralNumber()&&v.canConvertToLong()&&v.asLong()>=0?v.asLong():null;}
    private static String textOr(JsonNode node,String key,String fallback){var value=node.path(key);return value.isTextual()&&!value.asText().isBlank()?value.asText():fallback;}
    private static Double ratio(long n,long d){return d==0?null:(double)n/d;}
    private static Long percentile(List<Long> values,double p){if(values.isEmpty())return null;var sorted=new ArrayList<>(values);Collections.sort(sorted);return sorted.get((int)Math.ceil(p*sorted.size())-1);}
    private static class Stats {long tasks,completed,validated,declaredCalls,recordedCalls,http2xx,http503,missingAttemptRecords,tasksWithoutAttempts,multiCallTasks;long[] tokenSums=new long[3],tokenKnown=new long[3];List<Long> taskTimes=new ArrayList<>(),callTimes=new ArrayList<>();}
}
