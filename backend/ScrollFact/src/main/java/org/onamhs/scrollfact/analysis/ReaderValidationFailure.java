package org.onamhs.scrollfact.analysis;

import java.util.Map;
import java.util.UUID;

/** Diagnostics contain fixed reason codes and structural positions, never model text. */
final class ReaderValidationFailure extends ApiFailure {
    final String errorId, reason, location;
    private static final Map<String, String> LABELS = Map.ofEntries(
        Map.entry("UNIT_COVERAGE", "해설 묶음의 원문 순서·포함 범위가 일치하지 않아요"),
        Map.entry("NARRATIVE_UNKNOWN_REFERENCE", "해설이 본문에 없는 원문 참조를 사용했어요"),
        Map.entry("NARRATIVE_REFERENCE_OUTSIDE_UNIT", "해설이 다른 묶음에 속한 원문을 참조했어요"),
        Map.entry("NARRATIVE_DUPLICATE_REFERENCE", "한 해설 문단에 같은 원문 참조가 중복됐어요"),
        Map.entry("NARRATIVE_MISSING_REFERENCE", "해설 묶음에 연결해야 할 원문 참조가 일부 빠졌어요"),
        Map.entry("UNIT_SHAPE", "해설 묶음의 필수 항목이 올바르지 않아요"),
        Map.entry("MISSING_BLOCK", "입력 문단이 결과에서 누락됐어요"),
        Map.entry("DUPLICATE_BLOCK", "같은 문단이 중복 반환됐어요"),
        Map.entry("UNKNOWN_BLOCK", "입력에 없는 문단 ID가 반환됐어요"),
        Map.entry("UNKNOWN_QUOTE_REF", "해당 문단에 없는 원문 참조가 반환됐어요"),
        Map.entry("QUOTE_REF_FORMAT", "원문 참조 형식이 잘못됐어요"),
        Map.entry("QUOTE_MISMATCH", "인용 구절이 원문과 일치하지 않아요"),
        Map.entry("SOURCE_REF_FORMAT", "외부 자료 참조 형식이 잘못됐어요"),
        Map.entry("UNKNOWN_SOURCE_REF", "제공한 외부 자료에 없는 참조가 반환됐어요"),
        Map.entry("UNKNOWN_EVIDENCE", "제공하지 않은 외부 자료가 인용됐어요"),
        Map.entry("EVIDENCE_MISMATCH", "외부 자료의 인용문이 원문과 일치하지 않아요"),
        Map.entry("EVIDENCE_REQUIRED", "근거가 필요한 판단에 외부 인용이 없어요"),
        Map.entry("CONTESTED_EVIDENCE", "엇갈린 근거 판단에 서로 다른 자료가 두 개 미만이에요"),
        Map.entry("PERSPECTIVE_SCOPE", "댓글 관점에 본문 발언이 섞였어요"),
        Map.entry("MISSING_PERSPECTIVE", "수집한 댓글이 관점 분류에서 누락됐어요"),
        Map.entry("QUOTED_ONLY_POSITION", "작성자의 응답 없이 인용문만 입장 근거로 선택했어요"),
        Map.entry("INVALID_PERSPECTIVE", "관점 그룹의 형식이나 원문 연결이 잘못됐어요"),
        Map.entry("DUPLICATE_PERSPECTIVE", "같은 발언이 관점에 중복 배정됐어요"),
        Map.entry("JSON_PARSE", "AI 응답의 JSON을 읽지 못했어요"),
        Map.entry("OUTPUT_SHAPE", "AI 응답의 필수 항목이나 자료형이 잘못됐어요"),
        Map.entry("INVALID_CHECK", "구절 판단의 분류 또는 필수 항목이 잘못됐어요"),
        Map.entry("INVALID_BLOCK", "문단 해설의 필수 항목이 잘못됐어요"),
        Map.entry("TEMPORAL_LITERAL_MISMATCH", "AI 해설의 시간 표현이 원문과 일치하지 않아요"),
        Map.entry("REPAIR_CONTRACT", "부분 수정 응답에 누락·중복 또는 허용하지 않은 항목이 있어요")
    );
    ReaderValidationFailure(String reason, String location) { this(reason, location, UUID.randomUUID().toString()); }
    private ReaderValidationFailure(String reason, String location, String id) {
        this(reason, location, id, "invalid_reader_output");
    }
    static ReaderValidationFailure temporal(String location) {
        return new ReaderValidationFailure("TEMPORAL_LITERAL_MISMATCH",location,UUID.randomUUID().toString(),"reader_temporal_mismatch");
    }
    private ReaderValidationFailure(String reason, String location, String id, String code) {
        super(502, code, LABELS.getOrDefault(reason, "AI 결과 형식을 검증하지 못했어요")
            + " 결과를 표시하지 않습니다. [" + reason + " · " + location + "] (오류 번호 " + id + ")");
        this.reason = reason; this.location = location; this.errorId = id;
    }
}
