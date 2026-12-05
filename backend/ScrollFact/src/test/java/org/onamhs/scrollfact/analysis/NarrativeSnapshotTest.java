package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class NarrativeSnapshotTest {
    @Test void queuedNarrativeKeepsItsProviderWhenSettingsChange() throws Exception {
        var gemini=mock(GeminiReader.class);when(gemini.configured()).thenReturn(true);
        var active=new ActiveReader("gemini",mock(OpenAiReader.class),gemini);
        var captured=active.snapshotNarrative();
        active.configure("openai","test-only-key","test-model");
        var input=new EvaluationInput(new DocumentInfo("https://example.com","제목"),List.of(),List.of());
        captured.analyze(input);verify(gemini).analyzeNarrative(input);
        assertThatThrownBy(active::snapshotNarrative).isInstanceOfSatisfying(ApiFailure.class,f->assertThat(f.code).isEqualTo("narrative_provider_unsupported"));
    }
}
