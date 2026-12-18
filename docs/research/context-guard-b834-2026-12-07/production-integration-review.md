# B831 연구 계약의 운영 연결 검토

2026-12-07. 읽기 전용 코드 검토. API 호출·Gradle·운영 코드 수정 없음. B834 기대 기준 파일과 별개이며, B831/B834의 의미 품질 통과를 선언하지 않는다.

## 현재 연결 위치

- `backend/ScrollFact/src/main/java/org/onamhs/scrollfact/analysis/GeminiNarrativeReader.java:147`: 본문 해설 검증 후 `new ContextGuardReviewer(..., caller, observer).withConditionInventory().review(input, guard, budget)`를 호출한다. 최초 본문 생성과 같은 `GeminiCaller.Budget`를 전달한다. 이 진입점과 `ReadingNarrative.Completion.contextGuard` 반환 형식을 유지하는 것이 최소 변경이다.
- `.../ContextGuardReviewer.java:121`의 `review`: 조건 수집 다음 단일 검토·선택적 보완을 실행한다. 이 부분이 graph 발견 → anchor별 검토를 선택적으로 연결할 자리다. 기존 단일 검토·보완을 모두 실행한 뒤 새 작업을 덧붙이면 호출 수와 지연만 늘어난다.
- `.../ContextGuardConnectionGraph.java:51,71,127`: `request`, `validate`, `merge`는 이미 main에 있지만 주석처럼 연구용 발견 계약이다. 실제 운영 호출을 실행하는 orchestration은 없다.
- `backend/ScrollFact/src/test/java/org/onamhs/scrollfact/analysis/ContextGraphAnchorReviewReplay.java:130,154,162,261`: 요청·묶음·검증·병합은 test에 있으며 `ContextGraphReviewReplay.saved`로 저장 graph를 읽는다. 이 재생 기능 자체를 운영 코드로 그대로 가져오면 안 된다.

## 최소 3단계

### 1. 순수 검증 계약을 옮기고 기존 호출 경로 안에 조합한다

anchor 요청 작성·응답 검증·묶음 병합의 순수 로직을 main으로 추출한다. test의 파일 경로, 저장된 특정 응답, 연구용 모델 설정에 의존하지 않게 한다. 원문·조건 수집 결과를 현재 입력으로 검증한 다음 운영에서 graph를 생성하고, 같은 anchor의 제안들을 함께 검토한다. 저장 결과를 재사용한다면 원문·제목·맥락·지침 버전을 묶은 식별값과 실제 요청을 다시 검증한다. `ContextInventoryCheckpoint.checked`의 기존 방식을 참고하되 graph용 재개가 현재 존재한다고 간주하지 않는다.

`ContextGuardReviewer.review`에서 기존 경로를 명시적으로 선택할 수 있게 하고, 모든 하위 호출에 이미 전달받은 `caller`, `budget`, `input.progress()`, `observer`를 넘긴다. `GeminiCaller.callWithLessons`를 거쳐 전체 101예시와 추가 지침의 실제 전송을 검증한다. 각 묶음 응답 검증 직후 정상 카드·제안별 판단·미검토를 체크포인트로 보존하고, 뒤 묶음 실패가 앞 묶음을 지우지 않게 한다. 의미 검증을 받은 graph라는 이름을 붙이지 않는다.

필수 확인: proposalIndex가 다른 조건·anchor에 적용되지 않는지, 승인·거절·카드 모순과 누락이 보류되는지, 같은 원문의 다른 구절은 보존되는지, 정상 형제가 남는지, 입력 변경 후 저장 결과가 거부되는지. 본문과 101예시를 줄여 호출 수를 맞추지 않는다.

### 2. 연구 결과를 기존 Report 계약에 보수적으로 변환한다

`ContextGuard.Report`의 공개 상태는 `completed`, `partial`, `not_analyzed`이고 카드의 정확 인용·길이·개수 제한은 그대로 적용한다. graph의 `graph_scope_reviewed_not_quality_proof` 등 내부 상태를 공개 `status`에 넣지 않는다. 연구 합산 결과는 24개를 넘을 수 있으므로 공개 24카드 제한을 처리해야 한다. 조용히 앞부분만 잘라 완료로 만들지 말고 표시하지 못한 항목을 미해결로 기록하거나 별도 계약 변경을 먼저 검토한다.

`ContextGuard.Coverage`는 `method=model_review`와 제목·본문 전체의 reviewed/unreviewed 분할이다. 조건 수집 inspection 완료 또는 graph 제안 38개 판단 완료를 원문 전체의 적용 관계 검토 완료로 승격하면 안 된다. 초기 보수적 연결은 실제 카드가 있어도 `partial`이며, 정당한 기존 전수 검토가 없다면 원문 전체를 `unreviewedSourceIds`에 남긴다. 이 경우 UI에 카드와 미검토 안내가 함께 나타나는 것이 정확하다. 별도 전체 검토 없이 이를 완료로 정리할 방법은 현재 계약에 없다.

`ContextGuard.withConditionInventory`와 `missingConditionLinks`는 검토된 `inventory.proposedLinks`의 claim·qualifier 정확 인용이 최종 카드에 도달했는지 확인한다. 발견 단계 graph 가설을 이 배열에 그대로 복사하지 않는다. 승인된 연결만 기존 형식의 검토 기록으로 변환하고, 거절·불확실·미검토·graph 밖 검토 여부를 구분해 보존해야 한다. 기존 inventory의 `unlinkedCandidateIds`, `unreviewedSourceIds`, 실패 상태를 빈 배열로 덮어쓰지 않는다. graph 자체 진단은 `conditionInventory`의 추가 필드로 보존할 수 있으나 프론트는 현재 그 필드를 typed UI로 해석하지 않는다.

필수 확인: `frontend/src/api/analyze.ts:354`의 `validContextGuard`와 `OriginalResult` 검증을 통과해야 한다. 새 연구 상태 또는 24개 초과 카드는 Context Guard만이 아니라 전체 결과 검증을 실패시킨다. 카드 제목의 조건 누락·열린 목록의 배타화·수치 확정화 등 의미 오류는 정확 인용 검증과 별도로 평가한다.

### 3. 공유 예산·진행·스트리밍을 유지한 운영 종단간 검증 후 활성화한다

`GeminiCallPolicy.production` 기본값은 총 4 HTTP 시도, 작업 90초, 시도 30초, 재시도 최대 2회다. B831 WordPress 구조는 본문 생성 1 + 조건 수집 최소 1 + graph 최소 1 + anchor 4 = 최소 7회이고, 503·본문 수정·수집 분할은 추가 예산을 쓴다. 연구의 개별 작업 시간 합 142.664초는 수집·graph·본문 생성·호출 간 대기를 포함한 운영 전체 시간이 아니다. 따라서 기본 예산을 유지한 채 전 묶음 완료를 약속할 수 없다. 공유 예산 내 부분 반환을 우선 검증하고, 전체 완료를 원하면 모델/토큰/시간 측정을 근거로 전체 정책을 명시적으로 조정해야 한다. 묶음마다 `caller.budget()`를 새로 만드는 우회는 금지한다.

503/502/504 재시도·Retry-After·rate gate·토큰 예약·취소는 `GeminiCaller.callWithLessons/call`에 맡긴다. 직접 HTTP 호출을 추가하거나 실패한 묶음만 무제한 재시도하지 않는다. `requesting`, `rate_wait`, `retry_wait`는 기존 `input.progress()`로 전달하고 연구 observer는 호출·원응답·검증 결과·미검토·사용량을 남긴다. 요청 설정도 비교한다. 현재 `ContextGuardReviewer.request`는 `gemini-3`만 HIGH를 지정하며 연구 Hydrogen MEDIUM과 동일하지 않으므로 운영에서도 같은 결과/속도를 가정하면 안 된다.

기존 스트리밍은 `GeminiNarrativeReader.java:107`에서 `NarrativeDraftText.extract`를 통해 해설 초안을 보내고, `AnalysisService.StreamFrame(job,preview,draft)` 및 `AnalysisController /{id}/events`로 전달한다. Context Guard 검토에는 현재 draft callback이 없으며, `OriginalContentAnalysis.java:47`의 ready preview도 guard 검토가 끝난 뒤다. 새 graph JSON을 이 해설 스트림에 흘리면 안 된다. 기존 해설 스트림·실패 시 draft 초기화·최종 결과 전달을 보존한다. 카드의 묶음별 실시간 표시가 필요하면 별도 선택 필드와 프론트 수신 검증이 필요한 다음 단계이며 최소 연결 작업에 이미 구현됐다고 주장하지 않는다.

활성화 전 검증: 실제 설정 계정·키·모델 보존, 전체 실제 payload의 원문/101예시 무누락, 503 후 성공, 예산 종료·취소·잘못된 한 묶음에서 정상 결과 보존, 입력 변경 체크포인트 거부, 카드 24개 경계, 빈 graph/미검토가 모두 안전한 완료로 보이지 않음, 기존 API 검증·SSE·부분 결과 동작. 이후 개발 회귀와 수정에 쓰지 않은 새 글을 분리해 의미 품질·최초 초안 시간·카드 도달 시간·전체 지연·토큰 사용을 측정한다.

## 남는 한계

B831에서 필수 연결 4/4 도달은 기존 단일 최종 출력보다 낫지만, section30의 목록 배타화와 section38의 무조건적인 Jetpack 제목 등 실제 문구 오류가 남아 있다. 운영 연결만으로 고쳐지지 않는다. B834의 제목·범위 오답 회귀 통과, 새 문서 검증, graph 밖 관계의 누락 상태를 분리해 보고해야 한다. 인용 주소 검증이나 38개 제안 처리 완료는 의미 정확성·원문 전수 검토의 증거가 아니다.
