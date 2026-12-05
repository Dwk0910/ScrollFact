package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class NarrativeContextTest {
    @Test void sectionAndQuotedHeadingsDoNotEscapeTheirOwningContent() {
        var page=new HtmlParser().parseOriginal("""
            <h2>전체 안내</h2>
            <section><h3>예약한 경우</h3><p>연장할 수 없습니다.</p></section>
            <section><p>독립 안내입니다.</p></section>
            <p>전체 안내의 후속 설명입니다.</p>
            <blockquote><h3>다른 사람의 주장</h3><p>인용된 설명입니다.</p></blockquote>
            <p>작성자의 후속 설명입니다.</p>
            ""","https://example.org/guide");
        var headings=page.context().headings();
        assertThat(headings.get("section-1")).containsExactly("전체 안내","예약한 경우");
        assertThat(headings.get("section-2")).containsExactly("전체 안내");
        assertThat(headings.get("section-3")).containsExactly("전체 안내");
        assertThat(headings.get("section-4")).containsExactly("전체 안내","다른 사람의 주장");
        assertThat(headings.get("section-5")).containsExactly("전체 안내");
    }
    @Test void layoutWrappersStillAllowHeadingToDescribeFollowingSiblingProse() {
        var page=new HtmlParser().parseOriginal("<article><div><h2>적용 조건</h2></div><div><p>회원에게 적용합니다.</p></div><div><h3>예외</h3></div><p>예약 시 제외합니다.</p></article>","https://example.org/guide");
        assertThat(page.context().headings().get("section-1")).containsExactly("적용 조건");
        assertThat(page.context().headings().get("section-2")).containsExactly("적용 조건","예외");
    }
    @Test void preservesBodyAnchorsWhileRetainingHeadingHierarchyAndPublicationMetadata() {
        String html="<html><head><meta property='article:published_time' content='2024-07-19T10:00:00+09:00'></head><body><nav><h2>메뉴</h2></nav><article><h1>제목</h1><p>소개</p><h2>변경 예정</h2><p>내용</p><div><h3>제거 대상</h3><p>플러그인</p></div><h2>기대 동작</h2><p>원하는 동작</p><aside><h2>광고</h2></aside><p>후속 내용</p></article></body></html>";
        var page=new HtmlParser().parse(html,"https://example.com");
        assertThat(page.passages()).extracting(Passage::text).containsExactly("소개","내용","플러그인","원하는 동작","후속 내용");
        assertThat(page.passages().get(1).selector()).isEqualTo("html > body > article > p:nth-of-type(2)");
        assertThat(page.context().publishedAt()).isEqualTo("2024-07-19T10:00:00+09:00");
        assertThat(page.context().headings()).doesNotContainKey("section-1");
        assertThat(page.context().headings().get("section-3")).containsExactly("변경 예정","제거 대상");
        assertThat(page.context().headings().get("section-5")).containsExactly("기대 동작");
    }
    @Test void doesNotMistakeModifiedOrCommentDatesForPublication() {
        var page=new HtmlParser().parse("<head><meta property='article:modified_time' content='2026-12-03'></head><body><article><p>본문</p><time datetime='2025-01-01'>수정일</time></article><div class='comments'><time datetime='2026-12-02'>댓글 작성일</time></div></body>","https://example.com");
        assertThat(page.context().publishedAt()).isEmpty();
    }
    @Test void headingsFollowDirectTextSegmentsWithoutChangingParagraphSelectors() {
        var page=new HtmlParser().parse("<article><h2>첫 절</h2>앞 내용<br><br>조건<h2>다음 절</h2>뒷 내용</article>","https://example.com");
        assertThat(page.passages()).extracting(Passage::text).containsExactly("앞 내용","조건","뒷 내용");
        assertThat(page.context().headings().get("section-1")).containsExactly("첫 절");
        assertThat(page.context().headings().get("section-2")).containsExactly("첫 절");
        assertThat(page.context().headings().get("section-3")).containsExactly("다음 절");
        assertThat(page.passages().get(2).selector()).contains("::sf-paragraph(");
    }
    @Test void textOnlyNarrativeDoesNotSendCommentQuotationMetadata() throws Exception {
        var context = new DocumentContext("", Map.of("s1",List.of("본문"),"comment-1",List.of("댓글")), List.of(),
            List.of(new SourceQuotation("s1","본문 인용"), new SourceQuotation("comment-1","전송하지 않을 댓글")));
        var input = new EvaluationInput(new DocumentInfo("https://example.com","기록"),
            List.of(new Passage("s1","#original","본문 인용"),new Passage("comment-1","#comment","전송하지 않을 댓글")),
            List.of(),List.of(),p->{},context);
        var mapper = new ObjectMapper();
        var reader = new GeminiNarrativeReader("test","gemini-3-test",GeminiReader.endpoint("gemini-3-test"),mapper,
            new GeminiCaller(new GeminiCallPolicy(2,4,1000,2000,1000,0,100000,1)));
        var request = mapper.readTree(reader.request(input));
        var data = mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        assertThat(data.at("/context/quotations")).hasSize(1);
        assertThat(data.at("/context/quotations/0/sourceId").asText()).isEqualTo("s1");
        assertThat(data.toString()).doesNotContain("comment-1", "전송하지 않을 댓글", "#original");
        assertThat(context.quotations()).hasSize(2);
    }
    @Test void narrativeRequestIncludesImmutableContextButLegacyEvaluatorSerializationDoesNot() throws Exception {
        var headings=new LinkedHashMap<String,List<String>>();var list=new ArrayList<>(List.of("관찰 조건"));headings.put("s1",list);
        var context=new DocumentContext("2024-01-01",headings);list.clear();headings.clear();
        var input=new EvaluationInput(new DocumentInfo("https://example.com","기록"),List.of(new Passage("s1","#original","관찰")),List.of(),List.of(),p->{},context);
        var mapper=new ObjectMapper();
        assertThat(mapper.valueToTree(input).has("context")).isFalse();
        var reader=new GeminiNarrativeReader("test","gemini-3-test",GeminiReader.endpoint("gemini-3-test"),mapper,new GeminiCaller(new GeminiCallPolicy(2,4,1000,2000,1000,0,100000,1)));
        var request=mapper.readTree(reader.request(input));var data=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        assertThat(data.at("/context/publishedAt").asText()).isEqualTo("2024-01-01");
        assertThat(data.at("/context/headings/s1/0").asText()).isEqualTo("관찰 조건");
        assertThat(data.toString()).doesNotContain("#original");
    }
}
