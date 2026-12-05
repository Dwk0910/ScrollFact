# B572: Qwen 동일 운영 해설 비교

목적은 B564/B565에서 반복된 상태·조건·역할 변형이 다른 모델에서도 발생하는지 확인하는 것이다. 합성 커뮤니티 9개 원문, 현재 운영 해설 지침과 JSON 스키마를 그대로 사용했다. 원문은 자르지 않았다. Qwen의 이전 OTPM 1000 제한을 고려해 출력 상한 1000, 공식 지원 reasoning_effort=none을 명시했다. 추론 숨김(hidden)은 추론 비활성화와 다르다.

연구 어댑터에 Qwen만 none을 허용하고 OSS 등 다른 모델은 거절하는 검증을 추가했다. 운영 제공자·모델·키·서버는 바꾸지 않았다. 이 경로는 GeminiNarrativeReader의 실제 지침/입력/스키마를 검증해서 Groq 연구 Caller로 변환한다. 운영 Groq 전체 서비스 경로와 같다고 주장하지 않는다. 기존 제한적 재시도 정책을 유지하며 최대 HTTP2를 허용했지만, 재시도 대상이 아닌 HTTP400에서 실제 1회로 종료했다.

결과: 829ms, HTTP400/json_validate_failed. 최종 답변과 토큰 사용량이 없어 의미 품질 미평가다. 0토큰이라고 간주하지 않는다. 출력 한도 부족/스키마 제약/제공자 구현 중 원인은 이 로그만으로 확정할 수 없다. strict=true 요청이지만 공식 지원 표만으로 실제 성공을 보장하지 않는다. 자동 JSON 모드 완화·원문 축약·동일 요청 반복은 하지 않았다.

검증: backend:test 및 bootJar 성공. 479개 중 469 통과, 선택 실행 10개 생략, 실패/오류 0. 이는 연구 설정 안전성의 확인이며 AI 의미 품질 통과가 아니다.

다음 판단: Qwen의 품질 우열은 미정이다. 원문 보존 개선의 근거로 사용하지 않으며 운영 모델 교체도 보류한다. 현재 확보된 Gemini 실제 출력의 잔존 오류와 서비스 원문 연결을 우선 개선해야 한다.

공식 참고: https://console.groq.com/docs/reasoning , https://console.groq.com/docs/structured-outputs

## 503 안내 정정
앞선 응답에서 공식 집계 정책을 확인하지 못했다고 했으나, billing FAQ를 다시 열어 확인했다. HTTP4xx/5xx는 입력·출력 토큰 비과금이며 quota에는 포함된다. 개별 RPM/RPD/TPM 계수의 세부 동작 전체를 이 문장만으로 확정하지 않는다. 이 내용은 기존 B549 기록과도 일치한다. https://aistudio.google.com/docs/billing#am-i-charged-for-failed-requests
