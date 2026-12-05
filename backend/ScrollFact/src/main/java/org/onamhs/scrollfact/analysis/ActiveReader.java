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
        override = provider.equals("gemini") ? new Override(null, new GeminiReader(key, model, mapper))
            : new Override(new OpenAiReader(key, model, mapper), null);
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
        return new OriginalContentAnalysis(candidate::analyzeSources,narrative,perspectives);
    }
    @FunctionalInterface public interface NarrativeReader { ReadingNarrative.Completion analyze(EvaluationInput input) throws Exception; }
    /** Capture the selected account/model at enqueue time, just like the ordinary reader. */
    public NarrativeReader snapshotNarrative() {
        var selected = override;
        GeminiReader candidate = selected == null ? (provider.equals("gemini") ? gemini : null) : selected.gemini();
        if (candidate == null) throw new ApiFailure(422, "narrative_provider_unsupported", "의미 단위 해설은 현재 Gemini에서만 사용할 수 있습니다.");
        if (!candidate.configured()) throw new ApiFailure(503, "reader_unconfigured", "서버에 Gemini API 키와 모델을 설정해 주세요.");
        return candidate::analyzeNarrative;
    }
    @FunctionalInterface public interface PerspectiveReader { PerspectiveCompletion analyze(EvaluationInput input) throws Exception; }
    public PerspectiveReader snapshotPerspectives() {
        var selected=override;
        GeminiReader candidate=selected==null ? (provider.equals("gemini")?gemini:null) : selected.gemini();
        if(candidate==null) throw new ApiFailure(422,"perspectives_provider_unsupported","별도 의견 분석은 현재 Gemini에서만 사용할 수 있습니다.");
        if(!candidate.configured()) throw new ApiFailure(503,"reader_unconfigured","서버에 Gemini API 키와 모델을 설정해 주세요.");
        return candidate::analyzePerspectives;
    }
}
