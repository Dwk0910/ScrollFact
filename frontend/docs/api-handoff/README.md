> 2026-12-07 추가: [버튼으로 실행하는 AI Research API](../../../backend/search/README.md). 원문 분석과 외부 검증은 별도 요청이며 외부 관점은 댓글 게이지에 합산하지 않습니다.

# ScrollFact 프론트엔드 API 인수인계

### 2026-12-09 전체 입장 분포 추가

`original.perspectives[]`는 기존 `label`, `entries`에 선택 필드 `stance`, `target`을 추가합니다. 두 필드는 함께 존재합니다. `target`은 본문에서 정한 공통 쟁점(예: 학습실 운영 확대)이며, `stance`는 이 쟁점에 대한 `support`(지지), `oppose`(명시적 반대), `skeptical`(회의·우려), `other`(관련된 그 밖의 의견), `off_topic`(무관)입니다. 감정의 긍정·부정이나 기사 작성자에 대한 찬반이 아닙니다. 사실 검증 5단계 색상과 별개입니다.

UI는 같은 `target`의 앞 네 입장에 배정된 고유 댓글 수를 분모로 비율을 계산합니다. 무관 댓글은 회색 하단 영역, 누락 댓글은 별도 미분류 영역에 두고 모두 분모에서 제외한 개수를 밝힙니다. 상세 관점·원문·해석은 유지하며 범례를 누르면 해당 입장으로 필터링합니다. 이전 결과나 통합 실패 결과에는 필드가 없을 수 있으며, 이때 키워드로 찬반을 추정하지 않고 전체 입장 미분류로 표시합니다. 서로 다른 쟁점의 비율도 합치지 않습니다.


작성 기준: 2026-12-05 **현재 작업 트리**. 로컬 서버에는 B679 검증 빌드가 실행 중이며, 원격 저장소·다른 컴퓨터에는 별도 빌드/업데이트가 필요하다. 이 문서는 새 프론트 개발의 시작점이며, 과거 점수형 분석 설명보다 우선한다.

문서 묶음:

- [현재 사용 범위와 검증 근거](READINESS.md): 실제로 확인한 흐름, 알려진 한계와 실행 안내.

- **먼저 [개발 시작 안내](START-HERE.md)**: 연결 순서, 실제 호출 코드, 화면 매핑, 오류 처리.
- [참고 HTTP 클라이언트](client.ts): 업로드·폴링·설정·ReplyGuard 호출. 앱 자동 연결이 아닌 복사용 코드.
- [ReplyGuard 상세 계약](reply-guard.md): Groq 설정, 초안 검토 요청·응답·제한.
- [전체 엔드포인트 목록](endpoints.json): 현재 구현된16개 method/path.

- [현재 API 타입](current-api.ts): 구현된 HTTP 응답의 필드와 타입. 앱에 자동 연결된 클라이언트 코드는 아니다.
- [앞으로의 API 설계안](planned-api.md): 미구현 기능의 요청·결과·상태 계약 제안. 실제로 호출하면 안 된다.
- [JSON 예시](examples/): 개발·목업용 합성 데이터. 모델의 실제 정확도나 실호출 결과가 아니다.
- 기존 세부 자료: [원문/외부 검증 분리](../../../docs/development/original-content-analysis.md), [의미 단위 해설](../../../docs/development/semantic-reading-contract.md), [댓글 분석](../../../docs/development/comment-perspective-contract.md), [Context Guard](../../../docs/development/context-guard-research.md).

## 1. 제품 구조와 구현 범위

사용자 작업은 두 단계다. **1단계는 원문 내용 정리·관점 파악**, **2단계는 사용자가 추가 실행하는 외부 근거 판단**이다. 내부 AI 호출이 여러 번이라는 뜻의 단계와 혼동하지 않는다.

| 기능 | 현재 상태 | 프론트가 받을 수 있는 정보 |
|---|---|---|
| 의미 단위 본문 해설 + 구절/이미지 + 댓글 관점 | `mode=original` 구현, 기존 확장 연결 완료 | `readingUnits`, `sourceBlocks`, `perspectives`, `commentInterpretations` |
| 본문·댓글·이미지 기존 통합 분석 | `mode=reader` 구현 | `blocks`, `perspectives`, `checks`, 원문·이미지 |
| 여러 짧은 본문을 의미 단위로 묶는 해설 | `mode=narrative` 구현, 기존 화면 미연결 | `readingUnits`, 해설별 `sourceIds`, 본문 맥락 메타데이터 |
| 댓글 읽기 후 관점 묶기 | `mode=perspectives` 구현, 기존 화면 미연결 | 관점 그룹 + 댓글별 대상·입장·이유·조건 |
| 한 댓글의 여러 쟁점·입장 표현 | 연구 구현만 있음 | 운영 API에는 없음 |
| Context Guard: 다른 대목의 조건·예외 연결 | original 응답의 contextGuard | 원문 인용 대조·맥락 창 연결, 외부 검증 아님 |
| 사용자 추가 실행 외부 사실 검증 | 방향 확정, 새 API 미구현 | 현재 1단계는 `not_requested` |
| Groq 모델 연결 | ReplyGuard 운영 경로 + 별도 연구 경로 | 일반 분석 설정에서는 선택 불가; ReplyGuard는 서버 환경 키 사용 |
| ReplyGuard 답글 검토 | 동기 POST 구현 | 제안 여부·오해 유형·원문/초안 인용·수정 답글 |
| 모델별 상세 사용량·성능 집계 | 연구 CSV/JSON 자동 기록 | 공개 대시보드 API 없음 |
| 점수·전체 신뢰도 등급 | 과거 호환 API만 존재 | 새 화면에 사용하지 않음 |

**새 화면에서 본문 해설·구절/이미지·댓글 관점을 함께 받으려면 `mode=original`을 사용한다.** [통합 원문 분석](#2026-12-05-통합-원문-분석-original)에 연결할 필드를 정리했다. Context Guard는 contextGuard 필드로 포함되며 외부 검증은 포함되지 않는다. 단독 `narrative` 응답에 구절 판단·관점·이미지 설명이 있다고 가정하지 않는다. 구조 검증은 의미 정확도 인증이 아니다.

## 2. 접속과 공통 규칙

- 기본 주소: `http://127.0.0.1:8080`. 프론트의 서버 주소 설정을 사용하며 고정 배포 주소는 없다.
- 로컬 ID는 프로필 구분이다. 비밀번호·세션·JWT를 가진 사용자 인증이 아니다. 현재 선택 프로필/모델은 **서버 전체 공유 상태**다. 공개 다중 사용자 배포용 인증으로 사용하지 않는다.
- 분석 요청에 `profileId`나 `Authorization` 헤더는 없다. 접수 시 활성 제공자·모델을 고정한다. 이후 설정 변경은 이미 실행 중인 작업에 적용되지 않는다.
- 설정 변경·프로필 조회·모델 목록·Gemini 한도는 서버에 연결한 주소가 loopback인 경우만 허용한다. Windows VM에서 macOS 서버를 원격 주소로 접근하면 설정은 403일 수 있다. 같은 컴퓨터에서 로컬 서버를 실행하는 배포를 우선한다.
- 기본 CORS: `http://127.0.0.1:5173`, `http://localhost:5173`, `chrome-extension://*`. 서버 환경 설정으로 변경 가능. 허용 헤더는 `Content-Type`, `Idempotency-Key`; 노출 헤더는 `Location`, `Retry-After`.
- JSON의 null 필드는 기본적으로 **생략**된다. 선택 필드의 생략과 빈 배열, 0, `not_requested`는 서로 다르다. 클라이언트는 이전 서버의 null도 방어적으로 처리한다.
- 버전은 URL의 `v1`뿐 아니라 결과의 **`kind` + `schemaVersion` 쌍**으로 판별한다. `narrative/1.0`과 과거 점수 결과 `1.0`은 다른 계약이다.

## 3. 분석 요청·상태·취소

| 메서드 | 경로 | 성공 응답 |
|---|---|---|
| POST | `/v1/analyses` | 202 `JobView`; `Location`, `Retry-After: 2` |
| GET | `/v1/analyses/{analysisId}` | 200 `JobView` |
| GET | `/v1/analyses/{analysisId}/result` | 200 모드별 결과; 미완료/실패이면409 |
| DELETE | `/v1/analyses/{analysisId}` | 204; 실행 중이면 취소하고 저장 결과도 삭제 |

요청은 `multipart/form-data`다. FormData의 Content-Type은 브라우저에 맡긴다.

- `metadata`: `metadata.json`, MIME `application/json`.
- `document`: `document.html.gz`, gzip 바이너리. base64가 아니다.
- 헤더 `Idempotency-Key`: metadata.snapshotId와 **완전히 같은 UUID**.

```json
{
  "snapshotId": "11111111-1111-4111-8111-111111111111",
  "url": "https://example.org/article",
  "title": "페이지 제목",
  "htmlBytes": 12345,
  "encoding": "gzip",
  "mode": "original"
}
```

`htmlBytes`는 실제 전송 스냅샷을 UTF-8로 인코딩한 **압축 전 바이트 수**다. 문자열 length가 아니다. metadata에 `mode`를 반드시 명시한다. 생략하면 과거 `analysis`로 처리된다.

확장은 기존 DOM 스냅샷 수집 경로를 재사용한다. 사용자 입력값·스크립트 내용·ScrollFact UI 등은 기존 수집기의 안전 처리에 따르고, 본문을 프론트에서 임의 요약·잘라내지 않는다. `<!--scrollfact-dom-v1-->` 스냅샷의 원래 DOM 경로를 유지한다. iframe 내부·Shadow DOM·canvas·CSS 배경 이미지의 완전 수집은 현재 지원하지 않는다.

### 멱등성과 단독 모드의 병행 사용

동일 snapshotId + 동일 HTML/URL/title/mode이면 기존 작업을 반환한다. 다른 입력이면409 `idempotency_conflict`다. 같은 ID에 다른 mode를 넣어 재사용하면 안 된다. 실패한 작업에 같은 키로 POST해도 새 생성이 아니라 기존 실패 작업을 받는다. 사용자 재분석은 새 UUID로 접수한다.

**통합 화면은 `original` 한 작업으로 연결한다.** 본문과 의견을 받기 위해 별도의 `narrative`·`perspectives` 작업을 추가 생성할 필요가 없다.

단독 모드를 의도적으로 병행할 때의 제약: 같은 캡처를 `narrative`와 `perspectives`로 분석하려면 동일 HTML 바이트를 보존하되 두 요청에 각각 새 snapshotId를 부여해야 한다. 문단 ID가 비슷하다는 이유로 결과를 합치지 않는다. URL·원문 내용·원문 ID/selector를 대조하고, 프론트의 별도 캡처 식별자로 두 작업을 묶어야 한다. 공유 snapshot 리소스는 [예정안](planned-api.md)의 미구현 항목이다.

### 상태와 수명

`status`: `queued | running | completed | failed`. 삭제·만료는 별도 상태가 아니라404다. DELETE는 이미 없는 ID에도204다.

`phase`: `queued | extracting | checking_sources | summarizing`; 완료/실패 시 생략된다. 원문 분석 네 모드(`reader`, `narrative`, `perspectives`, `original`)는 외부 자료를 다운로드하지 않으므로 `checking_sources`를 필수 순서로 가정하지 않는다. `completed`에서만 결과 GET을 실행한다.

```json
{
  "analysisId": "job-example",
  "snapshotId": "11111111-1111-4111-8111-111111111111",
  "status": "running",
  "phase": "summarizing",
  "progress": {
    "stage": "retry_wait", "paragraphs": 12, "comments": 5,
    "commentAreaDetected": true, "images": 2, "imagesCompleted": 2,
    "imagesFailed": 0, "attempt": 1, "maxAttempts": 4,
    "retryAt": 1800000000000
  }
}
```

- 폴링은 이전 응답이 끝난 뒤 약2초 간격. 요청을 겹쳐 보내지 않는다. SSE `/events`를 지원하며 끊기거나 지원하지 않으면 같은 작업을 폴링한다. [실시간 전송 계약](streaming.md)을 따른다. 생성 중 해설은 검증 전 `draft`, 연결 검사를 마친 해설은 `preview`로 구분한다.
- `progress.stage`: `extracting`, `sources`, `images`, `reading_body`, `reading_sources`, `reading_opinions`, `rate_wait`, `requesting`, `retry_wait`, `validating`, `repairing`. 새 stage는 일반 진행 문구로 처리한다.
- `paragraphs/comments/images`: 추출 개수이며 해설 의미 단위 수나 처리 완료 비율이 아니다.
- `imagesCompleted`는 실패 포함 처리 완료 수, `imagesFailed`는 그중 실패 수다.
- `attempt/maxAttempts`는 현재 단계가 보고한 값이다. `repairing`은 생성 복구 회차, `requesting`은 호출 예산 기준일 수 있다. 이를 작업 전체 진행률로 계산하지 않는다. `0`은 해당 단계에서 횟수를 보고하지 않았다는 뜻일 수 있다.
- `progress.operation` (추가 선택 필드): `original`의 `reading_body`(본문 해설), `reading_sources`(원문 구절·이미지 분석), `reading_opinions`(댓글 해석·관점 묶기), `reading_details`(구절·이미지와 댓글 관점을 독립적으로 처리). 내부 `requesting`/`validating`/`retry_wait`/`rate_wait` 중에도 유지된다. `reading_sources`는 외부 사실 검증이 아니다. 이전 서버에서는 없으므로 `stage`/`phase`로 대체한다. `attempt`는 해당 호출 예산에서의 요청 순번이므로 2 이상이라고 실패 재시도로 표시하지 않는다.
- `retryAt`: 기다림 종료 예정 Unix 밀리초. 0이면 예정 시각 없음. `rate_wait`은 서버 호출 한도 대기, `retry_wait`은 실패 후 재시도 대기다.
- `sources?: {completed,total,failed}`는 **외부 링크 처리** 수다. 원문 분석에는 생략되므로 0/0을 만들지 않는다. `total:null`도 미확정이다.
- 클라이언트의 캡처·압축·업로드는 별도 로컬 상태로 표시한다. 가짜 퍼센트·완료 예상 시간은 만들지 않는다.
- 전체 작업은 서버에서10분 초과 시 중단될 수 있고 완료/실패 결과는30분 후 삭제 대상이다(30초 주기 정리). 영구 히스토리 API가 아니다.
- `failure?`: 실패 작업의 구조화 진단 `{code,httpStatus,providerHttpStatus,action}`. `httpStatus`는 실패 원인의 서버 상태이며 폴링 응답은 HTTP 200이다. 제공자 HTTP 오류는 `providerHttpStatus`로 구분하며, 제공자 HTTP 상태가 없는 로컬 오류에는 이 필드가 생략된다. 원본 오류 본문·키는 포함하지 않는다. 복구 action 의미는 [개발 시작 안내](START-HERE.md)를 따른다. 이전 작업/이전 서버에서는 생략될 수 있다. `error`는 계속 제공한다. 진단은 DB에 저장되어 재시작 후에도 유지된다.
- 상세 progress는 메모리 상태다. 서버 재시작 시 미완료 작업은 실패 처리되고, 이전 상세 진행 정보는 복원되지 않는다.
- 접기/탭 전환과 작업 취소를 구분한다. fetch Abort만으로 서버 작업이 취소되지는 않는다. 명시적인 취소는 DELETE가 필요하다.

## 4. 모드별 결과

필드 전체는 [current-api.ts](current-api.ts)를 기준으로 읽는다. 아래 JSON 파일은 해당 타입의 완전한 예시다.

### 4.1 `reader` — 보존된 기존 분석 경로

`kind=reader`, `schemaVersion=2.0`. OpenAI/Gemini 지원. [예시](examples/reader.json).

| 필드 | 의미·UI 연결 |
|---|---|
| `passages[]` | 본문 원문 `{id,selector,text}`. 원문 이동의 기준 |
| `comments[]`, `commentAreaDetected` | 실제 DOM에 불러온 댓글과 댓글 영역 탐지 여부 |
| `images[]` | `{id,selector,url,caption,included,failure?}`. included는 이미지 바이트를 AI 입력에 포함했는지 뜻함 |
| `blocks[]` | 본문·댓글·이미지별 `{id,kind,title,summary,checks}`; id로 원문 배열들과 조인 |
| `blocks[].summary` | 이름은 summary이나 충분한 맥락 해설 문자열. Markdown 가능 |
| `checks[]` | `{quote,status,reason,evidence:[{url,quote}]}`. quote는 해설이 아니라 원문 구절 |
| `perspectives[]` | `{label,entries:[{blockId,quote,reason}]}`. 그룹ID·비율·사람수 필드는 없음 |
| `excludedBlocks` | 현행 응답은0. 분류 때문에 원문을 숨기지 않음 |
| `verificationStatus` | 현재 `not_requested` |
| `linkedSourceUrls[]` | 원문에 있었던 외부 링크 주소. 검증한 근거 목록이 아님 |
| `model,inputTokens,outputTokens` | 사용 모델과 완료 경로가 보고한 토큰; 자세한 의미는 아래 |

block.kind는 실제 반환 경로에서 `body | opinion`. 구형 모델의 `auxiliary`는 서버가 `body`와 원문 그대로의 summary, 빈 checks로 보존한다. 이때 제목은 `원문 보존 · AI 해설 없음`이다. AI 해설이 생성됐다고 표시하면 안 된다.

이미지는 `passages`에 들어 있지 않으며 `images[].id`로 해당 block을 찾는다. `included=false`라면 캡션만 전달한 상태다. 그림 내용을 읽었다고 표시하지 않는다. 이미지 해설이 외부 사실 검증 근거는 아니다.

### 4.2 `narrative` — 새 본문 의미 단위 해설

`kind=narrative`, `schemaVersion=1.0`. 현재 Gemini만 지원. [예시](examples/narrative.json).

- `passages`: 원래 본문 조각. text와 selector를 변경하지 않는다.
- `readingUnits[]`: `{id,sourceIds,title,paragraphs:[{sourceIds,text}]}`.
- 여러 짧은 원문을 하나의 의미 단위로 합칠 수 있다. 단위의 sourceIds는 원문 순서의 연속 범위다. 모든 본문이 어느 단위에 속해야 한다.
- 각 해설 문단은 해당 단위 안의 원문만 참조한다. 같은 원문이 여러 해설 문단에 사용될 수 있다. 해설 문단 수와 원문 문단 수를 같게 만들지 않는다.
- `scope={analyzedContent:"body_text",commentsNotAnalyzed,imagesNotAnalyzed,verificationStatus:"not_requested"}`.
- `context`, `linkedSourceUrls` 제공. **댓글 해석·관점 게이지·이미지 해설·5분류 checks는 제공하지 않는다.** 이를 빈 결과로 해석해 “의견 없음/문제 없음”으로 표시하지 않는다.
- 묶음 ID를 CSS selector나 원문 ID로 쓰지 않는다. 스크롤 연동은 unit.sourceIds→passages.selector를 통해 연결한다. 문장 단위 스크롤 스냅은 만들지 않는다.
- 현재 단위는 연속 원문을 묶는 방식이다. 하나의 긴 passage를 여러 unit으로 쪼개는 기능, 비연속 unit은 없다. 비연속 맥락은 contextGuard.cards의 별도 원문 관계다.

### 4.3 `perspectives` — 댓글 전용 읽기·분류

`kind=perspectives`, `schemaVersion=1.0`. 현재 Gemini만 지원. [예시](examples/perspectives.json), [댓글 없음](examples/perspectives-empty.json).

- 본문은 문맥으로 전달되며 관점 배정 대상은 **실제 comments**다. 본문 인용을 댓글로 대신 쓰지 않는다.
- `passages`, `comments`, `commentAreaDetected`, `context`와 `perspectives`를 반환한다.
- `commentInterpretations[]`: `{blockId,target,position,reason,qualification}`. 댓글이 말하는 대상·입장·이유·조건을 구분한다. reason/qualification이 빈 문자열이면 해당 해석을 제시하지 못한 것이며 임의로 채우지 않는다.
- `analysisStatus`: `analyzed | no_comments`. 댓글이 없으면 AI 호출 없이 `perspectives:[]`, `commentInterpretations:[]`, `model:""`, 토큰0을 반환한다. 단, 접수 시 Gemini 설정 검사 자체는 통과해야 한다.
- 현재 댓글 하나는 한 그룹에 한 번 배정된다. `commentInterpretations`를 추가 표본/투표로 집계하지 않는다.
- 기사 안의 여러 의견, 댓글 안의 복수 쟁점, 댓글 인용과 작성자 입장을 완전하게 표현하는 계약은 아직 아니다.

### 4.4 원문 맥락 메타데이터

`context`는 현재 narrative/perspectives/original 공개 결과에 있다. reader에서는 AI 입력으로 사용하지만 공개 결과에는 없다.

| 필드 | 구조·의미 |
|---|---|
| `publishedAt` | 명시된 발행 시각 문자열. 없으면 `""`; 원문 표기이며 UTC 정규화/외부 인증 아님 |
| `headings` | `{[sourceId]: string[]}` 소제목 계층 |
| `lists` | `{id,kind,sourceIds,precedingSourceId,parentListId?,items?}[]`; 앞 구절이 조건이라는 뜻은 아님 |
| `quotations` | `{sourceId,text}[]`; HTML의 인용 표시이며 화자·동의 여부의 인증 아님 |
| `sourceAuthors` | `{[sourceId]: name}`; HTML에 명시된 작성자. 없으면 추측하지 않음 |

목록 kind는 원문 태그 기반 문자열이므로 열린 문자열로 취급한다. 작성자는 단일 이름만 지원하며 공동 저자·비표준 플랫폼 프로필 등은 누락될 수 있다. context에 담긴 발행일/작성자 역시 게시자가 제공한 정보다.

`items`는 같은 HTML 목록 항목(`li`)에 속한 원문 ID들을 배열별로 보존한다. 하나의 항목에 여러 문단이 있을 때 다른 항목의 설명·결과와 섞이지 않도록 제공한다. 중첩 목록의 문단은 해당 중첩 목록에 속하며 부모 항목에 중복 삽입하지 않는다. 과거 응답에서는 생략될 수 있다. 일부 원문만 선택한 응답에서는 남아 있는 ID만 보존하므로 완전한 항목을 뜻하지 않는다. 의미상 조건이나 인과관계를 인증하는 필드는 아니다.

`parentListId`는 HTML에서 가장 가까운 상위 목록이 함께 추출된 경우에만 제공한다. 독립 목록이나 상위 목록이 없는 과거 응답에서는 생략된다. 일부 원문만 전달할 때 부모 목록이 제외되면 이 연결도 제거하며, 조부모로 대신 연결하지 않는다. 이는 DOM 중첩 관계이며 특정 상위 항목, 조건·인과·찬반 관계의 인증이 아니다. 중첩 항목의 상세 의미는 원문과 함께 읽어야 한다.

## 5. 화면에 적용할 규칙

### 의견 게이지

현재 게이지의 단위는 **확인한 댓글 수**다. 사람 수, 전체 이용자 여론, 찬반 설문 결과가 아니다. 현행 댓글 그룹은 서로 배타적이므로 그룹의 서로 다른 blockId 수를 분모로 계산할 수 있다. 응답 누락·중복은 오류로 다루고 누락된 댓글을 임의 찬반 그룹에 넣지 않는다.

`commentAreaDetected=true, comments=[]`는 댓글 영역은 있지만 아직 읽힌 본문이 없다는 뜻이다. “댓글이0개”라고 사이트 전체를 단정하지 않는다. 댓글 없음/미수집/분석 미실행/실패를 분리한다. 의견 영역은 해당하지 않을 때 접거나 숨기되 빈 큰 카드로 남기지 않는다.

**호환 주의:** 기존 reader 검증기는 댓글이 없는 경우 본문 인용 entries를 허용할 수 있다. 새 화면의 댓글 게이지에 본문 인용을 섞지 않는다. 기사 안 인용 발언 비교를 보여 주려면 별도 이름·집계 단위를 가진 UI로 다룬다. 댓글 전용 분석은 perspectives 모드를 사용한다.

### 5분류와 하이라이트

| API status | 의미/표시 | 현재 1단계에서 생성 |
|---|---|---|
| `needs_verification` | 확인하지 않음 | 가능 |
| `opinion` | 의견·제안 | 가능 |
| `supported` | 제공된 자료와 일치 | 불가: 외부 근거 필요 |
| `contradicted` | 제공된 자료와 불일치 | 불가: 외부 근거 필요 |
| `contested` | 근거가 엇갈림 | 불가: 서로 다른 외부 근거 필요 |

이 다섯 가지는 신뢰도 점수의 높고 낮음 순서가 아니다. `needs_verification`을 거짓·자료부족·조사실패로 읽지 않는다. `opinion`도 정확성 인증이나 면책이 아니다. 외부 검증 전에는 근거가 비어 있는 것이 정상이다.

원문 하이라이트는 **서버가 반환한 checks.quote**에만 연결한다. 모든 문장에 임의 노란색을 칠하거나 summary의 유사한 문장에 원문 판정을 복사하지 않는다. 현재 API에는 summary 안의 정확한 색칠 offset이 없다. 해설 구절 하이라이트는 [예정안](planned-api.md)에서 별도 anchor로 설계한다.

같은 quote가 원문 안에 여러 번 나오면 첫 일치를 정답으로 단정하지 않는다. 정확한 위치가 불명확하면 문단 전체로 이동하고 세부 강조를 보류한다. 원문 선택 배경/선택 테두리와 판정 색은 다른 UI 역할로 구분한다. 선택 상태가 사실성 인증처럼 보이면 안 된다.

### 본문 읽기와 Markdown

- 카드의 주 내용은 **기사 맥락 해설**. 선택한 원문은 아래의 접힌 `원문 읽기`에 배치한다. 문단 셀렉터와 제목 주변 여백은 간결하게 한다.
- 제목·레이블·quote는 일반 텍스트. 해설 text/summary/reason은 Markdown 지원 가능하지만 raw HTML 실행·임의 스크립트·자동 원격 이미지 로딩을 금지한다. 최소 지원은 문단, 굵게, 목록, 인라인 코드다.
- API 문자열을 HTML로 삽입하지 않는다. URL은 http(s)만 링크로 허용하고 새 창은 `noopener noreferrer`를 사용한다.
- sourceId→원문 text/selector 조인을 유지한다. selector가 가리키는 DOM이 없거나 여러 개이면 다른 곳에 강조를 붙이지 않는다. 텍스트 앵커 재연결도 실패하면 원문 이동 불가 안내를 하고 해설 데이터는 보존한다.
- 페이지 내용/URL 변경 시 과거 결과를 현재 글에 붙이지 않는다. 새 캡처로 분석한다. 숫자 인덱스가 아니라 ID 기준으로 선택 상태를 관리한다.
- Context Guard나 향후 외부 검증 결과는 원문/해설을 자동으로 수정하거나 댓글 작성자에게 답글을 보내는 기능이 아니다.

## 6. 설정 API

| 요청 | 입력 | 응답 |
|---|---|---|
| GET `/v1/reader/status` | 없음 | `{provider,configured,model,authentication}` |
| GET `/v1/reader/profile` | 없음 | 현재 프로필 |
| POST `/v1/reader/profile/login` | `{id}` | 현재 프로필; 없던 ID면 생성 |
| POST `/v1/reader/profile/logout` | JSON Content-Type, `{}` |204; 저장 키는 삭제하지 않음 |
| POST `/v1/reader/profile/preferences` | `{id,follow,mode}` | 현재 프로필 |
| POST `/v1/reader/profile/forget-key` | `{id}` |204; 저장 키·모델·제공자 해제 |
| POST `/v1/reader/models` | `{profileId,provider,apiKey?}` | `{id,name}[]` |
| POST `/v1/reader/configuration` | `{profileId,provider,apiKey?,model}` | reader status |
| GET `/v1/reader/gemini-limits` | 없음 | 모델별 한도 |
| POST `/v1/reader/gemini-limits` | `{profileId,model,rpm,tpm}` | 모델별 한도 |

프로필 ID는 한글·영문·숫자·`_`·`-`,1~32자. 로그인 응답은 `{id,hasKey,provider,model,follow,mode,error}`. 로그아웃 상태는 id가 빈 문자열, hasKey=false, follow=true, mode=reader, error이며 provider/model은 생략된다.

설정 요청의 provider는 `gemini | openai`; status의 provider 표시는 `Google Gemini | OpenAI`로 **서로 다른 문자열**이다. authentication은 `server_api_key`. model은 표시 이름이 아닌 모델 목록의 id다. Groq/Antigravity를 임의 모델명으로 보내지 않는다.

저장된 키를 재사용할 때 apiKey를 생략하거나 빈 문자열로 보낼 수 있다. 같은 프로필·같은 제공자에 저장된 키가 있어야 한다. 키는 응답에 반환되지 않는다. 모델 목록 조회는 저장이 아니며 configuration 저장 시 Gemini는 작은 실제 생성 연결 검사까지 실행한다. 목록에 있다는 사실이 현재 계정의 생성 권한을 보장하지 않는다. 설정 저장 실패 시 기존 연결을 유지한다.

**preferences.mode는 현재 `reader | diagnostic`만 허용한다.** 업로드 mode에 narrative/perspectives/original이 추가됐다고 설정 저장까지 지원하는 것은 아니다. 새 프론트가 설정에서 이 모드들을 저장하려면 백엔드 확장이 먼저 필요하다. follow는 프론트 원문 따라가기 설정이다.

Gemini 한도 응답: `{model,rpm,tpm,userConfigured,updatedAt,scope:"server_model"}`. updatedAt은 Unix 밀리초(미설정0). rpm1~1,000,000 / tpm1~1,000,000,000의 정수. 이는 **서버 자체 조절 값**이며 Google의 실제 잔여 quota나 무료등급 조회 결과가 아니다. 프로필별이 아니라 서버의 모델별 적용이다.

## 7. 오류 처리와 한도

즉시 거절은 `application/problem+json`이다. `code`가 있으면 분기하고, 없는 일반 Spring 검증 오류는 status/detail로 처리한다. 429는 `Retry-After: 5`를 제공할 수 있다.

```json
{
  "type": "urn:scrollfact:problem:idempotency_conflict",
  "title": "Conflict", "status": 409,
  "detail": "같은 snapshotId에 다른 페이지 내용이 전달되었습니다.",
  "instance": "/v1/analyses", "code": "idempotency_conflict"
}
```

**비동기 실패는 다르다.** 상태 조회는 HTTP200이고 `{status:"failed",error:"사용자용 설명…"}`를 반환한다. 새 JobView는 선택 `failure:{code,httpStatus,providerHttpStatus,action}`도 반환한다. 오류 번호는 기존 error 문구에 남아 있으므로 analysisId와 함께 보존한다. action은 수동 복구 안내이며 자동 재호출·자동 모델 전환을 뜻하지 않는다. 이전 서버나 과거 작업에는 failure가 없을 수 있다.

| 상황 | 대표 code / 응답 | 프론트 처리 |
|---|---|---|
| 잘못된 업로드 | invalid_idempotency_key, invalid_metadata, invalid_mode, invalid_gzip, size_mismatch /400 | 캡처·요청 점검 |
| 원문 용량 초과 | document_too_large /413 | 내용을 조용히 잘라 재전송하지 않음 |
| AI 미설정 | reader_unconfigured /503 | 설정 연결 안내 |
| 미지원 모드/제공자 | narrative_provider_unsupported, perspectives_provider_unsupported /422 | 해당 기능 사용 불가 표시 |
| 기존 작업과 충돌 | idempotency_conflict /409 | 현재 캡처·mode 확인, 재분석은 새 UUID |
| 미완료 결과 | result_not_ready /409 | 상태 조회 재개 |
| 만료/삭제 | analysis_not_found /404 | 저장 결과 없음, 재분석 |
| 대기열/저장 용량 | queue_full, capacity_exceeded /429 | Retry-After 후 사용자 재시도 |
| 프로필 변경 | profile_changed /409 | 설정을 다시 조회 |
| 키/모델 문제 | key_required, invalid_settings, unknown_model | 키·목록 재선택; 자동 임의 모델 변경 없음 |
| 분석 중 provider/검증 실패 | 상태 failed + error 문자열 | 오류 문구·analysisId 제공, 같은 요청 자동 무한 반복 금지 |

현재 자원 한도: 압축5MiB/원문20MiB, 추출 본문200개/20만 자, 댓글200개/10만 자, 이미지20개. 이미지 개별2MiB, 지원 JPEG/PNG/WebP, 전체 base64 길이12,000,000 상한. 이미지 실패는 included=false/failure로 남긴다. 링크40개 제한은 과거 외부 수집 모드에 해당하고 1단계 원문 네 모드에는 적용하지 않는다. 사이트 전체 댓글/숨겨진 페이지를 자동 순회하지 않는다.

## 8. 토큰·품질 수치의 해석

공개 결과의 `inputTokens/outputTokens`는 성공 응답에서 보고된 합계다. Gemini의 outputTokens는 후보 출력+추론 토큰을 합산하는 경로이며, 실패 요청 미보고 사용량까지 완전하게 포괄하지 않는다. OpenAI의 제공자 집계와 내역을 동일하다고 가정하지 않는다. 비용/과금액/남은 무료 quota는 현재 응답에 없다.

연구 러너는 호출별 입력·출력·추론·지연·HTTP실패를 별도로 기록한다. Groq는 native completion/reasoning 필드를 별도로 보존한다. **HTTP성공률, 구조검증 통과율, 의미 품질은 서로 다른 지표**다. 현재 결과에 “정확도95%”, 검증 완료 배지, 품질 점수를 임의 생성하지 않는다.

## 9. 프론트 구현 순서와 인수 기준

1. 새 통합 화면은 current-api의 CombinedOriginalResult 어댑터를 먼저 연결한다. 기존 reader/narrative/perspectives 어댑터와 구분한다. 알 수 없는 kind/version은 조용히 reader로 읽지 않는다.
2. 캡처·작업 생성·폴링·취소·만료·설정 오류를 먼저 연결한다. 운영 확장에는 original 모드와 결과 검증기가 연결되어 있다.
3. original.readingUnits의 의미 단위 해설을 위에, 접힌 원문을 아래에 둔다. 스크롤은 원문 문단 기준이며 카드 단위와 DOM 조각을 분리한다.
4. original.perspectives의 실제 댓글만 게이지로 묶고, commentInterpretations에서 이유·조건을 읽는다. 댓글 영역만 존재/댓글 없음/분석 실패를 별도 화면 상태로 확인한다.
5. 현재 서버에 없는 외부 검증·복수 입장은 mock 어댑터와 feature flag로 준비한다. 예정 endpoint를 현재 서버에 주기적으로 호출하지 않는다.
6. 원문 변경·중복 quote·selector 불일치·Markdown·긴 해설·이미지 실패·재시도·새 설정 적용 중 구작업 완료를 함께 검증한다.

기존 확장의 original 연결과 ReplyGuard 연결은 완료했다. 새 프론트 개발자는 위 인수 기준을 그대로 적용한다. 예정 계약은 여전히 미구현이다.

## 10. 코드 근거

- 요청/상태/수명: `AnalysisController`, `UploadReader`, `AnalysisService`, `AnalysisModels`.
- 결과: `ReaderModels`, `ReadingNarrative`, `ReaderContract`, `ActiveReader`.
- 프로필/제공자: `ReaderSettingsController`, `ProfileService`, `ModelCatalog`, `GeminiLimitsController`, `GeminiLimitsService`.
- 공통 오류/CORS: `ApiErrors`, `WebConfiguration`, `application.properties`.
- HTTP 계약 회귀: `NarrativeApiTest` 및 perspectives 관련 API 테스트. 로컬 테스트는 의미 품질·원격배포·브라우저 화면 확인의 대체가 아니다.

위 클래스는 모두 `backend/ScrollFact/src/main/java/org/onamhs/scrollfact/analysis/`에 있다. 기존 [backend-api.md](../backend-api.md)와 static OpenAPI에는 과거 계약이 남아 있으므로 새 기능 연결은 이 문서·현재 타입·실제 코드 기준으로 한다.

### 추가 원문 맥락: 중첩 댓글 (2026-12-05)

`context.commentParents?: Record<string,string>`는 자식 댓글 ID를 직접 부모 댓글 ID에 연결한다. 실제 HTML 중첩이 있고 두 댓글 모두 추출된 경우만 포함되며, 없으면 필드 자체를 생략한다. 이는 답글 배치 정보이지 특정 주장에 찬성·반대한다는 분석이 아니다. 인접 댓글이나 @언급을 부모 관계로 추정하지 않는다. 댓글 수나 의견 게이지의 표본을 추가하지 않는다. 기존 클라이언트는 이 필드를 사용하지 않아도 기존 응답을 읽을 수 있다.


### B625 추가: 원문 표 구조
`context.tables?`는 실제 HTML 표의 원문 ID 목록과 DOM 행/셀 배열이다. 각 셀의 `sourceIds`는 해당 셀에서 추출한 본문 ID(빈 셀은 빈 배열), `header`는 th 여부, `scope`, `rowSpan`, `colSpan`은 원문 속성 문자열이다. 속성이 없으면 빈 문자열이다. rows의 배열 위치는 병합을 펼친 논리적 열 번호가 아니다. 중첩표는 별도 항목이며 이를 인과관계나 사실 검증으로 해석하지 않는다. 원문 ID/selector는 기존대로 유지한다. 부분 원문에 투영할 때 표의 원문 ID가 모두 포함되지 않으면 해당 표 메타데이터를 생략한다. 빈 tables는 JSON에서 생략한다. UI 동작은 이번 변경에 포함되지 않는다.


### B628 추가: 원문 수정 표시
`context.markup?`는 명시적 HTML `del`, `ins`, `s`, `code` 태그를 원문에 연결한 목록이다. `sourceId`, `tag`, `text`, `start`, `end`를 제공하며 범위는 해당 원문 문자열의 UTF-16 `[start,end)`이다(JavaScript slice와 동일). 원문 텍스트는 삭제하거나 재작성하지 않는다. 같은 문구가 반복돼 정확한 위치를 정할 수 없거나 가상 분할 문단의 내부 표시이면 추측하지 않고 생략한다. 분할 문단 전체를 감싼 태그는 보존할 수 있다. `code`는 해당 구절이 원문에서 코드로 표시되었다는 뜻이며 삭제·추가 표시가 아니다. 마크업만 보고 코드를 실행하거나 자동 교정하지 않는다. CSS 취소선과 CSS로만 꾸민 코드는 미지원이다. 태그만으로 수정 시각·발언자의 의도·현재 사실 여부를 인증하지 않는다. UI 반영은 별도 작업이다.

## 2026-12-05: 통합 원문 분석 `original`

`POST /v1/analyses` 업로드의 `metadata.mode="original"`로 한 페이지의 본문 해설·원문별 판단/이미지 설명·댓글 관점을 함께 요청할 수 있다. 업로드 형식, 계정, 작업 조회/결과/취소 URL은 기존과 같다. Gemini 설정이 필요하며 접수 시 모든 단계가 동일 계정/모델을 고정한다. 기존 확장은 아직 `reader`를 호출하므로 이 기능이 자동 표시되지는 않는다.

- `readingUnits`: 본문을 읽는 주 화면. `sourceIds`로 여러 원문 조각을 하나의 의미 단위에 연결한다. 원문 `passages[].selector`는 변하지 않는다.
- `sourceBlocks`: 원문별 판단과 이미지 설명. 본문·댓글의 `summary`는 서버가 보존한 원문이고 `title`은 “원문”이다. AI가 만든 해설이 아니므로 읽기 단위 해설과 중복 출력하지 않는다. 이미지 block만 `summary`에 생성된 이미지 설명이 들어간다. 판단은 해당 원문 ID에 연결하며 단위 전체로 확대하지 않는다. 이미지 설명은 이미지 ID의 block에서 읽는다.
- `perspectives`, `commentInterpretations`: 별도 댓글 읽기/묶기 결과. 기존 reader가 기사 인용으로 만든 관점은 이 배열에 합치지 않는다. 댓글이 없으면 `opinionStatus=no_comments`, 두 배열은 빈 값이므로 의견 섹션을 접는다. 댓글 수를 사람 수로 표시하지 않는다.
- `images`: 수집 성공 여부와 실패 이유를 보존한다. 실패 이미지의 설명은 캡션 범위를 벗어나지 않아야 한다. `included`는 수집/입력 상태이며 의미 해석 정확성 인증이 아니다.
- `verificationStatus=not_requested`: 외부 링크 내용은 가져오지 않는다. `linkedSourceUrls`는 주소 보존용이다. 원문 이미지 수집은 외부 근거 검증과 다르다.
- `stages`: body/sources/opinions별 모델·성공 응답 토큰. 최상위 토큰은 합계다. 실패 요청의 미보고 토큰을 0으로 검증한 수치가 아니다. 댓글이 없으면 opinions 단계가 없다.
- 진행 상태의 `reading_body`, `reading_sources`, `reading_opinions`는 현재 처리 대상이다. 기존 `requesting/retry_wait/validating`가 뒤따를 수 있다. 한 단계가 실패하면 전체 작업은 failed이며 일부 결과를 전체 완료로 표시하지 않는다.

현재 구성은 본문 해설 1회, 구절/이미지 전용 분석 1회, 댓글이 있으면 의견 읽기와 묶기 2회가 기본 생성 경로다. 재시도/구조 복구는 기존 각 경로의 예산을 유지한다. 따라서 이전 단일 reader보다 시간·토큰이 늘 수 있으며, 통합 자체를 품질 향상이나 지연 개선의 검증으로 보지 않는다. 2026-12-05 후속 변경에서 구절 분석의 본문·댓글 해설 및 관점 재생성을 제거했다. 생성 호출 수는 같고 실제 토큰 절감·의미 품질은 별도 실호출 검토가 필요하다. 프론트 화면의 original 연결은 B675 이후 완료했다. 현재 서버는 B679이며 실제 검증 범위는 READINESS.md를 따른다.


### 1단계 구절 상태 안내 (`original`, 2026-12-05 후속)

`original.sourceBlocks[].checks[].reason`은 상태 안내이며 AI가 구절을 다시 풀어 쓴 해설이 아니다. `needs_verification`은 “외부 자료와 아직 대조하지 않은 구절이에요.”, `opinion`은 “견해나 입장으로 분류한 구절이에요.”를 서버에서 반환한다. 구절 인용은 선택된 원문을 그대로 복원한다. 표시 상태와 인용 대상의 선택은 여전히 AI 판단이며, 고정 문구가 분류 정확성을 보증하지 않는다.

본문 설명은 `readingUnits`, 댓글별 입장·명시된 이유·조건은 `commentInterpretations`, 관점 그룹은 `perspectives`에서 읽는다. 이들 생성 설명을 고정 문구로 대체한 변경은 아니다. 구절 상태 안내 자체에서는 원문의 의도·입장·동의 범위를 다시 해석하지 않는다. 기존 `reader` 응답과 향후 2단계 외부 근거 비교 설명은 이 변경으로 대체하지 않는다. 상태별 안내는 개별 분류 이유를 자세히 설명하지 못하므로, 이를 맞춤 해설로 표시하지 않는다.


### 최종 확인 결과와 연결 시 주의 (2026-12-05)

- [B642](../../../docs/research/original-lessons-live-b642-2026-12-05/experiment.json): 댓글 없는 실제 공개 안내문으로 본문+구절 통합 완료. 원문 18개와 해설 3묶음 연결, 빈 의견 배열 확인. 신청 조건 범위와 주어 모호성은 의미 오류로 남았다.
- [B644](../../../docs/research/original-final-comments-b644-2026-12-05/experiment.json): 본문+댓글 요청에서 본문 성공 후 구절 단계 503으로 중단. 완성된 전체 응답으로 취급하지 않는다.
- [B645](../../../docs/research/final-comments-b645-2026-12-05/experiment.json): 미도달한 댓글 단계만 실제 운영 경로로 검증. 댓글 3개를 가독성 지지/변동 우려 반대/조건부 제안으로 구분, 정확한 원문 인용 확인. 기술 연산자 표기 오류는 남았다.

이 기록은 화면에 꽂는 합성 HTTP 예시가 아니라 실제 모델 결과와 검토 기록이다. B642의 coordinator 출력에는 HTTP가 붙이는 analysisId/snapshotId/verificationStatus 등이 없고, B645는 댓글 결과만 있다. 두 실행 결과를 합쳐 하나의 실제 HTTP 성공 응답인 것처럼 표시하지 않는다. 현재 확장은 여전히 reader를 사용하므로 서버 코드 구현만으로 새 해설 묶음이 화면에 나타나지는 않는다. 위 결과를 정확도나 서비스 성공률로 환산하지 않는다.


### 최신 회귀 상태
B664에서 과거 조건·행위자·기호 오류는 해당 실행에서 재발하지 않았다. 이전 B642/B645 결과는 당시 기록으로 보존한다. 새 자료 B658/B659/B661도 제한된 실사용 기준으로 검토했다. 이것은 범용 정확도나 전체 서비스 성공률 보장이 아니다. [최종 연구 기록](../../../docs/research/final-semantic-regression-b664-2026-12-05/experiment.json). 프론트는 오류가 없다고 가정하지 말고 원문 확인과 실패 처리를 유지한다.


## 2026-12-06 Context Guard 연결

`original.contextGuard`는 `{status,cards,rejected,coverage?}`다. 최신 후보는 생성 후 전체 원문을 별도 호출로 다시 검토한다. `coverage.method=model_review`이며 `reviewedSourceIds`와 `unreviewedSourceIds`가 제목(`$title`, 비어 있지 않은 경우)과 본문 ID를 중복 없이 나눈다. 검토 불명·누락·실패는 unreviewed에 남긴다. 이것은 모델의 검토 기록이며 의미적 누락이 없다는 증명은 아니다. 예전 저장 결과에서 필드가 없으면 미분석으로 처리한다. `completed`와 빈 cards는 표시할 관계를 찾지 못했다는 뜻이며 정확성 인증이 아니다. `partial`이면 원문 인용 또는 검토가 완성되지 않은 안내가 제외되었음을 표시한다. 현재 문단이 unreviewed이면 “맥락 없음” 대신 “검토를 마치지 못함”을 표시한다. rejected는 제외 후보 수이며 오류율이 아니다. coverage가 없는 과거 결과는 전체 검토를 통과한 것으로 소급하지 않는다. 카드 원문의 정확한 연속 인용과 ID를 서버·클라이언트에서 검사하며 의미 관계가 참임을 인증하지는 않는다.

각 카드는 `anchor`, `related[]`(sourceId,quote), `kind`, `heading`, `explanation`, `boundary`를 가진다. `$title`은 document.title을 가리키며 그 밖의 ID는 본문 passages에 있어야 한다. 제목 카드는 첫 문단에서 표시한다. 관련 문단을 읽을 때도 같은 연결을 확인할 수 있다. 원문 이동은 기존 jumpSource를 사용한다. 모델의 해설 문장을 원문 인용으로 쓰지 않는다.

초기 후보는 본문 생성 호출에서 함께 생성하지만, 현재 서버의 최종 검토에는 별도 생성 호출이 추가된다. 별도 v2 endpoint가 생긴 것은 아니다. 기존 SSE와 최종 결과 검사는 유지한다. ReplyGuard의 문맥 수집은 가장 관련된 본문과 연결된 조건을 우선 포함하고, 선택한 문단의 뒤쪽 조건을 임의로 잘라내지 않는다.

### 2026-12-07: 조건 연결 검토 선택 경로

서버 환경변수 `SCROLLFACT_CONTEXT_REVIEW_MODE=connection_graph`로 조건 수집→연결 제안→주장별 검토 경로를 선택할 수 있다. 기본은 기존 `source_review`이며 클라이언트 요청 파라미터가 아니다. 동일 Gemini 계정·모델·호출 예산 안에서 실행되고, 원문은 매 단계 보존한다. 생성할 안내의 대상만 최대 3개 주장씩 나눠 검토한다. 요청된 주장 밖의 결과를 다른 묶음에 합쳐 통과시키지 않는다. 이후 호출 실패 시 앞서 유효하게 검증한 카드는 보존하고 나머지 연결은 보류한다.

공개 카드 형식은 그대로다. 이 경로에서 `status=partial`과 `coverage.unreviewedSourceIds`가 남아도 유효한 카드는 표시할 수 있다. 제안된 관계를 모두 검토했다는 사실만으로 해당 원문의 모든 관계를 살폈다고 볼 수 없어, 제목과 본문을 `reviewedSourceIds`로 승격하지 않는다. 카드가 없다고 “오해할 부분 없음”으로 표시하지 않는다.

`conditionInventory`의 선택 필드 `graphDiscovery`, `graphProposalReceipts`, `graphUnreviewedLinks`, `graphRejectedReferences`, `anchorReviewFailures`, `graphScope`, `graphReviewFailure`, `graphReviewStopReason`은 진단용이다. `graphScope.fullSourceCoverageVerified`, `outsideGraphRelationsReviewed`, `semanticAccuracyVerified`는 false를 유지한다. 필드가 없는 과거 응답을 실패로 보거나, 숫자를 정확도 점수로 바꾸지 않는다. 자세한 구조는 [구현 기록](../../../docs/research/context-guard-b837-2026-12-07/README.md)과 서버 검증 코드를 따른다.

본문 해설 초안의 SSE와 Context Guard 최종 검토를 구분한다. B840부터 원문 연결 검사를 마친 본문은 맥락 검토 대기 전에 전달하고, 주장별 검토 묶음이 끝나면 누적 카드를 revision이 있는 preview로 전달한다. [실시간 전달 계약](streaming.md)을 따른다. 검토 제공자의 미완성 JSON을 카드로 노출하는 기능은 아니다. 연구용 `streamResponse` 측정 결과를 운영 화면의 첫 표시 시간으로 쓰면 안 된다. 새 경로의 실제 배포 여부·모델 설정은 [인수인계](../../../docs/ai/HANDOFF.md)를 확인한다.

2026-12-07: Groq의12개 이하 댓글은 단일 원문 기반 배정 호출을 사용합니다. perspectives의 ID·인용·배정 계약은 동일하며 이 경로의 commentInterpretations는 빈 배열입니다. opinionStatus:not_analyzed여도 comments는 보존되므로 원문 댓글을 계속 보여주되 관점 비율로 가장하지 않습니다.

### 2026-12-08: 밑줄에서 여는 외부 리서치

- Context Guard의 원문 인용 밑줄을 누르면 선택 구절 팝업이 열린다. 팝업의 `AI Research`가 기존 `POST /v1/analyses/{id}/research` SSE 요청을 실행한다. 별도 구절 목록은 제거했다.
- 요청 `{sourceId,quote}`는 저장된 원문과 정확히 일치해야 한다. 기존 미확인 check뿐 아니라 검증된 Context Guard 카드의 anchor/related 인용도 허용한다. 임의 문자열·다른 문단·생성된 해설은 거부한다.
- 완료 status: `supported` 초록, `contradicted` 빨강, `uncertain` 노랑, **`overstated` 주황 추가**. 완료 전·중단·실패는 회색이며, 문제없음으로 바꾸지 않는다. `overstated`는 범위나 확실성을 과장했다는 반대 근거의 실제 1차 자료 인용이 있어야 한다. 1차 자료가 없으면 uncertain으로 제한한다.
- 상태 키는 analysisId와 sourceId/quote이다. 결과 도착 시 팝업과 패널 밑줄을 갱신하고, content script에 updateInterventions를 보내 같은 원문 밑줄을 갱신한다. 팝업을 닫아도 진행 작업과 결과는 유지하며, 다시 열기만으로 재호출하지 않는다. 다른 분석·계정으로 이동하면 이전 작업은 취소된다. 리로드를 넘는 리서치 결과 영구 저장은 아직 없다.
- Chrome 실제 React/DOM+제어 SSE 테스트: `tests/research-popup-browser.mjs`. 설치된 Whale와 실제 웹 검색 제공자의 성공률 검증과는 구분한다.


### 2026-12-08 소형 리서치 팝오버·관점 부분 결과

- 밑줄 클릭은 비모달 `popover=auto`를 클릭 구절 위에 연다. 폭/높이는 최대 320px, 화면 위 공간이 부족하면 아래에 배치한다. 바깥 클릭·Escape로 닫고, 작업/결과는 유지한다. 팝오버를 다시 열어도 생성 요청은 보내지 않는다.
- 같은 기사만 근거로 제시되면 서버는 최대 2회 독립 출처 검색/읽기를 요청한다. 결국 독립 근거가 없으면 오류 대신 `uncertain` 결과와 한계를 반환한다. 같은 기사로 사실 일치·거짓을 인증하지 않는다. 검색 제공자 장애 등 다른 기술적 오류는 이 처리와 구분한다.
- `opinionStatus: partial`은 수집한 댓글 중 일부만 분류된 결과다. `comments`는 전체, `perspectives`와 `commentInterpretations`는 완료된 같은 ID 집합만 포함한다. 미분류 댓글은 회색으로 남기며 완료로 위장하지 않는다.
- 서버는 댓글을 최대 24개 또는 댓글 텍스트 5,000 UTF-8 바이트마다 나눈다. 단일 긴 댓글은 잘라 버리지 않고 부모 댓글/본문을 함께 유지한다. 2개 작업이 동시에 실행되며 완료된 묶음은 다른 묶음 실패/시간 초과에도 보존한다.
- 로컬 호출 대기 시 다른 모델을 먼저 확인하고, 아직 HTTP 요청을 보내지 못했던 후보만 남은 작업 시간 안에 다시 확인한다. 제공자 실제 대기 시간·쿼터는 무시하지 않는다. 수동 재시도 버튼은 필요하지 않다. 기한 이후 백그라운드에서 무한 재시도하지 않는다.
- 기존 호환 `recover` 경로는 `not_analyzed`만 대상으로 하므로 부분 결과의 미분류 댓글 복구 용도로 사용하지 않는다. 현재 확장은 최초 작업의 자동 폴백만 사용한다.


### 2026-12-09 관점 화면·댓글 해석

- 관점 탭 본문은 4열 범례를 제거하고 댓글 수 내림차순의 접이식 행으로 표시한다. 초기 4개, 추가 관점은 펼쳐서 모두 접근. 각 행에 제목/댓글 수/전체 수집 댓글 대비 비율/작은 가로 막대가 있으며 미분류 댓글은 별도 접힘 영역이다. 미분류를 하나의 관점으로 세지 않는다. 본문과 같은 댓글을 반복하던 미확인 체크 영역은 이 탭에서 표시하지 않는다.
- Groq/NVIDIA의 compact 의견 분석은 여전히 `article` 전체 본문과 `comments`, 부모 댓글 관계를 함께 전달한다. 댓글 배정 출력은 `groupId`, `reason` 두 필드로 축소했다. 인용문은 모델이 생성하지 않고 서버가 해당 댓글 원문 전체에서 연결한다. 잘못된 인용 번호가 분류 전체를 탈락시키는 경로를 없앴다.
- 반환 `perspectives[].entries[].reason`은 이 경로에서 **본문의 어떤 내용에 대해 댓글이 어떤 입장을 말하는지** 짧게 설명한다. 인과 이유만 찾는 필드가 아니다. 이유가 없는 단순 찬반도 그 입장을 설명하되 숨은 동기는 만들지 않는다. 빈 해설/‘이유가 명시되지 않았습니다’만 내놓는 응답은 정상 해석으로 승인하지 않는다. 비Groq Gemini 기존 2단계 경로는 아직 종전 이유 추출 계약이다.
- 여러 묶음 결과의 유사 분류는 마지막 별도 호출에서 합칠 수 있다. 이 단계는 group ID만 재배정하며 원문·해설은 이전의 검증된 엔트리를 그대로 유지한다. 전체 그룹 ID의 중복/누락/알 수 없는 ID를 검증한다. 20초를 이미 넘었으면 통합을 생략하고 완료된 결과를 보존한다. 통합 제공자 시도는4초, 전체 작업 deadline 유지. 같은 대상을 향한 반대 입장·숫자 조건 차이는 합치지 않도록 지시하지만 의미 판단은 모델의 한계가 남는다.
- 기존 저장된 결과는 자동 재생성하지 않는다. 화면의 변경은 새 확장 빌드, 새로운 해석은 새 분석 실행 후 반영된다.
