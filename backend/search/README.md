# 선택형 AI Research

원문 분석은 기존 `original` API에서 끝낸다. 사용자가 미확인 구절의 **AI Research**를 누를 때만 웹 검색을 실행한다. 별도 웹 자료는 현재 페이지 댓글 게이지의 분모에 포함하지 않는다.

## 실행 환경

- 기존 Spring 서버와 **Node.js 22 이상**.
- macOS: Chrome 또는 Edge. Windows: Edge. Linux: `/usr/bin/chromium` 또는 `/usr/bin/google-chrome`.
- 서버를 저장소 루트나 `backend/ScrollFact`에서 실행하면 모듈을 자동으로 찾는다. 다른 배치에서는 `SCROLLFACT_SEARCH_WORKER`에 `backend/search/worker.mjs`의 절대 경로를 지정한다. Node 경로는 `SCROLLFACT_NODE`.
- 기존 Docker 이미지는 Node·Chromium·검색 모듈을 포함하지 않으므로 새 리서치 기능은 아직 지원하지 않는다. 로컬 서버 실행을 먼저 사용한다. 기존 본문 분석은 그대로 가능하다.
- API 키는 기존 Java 계정/암호화 저장과 공통 호출기를 사용한다. 선택한 Groq 또는 Gemini 제공자로 실행하며 자동 대체 제공자는 없다. Groq에서는 도구 호출 ID와 결과를 OpenAI 호환 프로토콜로 변환한다. Node 검색 프로세스에는 전달하지 않는다. 새 서비스나 키 발급 불필요.

## 연결

`POST /v1/analyses/{analysisId}/research`

```json
{"sourceId":"section-25","quote":"원문의 미확인 구절과 정확히 같은 문자열"}
```

완료된 original 결과의 `sourceBlocks[].checks` 중 `needs_verification`이고 실제 `passages`에 존재하는 구절만 허용한다. 의견 자체를 사실 오류로 판정하지 않는다. 결과 만료(기존 30분 정책) 후에는 기존 API와 같이 404다.

응답은 POST fetch로 읽는 SSE다.

- `progress`: `{message}` — 같은 본문 안 작은 상태 문구.
- `result`: `{analysisId,sourceId,quote,status,explanation,citations,perspectives,readPageCount,verificationScope,completedAt}`.
- `failure`: `{code,detail,errorId}` — 미확인 상태를 유지한다.

`status`는 `supported`, `contradicted`, `uncertain`. `citations[]`는 `{url,title,quote,relation: supports|contradicts|context}`. `perspectives[]`는 `{url,title,quote,reason}`. 원문 분석 객체를 덮어쓰지 않고 별도 결과로 취급한다. 현재 리서치 결과는 열린 패널 세션에 보관하며 영구 저장 API는 없다.

## 검증 경계

검색 후보 URL과 실제 읽은 페이지를 구분한다. 반환 인용은 읽은 페이지 발췌 안에 그대로 있어야 한다. 원문 기사 자체만을 근거로 참/거짓을 확정할 수 없다. 인용의 `sourceType`은 `primary_record`, `firsthand_statement`, `secondary_report`, `opinion`이다. 2차 보도/의견/당사자 발언만으로는 외부 사실의 일치·불일치를 확정하지 않고 `uncertain`으로 내린다. 출처 유형 역시 모델의 판단이므로 1차 자료로 잘못 분류하는 의미 오류를 완전히 배제한 것은 아니다. 검색 실패, 읽은 원문 없음, 인용 불일치, 예산 소진은 성공으로 포장하지 않는다. 읽은 출처와 인용의 문자열 일치는 **주장과 근거 사이의 의미 일치·출처의 신뢰성 전체를 증명하지 않는다**. 그 부분은 모델 판단과 별도 품질 검토의 한계다.

기존 생성 호출기의 재시도·모델별 제한·전체 호출 수를 유지한다. 연구 1회 180초, 동시 실행 2개, 모델/도구 단계 최대12개이며 기존 GeminiCaller 호출 예산이 먼저 끝날 수 있다. 같은 검색의 정체 가드와 최종 원문 확인 가드의 `check`까지 실행한다. 취소/시간 초과에는 작업 프로세스와 자식 브라우저를 종료하고 임시 프로필 디렉터리를 정리한다. 브라우저 DNS 재바인딩의 엄격한 격리는 전달 자료와 같은 한계가 남아 있으므로 외부 공개 다중 사용자 배포용 보안 검증을 완료한 것으로 보지 않는다.

[Gemini 도구 이력](https://ai.google.dev/gemini-api/docs/function-calling)과 [thought signatures](https://ai.google.dev/gemini-api/docs/thought-signatures)에 맞춰 원래 model parts를 보존하고 함수 결과를 연결한다. 도구 선언만 제거하고 모델의 잘못된 호출을 실행하는 경로는 없다.

## 원본과 검사

`gemini-web-handoff/`는 제공 ZIP의 원본이다. SHA256을 모두 확인했으며 원본 소스는 변경하지 않았다. `research.mjs`가 ScrollFact 연결·근거 가드를 담당하고 `worker.mjs`가 Java와 stdio로 통신한다. 설치 프로그램·개인 계정·로그는 이식하지 않았다.

```sh
npm test --prefix backend/search/gemini-web-handoff
node --test backend/search/tests/*.test.mjs
```

실제 공개 검색 확인(생성 API 호출 없음):

```sh
node backend/search/gemini-web-handoff/examples/search.mjs "공개 검색어"
```

모의 검사 성공과 실제 웹 가용성·모델 답변 품질은 구분한다.

## 요청 크기 관리 (2026-12-07)

개별 검색 결과뿐 아니라 누적 모델 요청을 UTF-8 직렬화 기준18KB 안으로 조절한다. 동일 URL·구간의 중복 발췌를 제거하고 정확한 원문 발췌와 다음 읽기 위치를 보존한다. 출력 예산은2048토큰이다. 제공자가413을 반환하면12KB 이내의 실제로 더 작은 요청으로 한 번만 재시도한다. 읽지 않았거나 전송에서 생략된 부분은 최종 인용 근거로 인정하지 않는다. 이 크기는 계정별 토큰 한도를 보장하지 않으며, 축소할 수 없는 요청은 명시적으로 실패한다. 기존503재시도는 유지한다.

실호출1건에서 최대 요청16,863바이트로413은 재현되지 않았다. 429후 재시도는 성공했으나 최종 인용이 정확 발췌와 일치하지 않아 전체 리서치는실패했다. 호출 수와 재시도 횟수를 구분하며 이 결과를 리서치 성공률 개선으로 해석하지 않는다.
