package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class CodeQuoteBoundariesTest {
    @Test void htmlCodeMetadataProtectsTheSameExactSpanInWireSegmentsAndRestoredReferences() {
        String code="value ? left : right";
        var page=new HtmlParser().parseOriginal("<article><p>앞의 설명입니다. <code>"+code+"</code> 뒤의 설명입니다. 마지막 설명입니다.</p></article>","https://example.org/code");
        var input=new EvaluationInput(new DocumentInfo("https://example.org/code","코드"),page.passages(),List.of(),List.of(),p->{},page.context());
        var refs=new GeminiQuoteReferences(input);
        @SuppressWarnings("unchecked") var segments=(List<Map<String,String>>)refs.blocks(input).get(0).get("segments");
        assertThat(segments).anySatisfy(s->assertThat(s.get("text")).contains(code));
        assertThat(segments).hasSizeGreaterThan(1);
        assertThat(String.join("",segments.stream().map(s->s.get("text")).toList())).isEqualTo(page.passages().get(0).text());
        for(var segment:segments) if(segment.containsKey("quoteRef"))
            assertThat(refs.values().get(page.passages().get(0).id()+":"+segment.get("quoteRef")).text()).isEqualTo(segment.get("text").strip());
    }

    private void intact(String text,List<String> code,boolean lines) {
        var input=new EvaluationInput(new DocumentInfo("https://example.org","코드"),
            List.of(new Passage("comment-1","c",text)),List.of());
        var refs=new GeminiQuoteReferences(input,lines);
        @SuppressWarnings("unchecked") var segments=(List<Map<String,String>>)refs.blocks(input).get(0).get("segments");
        assertThat(String.join("",segments.stream().map(s->s.get("text")).toList())).isEqualTo(text);
        for(String span:code) assertThat(segments).anySatisfy(s->assertThat(s.get("text")).contains(span));
        for(var segment:segments) if(segment.containsKey("quoteRef"))
            assertThat(refs.values().get("comment-1:"+segment.get("quoteRef")).text()).isEqualTo(segment.get("text").strip());
    }
    @Test void inlineTernariesAndCodeFencesKeepTheirQuestionMarksInsideOneReference() {
        String inline="`valA > valB ? true : false`";
        String fence="```js\nreturn a && b\n  ? true\n  : false;\n```";
        for(boolean lines:List.of(false,true)) intact("비교식 "+inline+"도 살펴봐요.\n"+fence+"\n끝이에요.",List.of(inline,fence),lines);
    }
    @Test void pairedDoubleBackticksTildeFencesAndUnclosedFencesArePreserved() {
        String inline="``a ` ? b. c``";
        String fence="~~~js\r\nreturn x ? y : z;\r\n~~~~";
        intact(inline+"\n"+fence+"\n다음 문장이에요.",List.of(inline,fence),true);
        String unfinished="```js\nreturn x ? y : z;\n마지막 줄";
        intact("앞의 설명.\n"+unfinished,List.of(unfinished),true);
    }
    @Test void ordinarySentencesStillSplitAndUnmatchedInlineTickDoesNotSwallowTheRest() {
        var input=new EvaluationInput(new DocumentInfo("https://example.org","일반 글"),
            List.of(new Passage("section-1","p","첫 문장이에요. 다음 문장이에요. ` 짝이 없는 표시예요. 마지막 문장이에요.")),List.of());
        var refs=new GeminiQuoteReferences(input);
        assertThat(refs.values().values().stream().filter(r->!r.text().equals(input.passages().get(0).text())).toList()).hasSizeGreaterThan(1);
    }
    @Test void codeBlockDoesNotCollapseItsSurroundingExplanationIntoOneReference() {
        String code="```js\nreturn x ? y : z;\n```";
        var input=new EvaluationInput(new DocumentInfo("https://example.org","예시"),
            List.of(new Passage("section-1","p","입력:\n"+code+"\n원하는 결과:\n괄호를 유지한다.")),List.of());
        var refs=new GeminiQuoteReferences(input);
        assertThat(refs.values()).containsEntry("section-1:s1",new GeminiQuoteReferences.Reference("section-1","입력:"));
        assertThat(refs.values()).containsEntry("section-1:s2",new GeminiQuoteReferences.Reference("section-1",code));
        assertThat(refs.values()).containsEntry("section-1:s3",new GeminiQuoteReferences.Reference("section-1","원하는 결과:\n괄호를 유지한다."));
    }
}
