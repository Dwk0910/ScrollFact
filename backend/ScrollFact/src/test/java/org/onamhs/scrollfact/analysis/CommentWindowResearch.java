package org.onamhs.scrollfact.analysis;

import java.util.*;
import java.util.regex.Pattern;

/** Research only: lossless focus windows, with full original retained as context. */
final class CommentWindowResearch {
    record Window(int start, int end, String text) {}
    static List<Window> split(String text, int targetChars) {
        if (targetChars < 1) throw new IllegalArgumentException("targetChars must be positive");
        var result = new ArrayList<Window>();
        var boundaries = new ArrayList<Integer>();
        var matcher = Pattern.compile("\\r?\\n[ \t]*\\r?\\n(?:[ \t]*\\r?\\n)*").matcher(text);
        while (matcher.find()) boundaries.add(matcher.end());
        if (boundaries.isEmpty() || boundaries.get(boundaries.size()-1) != text.length()) boundaries.add(text.length());
        int start = 0, end = 0;
        for (int boundary : boundaries) {
            if (boundary - start > targetChars && end > start) {
                result.add(new Window(start, end, text.substring(start, end)));
                start = end;
            }
            end = boundary;
        }
        if (end > start) result.add(new Window(start, end, text.substring(start, end)));
        return List.copyOf(result);
    }
    static final String INSTRUCTIONS = """
        이번 호출은 전체 댓글 중 focusWindow 범위의 입장을 추출하는 분담 작업이다.
        원문 전체는 문맥을 이해하고 조건·발언자를 연결하기 위한 자료로 유지되어 있다.
        focusWindow 안에서 표현된 각 독립적인 행동·입장·질문을 빠짐없이 읽는다.
        범위 밖에서 시작된 입장을 새로 추출하지 않지만 범위 안 입장을 제한하는 앞뒤 조건·예외·이유는 함께 보존한다.
        목록 안의 행동도 선택 여부·적용 조건이 다르면 구별한다. 조건 없는 의무로 일반화하지 않는다.
        출력은 기존 commentPositions 형식을 사용한다. 다른 댓글의 positions는 빈 배열이다.
        focusWindow는 분담 범위일 뿐 사실 확인 결과나 강조 중요도 판단이 아니다.
        """;
}
