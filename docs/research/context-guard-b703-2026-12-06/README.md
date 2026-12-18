# B703 — 9사이트 원문 추출/브라우저 대응 회귀

단일 명시 본문 영역을 우선하도록 개선 후 저장 HTML9건을 실제 HtmlParser로 추출했다. 한국어 정책 글37→7개, 다른8개는 기존 개수 유지. 서울36/깃허브3+댓글4/NASA16/GOV.UK25/Microsoft75/Firefox22/한국어7/Discourse2+댓글6/Signal41. 총237본문·댓글. 개수 일치가 내용 완전성의 증명은 아니다.

실제 Chrome에서 원래 DOM을 유지하고 스크립트 실행만 차단한 뒤 production sourceSegments/sourceText로 전부 대조했다.237개 모두 고유 selector 및 정규화 원문 일치. 각사이트별 stdout/stderr는 browser-results.json에 저장했다. 저장 시점 HTML의 정확한 연결 검사이며 실시간 변경/설치 확장 종단/모든 웹사이트 보증은 아니다. 본문 소유영역 식별이 모호한 페이지, 그림만 있는 정보, 비동기 로딩은 별도 평가가 필요하다.
