# Context Guard 인용 검증 기준 (B707)

`contextGuard.cards[].related`는 비어 있지 않은 원문 인용 목록입니다. 표의 값과 마지막 예외까지 보존하기 위해 과거 최대6개 제한을 제거했습니다. 각 `quote`는 최대1,200자, 한 카드의 related quote 합계는 최대12,000자(서버 Java/브라우저 JavaScript의 UTF-16 길이 기준)입니다. 개수가 많다는 이유로 뒤의 조건을 잘라서는 안 됩니다. 원문 sourceId와 정확한 연속 인용·중복 검사는 그대로 적용합니다. 공개 JSON 필드 변경은 없습니다.

프론트에서 자체6개 제한을 재적용하면 서버가 반환한 유효 표 안내를 거부하게 됩니다. 초과 길이/잘못된 연결은 완료 결과로 조용히 자르지 않습니다. 이 검사는 원문 대응을 확인할 뿐 설명 문장이 의미적으로 맞다는 보증은 아닙니다. `coverage.reviewedSourceIds`도 모델의 검토 기록이며 의미 완전성 점수가 아닙니다.


2026-12-07: `ContextCard.boundary`는 필드를 유지하되 빈 문자열 `""`을 허용합니다. 현재 source-review 생성 요청은 빈 문자열만 요청하며, 적용 조건과 예외는 `explanation` 안에 작성합니다. 클라이언트는 빈 문자열이면 해당 보충 문구 영역을 렌더링하지 않습니다. 과거 저장 결과의 비어 있지 않은 문구는 유지합니다. 누락·null·숫자·공백만 있는 값·350자 초과는 계약 오류입니다. 빈 보충 문구의 허용은 설명의 의미 정확성이나 연결 완전성을 보장하지 않습니다.

2026-12-07 B869: 관계의 인용이 유효해도 관련 source의 검토가 아직 도착하지 않았다면 카드는 보류합니다. 이 경우 `coverage.unreviewedSourceIds`에 미완료를 유지하며 `rejected`에 더하지 않습니다. 후속 검토/보완으로 `rejected`가 줄어드는 것은 정상이며, 프리뷰는 revision·기존 카드·검토 범위를 기준으로 갱신해야 합니다. 거절 수를 누적 시계처럼 사용하면 후속 카드를 놓칩니다. 정확하지 않은 인용은 계속 거절합니다.

2026-12-07 B870: [마감 시점 구현 상태·AI 한계·운영 제한](../../../docs/development/context-guard-service-status.md)을 함께 확인하세요. 모든 source의 검토 기록이 있어도 조건 연결이 미해결이면 전체 상태는 `partial`입니다. 원문 기반 검토를 외부 사실검증 완료로 표시하지 않습니다.


## 2026-12-08 선택적 연결 요청 간소화

현재 Groq ContextGuard 내부 출력은 `cards`와 `reviewedSourceIds`만 요청합니다. `comparisons` 수치 후보 영수증 및 문단별 상세 `inspections`는 요청하지 않습니다. 본문·제목·구조 정보 전체는 그대로 전달합니다. 공개 `contextGuard.cards`/`coverage` 응답 형태는 유지하며, 카드 ID와 빈 `boundary`는 서버에서 구성합니다.

`coverage.method=model_review`는 모델이 검토했다고 응답한 원문 ID 목록입니다. 의미상의 누락이 없다는 증명이 아닙니다. 누락된 ID는 `unreviewedSourceIds`에 표시하며 partial로 유지합니다. 검토 영수증 누락만으로 인용이 유효한 카드를 지우지는 않습니다. 원문 ID·정확한 인용·중복/자기 연결 검증 실패는 차단합니다. 인용 일치만으로 설명의 의미가 맞다는 보장은 없습니다.

SSE의 첫 preview는 원문 목록만 있고 `readingUnits=[]`, `overview=""`, `contextGuard=null`일 수 있습니다. 함께 도착하는 `contextDraft`는 검증 전 공개 해설이며 완료 카드와 구분합니다. 이 초기 preview를 거절하면 전체 맥락보다 빨리 나온 해설 스트림이 사라집니다.

추론 수준은 `SCROLLFACT_CONTEXT_REASONING_EFFORT=low|medium|high`로 설정할 수 있습니다. 현재 기본은 low이며 소규모 medium 비교에서 품질 우위를 확인하지 못했습니다. [Groq 추론 설정 문서](https://console.groq.com/docs/reasoning). 실제 검토 요청은 문서 길이에 따라 출력 예산 2,048~4,096토큰을 사용합니다. 원문 입력을 잘라 맞추지는 않습니다.
