package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class GeminiRateGateTest {
    @Test void rollingWindowSpacingTokensAndConcurrencyAreIndependent() {
        var gate=new GeminiRateGate(new GeminiCallPolicy(2,4,1000,5000,2,1500,100,1));
        var first=gate.reserve(0,40);assertThat(first).isNotNull();
        assertThat(gate.reserve(2000,40)).isNull(); // still in flight
        gate.release(first,60L);assertThat(gate.waitMs(100,40)).isEqualTo(1400);
        var second=gate.reserve(1500,40);assertThat(second).isNotNull();gate.release(second,40L);
        assertThat(gate.waitMs(3000,1)).isEqualTo(57000);
        assertThat(gate.reserve(60000,60)).isNotNull();
    }
    @Test void uncertainUsageIsKeptAndOversizeFailsWithoutWaitingForever() {
        var gate=new GeminiRateGate(new GeminiCallPolicy(2,4,1000,5000,10,0,100,1));
        var first=gate.reserve(0,100);gate.release(first,null);
        assertThat(gate.waitMs(1000,1)).isEqualTo(59000);
        assertThatThrownBy(()->gate.reserve(1000,101)).isInstanceOf(ApiFailure.class);
        gate.defer(1000,120000,"RATE_LIMIT");assertThat(gate.waitMs(60000,1)).isEqualTo(61000);
    }
    @org.junit.jupiter.api.Test void updatingLimitsPreservesWindowConcurrencyAndCooldown() {
        var gate=new GeminiRateGate(new GeminiCallPolicy(2,4,1000,5000,4,0,100,1));
        var first=gate.reserve(0,20);
        gate.setLimits(10,200);
        org.assertj.core.api.Assertions.assertThat(gate.reserve(1,20)).isNull();
        gate.release(first,20L);
        for (int n=1;n<4;n++) { var p=gate.reserve(n*1000,20); gate.release(p,20L); }
        gate.setLimits(2,200);
        org.assertj.core.api.Assertions.assertThat(gate.waitMs(4000,20)).isEqualTo(58000);
        gate.setLimits(10,60);
        org.assertj.core.api.Assertions.assertThat(gate.waitMs(4000,20)).isEqualTo(57000);
        gate.defer(4000,120000,"RATE_LIMIT"); gate.setLimits(100,1000);
        org.assertj.core.api.Assertions.assertThat(gate.waitMs(5000,20)).isEqualTo(119000);
    }
}
