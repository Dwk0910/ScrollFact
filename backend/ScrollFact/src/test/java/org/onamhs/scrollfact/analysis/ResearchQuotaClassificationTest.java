package org.onamhs.scrollfact.analysis;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ResearchQuotaClassificationTest {
    @Test void uuidDigitsDoNotConvert503IntoQuotaExhaustion() {
        assertThat(QualityResearchRunnerTest.unavailableForBatch(new ApiFailure(502,"provider_failed",
            "Gemini HTTP 503 · UNAVAILABLE: 일시 오류 (오류 번호 d643d907-faf6-419c-8294-d142954edc88)"))).isFalse();
        assertThat(QualityResearchRunnerTest.unavailableForBatch(new ApiFailure(502,"provider_failed",
            "Gemini HTTP 429 · RESOURCE_EXHAUSTED: 사용량 제한"))).isTrue();
        assertThat(QualityResearchRunnerTest.unavailableForBatch(new ApiFailure(402,"gemini_payment","결제 제한"))).isTrue();
    }
}
