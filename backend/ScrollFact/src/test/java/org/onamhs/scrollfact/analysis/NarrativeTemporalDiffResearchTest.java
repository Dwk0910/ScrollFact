package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class NarrativeTemporalDiffResearchTest {
    final ObjectMapper m=new ObjectMapper();
    JsonNode draft(String text)throws Exception {
        var d=m.readTree("{\"u1\":{\"paragraphs\":[{\"sourceIds\":[\"s1\"],\"text\":\"\"},{\"sourceIds\":[\"s2\"],\"text\":\"올해 2일 행사예요.\"}]}}");
        ((ObjectNode)d.at("/u1/paragraphs/0")).put("text",text);return d;
    }
    @Test void anotherParagraphCannotHideRemovedPeriodAndInputsStayUnchanged()throws Exception {
        var before=draft("올해 집계한 결과예요.");var after=draft("2일 집계한 결과예요.");
        var saved=before.deepCopy();var output=NarrativeTemporalDiffResearch.report(before,after,m);
        assertThat(output.at("/paragraphChanges/0/removed")).isEqualTo(m.readTree("[\"올해\"]"));
        assertThat(output.at("/paragraphChanges/0/added")).isEqualTo(m.readTree("[\"2일\"]"));
        assertThat(output.path("changedParagraphCount").asInt()).isEqualTo(1);
        assertThat(output.path("assessment").asText()).isEqualTo("literal_changes_not_semantic_verdict");
        assertThat(before).isEqualTo(saved);
    }
    @Test void formattingIsIgnoredButParaphrasesAreOnlyFlaggedAndAlignmentMustMatch()throws Exception {
        assertThat(NarrativeTemporalDiffResearch.report(draft("3 개월"),draft("**3개월**"),m).path("paragraphChanges")).isEmpty();
        assertThat(NarrativeTemporalDiffResearch.report(draft("3개월"),draft("세 달"),m).path("changedParagraphCount").asInt()).isEqualTo(1);
        var after=draft("3개월");((ObjectNode)after.at("/u1/paragraphs/0")).set("sourceIds",m.readTree("[\"different\"]"));
        assertThatThrownBy(()->NarrativeTemporalDiffResearch.report(draft("3개월"),after,m)).isInstanceOf(IllegalArgumentException.class);
    }
}
