package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGraphLocalSpanTest {
 final ObjectMapper json=new ObjectMapper();
 final String condition="Export requires an owner account.";
 EvaluationInput input(String reply) {
  return new EvaluationInput(new DocumentInfo("https://example.org/discussion",""),List.of(
   new Passage("question","p","Can I export the report?"),new Passage("comment-1","#reply",reply)),List.of());
 }
 ObjectNode data(EvaluationInput input) {
  var scope=ContextGuardSourceScope.conversation(input);
  var data=json.createObjectNode().put("contextScope","conversation-v1")
   .put("conditionInventoryFingerprint",ContextInventoryCheckpoint.fingerprint(input,scope,json));
  var rows=data.putObject("conditionInventory").putArray("inspections");
  for(var p:input.passages()) {
   var row=rows.addObject().put("sourceId",p.id()).put("status",p.id().equals("comment-1")?"found":"none").put("reason","원문 조건");
   var items=row.putArray("items");
   if(p.id().equals("comment-1"))items.addObject().put("quote",condition).put("kind","condition").put("reason","계정 조건");
  }
  return data;
 }
 ObjectNode output(int start,int end) {
  var output=json.createObjectNode();var row=output.putArray("resolutions").addObject()
   .put("candidateId","comment-1:condition-1").put("status","proposed");
  row.putArray("targets").addObject().put("sourceId","comment-1").put("startPart",start).put("endPart",end);
  row.putArray("considered");return output;
 }
 JsonNode validate(JsonNode output,EvaluationInput input) {
  return ContextGuardConnectionGraph.validate(output,data(input),input,ContextGuardSourceScope.conversation(input),json);
 }
 @Test void independentStatementWithinLongReplyIsPreservedAsUnverifiedConnection() {
  var input=input("You can export the report. "+condition);
  var report=validate(output(0,0),input);
  assertEquals("graph_proposed_not_quality_proof",report.path("status").asText());
  assertEquals("You can export the report. ",report.at("/proposedLinks/0/claimQuote").asText());
  assertEquals(condition,report.at("/proposedLinks/0/qualifierQuote").asText());
  assertEquals(1,report.path("unverifiedCandidateIds").size());assertFalse(report.has("cards"));
 }
 @Test void sameSentenceAndRangesContainingQualifierRemainPending() {
  var input=input("You can export the report. "+condition);
  for(var output:List.of(output(1,1),output(0,1))) {
   var report=validate(output,input);assertTrue(report.path("proposedLinks").isEmpty());
   assertEquals("self_reference_overlap",report.at("/rejectedReferences/0/reason").asText());
   assertEquals(1,report.path("unreviewedCandidateIds").size());
  }
 }
 @Test void repeatedQualifierInQuotedReplyCannotEvadeOverlapCheck() {
  var input=input(condition+" You can export the report. "+condition);
  for(int index:List.of(0,2))assertTrue(validate(output(index,index),input).path("proposedLinks").isEmpty());
  assertEquals(1,validate(output(1,1),input).path("proposedLinks").size());
 }
 @Test void consideredCannotRequoteCandidateToCertifyNegativeSearch() {
  var input=input("You can export the report. "+condition);var output=output(0,0);
  var row=(ObjectNode)output.at("/resolutions/0");row.put("status","no_target_proposed");row.putArray("targets");
  row.withArray("considered").addObject().put("sourceId","comment-1").put("startPart",1).put("endPart",1);
  assertEquals(1,validate(output,input).path("unreviewedCandidateIds").size());
  ((ObjectNode)row.at("/considered/0")).put("startPart",0).put("endPart",0);
  assertTrue(validate(output,input).path("unreviewedCandidateIds").isEmpty());
 }
 @Test void actualRequestPreservesLessonsAndAddsMechanicalExclusionsAfterRoleInstructions()throws Exception {
  var input=input(condition+" You can export the report. "+condition);var data=data(input);var before=data.deepCopy();
  var request=ContextGuardConnectionGraph.request(data,input,ContextGuardSourceScope.conversation(input),json);
  var body=json.readTree(request.at("/contents/0/parts/0/text").asText());
  assertEquals(json.readTree("[0,2]"),body.at("/candidates/0/excludedTargetParts"));
  assertTrue(body.path("targetAddressPolicy").asText().contains("targets AND considered"));
  assertTrue(request.at("/systemInstruction/parts/0/text").asText().endsWith(ContextGuardConnectionGraph.OUTPUT_TASK));
  assertEquals(before,data);FailureLessons.verifyPayload(json.writeValueAsBytes(request));
 }
}
