package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class GroqResearchReplayTest {
    final ObjectMapper mapper=new ObjectMapper();
    @Test void contextReplayPreservesProductionInputSchemaAndCoverageChecks()throws Exception {
        var input=mapper.readTree("{\"document\":{\"url\":\"https://example.org\",\"title\":\"제목\"}}");
        var passages=List.of(new AnalysisModels.Passage("p1","#private","원문"));
        var reviewer=new ContextGuardReviewer("unused","gemini-placeholder",java.net.URI.create("https://example.invalid"),mapper,null,(s,n)->{});
        var captured=mapper.readTree(reviewer.request(ReferenceReaderResearch.input(input,passages,mapper),ContextGuard.unavailable()));
        GroqResearchReplay.validateCaptured("context-review-replay",input,captured,passages,mapper);
        var wire=GroqResearchContract.request(captured,"openai/gpt-oss-120b","high",mapper);
        assertThat(wire.at("/messages/1/content").asText()).doesNotContain("#private");
        assertThat(wire.at("/response_format/json_schema/schema")).isEqualTo(captured.at("/generationConfig/responseJsonSchema"));
        var output=mapper.readTree("{\"inspections\":[{\"sourceId\":\"$title\",\"status\":\"reviewed\",\"finding\":\"no_claim\",\"relatedSourceIds\":[],\"reason\":\"제목 확인\"}],\"decisions\":[]}");
        var result=GroqResearchReplay.validateOutput("context-review-replay",output,input,passages,mapper);
        assertThat(result.path("status").asText()).isEqualTo("partial");
        assertThat(result.at("/coverage/unreviewedSourceIds/0").asText()).isEqualTo("p1");
        ((ObjectNode)captured.at("/systemInstruction/parts/0")).put("text","changed prompt");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("context-review-replay",input,captured,passages,mapper)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void multiPositionReplayUsesExistingContractAndRejectsInventedReferences() throws Exception {
        var input=mapper.readTree("{\"document\":{\"url\":\"https://example.org\",\"title\":\"기록\"}}");
        var passages=List.of(new AnalysisModels.Passage("comment-1","#c","보관은 허용해요. 공개는 동의가 필요해요."));
        var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
        var captured=mapper.createObjectNode();
        captured.putArray("contents").addObject().putArray("parts").addObject().put("text",
            mapper.writeValueAsString(GroqResearchReplay.perspectiveReadingData(evaluated,mapper)));
        captured.putObject("generationConfig").set("responseJsonSchema",CommentPositionsResearch.schema(evaluated,mapper));
        GroqResearchReplay.validateCaptured("comment-positions-replay",input,captured,passages,mapper);
        var output=mapper.readTree("""
            {"commentPositions":{"comment-1":[
             {"target":"보관","position":"허용","reason":"","qualification":"","kind":"assessment","positionQuoteRefs":["s1"],"reasonQuoteRefs":[]},
             {"target":"공개","position":"동의 필요","reason":"","qualification":"동의","kind":"proposal","positionQuoteRefs":["s2"],"reasonQuoteRefs":[]}]}}
            """);
        var before=output.deepCopy();
        assertThat(GroqResearchReplay.validateOutput("comment-positions-replay",output,input,passages,mapper)).isEqualTo(before);
        assertThat(output).isEqualTo(before);
        ((com.fasterxml.jackson.databind.node.ArrayNode)output.at("/commentPositions/comment-1/1/positionQuoteRefs")).set(0,mapper.getNodeFactory().textNode("s99"));
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("comment-positions-replay",output,input,passages,mapper))
            .isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void initialCommentReplayDoesNotLeakSavedInterpretationsOrMutateResponse() throws Exception {
        var input=mapper.readTree("""
            {"document":{"url":"https://example.org","title":"일정"},
             "commentReadings":{"private":"do not send"},"expected":"private answer"}
            """);
        var passages=List.of(new AnalysisModels.Passage("comment-1","#c","비가 오면 연기해요."));
        var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
        var data=GroqResearchReplay.perspectiveReadingData(evaluated,mapper);
        assertThat(data.toString()).doesNotContain("do not send","private answer","#c");
        var captured=mapper.createObjectNode();
        captured.putArray("contents").addObject().putArray("parts").addObject().put("text",mapper.writeValueAsString(data));
        captured.putObject("generationConfig").set("responseJsonSchema",GroqResearchReplay.perspectiveReadingSchema(evaluated,mapper));
        GroqResearchReplay.validateCaptured("perspective-reading-replay",input,captured,passages,mapper);
        var output=mapper.readTree("""
            {"commentReadings":{"comment-1":{"target":"일정","position":"연기 제안","reason":"","qualification":"비가 오면","ownQuoteRef":"all"}}}
            """);
        var before=output.deepCopy();
        var restored=GroqResearchReplay.validateOutput("perspective-reading-replay",output,input,passages,mapper);
        assertThat(restored.at("/comment-1/qualification").asText()).isEqualTo("비가 오면");
        assertThat(output).isEqualTo(before);
        ((ObjectNode)output.at("/commentReadings/comment-1")).put("ownQuoteRef","comment-99:all");
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("perspective-reading-replay",output,input,passages,mapper))
            .isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)data).set("commentReadings",input.path("commentReadings"));
        ((ObjectNode)captured.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(data));
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("perspective-reading-replay",input,captured,passages,mapper))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Captured input differs");
    }
    @Test void clusterReplayRetainsFirstReadingAndRejectsMismatchedInputOrAssignments() throws Exception {
        var input=mapper.readTree("""
            {"document":{"url":"https://example.org","title":"일정"},
            "passages":[{"id":"comment-1","selector":"#c","text":"비가 오면 연기해요."}],
            "commentReadings":{"comment-1":{"target":"일정","position":"연기 제안","reason":"","qualification":"비가 오면","ownQuoteRef":"all"}}}
            """);
        var passages=List.of(new AnalysisModels.Passage("comment-1","#c","비가 오면 연기해요."));
        var evaluated=ReferenceReaderResearch.input(input,passages,mapper);
        var capture=mapper.createObjectNode();
        capture.putArray("contents").addObject().putArray("parts").addObject().put("text",
            mapper.writeValueAsString(PerspectiveClusterReplay.data(evaluated,input.path("commentReadings"),mapper)));
        capture.putObject("generationConfig").set("responseJsonSchema",PerspectiveClusterReplay.schema(evaluated,mapper));
        var before=input.deepCopy();
        GroqResearchReplay.validateCaptured("perspective-cluster-replay",input,capture,passages,mapper);
        var output=mapper.readTree("""
            {"perspectiveGroups":[{"groupId":"g","label":"우천 시 연기"}],"commentAssignments":{"comment-1":{"groupId":"g"}}}
            """);
        var restored=GroqResearchReplay.validateOutput("perspective-cluster-replay",output,input,passages,mapper);
        assertThat(restored.at("/0/entries/0/quote").asText()).isEqualTo("비가 오면 연기해요.");
        assertThat(input).isEqualTo(before);
        ((ObjectNode)output.at("/commentAssignments/comment-1")).put("groupId","unknown");
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("perspective-cluster-replay",output,input,passages,mapper))
            .isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)input.at("/commentReadings/comment-1")).put("qualification","");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("perspective-cluster-replay",input,capture,passages,mapper))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Captured input differs");
    }
    @Test void frameHintsRemainUnverifiedAndOnlyLinkedOriginalsAreForwarded() throws Exception {
        var input=(ObjectNode)input();
        var passages=List.of(new AnalysisModels.Passage("s1","p","민서는 취소 가능한지 물었다."),
            new AnalysisModels.Passage("s2","p","지훈은 답했다."));
        var frames=input.putObject("sourceFrames");
        for(var p:passages) {
            var row=frames.putArray(p.id()).addObject().put("sourceQuote",p.text()).put("actor","명시되지 않음")
                .put("action","발언").put("target","").put("attribution","").put("kind","reported_event");
            row.putArray("qualifiers");
        }
        var projected=GroqResearchReplay.framedFidelityInput(input,passages,mapper);
        assertThat(projected.at("/sourceFrameHints/status").asText()).isEqualTo("model_generated_unverified");
        assertThat(projected.at("/sourceFrameHints/frames").has("s1")).isTrue();
        assertThat(projected.at("/sourceFrameHints/frames").has("s2")).isFalse();
        assertThat(projected.toString()).doesNotContain("gold","sourceQuote");
        ((ObjectNode)frames.at("/s1/0")).put("sourceQuote","invented");
        assertThatThrownBy(()->GroqResearchReplay.framedFidelityInput(input,passages,mapper)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void sourceOnlyFramesExcludeDraftAndEvaluationAnnotations() throws Exception {
        var input=input();
        var passages=List.of(new AnalysisModels.Passage("s1","p","민서는 취소 가능한지 물었다."),
            new AnalysisModels.Passage("s2","p","지훈은 답했다."));
        var capture=mapper.createObjectNode();
        capture.putArray("contents").addObject().putArray("parts").addObject().put("text",mapper.writeValueAsString(ReadingRelationsResearch.input(input,mapper)));
        capture.putObject("generationConfig").set("responseJsonSchema",mapper.valueToTree(java.util.Map.of("type","object","properties",
            java.util.Map.of("frames",ClaimFrameResearch.sourceBoundSchema(passages)),"required",List.of("frames"),"additionalProperties",false)));
        assertThat(capture.toString()).doesNotContain("candidates","gold","지훈은 취소 가능한지 물었어요");
        GroqResearchReplay.validateCaptured("source-only-frames",input,capture,passages,mapper);
        ((ObjectNode)capture.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(input));
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("source-only-frames",input,capture,passages,mapper))
            .hasMessageContaining("input differs");
        var missing=mapper.readTree("{\"frames\":{}}");
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("source-only-frames",missing,input,passages,mapper))
            .isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void relationReviewRejectsMissingStructureWithoutCertifyingMeaning() throws Exception {
        var input=input();var capture=captured(input);
        ((ObjectNode)capture.path("generationConfig")).set("responseJsonSchema",FidelityEvidenceReferences.schema(mapper,true));
        GroqResearchReplay.validateCaptured("source-fidelity-relations-refs",input,capture,List.of(),mapper);
        var answer=mapper.readTree("""
            {"assessments":[{"candidateId":"c1","verdict":"consistent","reason":"구조만 유효한 판정",
            "sourceRelations":[{"subject":"민서","relation":"물었다","object":"취소 가능 여부","qualifiers":""}],
            "candidateRelations":[{"subject":"지훈","relation":"물었다","object":"취소 가능 여부","qualifiers":""}],
            "evidence":[{"sourceId":"s1"}]}]}
            """);
        // Deliberately wrong semantic verdict: structural validation must not be reported as quality approval.
        assertThat(GroqResearchReplay.validateOutput("source-fidelity-relations-refs",answer,input,List.of(),mapper).size()).isEqualTo(1);
        ((ObjectNode)answer.at("/assessments/0")).putArray("candidateRelations");
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("source-fidelity-relations-refs",answer,input,List.of(),mapper))
            .hasMessageContaining("Missing relations");
    }
    @Test void workedExampleIsValidAndCannotSupplySourceIdsToRealAnswer() throws Exception {
        String guide;
        try(var stream=getClass().getResourceAsStream("/narrative-fidelity/worked-retelling.ko.txt")) {
            guide=new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        }
        String raw=guide.lines().filter(line->line.startsWith("{\"readingUnits\"")).findFirst().orElseThrow();
        var example=mapper.readTree(raw);
        var examplePassages=List.of(new AnalysisModels.Passage("e1","p","제안"),new AnalysisModels.Passage("e2","p","조건"),
            new AnalysisModels.Passage("e3","p","예정"),new AnalysisModels.Passage("e4","p","안내"));
        assertThat(GroqResearchReplay.validateOutput("narrative-worked-example",example,mapper.createObjectNode(),examplePassages,mapper).size()).isEqualTo(2);
        var real=List.of(new AnalysisModels.Passage("s1","p","실제 본문"));
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("narrative-worked-example",example,mapper.createObjectNode(),real,mapper))
            .isInstanceOf(RuntimeException.class);
        var input=mapper.readTree("{\"document\":{\"url\":\"https://example.invalid\",\"title\":\"test\"},\"sources\":[]}");
        var before=GroqResearchReplay.conditionalNarrativeRequest(input,real,mapper);
        var after=GroqResearchReplay.workedNarrativeRequest(input,real,mapper);
        assertThat(after.path("contents")).isEqualTo(before.path("contents"));
        assertThat(after.path("generationConfig")).isEqualTo(before.path("generationConfig"));
        GroqResearchReplay.validateCaptured("narrative-worked-example",input,after,real,mapper);
    }
    @Test void concisePromptKeepsSourceAndSchemaAndCannotWeakenCoverage() throws Exception {
        var input=mapper.readTree("""
            {"document":{"url":"https://example.invalid/new","title":"새 토론"},"sources":[],"gold":"SECRET_EVALUATION_ONLY"}
            """);
        var passages=List.of(new AnalysisModels.Passage("s1","#a","의무화에는 반대해요."),
            new AnalysisModels.Passage("s2","#b","선택 참여는 괜찮아요."));
        var base=GroqResearchReplay.workedNarrativeRequest(input,passages,mapper);
        var candidate=GroqResearchReplay.conciseNarrativeRequest(input,passages,mapper);
        assertThat(candidate.path("contents")).isEqualTo(base.path("contents"));
        assertThat(candidate.path("generationConfig")).isEqualTo(base.path("generationConfig"));
        assertThat(candidate.toString()).doesNotContain("SECRET_EVALUATION_ONLY");
        GroqResearchReplay.validateCaptured("narrative-concise-retelling",input,candidate,passages,mapper);
        var missing=mapper.readTree("""
            {"readingUnits":[{"endSourceId":"s2","title":"의견","paragraphs":[{"sourceIds":["s1"],"text":"의무화에 반대해요."}]}]}
            """);
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("narrative-concise-retelling",missing,input,passages,mapper))
            .isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)candidate.at("/systemInstruction/parts/0")).put("text","modified");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("narrative-concise-retelling",input,candidate,passages,mapper))
            .hasMessageContaining("prompt differs");
    }
    @Test void relationCandidateRejectsMissingOrForeignReferencesButDoesNotCertifyMeaning() throws Exception {
        var input=mapper.readTree("{\"document\":{\"url\":\"https://example.invalid\",\"title\":\"검토 상태\"},\"sources\":[],\"gold\":\"PRIVATE_EXPECTED_ANSWER\"}");
        var passages=List.of(new AnalysisModels.Passage("s1","#a","날짜 변경은 아직 검토하지 않았다."),
            new AnalysisModels.Passage("s2","#b","결정 전까지 자료 전송을 보류했다."));
        var request=GroqResearchReplay.relationNarrativeRequest(input,passages,mapper);
        GroqResearchReplay.validateCaptured("narrative-relation-preservation",input,request,passages,mapper);
        assertThat(request.toString()).doesNotContain("PRIVATE_EXPECTED_ANSWER");
        var answer=mapper.readTree("""
            {"readingUnits":[{"endSourceId":"s2","title":"진행 상황","paragraphs":[
              {"sourceIds":["s1"],"text":"날짜 변경을 검토 중이에요."},
              {"sourceIds":["s2"],"text":"결정 전까지 전송을 보류했어요."}]}]}
            """);
        // The first sentence is deliberately wrong. IDs alone cannot approve semantic fidelity.
        assertThat(GroqResearchReplay.validateOutput("narrative-relation-preservation",answer,input,passages,mapper).size()).isEqualTo(1);
        var omitted=answer.deepCopy();
        ((com.fasterxml.jackson.databind.node.ArrayNode)omitted.at("/readingUnits/0/paragraphs")).remove(1);
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("narrative-relation-preservation",omitted,input,passages,mapper))
            .isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)answer.at("/readingUnits/0/paragraphs/1")).putArray("sourceIds").add("foreign-source");
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("narrative-relation-preservation",answer,input,passages,mapper))
            .isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)request.at("/systemInstruction/parts/0")).put("text","different prompt");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("narrative-relation-preservation",input,request,passages,mapper))
            .hasMessageContaining("prompt differs");
    }
    @Test void stateExamplesKeepSourceAndSchemaAndCannotWeakenCoverage() throws Exception {
        var input=mapper.readTree("""
            {"document":{"url":"https://example.invalid/new","title":"새 토론"},"sources":[],"gold":"SECRET_EVALUATION_ONLY"}
            """);
        var passages=List.of(new AnalysisModels.Passage("s1","#a","의무화에는 반대해요."),
            new AnalysisModels.Passage("s2","#b","선택 참여는 괜찮아요."));
        var base=GroqResearchReplay.workedNarrativeRequest(input,passages,mapper);
        var candidate=GroqResearchReplay.stateNarrativeRequest(input,passages,mapper);
        assertThat(candidate.path("contents")).isEqualTo(base.path("contents"));
        assertThat(candidate.path("generationConfig")).isEqualTo(base.path("generationConfig"));
        assertThat(candidate.toString()).doesNotContain("SECRET_EVALUATION_ONLY");
        GroqResearchReplay.validateCaptured("narrative-state-preservation",input,candidate,passages,mapper);
        var missing=mapper.readTree("""
            {"readingUnits":[{"endSourceId":"s2","title":"의견","paragraphs":[{"sourceIds":["s1"],"text":"의무화에 반대해요."}]}]}
            """);
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("narrative-state-preservation",missing,input,passages,mapper))
            .isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)candidate.at("/systemInstruction/parts/0")).put("text","modified");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("narrative-state-preservation",input,candidate,passages,mapper))
            .hasMessageContaining("prompt differs");
    }
    @Test void conditionalExamplesKeepSourceAndSchemaAndCannotWeakenCoverage() throws Exception {
        var input=mapper.readTree("""
            {"document":{"url":"https://example.invalid/new","title":"새 토론"},"sources":[],"gold":"SECRET_EVALUATION_ONLY"}
            """);
        var passages=List.of(new AnalysisModels.Passage("s1","#a","의무화에는 반대해요."),
            new AnalysisModels.Passage("s2","#b","선택 참여는 괜찮아요."));
        var base=GroqResearchReplay.speakerNarrativeRequest(input,passages,mapper);
        var candidate=GroqResearchReplay.conditionalNarrativeRequest(input,passages,mapper);
        assertThat(candidate.path("contents")).isEqualTo(base.path("contents"));
        assertThat(candidate.path("generationConfig")).isEqualTo(base.path("generationConfig"));
        assertThat(candidate.toString()).doesNotContain("SECRET_EVALUATION_ONLY");
        GroqResearchReplay.validateCaptured("narrative-conditional-paraphrase",input,candidate,passages,mapper);
        var missing=mapper.readTree("""
            {"readingUnits":[{"endSourceId":"s2","title":"의견","paragraphs":[{"sourceIds":["s1"],"text":"의무화에 반대해요."}]}]}
            """);
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("narrative-conditional-paraphrase",missing,input,passages,mapper))
            .isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)candidate.at("/systemInstruction/parts/0")).put("text","modified");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("narrative-conditional-paraphrase",input,candidate,passages,mapper))
            .hasMessageContaining("prompt differs");
    }
    @Test void questionProbeUsesOnlyDraftAndQuestionAndCannotCiteHeldOutSource() throws Exception {
        var input=mapper.readTree("""
            {"passages":[{"id":"draft-1","text":"방패는 화씨 2600도까지 견디도록 설계됐어요."}],
             "questions":[{"id":"q1","text":"실제로 예상되는 방패 온도는 얼마인가요?","sourceAnswer":"화씨 1800도"}],
             "source":{"text":"The shield is expected to warm to 1800 degrees Fahrenheit."},
             "gold":"not_stated"}
            """);
        var captured=mapper.createObjectNode();
        captured.putArray("contents").addObject().putArray("parts").addObject()
            .put("text",mapper.writeValueAsString(ReadingQuestionResearch.probeInput(input,mapper)));
        captured.putObject("generationConfig").set("responseJsonSchema",mapper.valueToTree(ReadingQuestionResearch.schema(input)));
        GroqResearchReplay.validateCaptured("qa-probe",input,captured,List.of(),mapper);
        assertThat(captured.toString()).doesNotContain("1800","sourceAnswer","gold");
        var output=mapper.readTree("""
            {"answers":[{"questionId":"q1","status":"not_stated","answer":"예상 온도는 제시되지 않았어요.","excerpts":[]}]}
            """);
        assertThat(GroqResearchReplay.validateOutput("qa-probe",output,input,List.of(),mapper).size()).isEqualTo(1);
        var answer=(ObjectNode)output.path("answers").get(0);
        answer.put("status","answered");answer.put("answer","화씨 1800도예요.");
        answer.putArray("excerpts").addObject().put("blockId","draft-1").put("quote","화씨 1800도");
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("qa-probe",output,input,List.of(),mapper))
            .isInstanceOf(ReaderValidationFailure.class);
        var contaminated=ReadingQuestionResearch.probeInput(input,mapper).deepCopy();
        ((ObjectNode)contaminated).put("sourceAnswer","화씨 1800도");
        ((ObjectNode)captured.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(contaminated));
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("qa-probe",input,captured,List.of(),mapper))
            .hasMessageContaining("input differs");
    }
    @Test void narrativeUsesProductionInputWithoutExternalVerificationAndRejectsMissingCoverage()throws Exception {
        var input=mapper.readTree("""
            {"document":{"url":"https://example.org","title":"안내"},"sources":[]}
            """);
        var passages=List.of(new AnalysisModels.Passage("s1","p","개방을 제안했다."),
            new AnalysisModels.Passage("s2","p","안전요원 배치를 조건으로 했다."),
            new AnalysisModels.Passage("comment-1","li","댓글"));
        var request=GroqResearchReplay.narrativeRequest(input,passages,mapper);
        var payload=mapper.readTree(request.at("/contents/0/parts/0/text").asText());
        assertThat(payload.path("sources").isEmpty()).isTrue();assertThat(payload.path("passages").size()).isEqualTo(2);
        GroqResearchReplay.validateCaptured("narrative-initial",input,request,passages,mapper);
        var output=mapper.readTree("""
            {"readingUnits":[{"endSourceId":"s2","title":"개방 조건","paragraphs":[{"sourceIds":["s1","s2"],"text":"안전요원을 배치하고 개방하자고 제안했어요."}]}]}
            """);
        assertThat(GroqResearchReplay.validateOutput("narrative-initial",output,input,passages,mapper).size()).isEqualTo(1);
        ((ObjectNode)output.at("/readingUnits/0/paragraphs/0")).putArray("sourceIds").add("s1");
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("narrative-initial",output,input,passages,mapper)).isInstanceOf(ReaderValidationFailure.class);
        ((ObjectNode)request.at("/systemInstruction/parts/0")).put("text","changed");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("narrative-initial",input,request,passages,mapper)).hasMessageContaining("prompt differs");
    }
    JsonNode input()throws Exception{return mapper.readTree("""
        {"passages":[{"id":"s1","text":"민서는 취소 가능한지 물었다."},{"id":"s2","text":"지훈은 답했다."}],
        "sourceAuthors":{"s1":"민서","s2":"지훈"},
        "candidates":[{"id":"c1","text":"지훈은 취소 가능한지 물었어요.","sourceIds":["s1"]}],
        "gold":"meaning_changed"}
        """);}
    JsonNode captured(JsonNode input)throws Exception {
        var out=mapper.createObjectNode();
        out.putArray("contents").addObject().putArray("parts").addObject().put("text",mapper.writeValueAsString(SourceFidelityResearch.input(input,mapper)));
        out.putObject("generationConfig").set("responseJsonSchema",FidelityEvidenceReferences.schema(mapper,false));return out;
    }
    @Test void matchesProjectedInputWithoutLeakingGoldAndRejectsAuthorDrift()throws Exception {
        var input=input();var capture=captured(input);var before=input.deepCopy();
        GroqResearchReplay.validateCaptured("source-fidelity-refs",input,capture,List.of(),mapper);
        assertThat(capture.toString()).doesNotContain("gold");assertThat(input).isEqualTo(before);
        ((ObjectNode)input.path("sourceAuthors")).put("s1","다른 사람");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("source-fidelity-refs",input,capture,List.of(),mapper)).hasMessageContaining("input differs");
    }
    @Test void rejectsSchemaDriftAndUnsupportedContractsBeforeCalling()throws Exception {
        var input=input();var capture=captured(input);((ObjectNode)capture.path("generationConfig")).putObject("responseJsonSchema");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("source-fidelity-refs",input,capture,List.of(),mapper)).hasMessageContaining("schema differs");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("unknown",input,capture,List.of(),mapper)).hasMessageContaining("Unsupported");
    }
    @Test void acceptsStoredRequiredOrderingButRejectsMissingRequirements()throws Exception {
        var input=input();var capture=captured(input);
        capture=mapper.readTree(ResearchRequestOrder.normalize(mapper.writeValueAsBytes(capture),mapper));
        GroqResearchReplay.validateCaptured("source-fidelity-refs",input,capture,List.of(),mapper);
        var changed=capture.deepCopy();
        ((ObjectNode)changed.at("/generationConfig/responseJsonSchema")).putArray("required");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("source-fidelity-refs",input,changed,List.of(),mapper)).hasMessageContaining("schema differs");
    }
    @Test void restoresOnlyOwnedEvidenceAndDoesNotScoreSemanticCorrectness()throws Exception {
        var input=input();var output=mapper.readTree("""
            {"assessments":[{"candidateId":"c1","verdict":"consistent","reason":"검토 의견","evidence":[{"sourceId":"s1"}]}]}
            """);
        var result=GroqResearchReplay.validateOutput("source-fidelity-refs",output,input,List.of(),mapper);
        assertThat(result.get(0).path("verdict").asText()).isEqualTo("consistent");
        assertThat(result.get(0).at("/evidence/0/sourceQuote").asText()).isEqualTo("민서는 취소 가능한지 물었다.");
        assertThat(output.at("/assessments/0/evidence/0").has("sourceQuote")).isFalse();
        ((ObjectNode)output.at("/assessments/0/evidence/0")).put("sourceId","s2");
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("source-fidelity-refs",output,input,List.of(),mapper)).isInstanceOf(ReaderValidationFailure.class);
    }
    @Test void referenceRepairsReplayExistingEvidenceAndRejectDrift() throws Exception {
        JsonNode fixture;
        try(var stream=getClass().getResourceAsStream("/narrative-literal/b485-hint-references.json")){fixture=mapper.readTree(stream);}
        var input=fixture.path("input");var passages=new java.util.ArrayList<AnalysisModels.Passage>();
        for(var p:input.path("passages"))passages.add(new AnalysisModels.Passage(p.path("id").asText(),p.path("selector").asText(),p.path("text").asText()));
        var captured=mapper.createObjectNode();
        captured.putArray("contents").addObject().putArray("parts").addObject().put("text",mapper.writeValueAsString(NarrativeEditTargets.input(input,passages)));
        captured.putObject("generationConfig").set("responseJsonSchema",NarrativeHintReferences.schema(NarrativeEditTargets.schema(input,passages,mapper),input,passages,mapper));
        GroqResearchReplay.validateCaptured("narrative-edit-references",input,captured,passages,mapper);
        assertThat(GroqResearchReplay.validateOutput("narrative-edit-references",fixture.path("wire"),input,passages,mapper)).isEqualTo(fixture.path("expected"));
        ((ObjectNode)captured.path("generationConfig")).set("responseJsonSchema",NarrativeEditTargets.schema(input,passages,mapper));
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("narrative-edit-references",input,captured,passages,mapper)).hasMessageContaining("schema differs");
        var invalid=fixture.path("wire").deepCopy();
        ((ObjectNode)invalid.at("/hintReviews/temperature-unit-review")).putArray("targetIds").add("foreign");
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("narrative-edit-references",invalid,input,passages,mapper)).isInstanceOf(ReaderValidationFailure.class);
    }

    @Test void speakerParagraphCandidateChangesOnlyInstructionAndKeepsCoverageValidation()throws Exception {
        var input=mapper.readTree("{\"document\":{\"url\":\"https://example.org\",\"title\":\"안내\"},\"sources\":[]}");
        var ps=List.of(new AnalysisModels.Passage("s1","p","가람은 찬성했다."),new AnalysisModels.Passage("s2","p","나래는 반대했다."));
        var base=narrativeBase(input,ps);var candidate=GroqResearchReplay.speakerNarrativeRequest(input,ps,mapper);
        assertThat(candidate.path("contents")).isEqualTo(base.path("contents"));
        assertThat(candidate.path("generationConfig")).isEqualTo(base.path("generationConfig"));
        assertThat(candidate.at("/systemInstruction/parts/0/text").asText()).isEqualTo(base.at("/systemInstruction/parts/0/text").asText()+"\n"+GroqResearchReplay.SPEAKER_PARAGRAPHS);
        GroqResearchReplay.validateCaptured("narrative-speaker-paragraphs",input,candidate,ps,mapper);
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("narrative-initial",input,candidate,ps,mapper)).hasMessageContaining("prompt differs");
        var output=mapper.readTree("{\"readingUnits\":[{\"endSourceId\":\"s2\",\"title\":\"입장\",\"paragraphs\":[{\"sourceIds\":[\"s1\"],\"text\":\"가람은 찬성했어요.\"},{\"sourceIds\":[\"s2\"],\"text\":\"나래는 반대했어요.\"}]}]}");
        assertThat(GroqResearchReplay.validateOutput("narrative-speaker-paragraphs",output,input,ps,mapper).size()).isEqualTo(1);
        ((com.fasterxml.jackson.databind.node.ArrayNode)output.at("/readingUnits/0/paragraphs")).remove(1);
        assertThatThrownBy(()->GroqResearchReplay.validateOutput("narrative-speaker-paragraphs",output,input,ps,mapper)).isInstanceOf(ReaderValidationFailure.class);
    }
    JsonNode narrativeBase(JsonNode input,List<AnalysisModels.Passage> ps)throws Exception{return GroqResearchReplay.narrativeRequest(input,ps,mapper);}

}
