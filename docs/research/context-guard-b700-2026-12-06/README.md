# B700 — 처음 보는 커뮤니티의 소유자 구분 실패와 복구

[Discourse Meta 공개 토론](https://meta.discourse.org/t/how-anonymous-is-the-anonymous-mode/229987)을 현재 파서에 적용했다. 수정 전54본문/0댓글, 질문·답변·AI요약·관련토론까지 본문으로 합쳐졌다. 이 입력으로 AI를 호출하지 않았다.

QAPage 안의 mainEntity Question에서 해당 itemscope에 속한 text를 원문으로 선택하도록 표준 microdata 지원을 추가했다. Answer는 별도 댓글이며 작성자도 각 scope에서 읽는다. 사이트URL/ID/클래스별 하드코딩 없이 처리한다. 하나의 질문 본문으로 특정할 수 없는 경우 임의 선택하지 않는다. JSON-LD 경로는 유지한다.

수정 후2질문 문단/6답변 및 각각 작성자8개를 보존했다. 원글 질문을 익명성 보장 주장으로 바꾸지 않았고 답글을 원글 작성자의 발언으로 합치지 않는다. 아직 AI 관점 분류/Context Guard 의미 평가 및 설치 확장 전체 흐름은 실행하지 않았으므로 제품 전체 통과라고 하지 않는다. 이 글은 이후 회귀 자료다.

브라우저 검사 중 댓글 인용이 aside 안에 있을 때 sourceText가 이를 제외하여 답글2개가 불일치했다. 댓글의 본문 정리 규칙을 서버와 일치시켜 인용·제목을 보존했다. 실제 Chrome 저장HTML에서 질문2+답글6 전체8개 고유 selector/본문 일치 확인.
