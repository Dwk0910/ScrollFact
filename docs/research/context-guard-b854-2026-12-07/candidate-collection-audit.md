# B854 — 문장별 검토 기록 후보의 실제 수집 감사

동결 기준을 바꾸지 않고 B854 Lite 1회 응답을 검토했다. **필수 원문 수집 완전 충족 2/4, 부분 회복 1/4, 누락 1/4, negative 1/1**이다. B852는 같은 수집 기준에서 0/4·0/1이었다. 정확 인용의 회복과 생성 reason의 뜻 오류를 분리한다. 이후 graph·최종 카드·실서비스 평가는 하지 않았다.

## 동결 기준별 원문 수집

| 구간 | B852 | B854 | 판정 근거 |
|---|---|---|---|
| section-15 | Manual J만 수집 | 과대·과소 + Manual J | 부분 회복. 첫 문장의 적정 용량→best performance 관계는 여전히 s1=none/미수집 |
| section-16 | 구매 고려 상황만 수집 | 같은 첫 문장만 수집 | 실패. heat pump OR gas/oil furnace를 비용·환경 이익에 따라 운용하는 s3=none |
| section-18 | 짧은 5°F 시험 구절 | 시험 문장 전체 + 계속 작동·보조열원 문장 | 원문 수집 통과. 생성 reason의 필요조건 강화는 별도 오류 |
| section-26 | none | If both / year-round should 문장 | 원문 수집 통과. 선행사·의무성에 관한 reason 위험은 별도 |
| section-36 — negative | PDF 543 KB를 limit로 수집 | 리소스로 none | 통과. 파일 속성 과수집이 사라짐 |

### section-15: 회복된 부분과 여전히 빠진 부분

> A system that is either too large or too small for its intended space will struggle to meet your home comfort needs.

과대·과소 양쪽 범위와 쾌적성 문제를 회복했고 Manual J 원문 권고도 보존했다. 그러나 아래 첫 문장은 `none`으로 남았다. 동결 기준의 performance 관계까지 회복됐다고 점수를 높이지 않는다.

> Installing properly sized HVAC equipment for your home is essential to getting the best performance and comfort.

### section-16: receipt가 있어도 남은 의미 누락

> Dual fuel systems allow for the flexibility of heating with a heat pump or with a more traditional gas or oil furnace and enables you to use each system optimally based on costs and environmental benefits.

이 운용 선택 문장은 `section-16:s3=none`이다. 첫 구매·설치 고려 상황을 수집했다는 것과 비용·환경 이익에 따른 OR 운용을 보존했다는 것은 다르다.

### section-18·26: 정확 원문이 새로 수집됨

> Your cold climate ASHP will continue working at temperatures below 5°F, but pairing it with a back-up energy source will heat your home the most efficiently when temperatures are even lower.

> If you have both, you should use your heat pump year-round.

18의 인증 시험 문장도 전체로 수집됐다. 26의 “both”는 같은 원문의 heat pump와 furnace 또는 boiler를 가리키며, 전체 원문은 입력에 그대로 있다. 인용을 원문보다 강하게 고쳐 쓰지는 않았다.

## 생성 reason은 별도로 개선이 필요함

| 구간 | 관측 | 심각도와 범위 |
|---|---|---|
| 18 | “the most efficiently” → “효율적으로 난방하려면 … 결합해야” | 가장 효율적인 조합을 일반 효율의 필수 조건으로 바꾼 관계 강화. 단순 말투 문제가 아님 |
| 15 | “should verify” → “검증해야 하는 조건을 규정” | 한국어 해야가 권고일 수도 있으나 조건·규정으로 명명하면 필수 전제처럼 읽힘 |
| 26 | “should use” → “사용해야 하는 조건”, furnace or boiler → 보일러 | 권고의 의무화·선행사 범위 축소 위험. 다른 열원 금지 문장을 실제 생성한 것은 아님 |
| 13 | furnace → 용광로 | 가정 난방 장치의 잘못된 번역 |
| 16 | furnace → 가스/기름 보일러 | 서로 다른 난방 장치 유형의 혼동 |
| 14 | “a portion” → “일부만” | 가벼운 배타성 위험. 모든 미니 스플릿의 전체 난방을 금지했다고 단정하지 않음 |

정확한 quote는 모두 보존됐지만 reason의 정확성까지 보장하지 않는다. 이 reason이 최종 카드로 표시됐거나 graph에서 사용됐다고 주장하지 않는다. 기존 graph 입력은 수집 reason을 근거로 승격하지 않는 구조다.

## 전체 41개 source와 74개 receipt 감사

- raw와 검증 후 inspections가 동일하다. source 41개는 found 12·none 29·uncertain 0이고, 후보는 16개다. 인용 16개 모두 해당 원문의 유일한 정확 구절이다.
- 실제 전송된 sourceStatements의 74개 UTF-16 구간은 source별 시작·끝이 연속하고 원문을 무손실 복원한다. 응답 74개는 ID 누락·중복·unknown이 없고 found 16·none 58·uncertain 0이다.
- 모든 item index는 같은 source의 유효 범위이며, 인용이 지정한 문장 구간과 공백 외 내용으로 겹친다. 미할당 item·중복 index·모호한 반복 인용도 없다. 따라서 구조상 74/74 완료·미검토 0은 맞다.
- 이는 **검토 기록의 형식이 완전하다는 뜻**이다. 16:s3의 false-none가 남으므로 의미 완전성을 입증하지 않는다. `semanticValidated:false`를 유지한다.
- 동결 점수 외 추가 관측: 3:s2의 **up to three times**, 27의 **furnace/boiler와 다른 효과·away/asleep 상황**, 29의 **auto fan OR 필요한 거리를 충족하는 최저속**은 none으로 남는다. 새 필수 기준으로 소급 추가하지 않는다.
- 추가 수집된 14의 미니 스플릿 정의, 28의 heat/cool 설정 목적·조건은 원문에 있다. 2의 덕트형 설치 설명은 방법에 가깝지만 원문 맥락이 있어 명백한 과수집 실패로 단정하지 않는다. 역사/현 요건 날짜 22·23을 서로 모순이라고 만들지 않았다.
- 나머지 제목·홍보·리소스 안내도 개별 확인했다. 세부 판단은 JSON의 `fullResponseSourceReview` 41행에 있다. 조건 수집이 최종 모든 문장에 개입하라는 뜻은 아니다.

## 실제 입력과 준비 요청 대조

- 실제와 준비 요청의 systemInstruction은 동일하고 user text를 JSON으로 파싱한 전체 payload도 동일하다. 바이트 동일이라고 주장하지 않는다. 실제 전송은 research-stable-v1의 객체 키·schema required 순서 정규화가 적용됐다.
- B852의 본문 40개+제목, ID·원문 순서·document·context·검토 범위를 그대로 보존했다. sourceStatements만 추가됐고, 기존 system 전체가 prefix로 남으며 기존 103개 교육 예시의 각 전체 내용도 일치한다.
- schema 변경은 statementReviews이며 나머지 생성 설정은 같은 값이다. 양쪽 모두 thinkingConfig 미전송/provider default, maxOutputTokens 16,000이다. 원문별 기대 정답이나 동결 기준은 요청에 넣지 않았다.
- B852는 운영 collector 경유, B854는 연구 하네스의 직접 호출이다. 내용·설정 비교와 별개로 직렬화·조정 경로가 완전히 동일한 바이트 대조 실험은 아니며, 단 한 번의 관측으로 인과·재현성을 확정하지 않는다.

## 비용·시간 및 남은 한계

| 보고 지표 | B852 기존 | B854 후보 | 차이 |
|---|---:|---:|---:|
| HTTP | 200 1회 | 200 1회 | 동일 |
| 전체 작업 | 7.656초 | 13.876초 | +6.220초 |
| provider 처리 | 6.854초 | 13.016초 | +6.162초 |
| 입력 토큰 | 30,792 | 34,603 | +3,811 |
| 보고 총 토큰 | 33,392 | 41,143 | +7,751 |

후보의 보고 값은 입력 34,603 + candidate 출력 6,540 = 41,143이다. 기존 출력 2,600은 outputIncludingThoughts 필드이고 두 응답 모두 추론 토큰을 따로 보고하지 않았다. 미보고를 0으로 처리하거나 출력 필드가 완전히 같은 측정값이라고 단정하지 않는다. 보고 총 토큰은 약 23.2%, 작업 시간은 약 81.2% 증가했다.

이 후보는 B752 문장 구간 검토를 수집 단계에 확장한 개발 회귀다. 일부 누락 회복과 과수집 해소를 관측했지만 16의 의미 누락, 다른 none의 누락, reason 오류가 남는다. **최종 graph·writer는 미평가이며 운영 승격 근거로 충분하지 않다.** B852 최종 graph 0/3은 그대로 별도 보존한다.

동결 기준 SHA-256: `fe306a9fbbcda95f1ca2b5de783bc3db6b3f4ec13cd7e4c78fc9e164d193bdfb`. 감사 중 기준 변경·추가 API·Gradle·소스 변경은 0이다. [전체 독립 감사 JSON](candidate-collection-audit.json), [기준선 수집 감사](baseline-collection-audit.md).
