package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class FailureLessonsTest {
    static void assertAllLessons(String instructions) {
        try (var stream = FailureLessonsTest.class.getResourceAsStream("/prompts/failure-lessons.ko.json")) {
            var examples = new ObjectMapper().readTree(stream).path("examples");
            assertThat(examples.size()).isGreaterThanOrEqualTo(63);
            assertThat(instructions).containsOnlyOnce(FailureLessons.MARKER);
            for (var example : examples) {
                assertThat(instructions).containsOnlyOnce("사례 " + example.path("id").asText() + " · ");
                assertThat(instructions).contains(example.path("why").asText());
                assertThat(instructions).contains(example.path("bad").asText());
            }
        } catch (java.io.IOException failure) {
            throw new AssertionError(failure);
        }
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
}
