# B834: 문구 보존 예시와 연구 호출 스트리밍 점검

기존 B831의 연결 성공과 최종 문구 오류를 분리해 조사했다. 기존 101개 예시를 그대로 두고, 실제 관측한 제목 목적 누락·열린 목록 축소·근사 수량 확정·오류 상황을 정상 절차로 바꾸는 오답 4개를 명시적 `presentationFidelity` 연구 모드에 추가했다. 원문 59구간+제목, 15조건, 38제안은 보존하고 주장 38·39·44만 재검토했다. 실제 전송에 101+4 예시가 모두 존재한다. 운영 기본 프롬프트를 일괄 교체하지 않았다.

## 결과

| 실행 | 결과 | 작업 시간 | 품질 평가 |
|---|---|---:|---|
| Hydrogen MEDIUM, 일반 HTTP | CLIENT_TIMEOUT | 90.032초 | 완료 답변 없어 미평가 |
| Lite MEDIUM, 일반 HTTP | HTTP 200·STOP | 5.761초 | 선정 3기준 모두 미충족 |
| Hydrogen MEDIUM, 스트리밍 SSE | HTTP 503·UNAVAILABLE | 15.565초 | 중간 답변 0회, 미평가 |

Lite가 돌려준 15개 인용은 모두 원문에 정확히 있다. 그러나 Jetpack 목적 없는 제목, 이미지 복사 범위 없는 제목, 리디렉션에 이미지 복사용 공개 유지 조건을 붙이는 오류가 남았다. [독립 의미 감사](fidelity-semantic-audit.md)를 확인한다. 링크 주소의 정확성이나 구조 검증 통과로 품질을 승인하지 않았다. 새 자료가 아닌 개발 회귀이며 모델과 지침을 동시에 바꾼 결과로 인과나 모델 우열을 주장하지 않는다.

보고된 토큰은 Lite 입력 40,102·출력 1,663이다. Hydrogen 두 실패의 사용량은 미보고이며 0으로 계산하지 않는다. 요청 3회 중 수신 완료 1회라는 관측이 서비스 전체의 성공률을 뜻하지 않는다.

## 사용자 스트리밍 질문에 대한 코드 확인

- 기존 `GeminiNarrativeReader`는 draft callback이 있을 때 `GeminiCaller` 스트리밍 overload로 해설을 수신한다. 서버→화면 전달은 `AnalysisEvents`의 SSE다.
- `ContextGuardReviewer`의 검토·보완과 기존 직접 연구 실행기는 stream callback을 넘기지 않았다. 따라서 앞서 나온 90초 timeout은 스트리밍 실험 결과가 아니다.
- 이번에 연구 실행기의 명시적 `streamResponse: true`를 공유 GeminiCaller에 연결했다. Gemini의 `streamGenerateContent?alt=sse`를 사용한다. [Google 공식 API 구분](https://aistudio.google.com/api-reference/generate-content).
- 동일 실제 요청 바이트·모델·MEDIUM·90초 제한으로 스트리밍을 1회 비교했으나 공급자가 답변 텍스트를 보내기 전에 503을 반환했다. 첫 내용 시간은 null이다. 속도 개선을 측정했다고 주장할 수 없다. [비교 기록](stream-comparison.json).

## 측정 의미와 검증 범위

`ResearchStreamObservations`는 requesting 번호로 시도를 구분한다. 빈 초기화 callback 수를 재시도 수로 오해하지 않는다. 첫 answer 텍스트 도착, transport 완료, 작업 검증 종료, 각 시도의 초기화·스냅샷 수를 구분한다. 첫 텍스트는 JSON의 `{`일 수 있어 첫 유용한 사용자 문장이나 화면 표시 시간을 뜻하지 않는다. 출력 없음은 null로 기록하며 실패한 시도의 최초 텍스트도 시도별로 구분된다.

부분 텍스트는 `UNVERIFIED` 관찰 파일에만 저장한다. STOP·JSON·계약 검증 경로를 생략하지 않으며 원래 시간 제한·503 재시도 정책을 바꾸지 않았다. 내부 생산 단계 호출에는 이 연구 옵션을 조용히 무시하지 않고 실행 전 거부한다. 해당 경로는 transportMode를 internal_production_stages로 표기한다.

집중 회귀는 첫 도착/완료 구분, 무응답 null, 재시도 초기화, 종료 후 callback, CSV 관측값을 검사한다. 별도 실제 로컬 HTTP 테스트로 응답이 계속 와도 전체 timeout이 연장되지 않고 종료 뒤 callback이 전달되지 않는지 확인했다. 최종 전체 테스트 결과는 validation.json에 기록한다.

서버8080의 기존 B782를 교체하지 않았고 UI·계정·키 설정도 변경하지 않았다. Context Guard를 실제 화면에 검증된 카드 순서로 보내는 연결은 이번 연구 스트리밍 옵션과 별도이며 아직 구현하지 않았다. 기존 목표는 미완료다.
