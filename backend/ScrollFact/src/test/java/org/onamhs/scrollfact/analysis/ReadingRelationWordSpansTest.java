package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class ReadingRelationWordSpansTest {
    @Test void reconstructsEveryCharacterIncludingUnicodeAndCode() {
        String text="  `setHTML`\t실행\r\n다음\u00a0날 👩‍💻 확인.  ";
        var spans=ReadingRelationReferences.spans("s",text,true);
        assertThat(spans.stream().map(PositionPairReferences.Span::text).reduce("",String::concat)).isEqualTo(text);
        int cursor=0;for(var span:spans){assertThat(span.start()).isEqualTo(cursor);assertThat(text.substring(span.start(),span.end())).isEqualTo(span.text());cursor=span.end();}
        assertThat(cursor).isEqualTo(text.length());
        assertThat(ReadingRelationReferences.spans("s",text,false)).isEqualTo(PositionPairReferences.spans("s",text));
    }
    @Test void selectsWithinOneLineAndRejectsForeignReversedAndOldReferences() {
        var m=new ObjectMapper();String text="연고점 다음 날인 6월 23일부터 확인했다.";
        var input=m.valueToTree(Map.of("passages",List.of(Map.of("id","s","text",text))));
        var snapshot=input.deepCopy();var encoded=ReadingRelationReferences.input(input,m,false,true);
        assertThat(encoded.at("/passages/0/sourceSpans").size()).isEqualTo(6);assertThat(input).isEqualTo(snapshot);
        var ref=new HashMap<String,Object>(Map.of("sourceId","s","startRef","s/w2","endRef","s/w5"));
        var out=m.valueToTree(Map.of("relations",List.of(Map.of("kind","time","left",ref,"right",ref))));
        assertThat(ReadingRelationReferences.restore(out,input,m,false,true).at("/0/right/quote").asText()).isEqualTo("다음 날인 6월 23일부터 ");
        for(var pair:List.of(List.of("other/w2","s/w5"),List.of("s/w5","s/w2"),List.of("s/1","s/1"))) {
            ref.put("startRef",pair.get(0));ref.put("endRef",pair.get(1));
            var bad=m.valueToTree(Map.of("relations",List.of(Map.of("kind","time","left",ref,"right",ref))));
            assertThatThrownBy(()->ReadingRelationReferences.restore(bad,input,m,false,true)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
}
