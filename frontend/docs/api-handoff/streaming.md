# 분석 실시간 전송 — 본문·Context Guard 초안

`GET /v1/analyses/{id}/events`는 `text/event-stream`을 반환한다. POST와 상태 GET의 `X-ScrollFact-Events: 1` 응답 헤더로 지원을 알린다. CORS 노출 헤더에도 포함된다.

이벤트 이름은 `analysis`, data는 `{job: JobView, preview: AnalysisPreview | null, draft?: {revision:number,text:string} | null, contextDraft?: ContextDraft | null}`이다. 타입은 [current-api.ts](current-api.ts)에 있다. 프리뷰는 최초 연결 또는 내용 변경 때만 전송한다. 이후 preview=null 이벤트는 기존 프리뷰를 지우라는 뜻이 아니다. 연결 시 최신 상태를 보내며 바뀐 상태는 최대 약0.1초 간격으로 전송한다. 약15초마다 SSE 주석 heartbeat를 보낸다. 완료·실패 때 마지막 상태를 보내고 연결을 닫는다. 미등록 작업은404, 동시 스트림32개 초과는429다. 한 연결의 최대 유지시간은10분이다.

## 검증을 마친 부분부터 전달 (B840)

새 `preview`는 `{revision, document, passages, readingUnits, contextGuard}`다. `revision`은 같은 작업에서 증가하는 양의 정수다. `document`와 `passages`는 카드 인용을 클라이언트에서도 확인하기 위한 원래 문서와 본문이며 댓글·이미지 생성 설명이 아니다. 첫 본문 preview의 `contextGuard`는 null이다. Context Guard 검토 묶음이 끝나면 유효한 카드와 미검토 범위를 담은 report로 갱신한다. 큰 내부 연구 진단용 조건 목록은 preview에 넣지 않고 최종 결과에서 보존한다.

본문 해설의 원문 연결 검사가 끝나는 즉시 preview를 보낸다. Context Guard 전체 검토가 끝날 때까지 본문 전달을 미루지 않는다. `connection_graph` 경로에서는 각 묶음을 원문·인용·판정 관계와 대조하고 누적 report를 만든 다음 전달한다. 같은 `readingUnits`를 유지하며 카드가 추가된다. 원문 인용이 정확하다는 것은 모델의 의미 해석이 참이라는 인증이 아니며, 전체 의미 검토 완료로 표시하지 않는다.

클라이언트는 `job.analysisId`·`snapshotId`, 문서 URL, 원문 ID의 중복, 해설의 원문 포함 범위, 카드의 실제 원문 인용을 검사한다. 같은 revision이나 이전 revision을 다시 받아도 최신 preview를 덮어쓰지 않는다. revision이 없는 과거 서버의 `{readingUnits}`도 읽을 수 있지만 새 형식의 preview를 받은 뒤에는 과거 형식으로 되돌아가지 않는다. 잘못된 preview는 표시하지 않고 동일 작업을 폴링한다. 새 POST로 재생성하지 않는다.

`reading_context`는 원문 사이의 조건·맥락을 검토하는 진행 단계다. 모델 요청·재시도 동안 `progress.operation=reading_context`를 유지한다. 화면은 기존 로딩 본문 안에서 해설과 도착한 연결 안내를 표시하고 원문 인용을 펼쳐 볼 수 있게 한다. 최종 원문 연결이 설치되기 전에는 동작하지 않는 원문 이동 버튼을 제공하지 않는다. 검토 중 내용을 ReplyGuard의 최종 분석 맥락으로 넘기지 않는다.

`preview`는 검사를 통과한 부분 결과다. 아래 `contextDraft`는 제공자의 실제 생성 청크에서 분리한 검증 전 안내문이므로 서로 섞지 않는다. 미완성 JSON을 검증 카드로 노출하거나 완성된 글에 가짜 타이핑 효과를 추가하지 않는다. 모델의 첫 답변 전 대기·추론 시간이 줄었다는 실측 주장은 별도 실제 분석 기록이 있어야 한다.

## 생성 중인 맥락 안내

`contextDraft`는 `{revision:number, stage:'context-inventory'|'context-graph'|'context-review'|'context-anchor'|'context-repair', text:string}`이다. 기존 `draft`는 본문 해설 전용으로 유지한다. 본문 `preview`가 이미 있어도 `contextDraft`를 별도로 표시하며, 한쪽의 revision을 다른 쪽과 비교하지 않는다.

`text`는 사용자에게 보여줄 안내의 제목·해설·범위 문구만 담는다. 수집·연결 단계의 내부 판단 이유, 추론, 원시 JSON, 원문 ID, 서명은 넣지 않는다. 사용자용 문구가 아직 없는 단계는 빈 text일 수 있으며, 화면은 작은 ‘맥락 안내 작성 중’ 표시와 커서만 보여준다. 도착한 문구는 기존 안전한 Markdown 렌더러로 바로 표시한다. 새 모델 생성 호출이나 인위적인 타이핑 지연은 추가하지 않는다.

`revision`은 같은 작업의 Context Guard 단계 또는 재시도마다 증가하는 양의 안전 정수다. 같은 revision의 text는 누적된 **전체 문자열로 교체**한다. 이전 text 뒤에 덧붙이지 않는다. 새 revision의 빈 text는 이전 시도 문구를 지우고, `contextDraft:null`은 초안을 종료한다. 필드 생략은 구버전 호환이며 변경 없음이다. 클라이언트는 낮은 revision, null로 종료한 revision의 지연 재전송을 무시한다. 같은 revision에 다른 stage가 오면 잘못된 이벤트로 처리한다.

생성 중 안내에는 원문 하이라이트·이동·검증 완료 카드·ReplyGuard 연결을 설치하지 않는다. 생성문 속 Markdown 링크와 자동 URL 링크도 클릭할 수 없는 텍스트로 표시한다. 완료된 해설의 링크 동작은 유지한다. 카드 인용 검사와 완료 결과 처리는 기존 `preview`·`/result` 계약을 따른다. 완료·실패 이벤트, 정상 스트림 종료, 끊김·잘못된 이벤트에서도 초안을 즉시 지운다. 최종 `/result`를 기다리는 동안도 오래된 초안을 남기지 않는다. 취소·페이지 변경·새 분석에서는 이전 요청의 늦은 업데이트를 무시하고 상태를 초기화한다. 연결 오류는 같은 작업 조회로 복구하며 새 분석 POST를 만들지 않는다.

생성 중에는 draft.text를 누적 문자열로 교체 표시한다(append 금지). draft는 검증 전 임시 답변이다. 새 시도마다 revision이 바뀌고 빈 text로 초기화된다. draft=null은 이전 임시 답변을 지운다는 뜻이며, 필드가 없는 구버전 이벤트와 구분한다. 중간 초안을 원문 연결·ReplyGuard 입력·최종 분석으로 사용하지 않는다. 본문 해설이 생성되고 원문 ID·범위·누락 연결 검사를 통과하면 preview를 보내고 draft를 지운다. **내용의 진실을 외부에서 검증했다는 뜻은 아니다.** 구절 판단·이미지 해석·댓글 관점은 그 뒤에 완료될 수 있다. Gemini `streamGenerateContent?alt=sse`의 실제 생성 청크에서 해설의 title/text만 꺼내 draft로 전송한다. JSON 구문·원문ID·내부 추론·서명은 표시하지 않는다. final 결과는 completed를 받은 뒤 기존 `/result`에서 읽고 전체 계약을 검증한다. 부분 해설을 ReplyGuard의 완료 맥락이나 최종 분석 결과로 넘기면 안 된다.

클라이언트는 스트림이 끊겨도 새 POST를 하지 않는다. 같은 analysisId를 폴링하거나 다시 `/events`에 연결한다. 연결이 끊겨도 서버 작업은 취소되지 않는다. 취소는 명시적인 DELETE다. 새 연결은 최신 해설을 다시 주므로 unit ID로 교체하며 이어 붙여 중복시키지 않는다. 작업·스냅샷 ID가 다르면 해당 이벤트를 표시하지 않는다. 실패 후 부분 해설을 성공 화면으로 남기지 않는다. 스트림이 끊기면 미검증 `draft`와 `contextDraft`를 지우고 동일 작업 폴링으로 전환한다. 재시도·부분 수정 전 이전 초안을 초기화한다.

운영 구현: `frontend/src/api/events.ts`(청크·UTF-8·SSE 경계 처리), `frontend/src/api/analyze.ts`(스트림→동일 작업 폴링 복구). 참고 client.ts는 기존 폴링 호환 클라이언트로 유지한다. 서버는 이미 검증된 본문을 보관하여 연결 재개 때 재생성하지 않는다. 이 메모리 프리뷰는 서버 재시작 후 보존하지 않으며 작업 상태의 재시작 실패 처리는 기존과 같다.

본문 뒤의 구절 분석과 댓글 관점은 서로의 생성문을 입력으로 사용하지 않으므로 독립 실행한다. 원래 모델 호출기의 공용 동시성·RPM·TPM 제한과503재시도를 그대로 거친다. 동시성 한도가1이면 실제 모델 호출은 여전히 순차적이며, 스트리밍 자체가 모델 처리량을 높이지 않는다.

제공자 구현은 기존 GeminiCaller의 시간 제한·응답 크기 상한·공용 호출 한도·503재시도·사용량 수집을 통과한다. SSE 마지막 finishReason과 usageMetadata를 합쳐 기존 JSON 검증 경로에 돌려준다. 중간 연결 단절은 기존 재시도 예산 안에서 재시도하며 이전 시도의 텍스트를 새 시도에 섞지 않는다. 화면은 도착한 텍스트를 바로 그리며 완성된 답변에 인위적인 타이핑 지연을 넣지 않는다.

공식 참조: [Gemini streaming API](https://aistudio.google.com/api-reference/generate-content), [structured output](https://aistudio.google.com/docs/structured-output). 모델 추론·제공자 대기·후속 분석 시간 자체가 없어지는 기능은 아니다.

## 긴 원문 검토의 분할 처리 (B867)

`source_review`도 출력 작업이 문단 24개 또는 수집 조건 8개를 넘으면 여러 호출로 나눈다. 모든 호출에는 전체 원문·문서 구조·조건 후보가 유지되며, 이번에 응답할 ID만 제한한다. 뒤의 보완 호출도 문단 24개 이하로 나눈다. 원문을 잘라 다른 문단의 조건을 못 보게 하는 방식이 아니다.

완전한 응답과 인용 검증을 통과한 누적 report는 기존 `contextReady` → `preview.contextGuard` 경로로 전달한다. 뒤 호출의 잘림·시간/호출 한도 실패는 앞의 검증 결과를 지우지 않는다. 아직 검사하지 않았거나 관계가 해결되지 않은 항목은 `partial`로 남으며, 부분 프리뷰는 외부 사실 확인을 뜻하지 않는다. 카드 수는 단일 응답의 24개 제한으로 전체를 거절하지 않으며 원문 source 수에 비례한 상한과 모든 인용 검증을 적용한다. 화면 구조·이벤트 형식은 같다.

분할은 모델의 전체 생성 시간을 줄였다는 뜻이 아니다. 실험에서는 출력 잘림이 없어졌지만 반복 입력·호출 수와 총 대기 시간이 늘었다. 운영 호출/시간/RPM/TPM 한도를 우회하지 않으므로 긴 글은 여전히 일부 검토만 반환할 수 있다. 검토 체크포인트의 자동 재개 및 비용·시간 최적화는 남은 작업이다.


## 2026-12-07: 기본 분석 시간 제한과 부분 실패

Groq original의 독립 단계는 공동 55초 안에서 완료를 기다린다. 늦는 단계는 취소하며 이미 완료한 전체 맥락/문맥/관점은 유지한다. 기본 original 작업은 서버 수신 후 약58–59초에 종료를 강제하고, 확장은 페이지 수집을 포함해60초를 넘기면 요청을 취소한다. 이는 모든 외부 호출이60초 내 성공한다는 보장이 아니다. AI Research는 기존 별도 작업/시간 제한을 따른다.

최종 original의 `issues[]`는 `stage`, `code`, `message`, `providerHttpStatus`를 포함한다. 기존 저장 결과에는 없을 수 있다. `contextGuard.status:partial`은 진행 상태가 아니다. 작업 완료 후에는 ‘일부 분석 미완료’와 실패 이유를 표시한다. `opinionStatus:not_analyzed`를 댓글 없음으로 처리하지 않는다. 프론트는 `busy`가 참일 때만 경과 초와 진행 문구를 표시하고, 완료 결과를 하이라이트 연결 응답 때문에 숨기지 않는다.


## 미완료 원문 분석 복구 (2026-12-08)

`POST /v1/analyses/{analysisId}/retry` → 기존 `OriginalResult`를 반환한다. 완료 상태로 저장된 selective original 결과에서 미완료인 overview/context/opinions 단계만 호출한다. 같은 snapshotId/analysisId/원문과 완료된 다른 단계는 유지한다. 진행 중인 분석/중복 복구는 409. 저장된 원문을 이용하므로 HTML 재전송은 필요 없다. Context는 검증된 기존 카드·검토 기록을 보존하고 새 유효 카드만 병합한다. 현재 Groq 원문 복구는 다른 Groq 모델과 설정된 NVIDIA 후보를 사용하며 27초 작업 예산으로 제한한다.

현재 확장은 이 호환용 API를 호출하지 않는다. 자동 복구는 최초 생성의 서버 단계 안에서 처리하며 화면과 스크롤은 계속 사용 가능하다. 성공한 단계를 재생성하지 않으며 후보 소진 후 수동 재시도를 요구하지 않는다. 크기 초과 입력 분할은 이 API의 기능이 아니므로 큰 댓글 집합의 처리 한도가 사라지는 것은 아니다.

`issues[].providerHttpStatus`는 숫자, null 또는 생략 가능하다. 서버 NON_NULL 직렬화가 생략한 필드 때문에 정상 부분 결과 전체를 거절하던 클라이언트 오류를 수정했다. HTTP 상태 유무와 원문 인용 검사는 독립이다.


### 2026-12-08: original 분석 내부 폴백

현재 Groq original 분석은 overview/context/opinions를 각각 독립 실행합니다. 각 단계는 현재 Groq 모델, 설정된 NVIDIA, 다른 Groq 모델 순으로 전환합니다. `progress.stage=model_fallback`은 실패 화면이 아닌 일반 진행 상태로 표시합니다. 원래 analysisId/snapshotId와 이벤트 스트림을 유지합니다. 요약 후보당5초, 문맥·댓글 후보당16초, 전체55초 제한입니다. 검증된 partial context preview는 후속 후보의 검증 결과와 병합합니다. 취소된 후보의 늦은 청크는 폐기합니다.

클라이언트는 partial 최종 결과 수신 직후 `/retry`를 자동 호출하지 않습니다. 서버가 이미 후보를 소진했기 때문입니다. 성공 결과를 유지하며 별도의 재시도 버튼은 노출하지 않습니다. 호환용 retry의 서버 제한은27초입니다. 미완료를 완료로 표시하거나 원문 검증을 생략하지 않습니다. `stages[].model`에 ` + `로 여러 모델이 표시되면 해당 문맥 단계의 토큰은 병합된 정상 응답 합계이며 모델별 사용량은 서버 호출 로그를 확인합니다.

빠른 댓글 분석도 `commentInterpretations`를 모든 댓글 ID에 대해 반환합니다. `position`/`reason`은 검증된 그룹 라벨/개별 이유를 사용하고 별도 생성하지 않은 `target`/`qualification`은 빈 문자열입니다. 기존 저장 결과에 이 배열만 비어 있다면 GET 응답 시 원문 인용 및 전체 배정 검증 후 같은 형태로 투영합니다. 원문 검증이나 댓글 누락 검사는 완화하지 않습니다.


## 2026-12-08 수동 복구 UI 제거

확장에서는 부분 결과를 받은 뒤 별도 `/retry`를 누르게 하지 않는다. original 생성 요청 안에서 각 미완료 단계가 다음 제공자로 전환되고 `model_fallback` 진행을 전송한다. 완료된 단계는 재실행하지 않는다. 문맥 화면의 복구 안내/재시도 버튼 및 관점 화면의 재분석 버튼을 제거했다. 기존 retry API는 호환용으로 남지만 현재 화면에서 호출하지 않는다. 전체 후보/시간 예산 소진은 기존 partial/미완료 상태로 남기며 성공으로 위장하지 않는다.

NVIDIA 댓글 분석 후보도 문맥 후보와 같이 최대18초를 허용한다(기존8초). 요약4초, Groq 단계8초, 전체 coordinator27초와 접수 기준28초 예산/29초 watchdog은 유지한다. 각 후보 제한을 더한 시간까지 전체가 연장되는 구조가 아니다.

## 2026-12-09 자동 이어하기와 리서치

최초 스트림 완료 후 미완료 단계가 있으면 클라이언트가 같은 analysisId의 `/retry`를 자동 호출한다. 완료 결과는 유지한다. 진행이 없으면2~30초 backoff, 취소 또는 인증/만료/잘못된 요청은 중단한다. Context는 남은12개씩 검토하며 전체 본문은 참조로 유지한다. Opinion은 미배정 댓글만 추가하고 마지막 전체 관점 분류를 갱신한다.

Perspective에 optional overview/target이 추가됐다. overview는 AI가 만든 기사별 대분류이며 고정 찬반 enum으로 대체하지 않는다. 무관은 stance=off_topic, 회색 하단.

Research는 후보6.5초/worker60초/host65초 제한, 제공자 대기는 자동 폴백하며 다음 도구 단계는 성공 제공자로 이어간다. 같은 기사·열람하지 않은 인용은 사실 검증 근거가 아니다. 인용 교정 후에도 근거가 부족하면 uncertain으로 반환한다. 모든 요청의30초 이내 성공이나 사실 정확성을 보장하는 계약은 아니다.
