# ReplyGuard — 현재 HTTP 계약

`POST /v1/reader/reply-guard`, Content-Type `application/json`. **동기 응답**이며 analyses 작업 생성/폴링 방식이 아니다. 본문 분석의 완료 결과 아래에서 사용자가 답글을 작성할 때 원문과 초안을 함께 보내 검토한다. 자동 게시/자동 대체 기능이 아니다.

## 연결과 수명

ReplyGuard는 본문 분석과 별도로 제공자를 선택한다. `SCROLLFACT_REPLY_GUARD_PROVIDER=groq|nvidia`(기본 groq), `SCROLLFACT_REPLY_GUARD_MODEL`로 모델을 지정한다. Groq는 `GROQ_API_KEY`, NVIDIA는 `NVIDIA_API_KEY`를 사용한다. 현재 로컬 운영 ReplyGuard는 NVIDIA `nvidia/nemotron-3.5-super-vl-120b-a12b`이며 thinking을 끈다. 본문 분석은 기존 프로필의 Groq 설정을 유지한다. 임의 제공자로 자동 전환하지 않는다.

동시 검토는 서버당 최대2개. connect timeout3초, 개별 요청12초. 429/502/503/504는 Retry-After를 반영해 최대3회·전체38초 내에서 재시도한다. 12초는 사용자 화면의 완료시간 보장이 아니다. 키 없음은503, 용량 초과는429다. 주 분석 `/status.configured=true`는 ReplyGuard 설정 확인이 아니다.

현재 macOS에서 저장한 NVIDIA 키체인을 읽어 시작하려면:

```sh
python3 scripts/run-backend-with-groq.py --reply-provider nvidia
# 빌드된 JAR도 같은 DB 작업 디렉터리와 키 로딩 사용
python3 scripts/run-backend-with-groq.py --reply-provider nvidia --jar /absolute/path/to/backend.jar
```

메인 Groq 키는 무시된 `.env.groq` 또는 `GROQ_API_KEY`에서 읽는다. NVIDIA 키는 `NVIDIA_API_KEY`를 우선 사용하고, macOS에서는 저장된 OS Keychain을 읽는다. Windows는 `python`과 `NVIDIA_API_KEY`를 사용한다. 키를 채팅/URL/명령행 인자/프론트 저장소에 넣지 않는다. 단순 `java -jar`나 `bootRun`은 키체인과 `.env.groq`를 자동 로드하지 않는다. 기존 서버와 중복 실행하지 않는다.

## 요청

```json
{
  "draft": "일요일 운영도 반대하시는군요. 저는 일요일 운영에 찬성해요.",
  "style": 0,
  "sources": [{
    "id": "comment-2",
    "kind": "상대 댓글",
    "text": "일요일 운영에는 찬성하지만 직원 충원 없이 시행하는 건 반대해요.",
    "summary": "",
    "perspective": "직원 충원을 전제로 한 운영 찬성"
  }],
  "previous": []
}
```

| 필드 | 제한/의미 |
|---|---|
| draft | 비어 있지 않은 초안, 최대4000 UTF-16 코드 단위 |
| style | 정수0: 상대 근거에 답하기 /1: 범위 질문 /2: 내 입장 남기기 |
| sources | 1~4개. 현재 글·상대 댓글의 원문을 전송 |
| source.id | 고유한 비어 있지 않은 문자열, 최대200 |
| source.kind | 정확히 `본문` 또는 `상대 댓글` |
| source.text | 비어 있지 않은 원문, 최대6000 |
| source.summary | 선택, 최대350. 해석이며 인용 근거 아님 |
| source.perspective | 선택, 최대500. 해석이며 인용 근거 아님 |
| previous | 필수 배열, 0~3개의 이전 제안 문자열, 각 최대4000 |

전체 JSON의 서버 문자열 표현 길이는36000 이하다. 모든 길이는 Java String/JS string의 UTF-16 기준이며 바이트 수가 아니다. 긴 원문을 무작정 일부만 잘라 조건을 누락시키지 않는다. 정확한 연속 구절과 필요한 맥락을 선택하거나 검토를 보류한다.

현재 요청에는 analysisId/snapshotId가 없고 서버가 저장된 분석과 소유권을 대조하지 않는다. sources는 프론트가 보내는 자료다. sourceId를 실제 결과 원문 ID에 매핑하고, 현재 캡처/답글 대상이 같은지 프론트에서 확인한다. 상대 댓글 없이 본문만 보낸 경우 상대의 입장을 확인한 것으로 설명하지 않는다.

## 응답

제안 없음: `{"needed":false,"reason":"수정이 필요 없는 구체적 이유","provider":"NVIDIA"}`. 프론트는 reason을 체크 설명에 표시한다. 실제 AI 결과의 provider는 `Groq` 또는 `NVIDIA`이며 서버 배제 규칙 결과는 provider 대신 basis를 사용한다. 제안이 없다는 것은 초안이 사실로 검증됐다는 뜻이 아니다.

제안 있음(합성 예시):

```json
{
  "needed": true,
  "issue": "발언 오해",
  "draftQuote": "일요일 운영도 반대하시는군요.",
  "sourceId": "comment-2",
  "quote": "일요일 운영에는 찬성하지만 직원 충원 없이 시행하는 건 반대해요.",
  "reason": "상대는 일요일 운영 자체가 아니라 직원 충원 없는 시행에 반대하고 있어요.",
  "text": "저도 일요일 운영에 찬성해요. 직원 충원 없이 시행하는 데 반대하신다는 뜻이 맞나요?"
}
```

`draftQuote`와`quote`는 각각 초안과 해당 원문의 연속 인용, 최대140. reason최대75, text최대4000이며 text는 제안하는 **답글 전문**이다. issue는 범위 확대/조건 누락/의도 추측/발언 오해/사실과 의견 혼동/확실성 과장/서로 다른 쟁점 중 하나다. 이 분류는 오류 가능성 안내이며 상대의 악의/거짓을 확정하는 판정이 아니다.

서버는 출처 존재·정확 인용·형식을 검사하지만 수정 답글의 의미 보존까지 보장하지 않는다. 원문과 초안은 현재 구현에서 DB 저장/본문 로그 기록 대상이 아니지만, **검토 요청 내용은 설정된 Groq 또는 NVIDIA에 전송된다.** 서버 로그에는 모델/시간/토큰 등 메타데이터가 기록된다.

## 프론트 동작

1. 처음에는 사용자가 누르는 ‘답글 검토’ 방식으로 연결한다. 글자 입력마다 호출하지 않는다.
2. 요청 시 draft·캡처 ID·대상 댓글 ID·style을 보관한다. 요청 중 초안/대상이 바뀌면 돌아온 제안을 폐기한다. Abort는 제공자 처리 중단/사용량 취소를 보장하지 않는다.
3. 제안 이유와 원문 인용을 함께 보여준다. ‘적용’은 사용자가 선택하며 원래 초안을 되돌릴 수 있어야 한다.
4. 실패하거나 제안이 없어도 사용자의 작성/게시를 막지 않는다. 서버가 자동 게시하지 않는다.
5. ‘다른 제안’ 요청 시 직전 text를 previous에 넣되 최대3개만 보낸다. 무한 재시도하지 않는다.

| HTTP/code | 처리 |
|---|---|
| 400 reply_guard_invalid_input | 입력 길이/출처/스타일 확인 |
| 503 reply_guard_not_configured | ReplyGuard 제공자·키 설정 필요, 본문 설정과 구별 |
| 429 reply_guard_busy | Retry-After 이후 사용자가 다시 시도 |
| 429 reply_guard_provider_http_429 | 제공자 사용량 제한, 초안 유지 |
| 502 reply_guard_provider_http_{status} | 제공자 거절; 원래 오류 코드 보존 |
| 504 reply_guard_timeout | 검토 시간 초과, 초안 유지 |
| 503 reply_guard_interrupted | 처리 중단 |
| 502 reply_guard_ungrounded / reply_guard_invalid_response | 안전하게 표시할 제안을 받지 못함; 초안 유지 |

모두 [공통 ProblemDetail](current-api.ts) 형식이다. 성공은200, Cache-Control:no-store. API에는 자동 교정·게시·글 전체 검증·오류 확률 값이 없다.

## original 응답을 기존 위젯에 연결

기존 `linkedContext`는 `ReaderLink.blocks`를 받으므로 original의 `sourceBlocks`를 연결한다. 새 본문 해설 단위 `readingUnits`를 원문처럼 넘기지 않는다.

```ts
const readerLink = {
  passages: result.passages,
  comments: result.comments,
  blocks: result.sourceBlocks,
  perspectives: result.perspectives,
}
// linkedContext(readerLink, field, draft, resolveSource)
// resolveSource는 캡처의 selector/text와 현재 DOM이 여전히 일치하는지 확인한다.
```

서버 URL은 기존 확장 경로에서 `scrollfact.replyGuard.server`로 전달한다. 현재 페이지의 분석 결과를 content script에 전달하고, 페이지 변경/분석 교체 시 예전 연결을 해제한다. 입력창의 댓글과 연결된 단일 원문이 확인되지 않으면 다른 댓글을 임의로 대상으로 선택하지 않는다.

검증: B672는 실제 Groq HTTP 두 건, B673은 그 저장 응답을 실제 위젯에서 재생한 브라우저 검사다. 검토용 댓글 textarea에서 원문 연결, 제안 표시, Tab/Enter 수동 적용, Command+Z 복원을 확인했다. 임의 사이트의 복잡한 편집기·새 프론트 전체 연결까지 보장한 검증은 아니다. 실패/미지원 시 원래 입력창은 계속 사용할 수 있어야 한다.

## 원문 대조와 사실 검증의 경계

ReplyGuard는 전달받은 원문과 초안의 차이를 다룹니다. 기사 자체의 사실 여부를 확인한 결과가 아닙니다. B679 지침은 제안에서 출처를 밝히고 초안에 없던 효과·찬성 이유를 덧붙이지 않도록 보완했습니다. 정확한 반대 의견이나 사용자의 직접 확인 진술에는 개입하지 않습니다. 짧은 실호출 3건을 확인했지만 의미 정확성이 보장되는 것은 아니며 사용자가 제안을 읽고 선택 적용해야 합니다.

## B684 검사·제안 기준

- 분석된 원문이 연결된 댓글 입력창에서 한글 조합이 끝나고1초간 입력이 멎으면 검토한다. 같은 입력창·동일 초안·동일 원문 맥락·동일 방식의 완료 결과는 재사용한다. 오류는 완료 결과로 캐시하지 않는다.
- 짧은 포커스 이동만으로 진행 중 검사를 중단하지 않는다. 다른 댓글 입력창으로 이동하거나 내용을 바꾸면 이전 결과의 적용을 막는다.
- `입력 중`, `원문과 대조 중`, `수정 제안 없음`, `검토 실패`를 구분한다. 체크 표시는 검토 후 수정 제안이 없다는 뜻이며 사실 인증이 아니다. 실패는 아이콘을 눌러 재시도하고 자동 반복 호출하지 않는다.
- 제안하려면 초안의 문제 구절과 실제 원문 인용, 그 사이의 범위·조건·발언자·확실성 차이가 있어야 한다. 반말, 비판, 찬반 차이 자체는 교정 사유가 아니다. 새로운 동의·양보·효과·의도를 덧붙이지 않는다.
- “나는 실명 공개 의무에도 찬성이야”처럼 한 문장으로 직접 자기 찬반만 밝힌 경우는 좁은 서버 배제 규칙으로 `needed:false, basis:"explicit_personal_position"`을 반환하며 외부 AI를 호출하지 않는다. 인용·원문 귀속·인과 설명·복수 문장이 섞이면 이 규칙으로 건너뛰지 않는다. basis는 추가 선택 필드다.
- 설명(reason)은 존댓말이며 제안 전문(text)은 사용자의 반말·존댓말·비판 강도를 유지한다. quote/draftQuote는 원문 그대로 유지한다. 존댓말 변환을 핑계로 수정 불필요한 의견에 개입하지 않는다.

### 2026-12-07 복구 동작

429/502/503/504는 서버에서 Retry-After에 맞춰 최대3회, 전체38초 안에서 재시도한다. 확장 프록시42초/위젯45초 기한을 사용한다. 성공 결과만 동일 입력·근거·style·previous 기준2분간 메모리에 보관한다. reason은240자, quote/draftQuote는400자까지 허용하며 원문의 정확 인용은 계속 검증한다. needed=false의 optional basis는 제안하지 않은 사유일 수 있으며 전체 사실 확인을 뜻하지 않는다. counterfactual_reading_withheld는 반어를 문자 그대로의 주장으로 정정하려는 잘못된 제안을 보류했다는 의미다.

댓글창 발견은 활성화가 아니다. 실제 포커스 때 원형 배지를 보이고, 포커스가 페이지로 나가면 숨긴다. 긴 상태 문구로 원형 배지를 확장하지 않는다.
