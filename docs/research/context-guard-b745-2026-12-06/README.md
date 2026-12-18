# B745 — 같은 원문·지침의 무료 모델 비교

목표 active/progress, 운영B737 유지. 기존 Chrome 실패자료를 사용한 진단이며 미사용 평가가 아니다. 전체 원문·조건14개·지침·JSON schema를 동일 캡처로 제공했다. Gemini thinking MEDIUM과 Groq reasoning medium은 동일 연산량을 뜻하지 않는다.

## 모델 선택 근거

[Groq 공식 모델 목록](https://console.groq.com/docs/models)과 [구조화 출력](https://console.groq.com/docs/structured-outputs)을 확인하고 사용자 확인 무료 계정의 openai/gpt-oss-120b를 선택했다. Gemini 2.5 Flash는 [공식 Firebase 안내](https://firebase.google.com/docs/ai-logic/thinking)에 2026-12-01부터 3.5 Flash Lite로 라우팅된다고 되어 있어 독립 모델 비교로 삼지 않았다. 이름만 다른 동일 백엔드를 비교했다고 주장하지 않는다.

## 실제 결과

- Groq 1차: HTTP200/10.812초, 입력3497·출력4697(추론1582포함)·합계8194토큰. 최종 답변 JSON 파싱에서 JsonParseException. 당시 최종 답변 원문 보존 전이라 원인을 소급 확정할 수 없다.
- Gemini 동일 요청: 전체9.700초, 입력3190·출력3946·합계7136토큰. 제안0, 잘못된 대상14개 거부, 후보14개 미연결. 구조검증 성공은 품질 성공이 아니다.
- Groq 진단1회: HTTP400/10.853초, providerErrorCode=json_validate_failed. 사용량 응답 없음. 0토큰으로 세지 않는다. 생성 결과가 제공자 스키마 검증을 통과하지 못한 실패로 기록한다.

총3HTTP, 보고된 토큰 합계15330 + 두 번째 Groq 사용량 미상. 503은 없었으나 이 세 호출로 성공률이나 모델 의미 품질 우열을 추정할 수 없다. 모두 서비스 승격하지 않는다.

## 진단 도구 수정

Groq 연구 계약에서 finish_reason/refusal/tool_calls를 검증한 후 message.content만 분리해 보존하도록 했다. 추론 필드나 제공자 전체 응답은 저장하지 않는다. JSON 파싱 전 최종 텍스트·해시를 남기고 파싱 실패의 행/열만 기록한다. 현재 실패한 첫 응답은 복구할 수 없고, 두 번째400은 최종 답변이 없어 이 파일도 없다. 합성 malformed final+private reasoning 회귀로 최종 내용만 추출되는 것을 검증했다.

연구 지표의 unreviewedSources도 최상위 미검토 목록을 읽도록 보완했다. 기존 coverage 필드만 읽으면 새 연구 계약의 미검토가 0처럼 기록될 수 있었다. proposedLinks/unlinkedCandidates를 함께 기록한다.

다음에는 의미 과제와 복잡한 JSON 출력을 분리해, 작은 동일 입력의 간결한 판정 계약으로 모델 요인을 확인할 필요가 있다. 실제 원문 전체 범위·미사용 평가·운영 통합 목표는 유지한다.

전체 backend:test/bootJar 성공: 671개 중658통과13skip, 실패0/오류0.
