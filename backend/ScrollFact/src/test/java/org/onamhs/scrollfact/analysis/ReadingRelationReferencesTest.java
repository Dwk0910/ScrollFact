package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ReadingRelationReferencesTest {
    private final ObjectMapper m=new ObjectMapper();
    @Test void reasonCanConnectTwoExactRangesWithinTheSameComment() throws Exception {
        var in=m.readTree("{\"passages\":[{\"id\":\"c1\",\"text\":\"의무화에는 반대합니다.\\n오류를 일으킬 수 있기 때문입니다.\"}]}");
        var out=m.readTree("{\"relations\":[{\"kind\":\"reason\",\"left\":{\"sourceId\":\"c1\",\"startRef\":\"c1/1\",\"endRef\":\"c1/1\"},\"right\":{\"sourceId\":\"c1\",\"startRef\":\"c1/2\",\"endRef\":\"c1/2\"}}]}");
        var result=ReadingRelationReferences.restore(out,in,m);
        assertThat(result.at("/0/left/quote").asText().strip()).isEqualTo("의무화에는 반대합니다.");
        assertThat(result.at("/0/right/quote").asText().strip()).isEqualTo("오류를 일으킬 수 있기 때문입니다.");
        assertThat(result.at("/0/kind").asText()).isEqualTo("reason");
        assertThat(ReadingRelationReferences.schema(m).at("/properties/relations/items/properties/kind/enum")).contains(m.getNodeFactory().textNode("reason"));
        ((ObjectNode)out.at("/relations/0")).put("kind","verified_cause");
        assertThatThrownBy(()->ReadingRelationReferences.restore(out,in,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    private JsonNode input() throws Exception {
        return m.readTree("{\"passages\":[{\"id\":\"a\",\"text\":\"전체 제한\\r\\n\\n  주간은 제외\\n끝\"},{\"id\":\"b\",\"text\":\"사전 승인 시 허용\"}],\"expected\":\"secret\"}");
    }
    private ObjectNode output() throws Exception {
        return (ObjectNode)m.readTree("{\"relations\":[{\"kind\":\"condition\",\"left\":{\"sourceId\":\"a\",\"startRef\":\"a/1\",\"endRef\":\"a/3\"},\"right\":{\"sourceId\":\"b\",\"startRef\":\"b/1\",\"endRef\":\"b/1\"}}]}");
    }
    @Test void restoresExactWhitespaceAcrossPassagesWithoutLeakingExpectations() throws Exception {
        var in=input();var before=in.deepCopy();var out=output();var original=out.deepCopy();
        assertThat(ReadingRelationReferences.input(in,m).toString()).doesNotContain("secret","expected");
        var restored=ReadingRelationReferences.restore(out,in,m);
        assertThat(restored.at("/0/left/quote").asText()).isEqualTo(in.at("/passages/0/text").asText());
        assertThat(restored.at("/0/right/quote").asText()).isEqualTo("사전 승인 시 허용");
        assertThat(in).isEqualTo(before);assertThat(out).isEqualTo(original);
    }
    @Test void refusesInventedReversedAndCrossPassageRanges() throws Exception {
        var in=input();
        for(String start: new String[]{"missing","b/1","a/3"}) {
            var out=output();((ObjectNode)out.at("/relations/0/left")).put("startRef",start).put("endRef","a/1");
            assertThatThrownBy(()->ReadingRelationReferences.restore(out,in,m)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
    @Test void permitsNoLinksAndRejectsDuplicateSourceIdsAndUnexpectedFields() throws Exception {
        var in=input();assertThat(ReadingRelationReferences.restore(m.readTree("{\"relations\":[]}"),in,m)).isEmpty();
        var out=output();((ObjectNode)out.at("/relations/0/left")).put("quote","fabrication");
        assertThatThrownBy(()->ReadingRelationReferences.restore(out,in,m)).isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)in.at("/passages/1")).put("id","a");
        assertThatThrownBy(()->ReadingRelationReferences.input(in,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void wholePassageSelectionRestoresTextAndRefusesModelBoundaries() throws Exception {
        var in=input();var out=output();
        for(String side:new String[]{"left","right"})((ObjectNode)out.at("/relations/0/"+side)).remove(java.util.List.of("startRef","endRef"));
        var restored=ReadingRelationReferences.restore(out,in,m,true);
        assertThat(restored.at("/0/left/quote").asText()).isEqualTo(in.at("/passages/0/text").asText());
        assertThat(ReadingRelationReferences.input(in,m,true).toString()).doesNotContain("secret","expected","sourceSpans");
        assertThat(ReadingRelationReferences.schema(m,true).at("/properties/relations/items/properties/left/properties").size()).isEqualTo(1);
        ((ObjectNode)out.at("/relations/0/left")).put("startRef","a/1");
        assertThatThrownBy(()->ReadingRelationReferences.restore(out,in,m,true)).isInstanceOf(ReaderValidationFailure.class);
    }
}
