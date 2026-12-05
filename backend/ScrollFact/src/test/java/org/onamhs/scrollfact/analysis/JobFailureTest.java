package org.onamhs.scrollfact.analysis;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class JobFailureTest {
    @Test void providerStatusControlsRecoveryInsteadOfGeneric502OrMessage() {
        for (int code : new int[]{400,401,402,403,404})
            assertThat(JobFailure.from(new ApiFailure(502,"provider_failed","503 retry",code)).action()).isEqualTo("review_settings");
        for (int code : new int[]{429,503,504})
            assertThat(JobFailure.from(new ApiFailure(502,"provider_failed","wrong key",code)).action()).isEqualTo("retry_later");
        assertThat(JobFailure.from(new ApiFailure(422,"document_limit","retry")).action()).isEqualTo("review_input");
        assertThat(JobFailure.from(new ApiFailure(500,"internal_error","retry")).action()).isEqualTo("contact_support");
        assertThat(JobFailure.from(new ApiFailure(503,"server_restarted","restart")).action()).isEqualTo("retry_manually");
    }
    @Test void upstreamErrorBodyIsNotExposedInDiagnostics() {
        var failure=ProviderFailure.response("Gemini","test-model",403,
            "{\"error\":{\"status\":\"PERMISSION_DENIED\",\"message\":\"private-upstream-text\"}}".getBytes());
        assertThat(failure.providerHttpStatus).isEqualTo(403);
        assertThat(failure.getMessage()).doesNotContain("private-upstream-text");
        assertThat(JobFailure.from(failure).toString()).doesNotContain("private-upstream-text");
    }
}
