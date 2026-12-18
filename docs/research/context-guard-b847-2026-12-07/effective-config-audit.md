# B847 실제 생성 설정 감사

실행 2건 중 2건은 원장 provider_default와 달리 저장 최종 요청에 HIGH가 명시되어 있다.

첫 4후보와 전체 후보 모두 명시적 HIGH다. B845 Lite와의 추론 설정 동일성은 유지된다. 설정 명칭 정정은 기존 의미 품질 결과를 성공으로 바꾸지 않는다.

| 실행 | 모델 | 원장 thinkingLevel | 최종 요청 필드 | HTTP 수 |
| --- | --- | --- | --- | ---: |
| `blender-new-lessons-batch1` | gemini-3.5-flash-lite | `provider_default` | `HIGH` | 1 |
| `blender-new-lessons-all` | gemini-3.5-flash-lite | `provider_default` | `HIGH` | 1 |

판정 대상은 `generationConfig.thinkingConfig.thinkingLevel`이다. 원장은 실행 계획의 값이고, 위 표의 최종 요청 값은 실행기가 저장한 요청 JSON에서 직접 확인했다. HIGH를 전송했다는 사실과 제공자가 내부에서 어떻게 처리했는지는 구분한다.

## 저장 요청 증거

- `tmp/context-guard-b847/blender-new-lessons-batch1-request.json`
  - SHA-256: `0a3cd857ff29ac2f8ee7c5d305f40120fd5f0e1407d8741f47507453717a37b8`
  - 원장 request SHA 대조: 일치.
- `tmp/context-guard-b847/blender-new-lessons-all-request.json`
  - SHA-256: `7661c2a7d53dee479e088d49186280134f4dff5b57a114c08429e25b4bf20189`
  - 원장 request SHA 대조: 일치.

실행과 대응하지 않은 준비 요청도 JSON 감사에 별도로 기록했다. `graph-request.json` 등의 준비 파일에 필드가 없다는 이유로 실제 실행을 provider-default라고 판정하지 않는다. 동일 내용의 요청 사본을 별도 호출로 더하지 않는다.

## 기록 정정 범위

원시 `ledger.json`과 자동 `metrics/research-metrics.*`는 수정하지 않았다. 해당 파일에 남은 `provider_default`는 실제 요청 설정의 증거로 사용하지 않고, 이 정정 기록과 함께 읽어야 한다. 보존 파일과 SHA는 [감사 JSON](effective-config-audit.json)에 있다.

설정 기록 오류만으로 지연·비용·의미 오류의 원인을 확정하지 않는다. 새 통제 비교를 실행하지 않았다.

API 호출·Gradle 실행·애플리케이션 코드 변경은 모두 0회다. 프롬프트 본문·원시 추론·서명·키는 이 문서에 포함하지 않았다.

이전 B834–B844의 같은 방식 점검은 [앞선 실행 범위 감사](earlier-effective-config-audit.md)에 분리했다.
