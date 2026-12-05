package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class GroqResearchCooldownTest {
    final ObjectMapper mapper = new ObjectMapper();
    @Test void persistedHeaderBlocksNewLabelsUntilBoundary() throws Exception {
        var ledger = mapper.readTree("""
            [{"label":"old","model":"m","finishedAt":1000,"attempts":[
            {"http":429,"rateHeaders":{"retry-after":"769"}}]}]
            """);
        assertThat(GroqResearchCooldown.pending(ledger,"m",2000).retryAtMs()).isEqualTo(770000);
        assertThat(GroqResearchCooldown.pending(ledger,"m",770000)).isNull();
        assertThat(GroqResearchCooldown.pending(ledger,"other",2000)).isNull();
    }
    @Test void recoveredAttemptDoesNotLeaveEarlier429Hold() throws Exception {
        var ledger = mapper.readTree("""
            [{"model":"m","finishedAt":1000,"attempts":[
            {"http":429,"retryAfterMs":999999},{"http":200}]}]
            """);
        assertThat(GroqResearchCooldown.pending(ledger,"m",1001)).isNull();
    }
    @Test void maximumDeadlineAndFractionalHeaderAreRespected() throws Exception {
        var ledger = mapper.readTree("""
            [{"label":"a","model":"m","finishedAt":1000,"attempts":[{"http":429,"retryAfterMs":4000}]},
             {"label":"b","model":"m","finishedAt":1000,"attempts":[{"http":429,"retryAfterMs":1000,"rateHeaders":{"retry-after":"5.001"}}]}]
            """);
        var hold = GroqResearchCooldown.pending(ledger,"m",1001);
        assertThat(hold.previousLabel()).isEqualTo("b");
        assertThat(hold.retryAtMs()).isEqualTo(6001);
    }
    @Test void noTimestampOrRetryDelayCannotBeInvented() throws Exception {
        var ledger = mapper.readTree("""
            [{"model":"m","attempts":[{"http":429,"retryAfterMs":1000}]},
             {"model":"m","finishedAt":1000,"attempts":[{"http":429,"rateHeaders":{"retry-after":"invalid"}}]}]
            """);
        assertThat(GroqResearchCooldown.pending(ledger,"m",1001)).isNull();
    }
}
