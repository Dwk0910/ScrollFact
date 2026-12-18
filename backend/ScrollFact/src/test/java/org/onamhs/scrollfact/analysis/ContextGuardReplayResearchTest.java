package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Offline replay of captured model output. No network and no quality-pass assertion. */
@EnabledIfEnvironmentVariable(named="SCROLLFACT_CONTEXT_REPLAY",matches=".+")
class ContextGuardReplayResearchTest {
 static String selectedScopeContract(JsonNode plan) {
  if(plan.path("graphAnchorBatches").isArray())return "context-graph-anchor-review";
  if(plan.path("automaticPairBatches").isArray())return "context-pair-probe";
  if(plan.path("conditionClaimBatches").isArray())return "context-condition-claim-review";
  if(plan.path("qualificationCandidates").asBoolean())return "qualification-candidates";
  if(plan.path("qualificationAuditResult").asBoolean())return "qualification-audit-result";
  return plan.path("contract").asText("");
 }
 @Test void replayCapturedReviewAndRepair()throws Exception {
  var json=new ObjectMapper();var planPath=Path.of(System.getenv("SCROLLFACT_CONTEXT_REPLAY")).toAbsolutePath();
  var plan=json.readTree(Files.readString(planPath));var root=planPath.getParent();
  var data=json.readTree(Files.readString(root.resolve(plan.path("case").asText())));
  var passages=ResearchPassages.read(data,json);
  var input=ReferenceReaderResearch.input(data,passages,json);
  var scope=ContextGuardSourceScope.from(data,input);
  if(scope.isConversation())GroqResearchReplay.scope(selectedScopeContract(plan),data,input);
  if(plan.path("graphAnchorBatches").isArray()) {
   var cases=new ArrayList<com.fasterxml.jackson.databind.JsonNode>();var outputs=new ArrayList<com.fasterxml.jackson.databind.JsonNode>();
   for(var batch:plan.path("graphAnchorBatches")) {
    cases.add(json.readTree(Files.readString(root.resolve(batch.path("case").asText()))));
    outputs.add(json.readTree(Files.readString(root.resolve(batch.path("response").asText()))));
   }
   var result=ContextGraphAnchorReviewReplay.merge(data,cases,outputs,input,json);
   Files.writeString(root.resolve(plan.path("output").asText()),json.writerWithDefaultPrettyPrinter().writeValueAsString(result));return;
  }
  if(plan.path("automaticPairBatches").isArray()) {
   var cases=new ArrayList<com.fasterxml.jackson.databind.JsonNode>();var outputs=new ArrayList<com.fasterxml.jackson.databind.JsonNode>();
   for(var batch:plan.path("automaticPairBatches")){
    cases.add(json.readTree(Files.readString(root.resolve(batch.path("case").asText()))));
    outputs.add(json.readTree(Files.readString(root.resolve(batch.path("response").asText()))));
   }
   var result=ContextGuardPairCoverage.merge(data,cases,outputs,input,json);
   Files.writeString(root.resolve(plan.path("output").asText()),json.writerWithDefaultPrettyPrinter().writeValueAsString(result));return;
  }
  if(plan.path("conditionClaimBatches").isArray()) {
   var cases=new ArrayList<com.fasterxml.jackson.databind.JsonNode>();var outputs=new ArrayList<com.fasterxml.jackson.databind.JsonNode>();
   for(var batch:plan.path("conditionClaimBatches")) {
    cases.add(json.readTree(Files.readString(root.resolve(batch.path("case").asText()))));
    outputs.add(json.readTree(Files.readString(root.resolve(batch.path("response").asText()))));
   }
   var result=ContextGuardConditionClaimReview.merge(data,cases,outputs,input,json);
   Files.writeString(root.resolve(plan.path("output").asText()),json.writerWithDefaultPrettyPrinter().writeValueAsString(result));return;
  }
  if(plan.path("qualificationCandidates").asBoolean()) {
   var review=json.readTree(Files.readString(root.resolve(plan.path("review").asText())));
   var state=ContextGuardQualificationCards.candidates(review,input,json);
   ((com.fasterxml.jackson.databind.node.ObjectNode)data).set("reviewCards",state.path("reviewCards"));
   ((com.fasterxml.jackson.databind.node.ObjectNode)data).set("qualificationCandidateState",state);
   Files.writeString(root.resolve(plan.path("output").asText()),json.writerWithDefaultPrettyPrinter().writeValueAsString(data));return;
  }
  if(plan.path("qualificationAuditResult").asBoolean()) {
   var review=json.readTree(Files.readString(root.resolve(plan.path("review").asText())));
   var audit=json.readTree(Files.readString(root.resolve(plan.path("repair").asText())));
   var result=ContextGuardQualificationCards.checked(review,audit,input,json);
   Files.writeString(root.resolve(plan.path("output").asText()),json.writerWithDefaultPrettyPrinter().writeValueAsString(result));return;
  }
  if(plan.hasNonNull("contract")) {
   var captured=json.readTree(Files.readString(root.resolve(plan.path("repair").asText())));
   var report=GroqResearchReplay.validateOutput(plan.path("contract").asText(),captured,data,passages,json);
   Files.writeString(root.resolve(plan.path("output").asText()),json.writerWithDefaultPrettyPrinter().writeValueAsString(report));
   return;
  }
  var review=json.readTree(Files.readString(root.resolve(plan.path("review").asText())));
  var patch=json.readTree(Files.readString(root.resolve(plan.path("repair").asText())));
  var merged=ContextGuard.checkedRepair(review,patch,ContextGuard.repairTargets(review,input),input);
  var report=ContextGuard.reviewed(merged,input);
  Files.writeString(root.resolve(plan.path("output").asText()),json.writerWithDefaultPrettyPrinter().writeValueAsString(report));
 }
}
