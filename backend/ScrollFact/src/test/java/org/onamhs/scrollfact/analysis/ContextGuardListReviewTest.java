package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
class ContextGuardListReviewTest {
 final ObjectMapper json=new ObjectMapper();
 final EvaluationInput input=new EvaluationInput(new DocumentInfo("https://example.org",""),List.of(
  new Passage("lead","#a","다음 조건을 모두 만족하면 이용할 수 있습니다."),new Passage("one","#b","예약해야 합니다."),new Passage("two","#c","회원이어야 합니다.")),List.of(),List.of(),p->{},
  new DocumentContext("",Map.of(),List.of(new SourceList("group","ul",List.of("one","two"),"lead"))));
 ObjectNode review(String type) {
  var root=json.createObjectNode();var rows=root.putArray("inspections");root.putArray("decisions");
  for(String id:List.of("lead","one","two")){var r=rows.addObject().put("sourceId",id).put("status","reviewed").put("finding","self_contained").put("reason","각 구간 검토");r.putArray("relatedSourceIds");}
  root.putArray("listReviews").addObject().put("listId","group").put("relationship",type).put("reason","원문에서 관계 확인");return root;
 }
 @Test void jointConditionsCannotBeCompletedWithoutAllMembersInCard() {
  var root=review("joint_conditions");assertEquals("completed",ContextGuard.reviewed(root,input).status());
  var report=ContextGuardListReview.reviewed(root,input);assertEquals("partial",report.status());assertEquals(3,report.coverage().unreviewedSourceIds().size());
  var card=json.valueToTree(Map.of("kind","condition","heading","함께 필요한 조건","anchor",Map.of("sourceId","lead","quote",input.passages().get(0).text()),
   "related",List.of(Map.of("sourceId","one","quote",input.passages().get(1).text())),"explanation","예약과 회원 조건을 함께 확인하세요.","boundary","이용 자격에 관한 조건입니다."));
  var decision=((ArrayNode)root.path("decisions")).addObject();decision.set("card",card);
  for(String key:List.of("verdict","target","time","scope","relation"))decision.put(key,"supported");
  assertEquals("partial",ContextGuardListReview.reviewed(root,input).status());
  ((ArrayNode)card.path("related")).addObject().put("sourceId","two").put("quote",input.passages().get(2).text());
  assertEquals("completed",ContextGuardListReview.reviewed(root,input).status());
 }
 @Test void doesNotForceWarningsForProcedureExamplesOrAlternatives() {
  for(String type:List.of("procedure","examples","alternatives","independent")) {
   var result=ContextGuardListReview.reviewed(review(type),input);
   assertEquals("completed",result.status());assertTrue(result.cards().isEmpty());
  }
 }
 @Test void missingOrUncertainAuditIsNotAllClearAndUnknownGroupIsRejected() {
  var root=review("uncertain");assertEquals("partial",ContextGuardListReview.reviewed(root,input).status());
  root.remove("listReviews");assertEquals("partial",ContextGuardListReview.reviewed(root,input).status());
  root=review("procedure");((ObjectNode)root.at("/listReviews/0")).put("listId","foreign");var invalid=root;
  assertThrows(ReaderValidationFailure.class,()->ContextGuardListReview.reviewed(invalid,input));
 }

 ObjectNode decision(String anchor,List<String> related) {
  var texts=new HashMap<String,String>();input.passages().forEach(p->texts.put(p.id(),p.text()));
  var d=json.createObjectNode();for(String key:List.of("verdict","target","time","scope","relation"))d.put(key,"supported");
  var c=d.putObject("card").put("kind","condition").put("heading","조건 연결").put("explanation","원문의 조건을 함께 읽습니다.").put("boundary","이용 조건입니다.");
  c.putObject("anchor").put("sourceId",anchor).put("quote",texts.get(anchor));var a=c.putArray("related");
  for(String id:related)a.addObject().put("sourceId",id).put("quote",texts.get(id));return d;
 }
 @Test void repairsJointListEvenWhenEveryIndividualInspectionSaysSelfContained()throws Exception {
  var original=review("joint_conditions");assertTrue(ContextGuard.repairTargets(original,input).isEmpty());
  assertEquals(Set.of("lead","one","two"),ContextGuardListReview.repairTargets(original,input));
  var reviewer=new ContextGuardReviewer("unused","gemini-placeholder",java.net.URI.create("https://example.invalid"),json,null,(s,n)->{});
  var request=ContextGuardListReview.repairRequest(reviewer,reviewer.request(input,ContextGuard.unavailable()),original,input,json);
  var data=json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals(3,data.path("repairSourceIds").size());assertEquals(1,data.path("listReviewGroups").size());
  assertEquals(1,data.path("missingListConnections").size());
  assertEquals("lead",data.at("/missingListConnections/0/missingAssertionIds/0").asText());
  assertEquals(2,data.at("/missingListConnections/0/requiredSourceIds").size());
  assertTrue(request.at("/generationConfig/responseJsonSchema/properties/inspections/minItems").isMissingNode());
  var patch=review("joint_conditions");((ArrayNode)patch.path("decisions")).add(decision("lead",List.of("one","two")));
  var merged=ContextGuardListReview.checkedRepair(original,patch,input);
  assertEquals("completed",ContextGuardListReview.reviewed(merged,input).status());
  assertTrue(original.path("decisions").isEmpty());
 }
 @Test void emptyOrPartialRepairRemainsUnreviewedAndExistingCardSurvives() {
  var original=review("joint_conditions");((ArrayNode)original.path("decisions")).add(decision("one",List.of("two")));
  var patch=review("joint_conditions");
  var merged=ContextGuardListReview.checkedRepair(original,patch,input);
  var report=ContextGuardListReview.reviewed(merged,input);assertEquals("partial",report.status());assertEquals(1,report.cards().size());assertEquals(3,report.coverage().unreviewedSourceIds().size());
  ((ArrayNode)patch.path("decisions")).add(decision("lead",List.of("one")));
  assertEquals("partial",ContextGuardListReview.reviewed(ContextGuardListReview.checkedRepair(original,patch,input),input).status());
 }
 @Test void invalidQuoteOrMissingAuditCannotReplacePriorState() {
  var original=review("joint_conditions");((ArrayNode)original.path("decisions")).add(decision("one",List.of("two")));var before=original.deepCopy();
  var patch=review("joint_conditions");var d=decision("lead",List.of("one","two"));((ObjectNode)d.at("/card/related/0")).put("quote","원문에 없는 조건");((ArrayNode)patch.path("decisions")).add(d);
  assertThrows(ApiFailure.class,()->ContextGuardListReview.checkedRepair(original,patch,input));assertEquals(before,original);
  var missing=review("joint_conditions");missing.remove("listReviews");assertThrows(ReaderValidationFailure.class,()->ContextGuardListReview.checkedRepair(original,missing,input));
 }
 @Test void correctedListRelationshipDoesNotForceACard() {
  var original=review("joint_conditions");var patch=review("alternatives");
  var result=ContextGuardListReview.reviewed(ContextGuardListReview.checkedRepair(original,patch,input),input);
  assertEquals("completed",result.status());assertTrue(result.cards().isEmpty());
 }

 @Test void unrelatedListAuditCannotBeSilentlyRewritten() {
  var passages=new ArrayList<>(input.passages());passages.add(new Passage("otherLead","#d","표현 예시입니다."));passages.add(new Passage("example","#e","안녕하세요."));
  var extended=new EvaluationInput(input.document(),passages,List.of(),List.of(),p->{},new DocumentContext("",Map.of(),List.of(
   input.context().lists().get(0),new SourceList("other","ul",List.of("example"),"otherLead"))));
  var original=review("joint_conditions");
  for(String id:List.of("otherLead","example")){var r=((ArrayNode)original.path("inspections")).addObject().put("sourceId",id).put("status","reviewed").put("finding","self_contained").put("reason","예시");r.putArray("relatedSourceIds");}
  var audit=((ArrayNode)original.path("listReviews")).addObject().put("listId","other").put("relationship","examples").put("reason","표현 예시입니다.");
  var patch=review("joint_conditions");((ArrayNode)patch.path("listReviews")).add(audit.deepCopy());
  assertDoesNotThrow(()->ContextGuardListReview.checkedRepair(original,patch,extended));
  ((ObjectNode)patch.at("/listReviews/1")).put("reason","Examples of wording, translated during repair.");
  var merged=ContextGuardListReview.checkedRepair(original,patch,extended);
  assertEquals(audit,merged.at("/listReviews/1"));
  assertEquals("Examples of wording, translated during repair.",patch.at("/listReviews/1/reason").asText());
  ((ObjectNode)patch.at("/listReviews/1")).put("relationship","joint_conditions");
  assertThrows(ReaderValidationFailure.class,()->ContextGuardListReview.checkedRepair(original,patch,extended));
 }

 EvaluationInput headingInput() {
  return new EvaluationInput(input.document(),input.passages(),List.of(),List.of(),p->{},
   new DocumentContext("",Map.of("one",List.of("다음 조건에 따라"),"two",List.of("다음 조건에 따라")),List.of(new SourceList("group","ul",List.of("one","two"),""))));
 }
 @Test void headingLedGroupNeedsActualAssertionAndAllJointMembers() {
  var h=headingInput();assertEquals(1,ContextGuardListReview.groups(h).size());
  var original=review("joint_conditions");
  assertEquals(Set.of("one","two"),ContextGuardListReview.repairTargets(original,h));
  ((ObjectNode)original.at("/listReviews/0")).putArray("appliesToSourceIds").add("lead");
  assertEquals(Set.of("lead","one","two"),ContextGuardListReview.repairTargets(original,h));
  assertEquals(List.of("lead"),ContextGuardListReview.missingListConnections(original,h).get(0).get("missingAssertionIds"));
  var patch=original.deepCopy();((ArrayNode)patch.path("decisions")).add(decision("lead",List.of("one","two")));
  var merged=ContextGuardListReview.checkedRepair(original,patch,h);
  assertEquals("completed",ContextGuardListReview.reviewed(merged,h).status());
  assertTrue(ContextGuardListReview.missingListConnections(merged,h).isEmpty());
 }
 @Test void headingCannotBeFabricatedAndMembersCannotBeTheirOwnApplicability() {
  for(String target:List.of("invented-heading-id","one")) {
   var root=review("joint_conditions");((ObjectNode)root.at("/listReviews/0")).putArray("appliesToSourceIds").add(target);
   assertThrows(ReaderValidationFailure.class,()->ContextGuardListReview.reviewed(root,headingInput()));
  }
 }
 @Test void headingNavigationAndAlternativesDoNotForceConditions() {
  for(String relationship:List.of("independent","alternatives","examples")) {
   var root=review(relationship);((ObjectNode)root.at("/listReviews/0")).putArray("appliesToSourceIds");
   var result=ContextGuardListReview.reviewed(root,headingInput());assertEquals("completed",result.status());assertTrue(result.cards().isEmpty());
  }
 }
 @Test void separatePartialCardsCannotSatisfyAJointHeadingList() {
  var root=review("joint_conditions");((ObjectNode)root.at("/listReviews/0")).putArray("appliesToSourceIds").add("lead");
  ((ArrayNode)root.path("decisions")).add(decision("lead",List.of("one"))).add(decision("lead",List.of("two")));
  assertEquals("partial",ContextGuardListReview.reviewed(root,headingInput()).status());
 }
}
