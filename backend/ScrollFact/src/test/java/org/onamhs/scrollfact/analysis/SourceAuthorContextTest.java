package org.onamhs.scrollfact.analysis;

import java.util.*;
import java.net.URI;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class SourceAuthorContextTest {
    @Test void scopedMicrodataNamesReachNarrativeWithoutBorrowingGlobalOrQuotedAuthors() throws Exception {
        var doc=Jsoup.parse("""
          <head><meta name='author' content='Global publisher'></head><body>
          <article><meta itemprop='author' content='Article team'><p id='a'>첫 글</p></article>
          <article><span itemprop='author' itemscope itemtype='https://schema.org/Person'>
            <meta itemprop='alternateName name' content='Local writer'></span>
            <blockquote><meta itemprop='author' content='Quoted writer'></blockquote><p id='b'>둘째 글</p>
            <div data-comment-id='1'><meta itemprop='author' content='Reply writer'><p id='c'>댓글</p></div>
          </article>
          <article><meta itemprop='author' hidden content='Hidden writer'><p id='d'>작성자 없음</p></article>
          <article><meta itemprop='author' content='One'><a rel='author'>Two</a><p id='e'>공저</p></article>
          <article><div itemprop='author' content='Not a metadata value'></div><p id='f'>이름 없음</p></article>
          </body>
          """);
        var body=List.of(new Passage("a","#a","첫 글"),new Passage("b","#b","둘째 글"),
            new Passage("d","#d","작성자 없음"),new Passage("e","#e","공저"),new Passage("f","#f","이름 없음"));
        var comments=List.of(new Passage("comment-1","#c","댓글"));
        var authors=SourceAuthorContext.extract(doc,body,comments);
        assertThat(authors).containsExactlyInAnyOrderEntriesOf(Map.of("a","Article team","b","Local writer","comment-1","Reply writer"));
        var mapper=new ObjectMapper();var all=new ArrayList<>(body);all.addAll(comments);
        var input=new EvaluationInput(new DocumentInfo("https://example.org","글"),all,List.of(),List.of(),p->{},
            new DocumentContext("",Map.of(),List.of(),List.of(),authors));
        var reader=new GeminiNarrativeReader("unused","gemini-3-test",URI.create("https://example.org"),mapper,null);
        var request=mapper.readTree(reader.request(input));
        var data=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        assertThat(data.at("/context/sourceAuthors/a").asText()).isEqualTo("Article team");
        assertThat(data.at("/context/sourceAuthors/b").asText()).isEqualTo("Local writer");
        assertThat(data.toString()).doesNotContain("Reply writer","Quoted writer","Global publisher","Hidden writer");
    }
    @Test void authorMustBeAWholeMetadataToken() {
        var doc=Jsoup.parse("""
          <article><span itemprop='review-author'>Wrong</span><p id='a'>본문</p></article>
          <article><a rel='not-author'>Wrong</a><p id='b'>본문</p></article>
          <article><span itemprop='creator author'>Right</span><p id='c'>본문</p></article>
          <article><a rel='nofollow AUTHOR'>Rel author</a><p id='d'>본문</p></article>
          """);
        assertThat(SourceAuthorContext.extract(doc,List.of(new Passage("a","#a","본문"),
            new Passage("b","#b","본문"),new Passage("c","#c","본문"),new Passage("d","#d","본문")),List.of()))
            .containsExactlyInAnyOrderEntriesOf(Map.of("c","Right","d","Rel author"));
    }
    @Test void embeddedWorksAuthorsDoNotBecomeArticleAuthors() {
        var doc=Jsoup.parse("""
          <article itemscope itemtype='https://schema.org/Article'>
            <div itemscope itemtype='https://schema.org/Book'><span itemprop='author'>Book writer</span></div>
            <p id='a'>이 책을 소개합니다.</p>
          </article>
          <article itemscope itemtype='https://schema.org/Article'>
            <span itemprop='author' itemscope itemtype='https://schema.org/Person'><b itemprop='name'>Article writer</b></span>
            <div itemscope itemtype='https://schema.org/Book'><span itemprop='author'>Other writer</span></div>
            <p id='b'>본문</p>
          </article>
          """);
        assertThat(SourceAuthorContext.extract(doc,List.of(new Passage("a","#a","이 책을 소개합니다."),
            new Passage("b","#b","본문")),List.of())).containsExactlyEntriesOf(Map.of("b","Article writer"));
    }
    @Test void isolatesArticleNestedRepliesAndQuotedBylines() {
        var doc=Jsoup.parse("""
          <article><a rel='author'>기사 작성자</a><p id='body'>본문</p>
          <div data-comment-id='1'><span itemprop='author'><span itemprop='name'>Alice</span></span>
            <div id='first'><blockquote><span itemprop='author'>Quoted</span>남의 말</blockquote>반대해요</div>
            <div data-comment-id='2'><b data-comment-author='Bob'></b><p id='reply'>답변</p></div>
          </div>
          <div data-comment-id='3'><p id='unknown'>작성자 표시 없음</p></div></article>
          """);
        var authors=SourceAuthorContext.extract(doc,List.of(new Passage("p1","#body","본문")),List.of(
            new Passage("comment-1","#first","남의 말 반대해요"),new Passage("comment-2","#reply","답변"),
            new Passage("comment-3","#unknown","작성자 표시 없음")));
        assertThat(authors).containsExactlyInAnyOrderEntriesOf(Map.of("p1","기사 작성자","comment-1","Alice","comment-2","Bob"));
        assertThatThrownBy(()->authors.clear()).isInstanceOf(UnsupportedOperationException.class);
    }
    @Test void excludesHiddenAmbiguousAndGlobalNames() {
        var doc=Jsoup.parse("""
          <a rel='author'>Global</a>
          <article><a rel='author' hidden>Hidden</a><aside><a rel='author'>추천 글 작성자</a></aside><p id='one'>본문</p></article>
          <article><a rel='author'>A</a><a rel='author'>B</a><p id='two'>공저</p></article>
          <article><span itemprop='author'>C<span hidden>Invisible</span></span><p id='three'>본문</p></article>
          """);
        assertThat(SourceAuthorContext.extract(doc,List.of(new Passage("p1","#one","본문"),
            new Passage("p2","#two","공저"),new Passage("p3","#three","본문")),List.of()))
            .containsExactlyEntriesOf(Map.of("p3","C"));
    }
    @Test void parserPreservesCommentAuthorAndQuotationTogether() {
        var page=new HtmlParser().parse("""
          <article><p>예약 취소에 관한 글입니다.</p></article>
          <div class='comment'><a rel='author'>writer</a><div class='comment-body'>
          <blockquote>취소 규칙을 없애자.</blockquote>그 주장에는 반대해요.</div></div>
          ""","https://example.org/post");
        assertThat(page.context().sourceAuthors()).containsEntry("comment-1","writer");
        assertThat(page.context().quotations()).contains(new SourceQuotation("comment-1","취소 규칙을 없애자."));
        assertThat(page.comments().get(0).text()).isEqualTo("취소 규칙을 없애자.\n그 주장에는 반대해요.");
    }
    @Test void narrativeRequestKeepsOnlyBodyAuthorsEvenWithoutOtherContext() throws Exception {
        var mapper=new ObjectMapper();
        var context=new DocumentContext("",Map.of(),List.of(),List.of(),Map.of("s1","writer","comment-1","commenter"));
        var input=new EvaluationInput(new DocumentInfo("https://example.org","글"),
            List.of(new Passage("s1","#one","본문"),new Passage("comment-1","#c","댓글")),
            List.of(),List.of(),p->{},context);
        var reader=new GeminiNarrativeReader("unused","gemini-3-test",URI.create("https://example.org"),mapper,null);
        var request=mapper.readTree(reader.request(input));
        var data=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        assertThat(data.at("/context/sourceAuthors/s1").asText()).isEqualTo("writer");
        assertThat(data.toString()).doesNotContain("commenter","comment-1","#one");
        assertThat(context.sourceAuthors()).hasSize(2);
        var old=mapper.readValue("{\"publishedAt\":\"\",\"headings\":{},\"lists\":[],\"quotations\":[]}",DocumentContext.class);
        assertThat(old.sourceAuthors()).isEmpty();
    }
}
