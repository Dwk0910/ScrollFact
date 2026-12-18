# ReplyGuard v2 — 1차 구현 (2026-12-08)

`POST /v1/reader/reply-guard`는 원문 대조/논리 검토이며 외부 사실 확인 API가 아니다. 모델은 패치와 안내만 생성하고 서버가 최종 댓글을 조립한다. 이번 버전은 모든 패치를 한 묶음으로 적용한다. 패치별 선택과 의존성 편집 UI는 후속 범위다.

## 요청

기존 `draft`, `sources`, `style`, `previous`, `userRequest` 유지. 새 클라이언트는 `requestId`(UUID), `draftVersion`(초안 SHA-256), `sourceVersion`(전달 sources JSON SHA-256)을 보낸다. 서버는 이를 응답에 그대로 돌려준다. 해시는 본문 검증을 대체하지 않으며, 클라이언트는 요청 ID 및 두 버전과 현재 초안/연결 원문을 다시 비교한다.

`style=0` 자동, 1 쟁점 확인, 2 기존 주장·근거 명확화, 3 직접 요청. UI 템플릿은 style=3과 실제 요청 문구를 전달한다. 원문과 댓글은 로그/DB에 저장하지 않는다. 서버의 단기 메모리 캐시는 기존 정책을 유지하고 프롬프트·모델·제공자를 키에 포함한다. requestId는 캐시 키에서 제외하되 응답마다 최신 요청 ID를 붙인다.

## 결과 상태

| status | needed | 화면 |
|---|---|---|
| suggestions_available | true | 검증된 수정 제안과 diff, 사용자 적용 버튼 |
| no_issue | false | 체크, 클릭하면 수정 불필요 이유 |
| no_useful_edit | false | 중립적인 안내 표시, findings, 적용 버튼 없음 |
| request_already_satisfied | false | 요청이 이미 충족된 이유, 적용 버튼 없음 |
| review_incomplete | false | 서버가 잘못된 반어 해석/말투 변경을 발견해 보류한 상태. 체크 없음 |

마지막 상태는 모델이 생성하는 의미 판정이 아니라 서버의 보류 결과다. 제공자/네트워크/패치 검증 오류는 HTTP 오류로 유지하며 no_issue로 변환하지 않는다.

## 수정·안내 계약

모델 응답은 `schemaVersion:2`, `needed`, `status`, `reason`, `edits`, `findings`만 생성한다. 최종 `text`는 생성하지 않는다.

각 edit: `id`, `operation`(insert/replace/delete), `placement`, `issue`, `draftQuote`, `replacement`, `evidenceKind`, `sourceId`, `quote`, `reason`.
각 finding: edit에서 operation/placement/replacement를 제외한 필드. 적용되지 않은 문제를 안내한다. 적용 가능한 edits와 남은 findings는 함께 존재할 수 있다.

- source: 실제 sourceId와 정확한 연속 quote 필수.
- logic: 근거 없는 인과관계/논리적 비약/일반화/의도 추측만 허용. sourceId/quote는 빈 문자열. 원문에 없다는 이유만으로 오류라는 뜻이 아니다.
- user_request: 명시적 표현 다듬기에만 허용. sourceId/quote 빈 문자열.
- insert: draftQuote는 바꾸지 않는 유일한 원문 기준 구절. placement는 before/after이며 replacement에는 추가할 문자만 담는다. 서버 start=end인 0길이 구간에 삽입한다.
- delete: replacement는 반드시 빈 문자열, placement는 빈 문자열.
- replace: replacement는 공백 이외의 텍스트 필요, placement는 빈 문자열. 구버전 replace/delete의 placement 생략은 허용한다.
- 최대 edits 8개/findings 8개. 전체 삭제를 안내로 바꾸면 서버 findings는 최대 16개.
- reason 각각 240자, draftQuote/replacement 4000자, source quote 400자 상한.
- 자동 검토의 표현 다듬기는 거절한다.

서버는 모든 구간을 원본 draft에서 찾고, 유일성·겹침·허용 타입·인용·결과 길이를 검사한다. 원본 기준 UTF-16 `start/end`를 각 edit에 추가하고 뒤에서부터 적용하여 `text`를 생성한다. 모델이 보낸 text는 사용하지 않는다. 결과가 공백/문장부호뿐이면 edits를 findings로 옮겨 no_useful_edit를 반환하고 text에는 원래 초안을 둔다.

서버 응답에는 `applicationMode:"atomic"`, 서버 생성 `text`, provider, 요청 식별값이 추가된다. 이전 화면의 호환을 위해 첫 edit의 issue/draftQuote/sourceId/quote/replacement도 상위에 제공하지만 새 클라이언트는 edits/findings를 읽어야 한다. legacy provider 응답은 제한된 변환 경로를 거쳐 검증한다. 승인 예시 4쌍은 문장 의미를 바꾸지 않고 새 형식으로 실제 요청에 포함된다.

## 클라이언트 적용

클라이언트도 구간·인용·상태·겹침을 재검사하고 edits로 text를 독립적으로 조립해 서버 text와 비교한다. 현재 댓글/원문이 요청 당시와 다르면 폐기한다. 적용 직전에도 확인한다. 사용자가 버튼/Enter로 선택하기 전에는 댓글을 바꾸거나 게시하지 않는다.

변경 내역과 실제 입력창 적용은 서버에서 검증한 같은 edits를 사용한다. 완성된 AI 문장으로 diff를 역산하지 않는다. 사용자가 제안 문장을 직접 편집한 경우에만 새 문장과 원본의 diff를 계산한다. findings는 별도 안내 목록이다. no_useful_edit/review_incomplete에는 적용 버튼과 체크 표시를 주지 않는다. 정상 수정 불필요는 기존 원형 체크를 유지한다. 사용자가 추천 문장을 직접 편집하는 기능은 유지한다.

브라우저 실행취소가 보존되지만 구간 수에 따라 Ctrl/Cmd+Z를 여러 번 눌러야 할 수 있다. 로컬 Chrome의 두 구간 수정 사례는 두 번이었다. 한 번의 undo 트랜잭션 및 독립 패치 선택은 이번 버전에서 보장하지 않는다.

## 검증 범위

백엔드 전체 테스트 1143개 중 1123 통과/20 생략, bootJar 성공. 프론트 API65/feed6/Reply20, lint/build/check:extension 통과. 로컬 실제 위젯+제어 응답으로 포커스 전 숨김, 중립 안내/체크 구분, 원형 버튼, 적용 버튼 유무, 다중 교체·삭제 및 undo 확인.

실제 NVIDIA 생성 검사는 아직 실행하지 못했다. 자동 승인 검토가 정치 댓글 등 구체적인 테스트 payload 외부 전송 승인을 요구해 중단됐고, 사용자에게 범위를 질문했다. 따라서 새 지침의 실제 의미 품질 개선·응답 속도·성공률은 아직 측정하지 않았다. 구조 검증이 패치 내부의 입장 보존이나 논리적 타당성까지 증명하지는 않는다.


## 2026-12-08: 실시간 HTTP 스트림과 폴백

운영 확장은 `POST /v1/reader/reply-guard/stream`을 사용한다. 기존 JSON POST도 호환용으로 유지한다. 입력 계약은 동일하고, 선택 헤더 `X-Reply-Session`은 브라우저 탭/프레임마다 생성한 불투명 UUID다. 같은 세션의 새 요청은 이전 서버 작업을 취소한다. API 키나 사용자 ID를 이 헤더로 보내지 않는다.

응답은 `text/event-stream`, `Cache-Control: no-store`, `X-Accel-Buffering: no`다. 이벤트 형식:

```text
event: status
data: {"stage":"reviewing","attempt":1}

event: draft
data: {"attempt":1,"text":"상대방은 쉬는 시간의 사용을 이야기해요."}

event: status
data: {"stage":"fallback","attempt":2}

event: result
data: {"schemaVersion":2,"requestId":"...","draftVersion":"...","sourceVersion":"...","status":"...","edits":[],"findings":[]}
```

`draft.text`는 현재 시도의 누적 표시용 텍스트이며 완성된 수정안이 아니다. 서버는 모델의 공개 reason만 추출하고, 추론 토큰·내부 ID·원문 인용은 스트리밍하지 않는다. replacement는 패치 검증 후 최종 결과에서만 표시한다. 새 attempt가 시작되면 이전 임시 텍스트를 지운다. 답변 전에는 원형 버튼 로딩, 첫 draft에서 패널 확대, 최종 result에서만 기존 v2 구간·인용·버전 검증 후 적용을 허용한다. 포커스를 입력창에서 빼앗지 않는다. 실패/연결 종료를 정상 체크로 표시하면 안 된다.

키가 설정된 후보만 사용한다. 현재 운영 순서는 NVIDIA Super → Groq GPT-OSS 20B → Groq GPT-OSS 120B. 후보당 최대 6.5초, 전체 모델 요청 예산 20초. 실패한 후보에서 잠들며 반복하지 않으며 429의 Retry-After/짧은 장애 대기 기간은 이후 요청에서 후보를 건너뛰는 데 사용한다. 모든 후보가 실패하면 `review_incomplete`로 종료하며, 검사 성공을 의미하는 체크를 표시하지 않는다. 과금/할당량을 우회하는 다른 계정 자동회전은 도입하지 않았다. Together는 마지막 인증 실패 상태라 자동 연결하지 않았다.

입력 종료: 마지막 실제 변경에서 650ms 후 시작한다. 조합 중 입력은 보내지 않고 compositionend 또는 최종 isComposing=false input/keyup에서 마무리한다. 동일 내용의 중복 이벤트와 생성 해설 갱신은 검토를 재시작하지 않는다. 새 초안은 이전 스트림을 무효화한다.

검증: 로컬 제공자 SSE → 실제 Spring SSE → 클라이언트 파서의 스트림·최종 계약 검사, 실제 Chrome 위젯의 IME/첫 텍스트 확대/검증 전 적용 차단/새 초안 전환을 확인했다. 실 API 합성 도서관 사례 1건은 첫 draft 1,076ms/최종 11,742ms, NVIDIA 형식 거절→Groq20B 시간 제한→Groq120B 완료였다. 이는 1건의 서버 수신 수치이며 일반 성공률·사용자 화면 페인트 지연을 보증하지 않는다. 해당 출력에는 원문에 없는 ‘월요일에만’이라는 한정이 생겨 의미 품질은 여전히 별도 개선 대상이다.


## 2026-12-08 후속: 실제 추가·삭제·교체 계약

모델에 전체 댓글을 먼저 쓴 뒤 diff를 찾지 말고 원문에서 필요한 연산부터 결정하도록 요청한다. 삽입만/삭제만으로 문제를 해결할 수 있으면 대체 문장을 만들지 않는다. 사용자 요구를 반대 질문으로 뒤집는 일부 한국어 형태를 서버가 거절하여 다음 모델로 넘긴다. 이 형태 검사는 완전한 의미 검증이 아니다.

새 비개인 합성 입력 두 건의 실제 운영 SSE 검사: 조건 삽입 5,716ms(첫 설명 745ms, NVIDIA 형식 거절 후 Groq 자동 전환), 문장 삭제 2,006ms(첫 설명 422ms, NVIDIA). 나머지 반대/찬성 입장은 보존됐다. 삽입 결과는 괄호 문구, 삭제 결과에는 선행 공백이 남아 문장 다듬기 완성까지 뜻하지 않는다. 이번 문장들을 모범 답안으로 프롬프트에 추가하지 않았다. 로컬 Chrome의 textarea/contenteditable 각각에서 삽입/삭제 표시·적용·undo를 확인했으며 설치된 Whale의 새 빌드 검사는 별도다.

## 2026-12-09 추가

- 세 기본 탭은 style0/1/2, 추가 요청은 style3+userRequest. 모든 탭에서 원래 입장을 보존한다.
- sources 최대5. 핵심 문단3개/상대댓글 외에 DOM과 일치한 나머지 본문을 `scrollfact-article-context`로 전달할 수 있다. 전체 추가 예산6,000자. 생성 summary는 사실 근거가 아니다.
- 문제 구절의 삭제만으로 충분하면 operation=delete, replacement="". 대체 주장이나 기사 요약을 넣지 않는다. 원문에서 패치를 적용한 결과만 채택한다.
- 승인 예시의 실제 wire 포함을 테스트한다. 2026-12-09 사용자가 교정한 시간범위 삭제 사례를 추가했다. 모범답안의 무단 확장은 금지한다.
