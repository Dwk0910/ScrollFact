package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;
import static org.onamhs.scrollfact.analysis.ReaderContract.*;

@Component
public class GeminiReader {
    private final String key, model;
    private final URI endpoint;
    private final ObjectMapper mapper;
    private final GeminiCaller caller;
    private final String sourceInstructions;
    @org.springframework.beans.factory.annotation.Autowired
    public GeminiReader(@Value("${scrollfact.gemini.key:}") String key,
                        @Value("${scrollfact.gemini.model:}") String model, ObjectMapper mapper) {
        this(key, model, endpoint(model), mapper, GeminiCaller.shared());
    }
    static GeminiReader groq(String key,String model, ObjectMapper mapper) {
        if(model==null||!model.matches("[A-Za-z0-9._/-]{1,128}"))throw new IllegalArgumentException("Invalid Groq model");
        return new GeminiReader(key,model,URI.create("https://api.groq.com/openai/v1/chat/completions"),mapper,GeminiCaller.groq());
    }
    static GeminiReader nvidia(String key,ObjectMapper mapper) {
        return new GeminiReader(key,"nvidia/nemotron-3.5-super-vl-120b-a12b",URI.create("https://integrate.api.nvidia.com/v1/chat/completions"),mapper,GeminiCaller.nvidia());
    }
    String candidateId(){return endpoint.getHost()+"/"+model;}
    static URI endpoint(String model) {
        if (!model.isBlank() && !model.matches("[A-Za-z0-9._-]+"))
            throw new IllegalArgumentException("SCROLLFACT_GEMINI_MODEL must be a model ID without a path");
        return URI.create("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent");
    }
    // Local HTTP contract tests only; production endpoint is fixed above.
    GeminiReader(String key, String model, URI endpoint, ObjectMapper mapper) {
        this(key, model, endpoint, mapper, new GeminiCaller(new GeminiCallPolicy(2, 4, 30_000, 90_000, 1000, 0, 10_000_000, 2)));
    }
    GeminiReader(String key, String model, URI endpoint, ObjectMapper mapper, GeminiCaller caller) {
        this(key,model,endpoint,mapper,caller,SourceInspectionContract.INSTRUCTIONS);
    }
    // Package-only candidate comparison; application construction always uses the production instructions.
    GeminiReader(String key, String model, URI endpoint, ObjectMapper mapper, GeminiCaller caller, String sourceInstructions) {
        this.caller = caller;
        this.sourceInstructions = Objects.requireNonNull(sourceInstructions);
        this.key = key; this.model = model; this.endpoint = endpoint;
        this.mapper = mapper.copy().enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION).enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES, DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }
    ActiveReader.ResearchCall researchSession() {
        final long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(60);
        return (payload,progress)->{
            // A new tool turn is not a retry of the previous turn. Keep the session deadline,
            // but do not spend its entire call allowance on successful searches/reads.
            long remaining=java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime());
            var budget=new GeminiCaller.Budget(Math.min(10_000,Math.max(0,remaining)));
            var response=caller.call(model,key,endpoint,mapper.writeValueAsBytes(payload),budget,progress);
            var usage=response.path("usageMetadata");
            org.slf4j.LoggerFactory.getLogger(GeminiReader.class).info("AI research requestId={} model={} calls={} inputTokens={} outputTokens={} thinkingTokens={}",budget.id,model,budget.calls,usage.path("promptTokenCount").asText("unreported"),usage.path("candidatesTokenCount").asText("unreported"),usage.path("thoughtsTokenCount").asText("unreported"));
            return response;
        };
    }
    GeminiReader recoveryReader() {
        if(!isGroq())return this;
        String alternative=model.equals("openai/gpt-oss-20b")?"openai/gpt-oss-120b":"openai/gpt-oss-20b";
        return groq(key,alternative,mapper);
    }
    boolean isGroq(){return endpoint.getHost().equals("api.groq.com");}
    GroqContextReader.Completion analyzeContext(EvaluationInput input)throws Exception{return GroqContextReader.analyze(key,model,endpoint,mapper,caller,input);}
    boolean supportsImages(){return !endpoint.getHost().equals("api.groq.com");}
    DocumentOverview.Completion analyzeOverview(EvaluationInput input)throws Exception {return DocumentOverview.analyze(key,model,endpoint,mapper,caller,input);}
    public boolean configured() { return !key.isBlank() && !model.isBlank(); }
    /** Explicit backend quality-study entry point; ordinary analyze() remains unchanged. */
    public ReadingNarrative.Completion analyzeNarrative(EvaluationInput input) throws Exception {
        return new GeminiNarrativeReader(key,model,endpoint,mapper,caller).analyze(input);
    }
    /** Two internal calls for original-comment analysis, not external verification; ordinary analyze() is unchanged. */
    PerspectiveCompletion groupPerspectives(EvaluationInput input,PerspectiveCompletion result)throws Exception {
        return new GeminiPerspectiveReader(key,model,endpoint,mapper,caller).group(input,result,caller.budget());
    }
    public PerspectiveCompletion analyzePerspectives(EvaluationInput input) throws Exception {
        return new GeminiPerspectiveReader(key,model,endpoint,mapper,caller).analyze(input,caller.budget());
    }
    public Map<String, Object> status() {
        return Map.of("provider", endpoint.getHost().equals("api.groq.com")?"Groq":"Google Gemini", "configured", configured(), "model", model, "authentication", "server_api_key");
    }
    public Completion analyze(EvaluationInput input) throws Exception {return analyze(input,caller.budget());}
    Completion analyze(EvaluationInput input,GeminiCaller.Budget budget) throws Exception {
        return analyze(input,budget,false);
    }
    public Completion analyzeSources(EvaluationInput input) throws Exception { return analyzeSources(input,caller.budget()); }
    Completion analyzeSources(EvaluationInput input,GeminiCaller.Budget budget) throws Exception {
        return analyze(new EvaluationInput(input.document(),input.passages(),List.of(),input.images(),input.progress(),input.context()),budget,true);
    }
    private Completion analyze(EvaluationInput input,GeminiCaller.Budget budget,boolean inspection) throws Exception {
        if (!configured()) throw new ApiFailure(503, "reader_unconfigured", "서버에 Gemini API 키와 모델 설정이 필요합니다.");
        var references = new GeminiQuoteReferences(input);
        var evidenceReferences = new GeminiEvidenceReferences(input);
        var data = new LinkedHashMap<String,Object>();
        data.put("document",input.document());data.put("blocks",references.blocks(input));data.put("sources",evidenceReferences.data());
        if(input.context()!=null&&(!input.context().publishedAt().isBlank()||!input.context().headings().isEmpty()||!input.context().lists().isEmpty()||!input.context().quotations().isEmpty()||!input.context().sourceAuthors().isEmpty()||!input.context().tables().isEmpty()||!input.context().markup().isEmpty()||!input.context().references().isEmpty()||!input.context().definitionLists().isEmpty()))
            data.put("context",input.context().forSourceIds(new HashSet<>(input.passages().stream().map(Passage::id).toList())));
        String content = mapper.writeValueAsString(data);
        if (content.length() > 120_000) throw new ApiFailure(422, "ai_input_too_large", "본문과 근거 자료가 이번 AI 처리 범위를 초과했습니다. 일부만 잘라 분석하지 않습니다.");
        var parts = new ArrayList<Map<String, Object>>(); parts.add(Map.of("text", content));
        for (var image : input.images()) {
            parts.add(Map.of("text", "이미지 blockId=" + image.material().id() + (image.available() ? " · 다음 이미지의 보이는 내용만 설명하세요." : " · 이미지 접근 실패. 캡션만 주어졌으며 그림 내용을 추정하지 마세요.")));
            if (image.available()) parts.add(Map.of("inlineData", Map.of("mimeType", image.mimeType(), "data", image.base64())));
        }
        long inputTokens = 0, outputTokens = 0;
        String correction = "";
        Output firstOutput = null;
        Set<String> repairIds = Set.of();
        for (int generation = 0; generation < 2; generation++) {
        var responseSchema = references.schema(mapper, input);
        if (!repairIds.isEmpty()) {
            var ids = mapper.createArrayNode(); repairIds.forEach(ids::add);
            ((com.fasterxml.jackson.databind.node.ObjectNode) responseSchema.at("/properties/blocks/items/properties/id")).set("enum", ids);
            ((com.fasterxml.jackson.databind.node.ObjectNode) responseSchema.at("/properties/blocks")).put("minItems", repairIds.size()).put("maxItems", repairIds.size());
            ((com.fasterxml.jackson.databind.node.ObjectNode) responseSchema.at("/properties/perspectives")).put("maxItems", 0);
        }
        responseSchema = (com.fasterxml.jackson.databind.node.ObjectNode)evidenceReferences.schema(responseSchema,mapper);
        boolean commentPlan = !inspection && repairIds.isEmpty() && input.passages().stream().anyMatch(p -> p.id().startsWith("comment-"));
        if (commentPlan) responseSchema = (com.fasterxml.jackson.databind.node.ObjectNode)GeminiCommentPlan.schema(responseSchema,input,mapper);
        if(inspection) responseSchema=SourceInspectionContract.schema(responseSchema,mapper);
        String instructions=inspection?sourceInstructions:INSTRUCTIONS + GeminiQuoteReferences.INSTRUCTIONS + GeminiEvidenceReferences.INSTRUCTIONS + (commentPlan ? GeminiCommentPlan.INSTRUCTIONS : "") + correction;
        var body = Map.of("systemInstruction", Map.of("parts", List.of(Map.of("text", FailureLessons.appendTo(instructions)))),
            "contents", List.of(Map.of("role", "user", "parts", parts)),
            "generationConfig", Map.of("responseMimeType", "application/json", "responseJsonSchema", responseSchema, "maxOutputTokens", 16000, "candidateCount", 1));
        var envelope = caller.callWithLessons(model, key, endpoint, mapper.writeValueAsBytes(body), budget, input.progress());
        var usage = envelope.path("usageMetadata");
        inputTokens += usage.path("promptTokenCount").asLong();
        outputTokens += usage.path("candidatesTokenCount").asLong() + usage.path("thoughtsTokenCount").asLong();
        var candidate = envelope.path("candidates").path(0);
        if (!"STOP".equals(candidate.path("finishReason").asText()))
            throw new ApiFailure(502, "gemini_incomplete", "Gemini가 완전한 분석을 반환하지 못했습니다. 차단되거나 길이 한도에 도달한 결과는 표시하지 않습니다.");
        StringBuilder json = new StringBuilder();
        for (var part : candidate.path("content").path("parts"))
            if (!part.path("thought").asBoolean(false) && part.has("text")) json.append(part.path("text").asText());
        input.progress().accept(new AiProgress("validating", 0, 0, 0));
        Output output;
        try {
            var decoded = mapper.readTree(json.toString());
            if(inspection) SourceInspectionContract.restore(decoded,input);
            if (commentPlan) decoded = GeminiCommentPlan.restore(decoded,input,mapper);
            evidenceReferences.restore(decoded);
            references.restore(decoded);
            output = mapper.treeToValue(decoded, Output.class);
            if (firstOutput != null) {
                if (output.perspectives() == null || !output.perspectives().isEmpty() || output.blocks() == null) throw invalid("REPAIR_CONTRACT", "/repair");
                var replacements = new HashMap<String,Block>();
                for (var block : output.blocks()) {
                    if (block == null || !repairIds.contains(block.id()) || replacements.put(block.id(), block) != null) throw invalid("REPAIR_CONTRACT", "/repair");
                }
                if (!replacements.keySet().equals(repairIds)) throw invalid("REPAIR_CONTRACT", "/repair");
                output = new Output(firstOutput.blocks().stream().map(b -> replacements.getOrDefault(b.id(), b)).toList(), firstOutput.perspectives());
            }
            if(inspection) validateSourceBlocks(output,input); else validate(output, input);
            output = preserveParagraphs(output, input);
        }
        catch (ApiFailure e) { throw e; }
        catch (com.fasterxml.jackson.core.JsonParseException e) { throw invalid("JSON_PARSE", "/"); }
        catch (Exception e) { throw invalid("OUTPUT_SHAPE", "/"); }
        var mismatches = GeminiTemporalContract.mismatches(output, input);
        if (!mismatches.isEmpty()) {
            if (generation == 1) {
                String failedId=(String)mismatches.get(0).get("blockId");
                int index=0;
                while(index<output.blocks().size()&&!output.blocks().get(index).id().equals(failedId)) index++;
                throw ReaderValidationFailure.temporal("/blocks/"+index+"/summary");
            }
            firstOutput = output;
            repairIds = new LinkedHashSet<>();
            for (var mismatch : mismatches) repairIds.add((String) mismatch.get("blockId"));
            correction = "\n시간 표현 검사에 실패한 아래 block만 수정해 반환한다. 각 block의 title/summary/checks를 완전하게 작성하되 다른 block은 반환하지 마라. perspectives는 빈 배열로 반환한다. summary에서 requiredTemporalLiterals를 보존하고 원문에 없는 시점을 추가하지 마라. 서버가 나머지 검증된 문단과 관점은 그대로 유지한다.\n"
                + mapper.writeValueAsString(mismatches);
            continue;
        }
        caller.check(budget);
        return new Completion(output, model, inputTokens, outputTokens);
        }
        throw invalid("REPAIR_CONTRACT", "/repair");
    }
}
