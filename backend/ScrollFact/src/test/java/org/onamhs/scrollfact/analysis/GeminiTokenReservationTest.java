package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class GeminiTokenReservationTest {
    private byte[] request(String image, int count, String text) throws Exception {
        var parts = new ArrayList<Object>(); parts.add(Map.of("text", text));
        for (int i=0;i<count;i++) parts.add(Map.of("inlineData",Map.of("mimeType","image/jpeg","data",image)));
        return new ObjectMapper().writeValueAsBytes(Map.of("contents",List.of(Map.of("parts",parts))));
    }
    @Test void base64SizeIsNotTextTokensAndOriginalRequestIsPreserved() throws Exception {
        var small=request("YQ==",1,"기사");var large=request("YQ==".repeat(300000),1,"기사");var copy=large.clone();
        assertThat(GeminiTokenReservation.estimate(large,8192)).isEqualTo(GeminiTokenReservation.estimate(small,8192)).isLessThan(180000);
        assertThat(large).isEqualTo(copy);
    }
    @Test void everyImageAndRealTextStillConsumeBudget() throws Exception {
        assertThat(GeminiTokenReservation.estimate(request("YQ==",2,"내용"),8192))
            .isGreaterThan(GeminiTokenReservation.estimate(request("YQ==",1,"내용"),8192)+8192);
        assertThat(GeminiTokenReservation.estimate(request("",0,"가".repeat(200000)),8192)).isGreaterThan(180000);
    }
    @Test void unsupportedInlineMediaCannotBypassTokenBudget() {
        var payload="{\"contents\":[{\"parts\":[{\"inlineData\":{\"mimeType\":\"video/mp4\",\"data\":\"abc\"}}]}]}".getBytes();
        assertThatThrownBy(()->GeminiTokenReservation.estimate(payload,8192)).isInstanceOf(java.io.IOException.class);
    }
}
