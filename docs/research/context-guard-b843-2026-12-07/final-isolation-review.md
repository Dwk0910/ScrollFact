# B843 조건 수집 격리 수정 — 독립 정적 재검토

이전에 보고한 두 격리 누락은 현재 코드에서 해결됐다. 이 두 수정 범위에서 추가로 보고할 실질 문제를 발견하지 못했다. 테스트 파일의 구성은 읽었지만, 이번 감사에서 테스트·Gradle·API·브라우저를 실행하지 않았다. 전체 테스트 통과 여부는 별도 실행 기록을 따른다.

## 중복 행의 실제 인용 출처 재검토

`ContextInventoryIsolation.checked`는 중복 sourceId 행을 계속 거절하면서도, 건너뛰기 전에 `noteMisattributedQuotes`를 호출한다. unknown/unrequested/잘못된 형식의 sourceId와 일반 인용 검증 실패도 같은 진단을 거친다. 따라서 중복된 a 행의 인용이 실제 c 원문이고 c가 none이면 c가 uncertain으로 재개 대상에 포함된다.

정확히 일치한 다른 출처 ID는 진단·보류 용도다. 인용을 다른 출처의 후보로 이동하거나 새 found 후보로 승격하지 않는다. 독립적으로 정확한 found 영수증은 보존한다. Collector는 같은 진단으로 이전 배치나 checkpoint의 none만 다시 uncertain으로 바꾸며 저장된 checkpoint 객체는 수정하지 않는다.

회귀 구성은 중복 행+다른 출처 none, unknown/unrequested+다른 출처 none, 이전 checkpoint의 none 재개를 다룬다. 특히 `unrequestedCrossSourceQuoteReopensPreviouslyCollectedNegativeReceipt`는 기존 정상 a 후보와 checkpoint 원본을 보존하면서 c를 미검토로 되돌리는 조건을 확인한다.

## 잘못된 행과 정상 형제 보존

중복 수집 단계는 object 행만 세며 null·문자열·숫자·배열 형태의 개별 행 때문에 전체 shape 예외를 던지지 않는다. 해당 행은 `inspection_shape` 이슈로 기록되고 정상 형제는 계속 검증된다. 주소가 없는 행에 해당할 수 있는 누락 source는 마지막 검증에서 pending으로 남는다.

최상위 envelope 자체의 오류·완성되지 않은 JSON에 대한 전체 거절은 유지한다. `malformedIndividualRowsPreserveValidSiblingsAndLeaveMissingSourcesPending`는 네 종류의 잘못된 행과 정상 후보 보존·누락 b의 미검토 유지·오류 위치를 함께 검증하도록 작성됐다.

## 검토 범위

이는 오류 격리와 재개 대상 보존의 정적 검토다. 조건 수집의 의미 정확성이나 새 글 전체 누락 방지를 입증하지 않는다. 새 definitionLists 기능은 이 검토 대상에 포함하지 않았다. 코드 수정은 하지 않았다.

검토 UTC: 2026-12-06T18:54:09.899980+00:00

파일 SHA-256:

- `backend/ScrollFact/src/main/java/org/onamhs/scrollfact/analysis/ContextInventoryIsolation.java`: `9642d66ca8d7f4bd5df7ac9f03e8cc0be3c246b4443c02e9f695296ee9e6016e`
- `backend/ScrollFact/src/main/java/org/onamhs/scrollfact/analysis/ContextGuardInventoryCollector.java`: `a606a2969ca2f0e40427c7a274a582e3cdf9de94232bac8412196a4a64354675`
- `backend/ScrollFact/src/test/java/org/onamhs/scrollfact/analysis/ContextInventoryIsolationTest.java`: `67060d69ad995560e711b893854842fc530987f97ac26770eaa7335832f49690`
