# B855 — 본문·답글의 역할을 보존하는 대화 범위 연구안

현재 Context Guard는 본문과 제목을 대상으로 한다. B855에서 확보한 질문 본문 15개 구간과 답글 2개를 대화 전체의 관계로 분석하려면 별도 범위 선언이 필요하다. **아래 제안은 미구현 연구안**이며, 기존 API·UI의 대화 분석 지원이나 모델 품질 개선을 의미하지 않는다. 이번 설계 검토에서는 코드 수정·API 호출·Gradle 실행을 하지 않았다.

## 확인한 현재 경계

| 경계 | 현재 구현 | 의미 |
|---|---|---|
| `AnalysisModels.EvaluationInput` | `passages`에 본문·`comment-*`를 함께 담을 수 있다. 작성자는 `DocumentContext.sourceAuthors`, 인용은 `quotations`, 답글 관계는 `commentParents`에 따로 보관한다. | record 자체가 댓글 입력을 금지하는 것은 아니다. |
| `AnalysisService`의 original 경로, 271~276행 | 추출한 본문과 댓글을 합쳐 `EvaluationInput`에 넣는다. | 운영 입력 조립 단계에는 댓글이 존재한다. |
| `OriginalContentAnalysis.analyze`, 37~45행 | `ReadingNarrative.body`로 본문만 고르고, 해당 ID로 context를 필터링해 narrative reader에 넘긴다. | Context Guard가 속한 본문 해설 단계에는 답글과 그 메타데이터가 전달되지 않는다. 댓글 관점 분석은 별도다. |
| `ReadingNarrative.body`, 56행 | `comment-*`, `image-*`를 제외한다. | 본문 읽기 단위·본문 완전성 검증을 위한 기존 경계다. 전역 변경하면 다른 경로까지 영향을 받는다. |
| `ContextGuardQuoteReferences.sources`, 15행 | 제목과 `ReadingNarrative.body`만 주소화한다. | 현재 수집·graph·anchor 단계의 공통 원문 주소에도 댓글이 없다. |
| `ContextGuard.sourceIds` / `read`, 48행 / 272행 | coverage와 카드의 인용 허용 범위 역시 본문·제목이다. | 요청에만 댓글을 덧붙여도 응답 검증이 같은 범위를 보지 못한다. |
| `ContextGuardReviewer.inputBody`, 74행 | passages를 본문·제목으로 만든다. | 한 파일의 필터만 지우는 수정으로는 범위가 일치하지 않는다. |
| 연구 하네스 | `QualityResearchRunnerTest`는 `ResearchPassages.read`로 분리된 comments 배열도 합친다. `ContextGuardPreparationResearchTest`는 현재 `passages`만 읽는다. | 새 연구 범위에서는 준비 요청과 실제 호출 검증이 동일한 조립 규칙을 사용해야 한다. |
| 프론트 `isOriginalResult`, `frontend/src/api/analyze.ts:417` | `validContextGuard`에 `data.passages`만 전달한다. | 댓글 인용·coverage를 기존 결과에 그대로 추가하면 클라이언트 검증에 실패한다. |
| `frontend/src/reader/ContextGuard.tsx` | 위치 이름과 이동은 본문 passages 목록으로 계산한다. | 댓글을 몰래 추가하면 `0문단` 표기·잘못된 이동이 생길 수 있다. |

관련 코드: [입력 모델](../../../backend/ScrollFact/src/main/java/org/onamhs/scrollfact/analysis/AnalysisModels.java), [원문 분석 조정](../../../backend/ScrollFact/src/main/java/org/onamhs/scrollfact/analysis/OriginalContentAnalysis.java), [원문 주소](../../../backend/ScrollFact/src/main/java/org/onamhs/scrollfact/analysis/ContextGuardQuoteReferences.java), [본문/댓글 연구 입력](../../../backend/ScrollFact/src/test/java/org/onamhs/scrollfact/analysis/ResearchPassages.java).

## B855 입력에서 실제로 알 수 있는 것

`tmp/context-guard-b855/r2-case-original-new-julia-discourse-environment.json`에는 본문 15개와 `comment-1`, `comment-2`가 따로 있다. 원래 ID·선택자·텍스트를 유지하면 본문+답글 17개, 제목 포함 주소 18개다.

- 본문 sourceAuthors는 `danielsoutar`, `comment-1`은 `ffevotte`, `comment-2`는 `mkitti`다.
- `comment-1` 안의 인용 영역 5개가 `quotations`에 보존되어 있다. 인용을 담은 게시물의 작성자와 인용된 발언의 화자는 같은 정보가 아니다.
- 현재 context에는 `commentParents`, 인용별 작성자, accepted-answer 역할이 없다. 평가용 기준 파일에 해당 정보가 있어도 모델 입력으로 복사하지 않는다. 필요한 경우 실제 DOM에서 일반적으로 추출하고 출처를 별도로 확인해야 한다.
- 답글 길이는 각각 2,961자와 1,073자다. 긴 답글을 잘라 맞추거나 본문 ID로 재명명하지 않는다. 정확 구절 참조는 기존 기계적 quoteParts를 사용할 수 있다.

따라서 답글 소유자는 알려져 있어도, 그 안에 인용된 모든 문장을 그 답변자의 동의·주장으로 취급하면 안 된다. 인용 화자나 답글 대상이 확인되지 않은 부분은 unknown으로 남긴다. 같은 단어·작성자 이름·게시 순서만으로 반박 관계를 생성하지 않는다.

## 최소 연구 단계 — 미구현

1. **명시한 대화 범위와 원문 목록을 만든다.** 연구 case에 `contextScope: "conversation-v1"` 같은 엄격한 opt-in 값을 두고, 별도 adapter가 `ResearchPassages.read`로 본문·댓글을 읽는다. 원문 ID, selector, text, 작성자, 본문/답글 구분, 확인된 인용 영역을 보존한 source registry를 사용한다. 댓글을 `discussion-*`나 본문 ID로 바꿔 현재 필터를 우회하지 않는다. 기본 범위는 현재 body-only 그대로 둔다.

2. **요청과 복원이 같은 범위를 사용하게 한다.** 연구의 수집→연결 요청과 검증은 위 registry를 함께 참조한다. 기존 `ContextGuardQuoteReferences.restoreQuote(reference, map)`의 정확 구절 복원은 재사용할 수 있지만, 본문만 허용하는 `sources(input)`, `ContextGuard.read/reviewed`로 대화 결과를 검증했다고 주장하면 안 된다. coverage의 누락 기준도 제목·본문·선택된 답글 전체여야 한다. scope 식별자, 원문 ID·텍스트, 작성자·인용 context를 결과와 재개 기록의 fingerprint에 함께 묶는다.

3. **처음에는 연구 JSON으로만 평가한다.** 전체 원문과 기존 필수 예시를 유지하고, 실제 답글의 설명·주의를 질문 위치에서 찾아 읽게 하는 관계를 평가한다. 별도 질문자·답변자의 표현을 원저자의 사실 조건이나 검증된 정정으로 승격하지 않는다. 기존 `attribution`, `scope`, `condition` 같은 안내 범주를 사용할 수 있으며, 질문/해명을 강제로 모순·오류 경고로 만들 필요는 없다. 연구 결과를 현재 API의 `contextGuard`에 넣거나 UI에서 서비스 결과로 표시하지 않는다.

이는 B832에서 확인한 대화 범위 불일치를 해결하기 위한 후속안이다. 새 의미 판정 알고리즘이나 실패를 해결한 결과가 아니다. [B832 기록](../context-guard-b832-2026-12-07/README.md)의 최초 추출·범위 관측은 그대로 유지한다.

## 서비스에 옮길 때의 경계 — 후속 작업

연구가 유효할 경우 `ContextGuardSourceScope` 같은 공통 범위 객체를 검토할 수 있다. 기본 body-only 동작은 유지하며, 원문 주소·sourceIds·카드 검증·reviewer 입력·inventory/graph/anchor가 동일한 명시 범위를 받게 한다. 파일마다 댓글 제외 조건을 따로 고치는 방식은 피한다.

`OriginalContentAnalysis`의 본문 해설과 readingUnits는 계속 본문만 대상으로 두고, **별도 Context Guard 검토에 원래 전체 입력을 제공하는 지점**을 만드는 것이 경계를 보존하는 방법이다. 이때 공유 caller의 예산·503 재시도·취소·진행 이벤트를 그대로 사용해야 한다. 새 대화 검토를 본문 완료 이벤트와 혼합하지 않도록 snapshot·작업·scope를 함께 검사한다.

API/UI 반영은 별도 단계다. 응답 검증에 명시 scope와 원문 registry가 필요하고, UI는 본문 문단과 답글 작성자·원문 위치를 구분해야 한다. 기존 본문 coverage 검사나 댓글 위치 이동을 조용히 느슨하게 만들어서는 안 된다. 질문·답변을 함께 읽을 수 있다는 제품 기능과 본문 요약·의견 분포 분석은 서로 다른 범위다.

## 최소 검증 항목

- 옵션 부재/기본 body-only의 요청·검증·기존 UI 동작은 바뀌지 않는다.
- 대화 범위는 본문과 댓글을 원래 ID로 보존한다. 중복·상충·미지 ID는 거부하며 다른 source로 자동 재배정하지 않는다.
- 댓글 소유자와 중첩 인용 화자를 분리한다. 출처에 없는 화자·답글 대상·accepted 역할은 생성하지 않는다.
- 긴 답글은 무손실 원문으로 전달하고, 복원한 구절이 해당 source의 정확 위치와 일치해야 한다.
- scope가 달라지거나 답글 텍스트·작성자·인용 구조가 바뀌면 이전 checkpoint/graph를 재사용할 수 없다.
- 답글 검토가 빠지면 전체 대화 completed가 될 수 없다. 구조적 검토 완료도 의미 정확성을 보증하지 않는다.
- 연구 결과의 실제 관계 품질은 B855 동결 기준으로 별도 평가한다. 현재 범위 불일치를 추출 누락이나 모델의 의미 판단 실패로 소급 계산하지 않는다.

이 계획을 구현하거나 해당 글을 개발에 사용하면 이후 재평가는 개발 회귀로 기록한다. 최초 추출 관측과 처음 보는 자료의 품질 평가는 구분한다.
