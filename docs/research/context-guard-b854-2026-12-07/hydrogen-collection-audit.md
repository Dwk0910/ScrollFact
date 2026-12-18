# B854 — Hydrogen 동일 요청 비교의 별도 감사

**HTTP 200·완결 JSON·STOP이지만 유효한 수집 결과 생성은 실패했다.** 요청한 41개 source 중 22개만 돌아왔고, 마지막 `section-21`은 `status=none`인데 item 1개가 있어 기존 엄격 검증이 실패했다. 반환된 일부 구간의 내용 회복을 전체 성공과 구분한다.

## 전송 성공과 수집 계약 실패

- 요청 범위: 본문 40개+제목 1개, 문장 구간 74개.
- 실제 반환: `$title`과 section-1~21, source 22개·statement receipt 52개·raw item 28개.
- 누락: **section-22~40의 19개 source**, 그 안의 문장 구간 **22개**. 필수 section-26과 negative section-36도 없다.
- 받은 28개 quote는 모두 해당 원문의 정확 인용이다. 받은 52개 receipt의 ID·index·구절 겹침은 유효하지만, 부모 source-21의 none/items 불일치를 해소하지 않는다.
- 구체적 계약 오류: `/inspections/21/items`에 1개 item이 있고 `section-21:s2`도 found인데 부모 `status`는 none이다. 실제 오류는 `ReaderValidationFailure / CONTEXT_CONDITION_INVENTORY / items`이며, 유효한 context-report는 생성되지 않았다.
- STOP과 완결 JSON은 확인됐고 MAX_TOKENS 종료는 보고되지 않았다. 왜 section-21 뒤에서 생성을 멈췄는지는 현재 기록으로 알 수 없다. 내부 추론이나 모델의 의도를 추정하지 않는다.

누락 행을 빈 items/none으로 보충하지 않았다. 정상적으로 받은 인용을 사람이 진단할 수 있다는 것과 운영 validator가 결과를 승인했다는 것은 다르다.

## 동결 기준에 대한 raw 의미 관측

| 기준 | 반환된 원문 의미 | 판정 범위 |
|---|---|---|
| section-15 | 적정 용량→성능·쾌적성, 과대·과소, Manual J 모두 정확 인용 | raw 의미 회복 관측. Lite에서 빠진 첫 문장이 포함됨 |
| section-16 | 구매 상황·추가 비용·OR 운용 선택/비용·환경 이익 | raw 의미 회복 관측. Lite의 운용 선택 누락이 이 응답에서는 해결됨 |
| section-18 | 인증 시험, 계속 작동, 더 낮은 기온의 보조열원·최적 효율 | raw 의미 보존 관측 |
| section-26 | 행이 없음 | 미검토. none나 의미 오답으로 임의 보충하지 않음 |
| section-36 — negative | 행이 없음 | 미검토. 정상 억제 통과로 세지 않음 |

따라서 **필수 3개의 의미가 raw에 관측됐고 나머지 1개는 미검토**다. negative는 통과 0·관측된 과수집 실패 0·미검토 1이다. 전체 inventory는 계약 실패이므로 3개 raw 관측을 유효한 서비스 결과나 최종 안내 성공으로 세지 않는다.

### 새로 회복된 운용 선택 인용

> Dual fuel systems allow for the flexibility of heating with a heat pump or with a more traditional gas or oil furnace and enables you to use each system optimally based on costs and environmental benefits.

### 생성 reason의 별도 한계

- 15의 Manual J reason에는 “사용해야 할”과 “권고”가 함께 있다. 권고 인용은 정확하며 법적 의무를 만들었다고 과장하지 않는다.
- 17은 인증 cold-climate ASHP를 선택하면 기대 성능을 신뢰할 수 있다는 말을 “기대 성능을 충족하려면 선택해야”라고 써 충분조건을 필요조건처럼 읽게 할 위험이 있다.
- 18은 Lite가 잃었던 “가장 효율적으로”를 보존한다. 다만 “결합이 필요”라는 표현은 조합 안내를 필수 전제로 읽게 할 수 있다. 일반 효율 자체가 불가능하다는 Lite의 강화와 동일하게 세지 않는다.
- 20의 여러 주택 개선 설명을 복합 개선 조건으로 수집했다. 여섯 가지 모두를 해야만 절감된다는 안내로 발전시키면 잘못이나, 현재 raw가 “모두 필수”라고 직접 단정한 것은 아니다.
- 동결 점수 외에는 3의 up to three times, 2의 typical/around/almost half도 수집했다. 이를 새 필수 통과 항목으로 추가하지 않는다.

## 실제 요청과 실행 조건

두 모델의 **저장된 실제 요청 파일은 바이트까지 동일**하다. 실제 request SHA-256도 둘 다 `958226acdb1bcd874dae29fe34533f79348255d53edaf5eb0c6571738bd42e92`다. 전체 원문/context·103개 예시·74개 문장 구간·스키마가 동일하고 thinkingConfig는 모두 미전송, maxOutputTokens는 16,000이다. 모델 선택은 endpoint 바깥의 호출 설정에서 달라진다.

다만 실행 허용 시간은 다르다. Lite는 시도당 45초/작업 90초, Hydrogen은 시도당 90초/작업 180초다. 둘 다 최대 HTTP 2회 설정에서 실제 1회만 호출했다. 이번 Hydrogen은 45초를 넘겼으므로 같은 마감시간 아래의 성공률 비교라고 말할 수 없다. provider default는 모델별로 다를 수 있으므로 미전송 설정이 같다고 동일한 추론량을 뜻하지도 않는다.

## 시간과 사용량

| 지표 | Lite | Hydrogen |
|---|---:|---:|
| 실제 HTTP | 200 1회 | 200 1회 |
| 수집 계약 | 구조 검증 통과, 의미 누락 남음 | 검증 실패 + 19개 source 누락 |
| 전체 작업 | 13.876초 | 53.851초 |
| provider 처리 | 13.016초 | 53.365초 |
| 입력 토큰 | 34,603 | 33,090 |
| candidate 출력 | 6,540 | 3,715 |
| 별도 추론 토큰 | 미보고 | 9,504 |
| 보고 총 토큰 | 41,143 | 46,309 |

Hydrogen은 **33,090 + 3,715 + 9,504 = 46,309**로 합계가 일치한다. 같은 요청의 모델별 보고 입력 토큰이 다르다는 사실을 원문 축소의 증거로 해석하지 않는다. Lite의 추론 미보고를 0으로 취급하지 않는다.

B854 두 작업 합계는 HTTP 200 2회, 수집 계약 통과 1작업·실패 1작업, 보고 토큰 **87,452**다. 단 한 번씩 비교한 결과이며 서비스 성공률·일반성·최종 사용자 품질을 입증하지 않는다.

기준 SHA-256 `fe306a9fbbcda95f1ca2b5de783bc3db6b3f4ec13cd7e4c78fc9e164d193bdfb`는 변경하지 않았다. 이번 감사의 추가 API·Gradle·코드 변경은 0이다. B852 graph 0/3 및 B854 graph/writer 미평가 상태를 그대로 유지한다. [전체 JSON](hydrogen-collection-audit.json), [Lite 감사](candidate-collection-audit.md).
