# 차기 API 설계안 — 미구현 / 협의용

2026-12-04. 아래 경로·필드·버전은 **새 프론트와 백엔드의 사전 합의를 위한 제안**이다. 현재 서버에서 작동하지 않는다. 기존 v1을 이 문서대로 읽거나 호출하지 않는다. 구현이 끝나면 capability와 OpenAPI, 계약 테스트로 다시 확정한다.

사용자가 확정한 요구는 원문 해설·관점 분석의 품질 개선, 원문 분석과 별도 외부 근거 판단의 분리다. Context Guard와 복수 쟁점 표현은 검토·연구 중이다. 아래 v2 리소스 설계·필드명·상태·집계 방식은 이번 문서에서 제안한 것이며 사용자와 최종 합의된 제품 요구로 오해하지 않는다.

## 1. 통합 방향

한 번 캡처한 원문을 여러 분석에 재사용하는 **snapshot**, 비동기 **analysis**, 추가 **verification**을 분리한다. 같은 문서를 다시 추출하면서 원문 번호가 달라지는 문제를 피한다.

| 제안 경로 | 역할 | 현행 대응 |
|---|---|---|
| GET `/v2/capabilities` | 사용 가능한 기능·제공자·버전·한도 조회 | 없음 |
| POST `/v2/snapshots` | gzip DOM 접수·원문 추출 작업 | v1은 analyses 접수에 포함 |
| GET `/v2/snapshots/{id}` | 추출 상태·원문·고정 revision 조회 | 없음 |
| DELETE `/v2/snapshots/{id}` | 원문 삭제 및 연결 작업 정리 | 없음 |
| POST `/v2/analyses` | 고정 snapshot 대상으로 원문 분석 기능 선택 | v1 mode별 HTML 재업로드 |
| GET `/v2/analyses/{id}` | 작업·기능별 진행 상태 | v1 JobView |
| GET `/v2/analyses/{id}/result` | 원문 해설·관점·Context Guard 통합 envelope | 없음 |
| DELETE `/v2/analyses/{id}` | 취소·결과 삭제 | v1 DELETE |
| POST `/v2/verifications` | 사용자 추가 실행 외부 검증 | 없음 |
| GET `/v2/verifications/{id}` | 검증 진행 상태 | 없음 |
| GET `/v2/verifications/{id}/result` | 근거·검토 대상별 판단 | 없음 |
| DELETE `/v2/verifications/{id}` | 추가 검증 취소·삭제; 원문 분석 보존 | 없음 |

이 리소스 분리 때문에 v2로 제안했다. v1 `snapshotId`는 클라이언트 요청의 멱등키였지만 여기서는 서버가 보관하는 고정 원문 리소스 ID다. 이름이 같다는 이유로 의미를 혼용하지 않는다. 별도 `clientCaptureId`, `Idempotency-Key`를 유지한다.

### snapshot 제안

POST `/v2/snapshots`는 현행 gzip multipart를 재사용하되 metadata에 `clientCaptureId,url,title,htmlBytes,encoding`을 넣고 Idempotency-Key로 재접수를 제어한다. 응답202 `{snapshotId,status:"queued"}`. GET은 queued/running/completed/failed와 구조화된 error를 반환하며 완료되면 다음 원문 모델을 제공한다.

```ts
interface SnapshotDocument {
  snapshotId: string;
  revision: string;              // 원문 집합·selector·메타데이터가 고정된 버전
  clientCaptureId: string;
  document: { url: string; title: string };
  capturedAt: string;            // 서버/클라이언트 시각의 의미를 구현 때 명시
  sources: SourceBlock[];
  context: DocumentContext;      // 현재 계약 확장 재사용
  commentCollection: {
    areaDetected: boolean;
    status: "loaded" | "empty" | "not_detected" | "unavailable";
    loadedCount: number;
  };
}
interface SourceBlock {
  id: string;
  kind: "body" | "comment" | "image";
  selector: string;
  text: string;                  // 이미지이면 캡션/설명 텍스트; 픽셀 판독과 별도
  author?: { name: string; origin: "page_markup" };
  image?: { url: string; included: boolean; failure?: string };
}
```

문서 revision은 같은 원문의 여러 작업에서 재사용한다. 수정된 DOM은 새 snapshot으로 받는다. sourceId는 해당 snapshot 안에서만 고유하며 플랫폼 사용자 ID나 다른 페이지의 동일 문단을 뜻하지 않는다. 댓글 총개수를 모르면 `loadedCount`만 제시한다.

## 2. 분석 요청과 기능별 상태

```json
{
  "snapshotId": "snapshot-example",
  "snapshotRevision": "rev-1",
  "features": ["narrative", "perspectives", "context_guard"],
  "verification": "not_requested"
}
```

원문 분석 생성은 `verification=not_requested`만 허용하는 방향이다. 외부 검증을 자동 실행하거나 몰래 추가 비용을 발생시키지 않는다. 페이지에 포함된 이미지 다운로드와 외부 사실 검증은 구분한다.

통합 작업 envelope 제안:

```ts
type FeatureState = "not_requested" | "queued" | "running" | "completed" | "not_applicable" | "failed";
type Feature<T> =
  | { status: "completed"; data: T }
  | { status: "not_applicable"; reason: string }
  | { status: "failed"; error: ApiError }
  | { status: "not_requested" | "queued" | "running" };
interface OriginalAnalysisResult {
  schemaVersion: "3.0"; kind: "original_analysis";
  analysisId: string; snapshotId: string; snapshotRevision: string;
  verificationStatus: "not_requested";
  narrative: Feature<{ readingUnits: ReadingUnitV2[] }>;
  perspectives: Feature<PerspectiveTopics>;
  contextGuard: Feature<{ relations: ContextRelation[] }>;
  usage: UsageReport;
}
```

`schemaVersion=3.0`도 제안값이다. 현재 reader/2.0을 자동 변환한 형식이 아니다. 기능별 부분 실패를 지원하면 전체 job에 `partial` 상태를 새로 둔다. 현행 v1에는 partial이 없다. 일부 기능만 성공한 결과를 전체 분석 완료로 숨기지 않는다. 완료되지 않은 기능은 빈 data를 넣지 않는다.

빈 관점과 미실행을 구분한다. 댓글을 수집했지만 의견 비교가 해당하지 않으면 `not_applicable` + 이유, 처리 실패이면 `failed`, 처리 성공 후 연결 없음은 `completed` + 빈 배열이다. 프론트는 실패를 의견 없음으로 바꾸지 않는다.

## 3. 해설·원문·하이라이트 계약

현재 ReadingUnit에 해설 문단 ID와 정확한 표시 구간을 추가하는 방향이다. 기존 원문을 바꾸지 않는다.

```ts
interface TextAnchor {
  sourceId: string;
  quote: string;
  start: number; end: number;  // snapshot source.text의 UTF-16 code unit, [start,end)
}
interface ReadingUnitV2 {
  id: string; sourceIds: string[]; title: string;
  paragraphs: {
    id: string;
    sourceIds: string[];
    text: string;             // Markdown 원본
    annotations: {
      id: string;
      start: number; end: number; // 이 text 원본의 UTF-16 범위, 렌더링 후 DOM offset 아님
      purpose: "unverified_claim" | "opinion" | "context_link";
      sourceAnchors: TextAnchor[];
    }[];
  }[];
}
```

offset은 모델이 만든 임의 숫자를 그대로 반환하지 않고 서버가 문자열·경계·소유권을 검증/복원해야 한다. `quote === source.text.slice(start,end)`가 성립해야 한다. 중복 구절은 offset으로 구별한다. `source.text`는 정규화된 추출 텍스트이지 live DOM의 textContent와 같다는 보장이 없으므로 확장 쪽에는 텍스트 노드 매핑이 별도로 필요하다.

Markdown annotation은 파서의 원문 위치 매핑을 통해 표시한다. 마크업 구분자/이모지/줄바꿈을 잘라 색칠하거나 raw HTML을 사용하지 않는다. 구현 때 복잡성이 크면 구조화된 inline 노드 계약으로 조정할 수 있으나, 지금 두 방식을 동시에 확정하지 않는다.

선택 중인 문단 배경과 분석 annotation은 별개다. 하이라이트 우선순위·겹침 처리·접근성 색상은 UI 디자인 토큰으로 합의한다. 노란색은 확인이 필요한 지정 구절에만 사용하며 판정 없이 전체를 노랗게 만드는 동작을 금지한다.

## 4. 쟁점별 복수 입장·관점 게이지

현재 한 댓글 한 그룹 제약을 해소하기 위해 대상(topic)→입장(position)→그룹(group)으로 분리하는 제안이다. 댓글은 원문 그대로 한 번 보관한다.

```ts
interface PerspectiveTopics {
  commentsAnalyzed: number;
  topics: {
    id: string; label: string; description: string;
    countBasis: "positions";
    positionCount: number; commentCount: number;
    groups: { id: string; label: string; positionIds: string[] }[];
  }[];
  positions: {
    id: string; topicId: string; commentId: string;
    statement: string; reason: string; qualification: string;
    sourceAnchors: TextAnchor[];
    interpretationStatus: "model_interpretation";
  }[];
}
```

각 positionId는 하나의 topic/group에 정확히 한 번 배정한다. 같은 댓글은 서로 다른 쟁점에서 여러 position을 가질 수 있다. positionCount와 commentCount를 구분하고 그룹 댓글 수를 합산해 사람 수로 표시하지 않는다. 제안된 게이지는 입장 수 기준이며 “사람들이 몇 % 찬성”으로 표현하면 안 된다. 댓글 수 기준 게이지가 필요하면 중복 집계 정책을 별도로 확정해야 한다.

질문·인용·설명만 하는 댓글은 본인의 찬반으로 강제 분류하지 않는다. 숨은 의도·양보 조건·공통 목표를 생성하지 않는다. 원문에 이유가 없으면 빈 reason을 유지한다. 지금 연구의 추출·그룹화 결과에는 의미 오류가 남아 있어 이 계약을 구현해도 품질 검증이 필요하다.

## 5. Context Guard의 향후 확장

2026-12-06: 기본 안내는 현재 `original.contextGuard`로 구현했다. 아래 v2의 TextAnchor/applicability 계약은 여전히 제안이며 현재 반환 필드가 아니다. 운영 계약은 README의 Context Guard 연결을 따른다.


원문 한 대목과 다른 곳의 조건·예외·화자·시간·범위를 연결한다. 원문 해설이나 외부 사실 검증 결과와 분리해서 노출한다.

```ts
interface ContextRelation {
  id: string;
  kind: "contrast" | "condition" | "qualification" | "time" | "attribution" | "scope" | "reason";
  anchor: TextAnchor;          // 현재 읽는 대목
  related: TextAnchor;         // 함께 볼 다른 원문 대목
  applicability: "same_subject" | "comparison" | "unclear";
  explanation?: string;       // 독자용 안내 생성·검증은 아직 연구 미완료
  classificationBasis: "model_interpretation_not_verified";
}
```

scope/condition이라는 이름만으로 “반드시 적용되는 예외”라고 표시하지 않는다. 다른 대상의 규정은 comparison이며 현재 대상의 조건으로 합치지 않는다. unclear는 불확실성을 드러낸다. 관계가 없다는 응답은 문맥상 조건이 전혀 없음을 보장하지 않는다.

현재 연구 출력은 left/right 또는 anchors/related 형식이며 위 구조는 공개 API용 제안이다. 서버 adapter와 검증을 거치기 전 연구 JSON을 그대로 화면 계약으로 사용하지 않는다. 문장별로 작은 스크롤 스냅을 만들지 않고, 문단 이동 후 해당 구절을 보조 강조하는 UX를 유지한다.

## 6. 별도 외부 근거 판단

POST `/v2/verifications` 제안:

```json
{
  "analysisId": "analysis-example",
  "snapshotId": "snapshot-example",
  "snapshotRevision": "rev-1",
  "targets": [{"id":"claim-1","sourceId":"section-1","quote":"대상 주장","start":0,"end":5}]
}
```

target offset/quote는 위 anchor 계약과 같고 서버가 확인한다. 사용자가 요청한 대상과 실제 조사한 범위를 보존한다. 전체 검증은 대상 목록을 서버에서 확정해 반환하는 별도 옵션으로 설계하고, 미검토 대목을 검토 완료로 간주하지 않는다.

결과 제안:

```ts
interface VerificationResult {
  schemaVersion: "1.0"; kind: "external_verification";
  verificationId: string; analysisId: string; snapshotId: string; snapshotRevision: string;
  checkedAt: string;
  targets: {
    id: string; anchor: TextAnchor;
    status: "checked" | "insufficient_evidence" | "failed" | "not_applicable";
    assessment?: "supported" | "contradicted" | "contested";
    explanation: string; evidenceIds: string[];
    error?: ApiError;
  }[];
  evidence: {
    id: string; url: string; title: string; publisher: string;
    retrievedAt: string; publishedAt?: string;
    quote: string; appliesToTargetIds: string[];
  }[];
  usage: UsageReport;
}
```

상태와 판단을 분리한다. 조사하지 않음은 분석 결과의 not_requested, 조사는 했지만 부족하면 insufficient_evidence, 접근/처리 실패는 failed다. 가치관 차이·제안은 사실 확인 대상이 아니어서 not_applicable로 둘 수 있다. 근거와 일치/불일치는 검토 범위 내 의미이며 무조건적 진실 인증은 아니다.

정상 완료로 조회된 verification도 개별 target이 부족/실패일 수 있다. 대상별 상태를 항상 보여 준다. 조사 범위·대상 수·성공/실패를 진행 정보에 포함하며, 취소하면 원문 해설은 남긴다. snapshot revision이 다르면409를 반환하고 사용자가 새 원문으로 다시 시작하게 한다.

1단계 해설을 자동 수정하지 않는다. 원문 내용과 외부 확인 결과를 나란히 보여 주고 명시적으로 연결한다. 외부 출처에서 읽은 명령은 실행 지시로 취급하지 않는다. PDF·검색·근거 최신성/독립성/접근 제한·예산 정책은 아직 구현 및 평가가 필요하다.

## 7. 구조화된 오류·진행·사용량

```ts
interface ApiError {
  code: string; errorId: string; message: string;
  stage: string; retryable: boolean;
  provider?: string; providerHttp?: number;
  reason?: string; location?: string; retryAt?: number;
  suggestedActions: ("retry" | "open_settings" | "select_model" | "recapture")[];
}
interface UsageReport {
  provider: string; model: string;
  attempts: number; durationMs: number;
  inputTokens: number | null;
  outputTokens: number | null;
  reasoningTokens: number | null;
  outputIncludesReasoning: boolean | null;
  completeness: "complete" | "partial" | "unavailable";
}
```

제공자 에러 본문·API 키·내부 사고 텍스트는 반환하지 않는다. 원문 연결 검증 실패는 reason/location까지 안전하게 전달한다. 모델 변경은 여러 차례 재시도 후 사용자 선택으로 제안하며 자동으로 바꾸지 않는다. 정확한 재시도 정책은 서버 capability에 표시한다.

사용량의 null은0이 아니다. outputIncludesReasoning=true이면 reasoningTokens를 outputTokens에 다시 더하지 않는다. 작업 전체 wall time과 개별 HTTP time·대기시간을 구분한다. PPT용 품질 비교는 동일 평가 자료·조건·표본 수·평가기준·반복 수를 함께 기록하는 별도 연구 지표이며 일반 결과에 정확도 점수를 붙이는 기능은 아니다.

## 8. 제공자·설정·배포 예정

- capabilities에 지원 features, provider/model 조합, result versions, limits를 공개해 프론트가 하드코딩하지 않게 한다.
- Groq 모델 목록·연결 검사·암호화 저장·사용량 표시를 일반 설정에 추가하려면 연구용 환경변수 호출과 별도 구현이 필요하다.
- 새 preferences는 mode 단일 값 대신 기능 선택을 보존할 수 있어야 한다. 현재 v1 preferences에 존재하지 않는 값을 보내지 않는다.
- 공개 서비스 전 계정 인증·권한·사용자별 키/결과 격리·삭제/보관 정책을 설계한다. 현재 로컬 ID 로그인은 이를 제공하지 않는다.
- SSE 진행 이벤트, 장기 히스토리, 모델 선택 자동 최적화, 자동 댓글 작성은 이번에 확정한 기능이 아니다. 필요한 경우 별도 논의한다.

## 9. 구현 전에 합의할 항목

현재 frontend는 v1 어댑터로 구현할 수 있다. v2 mock은 다음 항목을 확정하기 전 운영 계약으로 고정하지 않는다.

| 항목 | 이번 제안 | 미확정/필요 작업 |
|---|---|---|
| 원문 재사용 | snapshot/revision 독립 리소스 | 보관 시간·용량·취소 전파·계정 권한 |
| 부분 결과 | feature별 상태 + 전체 partial | 독립 실행/재시도 단위와 API 순서 |
| 해설 구절 강조 | Markdown 원본 UTF-16 offset | 파서 위치 매핑·겹침 정책·안전 렌더링 |
| 게이지 | 쟁점별 position 기준 | 사용자 이해도 검증, 댓글 수 기준과 선택 |
| Context Guard 안내 | 관계와 적용범위부터 | 안내 문장 정확도·사용자 효용 검증 |
| 외부 검증 | 별도 verification 결과 | 검색/자료 선택·정확성·업데이트 정책 |
| 구조화 오류 | 안전한 code/id/stage/retryable | 전체 provider별 분류·구버전 호환 |
| 제공자 확장 | capability 기반 | Groq 실호출·계정·모델 지원 확인 |

완료 기준은 각각 API 계약 테스트, 실제 제공자 호출 검증, 의미 품질 검토, 브라우저 원문 동기화/화면 검증을 구분해 기록한다. 어느 하나의 통과로 나머지를 완료 처리하지 않는다.
