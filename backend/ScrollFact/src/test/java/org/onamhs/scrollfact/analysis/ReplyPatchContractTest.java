package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ReplyPatchContractTest {
 final ObjectMapper json=new ObjectMapper();
 ObjectNode input(String draft){var n=json.createObjectNode().put("draft",draft).put("style",0);n.putArray("previous");n.putArray("sources").addObject().put("id","p1").put("kind","본문").put("text","수업 중 제한에는 찬성하지만 쉬는 시간 금지에는 반대한다.");return n;}
 ObjectNode answer(){var n=json.createObjectNode().put("schemaVersion",2).put("needed",true).put("status","suggestions_available").put("reason","잘못 읽은 범위만 수정했어요.");n.putArray("edits");n.putArray("findings");return n;}
 ObjectNode edit(ObjectNode a,String id,String before,String after){return ((ArrayNode)a.path("edits")).addObject().put("id",id).put("operation",after.isEmpty()?"delete":"replace").put("issue","발언 오해").put("draftQuote",before).put("replacement",after).put("reason","상대 발언의 범위를 구분했어요.").put("evidenceKind","source").put("sourceId","p1").put("quote","수업 중 제한에는 찬성하지만");}
 @Test void deletionModeRejectsReplacementButPreservesRemainingDraft(){
  var in=input("모든 제한에 반대하네. 난 수업 중 금지 찬성이야.").put("deletionOnly",true);
  var replacement=answer();edit(replacement,"e1","모든 제한에 반대하네.","쉬는 시간 제한에 반대하네.");
  assertEquals("reply_guard_patch_deletion_only",assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(replacement,in)).code);
  var deletion=answer();edit(deletion,"e1","모든 제한에 반대하네. ","");
  assertEquals("난 수업 중 금지 찬성이야.",ReplyPatchContract.validateAndAssemble(deletion,in).path("text").asText());
 }
 @Test void separatedPatchesLeaveMiddleAndEmojiUntouched(){var in=input("🙂 수업 시간에도 허용하자는 거네. 난 수업 중 금지 찬성이야. 너는 다 반대하잖아.");var a=answer();edit(a,"e1","수업 시간에도","쉬는 시간에는");edit(a,"e2","너는 다 반대하잖아.","");a.put("text","이 AI 생성 전체문은 무시되어야 함");var result=ReplyPatchContract.validateAndAssemble(a,in);assertEquals("🙂 쉬는 시간에는 허용하자는 거네. 난 수업 중 금지 찬성이야. ",result.path("text").asText());assertEquals(3,result.at("/edits/0/start").asInt());assertEquals("atomic",result.path("applicationMode").asText());}
 @Test void insertionAddsOnlyNewTextBeforeOrAfterAnUnchangedAnchor(){
  for(String placement:new String[]{"before","after"}){
   var in=input("🙂 난 금지 찬성이야.");var a=answer();
   edit(a,"e1","난",placement.equals("before")?"수업 중에는 ":" 수업 중에는").put("operation","insert").put("placement",placement);
   var out=ReplyPatchContract.validateAndAssemble(a,in);
   assertEquals(placement.equals("before")?"🙂 수업 중에는 난 금지 찬성이야.":"🙂 난 수업 중에는 금지 찬성이야.",out.path("text").asText());
   assertEquals(out.at("/edits/0/start"),out.at("/edits/0/end"));
   assertEquals("난",out.at("/edits/0/draftQuote").asText());
  }
 }
 @Test void deletionOnlyRemovesFalsePremiseAndDoesNotInventReplacement(){
  var in=input("모든 제한에 반대하네. 난 수업 중 금지 찬성이야.");var a=answer();
  edit(a,"e1","모든 제한에 반대하네. ","");
  var out=ReplyPatchContract.validateAndAssemble(a,in);
  assertEquals("난 수업 중 금지 찬성이야.",out.path("text").asText());
  assertEquals("delete",out.at("/edits/0/operation").asText());
 }
 @Test void reportedAdvocacyToOppositionReversalIsRejected(){
  var in=input("소년원은 장식이냐? 소년원에 보내면 되잖아");var a=answer();
  edit(a,"e1","소년원에 보내면 되잖아","치료 가능한 시설이 한 곳뿐이고, 이미 정원보다 많은 인원이 몰려 있는데 보내면 되겠어?");
  var error=assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(a,in));
  assertEquals("reply_guard_patch_stance_reversal",error.code);
 }
 @Test void mixedPositionsMustNotBeMistakenForAStanceReversal(){
  assertFalse(ReplyStanceGuard.reverses("난 수업 중 제한에는 찬성하지만 쉬는 시간 금지는 반대야.","난 수업 중 제한에는 찬성하지만 쉬는 시간까지 금지는 반대야."));
  assertTrue(ReplyStanceGuard.reverses("난 금지 찬성이야.","난 금지 반대야."));
 }
 @Test void invalidPatchesAreRejectedWithoutApplyingAnyPart(){
  for(String fault:new String[]{"overlap","duplicate","missing","quote","operation","delete","same","type","source","id"}){
   var in=input("수업 시간에도 허용. 수업 시간에도 허용.");var a=answer();var e=edit(a,"e1","수업 시간에도","쉬는 시간에는");
   if(!fault.equals("duplicate"))in.put("draft","수업 시간에도 허용. 반대야.");
   switch(fault){case "overlap"->edit(a,"e2","시간에도 허용","수정");case "missing"->e.put("draftQuote","없는 문장");case "quote"->e.put("quote","가짜 인용");case "operation"->e.put("operation","insert");case "delete"->e.put("operation","delete");case "same"->e.put("replacement","수업 시간에도");case "type"->e.put("replacement",3);case "source"->e.put("sourceId","unknown");case "id"->edit(a,"e1","반대야","반대임");}
   assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(a,in),fault);
  }
 }
 @Test void deletingEntireCommentBecomesFindingNotEmptyApply(){var in=input("모든 제한에 반대하네.");var a=answer();edit(a,"e1",in.path("draft").asText(),"");var result=ReplyPatchContract.validateAndAssemble(a,in);assertFalse(result.path("needed").asBoolean());assertEquals("no_useful_edit",result.path("status").asText());assertTrue(result.path("edits").isEmpty());assertEquals(1,result.path("findings").size());assertEquals(in.path("draft"),result.path("text"));}
 @Test void logicalFindingNeedsNoFabricatedSource(){var in=input("우연히 같이 일어났으니 무조건 이것 때문이다.");var a=answer();a.put("needed",false).put("status","no_useful_edit");((ArrayNode)a.path("findings")).addObject().put("id","f1").put("issue","근거 없는 인과관계").put("draftQuote",in.path("draft").asText()).put("reason","동시에 발생했다는 사실만으로 원인을 단정할 수는 없어요.").put("evidenceKind","logic").put("sourceId","").put("quote","");assertFalse(ReplyPatchContract.validateAndAssemble(a,in).path("needed").asBoolean());((ObjectNode)a.at("/findings/0")).put("sourceId","p1");assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(a,in));}
 @Test void noIssueCannotHideFindingsAndExplicitStatusNeedsRequest(){var in=input("난 제한에 반대야.");var a=answer();a.put("needed",false).put("status","no_useful_edit");assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(a,in));a.put("status","request_already_satisfied");assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(a,in));in.put("style",3).put("userRequest","그대로 두기");assertEquals("request_already_satisfied",ReplyPatchContract.validateAndAssemble(a,in).path("status").asText());}
 @Test void automaticWordingAndFakeLogicAttributionRejected(){var in=input("수업 시간에도 허용");var a=answer();var e=edit(a,"e1","수업 시간에도","쉬는 시간에는");e.put("issue","표현 다듬기").put("evidenceKind","user_request").put("sourceId","").put("quote","");assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(a,in));e.put("issue","발언 오해").put("evidenceKind","logic");assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(a,in));}
 @Test void policyDemandCannotBecomeModelsCounterargumentEvenInOtherTabs(){
  for(int style=0;style<3;style++){
   var in=input("이 전제가 맞나? 그냥 없애버리면 안되나");in.put("style",style);
   var a=answer();edit(a,"e1","그냥 없애버리면 안되나","현재 제도의 실효성이 의문임.");
   assertEquals("reply_guard_patch_demand_removed",assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(a,in)).code);
   var correction=answer();edit(correction,"e1","이 전제가 맞나? ","");
   assertEquals("그냥 없애버리면 안되나",ReplyPatchContract.validateAndAssemble(correction,in).path("text").asText());
  }
 }
 @Test void missingConditionUsesSeparateInsertionAndDeletionWithoutRewritingDemand(){
  var in=input("그냥 소년원에 넣으면 안되는거임? 소년원은 장식인가보네.");
  ((ObjectNode)in.at("/sources/0")).put("text","소년원은 이미 정원보다 많은 인원이 몰려 있습니다.");
  for(int style=0;style<3;style++){
   in.put("style",style);var a=answer();
   var prefix=edit(a,"e1","그냥","소년원 자리 부족한 건 알겠는데, ").put("operation","insert").put("placement","before");
   var remove=edit(a,"e2"," 소년원은 장식인가보네.","");
   for(var e:new ObjectNode[]{prefix,remove})e.put("issue","조건 누락").put("quote","소년원은 이미 정원보다 많은 인원이 몰려 있습니다.");
   var out=ReplyPatchContract.validateAndAssemble(a,in);
   assertEquals("소년원 자리 부족한 건 알겠는데, 그냥 소년원에 넣으면 안되는거임?",out.path("text").asText());
   assertEquals(0,out.at("/edits/0/start").asInt());assertEquals(0,out.at("/edits/0/end").asInt());
   assertEquals("delete",out.at("/edits/1/operation").asText());
  }
 }
 @Test void conditionRuleIsTopicIndependentAndRejectsSummaryReplacementAcrossTabs(){
  for(int style=0;style<3;style++){
   var in=input("그냥 도서관 열면 안되나? 도서관은 장식인가.");in.put("style",style);
   var a=answer();edit(a,"e1","도서관은 장식인가.","인력이 부족하고 운영 예산이 한정되어 있는데.").put("issue","조건 누락");
   assertEquals("reply_guard_patch_condition_composition",assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(a,in)).code);
   var addition=answer();edit(addition,"e1","그냥","긴 설명".repeat(40)).put("operation","insert").put("placement","before").put("issue","조건 누락");
   assertEquals("reply_guard_patch_condition_composition",assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(addition,in)).code);
   var deletion=answer();edit(deletion,"e1"," 도서관은 장식인가.","").put("issue","조건 누락");
   assertEquals("그냥 도서관 열면 안되나?",ReplyPatchContract.validateAndAssemble(deletion,in).path("text").asText());
  }
 }
 @Test void approvedExamplesRetainExactMeaningAndAreReallyOnWire()throws Exception{
  try(var stream=getClass().getResourceAsStream("/prompts/reply-guard-approved.json")){
   for(var example:json.readTree(stream)){
    var migrated=ReplyPatchContract.fromLegacy(example.path("answer"),example.path("input"));
    assertFalse(migrated.has("text"));
    var result=ReplyPatchContract.validateAndAssemble(migrated,example.path("input"));
    if(example.path("answer").path("needed").asBoolean())assertEquals(example.path("answer").path("text"),result.path("text"));
   }
  }
  var messages=new ReplyGuardController(json,"test","test").messages(input("테스트"));
  assertEquals(12,messages.size());assertEquals("delete",json.readTree(messages.get(10).get("content")).path("edits").get(0).path("operation").asText());assertEquals(2,json.readTree(messages.get(2).get("content")).path("schemaVersion").asInt());assertTrue(messages.get(0).get("content").contains("no_useful_edit"));
 }
 @Test void issueRelabelCannotRewriteTheUnchangedDemandAlongWithAFalsePremise(){
  var in=input("도서관 밤에도 열면 안되나? 직원들은 놀고 있나봐.");var bad=answer();
  edit(bad,"e1",in.path("draft").asText(),"도서관 밤에도 열면 안되나? 인력부터 확보해야 하는 거 아님?").put("issue","사실과 의견 혼동");
  assertEquals("reply_guard_patch_unchanged_sentence_in_replace",assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(bad,in)).code);
  var good=answer();edit(good,"e1"," 직원들은 놀고 있나봐.","").put("issue","사실과 의견 혼동");
  assertEquals("도서관 밤에도 열면 안되나?",ReplyPatchContract.validateAndAssemble(good,in).path("text").asText());
 }

 @Test void deletionCannotSwallowAnUnchangedRhetoricalDemand(){
  for(String demand:List.of("그냥 소년원에 넣으면 안되는거임?","도서관 밤에도 열면 안되는거임?")){
   var in=input(demand+" 운영진은 놀고 있나보네.");var bad=answer();edit(bad,"e1",in.path("draft").asText(),"");
   assertEquals("reply_guard_patch_demand_removed",assertThrows(ApiFailure.class,()->ReplyPatchContract.validateAndAssemble(bad,in)).code);
   var good=answer();edit(good,"e1"," 운영진은 놀고 있나보네.","");assertEquals(demand,ReplyPatchContract.validateAndAssemble(good,in).path("text").asText());
  }
 }

}
