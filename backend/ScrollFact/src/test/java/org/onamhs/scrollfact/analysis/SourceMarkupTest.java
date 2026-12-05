package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
class SourceMarkupTest {
    @Test void explicitCodeIsPreservedAsLiteralMarkupWithoutGuessingRepeatedOccurrences() {
        var page=new HtmlParser().parseOriginal("<article><p>조건은 <code>&amp;&amp;</code>와 <code>||</code>로 연결합니다.</p><p><code>x</code>와 x를 비교합니다.</p></article>","https://example.org/code");
        assertThat(page.context().markup()).filteredOn(m->m.tag().equals("code"))
            .extracting(AnalysisModels.SourceMarkup::text).containsExactly("&&","||");
        for(var mark:page.context().markup()) {
            var p=page.passages().stream().filter(v->v.id().equals(mark.sourceId())).findFirst().orElseThrow();
            assertThat(p.text().substring(mark.start(),mark.end())).isEqualTo(mark.text());
        }
        assertThat(page.passages().get(0).text()).isEqualTo("조건은 &&와 ||로 연결합니다.");
    }

    @Test void doesNotGuessAnOccurrenceOrTransferAReplysMarkup() throws Exception {
        var page=new HtmlParser().parseOriginal("<!--scrollfact-dom-v1--><article><p><del>같은 말</del> 같은 말</p><div><del>금요일</del><br/><br/>금요일</div><p>🙂 <s>예전 안내</s> 현재 안내</p></article><div class='comment' data-comment-body='true'>부모<div class='comment' data-comment-body='true'><ins>답글의 추가</ins></div></div>","https://example.org/edit");
        assertThat(page.context().markup()).noneMatch(m->m.text().equals("같은 말")||m.text().equals("금요일"));
        var mark=page.context().markup().stream().filter(m->m.tag().equals("s")).findFirst().orElseThrow();
        var passage=page.passages().stream().filter(p->p.id().equals(mark.sourceId())).findFirst().orElseThrow();
        assertThat(passage.text().substring(mark.start(),mark.end())).isEqualTo("예전 안내");
        assertThat(mark.start()).isEqualTo(3); // Java/JS UTF-16 offset, including the emoji surrogate pair.
        assertThat(page.context().markup()).anyMatch(m->m.sourceId().equals("comment-2")&&m.tag().equals("ins"));
        assertThat(page.context().markup()).noneMatch(m->m.sourceId().equals("comment-1"));
        assertThat(page.context().forSourceIds(java.util.Set.of("absent")).markup()).isEmpty();
        var mapper=new ObjectMapper();
        assertThat(mapper.readValue("{}",AnalysisModels.DocumentContext.class).markup()).isEmpty();
        var input=new AnalysisModels.EvaluationInput(new AnalysisModels.DocumentInfo("https://example.org/edit","수정"),page.passages(),java.util.List.of(),java.util.List.of(),p->{},page.context());
        var reader=new GeminiNarrativeReader("test","gemini-3-test",GeminiReader.endpoint("gemini-3-test"),mapper,
            new GeminiCaller(new GeminiCallPolicy(2,4,1000,2000,1000,0,100000,1)));
        var request=mapper.readTree(reader.request(input));
        var data=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        assertThat(data.path("context").path("markup")).hasSize(1);
    }
    @Test void explicitEditsKeepTheirScopeAndOriginalText() {
        var page=new HtmlParser().parseOriginal("<article><p><del>금요일까지 접수합니다.</del> <ins>목요일까지 접수합니다.</ins></p><del><p>현장 접수도 가능합니다.</p></del></article>","https://example.org/edit");
        var data=new ObjectMapper().valueToTree(page.context());
        assertThat(data.path("markup")).hasSize(3);
        assertThat(data.at("/markup/0/tag").asText()).isEqualTo("del");
        assertThat(data.at("/markup/1/tag").asText()).isEqualTo("ins");
        assertThat(data.at("/markup/2/text").asText()).isEqualTo("현장 접수도 가능합니다.");
        assertThat(page.passages().get(0).text()).contains("금요일까지 접수합니다.","목요일까지 접수합니다.");
    }
}
