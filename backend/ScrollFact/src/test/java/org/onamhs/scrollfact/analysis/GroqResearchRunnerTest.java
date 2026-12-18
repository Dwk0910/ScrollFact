package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Explicit, opt-in replay of matched narrative-edit and fidelity requests. No server/account changes. */
@EnabledIfEnvironmentVariable(named="SCROLLFACT_GROQ_PLAN",matches=".+")
class GroqResearchRunnerTest {
    final ObjectMapper mapper=new ObjectMapper().enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    @Test void runExplicitFreeTierPlan()throws Exception{
        Path path=Path.of(System.getenv("SCROLLFACT_GROQ_PLAN")).toAbsolutePath();Path root=path.getParent();
        var plan=mapper.readTree(Files.readAllBytes(path));
        if(!plan.path("freeTierConfirmed").asBoolean())throw new IllegalArgumentException("Groq free tier confirmation required");
        String key=System.getenv("GROQ_API_KEY");if(key==null||key.isBlank())throw new IllegalArgumentException("GROQ_API_KEY is not set");
        int maximum=plan.path("maximumHttpCalls").asInt();
        if(maximum<1||maximum>30)throw new IllegalArgumentException("Batch budget must be 1..30");
        var allowed=new HashSet<String>();plan.path("allowedModels").forEach(x->allowed.add(x.asText()));
        Path ledgerPath=root.resolve("groq-ledger.json");
        ArrayNode ledger=Files.exists(ledgerPath)?(ArrayNode)mapper.readTree(Files.readAllBytes(ledgerPath)):mapper.createArrayNode();
        var caller=new GroqResearchCaller(mapper);int used=0;
        for(var task:plan.path("tasks")) {
            String label=task.path("label").asText(),model=task.path("model").asText();
            if(!label.matches("[A-Za-z0-9._-]{1,80}")||!allowed.contains(model))throw new IllegalArgumentException("Unapproved task/model");
            if(ledger.findValuesAsText("label").contains(label))continue;
            if(used>=maximum)break;
            var hold=GroqResearchCooldown.pending(ledger,model,System.currentTimeMillis());
            if(hold!=null) {
                // Do not consume this label or fabricate an HTTP attempt; the plan can be resumed later.
                save(root.resolve(path.getFileName()+".cooldown.json"),mapper.createObjectNode()
                    .put("status","deferred_rate_limit").put("label",label).put("model",model)
                    .put("previousLabel",hold.previousLabel()).put("retryAtMs",hold.retryAtMs())
                    .put("checkedAtMs",System.currentTimeMillis()).put("httpCalls",0));
                break;
            }
            Files.deleteIfExists(root.resolve(path.getFileName()+".cooldown.json"));
            int limit=Math.min(4,maximum-used);
            var input=mapper.readTree(Files.readAllBytes(local(root,task.path("case").asText())));
            var captured=mapper.readTree(Files.readAllBytes(local(root,task.path("request").asText())));
            List<Passage> passages=ResearchPassages.read(input,mapper);
            String contract=task.path("contract").asText();
            GroqResearchReplay.validateCaptured(contract,input,captured,passages,mapper);
            String effort=task.path("reasoningEffort").asText("provider_default");
            var request=GroqResearchContract.request(captured,model,effort,mapper);
            if(task.has("reasoningFormat")) {
                if(!task.path("reasoningFormat").asText().equals("hidden"))throw new IllegalArgumentException("Unsupported reasoning format");
                request=GroqResearchContract.hiddenReasoning(request);
            }
            String verifiedPromptSha256=GroqResearchContract.verifyRequiredLessons(request,mapper);
            var record=mapper.createObjectNode().put("label",label).put("provider","groq").put("model",model)
                .put("contract",contract).put("reasoningEffort",effort).put("semanticQuality","not_scored")
                .put("caseSha256",hash(mapper.writeValueAsBytes(input))).put("capturedRequestSha256",hash(mapper.writeValueAsBytes(captured)))
                .put("requestSha256",hash(mapper.writeValueAsBytes(request))).put("startedAt",System.currentTimeMillis()).put("status","running");
            record.put("verifiedPromptSha256",verifiedPromptSha256).put("requiredLessons","complete");
            record.put("reasoningFormat",task.path("reasoningFormat").asText("provider_default"));
            var attempts=record.putArray("attempts");ledger.add(record);
            save(root.resolve(label+"-groq-request.json"),request);save(ledgerPath,ledger);
            try {
                var response=caller.call(key,request,limit,90000,210000,attempt->{
                    attempts.add(attempt);
                    try{save(ledgerPath,ledger);}catch(Exception failure){throw new IllegalStateException("Attempt checkpoint failed");}
                });
                record.put("resolvedModel",response.path("model").asText());
                // Never save a raw provider response containing reasoning or error-message text.
                var finalText=GroqResearchContract.finalContent(response);
                save(root.resolve(label+"-groq-final-content.json"),mapper.createObjectNode().put("content",finalText));
                record.put("finalContentSha256",hash(finalText.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                var output=GroqResearchContract.output(response,mapper);save(root.resolve(label+"-groq-output.json"),output);
                var result=GroqResearchReplay.validateOutput(contract,output,input,passages,mapper);
                String suffix=switch(contract) {
                    case "context-review-replay", "context-repair-replay", "context-repair-references", "context-quote-references", "context-list-references" -> "-groq-context-report.json";
                    case "comment-positions-replay" -> "-groq-comment-positions.json";
                    case "perspective-reading-replay" -> "-groq-comment-readings.json";
                    case "perspective-cluster-replay" -> "-groq-clusters.json";
                    case "source-only-frames" -> "-groq-frames.json";
                    case "narrative-edits", "narrative-edit-references", "narrative-span-references" -> "-groq-edited-draft.json";
                    case "narrative-initial", "narrative-speaker-paragraphs", "narrative-conditional-paraphrase", "narrative-worked-example", "narrative-state-preservation", "narrative-concise-retelling", "narrative-relation-preservation" -> "-groq-reading-units.json";
                    default -> "-groq-assessments.json";
                };
                save(root.resolve(label+suffix),result);
                record.put("status","structurally_validated");
                if(contract.startsWith("context-")) {
                    record.put("reviewStatus",result.path("status").asText());
                    record.put("unreviewedSources",(result.has("unreviewedSourceIds")?result:result.path("coverage")).path("unreviewedSourceIds").size());
                    if(result.has("proposedLinks"))record.put("proposedLinks",result.path("proposedLinks").size());
                    if(result.has("unlinkedCandidateIds"))record.put("unlinkedCandidates",result.path("unlinkedCandidateIds").size());
                }
            }catch(InterruptedException interrupted){record.put("status","interrupted");throw interrupted;
            }catch(Exception failure){
                record.put("status","failed").put("errorType",failure.getClass().getSimpleName());
                if(failure instanceof GroqResearchCaller.Failure f)record.put("reason",f.code);
                if(failure instanceof GroqResearchContract.Failure f)record.put("reason",f.code);
                if(failure instanceof ApiFailure f)record.put("reason",f.code);
                if(failure instanceof ReaderValidationFailure f)record.put("reason",f.reason).put("location",f.location);
                if(failure instanceof com.fasterxml.jackson.core.JsonProcessingException f && f.getLocation()!=null)
                    record.put("parseLine",f.getLocation().getLineNr()).put("parseColumn",f.getLocation().getColumnNr());
                // Other exception messages are deliberately not exported; they may include response text.
            }finally{
                used+=attempts.size();record.put("httpCalls",attempts.size()).put("finishedAt",System.currentTimeMillis());
                record.put("elapsedMs",record.path("finishedAt").asLong()-record.path("startedAt").asLong());
                save(ledgerPath,ledger);export(root,ledger);
            }
            // Stop this batch on auth/payment/quota/model errors; never switch keys or models silently.
            if(attempts.size()>0&&Set.of(400,401,402,403,404,429).contains(attempts.get(attempts.size()-1).path("http").asInt()))break;
        }
    }
    static Path local(Path root,String name){
        var path=root.resolve(name).normalize();if(name.isBlank()||!path.startsWith(root))throw new IllegalArgumentException("Research file outside plan directory");return path;
    }
    static String hash(byte[] bytes)throws Exception{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));}
    void save(Path path,JsonNode value)throws Exception{
        var temp=Files.createTempFile(path.getParent(),"groq-checkpoint-",".tmp");
        try{Files.write(temp,mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(value));
            try{Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temp);}
    }
    void export(Path root,ArrayNode ledger)throws Exception{
        var rows=new ArrayList<Map<String,Object>>();
        for(var task:ledger)for(var attempt:task.path("attempts")){
            var row=new LinkedHashMap<String,Object>();
            for(String field:List.of("label","provider","model","contract","reasoningEffort","status","reason","semanticQuality"))row.put(field,task.path(field).isTextual()?task.path(field).asText():null);
            for(String field:List.of("number","http","elapsedMs"))row.put(field,attempt.path(field).isNumber()?attempt.path(field).asLong():null);
            row.put("classification",attempt.path("classification").asText());
            row.put("providerErrorCode",attempt.path("providerErrorCode").isTextual()?attempt.path("providerErrorCode").asText():null);
            row.put("retryAfterMs",attempt.path("retryAfterMs").isNumber()?attempt.path("retryAfterMs").asLong():null);
            for(String header:List.of("retry-after","x-ratelimit-limit-tokens","x-ratelimit-remaining-tokens","x-ratelimit-reset-tokens"))
                row.put(header,attempt.path("rateHeaders").path(header).isTextual()?attempt.path("rateHeaders").path(header).asText():null);
            for(String field:List.of("prompt_tokens","completion_tokens","total_tokens","reasoning_tokens"))row.put(field,attempt.path("providerUsage").path(field).isNumber()?attempt.path("providerUsage").path(field).asLong():null);
            rows.add(row);
        }
        Files.writeString(root.resolve("groq-attempts.csv"),ResearchMetrics.csv(rows));
    }
}
