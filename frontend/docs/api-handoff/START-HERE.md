# 프론트 개발자 시작 안내 — 현재 구현 계약

기준: 2026-12-05 작업 트리. **이 문서를 먼저 읽고 [상세 계약](README.md), [타입](current-api.ts), [호출 클라이언트](client.ts)를 사용한다.** 프론트 화면은 이 문서 작업에서 변경하지 않았다. 클라이언트는 복사 가능한 참고 구현이며 기존 앱에 자동 연결된 SDK가 아니다.

## 지금 연결할 기능

현재 확장 주 화면은 `original/1.0` 응답을 사용한다(B675 연결). 본문 해설·구절 상태·이미지 설명·댓글 의견을 한 작업에서 받는다. 본문은 Groq 또는 Gemini, 답글 교정 ReplyGuard는 Groq 연결이다. 본문을 OpenAI로 연결한 경우 `reader`만 사용 가능하며 `original`을 자동으로 reader로 바꾸지 않는다.

현재 제공 형태는 **사용자별 컴퓨터의 로컬 서버**를 전제로 한다. ID 로그인은 인증이 아니다. 활성 프로필은 서버 전체에서 공유되고 분석 결과에 소유권 인증이 없다. 공유 서버를 공개 배포할 수 있는 계약으로 해석하면 안 된다. 향후 제한적 서비스의 배포 범위와 인증은 별도 확정한다.

### 개발 순서

1. `GET /v1/reader/profile`, `GET /v1/reader/status`로 현재 연결을 읽는다. 새 ID를 무조건 로그인시키면 다른 창의 활성 프로필이 바뀐다.
2. 필요한 경우 사용자가 ID 로그인 → 키 입력 → 모델 목록 조회 → 모델 선택 → 설정 저장을 한다. 설정 저장은 외부 모델 연결 검사까지 수행하므로 입력 중 자동 호출하지 않는다.
3. 현재 DOM의 **안전하게 수집된 스냅샷**을 gzip으로 전송한다. 기존 `frontend/src/content/snapshot.ts`와 `controller.ts`의 수집·앵커 경로를 재사용한다. `document.documentElement.outerHTML`을 무조건 보내는 구현은 이 예제의 범위가 아니다.
4. `POST /v1/analyses`, `metadata.mode="original"`. 접수 받은 analysisId를 보관한다. 응답 헤더 `X-ScrollFact-Events: 1`이면 [SSE](streaming.md)로 해설 선표시와 상태를 받고, 미지원·연결 중단 시 같은 작업을 2초 간격으로 순차 조회한다.
5. completed에서만 `/result`를 읽고 kind/schemaVersion을 확인한다. failed는 작업 실패이며 HTTP200이라고 성공 화면을 표시하지 않는다.
6. 원문·댓글·이미지를 ID로 조인해 표시한다. 사용자가 답글을 검토할 때 별도 ReplyGuard를 요청한다.

## 설치와 접속

- 개발 서버: 저장소 루트에서 macOS `./gradlew :backend:bootRun`, Windows `.\gradlew.bat :backend:bootRun`. Java 설치가 필요하다. Java 없이 테스트하려면 Docker Desktop 실행 후 macOS `./start-test.sh`, Windows `start-test.cmd`를 사용한다.
- ReplyGuard까지 쓰는 직접 실행은 `python3 scripts/run-backend-with-groq.py`(Windows는 `python`)로 기존 `.env.groq`를 읽는다. 기본 Gradle 실행만으로 이 파일이 자동 적용되지는 않는다. Docker 시작 스크립트는 파일이 있으면 Groq 구성을 함께 읽는다. 자세한 설명은 [ReplyGuard 계약](reply-guard.md)과 저장소 `docs/development/docker-testing.md`를 따른다.
- 기본 백엔드 `http://127.0.0.1:8080`. 프론트 개발 origin은 `http://localhost:5173` 또는 `http://127.0.0.1:5173`. 별도 포트/origin이면 서버 CORS 설정이 필요하다.
- 확장은 권한을 가진 background/service worker를 통한 기존 API 전송 경로를 유지한다. 임의 웹페이지에서 localhost로 바로 fetch하는 방식은 CORS·브라우저 로컬 네트워크 정책의 영향을 받는다.
- `127.0.0.1`은 **현재 실행한 컴퓨터**다. Windows VM에서 사용하면 VM 내부 서버를 가리킨다. macOS 서버의 원격 주소를 넣으면 로컬 전용 설정 API가403을 반환할 수 있다.
- 로그는 기본 `backend/ScrollFact/logs/scrollfact.log`, DB는 실행 디렉터리의 `scrollfact.db`. 계정 키는 서버 측 암호화 보관하며 프론트 localStorage에 키를 저장하지 않는다.

## 바로 쓸 수 있는 호출 예제

```ts
import { createScrollFactClient, prepareUpload, AnalysisFailed, HttpProblem } from './client.js'

const api = createScrollFactClient('http://127.0.0.1:8080')
const connection = await api.status()
if (!connection.configured || !['Google Gemini', 'Groq'].includes(connection.provider)) {
  // Gemini 연결 설정 화면으로 안내. 여기서 분석 POST를 반복하지 않는다.
}

// 아래 값은 기존 안전한 DOM 캡처 코드에서 받는다. UUID와 HTML을 함께 보관한다.
const upload = await prepareUpload({
  snapshotId: crypto.randomUUID(),
  url: capturedUrl, title: capturedTitle, html: capturedHtml,
}, 'original')

// AbortSignal은 네트워크/폴링 중지용이며 서버 작업을 삭제하지 않는다.
const signal = AbortSignal.timeout(660_000)
const job = await api.create(upload, signal)
try {
  const result = await api.waitForResult(job.analysisId, {
    signal,
    onProgress: state => renderProgress(state),
  })
  if (!('kind' in result) || result.kind !== 'original' || result.schemaVersion !== '1.0') {
    throw new Error('지원하지 않는 결과 형식입니다.')
  }
  // TypeScript 타입은 응답 전체를 런타임 검증하지 않는다. 프로젝트의 결과 검증기를 연결한다.
  renderOriginal(result)
} catch (error) {
  if (error instanceof AnalysisFailed) showFailure(error.job.analysisId, error.message)
  else if (error instanceof HttpProblem) showRequestFailure(error.status, error.problem.code, error.message)
  else showConnectionFailure(error) // 연결 중단/사용자 취소를 AI 분석 실패와 구별
}
// 명시적인 취소 버튼:
// await api.delete(job.analysisId)
```

`capturedUrl/capturedTitle/capturedHtml/render*`는 프론트가 구현하는 함수·값이다. 참고 클라이언트는 네트워크 실패 시 POST를 자동 재시도하지 않는다. POST 응답만 유실된 경우 **기존 upload와 UUID 그대로** 다시 접수하면 기존 작업을 찾을 수 있다. 새 캡처·mode 변경·사용자가 명시한 새 분석에는 새 UUID가 필요하다. 실패 작업에 같은 UUID를 재전송해도 새 분석이 시작되지 않는다.

폴링 도중 연결이 끊기면 analysisId를 보존하고 상태 조회부터 재개한다. 화면을 닫았다고 작업이 취소된 것은 아니다. 폴링 시간 제한은 요청 사이에 검사하므로 위와 같이 signal도 함께 사용한다. 취소/페이지 전환 후 도착한 이전 응답은 프론트의 캡처 ID로 무시한다.

### 계정·모델 설정 순서

```ts
const profile = await api.login(userEnteredId)
const models = await api.models({ profileId: profile.id, provider: 'gemini', apiKey: enteredKey })
// models[].id를 value, models[].name을 표시명으로 사용한다. 임의 모델명을 하드코딩하지 않는다.
await api.configure({ profileId: profile.id, provider: 'gemini', apiKey: enteredKey, model: selectedModelId })
// 저장 성공 후 입력 키를 화면 상태에서 비운다. 다음부터 동일 제공자는 apiKey 생략 가능.
const saved = await api.profile()
```

provider 입력은 `groq/gemini/openai`, 상태 출력의 provider는 `Groq/Google Gemini/OpenAI`다. `profile.hasKey`와 `status.configured`는 실제 생성 요청의 성공 보장이 아니다. `profile.error`가 있으면 저장 키 복원 실패를 먼저 안내한다. `preferences.mode`에는 아직 original을 저장할 수 없다. 업로드 mode만 original로 지정하고, follow 저장은 기존 reader/diagnostic 값과 함께 한다.

## 결과 → 화면 연결표

| 화면 | 현재 필드 | 주의 |
|---|---|---|
| 주 해설 카드 | `readingUnits[].title/paragraphs[].text` | 여러 원문을 합친 의미 단위. 원문 개수와 카드 수가 다름 |
| 현재 문단/스크롤 | `readingUnits[].sourceIds → passages[].selector` | 문단 단위 이동. 단위 ID를 selector로 사용하지 않음 |
| 접힌 원문 읽기 | `passages[].text` | 원문 그대로. 기본 접힘 |
| 구절 상태 | `sourceBlocks[].checks` | quote는 원문 인용. 고정 reason은 상세 해설이 아님 |
| 이미지 설명 | `images[].id → sourceBlocks[].id` | included=false이면 바이트 미전달. failure 설명 보존 |
| 관점 게이지 | `perspectives[].entries[].blockId` | 고유 댓글 수 기준. 사람 수/전체 여론/확률 아님 |
| 댓글 설명 | `commentInterpretations` | target/position/reason/qualification. 이유가 빈 값이면 채우지 않음 |
| 외부 검증 버튼 | 미구현 | 주소 목록 `linkedSourceUrls`를 검증된 근거로 표시하지 않음 |

original의 본문·댓글 `sourceBlocks[].summary`는 원문 복사다. 이를 주 해설로 표시하면 사용자가 원문과 같은 말만 본다. 주 해설은 반드시 readingUnits를 사용한다. `checks.quote`를 해설 문자열에서 찾아 칠하지 않는다. 해설 자체에 정확한 상태 하이라이트를 연결하는 span API는 아직 없다.

의견 영역은 `no_comments`이면 작게 접는다. `commentAreaDetected=true`인데 comments가 비어 있으면 “현재 불러온 댓글을 읽지 못함”이지 사이트 댓글0개 인증이 아니다. `analyzed`이면 entries의 중복·누락을 검증하고 출처 댓글로 이동할 수 있게 한다. 단일 그룹이어도 임의 반대 관점을 만들지 않는다.

## 실패를 다루는 원칙

- `requesting/retry_wait/rate_wait`가 보이면 **동일 작업의 서버 처리를 기다린다.** 새 분석 POST를 보내거나 모델을 몰래 바꾸지 않는다.
- `JobView.error`는 기존 안내 문자열이며 새 `failure?`에는 `code`, `httpStatus`, `providerHttpStatus`, `action`이 담긴다. `review_settings`는 키·모델 설정 확인, `retry_later`는 잠시 후 사용자 재시도, `retry_manually`는 사용자 재분석, `review_input`은 페이지/입력 범위 확인, `contact_support`는 오류 문의를 제안한다. 자동 재호출하지 않는다. 실패 작업 재분석은 새 snapshotId로 요청한다. 이전 서버·기존 저장 작업에는 failure가 없을 수 있으므로 analysisId와 error를 보존해 안내한다. 폴링 HTTP 200과 failure.httpStatus를 혼동하지 않는다.
- 업로드 HTTP429의 Retry-After를 읽는다. 재접수 UI는 같은 캡처의 UUID를 유지한다. 결과 GET의409는 아직 결과가 없다는 뜻이고404는 삭제/만료일 수 있다.
- 서버의 10분 작업 제한과 30분 결과 보관은 완료 시간 약속이 아니다. 자동 진행률을 만들어95%에서 멈추게 하지 않는다.
- HTTP200/구조 검증은 의미 정확성 보장이 아니다. 일부 단계만 성공한 original은 전체 failed이며 현재 부분 결과를 읽는 API가 없다.

## 개발 완료 확인표

- [ ] 사용자 계정/키를 로그·분석 이벤트·URL에 남기지 않음.
- [ ] 저장 키 재사용, 잘못된 모델, 프로필 변경409를 처리함.
- [ ] UTF-8 바이트/gzip/같은 UUID 재접수/새 UUID 재분석을 구별함.
- [ ] queued/running/completed/failed, HTTP 오류, 삭제·만료, 네트워크 단절을 구별함.
- [ ] original의 읽기 단위와 원문 조각을 혼동하지 않음.
- [ ] 댓글 없음/영역만 있음/한 관점/여러 관점/중복 quote를 확인함.
- [ ] 이미지 실패와 미검증 상태를 사실 판정으로 표시하지 않음.
- [ ] raw HTML을 실행하지 않고 Markdown을 제한 렌더링함.
- [ ] 페이지 변경/취소/늦은 응답이 다른 글·초안에 덮어씌워지지 않음.
- [ ] [ReplyGuard 계약](reply-guard.md)의 선택 적용·실패 시 작성 유지 동작을 확인함.

현재 없는 기능은 [planned-api.md](planned-api.md)의 제안일 뿐이다. 그 문서의 `/v2/*`는 호출하지 않는다.


## 현재 확장 연결 범위 (2026-12-05, B675)

- 일반 분석 설정값은 호환성을 위해 reader로 저장하지만 HTTP 업로드는 original이다. 전송 점검은 diagnostic이다.
- readingUnits는 문맥별 해설, sourceBlocks는 원문별 상태/이미지 설명이다. 해설 sourceIds 버튼과 문단 이동은 실제 원문 ID를 사용한다.
- ReplyGuard는 동일 분석의 원문/댓글/관점과 해당 sourceIds의 해설을 전달한다. Groq 설정은 별도다.
- 2초 순차 폴링과 operation 표시, failure.action에 따른 안내를 적용했다. 새 생성 작업을 자동 반복하지 않는다.
- 저장 실응답을 사용한 브라우저 연결 검증을 완료했다. 설치된 확장의 모든 사이트·Windows 환경에서 성공을 보장하는 검증은 아니다.
- 제한적 지원은 신뢰된 개인 로컬 서버, 렌더링된 본문/댓글, Groq/Gemini 원문 분석과 Groq 답글 제안이다. 공용 다중 사용자 인증·외부 사실검증 API는 제공하지 않는다.

2026-12-05 B678: 실제 Whale 설치 확장에서 original 분석→해설·댓글·이미지 표시 및 댓글창 ReplyGuard→Groq→수동 적용→되돌리기를 확인했다. macOS 네이버 기사 1건 검증이며 Windows/모든 사이트 지원 보장이 아니다. 제안의 출처 귀속·단정적 말투는 추가 개선 대상이다.

2026-12-05 B680: 운영 확장은 상태/결과 GET의 일시적 네트워크 오류 및 HTTP502/503/504를 최대3회 시도합니다. 생성 POST는 반복하지 않고, 사용자 중단 때만 미완료 작업을 삭제합니다. 재시도 소진 후 같은 작업을 화면에서 재개하는 기능은 아직 없으므로 새 분석을 시작하면 중복 작업이 생길 수 있습니다.

2026-12-05 B681: 현재 열린 확장 패널은 조회 재시도 소진 시 “기존 분석 이어보기”로 같은 작업을 GET 조회합니다. 원문 캡처·생성 POST를 반복하지 않습니다. 서버/프로필/모드/탭 변경은 재개를 거부하며 원문 변경 시 대기 정보를 지웁니다. 이 정보는 메모리 전용이므로 패널 재로드·종료 후 복원하지 않습니다. 접수 POST 응답 유실로 작업 ID를 받지 못한 경우는 아직 별도 복구가 필요합니다.


## 2026-12-07: Groq와 짧은 전체 요약

- `original.overview?: string`: 별도로 생성한 전체 맥락, 최대 350 유니코드 문자. 기존 저장 응답에는 없을 수 있다. `readingUnits` 전체를 이 필드 대신 위쪽에 나열하지 않는다.
- SSE `preview.overview`는 `readingUnits: []`인 상태에서 먼저 도착할 수 있다. 원문 `passages/document/snapshotId`는 계속 고정한다. 문맥 검토도 해설보다 먼저 도착할 수 있다. 본문 해설이 비어 있는 중간 상태와, 최종 해설이 원문을 누락한 상태를 구별한다.
- `stages[].stage`에 `overview`, `context` 추가. 실제 제공자 토큰으로 집계하고, `contextGuard.coverage`의 미검토 범위를 별도로 표시한다.
- 요약·원문 구절 분류·문맥 대조·의견 분석이 한 해설 완료 뒤에 시작되는 구조를 제거했다. 서버 작업 큐와 제공자 한도는 별도로 적용되므로 항상 HTTP 호출이 동시에 실행된다는 보장은 아니다.
- Groq는 JSON Object Mode + 실제 SSE 텍스트를 사용한다. strict JSON Schema 스트리밍 지원이라고 주장하지 않는다. 스키마·인용·원문 범위 검사는 서버가 수행한다.
- 모델 자동 전환 없음. Groq 오류에서 Gemini 키로 넘어가지 않는다. 연구용 오답 예시집 원본은 보존하고 Groq 요청에는 단계별 관련 사례 3개와 공통 원칙을 넣어 실제 전송 직전에 누락을 검사한다.
- Groq 무료 등급의 TPM/TPD 제약은 남는다. 긴 입력의 분할이나 서비스 전체 성공률이 검증된 것으로 취급하지 않는다.
