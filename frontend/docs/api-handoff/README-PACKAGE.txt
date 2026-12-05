ScrollFact 프론트엔드 API 인수인계 — 2026-12-05

읽는 순서
1. START-HERE.md — 접속, 설정, 호출 순서, 화면 연결, 실패 처리
2. README.md — 현재 API 상세 계약
3. reply-guard.md — Groq 답글 검토 계약
4. current-api.ts / client.ts — 응답 타입과 복사용 호출 코드
5. examples/ — 합성 화면 개발 예시 (실제 모델 정확도 자료가 아님)
6. planned-api.md — 미구현 제안. 현재 서버에서 호출하지 말 것

endpoints.json: 현재 HTTP 경로 15개.
validation.json: 실제 수행한 검증 범위.
tests/: 저장소의 frontend 의존성이 설치된 환경에서 실행하는 검증.

프론트에 SDK가 자동 연결된 것은 아닙니다. 현재 서버는 사용자별 로컬 실행을 전제로 하며 ID 로그인은 보안 인증이 아닙니다.
계정 키·DB·환경 파일·원문 연구 요청은 이 묶음에 포함하지 않습니다.
ZIP 내 문서에 표시된 '저장소 참고' 경로는 코드 저장소에서 확인하는 보충 자료입니다. API 연결의 필수 내용은 이 묶음에 있습니다.

저장소에서 재검증
node --test frontend/docs/api-handoff/tests/client.test.mjs
python3 frontend/docs/api-handoff/tests/verify-contract.py
