package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.List;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Matched research transport only; structural validity never certifies semantic quality. */
final class GroqResearchReplay {
    static ContextGuardSourceScope scope(String contract,JsonNode data,EvaluationInput input) {
        var scope=ContextGuardSourceScope.from(data,input);
        if(scope.isConversation()&&!List.of("context-condition-inventory","context-connection-graph",
                "context-condition-linker","context-qualification-audit").contains(contract))
            throw new IllegalArgumentException("Conversation scope is not supported by contract: "+contract);
        return scope;
    }
    private static void checkDeclaredScope(String contract,JsonNode data,List<Passage> passages,ObjectMapper mapper)throws Exception {
        // Legacy contracts without an explicit scope retain their previous input shape/validation.
        if(data.has("contextScope"))scope(contract,data,ReferenceReaderResearch.input(data,passages,mapper));
    }
    static void validateCaptured(String contract,JsonNode input,JsonNode captured,List<Passage> passages,ObjectMapper mapper)throws Exception {
        checkDeclaredScope(contract,input,passages,mapper);
        if(input.has("reviewSourceIds")&&!contract.equals("context-quote-references"))
            throw new IllegalArgumentException("Output partition is supported only for source quote review");
        JsonNode expectedInput,expectedSchema;
        switch(contract) {
            case "context-list-repair-references", "context-review-replay", "context-repair-replay", "context-repair-references", "context-quote-references", "context-list-references" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                var reviewer=new ContextGuardReviewer("unused-offline","gemini-placeholder",java.net.URI.create("https://example.invalid"),mapper,null,(s,n)->{});
                if(input.path("questionReview").asBoolean())reviewer.withQuestionReview();
                if(input.has("crossSourceReview")&&!input.path("crossSourceReview").isBoolean())throw new IllegalArgumentException("crossSourceReview must be boolean");
                if(input.path("crossSourceReview").asBoolean())reviewer.withCrossSourceReview();
                var generated=mapper.readTree(reviewer.request(evaluated,ContextGuard.unavailable()));
                generated=ContextScopedReviewReplay.request(input,evaluated,generated,mapper);
                if(contract.equals("context-list-repair-references"))generated=ContextGuardListReview.repairRequest(reviewer,mapper.writeValueAsBytes(generated),input.path("previousReview"),evaluated,mapper);
                if(contract.equals("context-repair-replay")||contract.equals("context-repair-references")) {
                    if(!input.path("previousReview").isObject())throw new IllegalArgumentException("Missing prior context review");
                    generated=ConditionRepairReplay.request(reviewer,input,evaluated,mapper);
                }
                if(contract.equals("context-quote-references")||contract.equals("context-list-references")||contract.equals("context-repair-references"))generated=ContextGuardQuoteReferences.request(generated,evaluated,mapper,input.path("wholeParagraphAnchor").asBoolean());
                if(contract.equals("context-list-references"))generated=ContextGuardListReview.request(generated,evaluated,mapper);
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.at("/systemInstruction/parts/0/text").asText().strip().equals(captured.at("/systemInstruction/parts/0/text").asText().strip()))
                    throw new IllegalArgumentException("Captured context prompt differs from current production prompt");
            }
            case "context-graph-review", "context-graph-anchor-review" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                var generated=contract.equals("context-graph-anchor-review")
                    ?ContextGraphAnchorReviewReplay.request(input,evaluated,mapper)
                    :ContextGraphReviewReplay.request(input,evaluated,mapper);
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.at("/systemInstruction/parts/0/text").equals(captured.at("/systemInstruction/parts/0/text")))
                    throw new IllegalArgumentException("Graph-assisted review prompt mismatch");
            }
            case "context-pair-probe" -> {
                var generated=ContextGuardPairProbe.request(input,ReferenceReaderResearch.input(input,passages,mapper),mapper);
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.at("/systemInstruction/parts/0/text").equals(captured.at("/systemInstruction/parts/0/text")))throw new IllegalArgumentException("Condition linker prompt mismatch");
            }
            case "context-condition-claim-review" -> {
                var generated=ContextGuardConditionClaimReview.request(input,ReferenceReaderResearch.input(input,passages,mapper),mapper);
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.at("/systemInstruction/parts/0/text").equals(captured.at("/systemInstruction/parts/0/text")))throw new IllegalArgumentException("Condition linker prompt mismatch");
            }
            case "context-connection-graph" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                var generated=ContextGuardConnectionGraph.request(input,evaluated,scope(contract,input,evaluated),mapper);
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.at("/systemInstruction/parts/0/text").equals(captured.at("/systemInstruction/parts/0/text")))throw new IllegalArgumentException("Connection graph prompt mismatch");
            }
            case "context-condition-linker" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                var generated=ContextGuardConditionLinker.request(input,evaluated,scope(contract,input,evaluated),mapper);
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.at("/systemInstruction/parts/0/text").equals(captured.at("/systemInstruction/parts/0/text")))throw new IllegalArgumentException("Condition linker prompt mismatch");
            }
            case "context-condition-inventory" -> {
                var generated=ContextGuardStatementInventory.request(input,ReferenceReaderResearch.input(input,passages,mapper),mapper);
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.at("/systemInstruction/parts/0/text").equals(captured.at("/systemInstruction/parts/0/text")))throw new IllegalArgumentException("Inventory prompt mismatch");
            }
            case "context-qualification-audit" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                var generated=ContextGuardQualificationAudit.request(evaluated,scope(contract,input,evaluated),mapper);
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.at("/systemInstruction/parts/0/text").equals(captured.at("/systemInstruction/parts/0/text")))throw new IllegalArgumentException("Qualification prompt mismatch");
            }
            case "context-claim-audit" -> {
                var generated=ContextGuardClaimAudit.request(input,ReferenceReaderResearch.input(input,passages,mapper),mapper);
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.at("/systemInstruction/parts/0/text").equals(captured.at("/systemInstruction/parts/0/text")))throw new IllegalArgumentException("Claim audit prompt mismatch");
            }
            case "context-card-audit" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                var generated=ContextGuardCardAudit.request(input,evaluated,mapper);
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.at("/systemInstruction/parts/0/text").asText().equals(captured.at("/systemInstruction/parts/0/text").asText()))throw new IllegalArgumentException("Audit prompt mismatch");
            }
            case "comment-positions-replay" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                expectedInput=perspectiveReadingData(evaluated,mapper);
                expectedSchema=CommentPositionsResearch.schema(evaluated,mapper);
            }
            case "perspective-reading-replay" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                expectedInput=perspectiveReadingData(evaluated,mapper);
                expectedSchema=perspectiveReadingSchema(evaluated,mapper);
            }
            case "perspective-cluster-replay" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                expectedInput=PerspectiveClusterReplay.data(evaluated,input.path("commentReadings"),mapper);
                expectedSchema=PerspectiveClusterReplay.schema(evaluated,mapper);
            }
            case "qa-plan-refs" -> {
                expectedInput=ReadingQuestionResearch.sourceOnlyPlanInput(input,mapper);
                expectedSchema=ReadingQuestionReferences.schema(true,input,mapper);
            }
            case "source-only-frames" -> {
                expectedInput=ReadingRelationsResearch.input(input,mapper);
                expectedSchema=mapper.valueToTree(java.util.Map.of("type","object","properties",
                    java.util.Map.of("frames",ClaimFrameResearch.sourceBoundSchema(passages)),"required",List.of("frames"),"additionalProperties",false));
            }
            case "qa-probe", "qa-probe-refs" -> {
                expectedInput=ReadingQuestionResearch.probeInput(input,mapper);
                expectedSchema=contract.equals("qa-probe-refs")?ReadingQuestionReferences.schema(false,input,mapper)
                    :mapper.valueToTree(ReadingQuestionResearch.schema(input));
            }
            case "context-observations", "context-observations-single-anchor" -> {
                expectedInput=ContextObservationResearch.input(input,mapper);
                expectedSchema=contract.endsWith("-single-anchor")?
                    ContextObservationResearch.singleAnchorSchema(input,mapper):ContextObservationResearch.schema(mapper);
            }
            case "narrative-span-references" -> {
                expectedInput=mapper.valueToTree(NarrativeEditSpans.input(input,passages));
                expectedSchema=NarrativeEditSpans.schema(input,passages,mapper);
            }
            case "narrative-edit-references" -> {
                expectedInput=mapper.valueToTree(NarrativeEditTargets.input(input,passages));
                expectedSchema=NarrativeHintReferences.schema(NarrativeEditTargets.schema(input,passages,mapper),input,passages,mapper);
            }
            case "narrative-edits" -> {
                expectedInput=mapper.valueToTree(NarrativeEditResearch.input(input,passages));
                expectedSchema=mapper.valueToTree(NarrativeEditResearch.schema(input,passages));
            }
            case "source-fidelity-framed-refs" -> {
                expectedInput=framedFidelityInput(input,passages,mapper);
                expectedSchema=FidelityEvidenceReferences.schema(mapper,false);
            }
            case "source-fidelity-refs", "source-fidelity-relations-refs" -> {
                expectedInput=SourceFidelityResearch.input(input,mapper);
                expectedSchema=FidelityEvidenceReferences.schema(mapper,contract.equals("source-fidelity-relations-refs"));
            }
            case "narrative-initial", "narrative-speaker-paragraphs", "narrative-conditional-paraphrase", "narrative-worked-example", "narrative-state-preservation", "narrative-concise-retelling", "narrative-relation-preservation" -> {
                var generated=switch(contract) {
                    case "narrative-initial" -> narrativeRequest(input,passages,mapper);
                    case "narrative-conditional-paraphrase" -> conditionalNarrativeRequest(input,passages,mapper);
                    case "narrative-worked-example" -> workedNarrativeRequest(input,passages,mapper);
                    case "narrative-state-preservation" -> stateNarrativeRequest(input,passages,mapper);
                    case "narrative-concise-retelling" -> conciseNarrativeRequest(input,passages,mapper);
                    case "narrative-relation-preservation" -> relationNarrativeRequest(input,passages,mapper);
                    default -> speakerNarrativeRequest(input,passages,mapper);
                };
                expectedInput=mapper.readTree(generated.at("/contents/0/parts/0/text").asText());
                expectedSchema=generated.at("/generationConfig/responseJsonSchema");
                if(!generated.path("systemInstruction").equals(captured.path("systemInstruction")))
                    throw new IllegalArgumentException("Captured narrative prompt differs from current production prompt");
            }
            default -> throw new IllegalArgumentException("Unsupported comparison contract");
        }
        if(!mapper.readTree(captured.at("/contents/0/parts/0/text").asText()).equals(expectedInput))
            throw new IllegalArgumentException("Captured input differs from case");
        if(!normalizedSchema(captured.at("/generationConfig/responseJsonSchema"),mapper).equals(normalizedSchema(expectedSchema,mapper)))
            throw new IllegalArgumentException("Captured schema differs from validator");
    }
    private static JsonNode normalizedSchema(JsonNode schema,ObjectMapper mapper)throws Exception {
        var wrapper=mapper.createObjectNode();
        wrapper.putObject("generationConfig").set("responseJsonSchema",schema);
        return mapper.readTree(ResearchRequestOrder.normalize(mapper.writeValueAsBytes(wrapper),mapper))
            .at("/generationConfig/responseJsonSchema");
    }
    static JsonNode perspectiveReadingData(EvaluationInput input,ObjectMapper mapper) {
        var textInput=new EvaluationInput(input.document(),input.passages().stream()
            .filter(p->!p.id().startsWith("image-")).toList(),List.of());
        var data=mapper.createObjectNode();
        data.set("document",mapper.valueToTree(input.document()));
        data.set("blocks",mapper.valueToTree(new GeminiQuoteReferences(textInput).blocks(textInput)));
        if(input.context()!=null)data.set("context",mapper.valueToTree(input.context().forSourceIds(
            new java.util.HashSet<>(textInput.passages().stream().map(Passage::id).toList()))));
        return data;
    }
    static JsonNode perspectiveReadingSchema(EvaluationInput input,ObjectMapper mapper) {
        var schema=CommentReadingContract.schema(new GeminiQuoteReferences(input).schema(mapper,input),input,mapper);
        var result=mapper.createObjectNode().put("type","object").put("additionalProperties",false);
        result.putObject("properties").set("commentReadings",schema.at("/properties/commentReadings"));
        result.set("required",mapper.valueToTree(List.of("commentReadings")));
        return result;
    }
    static JsonNode narrativeRequest(JsonNode input,List<Passage> passages,ObjectMapper mapper)throws Exception {
        var reader=new GeminiNarrativeReader("unused-offline","gemini-3-placeholder",java.net.URI.create("https://example.invalid"),mapper,null);
        return mapper.readTree(reader.request(ReferenceReaderResearch.input(input,passages,mapper)));
    }
    static final String SPEAKER_PARAGRAPHS = "같은 의미 단위 안에 여러 사람의 발언이 있으면, 해설의 paragraphs를 발언자별로 나누고 각 문단 첫 문장에서 이름 또는 원문에 명시된 역할을 밝혀라. 원문이 밝힌 각 사람의 주장·이유·부분 동의·조건부 대안을 그 사람의 문단 안에 함께 설명하라. 이름을 생략한 채 다른 사람의 발언으로 이어 붙이지 말고, 앞뒤 원문을 읽어 누가 말했는지 확인하라. 화자가 불명확하면 추정하지 말고 불명확함을 유지하라. 원문 ID의 연속 의미 단위 경계는 유지하고, 단위 밖 발언을 끌어오지 말라. 여러 사람이 등장하지 않는 설명은 불필요하게 나누지 말라.";
    static JsonNode speakerNarrativeRequest(JsonNode input,List<Passage> passages,ObjectMapper mapper)throws Exception {
        var request=narrativeRequest(input,passages,mapper);
        var part=(com.fasterxml.jackson.databind.node.ObjectNode)request.at("/systemInstruction/parts/0");
        part.put("text",part.path("text").asText()+"\n"+SPEAKER_PARAGRAPHS);return request;
    }
    static JsonNode conditionalNarrativeRequest(JsonNode input,List<Passage> passages,ObjectMapper mapper)throws Exception {
        var request=speakerNarrativeRequest(input,passages,mapper);
        try(var stream=GroqResearchReplay.class.getResourceAsStream("/narrative-fidelity/conditional-paraphrase.ko.txt")) {
            if(stream==null)throw new IllegalStateException("Missing conditional paraphrase examples");
            String guide=new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
            var part=(com.fasterxml.jackson.databind.node.ObjectNode)request.at("/systemInstruction/parts/0");
            part.put("text",part.path("text").asText()+"\n"+guide);
        }
        return request;
    }
    static JsonNode workedNarrativeRequest(JsonNode input,List<Passage> passages,ObjectMapper mapper)throws Exception {
        var request=conditionalNarrativeRequest(input,passages,mapper);
        try(var stream=GroqResearchReplay.class.getResourceAsStream("/narrative-fidelity/worked-retelling.ko.txt")) {
            if(stream==null)throw new IllegalStateException("Missing worked retelling example");
            var part=(com.fasterxml.jackson.databind.node.ObjectNode)request.at("/systemInstruction/parts/0");
            part.put("text",part.path("text").asText()+"\n"+new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
        }
        return request;
    }
    static JsonNode stateNarrativeRequest(JsonNode input,List<Passage> passages,ObjectMapper mapper)throws Exception {
        var request=workedNarrativeRequest(input,passages,mapper);
        try(var stream=GroqResearchReplay.class.getResourceAsStream("/narrative-fidelity/state-preservation.ko.txt")) {
            if(stream==null)throw new IllegalStateException("Missing state preservation examples");
            var part=(com.fasterxml.jackson.databind.node.ObjectNode)request.at("/systemInstruction/parts/0");
            part.put("text",part.path("text").asText()+"\n"+new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
        }
        return request;
    }
    static JsonNode conciseNarrativeRequest(JsonNode input,List<Passage> passages,ObjectMapper mapper)throws Exception {
        var request=narrativeRequest(input,passages,mapper);
        try(var stream=GroqResearchReplay.class.getResourceAsStream("/narrative-fidelity/concise-retelling.ko.txt")) {
            if(stream==null)throw new IllegalStateException("Missing concise retelling prompt");
            var part=(com.fasterxml.jackson.databind.node.ObjectNode)request.at("/systemInstruction/parts/0");
            part.put("text",new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
        }
        return request;
    }
    static JsonNode relationNarrativeRequest(JsonNode input,List<Passage> passages,ObjectMapper mapper)throws Exception {
        var request=conciseNarrativeRequest(input,passages,mapper);
        try(var stream=GroqResearchReplay.class.getResourceAsStream("/narrative-fidelity/relation-retelling.ko.txt")) {
            if(stream==null)throw new IllegalStateException("Missing relation preservation prompt");
            var part=(com.fasterxml.jackson.databind.node.ObjectNode)request.at("/systemInstruction/parts/0");
            part.put("text",new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
        }
        return request;
    }
    static JsonNode framedFidelityInput(JsonNode input,List<Passage> passages,ObjectMapper mapper) {
        var clean=(com.fasterxml.jackson.databind.node.ObjectNode)SourceFidelityResearch.input(input,mapper);
        var guidance=mapper.valueToTree(ClaimFrameResearch.guidance(input.path("sourceFrames"),passages));
        var hints=clean.putObject("sourceFrameHints");
        hints.put("status","model_generated_unverified");
        var selected=hints.putObject("frames");
        for(var source:clean.path("passages")) {
            String id=source.path("id").asText();
            selected.set(id,guidance.path("frames").path(id).deepCopy());
        }
        return clean;
    }
    /** Shape validation only: a well-formed relation is not a correct relation. */
    static void validateRelationRows(JsonNode output) {
        if(!output.isObject() || output.size()!=1 || !output.path("assessments").isArray())
            throw new IllegalArgumentException("Invalid relation review shape");
        for(var row:output.path("assessments")) {
            if(!row.isObject() || row.size()!=6)throw new IllegalArgumentException("Invalid relation review row");
            for(String field:List.of("sourceRelations","candidateRelations")) {
                var relations=row.path(field);
                if(!relations.isArray() || relations.isEmpty())throw new IllegalArgumentException("Missing relations");
                for(var relation:relations) {
                    if(!relation.isObject() || relation.size()!=4)throw new IllegalArgumentException("Invalid relation tuple");
                    for(String name:List.of("subject","relation","object","qualifiers"))
                        if(!relation.path(name).isTextual())throw new IllegalArgumentException("Invalid relation field");
                    if(relation.path("relation").asText().isBlank())throw new IllegalArgumentException("Missing predicate");
                }
            }
        }
    }
    static JsonNode validateOutput(String contract,JsonNode output,JsonNode input,List<Passage> passages,ObjectMapper mapper)throws Exception {
        checkDeclaredScope(contract,input,passages,mapper);
        return switch(contract) {
            case "context-graph-anchor-review" -> ContextGraphAnchorReviewReplay.result(input,output,ReferenceReaderResearch.input(input,passages,mapper),mapper);
            case "context-graph-review" -> ContextGraphReviewReplay.result(input,output,ReferenceReaderResearch.input(input,passages,mapper),mapper);
            case "context-pair-probe" -> ContextGuardPairProbe.validate(output,input,ReferenceReaderResearch.input(input,passages,mapper),mapper);
            case "context-condition-claim-review" -> ContextGuardConditionClaimReview.validate(output,input,ReferenceReaderResearch.input(input,passages,mapper),mapper);
            case "context-connection-graph" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                yield ContextGuardConnectionGraph.validate(output,input,evaluated,scope(contract,input,evaluated),mapper);
            }
            case "context-condition-linker" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                yield ContextGuardConditionLinker.validate(output,input,evaluated,scope(contract,input,evaluated),mapper);
            }
            case "context-condition-inventory" -> ContextGuardStatementInventory.validate(output,input,ReferenceReaderResearch.input(input,passages,mapper),mapper);
            case "context-qualification-audit" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                yield ContextGuardQualificationAudit.validate(output,evaluated,scope(contract,input,evaluated),mapper);
            }
            case "context-claim-audit" -> ContextGuardClaimAudit.validate(output,input,ReferenceReaderResearch.input(input,passages,mapper),mapper);
            case "context-card-audit" -> ContextGuardCardAudit.validate(output,input,ReferenceReaderResearch.input(input,passages,mapper),mapper);
            case "context-list-repair-references" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                var patch=ContextGuardQuoteReferences.restore(output,evaluated);
                yield mapper.valueToTree(ContextGuardListReview.reviewed(ContextGuardListReview.checkedRepair(input.path("previousReview"),patch,evaluated),evaluated));
            }
            case "context-list-references" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                yield mapper.valueToTree(ContextGuardListReview.reviewed(ContextGuardQuoteReferences.restore(output,evaluated),evaluated));
            }
            case "context-quote-references" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                var restored=ContextGuardQuoteReferences.restore(output,evaluated,input.path("wholeParagraphAnchor").asBoolean());
                if(input.path("questionReview").asBoolean())restored=ContextQuestionReview.checked(restored,evaluated);
                if(input.path("crossSourceReview").asBoolean())restored=ContextCrossSourceComparison.checked(restored,evaluated);
                restored=ContextScopedReviewReplay.checked(input,evaluated,restored,mapper);
                yield mapper.valueToTree(ContextGuard.reviewed(restored,evaluated));
            }
            case "context-repair-replay", "context-repair-references" -> {
                var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
                var prior=input.path("previousReview");
                if(contract.equals("context-repair-references"))output=ContextGuardQuoteReferences.restore(output,evaluated,input.path("wholeParagraphAnchor").asBoolean());
                if(input.path("questionReview").asBoolean())output=ContextQuestionReview.checked(output,evaluated);
                yield mapper.valueToTree(ConditionRepairReplay.result(input,output,evaluated,mapper));
            }
            case "context-review-replay" -> mapper.valueToTree(ContextGuard.reviewed(output,ReferenceReaderResearch.input(input,passages,mapper)));
            case "comment-positions-replay" -> CommentPositionsResearch.validate(output,
                ReferenceReaderResearch.input(input,passages,mapper),false,true);
            case "perspective-reading-replay" -> {
                if(!output.isObject()||output.size()!=1||!output.has("commentReadings"))
                    throw new IllegalArgumentException("Invalid reading output shape");
                yield CommentReadingContract.validateAndRemove(output.deepCopy(),ReferenceReaderResearch.input(input,passages,mapper));
            }
            case "perspective-cluster-replay" -> PerspectiveClusterReplay.validate(output,
                ReferenceReaderResearch.input(input,passages,mapper),input.path("commentReadings"),mapper);
            case "qa-plan-refs" -> ReadingQuestionResearch.validatePlan(ReadingQuestionReferences.restore(output,input,true,mapper),input);
            case "source-only-frames" -> {
                if(!output.isObject() || output.size()!=1 || !output.has("frames"))throw new IllegalArgumentException("Invalid source-only frames");
                yield ClaimFrameResearch.restoreSourceAnchors(output.path("frames"),passages);
            }
            case "qa-probe" -> ReadingQuestionResearch.validate(output,input);
            case "qa-probe-refs" -> ReadingQuestionResearch.validate(ReadingQuestionReferences.restore(output,input,false,mapper),input);
            case "context-observations", "context-observations-single-anchor" -> ContextObservationResearch.restore(output,input,mapper);
            case "narrative-span-references" -> {
                var sentences=NarrativeEditSpans.restore(output,input,passages);
                var restored=NarrativeHintReferences.restore(sentences,input,passages);
                yield NarrativeEditResearch.apply(NarrativeEditTargets.restore(restored,input,passages),input,passages);
            }
            case "narrative-edit-references" -> {
                var restored=NarrativeHintReferences.restore(output,input,passages);
                yield NarrativeEditResearch.apply(NarrativeEditTargets.restore(restored,input,passages),input,passages);
            }
            case "narrative-edits" -> mapper.valueToTree(NarrativeEditResearch.apply(output,input,passages));
            case "source-fidelity-refs", "source-fidelity-framed-refs" -> mapper.valueToTree(SourceFidelityResearch.validate(
                FidelityEvidenceReferences.restore(output,input,mapper),input,true));
            case "source-fidelity-relations-refs" -> {
                validateRelationRows(output);
                yield mapper.valueToTree(SourceFidelityResearch.validate(FidelityEvidenceReferences.restore(output,input,mapper),input,true));
            }
            case "narrative-initial", "narrative-speaker-paragraphs", "narrative-conditional-paraphrase", "narrative-worked-example", "narrative-state-preservation", "narrative-concise-retelling", "narrative-relation-preservation" -> {
                if(!output.isObject()||output.size()!=1||!output.path("readingUnits").isArray())
                    throw new IllegalArgumentException("Invalid narrative output shape");
                var strict=mapper.copy().enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
                java.util.List<ReadingNarrative.Draft> drafts=strict.convertValue(output.path("readingUnits"),
                    strict.getTypeFactory().constructCollectionType(java.util.List.class,ReadingNarrative.Draft.class));
                yield mapper.valueToTree(ReadingNarrative.validate(drafts,passages));
            }
            default -> throw new IllegalArgumentException("Unsupported comparison contract");
        };
    }
}
