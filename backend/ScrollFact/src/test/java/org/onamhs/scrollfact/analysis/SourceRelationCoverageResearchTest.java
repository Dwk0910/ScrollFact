package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class SourceRelationCoverageResearchTest {
    @Test void schemaOffersOnlyOwnedLeftAndKnownRightSourceIds() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("{\"passages\":[{\"id\":\"a\",\"text\":\"첫 원문\"},{\"id\":\"b\",\"text\":\"둘째 원문\"}]}");
        var schema=SourceRelationCoverageResearch.schema(input,m);
        var left="/properties/bySource/properties/a/properties/relations/items/properties/left/properties/sourceId/enum";
        var right=left.replace("/left/","/right/");
        assertThat(schema.at(left)).isEqualTo(m.readTree("[\"a\"]"));
        assertThat(schema.at(right)).isEqualTo(m.readTree("[\"a\",\"b\"]"));
        assertThat(schema.at(left.replace("/a/","/b/"))).isEqualTo(m.readTree("[\"b\"]"));
    }
    @Test void boundsLeftReferencesToOwnerInBothSegmentModesWithoutMutatingInput() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("{\"passages\":[{\"id\":\"a\",\"text\":\"첫 원문입니다. 다음 문장입니다.\"},{\"id\":\"b\",\"text\":\"다른 원문\"}]}");
        var before=input.deepCopy();
        for(boolean words:new boolean[]{false,true}) {
            var schema=SourceRelationCoverageResearch.schema(input,m,words);
            var expected=m.valueToTree(ReadingRelationReferences.spans("a",input.at("/passages/0/text").asText(),words).stream().map(PositionPairReferences.Span::id).toList());
            for(String field:new String[]{"startRef","endRef"})
                assertThat(schema.at("/properties/bySource/properties/a/properties/relations/items/properties/left/properties/"+field+"/enum")).isEqualTo(expected);
        }
        assertThat(input).isEqualTo(before);
    }
    @Test void preservesSameSourceTextAndRequiresEverySourceDecision() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"s1","text":"`code` 실행 후 다음 날 확인했다."},{"id":"s2","text":"제목"}]}
        """);
        var out=m.readTree("""
        {"bySource":{"s1":{"reason":"실행과 다음 날 관계","relations":[{"kind":"time","left":{"sourceId":"s1","startRef":"s1/1","endRef":"s1/1"},"right":{"sourceId":"s1","startRef":"s1/1","endRef":"s1/1"}}]},"s2":{"reason":"한정 관계 없음","relations":[]}}}
        """);var before=out.deepCopy();
        var result=SourceRelationCoverageResearch.restore(out,input,m);
        assertThat(result.at("/0/right/quote").asText()).isEqualTo("`code` 실행 후 다음 날 확인했다.");assertThat(out).isEqualTo(before);
        var missing=out.deepCopy();((ObjectNode)missing.path("bySource")).remove("s2");
        assertThatThrownBy(()->SourceRelationCoverageResearch.restore(missing,input,m)).isInstanceOf(ReaderValidationFailure.class);
        var wrong=out.deepCopy();((ObjectNode)wrong.at("/bySource/s1/relations/0/left")).put("sourceId","s2");
        assertThatThrownBy(()->SourceRelationCoverageResearch.restore(wrong,input,m)).isInstanceOf(ReaderValidationFailure.class);
        var forged=out.deepCopy();((ObjectNode)forged.at("/bySource/s1/relations/0/right")).put("startRef","s2/1");
        assertThatThrownBy(()->SourceRelationCoverageResearch.restore(forged,input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
}
