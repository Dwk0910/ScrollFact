# B853 세 결함 수정 독립 재검토

검토 범위는 앞서 보고한 세 결함의 수정 경로와 관련 회귀 코드다. 앱 코드 변경·Gradle·API 호출은 하지 않았다. 코드 정적 추적과 테스트 소스 읽기를 수행했으며, 실행 결과는 루트가 저장한 [집중 검사](focused-checks.json) 95개 실패 0·[전체 검사](backend-checks.json) 1005개 중 988개 통과/17개 skip, bootJar 통과를 확인한 것이다. 이 감사자가 검사를 재실행한 것으로 표기하지 않는다.

## 수정 확인

1. **식별 가능한 이전 receipt의 재수집 정체**: `mergeReviewedBatch`는 새 batch에서 재검증된 `represented_by_candidate` ID만 사용해 이전 uncertain/잘못된 인용/범위 밖 receipt를 대체한다. 새 batch에 uncertain 또는 잘못된 receipt가 함께 있으면 represented 상태가 아니므로 이를 임의 해소하지 않는다. 기존 유효 no_qualification은 빈 receipt로 철회하지 않는다. 관련 재개 회귀가 이 흐름을 포함한다.
2. **최신 source uncertain 유실**: Collector가 과거 found 후보를 보존하면서 현재 source 응답을 `latestInspection`으로 유지한다. Inventory.validate는 네 필드 정확 집합·동일 source·일반 인용/상태 계약을 재검증하고 nested latestInspection을 거부한다. 최신 uncertain은 원본 후보와 별도로 unreviewedSourceIds에 남는다. Checkpoint/ConditionReview의 원본 inspections 전달과 Linker의 collected unreviewedSourceIds 초기화가 이를 후속 단계에도 전달한다.
3. **marker+공백 인용 우회**: 긴 원문의 marker 바깥에 Unicode whitespace/space 이외의 문자가 있어야 하므로 ASCII 공백·탭·개행·NBSP·thin space만 덧붙인 인용은 거부된다. 이는 공백 우회 수정이며 설명의 의미 정확성이나 충분한 문맥을 보증하지는 않는다.

## 남은 재개 경로 — 미확인 ID receipt

`mergeReviewedBatch`의 제거 조건은 실제 signal ID와의 일치다. 이전 receipt가 `signalId="invented"` 또는 식별자 없는 값이면, 새 정상 후보가 실제 표식을 정확히 포함해도 그 이전 행은 kept에 남는다. `checkedReviews`는 이 행을 unidentified로 보고 별도 valid receipt가 없는 실제 signal을 invalid로 만들므로 미검토가 계속된다.

재현 준비는 신규 `resumedValidCandidateCanFinishOlderUncertainInvalidAndOutOfScopeSignalReviews`의 prior 목록에 `review(input,"s0","no_qualification").put("signalId","invented")`를 추가하는 것이다. 이전 found는 표식을 빠뜨린 인용, 새 found는 표식이 있는 정확 인용, 새 signalReviews는 빈 배열로 둔다. 정상 candidate는 유지되지만 unreviewedSignalIds가 비워지지 않는 흐름이다. 식별 불능/null receipt도 같은 문제다. 이 변형은 정적 검토 결과이며 본 감사에서 테스트를 실행하지 않았다.

미확인 이전 receipt를 유효한 의미 판단으로 승인해서는 안 된다. 재수집 범위를 확인한 후 과거 오류를 진단 기록으로 보존하면서 현재 pending에 계속 영향을 주는지 구분할 필요가 있다. 새 응답 자체의 미확인 receipt를 무시하라는 제안은 아니다.

## 검토 시점 파일

검토 시점 UTC: 2026-12-06T20:39:38.040479+00:00

| 파일 | SHA-256 |
| --- | --- |
| ContextGuardSourceSignals.java | `02107e702bf05246cb09027ad8076fc020687d9ba6d57286dad0efbf2a0b8c9e` |
| ContextGuardInventoryCollector.java | `283920a46b0f2039701dc0b62d2fa33c7011d4967606a27dc7ef75911e2c8d1b` |
| ContextGuardConditionInventory.java | `00283b849cddeaf1d762b5819532e25416592068ad244ca02b4ae6def52e9de3` |
| ContextGuardConditionLinker.java | `449997ae07ef7838117dee12e21195a97de7cbe4f2c866a25d999cdc5ec2b2a1` |
