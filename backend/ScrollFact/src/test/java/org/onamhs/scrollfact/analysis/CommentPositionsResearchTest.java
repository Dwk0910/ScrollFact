package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class CommentPositionsResearchTest {
    @Test void sourceLinksKeepLocalReferencesWithTheirOwnerAndFullContext() throws Exception {
        var mapper=new ObjectMapper();
        var input=new EvaluationInput(new DocumentInfo("https://example.com","토론"),List.of(
            new Passage("comment-1","#one","대안을 수용해요.\n통합을 선호해요."),
            new Passage("comment-2","#two","새 버전에서만 필요해요.")),List.of());
        var refs=new GeminiQuoteReferences(input,true);
        var result=mapper.readTree("""
            {"commentPositions":{
              "comment-1":[{"positionQuoteRefs":["s1","s2"],"reasonQuoteRefs":[]}],
              "comment-2":[{"positionQuoteRefs":["s1"],"reasonQuoteRefs":[]}]}}
            """);
        var before=result.deepCopy();
        var links=CommentPositionsResearch.sourceLinks(result,input,refs,mapper);
        assertThat(links.at("/positions/0/positionQuotes/0/referenceKey").asText()).isEqualTo("comment-1:s1");
        assertThat(links.at("/positions/1/positionQuotes/0/referenceKey").asText()).isEqualTo("comment-2:s1");
        assertThat(links.at("/positions/1/positionQuotes/0/text").asText()).isEqualTo("새 버전에서만 필요해요.");
        assertThat(links.at("/positions/0/sourceText").asText()).isEqualTo(input.passages().get(0).text());
        assertThat(links.at("/positions/0/sourceSelector").asText()).isEqualTo("#one");
        assertThat(links.at("/positions/0/reasonQuotes").isEmpty()).isTrue();
        assertThat(links.path("semanticQuality").asText()).isEqualTo("not_scored");
        assertThat(mapper.readTree(mapper.writeValueAsBytes(links))).isEqualTo(links);
        assertThat(result).isEqualTo(before);
        for(String invalidRef:List.of("comment-1:s1","s2")) {
            var invalid=before.deepCopy();
            ((ObjectNode)invalid.at("/commentPositions/comment-2/0")).set("positionQuoteRefs",mapper.valueToTree(List.of(invalidRef)));
            assertThatThrownBy(()->CommentPositionsResearch.sourceLinks(invalid,input,refs,mapper)).isInstanceOf(ReaderValidationFailure.class);
        }
    }
    @Test void explicitNoPositionIsAllowedOnlyByResearchOptInAndNeverAllowsMissingComments() throws Exception {
        var mapper=new ObjectMapper();
        var input=new EvaluationInput(new DocumentInfo("https://example.com","토론"),List.of(new Passage("comment-1","#c","감사합니다.")),List.of());
        var empty=mapper.readTree("{\"commentPositions\":{\"comment-1\":[]}}");
        assertThatThrownBy(() -> CommentPositionsResearch.validate(empty,input,true)).isInstanceOf(ReaderValidationFailure.class);
        assertThat(CommentPositionsResearch.validate(empty,input,true,true)).isEqualTo(empty);
        assertThatThrownBy(() -> CommentPositionsResearch.validate(mapper.readTree("{\"commentPositions\":{}}"),input,true,true)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void markupRolesDoNotGuessAuthorshipForRepeatedOrUnmatchedQuotations() {
        var input=new EvaluationInput(new DocumentInfo("https://example.com","토론"),
            List.of(new Passage("comment-1","#c","연장에 반대한다. 저는 이 말에 반대해요.")),List.of(),List.of(),event -> {},
            new DocumentContext("",Map.of(),List.of(),List.of(new SourceQuotation("comment-1","연장에 반대한다."))));
        var roles=CommentPositionsResearch.quoteRoles(input).get("comment-1");
        assertThat(roles.get("s1")).isEqualTo("quoted");
        assertThat(roles.get("s2")).isEqualTo("unmarked");
        assertThat(roles.get("all")).isEqualTo("mixed");
        var repeated=new EvaluationInput(input.document(),List.of(new Passage("comment-1","#c","연장에 반대한다. 연장에 반대한다.")),List.of(),List.of(),event -> {},input.context());
        assertThat(CommentPositionsResearch.quoteRoles(repeated).get("comment-1").get("s1")).isEqualTo("ambiguous");
        var missing=new EvaluationInput(input.document(),input.passages(),List.of(),List.of(),event -> {},
            new DocumentContext("",Map.of(),List.of(),List.of(new SourceQuotation("comment-1","원문에 없는 인용 연장에 반대한다."))));
        assertThat(CommentPositionsResearch.quoteRoles(missing).get("comment-1").get("s1")).isEqualTo("unmarked");
    }
    @Test void preservesMultipleTargetsAndRejectsUnownedOrMissingReasonReferences() throws Exception {
        var mapper=new ObjectMapper();
        var input=new EvaluationInput(new DocumentInfo("https://example.com","토론"),List.of(new Passage("comment-1","#c","이번 취소는 반대지만 규칙은 필요해요.")),List.of());
        var output=mapper.readTree("{\"commentPositions\":{\"comment-1\":[{\"target\":\"이번 취소\",\"position\":\"반대\",\"reason\":\"\",\"qualification\":\"\",\"kind\":\"assessment\",\"positionQuoteRefs\":[\"all\"],\"reasonQuoteRefs\":[]},{\"target\":\"일반 규칙\",\"position\":\"필요\",\"reason\":\"\",\"qualification\":\"\",\"kind\":\"assessment\",\"positionQuoteRefs\":[\"all\"],\"reasonQuoteRefs\":[]}]}}");
        assertThat(CommentPositionsResearch.validate(output,input).at("/commentPositions/comment-1").size()).isEqualTo(2);
        var bad=output.deepCopy();((ObjectNode)bad.at("/commentPositions/comment-1/0")).put("reason","원문에 없는 이유");
        assertThatThrownBy(() -> CommentPositionsResearch.validate(bad,input)).isInstanceOf(ReaderValidationFailure.class);
        var foreign=output.deepCopy();((ObjectNode)foreign.at("/commentPositions/comment-1/0")).set("positionQuoteRefs",mapper.valueToTree(List.of("comment-2:all")));
        assertThatThrownBy(() -> CommentPositionsResearch.validate(foreign,input)).isInstanceOf(ReaderValidationFailure.class);
        assertThat(output.at("/commentPositions/comment-1/0/reason").asText()).isEmpty();
    }
    @Test void quotedOnlyFailureIdentifiesPositionWithoutLoggingCommentText() throws Exception {
        var mapper=new ObjectMapper();
        var input=new EvaluationInput(new DocumentInfo("https://example.com","토론"),
            List.of(new Passage("comment-7","#c","인용된 주장입니다. 저는 반대합니다.")),List.of(),List.of(),event -> {},
            new DocumentContext("",Map.of(),List.of(),List.of(new SourceQuotation("comment-7","인용된 주장입니다."))));
        var output=mapper.readTree("""
        {"commentPositions":{"comment-7":[{"target":"대상","position":"찬성","reason":"","qualification":"","kind":"assessment","positionQuoteRefs":["s1"],"reasonQuoteRefs":[]}]}}
        """);
        var failure=catchThrowable(()->CommentPositionsResearch.validate(output,input,true,true));
        assertThat(failure).isInstanceOf(ReaderValidationFailure.class);
        var diagnostic=(ReaderValidationFailure)failure;
        assertThat(diagnostic.reason).isEqualTo("QUOTED_ONLY_POSITION");
        assertThat(diagnostic.location).isEqualTo("/commentPositions/comment-7/0/positionQuoteRefs");
        assertThat(diagnostic.getMessage()).doesNotContain("인용된 주장입니다","저는 반대합니다");
    }

}
