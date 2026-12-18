package org.onamhs.scrollfact.analysis;

import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.*;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class DefinitionListContextTest {
    private static ParsedPage parse(String html) {
        return new HtmlParser().parseOriginal("<article>"+html+"</article>","https://example.org/guide");
    }

    @Test void repeatedDescriptionsKeepTheirOwnTermsWithoutChangingTextSelectorsOrOtherContext() {
        String html="""
            <article><h2>Options</h2><p>Introduction.</p><dl>
            <dt>Write to current folder</dt><dd><p>If present, overwrite.</p></dd>
            <dt>Write to original folder</dt><dd><p>If present, overwrite.</p></dd></dl>
            <ul><li>Other condition <a href='https://example.net/reference'>reference</a></li></ul>
            <table><tr><th>Type</th><td>Limit</td></tr></table></article>
            """;
        var page=new HtmlParser().parseOriginal(html,"https://example.org/guide");
        assertThat(page.passages()).extracting(Passage::text).containsExactly("Introduction.",
            "Write to current folder","If present, overwrite.","Write to original folder","If present, overwrite.",
            "Other condition reference","Type","Limit");
        assertThat(page.passages().get(2).selector()).isEqualTo("html > body > article > dl > dd:nth-of-type(1) > p");
        assertThat(page.passages().get(4).selector()).isEqualTo("html > body > article > dl > dd:nth-of-type(2) > p");
        assertThat(page.context().definitionLists()).containsExactly(new SourceDefinitionList("definition-list-1",List.of(
            new SourceDefinition(List.of("section-2"),List.of("section-3")),
            new SourceDefinition(List.of("section-4"),List.of("section-5")))));
        assertThat(page.context().headings().get("section-5")).containsExactly("Options");
        assertThat(page.context().lists().get(0).sourceIds()).containsExactly("section-6");
        assertThat(page.context().tables().get(0).sourceIds()).containsExactly("section-7","section-8");
        assertThat(page.sourceUrls()).containsExactly("https://example.net/reference");
        var dom=Jsoup.parse(html);String before=dom.outerHtml();
        assertThat(DefinitionListContext.extract(dom,page.passages(),List.of())).isEqualTo(page.context().definitionLists());
        assertThat(dom.outerHtml()).isEqualTo(before);
    }

    @Test void multipleTermsAndDescriptionsFormOneAuthoredGroupWithAllParagraphs() {
        var page=parse("""
            <dl><dt>First name</dt><dt>Alias</dt><dd><p>First detail.</p><p>Second detail.</p></dd>
            <dd>Alternative detail.</dd><dt>Next name</dt><dd>Next detail.</dd></dl>
            """);
        assertThat(page.context().definitionLists().get(0).entries()).containsExactly(
            new SourceDefinition(List.of("section-1","section-2"),List.of("section-3","section-4","section-5")),
            new SourceDefinition(List.of("section-6"),List.of("section-7")));
    }

    @Test void divGroupsAndSplitParagraphsKeepTheirOwnBoundaries() {
        var page=parse("<dl><div><dt>First</dt><dd>Detail one.<br><br>Detail two.</dd></div>"
            +"<div><dt>Second</dt><dd>Separate detail.</dd></div></dl>");
        assertThat(page.context().definitionLists().get(0).entries()).containsExactly(
            new SourceDefinition(List.of("section-1"),List.of("section-2","section-3")),
            new SourceDefinition(List.of("section-4"),List.of("section-5")));
        assertThat(page.passages().get(1).selector()).contains("::sf-paragraph(");
        assertThat(page.passages()).extracting(Passage::text).containsExactly("First","Detail one.","Detail two.","Second","Separate detail.");
    }

    @Test void nestedListsNeverDonateTheirDescriptionsToTheOuterTerm() {
        var page=parse("<dl><dt>Outer</dt><dd><p>Outer before.</p><dl><dt>Inner</dt><dd>Inner limit.</dd></dl>"
            +"<p>Outer after.</p></dd></dl>");
        assertThat(page.context().definitionLists()).containsExactly(
            new SourceDefinitionList("definition-list-1",List.of(new SourceDefinition(List.of("section-1"),List.of("section-2","section-5")))),
            new SourceDefinitionList("definition-list-2",List.of(new SourceDefinition(List.of("section-3"),List.of("section-4")))));
        var onlyNested=parse("<dl><dt>Outer</dt><dd><dl><dt>Inner</dt><dd>Inner only.</dd></dl></dd></dl>");
        assertThat(onlyNested.context().definitionLists()).containsExactly(
            new SourceDefinitionList("definition-list-1",List.of(new SourceDefinition(List.of("section-2"),List.of("section-3")))));
    }

    @Test void incompleteHiddenAndInterruptedGroupsDoNotInventPairs() {
        for(String html:List.of(
            "<dl><dd>Orphan description.</dd><dt>Trailing term</dt></dl>",
            "<dl><dt>Term</dt><div><dd>Separate orphan.</dd></div></dl>",
            "<dl><div><dt>Term</dt></div><div><dd>Separate orphan.</dd></div></dl>",
            "<dl><dt>Term</dt>Unrelated direct text<dd>Description.</dd></dl>",
            "<dl><dt>Term</dt><p>Interruption.</p><dd>Description.</dd></dl>",
            "<dl><dt>Term</dt><dt hidden>Missing alias</dt><dd>Description.</dd></dl>",
            "<dl><dt>Term</dt><dd></dd><dd>Another description.</dd></dl>",
            "<dl><dt hidden>Hidden term</dt><dd>Visible description.</dd></dl>")) {
            // Retain the supplied DOM structure rather than letting an HTML repair change the case.
            var page=new HtmlParser().parseOriginal("<!--scrollfact-dom-v1--><article>"+html+"</article>","https://example.org/guide");
            assertThat(page.context().definitionLists()).as(html).isEmpty();
        }
    }

    @Test void orphanNodesDoNotDiscardIndependentCompleteGroups() {
        var page=parse("<dl><dd>Leading orphan.</dd><dt>Valid</dt><dd>Complete.</dd><dt>Trailing orphan</dt></dl>");
        assertThat(page.context().definitionLists().get(0).entries()).containsExactly(
            new SourceDefinition(List.of("section-2"),List.of("section-3")));
    }

    @Test void projectionRetainsOnlyWholeGroupsAndDoesNotNarrowAnEntry() {
        var page=parse("<dl><dt>Term</dt><dt>Alias</dt><dd><p>Detail one.</p><p>Detail two.</p></dd>"
            +"<dt>Other</dt><dd>Other detail.</dd></dl>");
        assertThat(page.context().forSourceIds(Set.of("section-1","section-3","section-4")).definitionLists()).isEmpty();
        assertThat(page.context().forSourceIds(Set.of("section-1","section-2","section-3")).definitionLists()).isEmpty();
        assertThat(page.context().forSourceIds(Set.of("section-1","section-2","section-3","section-5","section-6")).definitionLists())
            .containsExactly(new SourceDefinitionList("definition-list-1",List.of(new SourceDefinition(List.of("section-5"),List.of("section-6")))));
        assertThat(page.context().forSourceIds(Set.of("section-1","section-2","section-3","section-4")).definitionLists().get(0).entries())
            .containsExactly(new SourceDefinition(List.of("section-1","section-2"),List.of("section-3","section-4")));
    }

    @Test void legacyContextsStayCompatibleAndDefinitionMetadataIsImmutable() throws Exception {
        var mapper=new ObjectMapper();
        var old=mapper.readValue("{}",DocumentContext.class);
        assertThat(old.definitionLists()).isEmpty();
        assertThat(mapper.valueToTree(old).has("definitionLists")).isFalse();
        var legacyConstructor=new DocumentContext("",Map.of(),List.of(),List.of(),Map.of(),Map.of(),List.of(),List.of(),List.of());
        assertThat(legacyConstructor.definitionLists()).isEmpty();
        var terms=new ArrayList<>(List.of("s1"));var descriptions=new ArrayList<>(List.of("s2"));
        var entries=new ArrayList<>(List.of(new SourceDefinition(terms,descriptions)));
        var lists=new ArrayList<>(List.of(new SourceDefinitionList("d1",entries)));
        var context=new DocumentContext("",Map.of(),List.of(),List.of(),Map.of(),Map.of(),List.of(),List.of(),List.of(),lists);
        terms.clear();descriptions.clear();entries.clear();lists.clear();
        assertThat(context.definitionLists().get(0).entries().get(0).termSourceIds()).containsExactly("s1");
        assertThatThrownBy(()->context.definitionLists().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(()->context.definitionLists().get(0).entries().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(()->context.definitionLists().get(0).entries().get(0).descriptionSourceIds().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(mapper.readValue(mapper.writeValueAsString(context),DocumentContext.class)).isEqualTo(context);
    }

    @Test void definitionOnlyContextReachesBothGeminiInputPathsWithoutSelectors() throws Exception {
        var page=parse("<dl><dt>Term</dt><dd>Description.</dd></dl>");
        assertThat(page.context().headings()).isEmpty();
        var input=new EvaluationInput(new DocumentInfo("https://example.org/guide","Definitions"),
            page.passages(),List.of(),List.of(),p->{},page.context());
        var mapper=new ObjectMapper();
        var caller=mock(GeminiCaller.class);
        var narrative=new GeminiNarrativeReader("test","test-model",GeminiReader.endpoint("test-model"),mapper,caller);
        var narrativeRequest=mapper.readTree(narrative.request(input));
        var narrativeData=mapper.readTree(narrativeRequest.at("/contents/0/parts/0/text").asText());
        assertThat(narrativeData.at("/context/definitionLists/0/entries/0/termSourceIds/0").asText()).isEqualTo("section-1");
        assertThat(narrativeData.toString()).doesNotContain("selector","html >");

        // Capture the actual request path without using a live model or network server.
        doThrow(new IllegalStateException("captured-only")).when(caller)
            .callWithLessons(anyString(),anyString(),any(URI.class),any(byte[].class),any(),any());
        var reader=new GeminiReader("test","test-model",GeminiReader.endpoint("test-model"),mapper,caller);
        assertThatThrownBy(()->reader.analyze(input)).isInstanceOf(IllegalStateException.class).hasMessage("captured-only");
        var payload=ArgumentCaptor.forClass(byte[].class);
        verify(caller).callWithLessons(anyString(),anyString(),any(URI.class),payload.capture(),any(),any());
        var readerData=mapper.readTree(mapper.readTree(payload.getValue()).at("/contents/0/parts/0/text").asText());
        assertThat(readerData.at("/context/definitionLists")).isEqualTo(narrativeData.at("/context/definitionLists"));
        assertThat(readerData.toString()).doesNotContain("selector","html >");
    }
}
