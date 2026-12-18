# B697 — 미사용 Firefox 문서 의미 연결 실패

[원문](https://www.firefox.com/en-US/features/total-cookie-protection/). 코드/프롬프트 수정에 사용하지 않은 글을 현재 추출기로 처리하고, expectations.json을 생성 호출 전에 기록했다. 추출22개 중 마지막2개는 다운로드/뉴스레터 잡음이며 핵심 조건은 존재한다. Mozilla 도움말 URL은 접근 확인 화면을 받아 평가에서 제외했다.

실제 ContextGuardReviewer 1회,17.157초, 입력2,801 / 출력·추론7,031토큰. API completed는 품질 통과가 아니다. 본문 전체 해설/의견/설치 확장 종단은 실행하지 않았다.

- 기본 활성화(section-1)와 Standard ETP(section-14)의 범위 연결은 원문에 부합한다. 다른 모드에서는 불가능하다는 뜻으로 강화하면 안 된다.
- Storage Access API 예외(section-13)를 일반적인 first-party 쿠키 기능(section-12)에 붙였다. 정작 넓은 격리 주장(section-3/4)과의 연결은 없다. 핵심 조건 연결 누락 및 잘못된 연결 대상 선택으로 **품질 실패**다.
- reviewed 전체/빈 unreviewed여도 의미 완전성은 보장되지 않는다는 실제 반례다.

다음 수정은 같은 주제의 인접 문단을 연결하는 것이 아니라 예외 때문에 해석이 달라지는 주장 자체를 선택하도록 해야 한다. 이 문서는 이제 회귀 자료이며 이후 처음 보는 글 성적으로 재사용하지 않는다.
