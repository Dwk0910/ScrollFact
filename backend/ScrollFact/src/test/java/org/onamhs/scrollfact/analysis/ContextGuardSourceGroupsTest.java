package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardSourceGroupsTest {
    final ObjectMapper json=new ObjectMapper();
    @Test void readableListsPreserveExactMembersContextAndWholeOriginalRequest()throws Exception {
        var page=new HtmlParser().parseOriginal("<main><h2>Export</h2><p>Export does the following:</p><ul><li>Keeps a local copy.</li><li>Creates a download link.</li></ul><p>Only owners can export.</p></main>","https://example.org/guide");
        var input=new EvaluationInput(new DocumentInfo("https://example.org/guide","Guide"),page.passages(),List.of(),List.of(),p->{},page.context());
        var groups=json.valueToTree(ContextGuardSourceGroups.lists(input));
        assertEquals(1,groups.size());assertEquals("Export does the following:",groups.at("/0/precedingSource/text").asText());
        assertEquals("Keeps a local copy.",groups.at("/0/items/0/0/text").asText());
        assertEquals("Creates a download link.",groups.at("/0/items/1/0/text").asText());
        assertEquals("Export",groups.at("/0/items/0/0/headingPath/0").asText());
        var reviewer=new ContextGuardReviewer("unused","gemini-test",URI.create("https://example.invalid"),json,null,(s,n)->{});
        byte[] request=reviewer.request(input,ContextGuard.unavailable());FailureLessons.verifyPayload(request);
        var data=json.readTree(json.readTree(request).at("/contents/0/parts/0/text").asText());
        assertEquals(groups,data.path("sourceListReadings"));
        assertEquals(page.passages().size()+1,data.path("passages").size());
        assertEquals("Only owners can export.",data.path("passages").get(page.passages().size()).path("text").asText());
    }
    @Test void malformedGroupsDoNotDropOriginalSourcesOrInventText() {
        var passages=List.of(new Passage("a","p","First action."),new Passage("b","p","Second action."));
        for(var items:List.of(List.of(List.of("a")),List.of(List.of("a"),List.of("foreign")))) {
            var context=new DocumentContext("",Map.of(),List.of(new SourceList("g","ul",List.of("a","b"),"","",items)),List.of(),Map.of());
            var input=new EvaluationInput(new DocumentInfo("https://example.org",""),passages,List.of(),List.of(),p->{},context);
            assertTrue(ContextGuardSourceGroups.lists(input).isEmpty());
            assertEquals(2,ContextGuardQuoteReferences.sources(input).size());
        }
    }
}
