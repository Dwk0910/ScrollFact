package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class SourceAuthorsResearchTest {
    @Test void onlyCarriesKnownSourceAuthorsAndNeverInfersMissingOnes() throws Exception {
        var m=new ObjectMapper();var source=m.readTree("""
        {"passages":[{"id":"comment-1","text":"someone said"},{"id":"comment-2","text":"quotedname"}],"sourceAuthors":{"comment-1":"original-user","comment-2":""},"expected":"secret"}
        """);
        var passages=new ArrayList<Passage>();for(var p:source.path("passages"))passages.add(m.treeToValue(p,Passage.class));
        assertThat(SourceAuthorsResearch.input(source,passages)).containsExactlyEntriesOf(Map.of("comment-1","original-user"));
        assertThat(SourceAuthorsResearch.input(m.createObjectNode(),passages)).isEmpty();
        assertThatThrownBy(()->SourceAuthorsResearch.input(m.readTree("{\"sourceAuthors\":{\"unknown\":\"a\"}}"),passages)).isInstanceOf(ReaderValidationFailure.class);
    }
}
