# 분석 실시간 전송 — B687

`GET /v1/analyses/{id}/events`는 `text/event-stream`을 반환한다. POST와 상태 GET의 `X-ScrollFact-Events: 1` 응답 헤더로 지원을 알린다. CORS 노출 헤더에도 포함된다.

이벤트 이름은 `analysis`, data는 `{job: JobView, preview: {readingUnits: ReadingUnit[]} | null, draft: {revision:number,text:string} | null}`이다. 프리뷰는 최초 연결 또는 내용 변경 때만 전송한다. 이후 preview=null 이벤트는 기존 프리뷰를 지우라는 뜻이 아니다. 연결 시 최신 상태를 보내며 바뀐 상태는 최대 약0.1초 간격으로 전송한다. 약15초마다 SSE 주석 heartbeat를 보낸다. 완료·실패 때 마지막 상태를 보내고 연결을 닫는다. 미등록 작업은404, 동시 스트림32개 초과는429다. 한 연결의 최대 유지시간은10분이다.

생성 중에는 draft.text를 누적 문자열로 교체 표시한다(append 금지). draft는 검증 전 임시 답변이다. 새 시도마다 revision이 바뀌고 빈 text로 초기화된다. draft=null은 이전 임시 답변을 지운다는 뜻이며, 필드가 없는 구버전 이벤트와 구분한다. 중간 초안을 원문 연결·ReplyGuard 입력·최종 분석으로 사용하지 않는다. 본문 해설이 생성되고 원문 ID·범위·누락 연결 검사를 통과하면 preview를 보내고 draft를 지운다. **내용의 진실을 외부에서 검증했다는 뜻은 아니다.** 구절 판단·이미지 해석·댓글 관점은 그 뒤에 완료될 수 있다. Gemini `streamGenerateContent?alt=sse`의 실제 생성 청크에서 해설의 title/text만 꺼내 draft로 전송한다. JSON 구문·원문ID·내부 추론·서명은 표시하지 않는다. final 결과는 completed를 받은 뒤 기존 `/result`에서 읽고 전체 계약을 검증한다. 부분 해설을 ReplyGuard의 완료 맥락이나 최종 분석 결과로 넘기면 안 된다.

클라이언트는 스트림이 끊겨도 새 POST를 하지 않는다. 같은 analysisId를 폴링하거나 다시 `/events`에 연결한다. 연결이 끊겨도 서버 작업은 취소되지 않는다. 취소는 명시적인 DELETE다. 새 연결은 최신 해설을 다시 주므로 unit ID로 교체하며 이어 붙여 중복시키지 않는다. 작업·스냅샷 ID가 다르면 해당 이벤트를 표시하지 않는다. 실패 후 부분 해설을 성공 화면으로 남기지 않는다. 스트림이 끊기면 미검증 draft는 지우고 동일 작업 폴링으로 전환한다. 재시도·부분 수정 전 이전 초안을 초기화한다.

운영 구현: `frontend/src/api/events.ts`(청크·UTF-8·SSE 경계 처리), `frontend/src/api/analyze.ts`(스트림→동일 작업 폴링 복구). 참고 client.ts는 기존 폴링 호환 클라이언트로 유지한다. 서버는 이미 검증된 본문을 보관하여 연결 재개 때 재생성하지 않는다. 이 메모리 프리뷰는 서버 재시작 후 보존하지 않으며 작업 상태의 재시작 실패 처리는 기존과 같다.

본문 뒤의 구절 분석과 댓글 관점은 서로의 생성문을 입력으로 사용하지 않으므로 독립 실행한다. 원래 모델 호출기의 공용 동시성·RPM·TPM 제한과503재시도를 그대로 거친다. 동시성 한도가1이면 실제 모델 호출은 여전히 순차적이며, 스트리밍 자체가 모델 처리량을 높이지 않는다.

제공자 구현은 기존 GeminiCaller의 시간 제한·응답 크기 상한·공용 호출 한도·503재시도·사용량 수집을 통과한다. SSE 마지막 finishReason과 usageMetadata를 합쳐 기존 JSON 검증 경로에 돌려준다. 중간 연결 단절은 기존 재시도 예산 안에서 재시도하며 이전 시도의 텍스트를 새 시도에 섞지 않는다. 화면은 도착한 텍스트를 바로 그리며 완성된 답변에 인위적인 타이핑 지연을 넣지 않는다.

공식 참조: [Gemini streaming API](https://aistudio.google.com/api-reference/generate-content), [structured output](https://aistudio.google.com/docs/structured-output). 모델 추론·제공자 대기·후속 분석 시간 자체가 없어지는 기능은 아니다.
