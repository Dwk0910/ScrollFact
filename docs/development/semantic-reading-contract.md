# 의미 단위 해설 백엔드 계약

2026-12-03 품질 연구에서 추가한 명시적 호출 경로다. 기존 확장의 기본 분석과 응답 형식은 유지한다. 이 경로의 구조 검증 통과는 문장의 사실성이나 서비스 품질 인증이 아니다.

## 현재 단계 구분

2026-12-03 추가 결정에 따라 이 HTTP 모드는 원문 분석이다. 외부 링크를 다운로드하지 않으며 `scope.verificationStatus=not_requested`, `linkedSourceUrls`를 반환한다. 제공된 자료를 비교했던 과거 직접 메서드 연구와 현재 HTTP 동작을 구별한다. [두 단계 계약](original-content-analysis.md)을 우선한다.

## 호출

`POST /v1/analyses`의 기존 gzip multipart 업로드에서 metadata.mode를 `narrative`로 지정한다. snapshotId와 Idempotency-Key는 같은 새 UUID를 사용한다. 생성 응답의 analysisId로 `GET /v1/analyses/{id}`를 조회하고, completed 상태에서 `GET /v1/analyses/{id}/result`를 읽는다. 업로드 형식·계정 인증은 기존 reader 경로와 같다. 같은 snapshotId를 reader/narrative에 재사용하면 충돌한다.

선택한 Gemini 설정을 작업 접수 시점에 고정한다. 작업 중 계정의 모델·제공자를 바꾸어도 이미 접수된 작업은 해당 인스턴스를 유지한다. Gemini 미설정은 큐에 넣기 전에 reader_unconfigured, 다른 제공자를 선택한 경우 narrative_provider_unsupported로 거절한다. OpenAI 의미 단위 생성은 아직 구현하지 않았다.

내부 진입점은 `GeminiReader.analyzeNarrative(EvaluationInput)`이다. 기존 `analyze()`가 이를 자동 호출하지 않으며, 프론트엔드도 아직 이 모드를 요청하지 않는다. 실행 중이던 8080 서버는 이번 연구 중 재시작하지 않았다. 새 경로를 사용할 때는 새 빌드로 실행해야 한다.

## 반환

결과의 kind는 narrative이며 schemaVersion은 1.0이다.

| 필드 | 의미 |
| --- | --- |
| analysisId / snapshotId / document / htmlBytes | 기존 업로드의 식별 정보 |
| passages | 파서가 추출한 본문 ID·텍스트·DOM selector |
| readingUnits | 원문 순서대로 묶은 해설 단위 |
| context | 명시된 발행 시각, 원문 ID별 소제목 계층, 목록 소속, HTML 인용 표시 |
| model | 요청에 사용한 모델 ID |
| inputTokens | 성공 응답에서 제공자가 보고한 입력 토큰 합계 |
| outputTokens | 성공 응답의 출력·추론 토큰 합계 |
| scope | body_text 분석 범위 및 미분석 댓글·이미지 수 |

각 readingUnit은 id, sourceIds, title, paragraphs를 가진다. 각 해설 문단은 sourceIds와 text를 가진다. 한 해설 문단이 여러 짧은 원문을 연결할 수 있다. 원래 Passage와 selector는 변경하지 않는다. 묶음 ID를 DOM 선택자로 사용하면 안 된다.

소제목은 새로운 본문으로 삽입하지 않고 맥락 메타데이터로 전달한다. 발행 시각은 명시적인 publication 메타데이터만 사용하며 수정 시각·댓글 날짜를 대신 쓰지 않는다. 목록에는 실제 목록 ID·항목 sourceIds·바로 앞 원문 ID를 보존한다. 앞 문장이 목록의 조건이라고 서버가 단정하지 않는다. quotations에는 blockquote/q로 표시되고 실제 추출 텍스트에도 존재하는 구절을 보존한다. 인용 표시만으로 작성자의 동의나 발언자를 추정하지 않는다. 본문 전용 요청에서는 댓글/이미지의 맥락 메타데이터를 제외한다. 이 메타데이터도 게시자가 제공한 정보이며 독립적인 사실 확인은 아니다.

## 검증과 부분 복구

- AI가 묶음의 마지막 원문 ID를 선택하면 서버가 연속 범위를 복원한다. 재정렬·건너뛰기·중복 범위를 거절한다.
- 모든 본문 원문이 해설 문단에 적어도 한 번 참조되어야 한다. 다른 묶음의 원문 ID나 한 해설 문단 안의 중복 참조를 거절한다. 같은 원문이 여러 해설 문단을 뒷받침할 수는 있다. 참조는 원문 순서로 정규화한다.
- 원문 범위가 유효하지만 해설 참조가 잘못된 경우에만 실패 묶음을 한 번 수정 요청한다. 정상 묶음과 경계는 고정한다. 누락된 원문 경계를 추측해 성공 처리하지 않는다.
- 503 재시도와 구조 복구는 동일한 작업 예산을 공유한다. 기본 최대4 HTTP·90초이며 생성 한 번의 최대 시도는2회다. 모델을 자동 변경하지 않는다.
- 복구 전후 성공 응답의 사용량을 합산한다. 제공자가 사용량을 반환하지 않은 실패 요청의 토큰은 측정 불가이며 0토큰으로 검증된 것이 아니다.
- 원문 ID enum과 원문 개수별 배열 제약을 전송 스키마에 반복하지 않는다. 긴 문서에서 제공자의 문법 상태 수 제한에 걸리는 것을 줄이되, ID·순서·개수 검증은 서버에서 유지한다.
- JSON 중복 키와 뒤에 붙은 추가 데이터, 미완료 응답, 빈 해설을 거절한다. 입력을 임의로 자르지 않는다.

참조 검증으로 날짜·주체·수치·조건의 의미까지 검증할 수는 없다. 모든 원문 ID를 참조한 문장도 정보를 빠뜨리거나 더 강하게 단정할 수 있다. 원문/해설 질문 대조와 구절 수정은 연구 중이며 자동 의미 검증으로 연결하지 않았다.

## 현재 제한

프롬프트는 `backend/ScrollFact/src/main/resources/prompts/reading-narrative.ko.txt`다. Gemini3 계열은 현재 후보에서 HIGH를 사용한다. HIGH의 일반적인 우수성을 입증한 것은 아니다.

이 경로는 본문 텍스트 전용이다. 댓글과 이미지를 읽거나 의견 게이지·5분류 판단을 생성하지 않는다. 원문 전용 HTTP 경로에서는 외부 sources를 입력하지 않는다. 직접 메서드에 sources가 들어와도 최초 생성과 구조 복구 요청에는 빈 sources를 보낸다. 외부 근거 비교는 이 경로에서 수행하지 않는다. scope의 미분석 개수를 반드시 해석해야 한다. 기존 reader의 해당 기능을 대체하지 않는다.

여러 원문 조각을 하나의 의미 단위로 합칠 수 있지만, 하나의 긴 원문 조각을 여러 의미 단위로 분할하는 기능은 없다. 긴 원문 안에서 여러 해설 문단을 작성하는 것은 가능하다. 사이트 공통 파서는 일부 문서의 연락처·탐색 항목도 포함한다. 실제 브라우저 앵커 동작은 이번 백엔드 테스트 범위 밖이다.

## 검증

`NarrativeApiTest`는 명시적 HTTP 모드, 계정 설정 검사, 진행 상태, 외부 자료 미전달, 원문 selector 유지, 댓글·이미지 미분석 범위를 로컬 mock으로 확인한다. `NarrativeSnapshotTest`, `NarrativeContextTest`, `GeminiNarrativeReaderTest`, `ReadingNarrativeTest`, `ReadingNarrativeRepairTest`는 설정 고정·맥락 보존·재시도·부분 복구·토큰 집계와 잘못된 응답 거절을 검사한다.

실제 생성 품질과 API 실패율은 `docs/research/quality-study-2026-12-03.md`에 별도로 기록한다. 로컬 테스트 통과와 실호출 성공, 의미 품질을 구분한다.
