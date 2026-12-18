package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class FailureLessonsTest {
    static void assertAllLessons(String instructions) {
        try (var stream = FailureLessonsTest.class.getResourceAsStream("/prompts/failure-lessons.ko.json")) {
            var examples = new ObjectMapper().readTree(stream).path("examples");
            assertThat(examples.size()).isGreaterThanOrEqualTo(103);
            assertThat(examples.findValuesAsText("id")).contains(
                "B847-GRAPH-BEYOND-NEAREST", "B847-INVENTORY-EXPLICIT-UNCERTAINTY");
            assertThat(instructions).containsOnlyOnce(FailureLessons.MARKER);
            for (var example : examples) {
                assertThat(instructions).containsOnlyOnce("사례 " + example.path("id").asText() + " · ");
                assertThat(instructions).contains(example.path("why").asText());
                for(String field:java.util.List.of("source","bad","why","good","boundary")) {
                    var value=example.path(field);
                    assertThat(instructions).contains(value.isTextual()?value.asText():new ObjectMapper().writeValueAsString(value));
                }
            }
        } catch (java.io.IOException failure) {
            throw new AssertionError(failure);
        }
    }

    @Test void rejectsMissingTruncatedChangedDuplicateAndUserOnlyMaterial() throws Exception {
        var complete=FailureLessons.appendTo("TASK");
        for(var broken:java.util.List.of("TASK", FailureLessons.MARKER, complete.substring(0,complete.length()-20),
                complete.replace("원문:", "변조:"),complete+complete)) {
            assertThatThrownBy(()->FailureLessons.requireComplete(broken)).isInstanceOf(ApiFailure.class);
        }
        var mapper=new ObjectMapper();
        var payload=mapper.writeValueAsBytes(java.util.Map.of("contents",java.util.List.of(java.util.Map.of("text",complete))));
        assertThatThrownBy(()->FailureLessons.verifyPayload(payload)).isInstanceOf(ApiFailure.class);
        assertThatThrownBy(()->FailureLessons.appendTo(FailureLessons.MARKER)).isInstanceOf(ApiFailure.class);
        FailureLessons.requireComplete(complete);
        FailureLessons.requireComplete(FailureLessons.appendEnglishTo("TASK"));
    }

    @Test void completeLessonsAreNotSilentlySampledOrRepeated() {
        var prompt = FailureLessons.appendTo("CURRENT_TASK_SCHEMA");
        assertAllLessons(prompt);
        assertThat(FailureLessons.appendTo(prompt)).isEqualTo(prompt);
        assertThat(prompt).startsWith("CURRENT_TASK_SCHEMA");
        assertThat(prompt).contains("현재 호출의 응답 스키마와 담당 범위가 우선", "현재 결과에 섞거나 근거로 인용하지 않는다");
    }

    @Test void englishEditionPreservesEverySourceAndAnswerAndRequiresKoreanOutput() throws Exception {
        var mapper = new ObjectMapper();
        try (var ko = getClass().getResourceAsStream("/prompts/failure-lessons.ko.json");
             var en = getClass().getResourceAsStream("/prompts/failure-lessons.en.json")) {
            var originals = mapper.readTree(ko).path("examples");
            var translated = mapper.readTree(en).path("examples");
            assertThat(translated.size()).isEqualTo(originals.size());
            var prompt = FailureLessons.appendEnglishTo("CURRENT_SCHEMA");
            for (int i = 0; i < originals.size(); i++) {
                for (String field : new String[]{"id", "source", "bad", "good", "provenance"})
                    assertThat(translated.get(i).path(field)).isEqualTo(originals.get(i).path(field));
                assertThat(prompt).containsOnlyOnce("Example " + translated.get(i).path("id").asText() + " · ");
                assertThat(prompt).contains(translated.get(i).path("why").asText());
            }
            assertThat(prompt).contains("reader-facing text in Korean", "WHY IT IS WRONG", "DO NOT OVERCORRECT");
            assertThat(FailureLessons.appendEnglishTo(prompt)).isEqualTo(prompt);
        }
    }
    @Test void newEnglishExplanationsAreTranslatedRatherThanPrefixedKorean() throws Exception {
        var mapper=new ObjectMapper();
        try(var stream=getClass().getResourceAsStream("/prompts/failure-lessons.en.json")) {
            var examples=mapper.readTree(stream).path("examples");
            for(int i=67;i<examples.size();i++) {
                var row=examples.get(i);
                for(String field:java.util.List.of("title","why","boundary")) {
                    assertThat(row.path(field).asText()).doesNotContain("Observed failure:","Preserve the following audited distinction:","Do not overcorrect:");
                    assertThat(row.path(field).asText()).doesNotMatch(".*[가-힣].*");
                }
            }
        }
    }

    @Test void conditionDiscoveryAndLinkingUseCompleteLessons() throws Exception {
        var mapper=new ObjectMapper();
        var input=new AnalysisModels.EvaluationInput(new AnalysisModels.DocumentInfo("https://example.com","제목"),
            java.util.List.of(new AnalysisModels.Passage("section-1","#p","개인 계정만 지원합니다.")),java.util.List.of());
        var inventory=ContextGuardConditionInventory.request(input,mapper);
        assertAllLessons(inventory.at("/systemInstruction/parts/0/text").asText());
        var data=mapper.readTree("""
            {"conditionInventory":{"inspections":[{"sourceId":"section-1","status":"found","reason":"계정 제한",
            "items":[{"quote":"개인 계정만 지원합니다.","kind":"condition","reason":"계정 제한"}]}]}}
            """);
        assertAllLessons(ContextGuardConditionLinker.request(data,input,mapper).at("/systemInstruction/parts/0/text").asText());
        assertAllLessons(ContextGuardConditionClaimReview.request(data,input,mapper).at("/systemInstruction/parts/0/text").asText());
    }

    @Test void contextGuardAndItsRepairActuallyReceiveTheWholeCatalog() throws Exception {
        var mapper=new ObjectMapper();
        var input=new AnalysisModels.EvaluationInput(new AnalysisModels.DocumentInfo("https://example.com","제목"),
            java.util.List.of(new AnalysisModels.Passage("section-1","#p","개인 계정만 지원합니다.")),java.util.List.of());
        var reviewer=new ContextGuardReviewer("unused","gemini-test",java.net.URI.create("https://example.invalid"),mapper,null,(s,n)->{});
        var request=reviewer.request(input,ContextGuard.unavailable());
        assertAllLessons(mapper.readTree(request).at("/systemInstruction/parts/0/text").asText());
        var previous=mapper.readTree("{\"inspections\":[],\"decisions\":[]}");
        var repair=reviewer.repairRequest(request,previous,input,java.util.Set.of("section-1"));
        assertAllLessons(repair.at("/systemInstruction/parts/0/text").asText());
    }

}
