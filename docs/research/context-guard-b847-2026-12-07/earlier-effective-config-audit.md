# B834–B844 실제 생성 설정 추가 감사

B834–B844에서 추가 HIGH/provider_default 불일치는 발견되지 않았다. 명시적 MEDIUM 8작업과 production inventory 미지정 3작업은 원장과 일치한다.

저장 요청 파일 30개를 읽고 원장 실행 11작업·13HTTP와 대응했다. 명시적 MEDIUM 8작업, `thinkingConfig`가 없는 운영 수집 3작업이다. 그 밖의 준비·복사 요청 15파일은 같은 폴더의 원장 실행과 대응하지 않아 실호출 설정 판정에 넣지 않았다. 실제 요청의 동일 내용 사본도 새 호출로 세지 않았다.

| 기록 | 저장 요청 파일 | 원장 작업 | HTTP | 최종 요청 설정 |
| --- | ---: | ---: | ---: | --- |
| B834 | 7 | 3 | 3 | MEDIUM 3건 |
| B835 | 6 | 3 | 4 | wire_unspecified 1건, MEDIUM 2건 |
| B836 | 0 | 0 | 0 | 대응 실행 없음 |
| B837 | 4 | 0 | 0 | 대응 실행 없음 |
| B838 | 5 | 1 | 1 | MEDIUM 1건 |
| B839 | 0 | 0 | 0 | 대응 실행 없음 |
| B840 | 0 | 0 | 0 | 대응 실행 없음 |
| B841 | 2 | 1 | 1 | MEDIUM 1건 |
| B842 | 4 | 2 | 3 | wire_unspecified 1건, MEDIUM 1건 |
| B843 | 0 | 0 | 0 | 대응 실행 없음 |
| B844 | 2 | 1 | 1 | wire_unspecified 1건 |

## 실행별 대조

| 기록 / 실행 | 모델 | 원장 | 저장 최종 요청 |
| --- | --- | --- | --- |
| B834 / `anchor-batch-3-fidelity` | gemini-4-hydrogen | `MEDIUM` | `MEDIUM` |
| B834 / `anchor-batch-3-fidelity-lite` | gemini-3.5-flash-lite | `MEDIUM` | `MEDIUM` |
| B834 / `anchor-batch-3-fidelity-stream` | gemini-4-hydrogen | `MEDIUM` | `MEDIUM` |
| B835 / `krita-inventory` | gemini-3.5-flash-lite | `provider_default` | `wire_unspecified` |
| B835 / `krita-graph-stream` | gemini-4-hydrogen | `MEDIUM` | `MEDIUM` |
| B835 / `krita-anchor-stream` | gemini-4-hydrogen | `MEDIUM` | `MEDIUM` |
| B838 / `wordpress-focused-anchor1` | gemini-4-hydrogen | `MEDIUM` | `MEDIUM` |
| B841 / `wordpress-focused-anchor3` | gemini-4-hydrogen | `MEDIUM` | `MEDIUM` |
| B842 / `blender-inventory` | gemini-3.5-flash-lite | `provider_default` | `wire_unspecified` |
| B842 / `blender-inventory-hydrogen` | gemini-4-hydrogen | `MEDIUM` | `MEDIUM` |
| B844 / `blender-roles-inventory` | gemini-3.5-flash-lite | `provider_default` | `wire_unspecified` |

`wire_unspecified`는 추론을 껐거나 HIGH/MEDIUM 중 어떤 값이 적용됐다는 뜻이 아니다. 요청에서 `thinkingConfig`를 보내지 않았다는 뜻이다. B835·B842·B844 운영 수집기의 provider-default 표기는 이 의미에서 맞으며, B845 이후 직접 graph 요청의 명시적 HIGH와 다르다.

원장 request SHA가 있는 8작업은 저장 요청 SHA와 일치한다. 운영 수집 3작업은 원장에 해당 SHA가 없어 label·stage가 일치하는 request/finish와 동일한 번호 요청 사본으로 대응했다. 파일별 SHA·필드값·대응 범위는 [감사 JSON](earlier-effective-config-audit.json)에 있다.

B836·B839·B840·B843에는 이 범위에서 해당 저장 request가 없었다. B837의 준비 요청 4개를 실호출로 세지 않았다. 저장 증거가 없다는 이유만으로 해당 시기의 모든 호출·운영 실행에서 오류가 없었다고 일반화하지 않는다.

원시 ledger/metrics, 과거 기준과 품질 평가를 수정하지 않았다. 이 감사의 API 호출·Gradle 실행·본코드 변경은 0회다. 원시 thoughts·signatures·키·프롬프트 본문은 기록하지 않았다.
