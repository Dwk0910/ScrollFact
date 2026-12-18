# B771 — 포럼 댓글 수집 복구와 검토 범위 누락 발견

목표는 계속 진행 중이며 완료가 아니다.

## 기존 NASA 회귀

B703 NASA 자료에서 wholeParagraphAnchor 연구 옵션을 실호출했다. 짧은 문단과 1,339자 문단이 섞인 요청의 anyOf 계약은 수락됐다. Gemini 1회 HTTP 200, 15.617초, 12,555토큰. section-5→6의 LHS1140b 관측 시간과 구름·기간 조건 카드가 생성됐고 다른 행성의 조건을 섞지 않았다. 긴 section-7 자체를 anchor로 선택하지 않았으므로 긴 anchor 실호출 복원 성공이라고 해석하지 않는다. 연구 옵션 기본 비활성은 유지한다.

## 처음 사용한 포럼의 최초 실패

- 원본: https://forums.zotero.org/discussion/130328/bug-report-unable-to-syncronize-with-web-storage
- HTML SHA256: 0379d204e9a106b1c53e8adc9e689d4a509426b105173acfc17c9ab163a1b085
- 최초: 본문 7개에 작성자·날짜·로그인 안내가 섞였고 댓글은 0개였다.
- 실제 HTML에는 별도 댓글 메시지 12개가 있다. 최초 결과는 tmp/context-guard-b771/forum/before-*에 보존했다.

## 수정 및 회귀

ForumMarkup은 도메인이 아니라 Vanilla의 ItemDiscussion/ItemComment, 고유 ID, 직접 자식 헤더와 Message 계층을 함께 확인한다. 기존 노드에 내부 표식만 추가하며 DOM 노드·순서·원문 텍스트를 바꾸지 않는다. 주 게시글이 유일할 때 본문으로 선택하고, 댓글별 작성자를 연결한다. 숨김·인용 속 가짜 댓글·구조가 없는 Message를 독립 댓글로 받아들이지 않는다.

수정 후 본문 3개, 댓글 12개, 각 작성자 연결을 확인했다. 실제 Chrome에서 원본 HTML과 운영 sourceSegments/sourceText로 15개 모두 유일한 위치 및 텍스트 일치. 설치된 확장 전체 E2E 검증은 아니다. 회귀 테스트 2개 추가. 전체 718개 중 705 통과, 13 환경 의존 제외, 실패 0. bootJar 성공.

## AI 검토 평가의 범위 오류 — 성공으로 계산하지 않음

수집 수정 후 화자·현재/과거 설정·Report ID/Debug ID 구분 체크를 먼저 기록하고 운영 ContextGuardReviewer를 호출했다. 첫 503 뒤 공통 재시도로 200, 총 2 HTTP / 6.875초 / 4,316토큰. 그러나 요청을 확인하니 ContextGuard는 의도적으로 ReadingNarrative.body만 사용하여 본문 3개와 제목만 전송했다. 댓글 12개는 사례 파일에는 있으나 검토 범위에서 빠졌다. 카드 0·completed는 본문 범위 결과이며 댓글 의미 품질 성공 증거가 아니다. 잘못된 범위로 진행된 실험으로 기록한다.

본문 Context Guard와 댓글 관점 분석의 계약을 구분해야 한다. 댓글을 단순히 본문으로 위장해서 재실험하지 않는다. 다음 작업은 댓글 관점 분석의 실제 운영 경로와 원문 근거 검증 범위를 확인하고, 주 게시글과 답글을 함께 읽어야 하는 플랫폼에서 검토 범위를 명시하는 것이다. 긴 답글 속 인용 절차와 작성자의 답변도 구분해야 한다.

## 반영 및 남은 문제

검증한 포럼 수집 수정은 tmp/runtime-b771 서버에 반영한다. API 키/계정 데이터는 유지하며 deployment.json에서 확인한다. ContextQuestionReview/wholeParagraphAnchor 연구 옵션은 기본 비활성 유지. 새 포럼의 최초 추출 실패와 수정 후 회귀를 분리했고, 아직 댓글의 의미 누락·오연결 검증은 완료하지 않았다. 몇 사례의 성공으로 전체 목표를 완료 처리하지 않는다.

이번 생성 사용량: 총 3 HTTP(200 두 번,503 한 번), 알려진 토큰 16,871. 상세 usage.json. 원본·사전 체크·실제 요청·응답은 tmp/context-guard-b771에 보관한다.
