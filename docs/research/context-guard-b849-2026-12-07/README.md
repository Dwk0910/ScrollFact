# B849 — 실제 요청 설정에 맞춘 연구 기록 수정

연구 실행기가 계획 파일의 빈 추론 설정을 `provider_default`로 기록했지만, 캡처 요청 경로는 실제 요청에 `HIGH`를 넣고 있었다. **생성 동작은 바꾸지 않고 기록을 최종 전송 bytes에서 읽도록 수정했다.**

## 구현

`ResearchThinkingMetadata`는 계획의 `requestedThinkingLevel`과 실제 `thinkingLevel`을 구분한다. 직접 호출은 정규화가 끝난 요청에서 설정을 읽고 `final_request_bytes`를 근거로 남긴다. 내부 운영 흐름은 관측한 각 요청의 단계·설정을 보존한다. 중간 보완 호출의 설정이 달라지면 마지막 값으로 덮지 않고 `mixed`로 표시한다. 관측하지 않은 경로나 일부 단계만 보이는 흐름은 `not_observed` 또는 `not_observed_for_all_stages`이며, 기본값이었다고 추정하지 않는다.

`thinkingBudget`과 `thinkingLevel`도 구분하며 요청 설정은 제공자의 내부 추론 실행량과 같다고 주장하지 않는다. 실제 토큰 사용량은 제공자가 보고한 필드로 별도 기록한다. 설정 관측 횟수를 HTTP 재시도 횟수로 더하지 않는다.

`ResearchMetrics`는 요청값·관측 출처·범위를 보존하고 `modelThinkingConfigurations` JSON/CSV를 생성한다. 출처가 없는 예전 기록은 `legacy_unverified`로 분리한다. 이 수정으로 HTTP 성공이나 구조 검증을 답변 의미 품질 성공으로 바꾸지 않는다.

## 영향 범위와 정정

- [B845](../context-guard-b845-2026-12-07/effective-config-audit.md) Lite 전체·첫 묶음 2작업: 실제 HIGH.
- [B846](../context-guard-b846-2026-12-07/effective-config-audit.md) NASA 연결 탐색 1작업: 실제 HIGH. 운영 조건 수집은 추론 설정 미지정.
- [B847](../context-guard-b847-2026-12-07/effective-config-audit.md) 새 예시 첫 묶음·전체 2작업: 실제 HIGH.
- [B834–B844 추가 감사](../context-guard-b847-2026-12-07/earlier-effective-config-audit.md): 11작업·13HTTP에서 추가 불일치 0건. 명시 MEDIUM 8작업과 운영 수집 미지정 3작업을 구분했다.

원시 원장·자동 지표 34파일은 해시를 확인하고 그대로 보존했다. 예전 원장의 설정 명칭은 정정 문서와 함께 읽어야 한다. 준비 요청이나 복사 파일을 실제 호출로 세지 않았다. 이전 요청의 숨은 추론·서명·키를 문서에 노출하지 않았다.

## 검증

새 회귀 8개를 포함한 집중 4클래스 통과. 전체 백엔드 943개 중 926개 통과·17개 조건부 제외·실패/오류0, `bootJar` 성공. 전체 검사 중 외부 AI 호출은 0회다.

별도의 B848 실호출에서 최종 요청 SHA와 원장 SHA를 대조하고 HIGH·관측 근거·설정별 집계 일치를 확인했다. 사용자 JSON은 준비 요청과 의미적으로 같고 system은 동일하다. JSON 키 정규화 때문에 요청 bytes 전체가 같다고 주장하지 않는다. B848은 명시 HIGH 계획이므로 빈 계획의 기본 HIGH 분기 자체를 재호출한 검사는 아니다. 빈 계획과 실제 HIGH의 분리는 오프라인 회귀에서 검사했다.

앱 호출 설정·재시도 정책·현재 실행 서버·계정·키는 변경하지 않았다. 연구 통계의 정확성을 고친 작업이며, Context Guard의 연결 품질 개선으로 계산하지 않는다.
