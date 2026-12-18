package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Opt-in live research. Never runs in ordinary test/build or writes keys to artifacts. */
@EnabledIfEnvironmentVariable(named="SCROLLFACT_QUALITY_PLAN",matches=".+")
class QualityResearchRunnerTest {
    private final ObjectMapper mapper=new ObjectMapper().enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    // Free-tier availability checked on 2026-12-03; Hydrogen added 2026-12-07
    // after checking https://aistudio.google.com/docs/pricing#gemini-4-hydrogen.
    // Use only user-confirmed free projects; a free model name does not imply free billing.
    private static final Set<String> FREE_MODELS=Set.of("gemini-2.5-flash","gemini-3.5-flash-lite","gemini-3.1-flash-lite",
        "gemini-3.8-flash","gemini-3.6-flash","gemini-4-hydrogen","gemma-4-31b-it","gemma-4-26b-a4b-it");
    static boolean researchThinkingModel(String model) {
        return model.startsWith("gemini-3") || model.equals("gemini-4-hydrogen");
    }
    @Test void executeExplicitPlan() throws Exception {
        Path planPath=Path.of(System.getenv("SCROLLFACT_QUALITY_PLAN")).toAbsolutePath();
        var plan=mapper.readTree(Files.readAllBytes(planPath));Path root=planPath.getParent();
        ResearchStreamObservations.enabled(plan,mapper.createObjectNode());
        if (!plan.path("freeTierConfirmed").asBoolean()) throw new IllegalStateException("Free tier confirmation required");
        int maximum=plan.path("maximumHttpCalls").asInt(0);
        if(maximum<1 || maximum>30) throw new IllegalStateException("Research batch must have 1..30 HTTP calls");
        int reserve=plan.path("maximumCallsPerTask").asInt(2);
        ResearchCallBudget.validate(maximum, reserve);
        long attemptMs=plan.path("attemptMs").asLong(30000),budgetMs=plan.path("budgetMs").asLong(90000);
        if(attemptMs<1000||attemptMs>90000||budgetMs<attemptMs||budgetMs>210000)throw new IllegalStateException("Research timing out of range");
        Path ledgerPath=root.resolve("ledger.json");ArrayNode ledger=Files.exists(ledgerPath)?(ArrayNode)mapper.readTree(Files.readAllBytes(ledgerPath)):mapper.createArrayNode();
        ResearchMetrics.write(root,ledger,mapper);
        var callers=new HashMap<String,GeminiCaller>();var unavailable=new HashSet<String>();int used=0;
        for(var task:plan.path("tasks")) {
            boolean streamResponse=ResearchStreamObservations.enabled(plan,task);
            String label=task.path("label").asText(),model=task.path("model").asText(),credential=task.path("credential").asText("existing");
            if(!label.matches("[A-Za-z0-9._-]{1,80}") || !FREE_MODELS.contains(model)) throw new IllegalStateException("Unapproved research task/model");
            if(credential.equals("research-3")) throw new IllegalStateException("Research-3 requires separate exhausted-project fallback plan");
            if(unavailable.contains(credential)) continue;
            if(used+reserve>maximum) break;
            Path resultPath=root.resolve(label+"-response.json");
            if(Files.exists(resultPath) || ledger.findValuesAsText("label").contains(label)) continue;
            // Preserve a conservative shared RPM across separate research runner invocations.
            long now=System.currentTimeMillis();long latest=0;
            for(var prior:ledger) if(prior.path("credential").asText().equals(credential)) latest=Math.max(latest,prior.path("finishedAt").asLong());
            Path probeLedger=root.resolve("interactions-probe-ledger.json");
            if(Files.exists(probeLedger)) for(var prior:mapper.readTree(Files.readAllBytes(probeLedger)))
                if(prior.path("credential").asText().equals(credential)) latest=Math.max(latest,prior.path("finishedAt").asLong());
            if(now-latest<16_000) Thread.sleep(16_000-(now-latest));
            var caseData=mapper.readTree(Files.readAllBytes(root.resolve(task.path("case").asText())));
            if(task.path("sentenceFidelity").asBoolean()) {
                if(!Set.of("source-fidelity","source-support").contains(task.path("contract").asText()))
                    throw new IllegalArgumentException("sentenceFidelity requires source-fidelity or source-support");
                caseData=SourceFidelityResearch.sentenceInput(caseData,mapper);
                Files.writeString(root.resolve(label+"-review-input.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(caseData));
            }
            List<Passage> passages=ResearchPassages.read(caseData,mapper);
            var prompt=Files.readString(root.resolve(task.path("prompt").asText()));
            boolean propositionStances=task.path("contract").asText().equals("proposition-stances");
            boolean commentActions=task.path("contract").asText().equals("comment-actions");
            boolean pairReferences=task.path("pairReferences").asBoolean();
            boolean positionPair=task.path("contract").asText().equals("position-pair");
            boolean fixedTargetGroups=task.path("contract").asText().equals("fixed-target-groups");
            boolean positionTargets=task.path("contract").asText().equals("position-targets");
            boolean positionCluster=task.path("contract").asText().equals("position-cluster");
            boolean sourceCoverage=task.path("contract").asText().equals("source-coverage");
            boolean sourceFidelity=task.path("contract").asText().equals("source-fidelity");
            boolean sourceSupport=task.path("contract").asText().equals("source-support");
            boolean reviewPartition=task.path("contract").asText().equals("review-partition");
            boolean evidenceReview=task.path("contract").asText().equals("evidence-review");
            boolean anchorRelations=task.path("contract").asText().equals("context-anchors");
            boolean contextApplicability=task.path("contextApplicability").asBoolean();
            if(contextApplicability&&!anchorRelations)throw new IllegalArgumentException("contextApplicability requires context-anchors");
            if(contextApplicability) prompt+=ReadingAnchorRelationsResearch.APPLICABILITY_INSTRUCTIONS;
            boolean relationPlan=anchorRelations||task.path("contract").asText().equals("reading-relations");
            boolean sourceRelationCoverage=task.path("sourceRelationCoverage").asBoolean();
            if(sourceRelationCoverage&&(!relationPlan||anchorRelations||!task.path("relationReferences").asBoolean()||task.path("relationWholePassages").asBoolean()))throw new IllegalArgumentException("sourceRelationCoverage requires span-reference relations");
            boolean relationReferences=relationPlan&&task.path("relationReferences").asBoolean();
            boolean relationWholePassages=relationReferences&&task.path("relationWholePassages").asBoolean();
            boolean relationWordSpans=task.path("relationWordSpans").asBoolean();
            if(relationWordSpans&&(!relationReferences||relationWholePassages||anchorRelations))throw new IllegalArgumentException("word spans require direct reference relations");
            boolean questionPlan=task.path("contract").asText().equals("qa-plan");
            boolean questionProbe=task.path("contract").asText().equals("qa-probe");
            boolean questionWholePassages=(questionPlan||questionProbe)&&task.path("questionWholePassages").asBoolean();
            boolean clusterReplay=task.path("contract").asText().equals("perspective-cluster-replay");
            boolean contextObservationReplay=task.path("contract").asText().equals("context-observations-single-anchor");
            boolean contextDetails=task.path("contextDetails").asBoolean();
            if(contextDetails&&!contextObservationReplay)throw new IllegalArgumentException("contextDetails requires context-observations-single-anchor");
            if(contextDetails)prompt+=ContextDetailResearch.INSTRUCTIONS;
            boolean explanationReplay=task.path("contract").asText().equals("comment-explanations");
            boolean readingReplay=explanationReplay||task.path("contract").asText().equals("perspective-reading-replay");
            boolean productionPerspectives=task.path("contract").asText().equals("production-perspectives");
            boolean productionReader=task.path("contract").asText().equals("production-reader");
            boolean productionSources=task.path("contract").asText().equals("production-sources");
            boolean productionOriginal=task.path("contract").asText().equals("production-original");
            if (productionOriginal) ResearchCallBudget.remainingAfterNormalStages(reserve, passages);
            boolean contextCaptured=Set.of("context-quote-references","context-list-references","context-repair-references","context-list-repair-references","context-card-audit","context-qualification-audit","context-condition-inventory","context-condition-claim-review","context-pair-probe","context-condition-linker","context-connection-graph","context-graph-review","context-graph-anchor-review","context-claim-audit").contains(task.path("contract").asText());
            boolean productionContextReview=task.path("contract").asText().equals("production-context-review");
            boolean useCapturedThinking=ResearchCapturedThinking.enabled(task,contextCaptured);
            if(task.has("connectionGraphReview")&&(!task.path("connectionGraphReview").isBoolean()||!productionContextReview))
                throw new IllegalArgumentException("connectionGraphReview requires a boolean on production-context-review");
            if(task.path("connectionGraphReview").asBoolean()&&task.path("inventoryOnly").asBoolean())
                throw new IllegalArgumentException("connectionGraphReview cannot be combined with inventoryOnly");
            if(task.path("connectionGraphReview").asBoolean()&&task.has("conditionInventory")
                &&(!task.path("conditionInventory").isBoolean()||!task.path("conditionInventory").asBoolean()))
                throw new IllegalArgumentException("connectionGraphReview always collects conditionInventory");
            boolean productionNarrative=task.path("contract").asText().equals("production-narrative");
            boolean internalProductionStages=productionContextReview||productionNarrative||productionReader||productionSources||productionPerspectives||productionOriginal;
            if(streamResponse&&internalProductionStages)
                throw new IllegalArgumentException("streamResponse is supported for direct research calls, not internal production-stage calls");
            if(anchorRelations) prompt+=ReadingAnchorRelationsResearch.SELECTION_INSTRUCTIONS;
            boolean assignments=task.path("contract").asText().startsWith("assignment-");
            boolean contextReader=Set.of("context-reader","assignment-context-reader").contains(task.path("contract").asText());
            boolean commentCluster=task.path("contract").asText().equals("comment-cluster");
            boolean commentReadOnly=task.path("contract").asText().equals("comment-read");
            boolean commentPositions=task.path("contract").asText().equals("comment-positions");
            boolean semanticGroups=task.path("contract").asText().equals("semantic-groups");
            boolean listBoundaryNarrative=task.path("contract").asText().startsWith("list-boundary-narrative");
            boolean enforceListBoundary=!task.path("contract").asText().endsWith("-soft");
            boolean referenceReader=commentPositions||commentReadOnly||commentCluster||Set.of("reference-reader","assignment-reader").contains(task.path("contract").asText());
            var readerInput=(readingReplay||clusterReplay||semanticGroups||listBoundaryNarrative||referenceReader||productionContextReview||productionNarrative||productionReader||productionSources||productionPerspectives||productionOriginal||contextReader)?ReferenceReaderResearch.input(caseData,passages,mapper):null;
            if(contextReader) prompt=ContextReadingResearch.prompt(prompt);
            if(referenceReader) prompt=(task.path("replaceInstructions").asBoolean()?"":ReaderContract.INSTRUCTIONS)+(commentPositions ? "" : GeminiQuoteReferences.INSTRUCTIONS)+prompt;
            if(assignments) prompt+=CommentAssignmentsResearch.INSTRUCTIONS;
            boolean discourse=task.path("contract").asText().equals("discourse-narrative");
            boolean joint=discourse||task.path("contract").asText().equals("joint-narrative");
            boolean sourceBoundFrames=task.path("contract").asText().equals("source-bound-frames");
            boolean frames=sourceBoundFrames||task.path("contract").asText().equals("claim-frames");
            boolean planning=task.path("contract").asText().equals("planning");
            boolean boundaries=task.path("contract").asText().equals("boundaries");
            boolean evidencePlan=task.path("contract").asText().equals("evidence-plan");
            boolean review=Set.of("review","narrative-review").contains(task.path("contract").asText());
            boolean narrative=Set.of("narrative","narrative-review").contains(task.path("contract").asText());
            boolean unitRepair=task.path("contract").asText().equals("unit-repair");
            boolean reviewRefs=task.path("contract").asText().equals("source-review-refs");
            boolean sourceReview=task.path("contract").asText().equals("source-review");
            boolean literalReview=task.path("contract").asText().equals("literal-review");
            boolean edits=task.path("contract").asText().equals("narrative-edits");
            boolean editSourceReferences=edits&&task.path("editSourceReferences").asBoolean();
            boolean editTargetReferences=task.path("editTargetReferences").asBoolean();
            boolean hintTargetReferences=task.path("hintTargetReferences").asBoolean();
            if(hintTargetReferences&&(!editTargetReferences||caseData.path("appendOnlyEdits").asBoolean()))throw new IllegalArgumentException("hint references require replacement target edits");
            if(editTargetReferences&&!edits)throw new IllegalArgumentException("target references require narrative edits");
            boolean patch=task.path("contract").asText().equals("narrative-patch");
            boolean grouped=reviewRefs||sourceReview||literalReview||edits||unitRepair||patch||narrative||task.path("contract").asText().equals("grouped");
            var properties=new LinkedHashMap<String,Object>();
            if(review) properties.put("review",Map.of("type","array","items",Map.of("type","object","properties",Map.of(
                "sourceId",Map.of("type","string","enum",passages.stream().map(Passage::id).toList()),
                "sourceQuote",Map.of("type","string"),"issue",Map.of("type","string"),"correction",Map.of("type","string")),
                "required",List.of("sourceId","sourceQuote","issue","correction"),"additionalProperties",false)));
            properties.put("readingUnits",discourse?JointNarrativeResearch.discourseSchema(passages,mapper):joint?JointNarrativeResearch.schema(passages):narrative?NarrativeReadingResearch.schema(caseData,passages):grouped?GroupedReadingResearch.schema(caseData,passages):evidencePlan?ReadingUnitResearchPlan.schema(passages):boundaries||review?ReadingUnitContract.boundarySchema(passages):ReadingUnitContract.schema(passages));
            var schema=editTargetReferences?NarrativeEditTargets.schema(caseData,passages,mapper):editSourceReferences?NarrativeEditReferences.schema(caseData,passages,mapper):questionWholePassages?ReadingQuestionReferences.schema(questionPlan,caseData,mapper):anchorRelations?ReadingAnchorRelationsResearch.schema(caseData,mapper,contextApplicability):relationPlan?(relationReferences?ReadingRelationReferences.schema(mapper,relationWholePassages):ReadingRelationsResearch.schema()):evidenceReview?EvidenceReviewResearch.schema():contextReader?ContextReadingResearch.schema(readerInput,mapper):questionPlan?ReadingQuestionResearch.planSchema():questionProbe?ReadingQuestionResearch.schema(caseData):referenceReader?ReferenceReaderResearch.schema(readerInput,mapper,task.path("judgmentOrder").asText()):frames?Map.of("type","object","properties",Map.of("frames",sourceBoundFrames?ClaimFrameResearch.sourceBoundSchema(passages):ClaimFrameResearch.schema(passages)),"required",List.of("frames"),"additionalProperties",false):planning?Map.of("type","object","properties",Map.of("readingPlan",ReadingPlan.schema(passages)),"required",List.of("readingPlan"),"additionalProperties",false):reviewRefs?SourceReviewReferences.schema(caseData,passages):sourceReview?SourceReviewResearch.schema(caseData,passages):literalReview?LiteralReviewResearch.schema(caseData,passages):edits?NarrativeEditResearch.schema(caseData,passages):unitRepair?NarrativeUnitRepairResearch.schema(caseData,passages):patch?NarrativeRevisionResearch.schema(caseData,passages):Map.of("type","object","properties",properties,"required",review?List.of("review","readingUnits"):List.of("readingUnits"),"additionalProperties",false);
            if(editTargetReferences&&editSourceReferences) schema=NarrativeEditReferences.withoutSourceQuote(mapper.valueToTree(schema));
            if(hintTargetReferences) schema=NarrativeHintReferences.schema(mapper.valueToTree(schema),caseData,passages,mapper);
            if(propositionStances) schema=PropositionStanceResearch.schema();
            if(commentActions) schema=CommentActionsResearch.schema(caseData,task.path("actionConditions").asBoolean(),task.path("actionStances").asBoolean());
            if(positionPair) schema=pairReferences?PositionPairReferences.schema(mapper):PositionPairResearch.schema();
            if(positionCluster) schema=PositionClusterResearch.schema();
            if(positionTargets) schema=PositionTargetResearch.schema();
            if(fixedTargetGroups) schema=FixedTargetGroupsResearch.repairSchema(caseData,mapper);
            if(sourceCoverage) schema=SourceCoverageResearch.schema();
            if(sourceRelationCoverage)schema=SourceRelationCoverageResearch.schema(caseData,mapper,relationWordSpans);
            if(sourceFidelity) schema=task.path("fidelityEvidenceReferences").asBoolean()?FidelityEvidenceReferences.schema(mapper,task.path("relationReview").asBoolean()):SourceFidelityResearch.schema(task.path("relationReview").asBoolean(),task.path("quotedEvidence").asBoolean());
            if(reviewPartition)schema=ReviewPartitionResearch.schema(caseData,mapper);
            if(sourceSupport)schema=SourceSupportResearch.schema(caseData,mapper);
            if(task.path("questionPlanCoverage").asBoolean()) {
                if(!questionPlan||!questionWholePassages)throw new IllegalArgumentException("question coverage requires whole-passage plan");
                schema=QuestionPlanCoverageResearch.schema(mapper.valueToTree(schema),caseData,mapper);
                prompt+="\ncoverage에는 모든 원문 ID를 빠짐없이 키로 작성한다. 각 항목의 questionIds는 그 원문을 실제 답의 근거로 쓰는 질문 ID 목록이며 reason은 어떤 내용이 질문에 반영됐는지 설명한다. 질문으로 다루지 않은 원문은 빈 questionIds와 그 이유를 남긴다. 연결된 ID가 있다고 내용 전체가 보존된 것은 아니다. 제목이나 반복 소개를 억지로 질문으로 만들지 말고, 중요한 조건·값·주체를 빠뜨리지 않았는지 원문마다 점검한다.";
            }
            if(task.path("commitmentReview").asBoolean()) {
                if(!sourceFidelity)throw new IllegalArgumentException("commitmentReview requires source-fidelity");
                schema=FidelityCommitmentResearch.schema(mapper.valueToTree(schema),mapper);
            }
            if(assignments) schema=CommentAssignmentsResearch.schema(mapper.valueToTree(schema),readerInput,mapper);
            Map<String,Object> readerData=(contextReader||referenceReader)?new LinkedHashMap<>(contextReader?ContextReadingResearch.data(readerInput):ReferenceReaderResearch.data(readerInput)):null;
            if(task.path("sourceAuthors").asBoolean()) {
                if(readerData==null)throw new IllegalArgumentException("sourceAuthors requires a research reader input");
                readerData.put("sourceAuthors",SourceAuthorsResearch.input(caseData,passages));
                prompt+="\nsourceAuthors는 원래 플랫폼이 제공한 작성자 식별자다. 없는 정보는 모름이며 인용된 이름에서 작성자를 추정하지 않는다. 동일 작성자도 입장이 바뀔 수 있고 서로 다른 작성자도 같은 의견일 수 있다. 인용 표시와 자신의 답변을 함께 읽는다.";
            }
            Map<String,Object> narrativeData = (semanticGroups||listBoundaryNarrative) ? Map.of("document",readerInput.document(),
                "passages",readerInput.passages().stream().map(p -> Map.of("id",p.id(),"text",p.text())).toList(),
                "sources",List.of(),"context",readerInput.context()) : null;
            if(task.path("claimFrameGuidance").asBoolean()) {
                if(narrativeData==null)throw new IllegalArgumentException("claimFrameGuidance requires research narrative");
                narrativeData=new LinkedHashMap<>(narrativeData);
                narrativeData.put("claimFrameGuidance",ClaimFrameResearch.guidance(caseData.path("claimFrames"),passages));
            }
            if(task.path("narrativeContextPassages").asBoolean()) {
                if(narrativeData==null||!caseData.path("contextPassages").isArray())throw new IllegalArgumentException("context passages require research narrative");
                var contextPassages=mapper.createArrayNode();var contextIds=new HashSet<String>();
                for(var p:caseData.path("contextPassages")) {
                    String id=p.path("id").asText(),text=p.path("text").asText();
                    if(id.isBlank()||text.isBlank()||!contextIds.add(id))throw new IllegalArgumentException("Invalid context passage");
                    contextPassages.addObject().put("id",id).put("text",text);
                }
                narrativeData=new LinkedHashMap<>(narrativeData);narrativeData.put("contextPassages",contextPassages);
                prompt+="\npassages는 이번에 해설할 원문 범위이며 contextPassages는 전체 글의 주변 문맥이다. 전체 문맥으로 지시어와 조건을 이해하되 출력 sourceIds/endSourceId는 passages에 있는 ID만 사용한다. 주변 원문의 독립 사건을 이번 범위에 옮겨 쓰지 않는다. passages의 모든 내용은 여전히 설명해야 한다.";
            }
            if(task.path("relationGuidance").asBoolean()) {
                if(narrativeData==null&&!commentPositions)throw new IllegalArgumentException("relationGuidance requires narrative or comment positions data");
                var relations=ReadingRelationsResearch.validate(caseData,caseData);
                if(commentPositions)readerData.put("relationGuidance",relations);
                else {narrativeData=new LinkedHashMap<>(narrativeData);narrativeData.put("relationGuidance",relations);}
            }
            if (task.path("templateHints").asBoolean()) {
                if (narrativeData == null) throw new IllegalArgumentException("templateHints requires a narrative research task");
                narrativeData = new LinkedHashMap<>(narrativeData);
                narrativeData.put("templateExampleHints", TemplateExampleHintsResearch.collect(readerInput.passages()));
                prompt += TemplateExampleHintsResearch.INSTRUCTIONS;
            }
            var evidenceRefs=task.path("evidenceReferences").asBoolean()?new GeminiEvidenceReferences(readerInput):null;
            if(evidenceRefs!=null) {
                schema=evidenceRefs.schema(mapper.valueToTree(schema),mapper);readerData.put("sources",evidenceRefs.data());prompt+=GeminiEvidenceReferences.INSTRUCTIONS;
            }
            boolean commentPlan=task.path("commentPlan").asBoolean();
            if(commentPlan) {schema=GeminiCommentPlan.schema(mapper.valueToTree(schema),readerInput,mapper);prompt+=GeminiCommentPlan.INSTRUCTIONS;}
            if(commentCluster) {
                var clusterSchema=(ObjectNode)mapper.valueToTree(schema);
                ((ObjectNode)clusterSchema.path("properties")).remove("blocks");
                clusterSchema.set("required",mapper.valueToTree(List.of("perspectiveGroups","commentAssignments")));
                schema=clusterSchema;
                readerData.put("commentReadings",caseData.path("commentReadings"));
                readerData.put("context",readerInput.context());
            }
            boolean commentReadings=task.path("commentReadings").asBoolean();
            if(commentReadings) {
                schema=CommentReadingResearch.schema(mapper.valueToTree(schema),readerInput,mapper);
                prompt+=CommentReadingResearch.INSTRUCTIONS;
                readerData.put("context",readerInput.context());
            }
            if(commentReadOnly) {
                var only=(ObjectNode)mapper.valueToTree(schema);
                var props=mapper.createObjectNode();props.set("commentReadings",only.at("/properties/commentReadings"));
                only.set("properties",props);only.set("required",mapper.valueToTree(List.of("commentReadings")));schema=only;
                prompt+="\n이번 호출은 commentReadings만 반환한다. 그룹/배정/blocks/checks는 출력하지 않는다. 원문의 댓글을 정확히 읽는 일만 수행한다.";
            }
            var positionRefs=commentPositions?new GeminiQuoteReferences(readerInput,task.path("commentLineBoundaries").asBoolean()):null;
            if (commentPositions) {
                schema=CommentPositionsResearch.schema(readerInput,mapper,positionRefs);
                readerData.put("blocks",positionRefs.blocks(readerInput));
                prompt+=CommentPositionsResearch.INSTRUCTIONS;
                if(task.path("commentCoverage").asBoolean()) {
                    schema=CommentCoverageResearch.schema(readerInput,mapper,positionRefs);
                    prompt+=CommentCoverageResearch.INSTRUCTIONS;
                    if(task.path("compactCoverage").asBoolean()) {
                        schema=CommentCoverageResearch.compactSchema(readerInput,mapper,positionRefs);
                        prompt+="\n이번 coverage 전송 형식은 객체가 아닌 배열이다. 각 항목은 commentId, quoteRef, treatment, positionIndexes를 가진다. 모든 개별 구절을 정확히 한 번씩 기록한다. all은 사용하지 않는다.";
                    }
                }
                readerData.put("context",readerInput.context());
                readerData.put("sources",List.of());
                if (task.has("focusComment")) {
                    String id=task.path("focusComment").asText();
                    var passage=readerInput.passages().stream().filter(p -> p.id().equals(id)&&id.startsWith("comment-")).findFirst().orElseThrow();
                    var windows=CommentWindowResearch.split(passage.text(),task.path("focusChars").asInt(1800));
                    int index=task.path("focusIndex").asInt(-1);
                    if(index<0||index>=windows.size()) throw new IllegalArgumentException("Invalid focus index");
                    var window=windows.get(index);
                    readerData.put("focusWindow",Map.of("commentId",id,"index",index,"count",windows.size(),"start",window.start(),"end",window.end(),"text",window.text()));
                    prompt+=CommentWindowResearch.INSTRUCTIONS;
                }
                if (task.path("quoteRoles").asBoolean()) {
                    readerData.put("quoteRoles",CommentPositionsResearch.quoteRoles(readerInput,positionRefs));
                    prompt+="\nquoteRoles의 quoted는 HTML에서 인용된 구절이며 작성자의 입장을 인증하지 않는다. mixed에는 인용과 비인용이 함께 있다. unmarked도 작성자의 동의를 보장하지 않는다. 인용된 주장과 작성자의 수용/반박을 구별하며 타인의 인용만으로 작성자 입장을 만들지 않는다. 원문의 선택 사항을 의무로 바꾸지 않고 조건을 유지한다.";
                }
            }
            if (semanticGroups) schema=SemanticGroupResearch.schema();
            if (listBoundaryNarrative) schema=ListBoundaryNarrativeResearch.schema(readerInput,mapper,enforceListBoundary);
            if(task.path("localNarrativeReferences").asBoolean()) {
                if(!listBoundaryNarrative)throw new IllegalArgumentException("local references require research narrative");
                schema=ListBoundaryNarrativeResearch.localReferenceSchema(readerInput,mapper,enforceListBoundary);
            }
            if(task.path("narrativeLineDetails").asBoolean()) {
                if(!semanticGroups)throw new IllegalArgumentException("line details require semantic-groups research");
                schema=NarrativeLineDetailsResearch.schema(mapper.valueToTree(schema),passages,mapper);
                narrativeData=new LinkedHashMap<>(narrativeData);
                narrativeData.put("sourceLineCatalog",NarrativeLineDetailsResearch.catalog(passages));
                prompt+="\nparagraphs에는 lineRefs 배열도 작성한다. sourceLineCatalog는 원문의 목록 줄과 ID다. 의미 소속이 불명확한 양식·설정·조건의 항목은 임의로 합쳐 쓰지 말고 해당 원문 줄 ID를 lineRefs로 선택한다. 서버가 원래 항목명과 값을 그대로 붙인다. 선택한 항목 내용을 text에서 다시 풀어 쓰지 않는다. text는 항목을 읽는 데 필요한 상황과 흐름을 자연스럽게 설명한다. 해설을 전부 원문 복사로 대체하지 않는다. 각 줄은 자기 단위의 원문만 선택하고 중복 선택하지 않는다. 사용할 항목이 없으면 빈 배열이다. 코드 블록의 줄은 목록 후보가 아니다.";
            }
            if(task.path("narrativeDetails").asBoolean()) {
                if(!listBoundaryNarrative)throw new IllegalArgumentException("narrativeDetails requires research narrative");
                schema=NarrativeDetailsResearch.schema(mapper.valueToTree(schema),mapper);
                prompt+="\n이번 paragraphs 항목은 sourceIds/text/details를 가진다. text는 상황과 관계를 연결하는 해설이며 details는 각각 sourceIds/text를 가진 독립 세부 항목 배열이다. 병렬 조건·일정·정책은 details로 나누고 각 항목에 실제 원문을 연결한다. 조건·시점·발언자·예외를 빼지 않는다. 세부항목이 없으면 details는 빈 배열, 도입문이 없으면 text는 빈 문자열/sourceIds는 빈 배열이다. 목록 기호는 서버가 추가하므로 직접 붙이지 않는다. 원문 단위의 연속 범위·전체 내용 보존 규칙은 그대로다.";
            }
            if(task.path("positionRows").asBoolean()) {
                if(!commentPositions||task.path("commentCoverage").asBoolean())throw new IllegalArgumentException("positionRows requires plain comment positions");
                schema=CommentPositionRows.schema(mapper.valueToTree(schema),mapper);
                prompt+="\n이번 전송 형식에서 commentPositions는 객체가 아닌 배열이다. 각 항목은 commentId와 positions를 가진다. 모든 댓글 ID를 정확히 한 번 포함하며 원문 참조는 해당 댓글 blocks에 있는 quoteRef만 선택한다. 다른 의미 계약은 그대로다.";
            }
            if(task.path("positionClauses").asBoolean()) {
                if(!task.path("positionRows").asBoolean())throw new IllegalArgumentException("positionClauses requires positionRows");
                schema=CommentPositionClauses.schema(mapper.valueToTree(schema),mapper);
                prompt+="\n이번 전송에서 position은 문자열 대신 설명 조항 배열이다. 각 조항은 text와 해당 원문의 quoteRefs를 갖는다. 한 대상 안의 적용 경우/규칙을 각각 설명 조항으로 보존하며, 한 줄 총평으로 대체하지 않는다. 일반 발언은 한 조항이어도 된다. 한 조항의 의무/권고/허용/금지 및 조건/예외/범위를 유지한다. positionQuoteRefs는 따로 반환하지 않는다. 서버가 각 조항의 참조를 보존한다. 독립적인 대상만 positions로 나누고 같은 정책의 적용 경우는 position 배열 안에 둔다.";
            }
            if(task.path("qualificationReferences").asBoolean()) {
                if(!task.path("positionRows").asBoolean()||task.path("positionClauses").asBoolean())throw new IllegalArgumentException("qualificationReferences requires plain positionRows");
                schema=CommentQualificationReferences.schema(mapper.valueToTree(schema),mapper);
                prompt+="\n각 입장은 qualificationQuoteRefs도 반환한다. qualification이 비어 있으면 빈 배열, 조건이나 예외를 설명하면 그것을 실제로 말하는 같은 댓글의 quoteRef를 모두 선택한다. positionQuoteRefs는 작성자 본인 입장의 참조이며 조건 참조로 대신하지 않는다. 원문에 없는 조건을 만들거나 참조만 추가해 내용 누락을 숨기지 않는다.";
            }
            if(hintTargetReferences)prompt+="\n각 hintReviews 항목은 draftQuote 대신 targetIds에 해당 editTargets 문장 ID 목록을 반환한다. repaired는 이번에 해당 원문 근거로 수정한 문장들, preserved는 수정하지 않은 근거 문장들이다. unresolved는 빈 목록이다. 인용문을 다시 생성하지 않는다. ID 연결은 의미 정확성 인증이 아니므로 조건과 가능성도 원문과 대조한다.";
            if(editTargetReferences)prompt+="\n이번 전송은 oldText 대신 editTargets의 targetId를 반환한다. targetId는 서버가 제공한 해설 문장 식별자이며 paragraphId와 함께 일치해야 한다. newText에는 그 문장 전체를 대체할 내용을 쓴다. 수정하지 않는 문장은 그대로 남는다. 같은 targetId를 여러 번 수정하지 않는다. sourceId와 sourceQuote는 원문 근거이며 기존 계약을 유지한다. 문장이 정확한 경우에는 수정하지 않는다.";
            if(editSourceReferences)prompt+="\n원문 근거는 sourceId만 선택한다. 이번 전송에서는 sourceQuote를 반환하지 않는다. 서버가 해당 원문 문단 전체를 정확히 복원한다. 해설 문장을 원문으로 간주하지 않는다. sourceId가 연결된다는 사실만으로 수정 내용이 의미적으로 옳다는 뜻은 아니며 실제 원문의 조건·범위를 대조해야 한다.";
            if(caseData.path("appendOnlyEdits").asBoolean()){if(!editTargetReferences)throw new IllegalArgumentException("append-only edits require target references");prompt+="\n이번 요청은 누락 보완 전용이다. newText 대신 addition에 추가할 설명만 반환한다. 서버가 기존 문장 뒤에 붙이며 기존 문장을 삭제하거나 바꾸지 않는다. 원래 문장을 그대로 다시 쓰지 말고 필요한 새 설명만 추가한다. 기존 설명이 틀려 교체가 필요하면 이 경로에서 덧붙여 모순을 만들지 말고 수정하지 않는다.";}
            var generation=new LinkedHashMap<String,Object>();
            generation.put("responseMimeType","application/json");
            String schemaMode=task.path("schemaMode").asText("constrained");
            if(!Set.of("constrained","json-only").contains(schemaMode)) throw new IllegalStateException("Unknown schema mode");
            if(schemaMode.equals("constrained")) generation.put("responseJsonSchema",schema);
            int maxOutput=task.path("maxOutputTokens").asInt(16000);
            if(maxOutput<512||maxOutput>16000) throw new IllegalStateException("Research output limit out of range");
            generation.put("maxOutputTokens",maxOutput);generation.put("candidateCount",1);
            if(task.has("temperature")) {
                double temperature=task.path("temperature").asDouble(-1);
                if(temperature<0||temperature>2) throw new IllegalStateException("Research temperature out of range");
                generation.put("temperature",temperature);
            }
            String thinking=task.path("thinkingLevel").asText("");
            if(!thinking.isEmpty()) {
                if(!Set.of("LOW","MEDIUM","HIGH").contains(thinking)||!researchThinkingModel(model)) throw new IllegalStateException("Unsupported research thinking configuration");
                generation.put("thinkingConfig",Map.of("thinkingLevel",thinking));
            }
            var body=mapper.writeValueAsBytes(Map.of("systemInstruction",Map.of("parts",List.of(Map.of("text",prompt))),
                "contents",List.of(Map.of("role","user","parts",List.of(Map.of("text",mapper.writeValueAsString(reviewPartition?ReviewPartitionResearch.input(caseData,mapper):questionPlan&&task.path("sourceOnlyQuestionPlan").asBoolean()?ReadingQuestionResearch.sourceOnlyPlanInput(caseData,mapper):propositionStances?PropositionStanceResearch.input(caseData,mapper):fixedTargetGroups&&task.path("sourceOnlyGrouping").asBoolean()?SourceOnlyGroupInput.prepare(caseData,mapper,task.path("sourceQuoteRoles").asBoolean()):positionPair?(pairReferences?PositionPairReferences.input(caseData,mapper):PositionPairResearch.input(caseData,mapper)):questionProbe?ReadingQuestionResearch.probeInput(caseData,mapper):anchorRelations?ReadingAnchorRelationsResearch.input(caseData,mapper):relationPlan?(relationReferences?ReadingRelationReferences.input(caseData,mapper,relationWholePassages,relationWordSpans):ReadingRelationsResearch.input(caseData,mapper)):(sourceFidelity||sourceCoverage||sourceSupport)?SourceLineLayoutResearch.input(caseData,mapper,task.path("sourceLineLayout").asBoolean()):(semanticGroups||listBoundaryNarrative)?narrativeData:(contextReader||referenceReader)?readerData:reviewRefs?SourceReviewReferences.input(caseData,passages):sourceReview?NarrativeEditResearch.input(caseData,passages):literalReview?LiteralReviewResearch.input(caseData,passages):edits?(editTargetReferences?NarrativeEditTargets.input(caseData,passages):NarrativeEditResearch.input(caseData,passages)):unitRepair?NarrativeUnitRepairResearch.input(caseData,passages):patch?NarrativeRevisionResearch.input(caseData,passages):grouped?GroupedReadingResearch.input(caseData,passages):caseData))))),
                "generationConfig",generation));
            if(clusterReplay) {
                var replay=(ObjectNode)mapper.readTree(body);
                replay.set("contents",mapper.valueToTree(List.of(Map.of("role","user","parts",List.of(Map.of("text",
                    mapper.writeValueAsString(PerspectiveClusterReplay.data(readerInput,caseData.path("commentReadings"),mapper))))))));
                ((ObjectNode)replay.path("generationConfig")).set("responseJsonSchema",PerspectiveClusterReplay.schema(readerInput,mapper));
                body=mapper.writeValueAsBytes(replay);
            }
            if(readingReplay) {
                var replay=(ObjectNode)mapper.readTree(body);
                ((ObjectNode)replay.at("/contents/0/parts/0")).put("text",
                    mapper.writeValueAsString(GroqResearchReplay.perspectiveReadingData(readerInput,mapper)));
                ((ObjectNode)replay.path("generationConfig")).set("responseJsonSchema",explanationReplay?CommentExplanationResearch.schema(readerInput,mapper):GroqResearchReplay.perspectiveReadingSchema(readerInput,mapper));
                if(!explanationReplay)GroqResearchReplay.validateCaptured("perspective-reading-replay",caseData,replay,passages,mapper);
                body=mapper.writeValueAsBytes(replay);
            }
            if(contextObservationReplay) {
                var replay=(ObjectNode)mapper.readTree(body);
                ((ObjectNode)replay.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(ContextObservationResearch.input(caseData,mapper)));
                ((ObjectNode)replay.path("generationConfig")).set("responseJsonSchema",ContextObservationResearch.singleAnchorSchema(caseData,mapper));
                GroqResearchReplay.validateCaptured("context-observations-single-anchor",caseData,replay,passages,mapper);
                if(contextDetails)((ObjectNode)replay.path("generationConfig")).set("responseJsonSchema",ContextDetailResearch.schema(caseData,mapper));
                body=mapper.writeValueAsBytes(replay);
            }
            if(contextCaptured) {
                var captured=mapper.readTree(Files.readAllBytes(GroqResearchRunnerTest.local(root,task.path("request").asText())));
                GroqResearchReplay.validateCaptured(task.path("contract").asText(),caseData,captured,passages,mapper);
                // Provider configuration differs; original, instructions and schema do not.
                captured=ResearchCapturedThinking.configure(captured,model,thinking,useCapturedThinking,mapper);
                body=mapper.writeValueAsBytes(captured);
            }
            body=ResearchRequestOrder.normalize(body,mapper);
            var caller=callers.computeIfAbsent(credential,k->new GeminiCaller(new GeminiCallPolicy(Math.min(2,reserve),reserve,attemptMs,budgetMs,4,1500,180000,1)));
            var budget=caller.budget();var record=mapper.createObjectNode().put("label",label).put("model",model).put("credential",credential).put("startedAt",System.currentTimeMillis());
            var stream=streamResponse?ResearchStreamObservations.start(record.path("startedAt").asLong()):null;
            record.put("streamResponse",streamResponse).put("transportMode",internalProductionStages?"internal_production_stages":streamResponse?"streamGenerateContent_sse":"generateContent");
            record.put("contract",task.path("contract").asText());
            if(contextCaptured)record.put("useCapturedThinking",useCapturedThinking);
            record.put("caseSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(root.resolve(task.path("case").asText())))));
            record.put("promptSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(prompt.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
            record.put("sourceCount",passages.size());
            record.put("bodySourceCount",ReadingNarrative.body(passages).size());
            record.put("commentSourceCount",passages.stream().filter(p->p.id().startsWith("comment-")).count());
            record.put("sourceCharacters",passages.stream().mapToLong(p -> p.text().length()).sum());
            var thinkingMetadata=new ResearchThinkingMetadata(record,thinking,
                productionContextReview||productionNarrative||productionPerspectives);
            if(!internalProductionStages)thinkingMetadata.finalRequest(body,mapper);
            record.put("schemaMode",schemaMode);
            record.put("attemptMs",attemptMs).put("budgetMs",budgetMs);
            record.put("maximumHttpCalls",reserve);
            if(task.path("contract").asText().equals("context-graph-anchor-review")) {
                var prepared=mapper.readTree(mapper.readTree(body).at("/contents/0/parts/0/text").asText());
                record.put("generationScope","selected_graph_anchors");
                record.set("selectedAnchorSourceIds",prepared.path("selectedAnchorSourceIds").deepCopy());
                record.put("selectedAnchorCount",prepared.path("selectedAnchorSourceIds").size());
                record.put("graphAnchorCount",prepared.path("allAnchorSourceIds").size());
                record.put("graphProposalCount",prepared.path("connectionProposals").size());
                record.put("presentationFidelity",caseData.path("presentationFidelity").asBoolean());
            }
            if (productionOriginal) {
                record.put("minimumStageHttpCalls", ResearchCallBudget.originalMinimum(passages));
                record.put("additionalCallAllowance", ResearchCallBudget.remainingAfterNormalStages(reserve, passages));
            }
            if(task.has("temperature")) record.put("temperature",task.path("temperature").asDouble());
            if(referenceReader) record.put("judgmentOrder",task.path("judgmentOrder").asText("production_default"));
            // Request body contains the authorized research input and schema, never authentication headers.
            if(!productionContextReview&&!productionNarrative&&!productionReader&&!productionSources&&!productionPerspectives&&!productionOriginal) {
                Files.write(root.resolve(label+"-request.json"),body);
                record.put("requestOrderingVersion","research-stable-v1");
                record.put("requestSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(body)));
            }
            ledger.add(record);Files.writeString(ledgerPath,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(ledger));
            try {
                String key=key(root,credential,plan);
                if(productionContextReview) {
                    record.put("requestImplementation","ContextGuardReviewer");
                    var stageCounts=new HashMap<String,Integer>();
                    java.util.function.BiConsumer<String,JsonNode> observeContext=(stage,data)->{
                        try {
                            thinkingMetadata.productionEvent(stage,data);
                            byte[] snapshot=mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(data);
                            Files.write(root.resolve(label+"-"+stage+".json"),snapshot);
                            int sequence=stageCounts.merge(stage,1,Integer::sum);
                            Files.write(root.resolve(label+"-"+stage+"-"+sequence+".json"),snapshot);
                            if(stage.equals("context-review-request")) {
                                record.put("productionPromptSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(data.at("/systemInstruction/parts/0/text").asText().getBytes(java.nio.charset.StandardCharsets.UTF_8))));
                                record.set("productionGenerationConfig",data.path("generationConfig"));
                            }
                        } catch(java.security.NoSuchAlgorithmException failure){throw new IllegalStateException(failure);}
                        catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
                    };
                    JsonNode checkpoint=null;
                    if(task.has("inventoryCheckpoint")) {
                        checkpoint=mapper.readTree(Files.readAllBytes(GroqResearchRunnerTest.local(root,task.path("inventoryCheckpoint").asText())));
                        if(task.has("inventoryCheckpointRequest")) {
                            var savedRequest=mapper.readTree(Files.readAllBytes(GroqResearchRunnerTest.local(root,task.path("inventoryCheckpointRequest").asText())));
                            checkpoint=ContextInventoryCheckpoint.fromRecordedRequest(savedRequest,checkpoint,readerInput,mapper);
                        }
                        ContextInventoryCheckpoint.checked(checkpoint,readerInput,mapper);
                        record.put("checkpointValidated",true);
                    }
                    if(task.path("inventoryOnly").asBoolean()) {
                        int batchSize=task.path("inventoryBatchSize").asInt(ContextGuardInventoryCollector.DEFAULT_MAX_INSPECTIONS_PER_CALL);
                        record.put("requestImplementation","ContextGuardInventoryCollector");
                        record.put("inventoryBatchSize",batchSize);
                        var collected=new ContextGuardInventoryCollector(mapper,caller,batchSize)
                            .collect(readerInput,key,model,GeminiReader.endpoint(model),budget,observeContext,checkpoint);
                        record.set("usage",mapper.valueToTree(Map.of("promptTokenCount",collected.inputTokens(),"outputIncludingThoughts",collected.outputTokens())));
                        record.put("status",collected.failureCode()==null?"inventory_collected_not_quality_pass":"inventory_partial");
                        if(collected.failureCode()!=null)record.put("failureCode",collected.failureCode());
                        continue;
                    }
                    var reviewer=new ContextGuardReviewer(key,model,GeminiReader.endpoint(model),mapper,caller,observeContext);
                    if(task.path("connectionGraphReview").asBoolean()) {
                        if(task.has("presentationFidelity")&&!task.path("presentationFidelity").isBoolean())
                            throw new IllegalArgumentException("presentationFidelity must be a boolean");
                        reviewer.withConnectionGraphReview(task.path("presentationFidelity").asBoolean(true));
                        record.put("requestImplementation","ContextGuardGraphReviewer").put("connectionGraphReview",true);
                    }
                    boolean collectConditions=task.path("conditionInventory").asBoolean(true);
                    record.put("conditionInventory",collectConditions);
                    if(collectConditions) {
                        int batchSize=task.path("inventoryBatchSize").asInt(ContextGuardInventoryCollector.DEFAULT_MAX_INSPECTIONS_PER_CALL);
                        record.put("inventoryBatchSize",batchSize);
                        reviewer.withConditionInventory(batchSize);
                    }
                    if(task.path("taskPromptLast").asBoolean()) {reviewer.withTaskPromptLast();record.put("taskPromptLast",true);}
                    if(task.path("wholeParagraphAnchor").asBoolean()) {reviewer.withWholeParagraphAnchor();record.put("wholeParagraphAnchor",true);}
                    if(task.path("questionReview").asBoolean()) {reviewer.withQuestionReview();record.put("questionReview",true);}
                    if(task.path("readingPathReview").asBoolean()) {reviewer.withReadingPathReview();record.put("readingPathReview",true);}
                    if(task.path("crossSourceReview").asBoolean()) {
                        reviewer.withCrossSourceReview();record.put("crossSourceReview",true);
                    }
                    if(task.path("inspectionEvidence").asBoolean()) {
                        reviewer.withInspectionEvidence();record.put("inspectionEvidence",true);
                    }
                    var candidates=ContextGuard.read(caseData.has("candidateCards")?caseData.path("candidateCards"):mapper.createArrayNode(),readerInput);
                    var result=reviewer.review(readerInput,candidates,budget,checkpoint);
                    Files.write(root.resolve(label+"-review-report.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(result.report()));
                    record.set("usage",mapper.valueToTree(Map.of("promptTokenCount",result.inputTokens(),"outputIncludingThoughts",result.outputTokens())));
                    record.put("status",result.report().status().equals("completed")?"review_completed_not_quality_pass":"review_partial");continue;
                }
                if(productionOriginal) {
                    // Same coordinator and providers as HTTP original. The experiment shares a stricter
                    // whole-task HTTP budget instead of granting each stage a fresh production budget.
                    var reader=new GeminiReader(key,model,GeminiReader.endpoint(model),mapper,caller);
                    java.util.function.BiConsumer<String,JsonNode> observe=(stage,data)->{
                        try {thinkingMetadata.productionEvent(stage,data);Files.write(root.resolve(label+"-"+stage+".json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(data));}
                        catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
                    };
                    var original=new OriginalContentAnalysis(in->{
                        var result=reader.analyzeSources(in,budget);
                        observe.accept("source-completion",mapper.valueToTree(result));return result;
                    },in->{
                        var result=new GeminiNarrativeReader(key,model,GeminiReader.endpoint(model),mapper,caller,
                            (stage,data)->observe.accept("body-"+stage,data)).analyze(in,budget);
                        observe.accept("body-completion",mapper.valueToTree(result));return result;
                    },in->{
                        var result=new GeminiPerspectiveReader(key,model,GeminiReader.endpoint(model),mapper,caller,
                            (stage,data)->observe.accept("opinion-"+stage,data)).analyze(in,budget);
                        observe.accept("opinion-completion",mapper.valueToTree(result));return result;
                    });
                    record.put("requestImplementation","OriginalContentAnalysis");
                    record.put("budgetScope","research_shared_whole_task");
                    var result=original.analyze(readerInput);
                    observe.accept("original-output",mapper.valueToTree(result));
                    record.set("stages",mapper.valueToTree(result.stages()));
                    record.set("usage",mapper.valueToTree(Map.of("promptTokenCount",result.inputTokens(),"outputIncludingThoughts",result.outputTokens())));
                    record.put("status","original_validated");continue;
                }
                if(productionPerspectives) {
                    record.put("requestImplementation","GeminiPerspectiveReader");
                    var reader=new GeminiPerspectiveReader(key,model,GeminiReader.endpoint(model),mapper,caller,(stage,data)->{
                        try {thinkingMetadata.productionEvent(stage,data);Files.write(root.resolve(label+"-"+stage+".json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(data));}
                        catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
                    });
                    var completion=reader.analyze(readerInput,budget);
                    Files.write(root.resolve(label+"-perspectives.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(completion.perspectives()));
                    Files.write(root.resolve(label+"-comment-interpretations.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(completion.commentInterpretations()));
                    record.put("requestImplementation","GeminiPerspectiveReader");
                    record.set("usage",mapper.valueToTree(Map.of("promptTokenCount",completion.inputTokens(),"outputIncludingThoughts",completion.outputTokens())));
                    record.put("status","perspectives_validated");continue;
                }
                if(productionReader||productionSources) {
                    String sourceInstructions=SourceInspectionContract.INSTRUCTIONS;
                    if(task.has("sourceInstructions")) {
                        if(!productionSources)throw new IllegalArgumentException("sourceInstructions requires production-sources");
                        sourceInstructions=Files.readString(root.resolve(task.path("sourceInstructions").asText()));
                    }
                    record.put("sourceInstructionsSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                        .digest(sourceInstructions.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
                    var reader=new GeminiReader(key,model,GeminiReader.endpoint(model),mapper,caller,sourceInstructions);
                    var completion=productionSources?reader.analyzeSources(readerInput,budget):reader.analyze(readerInput,budget);
                    Files.write(root.resolve(label+"-reader-output.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(completion.output()));
                    record.put("requestImplementation","GeminiReader");record.set("usage",mapper.valueToTree(Map.of("promptTokenCount",completion.inputTokens(),"outputIncludingThoughts",completion.outputTokens())));
                    record.put("status",productionSources?"source_inspection_validated":"reader_validated");continue;
                }
                if(productionNarrative) {
                    var events=record.putArray("progressEvents");
                    var observedInput=new EvaluationInput(readerInput.document(),readerInput.passages(),readerInput.sources(),readerInput.images(),p->{
                        events.addObject().put("stage",p.stage()).put("attempt",p.attempt()).put("maxAttempts",p.maxAttempts()).put("at",System.currentTimeMillis());
                    },readerInput.context());
                    var reader=new GeminiNarrativeReader(key,model,GeminiReader.endpoint(model),mapper,caller,(stage,data)->{
                        try {
                            thinkingMetadata.productionEvent(stage,data);
                            byte[] observed=mapper.writeValueAsBytes(data);
                            Files.write(root.resolve(label+"-"+stage+".json"),observed);
                            if(stage.equals("initial-request") || (task.has("replayNarrativeDraft") && (stage.equals("repair-request")||stage.equals("boundary-repair-request")))) {
                                Files.write(root.resolve(label+"-request.json"),observed);
                                record.put("actualSystemInstructionSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(
                                    data.at("/systemInstruction/parts/0/text").asText().getBytes(java.nio.charset.StandardCharsets.UTF_8))));
                                record.put("requestSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(observed)));
                                // Comparison only: do not change the actual production request or its captured bytes.
                                record.put("normalizedRequestSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(ResearchRequestOrder.normalize(observed,mapper))));
                                record.put("normalizedRequestVersion","research-stable-v1");
                            }
                        } catch(Exception failure) {throw new IllegalStateException("Narrative observation could not be saved",failure);}
                    });
                    record.put("requestImplementation","GeminiNarrativeReader");
                    record.put("generationScope","initial_and_optional_repair");
                    ReadingNarrative.Completion completion;
                    if(task.has("replayNarrativeDraft")) {
                        byte[] draftBytes=Files.readAllBytes(root.resolve(task.path("replayNarrativeDraft").asText()));
                        var replay=mapper.readTree(draftBytes).path("readingUnits");
                        if(!replay.isArray())throw new IllegalArgumentException("Replay requires readingUnits draft");
                        record.put("replayDraftSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(draftBytes)));
                        record.put("generationScope","repair_only_saved_draft");
                        var drafts=mapper.convertValue(replay,mapper.getTypeFactory().constructCollectionType(List.class,ReadingNarrative.Draft.class));
                        @SuppressWarnings("unchecked") List<ReadingNarrative.Draft> typedDrafts=(List<ReadingNarrative.Draft>)drafts;
                        completion=reader.repairDraft(observedInput,typedDrafts,budget);
                    } else completion=reader.analyze(observedInput,budget);
                    Files.write(root.resolve(label+"-completion.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(completion));
                    var units=completion.readingUnits().stream().map(u->new ReadingUnitContract.Unit(u.id(),u.sourceIds(),u.title(),u.text())).toList();
                    Files.write(root.resolve(label+"-units.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(units));
                    record.set("usage",mapper.valueToTree(Map.of("promptTokenCount",completion.inputTokens(),"outputIncludingThoughts",completion.outputTokens())));
                    record.put("status","validated").put("units",units.size());
                    continue;
                }

                record.put("verifiedPromptSha256",FailureLessons.verifyPayload(body));
                record.put("requiredLessons","complete");
                if(stream!=null)stream.begin();
                var envelope=caller.callWithLessons(model,key,GeminiReader.endpoint(model),body,budget,
                    p->{if(stream!=null)stream.progress(p);},stream==null?null:stream::accept);
                if(stream!=null)stream.transportCompleted();
                if(!contextCaptured)Files.write(resultPath,mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(envelope));
                record.set("usage",envelope.path("usageMetadata"));
                record.put("resolvedModel",envelope.path("modelVersion").asText());
                var candidate=envelope.path("candidates").path(0);
                String finish=candidate.path("finishReason").asText();
                record.put("finishReason",Set.of("STOP","MAX_TOKENS","SAFETY","RECITATION","OTHER","BLOCKLIST","PROHIBITED_CONTENT","SPII","MALFORMED_FUNCTION_CALL","UNEXPECTED_TOOL_CALL").contains(finish)?finish:"UNKNOWN");
                StringBuilder text=new StringBuilder();for(var part:candidate.path("content").path("parts")) if(!part.path("thought").asBoolean()) text.append(part.path("text").asText());
                if(!finish.equals("STOP")) {
                    if(contextCaptured)Files.writeString(root.resolve(label+"-incomplete-output.txt"),text.toString());
                    throw new ApiFailure(502,"gemini_incomplete_response","Provider response did not finish normally");
                }
                var output=mapper.readTree(text.toString());
                if(contextCaptured) {
                    Files.write(resultPath,mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(output));
                    var checked=GroqResearchReplay.validateOutput(task.path("contract").asText(),output,caseData,passages,mapper);
                    Files.write(root.resolve(label+"-context-report.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(checked));
                    record.put("status","context_structurally_validated").put("reviewStatus",checked.path("status").asText());
                    if(checked.has("graphScope")) {
                        record.put("reviewedAnchorCount",checked.at("/graphScope/reviewedAnchorSourceIds").size());
                        record.put("pendingGraphProposalCount",checked.at("/graphScope/pendingProposalIndexes").size());
                        record.put("renderableCardCount",checked.path("cards").size());
                    }
                    if(checked.has("coverage"))record.put("unreviewedSources",checked.path("coverage").path("unreviewedSourceIds").size());
                    if(checked.has("unreviewedSourceIds"))record.put("unreviewedSources",checked.path("unreviewedSourceIds").size());
                    if(checked.has("unlinkedCandidateIds"))record.put("unlinkedCandidates",checked.path("unlinkedCandidateIds").size());
                    if(checked.has("candidates"))record.put("conditionCandidates",checked.path("candidates").size());
                    if(checked.has("proposedLinks"))record.put("proposedLinks",checked.path("proposedLinks").size());
                    if(checked.has("acceptedCardIds"))record.put("acceptedCards",checked.path("acceptedCardIds").size()).put("flaggedCards",checked.path("flaggedCardIds").size());
                    continue;
                }
                if(contextObservationReplay) {
                    var restored=contextDetails?ContextDetailResearch.restore(output,caseData,mapper):ContextObservationResearch.restore(output,caseData,mapper);
                    Files.write(root.resolve(label+"-assessments.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(restored));
                    record.put("status","context_observations_structurally_validated");continue;
                }
                if(readingReplay) {
                    var readings=explanationReplay?CommentExplanationResearch.validate(output,readerInput):GroqResearchReplay.validateOutput("perspective-reading-replay",output,caseData,passages,mapper);
                    Files.write(root.resolve(label+(explanationReplay?"-comment-explanations.json":"-comment-readings.json")),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(readings));
                    record.put("status",explanationReplay?"comment_explanations_structurally_validated":"comment_readings_validated");continue;
                }
                if(clusterReplay) {
                    var result=PerspectiveClusterReplay.validate(output,readerInput,caseData.path("commentReadings"),mapper);
                    Files.write(root.resolve(label+"-clusters.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(result));
                    record.put("status","cluster_replay_structurally_validated");continue;
                }
                if(commentReadings) {
                    var readings=CommentReadingResearch.validateAndRemove(output,readerInput);
                    Files.write(root.resolve(label+"-comment-readings.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(readings));
                    if(commentReadOnly){record.put("status","comment_readings_validated");continue;}
                }
                if(commentPlan) output=GeminiCommentPlan.restore(output,readerInput,mapper);
                if(assignments) output=CommentAssignmentsResearch.restore(output,readerInput,mapper);
                if(evidenceRefs!=null)evidenceRefs.restore(output);
                if(commentCluster) {
                    // Reuse source-link validation only. These local placeholders are not AI summaries or published output.
                    var placeholders=((ObjectNode)output).putArray("blocks");
                    for(var passage:readerInput.passages()) placeholders.addObject().put("id",passage.id())
                        .put("kind",passage.id().startsWith("comment-")?"opinion":"body").put("title","source validation placeholder")
                        .put("summary",passage.text()).putArray("checks");
                    var result=ReferenceReaderResearch.validate(output,readerInput,mapper);
                    Files.write(root.resolve(label+"-clusters.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(result.perspectives()));
                    record.put("status","comment_cluster_validated");continue;
                }
                if(evidenceReview) {
                    var reviews=EvidenceReviewResearch.validate(output,caseData);
                    Files.write(root.resolve(label+"-reviews.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(reviews));record.put("status","evidence_review_validated");continue;
                }
                if(contextReader) {
                    var result=ContextReadingResearch.validate(output,readerInput,mapper);
                    Files.write(root.resolve(label+"-context-output.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(result));
                    record.put("status","context_validated");continue;
                }
                if(questionPlan) {
                    if(task.path("questionPlanCoverage").asBoolean()) {
                        var checked=QuestionPlanCoverageResearch.plan(output,caseData,mapper);
                        Files.write(root.resolve(label+"-question-coverage.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(output.path("coverage")));
                        output=checked;
                    }
                    if(questionWholePassages)output=ReadingQuestionReferences.restore(output,caseData,true,mapper);
                    var questions=ReadingQuestionResearch.validatePlan(output,caseData);
                    Files.write(root.resolve(label+"-questions.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(questions));
                    record.put("status","qa_plan_validated");continue;
                }
                if(propositionStances) {
                    var result=PropositionStanceResearch.validate(output,caseData);
                    Files.write(root.resolve(label+"-propositions.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(result));
                    record.put("status","proposition_stances_validated");continue;
                }
                if(commentActions) {
                    var actions=CommentActionsResearch.validate(output,caseData,task.path("actionConditions").asBoolean(),task.path("actionStances").asBoolean());
                    Files.write(root.resolve(label+"-actions.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(actions));
                    record.put("status","comment_actions_validated");continue;
                }
                if(positionPair) {
                    var decisions=pairReferences?PositionPairReferences.restore(output,caseData,mapper):PositionPairResearch.validate(output,caseData);
                    Files.write(root.resolve(label+"-pair-decisions.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(decisions));
                    record.put("status","position_pairs_validated");continue;
                }
                if(fixedTargetGroups) {
                    output=FixedTargetGroupsResearch.mergeRepair(output,caseData,mapper);
                    var groups=FixedTargetGroupsResearch.validate(output,caseData,mapper);
                    if(caseData.has("previousFixedGrouping")) {
                        var revision=FixedTargetGroupsResearch.revision(caseData,output,mapper);
                        Files.write(root.resolve(label+"-fixed-revision.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(revision));
                    }
                    Files.write(root.resolve(label+"-fixed-groups.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(groups));
                    Files.write(root.resolve(label+"-group-counts.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(PositionClusterResearch.summary(groups,mapper)));
                    record.put("status","fixed_target_groups_validated");continue;
                }
                if(positionTargets) {
                    var targets=PositionTargetResearch.validate(output,caseData,mapper);
                    Files.write(root.resolve(label+"-position-targets.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(targets));
                    record.put("status","position_targets_validated");continue;
                }
                if(positionCluster) {
                    var groups=PositionClusterResearch.validate(output,caseData,mapper);
                    if(caseData.has("previousGrouping")) {
                        var revision=PositionClusterRevision.validate(caseData,output,mapper);
                        Files.write(root.resolve(label+"-group-revision.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(revision));
                    }
                    Files.write(root.resolve(label+"-position-groups.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(groups));
                    Files.write(root.resolve(label+"-group-counts.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(PositionClusterResearch.summary(groups,mapper)));
                    record.put("status","position_groups_validated");continue;
                }
                if(sourceCoverage) {
                    var result=SourceCoverageResearch.validate(output,caseData,mapper);
                    Files.write(root.resolve(label+"-coverage.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(result));
                    record.put("status","coverage_validated");continue;
                }
                if(reviewPartition) {
                    var partition=ReviewPartitionResearch.restore(output,caseData,mapper);
                    Files.write(root.resolve(label+"-partition.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(partition));
                    record.put("status","partition_validated");continue;
                }
                if(sourceSupport) {
                    var support=SourceSupportResearch.validate(output,caseData,mapper);
                    Files.write(root.resolve(label+"-support.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(support));
                    record.put("status","support_review_validated");continue;
                }
                if(sourceFidelity) {
                    if(task.path("fidelityEvidenceReferences").asBoolean())output=FidelityEvidenceReferences.restore(output,caseData,mapper);
                    var assessments=SourceFidelityResearch.validate(output,caseData,task.path("quotedEvidence").asBoolean());
                    if(task.path("commitmentReview").asBoolean())FidelityCommitmentResearch.validate(assessments,caseData);
                    Files.write(root.resolve(label+"-assessments.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(assessments));
                    record.put("status","fidelity_validated");continue;
                }
                if(questionProbe) {
                    if(questionWholePassages)output=ReadingQuestionReferences.restore(output,caseData,false,mapper);
                    var answers=ReadingQuestionResearch.validate(output,caseData);
                    Files.write(root.resolve(label+"-answers.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(answers));
                    record.put("status","qa_validated");continue;
                }
                if(relationPlan) {
                    var result=sourceRelationCoverage?SourceRelationCoverageResearch.restore(output,caseData,mapper,relationWordSpans):anchorRelations?(contextApplicability?ReadingAnchorRelationsResearch.restoreApplicability(output,caseData,mapper):ReadingAnchorRelationsResearch.restore(output,caseData,mapper)):relationReferences?ReadingRelationReferences.restore(output,caseData,mapper,relationWholePassages,relationWordSpans):ReadingRelationsResearch.validate(output,caseData);
                    Files.write(root.resolve(label+"-relations.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(result));
                    record.put("status","relations_validated");continue;
                }
                if(frames) {
                    var result=sourceBoundFrames?ClaimFrameResearch.restoreSourceAnchors(output.path("frames"),passages):ClaimFrameResearch.validate(output.path("frames"),passages);
                    Files.write(root.resolve(label+"-frames.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(result));
                    record.put("status","frames_validated");
                    continue;
                }
                if(commentPositions) {
                    if(task.path("positionRows").asBoolean())output=CommentPositionRows.restore(output,passages,mapper);
                    if(task.path("positionClauses").asBoolean())output=CommentPositionClauses.restore(output,positionRefs,mapper);
                    if(task.path("qualificationReferences").asBoolean())output=CommentQualificationReferences.restore(output,readerInput,positionRefs,mapper,task.path("quoteRoles").asBoolean(),task.path("allowNoPosition").asBoolean());
                    var result=task.path("commentCoverage").asBoolean()
                        ? (task.path("compactCoverage").asBoolean()?CommentCoverageResearch.validateCompact(output,readerInput,mapper,positionRefs):CommentCoverageResearch.validate(output,readerInput,mapper,positionRefs))
                        : CommentPositionsResearch.validate(output,readerInput,task.path("quoteRoles").asBoolean(),task.path("allowNoPosition").asBoolean(),positionRefs);
                    Files.write(root.resolve(label+"-positions.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(result));
                    Files.write(root.resolve(label+"-position-source-links.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(CommentPositionsResearch.sourceLinks(result,readerInput,positionRefs,mapper)));
                    record.put("status","comment_positions_validated");continue;
                }
                if(semanticGroups) {
                    if(task.path("narrativeLineDetails").asBoolean())output=NarrativeLineDetailsResearch.restore(output,passages,mapper);
                    var units=SemanticGroupResearch.validate(output,readerInput,mapper);
                    Files.write(root.resolve(label+"-completion.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(Map.of("readingUnits",units,"model",model)));
                    record.put("status","semantic_groups_validated").put("units",units.size());continue;
                }
                if(listBoundaryNarrative) {
                    if(task.path("narrativeDetails").asBoolean())output=NarrativeDetailsResearch.restore(output,mapper);
                    var units=ListBoundaryNarrativeResearch.validate(output,readerInput,mapper,enforceListBoundary);
                    Files.write(root.resolve(label+"-completion.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(Map.of("readingUnits",units,"model",model)));
                    record.put("status","narrative_validated").put("units",units.size());continue;
                }
                if(referenceReader) {
                    var result=ReferenceReaderResearch.validate(output,readerInput,mapper);
                    Files.write(root.resolve(label+"-reader-output.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(result));
                    record.put("status","reader_validated").put("checks",result.blocks().stream().mapToInt(b->b.checks().size()).sum());
                    continue;
                }
                if(planning) {
                    var boundariesOut=new ArrayList<ReadingPlan.Boundary>();
                    for(var boundary:output.path("readingPlan")) boundariesOut.add(mapper.treeToValue(boundary,ReadingPlan.Boundary.class));
                    var units=ReadingPlan.validate(boundariesOut,passages);
                    Files.write(root.resolve(label+"-plan.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(units));
                    record.put("status","plan_validated").put("units",units.size());
                    continue;
                }
                if(review) for(var issue:output.path("review")) {
                    String sourceId=issue.path("sourceId").asText(),quote=issue.path("sourceQuote").asText();
                    if(quote.isBlank()||passages.stream().noneMatch(p->p.id().equals(sourceId)&&p.text().contains(quote)))
                        throw new ReaderValidationFailure("UNIT_COVERAGE","/review/sourceQuote");
                }
                if(caseData.has("preparedUnits")&&!grouped) {
                    var expected=new ArrayList<String>();caseData.path("preparedUnits").forEach(u->expected.add(u.path("endSourceId").asText()));
                    var actual=new ArrayList<String>();output.path("readingUnits").forEach(u->actual.add(u.path("endSourceId").asText()));
                    if(!expected.equals(actual)) throw new ReaderValidationFailure("UNIT_COVERAGE","/readingUnits/endSourceId");
                }
                List<ReadingUnitContract.Unit> units;
                if(reviewRefs) {
                    var patched=SourceReviewReferences.apply(output,caseData,passages);
                    Files.write(root.resolve(label+"-edited-draft.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(patched));
                    Files.write(root.resolve(label+"-temporal-edit-diff.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(NarrativeTemporalDiffResearch.report(caseData.path("draft"),patched,mapper)));
                    record.put("edits",output.path("edits").size());
                    units=NarrativeReadingResearch.validate(patched,caseData,passages);
                } else if(sourceReview) {
                    var patched=SourceReviewResearch.apply(output,caseData,passages);
                    Files.write(root.resolve(label+"-edited-draft.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(patched));
                    Files.write(root.resolve(label+"-temporal-edit-diff.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(NarrativeTemporalDiffResearch.report(caseData.path("draft"),patched,mapper)));
                    record.put("edits",output.path("edits").size());
                    units=NarrativeReadingResearch.validate(patched,caseData,passages);
                } else if(literalReview) {
                    var patched=LiteralReviewResearch.apply(output,caseData,passages);
                    Files.write(root.resolve(label+"-edited-draft.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(patched));
                    Files.write(root.resolve(label+"-temporal-edit-diff.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(NarrativeTemporalDiffResearch.report(caseData.path("draft"),patched,mapper)));
                    record.put("edits",output.path("edits").size());
                    units=NarrativeReadingResearch.validate(patched,caseData,passages);
                } else if(edits) {
                    if(editSourceReferences)output=NarrativeEditReferences.restore(output,passages,editTargetReferences,caseData.path("appendOnlyEdits").asBoolean());
                    if(hintTargetReferences)output=NarrativeHintReferences.restore(output,caseData,passages);
                    if(editTargetReferences)output=NarrativeEditTargets.restore(output,caseData,passages);
                    var patched=NarrativeEditResearch.apply(output,caseData,passages);
                    if(caseData.has("reviewHints"))Files.write(root.resolve(label+"-hint-reviews.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(output.path("hintReviews")));
                    Files.write(root.resolve(label+"-edited-draft.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(patched));
                    Files.write(root.resolve(label+"-temporal-edit-diff.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(NarrativeTemporalDiffResearch.report(caseData.path("draft"),patched,mapper)));
                    record.put("edits",output.path("edits").size());
                    units=NarrativeReadingResearch.validate(patched,caseData,passages);
                } else if(joint) {
                    units=JointNarrativeResearch.validate(discourse?JointNarrativeResearch.removeDiscourse(output.path("readingUnits")):output.path("readingUnits"),passages);
                } else if(unitRepair) {
                    var repaired=NarrativeUnitRepairResearch.apply(output,caseData,passages);
                    Files.write(root.resolve(label+"-repaired-draft.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(repaired));
                    record.set("repairedUnits",mapper.valueToTree(NarrativeUnitRepairResearch.targets(caseData,passages)));
                    units=NarrativeReadingResearch.validate(repaired,caseData,passages);
                } else if(patch) {
                    var patched=NarrativeRevisionResearch.apply(output,caseData,passages);
                    Files.write(root.resolve(label+"-patched-draft.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(patched));
                    record.put("patches",output.path("patches").size());
                    units=NarrativeReadingResearch.validate(patched,caseData,passages);
                } else if(narrative) {
                    units=NarrativeReadingResearch.validate(output.path("readingUnits"),caseData,passages);
                } else if(grouped) {
                    units=GroupedReadingResearch.validate(output.path("readingUnits"),caseData,passages);
                } else if(evidencePlan) {
                    units=ReadingUnitResearchPlan.validate(output.path("readingUnits"),passages);
                } else if(boundaries||review) {
                    var drafts=new ArrayList<ReadingUnitContract.Boundary>();
                    for(var unit:output.path("readingUnits")) drafts.add(mapper.treeToValue(unit,ReadingUnitContract.Boundary.class));
                    units=ReadingUnitContract.fromBoundaries(drafts,passages);
                } else {
                    var drafts=new ArrayList<ReadingUnitContract.Draft>();
                    for(var unit:output.path("readingUnits")) drafts.add(mapper.treeToValue(unit,ReadingUnitContract.Draft.class));
                    units=ReadingUnitContract.validate(drafts,passages);
                }
                Files.write(root.resolve(label+"-units.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(units));
                var hints=ReadingUnitAudit.missingLiterals(units,passages);
                Files.write(root.resolve(label+"-review-hints.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(hints));
                record.put("numericReviewHints",hints.size());
                record.put("status","validated").put("units",units.size());record.set("usage",envelope.path("usageMetadata"));
                record.put("resolvedModel",envelope.path("modelVersion").asText());
            } catch(Exception e) {
                record.put("status","failed").put("errorType",e.getClass().getSimpleName());
                if(e instanceof ApiFailure a) {
                    record.put("code",a.code);
                    var safe=java.util.regex.Pattern.compile("HTTP ([0-9]{3}) · ([A-Z_]{1,64}):").matcher(a.getMessage());
                    if(safe.find()) record.put("providerHttp",Integer.parseInt(safe.group(1))).put("providerStatus",safe.group(2));
                    if(unavailableForBatch(a)) unavailable.add(credential);
                }
                if(e instanceof ReaderValidationFailure v) record.put("reason",v.reason).put("location",v.location);
            } finally {
                if(stream!=null)try{stream.save(root,label,record,budget.attempts(),mapper);}
                catch(Exception observationFailure){record.put("streamObservationError",observationFailure.getClass().getSimpleName());}
                record.set("attempts",mapper.valueToTree(budget.attempts()));
                used+=budget.calls;record.put("httpCalls",budget.calls).put("finishedAt",System.currentTimeMillis());
                record.put("requestId",budget.id);
                record.put("elapsedMs",record.path("finishedAt").asLong()-record.path("startedAt").asLong());
                Files.writeString(ledgerPath,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(ledger));
                ResearchMetrics.write(root,ledger,mapper);
                System.out.println("QUALITY_RESEARCH "+label+" "+record.path("status").asText()+" calls="+budget.calls);
            }
        }
    }
    static boolean unavailableForBatch(ApiFailure failure) {
        // A UUID may contain digits 429/402; never interpret free text as an HTTP status.
        if(Set.of("gemini_daily_quota","gemini_payment").contains(failure.code)) return true;
        return java.util.regex.Pattern.compile("^[^\\r\\n]+ HTTP (?:402|429) · [A-Z_]{1,64}:").matcher(failure.getMessage()).find();
    }
    private String key(Path root,String credential,JsonNode plan) throws Exception {
        if(credential.equals("existing")) {
            String db=plan.path("database").asText();
            try(var connection=DriverManager.getConnection("jdbc:sqlite:file:"+db+"?mode=ro");var statement=connection.prepareStatement("SELECT id,provider,sealed_key FROM local_profiles WHERE active=1" );var row=statement.executeQuery()) {
                if(!row.next() || !"gemini".equals(row.getString(2))) throw new IllegalStateException("No active Gemini profile");
                return new SecretProtector().reveal(row.getString(1)+":"+row.getString(2),row.getString(3));
            }
        }
        if(!credential.equals("research-2")) throw new IllegalStateException("Credential not authorized in this batch");
        for(var item:mapper.readTree(Files.readAllBytes(root.resolve("additional-keys.json"))).path("keys"))
            if(item.path("label").asText().equals(credential) && !item.path("apiKey").asText().isBlank()) return item.path("apiKey").asText();
        throw new IllegalStateException("Research key unavailable");
    }
}
