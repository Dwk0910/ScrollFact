# Gemini 호출 안정화 (2026-12-02)

사용자 제공 Gemini-API-Stable-Caller-Implementation.ko.pdf의 호출 정책을 K2에 적용했다. HTTP 수신 성공과 K2 분석 완료는 다르다. 원문 참조 복원, 외부 근거 검증, 시간 표현 검사, 실패 문단만 1회 수정은 유지한다. 자동 모델 변경은 하지 않는다.

## 호출 정책

- native generateContent REST. 최초 생성과 K2 수정은 같은 Budget을 사용한다.
- 생성별 최대 2회(최초+재시도), 수정 포함 최대 4회, 큐·백오프·검증 포함 90초. 이미지 준비 전처리와 전체 작업 큐 시간은 이 생성 예산 밖이다.
- 시도별 30초: 헤더뿐 아니라 본문 수신까지 제한한다. 취소 시 진행 중 HTTP future도 취소한다.
- 502/503/504, 일시적 네트워크 오류와 클라이언트 타임아웃만 재시도한다. 인증·모델·429·500·응답 형식·K2 검증 실패는 호출 계층에서 반복하지 않는다. K2의 별도 부분 수정 정책은 유지한다.
- 반~전체 지수 백오프 jitter와 Retry-After(초/HTTP-date), google.rpc.RetryInfo(문자열/객체) 중 가장 긴 대기를 적용한다. 남은 예산보다 길면 추가 요청 없이 종료한다.
- 모델별 rolling 60초 RPM/추정 TPM, 최소 시작 간격, 동시 실행 수를 함께 제한한다. 계정/키 교체로 초기화되지 않으며 연결 확인용 생성도 공유한다. 모델 목록 GET은 제외한다.
- 429는 최소 60초 cooldown, 일일 quota는 해당 모델 차단, 402는 호출기 전체 차단한다. 일일/결제 제한은 실제 한도·결제 복구 후 서버 재시작으로 해제한다.

## 환경변수

모든 접두사는 `SCROLLFACT_GEMINI_`이며 서버 시작 때 읽는다. 아래 값은 로컬 운영 제한이며 Google 계정의 실제 quota가 아니다.

| 이름 | 기본값 | 의미 |
|---|---:|---|
| MAX_ATTEMPTS | 2 | 생성별 최대 시도 |
| MAX_CALLS | 4 | 최초 생성+부분 수정의 최대 HTTP 요청 |
| ATTEMPT_MS | 30000 | 시도 제한 시간 |
| BUDGET_MS | 90000 | 공유 생성 예산 |
| RPM | 4 | 모델별 분당 시작 수 |
| SPACING_MS | 1500 | 시작 간격 |
| TPM | 180000 | 분당 입력 토큰 예약 한도 |
| CONCURRENCY | 1 | 모델별 동시 HTTP 수 |

TPM은 실제 콘텐츠의 inlineData.data를 제외한 JSON 바이트/3 올림과 이미지별 예약량을 합산한다. 이미지당 기본8192 토큰은 모델별 실제 사용량이 아닌 보수적 로컬 예약값이며 `SCROLLFACT_GEMINI_IMAGE_TOKEN_RESERVATION`으로 조정할 수 있다. URL/fileData 이미지에도 같은 예약을 적용한다. 성공 응답의 promptTokenCount로 정산하고 실패 시 예약을 유지한다. 알 수 없는 inline 미디어는 추정 없이 거절한다. 요청 본문은 변경하지 않는다.

전송 크기20MiB는 이미지 Base64를 포함해 별도로 검사한다. 이미지 원본을 축소하거나 잘라내지 않는다. inlineData는 공식 지원 전송 방식이며 URL/Files API로 바꿔도 이미지 토큰은 소모된다. 큰 파일을 위한 Files API 업로드·보관·삭제 경로는 이번 수정 범위에 포함하지 않는다. 토큰 예약은 실제 quota의 엄밀한 보장이 아니며 모델/해상도별 실측 보정이 필요하다.

공식 근거: https://firebase.google.com/docs/ai-logic/count-tokens , https://ai.google.dev/gemini-api/docs/image-understanding .

제한기는 현재 단일 서버 메모리 범위다. 여러 서버/다른 앱의 호출이나 재시작을 넘어 Google 프로젝트 전체 quota를 보장하지 않는다. 다중 인스턴스 배포 전 공유 저장소의 원자적 gate가 필요하다. 다른 Google 프로젝트의 키도 같은 모델이면 보수적으로 합산한다.

## 진단 및 검증

로그의 job/requestId로 호출을 연결한다. attempt_start/end, rate_wait, retry_wait, local_failure와 HTTP 상태·고정 분류·경과/대기 시간을 기록한다. 원문, API 키, 제공자의 자유 텍스트는 기록하지 않는다. PROTOCOL_RECEIVED는 K2 검증 전 상태이며 완료율로 집계하면 안 된다. K2 실패는 별도 reason/location/errorId로 기록된다.

로컬 HTTP 서버로 일시 오류 복구, 영구 오류, 헤더 이후 본문 지연, Retry-After/RetryInfo, 요청/본문 크기 제한, 공유 예산, quota 차단, 큐 취소 및 rate gate를 검사한다. 기존 K2·외부 근거 회귀 검사도 실행한다. 이번 변경으로 실 Google 성공률이 개선됐다는 측정은 아직 없다.

GeminiRetry는 과거 비교용 코드이며 현재 GeminiReader 및 연결 확인 경로는 GeminiCaller를 사용한다. 기존 DB·계정·키 저장 방식은 변경하지 않는다.


## 설정 화면에서 모델별 한도 적용 (2026-12-02)

확장을 새로고침한 뒤 설정 → Gemini 호출 한도에서 현재 연결 모델의 RPM·TPM을 입력한다. Google AI Studio https://aistudio.google.com/rate-limit 에서 실제 프로젝트의 해당 모델 한도를 확인한다. 자동 조회 기능은 없으며 기본4/180000은 확인된 계정 quota가 아니다. 다른 앱이 같은 프로젝트를 사용하면 여유를 남겨 낮게 설정한다.

POST /v1/reader/gemini-limits는 profileId/model/rpm/tpm을 받는다. 로컬 주소만 허용하고 현재 계정/모델이 바뀌었으면 거절한다. SQLite gemini_limits 테이블에 모델별로 저장하며 모든 로컬 프로필이 같은 모델 한도를 공유한다. 환경변수는 저장값이 없는 모델의 기본값이고 저장값이 우선한다. 모델을 변경하면 다른 모델의 저장값 또는 기본값을 사용한다. 키는 이 API에 포함하지 않는다.

저장 시 기존 gate를 교체하지 않고 RPM·TPM만 변경한다. 최근 시작 기록·토큰 예약·동시 실행 수·429 cooldown·일일/결제 차단은 보존한다. 이미 대기 중인 요청도 다음 확인에서 변경값을 사용하며 시간예산은 늘어나지 않는다. DB 저장에 실패하면 실행 중인 한도는 유지한다. 서버 재시작 후 설정은 복원되지만 메모리의 사용량 이력까지 영속화하는 것은 아니다.

새 progress stage rate_wait는 서버 호출 제한 대기, retry_wait는 AI 통신 실패 후 재시도다. 새 서버를 사용하기 전 frontend/dist 확장을 새로고침해야 한다. Google의 실제 quota가 아직 확인되지 않아 운영값은 기존RPM4/TPM180000 그대로이며 속도 개선 실측은 하지 않았다.
