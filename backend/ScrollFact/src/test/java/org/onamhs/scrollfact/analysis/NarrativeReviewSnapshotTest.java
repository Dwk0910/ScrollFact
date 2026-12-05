package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class NarrativeReviewSnapshotTest {
    final ObjectMapper m=new ObjectMapper();
    JsonNode original()throws Exception{return m.readTree(getClass().getResourceAsStream("/quality/r2-b154-repair-scope.json"));}
    List<Passage> passages(JsonNode in)throws Exception {
        var result=new ArrayList<Passage>();for(var p:in.path("passages"))result.add(m.treeToValue(p,Passage.class));return result;
    }
    @Test void unchangedSnapshotWorksAndFieldOrderDoesNotMatter()throws Exception {
        var in=original();var ps=passages(in);var bound=NarrativeReviewSnapshot.bind(in,ps);
        assertThat(in.has("reviewSnapshot")).isFalse();NarrativeEditResearch.schema(bound,ps);NarrativeEditResearch.input(bound,ps);
        assertThat(NarrativeEditResearch.apply(m.readTree("{\"edits\":[]}"),bound,ps)).isEqualTo(in.path("draft"));
        var reordered=m.createObjectNode();var keys=new ArrayList<String>();bound.fieldNames().forEachRemaining(keys::add);Collections.reverse(keys);
        for(var k:keys)reordered.set(k,bound.get(k));NarrativeReviewSnapshot.verify(reordered,ps);
        assertThatThrownBy(()->NarrativeReviewSnapshot.bind(bound,ps)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void changedDraftCannotBuildRequestOrApplyEvenAnEmptyEdit()throws Exception {
        var in=original();var ps=passages(in);var bound=NarrativeReviewSnapshot.bind(in,ps);
        ((ObjectNode)bound.at("/draft/reading-unit-5/paragraphs/0")).put("text","수정된 해설");
        assertThatThrownBy(()->NarrativeEditResearch.schema(bound,ps)).isInstanceOfSatisfying(ReaderValidationFailure.class,e->assertThat(e.reason).isEqualTo("REVIEW_SNAPSHOT_STALE"));
        assertThatThrownBy(()->NarrativeEditResearch.input(bound,ps)).isInstanceOf(ReaderValidationFailure.class);
        assertThatThrownBy(()->NarrativeEditResearch.apply(m.readTree("{\"edits\":[]}"),bound,ps)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void changesToSourcesDiagnosticsAndContextInvalidateReview()throws Exception {
        var in=original();var ps=passages(in);var bound=NarrativeReviewSnapshot.bind(in,ps);
        var changed=new ArrayList<>(ps);var first=changed.get(0);changed.set(0,new Passage(first.id(),first.selector(),first.text()+" revised"));
        assertThatThrownBy(()->NarrativeReviewSnapshot.verify(bound,changed)).isInstanceOf(ReaderValidationFailure.class);
        var gap=bound.deepCopy();((ObjectNode)gap.at("/questionGaps/0")).put("sourceAnswer","다른 판단");
        assertThatThrownBy(()->NarrativeReviewSnapshot.verify(gap,ps)).isInstanceOf(ReaderValidationFailure.class);
        var context=bound.deepCopy();((ObjectNode)context).putObject("context").put("publishedAt","changed");
        assertThatThrownBy(()->NarrativeReviewSnapshot.verify(context,ps)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void savedProviderEditsApplyOnlyToTheirReviewedRevision()throws Exception {
        var in=original();var ps=passages(in);var bound=NarrativeReviewSnapshot.bind(in,ps);
        var response=m.readTree(getClass().getResourceAsStream("/quality/r2-b155-edit-response.json"));
        var repaired=NarrativeEditResearch.apply(NarrativeEditReferences.restore(response,ps),bound,ps);
        assertThat(repaired.at("/reading-unit-5/paragraphs/0/text").asText()).contains("가능하다면");
        assertThat(repaired.at("/reading-unit-6/paragraphs/1/text").asText()).contains("여러 릴리스 동안 공존");
        assertThat(m.valueToTree(NarrativeEditResearch.input(bound,ps)).has("reviewSnapshot")).isFalse();
        var after=(ObjectNode)bound.deepCopy();after.set("draft",repaired);
        assertThatThrownBy(()->NarrativeEditResearch.schema(after,ps)).isInstanceOfSatisfying(ReaderValidationFailure.class,e->assertThat(e.reason).isEqualTo("REVIEW_SNAPSHOT_STALE"));
        assertThatThrownBy(()->NarrativeEditResearch.apply(NarrativeEditReferences.restore(response,ps),after,ps)).isInstanceOf(ReaderValidationFailure.class);
        // Binding a review is explicit; applying edits does not silently rebind it.
        assertThat(after.path("reviewSnapshot")).isEqualTo(bound.path("reviewSnapshot"));
    }
    @Test void missingRequiredStampAndUnknownVersionAreRejected()throws Exception {
        var in=(ObjectNode)original();var ps=passages(in);in.put("reviewSnapshotRequired",true);
        assertThatThrownBy(()->NarrativeEditResearch.schema(in,ps)).isInstanceOf(ReaderValidationFailure.class);
        var bound=NarrativeReviewSnapshot.bind(in,ps);((ObjectNode)bound.path("reviewSnapshot")).put("version",2);
        assertThatThrownBy(()->NarrativeReviewSnapshot.verify(bound,ps)).isInstanceOf(ReaderValidationFailure.class);
    }
}
