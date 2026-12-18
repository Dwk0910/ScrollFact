package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.HashSet;

/** Reviewed teaching material, not retrieved evidence or a replacement output schema. */
final class FailureLessons {
    static final String MARKER = "[SCROLLFACT_FAILURE_LESSONS_V1]";
    private static final String TEXT = load(false);
    private static final String ENGLISH_TEXT = load(true);

    static String appendTo(String instructions) {
        if (instructions.contains(MARKER)) { requireComplete(instructions); return instructions; }
        return instructions + "\n\n" + TEXT;
    }

    static String appendEnglishTo(String instructions) {
        if (instructions.contains(MARKER)) { requireComplete(instructions); return instructions; }
        return instructions + "\n\n" + ENGLISH_TEXT;
    }

    static void requireComplete(String instructions) {
        int marker = instructions.indexOf(MARKER);
        if (marker < 0 || instructions.indexOf(MARKER, marker + MARKER.length()) >= 0
                || !(instructions.contains(TEXT) || instructions.contains(ENGLISH_TEXT)))
            throw new ApiFailure(500, "prompt_material_missing",
                "AI 요청에 현재 필수 오답 예시집이 온전히 포함되지 않아 전송을 중단했습니다.");
    }

    static String verifyPayload(byte[] payload) throws IOException {
        var root = new ObjectMapper().readTree(payload);
        var system = new StringBuilder();
        for (var part : root.path("systemInstruction").path("parts"))
            system.append(part.path("text").asText());
        requireComplete(system.toString());
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(payload));
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static String load(boolean english) {
        try (var stream = FailureLessons.class.getResourceAsStream("/prompts/failure-lessons." + (english ? "en" : "ko") + ".json")) {
            if (stream == null) throw new IllegalStateException("Failure lessons unavailable");
            var mapper = new ObjectMapper();
            var data = mapper.readTree(stream);
            var examples = data.path("examples");
            if (!examples.isArray() || examples.isEmpty()) throw new IllegalStateException("Empty failure lessons");
            var ids = new HashSet<String>();
            var text = new StringBuilder(MARKER).append(english ? """

                LEARN FROM THESE PREVIOUS FAILURE PATTERNS
                These examples teach how to read faithfully. They are not the current article, comments, or evidence.
                Read all examples. Apply their principles only where relevant to the current task.
                BAD ANSWER is deliberately wrong. WHY IT IS WRONG identifies what changed or disappeared.
                GOOD ANSWER illustrates an acceptable interpretation; it is not wording to copy into every answer.
                Source passages and Korean answer examples remain in Korean where wording distinctions matter.
                Write all reader-facing output in natural Korean, using calm 해요체 prose and clear Korean titles.
                Do not copy example names, numbers, claims, IDs, groups, or URLs into the current result.
                Example JSON illustrates meaning; it does not define your output schema.
                Follow the current call's schema and responsibility. A source-check call must not add narratives or reason fields.
                A grouping call must not write new explanations. A narrative call must not add warning or verification fields.
                Stage 1 does not perform external verification. A separately requested evidence check may use only its supplied evidence.
                First read the source's own limitations, corrections, and counterevidence. Do not flag faithful paraphrases or value differences as errors.
                Before writing, identify the actor, action, object, speaker, conditions, exceptions, dates, units, certainty, and stated reasons.
                Before returning, check both directions: missing source information and unsupported additions. Do not print this checklist.
                Correct missing conditions and invented relationships. Source IDs alone do not prove that the content was explained.
                """ : """

                아래는 과거 실패를 바탕으로 정리한 교육 사례다. 현재 입력의 기사·댓글·근거가 아니다.
                모든 사례의 오류 원리를 읽되 현재 작업에 해당하는 원리만 적용한다.
                '오답'은 따라 쓰지 말아야 할 표현이고 '왜 틀렸는가'는 원문과 달라진 관계를 설명한다.
                '올바른 설명'도 유일한 정답 문구가 아니다. 현재 원문에 맞춰 자연스럽게 설명한다.
                예시의 이름·숫자·주장·ID·그룹·URL을 현재 결과에 섞거나 근거로 인용하지 않는다.
                예시 속 JSON은 의미를 설명하기 위한 자료이며 출력 스키마가 아니다.
                현재 호출의 응답 스키마와 담당 범위가 우선한다. 구절 분류 호출에서 해설이나 reason을 추가하거나,
                묶기 호출에서 새 해설을 생성하거나, 해설 호출에서 경고·검증 필드를 만들지 않는다.
                원문 분석에서는 외부 검증을 했다고 말하지 않는다. 외부 대조를 별도로 요청받은 경우에는 실제 제공 자료만 사용한다.
                이미 원문에 있는 제한·정정·반대 근거를 먼저 읽는다. 정상 의역과 가치 차이에 오류를 만들지 않는다.
                작성 전에는 대상/행동/화자/조건/예외/시간/단위/확신/이유를 함께 파악한다.
                작성 후에는 각 사례의 오류 원리로 현재 결과를 점검하되, 점검표를 출력하거나 별도 호출을 요구하지 않는다.
                연결 ID가 있다는 것과 내용 보존은 다르다. 빠진 조건은 보완하고, 지어낸 관계는 제거한다.
                """);
            for (JsonNode example : examples) {
                for (String field : new String[]{"id", "title", "source", "bad", "why", "good", "boundary", "provenance"}) {
                    var value = example.path(field);
                    if (value.isMissingNode() || value.isNull() || (value.isTextual() && value.asText().isBlank()))
                        throw new IllegalStateException("Incomplete failure lesson: " + field);
                }
                if (!ids.add(example.path("id").asText())) throw new IllegalStateException("Duplicate failure lesson ID");
                text.append(english ? "\nExample " : "\n사례 ").append(example.path("id").asText()).append(" · ").append(example.path("title").asText());
                String[][] fields = english ? new String[][]{{"source", "SOURCE"}, {"bad", "BAD ANSWER — DO NOT USE"},
                    {"why", "WHY IT IS WRONG"}, {"good", "GOOD ANSWER"}, {"boundary", "DO NOT OVERCORRECT"}} : new String[][]{{"source", "원문"}, {"bad", "오답 — 사용 금지"}, {"why", "왜 틀렸는가"},
                    {"good", "올바른 설명"}, {"boundary", "정상 표현과의 경계"}};
                for (var field : fields) {
                    var value = example.path(field[0]);
                    text.append('\n').append(field[1]).append(": ")
                        .append(value.isTextual() ? value.asText() : mapper.writeValueAsString(value));
                }
                text.append('\n');
            }
            return text.append("\n[END_SCROLLFACT_FAILURE_LESSONS]\n").append(english
                ? "Now analyze only the current input. Return the required JSON with reader-facing text in Korean.\n"
                : "이제 교육 사례가 아닌 현재 입력만 분석하고 지정된 스키마로 반환한다.\n").toString();
        } catch (IOException failure) {
            throw new IllegalStateException("Failure lessons could not be loaded", failure);
        }
    }
}
