# Context Guard 조건 후보 기록

서버 코드의 응답 계약이다. B840까지의 수집·원문 검증 경로는 로컬 서버에 반영됐으며, 실제 실행 버전은 `docs/ai/HANDOFF.md`의 최신 기록을 확인한다. 아래 B808–B824의 미배포 표시는 당시 상태를 보존한 기록이다.

## B853: 표식별 명시적 검토 기록 (후보, 실행 서버 미반영)

표식이 포함된 요청에는 `signalReviews` 계약을 추가했다. 각 항목의 필드는 `signalId`, `sourceId`, `quote`, `disposition` (`no_qualification` 또는 `uncertain`), `reason`이다. `quote`는 표식 한 글자가 아니라 해당 위치를 포함하는 정확한 원문 문맥이다. 원문이 1,200 UTF-16자 이내면 전체를, 길면 1,200자 이내의 유일한 구간을 인용해야 한다.

검사에 통과한 `no_qualification`은 `sourceSignals.status: reviewed_no_qualification`으로 기록한다. 이는 모델이 해당 표식을 조건이 아닌 용례로 검토했다는 뜻이며, 사실 검증이나 누락 없음의 보증이 아니다. `sourceSignals.review`에는 검토 내용과 `provenance: model_signal_review`, `semanticValidated: false`가 붙는다. 후보가 표식을 포함하더라도 명시적인 `uncertain`이나 잘못된 검토가 있으면 해당 표식은 미검토로 남는다. 기존 수집 후보는 삭제하지 않는다.

누락·중복·잘못된 출처·문맥 인용은 `signalReviewIssues`에 위치와 이유를 남긴다. 요청하지 않은 범위의 검토가 여러 묶음을 합친 뒤 승인되는 것을 막는다. 원래의 `signalReviews`는 진단용으로 보존하므로 잘못된 형식도 들어 있을 수 있다. 화면에서는 원시 기록을 확정 결과처럼 사용하지 않는다. source 자체의 `uncertain`이나 미검토 상태를 표식 검토 하나로 지우지도 않는다.

식별할 수 없는 검토는 최초 요청에서 영향을 받은 표식 ID별 `rejectedReceipt` 기록으로 보존한다. `provenance: server_unidentified_review_scope_v1`과 `original`은 서버가 거절 범위와 원래 값을 보존하기 위한 정보이며, 원문 저자나 모델의 새 판단이 아니다. 다른 묶음에 미검토 영향을 퍼뜨리지 않고, 해당 범위의 정상 재검토로 활성 거절 기록을 해소할 수 있다. 표식이 없는 글에서는 새 표식을 만들지 않는다.

재개가 이전 후보를 유지하면서 새로 `uncertain`을 반환하면, 누적 `found` 행에 `latestInspection`으로 최신 원시 검사행을 보존한다. 동일 source의 status·인용을 다시 검사하며, 최신 불확실성이 이전 found에 가려 완료로 바뀌지 않는다. 이 필드는 서버가 누적 검토를 보존하는 기록이지 모델에게 요청하는 새 판단이나 외부 근거가 아니다. 반대로 새 검토가 표식을 정확하게 수집했다면 이전의 잘못된 표식 검토만으로 영구 미검토 상태에 묶이지 않는다.

체크포인트·명시적 재개·후속 관계 검토에서도 원문과 다시 대조한다. 추가 자동 호출, 카드 생성, 신뢰도 색상 변경은 없다. 아래 B851의 별도 검토 계약 부재는 당시 한계이며 B853에서 이 계약을 추가했다.

## B851: 원문 표식의 수집 누락 기록

원문의 `±`, `plus or minus`, `오차 범위`처럼 명시된 표식은 `sourceSignals`로 별도 기록한다. 숫자·날짜·일반적인 범위 표현 전체를 판정하는 기능이 아니다. 규칙이 지원하지 않는 표현은 기존 AI 수집에 맡겨지므로 표식이 없다고 조건이 없다는 뜻은 아니다.

각 항목은 `id`, `sourceId`, `quote`, `start`, `end`, `ruleVersion`, `provenance: source_literal_signal`, `semanticValidated: false`, `status`, `representedCandidateIds`를 가진다. `quote`는 표식 자체이며 원문 전체 조건을 인용한 것이 아니다. `start`/`end`는 해당 source 텍스트에서의 UTF-16 위치로 `[start, end)`다. 임의 번역·수치 정규화·다른 원문으로의 이동은 하지 않는다.

- `unreviewed`: 모델의 수집 후보에서 해당 위치를 확인하지 못했다. `unreviewedSignalIds`, `unreviewedSignalSourceIds` 및 기존 `unreviewedSourceIds`에 남는다.
- `represented_by_candidate`: 동일 원문에서 위치가 유일한 정확 인용이 표식 전체를 포함한다. 수집됐다는 뜻이며, 의미상 조건인지·다른 주장에 적용되는지·안내가 필요한지는 아직 검증되지 않았다.

표식은 수식이나 용어 설명에도 나타날 수 있다. **표식만으로 카드·노란색 밑줄·신뢰도 판정·관계 연결을 만들지 않는다.** 모델이 `none`으로 응답해도 미수집 표식을 자동으로 지우지 않는다. 현재는 표식별로 ‘조건이 아닌 사용’이라는 판단을 확정하는 별도 응답 계약이 없으므로, 후보에 포함되지 않은 수식 표식도 미검토로 남을 수 있다. 이 상태를 위험 정보로 표시하면 안 된다.

수집 재개와 후속 관계 검토에서는 실제 원문을 기준으로 표식을 재계산한다. 전달된 부가 기록을 삭제하거나 다른 후보를 검토했다는 이유로 미검토 표식을 완료 처리하지 않는다. 자동 추가 호출은 없으며, 명시적인 내부 재개만 해당 구간을 다시 요청한다. 재개할 때 기존 found 후보의 순서·ID·내용을 보존하고 새 정확 구절만 추가한다. 새 none·uncertain 또는 잘못된 응답으로 기존 후보를 삭제하지 않는다. 공개 재개 API·프론트 실행 UI는 이번 변경 범위에 포함되지 않는다. 원문 분석과 외부 근거 검증도 계속 별개다.

## B843: 잘못된 수집 행 격리와 정의 목록 문맥

완전한 JSON 응답 안에서 원문 주소·인용이 맞지 않는 행은 미검토로 남기고 독립적으로 유효한 행은 보존한다. 잘못된 인용을 다른 원문으로 자동 이동하지 않는다. 중복 ID는 어느 한 행도 임의 채택하지 않는다. 잘린 JSON이나 잘못된 최상위 구조는 여전히 전체 실패다.

격리 시 `status: inventory_partial`, `failureCode`, `collectionIssues`가 추가된다. `collectionIssues`의 `sourceId`, `location`(JSON Pointer), `reason`은 오류 위치이며, `matchingOtherSourceIds`는 오연결이 의심되는 원문 위치다. 이 값은 올바른 연결을 확정한 결과가 아니다. 해당 위치를 모델이 `none`으로 처리했다면 재검토 대상으로 남긴다. `unreviewedSourceIds`에 남은 범위를 완료나 문제없음으로 표시하지 않는다. 정상 후보의 정확 인용도 의미상 적용 관계의 검증과는 별개다.

`context.definitionLists`는 원문 HTML의 `dl/dt/dd` 구조를 보존한다. 각 항목은 `id`, `entries: [{termSourceIds, descriptionSourceIds}]`로 구성된다. 여러 용어와 여러 설명이 한 그룹일 수 있다. 원문 구간의 텍스트·ID·순서를 바꾸지 않으며, 원문 작성자가 지정한 용어와 설명의 소속 관계다. AI가 추론한 주장과 조건의 관계로 취급하지 않는다. 정보가 없으면 필드가 생략될 수 있다.

`contextGuard.conditionInventory`는 조건 수집 결과와 아직 해결하지 못한 항목을 담는다. 이전 응답에는 이 필드가 없거나 null일 수 있다. 기존 cards, coverage 필드는 유지한다.

| 필드 | 의미 |
| --- | --- |
| status | `inventory_not_linked_not_quality_proof`: 수집 결과이며 연결 검증이나 의미 완전성 보증이 아니다. `inventory_unavailable`: 수집 실패·불완전 응답 |
| inspections | 구간별 found/none/uncertain 판단 기록. 모델의 판단이지 누락 없음의 보증이 아니다. |
| candidates | id, sourceId, quote, kind, reason. quote는 해당 원문에서 정확히 일치한 구절. reason은 AI의 해석이며 원문 증거로 사용하면 안 된다. |
| unreviewedSourceIds | 수집 단계에서 미검토·불확실한 구간. 수집 전체가 실패하면 모든 원문 ID가 들어간다. |
| unlinkedCandidateIds | 적용 관계가 아직 확인되지 않은 조건 후보. 경고나 오정보 판정이 아니다. |

미검토 원문 또는 미연결 후보가 남으면 상위 contextGuard.status는 partial이다. source 단위 coverage가 모두 reviewed여도 조건 후보별 적용 관계 검토와는 다르다. cards가 비었다고 문제없음으로 표시하지 않는다.

후속 검토는 후보별 resolutions를 반환한다. status는 linked / no_applicable_claim / unresolved이고, targets에는 실제 주장 구절과 대상·시점·범위·행동 비교가 들어간다. no_applicable_claim은 다른 원문을 비교한 consideredClaims가 필요하다. 누락·잘못된 인용·자기 자신과의 연결·유보는 미해결로 유지한다. linked도 해당 주장과 조건의 실제 인용이 최종 카드에 모두 있어야 미연결 목록에서 제외된다. 같은 sourceId만으로는 충분하지 않다.

proposedLinks는 모델이 제안하고 원문/형식 검사를 통과한 관계이며 의미 검증 보증이 아니다. heldLinks는 다른 행동·탐색 문구·판단 불확실 등으로 보류된 관계다. noApplicableClaimCandidateIds 역시 모델의 부정 판단 기록이지 실제 누락 없음의 증명이 아니다. resolutionFailure가 있으면 후보 검토 계약이 잘못되어 기존 미해결 후보를 보존한 것이다.

원문 해설 생성 뒤, 조건 수집→맥락 검토 순서로 기존 호출 예산을 공유한다. 수집 생성 호출이 최대 한 단계 추가되며 503 재시도 역시 같은 전체 예산을 쓴다. 후속 검토 입력에는 모든 후보 ID·원문 인용을 전달하되 생성된 reason은 제외한다. 각 호출의 토큰을 별도로 기록하고 상위 응답은 합산한다.

프론트 디자인은 변경하지 않았다. 외부 근거 사실 확인 단계와도 별개다.

B809: 부정 비교 consideredClaims에는 claimMeaning과 conditionEffectOnClaim을 포함한다. 1200자 이하 비교 원문은 전체 인용해야 한다. 누락하거나 일부만 인용하면 해당 후보는 unresolved로 유지한다. 이 검사는 의미 방향의 정확성을 보장하지 않는다.

## B820 분할 수집 후보 (운영 미배포)

명시적으로 분할 수집을 사용했을 때 중간 실패가 나면 `status: inventory_partial`, `failureCode`가 추가될 수 있습니다. 앞서 유효하게 수집한 `inspections`와 `candidates`는 유지하고, 실패한 묶음 및 아직 요청하지 않은 원문은 `unreviewedSourceIds`에 남습니다. 최종 Context Guard는 미검토가 있으면 `partial`을 유지합니다. `inventory_partial`을 전체 수집 완료로 표시하면 안 됩니다. 기본 경로는 아직 단일 수집 요청입니다.

## B822 내부 재개 정보 (운영 미배포)

수집 결과에 `inputFingerprint`가 추가됩니다. 서버 내부에서 같은 원문·맥락·지침의 저장 결과인지 확인하는 값이며, 프론트엔드는 이를 정확성 점수나 인증값으로 사용하지 않습니다. 재개 경로는 현재 연구 실행기에 연결됐고 공개 API의 재개 기능은 아직 제공하지 않습니다. 수집 미검토가0이어도 관계 검증 완료를 뜻하지 않습니다.

## B824 선택적 개입 화면과 연구 계약

현재 확장 소스는 `originalInterventions(result)`로 실제 카드가 연결한 본문 ID와 문장 범위를 추린다. `SF_WATCH_SECTIONS` 메시지에 선택적으로 `interventions: { paragraphIds: string[], sentences: { sourceId, quote, status }[] }`를 함께 보낸다. 이는 브라우저 내부 메시지이며 공개 백엔드 API가 아니다.

- 필드가 없는 기존 진단 모드는 모든 현재 문단 위치를 강조한다. 필드가 있으면 실제 안내 대상 문단만 강조하고 다른 문단의 스크롤 추적은 유지한다.
- 문장은 해당 원문 내부의 정확하고 유일한 위치가 있을 때만 밑줄로 연결한다. 의미상 유사한 표현을 임의 매칭하지 않는다. 기존 상태 이름과 뜻은 그대로이며 `needs_verification`은 회색 '확인하지 않음'이다.
- Context Guard의 카드가 없는 대목은 조용한 상태로 두고, 전체 해설·원문 대조는 기본적으로 접어 둔다. 연결 안내와 근거 원문 사이로 이동한다.
- `context-connection-graph`는 별도 연구 실행기 전용이다. `proposedLinks`는 검증된 카드가 아니며 공개 응답이나 UI에 바로 표시하지 않는다. 비교에서 의미 품질이 개선되지 않아 운영에 채택하지 않았다.
