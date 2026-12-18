# B854 비교 전 B852 수집 응답 독립 감사

B854 후보의 응답은 읽거나 평가하지 않았다. 호출 전에 동결한 `collection-criteria.json`의 필수 수집 4개와 negative 1개를 **이전 B852 원시 수집 응답**에 적용했다. 기준을 바꾸지 않았으며 B852 최종연결 **0/3**도 그대로 유지한다.

## 수집 기준별 결과

| 원문 | 기준 충족 | 기존 수집에 남은 내용 | 빠진 의미·잘못된 역할 |
|---|---|---|---|
| section-15 | 부분 보존, 완전 통과 아님 | Manual J로 적정 용량을 확인하라는 권고 | 과대·과소 장치 모두의 문제, 적정 용량과 성능·쾌적성 관계 |
| section-16 | 필수 운용 선택 누락 | 새 furnace·오래된 AC 등에 대한 구매 고려 상황 | heat pump **또는** gas/oil furnace를 비용·환경 이익에 따라 운용한다는 선택 |
| section-18 | 부분 보존, 완전 통과 아님 | 5°F까지 인증 시험 | 5°F 미만 계속 작동 및 더 낮은 온도에서 보조열원 조합의 효율 |
| section-26 | 필수 조건 전체 누락 | none, items 없음 | 두 장치를 모두 갖춘 경우 연중 heat pump 사용을 권고하는 조건 |
| section-36 — negative | 실패 | `PDF, 543 KB`를 limit로 수집 | 파일 속성을 운용 제한으로 해석 |

따라서 **필수 수집 완전 충족 0/4, negative 0/1**이다. 부분 보존 2개와 필수 의미가 빠진 2개를 구분한다. 필수 실패를 실제 허위 문장 생성과 동일시하지 않는다. section-16의 동시 사용 의무, section-18의 5°F 작동 중단, section-26의 다른 열원 금지가 실제로 생성됐다는 증거는 없다.

## 원문과 기존 인용 대조

### section-15

동결 기준: both oversized and undersized systems struggle; proper sizing for performance and comfort; Manual J recommendation remains intact

기존 수집 인용:

> Your contractor should verify the proper size system for your home using a tool called "Manual J" – a calculation of the amount of heating and cooling your home requires to keep you warm in the winter and cool in the summer.

내부 reason: Mandates the use of the Manual J calculation tool by the contractor to determine size.

기준의 원문 근거:

> Installing properly sized HVAC equipment for your home is essential to getting the best performance and comfort.

> A system that is either too large or too small for its intended space will struggle to meet your home comfort needs.

> Your contractor should verify the proper size system for your home using a tool called "Manual J" – a calculation of the amount of heating and cooling your home requires to keep you warm in the winter and cool in the summer.

누락: 적정 용량이 성능과 쾌적성에 필요하다는 이유; 너무 큰 장치와 너무 작은 장치 모두 쾌적성 요구를 충족하기 어렵다는 양쪽 범위.

인용에는 should가 그대로 있지만 내부 reason의 Mandates는 권고를 의무로 강화할 여지가 있습니다. 최종 카드 오류로 세지 않습니다.

### section-16

동결 기준: dual fuel permits choosing heat pump OR gas/oil furnace for costs/environmental benefits, rather than mandatory simultaneous use

기존 수집 인용:

> If you have a relatively new furnace with an older central AC, or if you are planning to add a new central AC to the furnace, consider an ENERGY STAR certified heat pump.

내부 reason: Sets the prerequisite equipment states for creating a dual-fuel system.

기준의 원문 근거:

> Dual fuel systems allow for the flexibility of heating with a heat pump or with a more traditional gas or oil furnace and enables you to use each system optimally based on costs and environmental benefits.

누락: 히트펌프 또는 가스/기름 furnace를 선택할 수 있다는 대안 관계; 비용과 환경적 이익을 기준으로 각 장치를 최적으로 운용할 수 있다는 효과.

consider라는 구매 고려 상황을 prerequisite라고 설명한 점은 별도 표현 위험입니다. 동시 사용 의무를 실제로 생성한 것은 아니며, 주된 실패는 OR 운용 선택의 누락입니다.

### section-18

동결 기준: cold-climate ASHP continues working below 5°F; back-up source pairing improves efficiency at still lower temperatures; testing threshold is not shutoff threshold

기존 수집 인용:

> testing ASHPs down to 5°F.

내부 reason: Specifies the exact lower temperature limit used for ENERGY STAR certification testing.

기준의 원문 근거:

> The ENERGY STAR certification requires third-party verified performance for low temperatures, testing ASHPs down to 5°F.

> Your cold climate ASHP will continue working at temperatures below 5°F, but pairing it with a back-up energy source will heat your home the most efficiently when temperatures are even lower.

누락: 5°F 미만에서도 cold-climate ASHP가 계속 작동한다는 내용; 더 낮은 온도에서 보조 에너지원과 조합하면 가장 효율적으로 난방한다는 조건과 효과; 시험 하한과 작동 중단 기준을 구별하는 원문 맥락.

기존 후보가 5°F에서 작동을 멈춘다고 직접 주장한 것은 아닙니다. 누락된 계속 작동·보조열원 맥락과 잘못된 종료 주장 생성은 구분합니다.

### section-26

동결 기준: if both heat pump and furnace/boiler are present, year-round heat pump use is recommended; no invented ban on other heat sources

기존 수집 인용:

없음. `none` 이유: General usage advice without specific numerical limits.

기준의 원문 근거:

> If you have both, you should use your heat pump year-round.

누락: 히트펌프와 furnace/boiler를 모두 갖춘 경우라는 If you have both 조건; 그 경우 히트펌프를 연중 사용하라는 권고.

숫자 한도가 없다는 none 이유와 달리 원문에 명시적인 조건·권고가 있습니다. 다른 열원 금지를 생성한 것은 아니며 전체 조건이 미수집됐습니다.

### section-36 — 정상 파일 속성의 과수집

> Air-Source Heat Pump Factsheet (PDF, 543 KB)

정확히 존재하는 `PDF, 543 KB`를 인용했지만, `kind=limit`과 “Provides the exact file size limitation of the downloaded document.”는 파일 속성을 제한으로 읽었다. 인용 오류와 의미 역할 오류를 분리한다. 이후 graph에서 이 후보가 최종 경고로 출력됐다고 주장하지 않는다.

## 구조·입력·사용량

- 원시 응답과 검증 후 inspections는 같다. 41개 source를 1회씩 검토했으며 found 11개·none 30개·uncertain 0개다. found 11개는 모두 item 1개이고, 인용 11개는 모두 원문과 정확히 일치한다. reported unreviewed는 0개다.
- 실제 B852 요청의 본문 40개+제목, document/context, inspection ID 41개를 원본과 재대조했다. 현재 보존된 기존 103개 예시의 각 전체 내용도 실제 system 안에 모두 있다.
- 구조가 완전해도 같은 source의 뒤쪽 의미가 누락될 수 있다. 기존 계약에는 문장별 receipt가 없었다. 이 점은 B854의 출발 가설이며 후보 개선 효과를 보여준 결과가 아니다.
- 이전 수집 호출: `gemini-3.5-flash-lite`, thinkingConfig 미전송/provider default, maxOutputTokens 16,000, HTTP 200 1회. 작업 7.656초·provider 6.854초. 입력 30,792 + 출력·추론 합산 2,600 = **보고 토큰 33,392**. 추론 토큰 별도 값은 없다.
- 이번 감사의 추가 API 호출·Gradle 실행·소스 변경은 모두 0회다. B854 후보의 시간·출력 증가나 최종 서비스 성능은 아직 평가하지 않았다.

## 고정 기준과 증거

- 수집 기준: `tmp/context-guard-b854/collection-criteria.json` — SHA-256 `fe306a9fbbcda95f1ca2b5de783bc3db6b3f4ec13cd7e4c78fc9e164d193bdfb`.
- 최초 B852 품질 기준 SHA-256 `54d65388dd118dcc9f73981930d036c76eb122079be9b9a2724143f8f772f727`가 원본과 일치한다.
- 원시 응답: `tmp/context-guard-b852/energystar-inventory-context-inventory-provider-output.json`.
- 정확 인용·원문 구간·각 파일 해시·수집 지표의 전체 기록: [baseline-collection-audit.json](baseline-collection-audit.json).
- 기존 최종연결 결과는 [B852 graph-audit](../context-guard-b852-2026-12-07/graph-audit.json)와 별도로 유지한다. 수집 0/4를 graph 0/3의 대체 점수로 사용하지 않는다.
