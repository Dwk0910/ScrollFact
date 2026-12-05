package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class ReadingRelationsResearchTest {
    @Test void retainsExplicitStructureWithoutLeakingAnnotations() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"q","text":"조건?"},{"id":"a","text":"예약 필요"},{"id":"b","text":"예외"}],
         "controlledRegions":[{"kind":"explicit_controlled_region","controlSourceId":"q","sourceIds":["a","b"],"targetDomId":"PRIVATE","expected":"SECRET"}],
         "draft":"SECRET"}
        """);
        var before=input.deepCopy();var clean=ReadingRelationsResearch.input(input,m);
        assertThat(clean.toString()).doesNotContain("SECRET","PRIVATE","targetDomId","expected","draft");
        assertThat(clean.at("/controlledRegions/0/sourceIds")).isEqualTo(m.readTree("[\"a\",\"b\"]"));
        assertThat(ReadingRelationsResearch.input(clean,m)).isEqualTo(clean);
        assertThat(ReadingRelationReferences.input(input,m,true)).isEqualTo(clean);
        assertThat(input).isEqualTo(before);
        ((ArrayNode)input.at("/controlledRegions/0/sourceIds")).add("outside");
        assertThatThrownBy(()->ReadingRelationsResearch.input(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void preservesOwnedQuoteContextWithoutInferringQuotedSpeakerOrLeakingGold() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"c","text":"> 유지하자\\n그 말에는 반대한다."}],
         "context":{"sourceAuthors":{"c":"respondent","outside":"not sent"},
         "quotations":[{"sourceId":"c","text":"유지하자","author":"guessed","expected":"SECRET"},
         {"sourceId":"outside","text":"not sent"}],"gold":"SECRET"}}
        """);
        var before=input.deepCopy();var clean=ReadingRelationsResearch.input(input,m);
        assertThat(clean.at("/context/sourceAuthors/c").asText()).isEqualTo("respondent");
        assertThat(clean.at("/context/quotations")).hasSize(1);
        assertThat(clean.toString()).doesNotContain("guessed","SECRET","outside","not sent");
        assertThat(ReadingRelationsResearch.input(clean,m)).isEqualTo(clean);
        assertThat(ReadingRelationReferences.input(input,m,false,true).path("context")).isEqualTo(clean.path("context"));
        assertThat(input).isEqualTo(before);
        ((ObjectNode)input.at("/context/quotations/0")).put("text","원문에 없는 인용");
        assertThatThrownBy(()->ReadingRelationsResearch.input(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void rejectsSelfReferencesAndOverlappingControlledRegions() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"q","text":"조건?"},{"id":"a","text":"예약 필요"}],
         "controlledRegions":[{"kind":"explicit_controlled_region","controlSourceId":"q","sourceIds":["q"]}]}
        """);
        assertThatThrownBy(()->ReadingRelationsResearch.input(input,m)).isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)input.at("/controlledRegions/0")).set("sourceIds",m.readTree("[\"a\"]"));
        ((ArrayNode)input.path("controlledRegions")).add(input.path("controlledRegions").get(0).deepCopy());
        assertThatThrownBy(()->ReadingRelationsResearch.input(input,m)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void planInputExcludesExpectedRelationshipsAndEarlierDrafts() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"s1","text":"원문","note":"정답힌트"}],"expected":"정답힌트","draft":"기존해설"}
        """);
        assertThat(ReadingRelationsResearch.input(input,m).toString()).doesNotContain("정답힌트","기존해설","note","expected");
    }
    @Test void refusesUnanchoredOrDuplicateRelationsWithoutClaimingCorrectInterpretation() throws Exception {
        var m=new ObjectMapper();var input=m.readTree("""
        {"passages":[{"id":"s1","text":"본인 확인은 필요할 수 있다. 공개 게시는 별개다."}]}
        """);var output=m.readTree("""
        {"relations":[{"kind":"contrast","left":{"sourceId":"s1","quote":"본인 확인은 필요할 수 있다."},"right":{"sourceId":"s1","quote":"공개 게시는 별개다."}}]}
        """);
        assertThat(ReadingRelationsResearch.validate(output,input)).hasSize(1);
        var wrong=output.deepCopy();((ObjectNode)wrong.at("/relations/0/right")).put("quote","공개 게시도 필요하다.");
        assertThatThrownBy(()->ReadingRelationsResearch.validate(wrong,input)).isInstanceOf(ReaderValidationFailure.class);
        ((ArrayNode)output.path("relations")).add(output.path("relations").get(0).deepCopy());
        assertThatThrownBy(()->ReadingRelationsResearch.validate(output,input)).isInstanceOf(ReaderValidationFailure.class);
    }
}
