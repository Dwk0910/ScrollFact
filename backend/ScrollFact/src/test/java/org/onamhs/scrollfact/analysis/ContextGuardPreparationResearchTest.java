package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.net.URI;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Offline production request preparation; never sends a provider request. */
@EnabledIfEnvironmentVariable(named="SCROLLFACT_CONTEXT_PREPARE",matches=".+")
class ContextGuardPreparationResearchTest {
 static String selectedScopeContract(JsonNode plan) {
  // Match the execution order below; a second supported flag must not authorize an earlier
  // unsupported branch, which could otherwise silently prepare body-only sources.
  if(plan.has("graphAnchorBatchSize"))return "context-graph-anchor-review";
  if(plan.path("graphReview").asBoolean())return "context-graph-review";
  if(plan.has("connectionGraphBatchSize")||plan.path("connectionGraph").asBoolean())return "context-connection-graph";
  if(plan.has("automaticPairBatchSize"))return "context-pair-probe";
  if(plan.has("conditionClaimBatchSize"))return "context-condition-claim-review";
  if(plan.path("pairProbe").asBoolean())return "context-pair-probe";
  if(plan.path("conditionClaimReview").asBoolean())return "context-condition-claim-review";
  if(plan.path("conditionLinker").asBoolean())return "context-condition-linker";
  if(plan.path("conditionInventory").asBoolean())return "context-condition-inventory";
  if(plan.path("qualificationAudit").asBoolean())return "context-qualification-audit";
  return "context-review-replay";
 }
 @Test void prepareExactProductionRequest()throws Exception {
  var mapper=new ObjectMapper();var planPath=Path.of(System.getenv("SCROLLFACT_CONTEXT_PREPARE")).toAbsolutePath();
  var root=planPath.getParent();var plan=mapper.readTree(Files.readAllBytes(planPath));
  var input=mapper.readTree(Files.readAllBytes(GroqResearchRunnerTest.local(root,plan.path("case").asText())));
  var passages=ResearchPassages.read(input,mapper);
  var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
  var scope=ContextGuardSourceScope.from(input,evaluated);
  if(scope.isConversation())GroqResearchReplay.scope(selectedScopeContract(plan),input,evaluated);
  if(plan.has("graphAnchorBatchSize")) {
   var batches=ContextGraphAnchorReviewReplay.batches(input,evaluated,plan.path("graphAnchorBatchSize").asInt(),mapper);
   var manifest=mapper.createArrayNode();int index=0;
   for(var batch:batches) {
    index++;String caseName="anchor-batch-"+index+"-case.json",requestName="anchor-batch-"+index+"-request.json";
    var payload=ContextGraphAnchorReviewReplay.request(batch,evaluated,mapper);
    GroqResearchReplay.validateCaptured("context-graph-anchor-review",batch,payload,passages,mapper);
    if(Files.exists(root.resolve(caseName))||Files.exists(root.resolve(requestName)))throw new IllegalStateException("Refusing to overwrite anchor batch");
    Files.writeString(root.resolve(caseName),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(batch));
    Files.writeString(root.resolve(requestName),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));
    manifest.addObject().put("case",caseName).put("request",requestName).set("selectedAnchorSourceIds",batch.path("selectedAnchorSourceIds"));
   }
   var manifestPath=root.resolve("anchor-batch-manifest.json");
   if(Files.exists(manifestPath))throw new IllegalStateException("Refusing to overwrite anchor manifest");
   Files.writeString(manifestPath,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(manifest));return;
  }
  if(plan.path("graphReview").asBoolean()) {
   var payload=ContextGraphReviewReplay.request(input,evaluated,mapper);
   GroqResearchReplay.validateCaptured("context-graph-review",input,payload,passages,mapper);
   var output=GroqResearchRunnerTest.local(root,plan.path("output").asText());
   if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite captured request");
   Files.writeString(output,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));return;
  }
  if(plan.has("connectionGraphBatchSize")) {
   var batches=ContextGuardConnectionGraph.batches(input,evaluated,plan.path("connectionGraphBatchSize").asInt(),scope,mapper);
   var manifest=mapper.createArrayNode();int index=0;
   for(var batch:batches) {
    index++;String caseName="graph-batch-"+index+"-case.json",requestName="graph-batch-"+index+"-request.json";
    var payload=ContextGuardConnectionGraph.request(batch,evaluated,scope,mapper);
    GroqResearchReplay.validateCaptured("context-connection-graph",batch,payload,passages,mapper);
    if(Files.exists(root.resolve(caseName))||Files.exists(root.resolve(requestName)))throw new IllegalStateException("Refusing to overwrite graph batch");
    Files.writeString(root.resolve(caseName),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(batch));
    Files.writeString(root.resolve(requestName),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));
    manifest.addObject().put("case",caseName).put("request",requestName).set("selectedCandidateIds",batch.path("selectedCandidateIds"));
   }
   var manifestPath=root.resolve("graph-batch-manifest.json");
   if(Files.exists(manifestPath))throw new IllegalStateException("Refusing to overwrite graph manifest");
   Files.writeString(manifestPath,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(manifest));return;
  }
  if(plan.path("connectionGraph").asBoolean()) {
   var payload=ContextGuardConnectionGraph.request(input,evaluated,scope,mapper);
   GroqResearchReplay.validateCaptured("context-connection-graph",input,payload,passages,mapper);
   var output=GroqResearchRunnerTest.local(root,plan.path("output").asText());
   if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite captured request");
   Files.writeString(output,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));return;
  }
  if(plan.has("automaticPairBatchSize")) {
   var all=ContextGuardPairCoverage.automatic(input,evaluated,mapper);
   var batches=ContextGuardPairCoverage.batches(all,plan.path("automaticPairBatchSize").asInt());var manifest=mapper.createArrayNode();int index=0;
   for(var batch:batches){
    index++;String caseName="pair-batch-"+index+"-case.json",requestName="pair-batch-"+index+"-request.json";
    var payload=ContextGuardPairProbe.request(batch,evaluated,mapper);
    GroqResearchReplay.validateCaptured("context-pair-probe",batch,payload,passages,mapper);
    if(Files.exists(root.resolve(caseName))||Files.exists(root.resolve(requestName)))throw new IllegalStateException("Refusing to overwrite pair batch");
    Files.writeString(root.resolve(caseName),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(batch));
    Files.writeString(root.resolve(requestName),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));
    manifest.addObject().put("case",caseName).put("request",requestName).put("pairs",batch.path("relationPairs").size());
   }
   Files.writeString(root.resolve("pair-batch-manifest.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(manifest));return;
  }
  if(plan.has("conditionClaimBatchSize")) {
   var batches=ContextGuardConditionClaimReview.batches(input,evaluated,plan.path("conditionClaimBatchSize").asInt(),mapper);int index=0;
   for(var batch:batches) {
    index++;var payload=ContextGuardConditionClaimReview.request(batch,evaluated,mapper);
    GroqResearchReplay.validateCaptured("context-condition-claim-review",batch,payload,passages,mapper);
    var casePath=root.resolve("batch-"+index+"-case.json");var requestPath=root.resolve("batch-"+index+"-request.json");
    if(Files.exists(casePath)||Files.exists(requestPath))throw new IllegalStateException("Refusing to overwrite batch");
    Files.writeString(casePath,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(batch));
    Files.writeString(requestPath,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));
   }return;
  }
  if(plan.path("pairProbe").asBoolean()) {
   var payload=ContextGuardPairProbe.request(input,evaluated,mapper);
   GroqResearchReplay.validateCaptured("context-pair-probe",input,payload,passages,mapper);
   var output=GroqResearchRunnerTest.local(root,plan.path("output").asText());
   if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite captured request");
   Files.writeString(output,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));return;
  }
  if(plan.path("conditionClaimReview").asBoolean()) {
   var payload=ContextGuardConditionClaimReview.request(input,evaluated,mapper);
   GroqResearchReplay.validateCaptured("context-condition-claim-review",input,payload,passages,mapper);
   var output=GroqResearchRunnerTest.local(root,plan.path("output").asText());
   if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite captured request");
   Files.writeString(output,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));return;
  }
  if(plan.path("conditionLinker").asBoolean()) {
   var payload=ContextGuardConditionLinker.request(input,evaluated,scope,mapper);
   GroqResearchReplay.validateCaptured("context-condition-linker",input,payload,passages,mapper);
   var output=GroqResearchRunnerTest.local(root,plan.path("output").asText());
   if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite captured request");
   Files.writeString(output,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));return;
  }
  if(plan.path("conditionInventory").asBoolean()) {
   var payload=ContextGuardStatementInventory.request(input,evaluated,mapper);
   GroqResearchReplay.validateCaptured("context-condition-inventory",input,payload,passages,mapper);
   var output=GroqResearchRunnerTest.local(root,plan.path("output").asText());
   if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite captured request");
   Files.writeString(output,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));return;
  }
  if(plan.path("qualificationAudit").asBoolean()) {
   var payload=ContextGuardQualificationAudit.request(evaluated,scope,mapper);
   GroqResearchReplay.validateCaptured("context-qualification-audit",input,payload,passages,mapper);
   var output=GroqResearchRunnerTest.local(root,plan.path("output").asText());
   if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite captured request");
   Files.writeString(output,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));return;
  }
  if(plan.path("claimAudit").asBoolean()) {
   var payload=ContextGuardClaimAudit.request(input,evaluated,mapper);
   GroqResearchReplay.validateCaptured("context-claim-audit",input,payload,passages,mapper);
   var output=GroqResearchRunnerTest.local(root,plan.path("output").asText());
   if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite captured request");
   Files.writeString(output,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));return;
  }
  var reviewer=new ContextGuardReviewer("unused-offline","gemini-placeholder",URI.create("https://example.invalid"),mapper,null,(s,n)->{});
  if(input.path("questionReview").asBoolean())reviewer.withQuestionReview();
                if(input.has("crossSourceReview")&&!input.path("crossSourceReview").isBoolean())throw new IllegalArgumentException("crossSourceReview must be boolean");
                if(input.path("crossSourceReview").asBoolean())reviewer.withCrossSourceReview();
  byte[] initial=reviewer.request(evaluated,ContextGuard.unavailable());
  boolean listRepair=plan.path("repair").asBoolean()&&plan.path("listReviews").asBoolean();
  var payload=listRepair?ContextGuardListReview.repairRequest(reviewer,initial,input.path("previousReview"),evaluated,mapper):plan.path("repair").asBoolean()?ConditionRepairReplay.request(reviewer,input,evaluated,mapper):mapper.readTree(initial);
  boolean references=plan.path("quoteReferences").asBoolean();
  if(input.has("reviewSourceIds")) {
   if(!references||plan.path("repair").asBoolean()||plan.path("listReviews").asBoolean()||plan.path("cardAudit").asBoolean())throw new IllegalArgumentException("Unsupported scoped review combination");
   payload=ContextScopedReviewReplay.request(input,evaluated,payload,mapper);
  }
  if(references&&!listRepair)payload=ContextGuardQuoteReferences.request(payload,evaluated,mapper,input.path("wholeParagraphAnchor").asBoolean());
  boolean lists=plan.path("listReviews").asBoolean();
  if(lists&&!references)throw new IllegalArgumentException("List experiment requires reference contract");
  if(lists&&!listRepair)payload=ContextGuardListReview.request(payload,evaluated,mapper);
  boolean audit=plan.path("cardAudit").asBoolean();
  if(audit) {
   if(references||lists||plan.path("repair").asBoolean())throw new IllegalArgumentException("Card audit is a separate stage");
   payload=ContextGuardCardAudit.request(input,evaluated,mapper);
  }
  GroqResearchReplay.validateCaptured(audit?"context-card-audit":listRepair?"context-list-repair-references":lists?"context-list-references":references?(plan.path("repair").asBoolean()?"context-repair-references":"context-quote-references"):plan.path("repair").asBoolean()?"context-repair-replay":"context-review-replay",input,payload,passages,mapper);
  var output=GroqResearchRunnerTest.local(root,plan.path("output").asText());
  if(Files.exists(output))throw new IllegalStateException("Refusing to overwrite captured request");
  Files.writeString(output,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload));
 }
}
