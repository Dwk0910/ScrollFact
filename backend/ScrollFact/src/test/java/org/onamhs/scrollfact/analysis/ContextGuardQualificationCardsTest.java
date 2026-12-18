package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextGuardQualificationCardsTest {
 final ObjectMapper json=new ObjectMapper();final ContextGuardQualificationAuditTest fixture=new ContextGuardQualificationAuditTest();
 @Test void preservesQuotesAndFaultyProposalForIndependentAudit() {
  var reverse=fixture.audit();((ObjectNode)reverse.at("/inspections/2/impacts/0")).put("relation","잘못된 확대 해석도 검증 전에 고치지 않습니다.");
  var cards=ContextGuardQualificationCards.candidates(reverse,fixture.input,json);
  assertEquals("claim",cards.at("/reviewCards/0/anchor/sourceId").asText());assertEquals(fixture.input.passages().get(0).text(),cards.at("/reviewCards/0/anchor/quote").asText());
  assertEquals(fixture.input.passages().get(2).text(),cards.at("/reviewCards/0/related/0/quote").asText());assertTrue(cards.at("/reviewCards/0/explanation").asText().contains("잘못된 확대 해석"));
 }
 @Test void selectedAssertionDoesNotExpandBackToTheWholeParagraph() {
  var passages=new ArrayList<>(fixture.input.passages());
  passages.set(0,new Passage("claim","p","Read the overview. All files are private. See the next section."));
  var input=new EvaluationInput(fixture.input.document(),passages,List.of());
  var result=ContextGuardQualificationCards.candidates(fixture.audit(),input,json);
  assertEquals("All files are private.",result.at("/reviewCards/0/anchor/quote").asText());
 }
 @Test void oversizedQuoteRemainsPendingRatherThanTruncated() {
  var passages=new ArrayList<>(fixture.input.passages());passages.set(2,new Passage("exception","p","long original ".repeat(110)));
  var input=new EvaluationInput(fixture.input.document(),passages,List.of());var result=ContextGuardQualificationCards.candidates(fixture.audit(),input,json);
  assertTrue(result.path("reviewCards").isEmpty());assertEquals(1,result.path("pendingLinks").size());assertEquals(2,result.path("unreviewedSourceIds").size());
 }
 ObjectNode audit(String fidelity) {
  var root=json.createObjectNode();var row=root.putArray("reviews").addObject().put("cardId","qualification-1").put("anchorAction","파일 열람").put("relatedAction","공유 파일 열람").put("relationship","changes_interpretation").put("fidelity",fidelity).put("reason","원문의 조건과 대조했습니다.");row.putArray("evidenceSourceIds").add("claim").add("exception");return root;
 }
 @Test void rejectedCandidateKeepsBothEndsUnreviewedAndOriginalMissingReceipt() {
  var reverse=fixture.audit();((ArrayNode)reverse.path("inspections")).remove(1);
  var result=ContextGuardQualificationCards.checked(reverse,audit("omitted_exception"),fixture.input,json);
  assertTrue(result.path("acceptedCandidates").isEmpty());assertEquals(3,result.path("unreviewedSourceIds").size());assertEquals("audited_candidates_not_quality_proof",result.path("status").asText());
  var accepted=ContextGuardQualificationCards.checked(reverse,audit("faithful"),fixture.input,json);
  assertEquals(1,accepted.path("acceptedCandidates").size());assertEquals("other",accepted.at("/unreviewedSourceIds/0").asText());
 }
 @Test void missingOrForeignAuditCannotAcceptProposals() {
  var empty=json.createObjectNode();empty.putArray("reviews");assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationCards.checked(fixture.audit(),empty,fixture.input,json));
  var foreign=audit("faithful");((ObjectNode)foreign.at("/reviews/0")).put("cardId","foreign");assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationCards.checked(fixture.audit(),foreign,fixture.input,json));
 }
 @Test void noCandidatesNeedsNoModelCallAndRetainsPendingSources() {
  var reverse=fixture.audit();((ObjectNode)reverse.at("/inspections/2")).put("status","uncertain");((ArrayNode)reverse.at("/inspections/2/impacts")).removeAll();
  var empty=json.createObjectNode();empty.putArray("reviews");var result=ContextGuardQualificationCards.checked(reverse,empty,fixture.input,json);
  assertTrue(result.path("acceptedCandidates").isEmpty());assertEquals("exception",result.at("/unreviewedSourceIds/0").asText());
  assertThrows(ReaderValidationFailure.class,()->ContextGuardQualificationCards.checked(reverse,audit("faithful"),fixture.input,json));
 }

}
