package org.onamhs.scrollfact.analysis;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

@Component
public class ActiveReader {
    private final String provider;
    private final OpenAiReader openai;
    private final GeminiReader gemini;
    @Value("${NVIDIA_API_KEY:}") private String nvidiaKey="";
    public ActiveReader(@Value("${scrollfact.ai.provider:openai}") String provider, OpenAiReader openai, GeminiReader gemini) {
        this.provider = provider.trim().toLowerCase(java.util.Locale.ROOT);
        if (!this.provider.equals("openai") && !this.provider.equals("gemini"))
            throw new IllegalArgumentException("SCROLLFACT_AI_PROVIDER must be openai or gemini");
        this.openai = openai; this.gemini = gemini;
    }
    private record Override(OpenAiReader openai, GeminiReader gemini) {}
    private volatile Override override;
    public synchronized void configure(String provider, String key, String model) {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        override = provider.equals("groq") ? new Override(null, GeminiReader.groq(key,model,mapper)) : provider.equals("gemini") ? new Override(null, new GeminiReader(key, model, mapper))
            : new Override(new OpenAiReader(key, model, mapper), null);
    }
    @FunctionalInterface interface ResearchCall { com.fasterxml.jackson.databind.JsonNode call(com.fasterxml.jackson.databind.JsonNode payload, java.util.function.Consumer<AiProgress> progress) throws Exception; }
    synchronized ResearchCall snapshotResearch() {
        var selected=override;
        GeminiReader candidate=selected==null ? (provider.equals("gemini")?gemini:null) : selected.gemini();
        if(candidate==null||!candidate.configured())throw new ApiFailure(503,"research_unconfigured","AI Research에 사용할 분석 계정과 모델을 설정해 주세요.");
        var candidates=new java.util.LinkedHashMap<String,GeminiReader>();candidates.put(candidate.candidateId(),candidate);
        if(!nvidiaKey.isBlank()){var nvidia=GeminiReader.nvidia(nvidiaKey,new com.fasterxml.jackson.databind.ObjectMapper());candidates.put(nvidia.candidateId(),nvidia);}
        var alternate=candidate.recoveryReader();candidates.putIfAbsent(alternate.candidateId(),alternate);
        return ResearchFallback.session(candidates.values().stream().map(GeminiReader::researchSession).toList(),10000);
    }
    public boolean configured() { var o = override; return o != null ? (o.gemini() != null ? o.gemini().configured() : o.openai().configured()) : provider.equals("gemini") ? gemini.configured() : openai.configured(); }
    public Map<String, Object> status() { var o = override; return o != null ? (o.gemini() != null ? o.gemini().status() : o.openai().status()) : provider.equals("gemini") ? gemini.status() : openai.status(); }
    @FunctionalInterface public interface RequestReader { Completion analyze(EvaluationInput input) throws Exception; }
    public RequestReader snapshot() {
        var o = override;
        if (o != null) return o.gemini() != null ? o.gemini()::analyze : o.openai()::analyze;
        return provider.equals("gemini") ? gemini::analyze : openai::analyze;
    }
    public Completion analyze(EvaluationInput input) throws Exception { return snapshot().analyze(input); }
    /** All stages capture the same account/model while configure() is excluded. */
    synchronized OriginalContentAnalysis snapshotOriginal() {
        var narrative=snapshotNarrative();
        var perspectives=snapshotPerspectives();
        var selected=override;
        var candidate=selected==null?gemini:selected.gemini();
        if(candidate.isGroq()) {
            var fallback=stageFallback(candidate);
            return new OriginalContentAnalysis(candidate::analyzeSources,narrative,fallback::opinions,fallback::overview,false,fallback::context);
        }
        return new OriginalContentAnalysis(candidate::analyzeSources,narrative,perspectives,candidate::analyzeOverview,candidate.supportsImages(),candidate.isGroq()?candidate::analyzeContext:null);
    }
    private OriginalStageFallback stageFallback(GeminiReader primary) {
        var readers=new java.util.LinkedHashMap<String,GeminiReader>();readers.put(primary.candidateId(),primary);
        if(!nvidiaKey.isBlank()) {
            var nvidia=GeminiReader.nvidia(nvidiaKey,new com.fasterxml.jackson.databind.ObjectMapper());readers.put(nvidia.candidateId(),nvidia);
        }
        var alternate=primary.recoveryReader();readers.putIfAbsent(alternate.candidateId(),alternate);
        return new OriginalStageFallback(readers.values().stream().map(OriginalStageFallback.Candidate::of).toList());
    }
    synchronized OriginalContentAnalysis snapshotRecovery() {
        var selected=override;var candidate=selected==null?gemini:selected.gemini();
        if(candidate==null||!candidate.configured())throw new ApiFailure(503,"reader_unconfigured","분석 계정과 모델을 확인해 주세요.");
        var alternate=candidate.recoveryReader();
        if(candidate.isGroq()) {
            var fallback=stageFallback(alternate);
            return new OriginalContentAnalysis(alternate::analyzeSources,alternate::analyzeNarrative,fallback::opinions,
                fallback::overview,false,fallback::context,27_000);
        }
        return new OriginalContentAnalysis(alternate::analyzeSources,alternate::analyzeNarrative,alternate::analyzePerspectives,
            alternate::analyzeOverview,alternate.supportsImages(),alternate.isGroq()?alternate::analyzeContext:null,22000);
    }
    @FunctionalInterface public interface NarrativeReader { ReadingNarrative.Completion analyze(EvaluationInput input) throws Exception; }
    /** Capture the selected account/model at enqueue time, just like the ordinary reader. */
    public NarrativeReader snapshotNarrative() {
        var selected = override;
        GeminiReader candidate = selected == null ? (provider.equals("gemini") ? gemini : null) : selected.gemini();
        if (candidate == null) throw new ApiFailure(422, "narrative_provider_unsupported", "의미 단위 해설은 현재 Gemini 또는 Groq에서 사용할 수 있습니다.");
        if (!candidate.configured()) throw new ApiFailure(503, "reader_unconfigured", "서버에 분석 API 키와 모델을 설정해 주세요.");
        return candidate::analyzeNarrative;
    }
    @FunctionalInterface public interface PerspectiveReader { PerspectiveCompletion analyze(EvaluationInput input) throws Exception; }
    public PerspectiveReader snapshotPerspectives() {
        var selected=override;
        GeminiReader candidate=selected==null ? (provider.equals("gemini")?gemini:null) : selected.gemini();
        if(candidate==null) throw new ApiFailure(422,"perspectives_provider_unsupported","별도 의견 분석은 현재 Gemini 또는 Groq에서 사용할 수 있습니다.");
        if(!candidate.configured()) throw new ApiFailure(503,"reader_unconfigured","서버에 분석 API 키와 모델을 설정해 주세요.");
        return candidate::analyzePerspectives;
    }
}
