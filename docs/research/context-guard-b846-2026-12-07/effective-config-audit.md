# B846 실제 생성 설정 감사

실행 2건 중 1건은 원장 provider_default와 달리 저장 최종 요청에 HIGH가 명시되어 있다.

production inventory에는 thinkingConfig가 없으며 provider_default 기록과 맞는다. 후속 Lite graph는 HIGH다. 두 단계를 같은 추론 설정이라고 해석할 수 없다.

| 실행 | 모델 | 원장 thinkingLevel | 최종 요청 필드 | HTTP 수 |
| --- | --- | --- | --- | ---: |
| `nasa-dart-inventory` | gemini-3.5-flash-lite | `provider_default` | 미지정 (`thinkingConfig` 없음) | 1 |
| `nasa-dart-graph-lite-stream` | gemini-3.5-flash-lite | `provider_default` | `HIGH` | 1 |

판정 대상은 `generationConfig.thinkingConfig.thinkingLevel`이다. 원장은 실행 계획의 값이고, 위 표의 최종 요청 값은 실행기가 저장한 요청 JSON에서 직접 확인했다. HIGH를 전송했다는 사실과 제공자가 내부에서 어떻게 처리했는지는 구분한다.

## 저장 요청 증거

- `tmp/context-guard-b846/nasa-dart-inventory-context-inventory-request.json`
  - SHA-256: `07eb6d9f9ab964a76350fa124d44ec538bc9711cdef6de24d7aab63858346519`
  - 원장 request SHA 대조: 원장 SHA 없음. 운영 수집기의 같은 label/stage request·finish 및 동일 번호 요청으로 대응.
- `tmp/context-guard-b846/nasa-dart-graph-lite-stream-request.json`
  - SHA-256: `2b250f9e7e6c87397e2426305b8102816a46819083a654a4610435020955c2ec`
  - 원장 request SHA 대조: 일치.

실행과 대응하지 않은 준비 요청도 JSON 감사에 별도로 기록했다. `graph-request.json` 등의 준비 파일에 필드가 없다는 이유로 실제 실행을 provider-default라고 판정하지 않는다. 동일 내용의 요청 사본을 별도 호출로 더하지 않는다.

## 기록 정정 범위

원시 `ledger.json`과 자동 `metrics/research-metrics.*`는 수정하지 않았다. 해당 파일에 남은 `provider_default`는 실제 요청 설정의 증거로 사용하지 않고, 이 정정 기록과 함께 읽어야 한다. 보존 파일과 SHA는 [감사 JSON](effective-config-audit.json)에 있다.

설정 기록 오류만으로 지연·비용·의미 오류의 원인을 확정하지 않는다. 새 통제 비교를 실행하지 않았다.

API 호출·Gradle 실행·애플리케이션 코드 변경은 모두 0회다. 프롬프트 본문·원시 추론·서명·키는 이 문서에 포함하지 않았다.
