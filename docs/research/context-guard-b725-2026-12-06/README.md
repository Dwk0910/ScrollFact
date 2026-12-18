# B725 — 본문에서 참조한 footer 각주 보존과 운영 반영

B724에서 발견한 각주 누락을 수정했다. `ReferencedFooterNotes`는 문서의 main/article 영역에서 footer 안의 고유 ID로 향하는 링크를 찾는다. 각주에서 원래 링크로 돌아오는 연결이 있거나 명시적 doc-noteref/doc-footnote/doc-endnote 역할이 있어야 한다. 숨김·중복 ID·댓글·메뉴는 제외한다. 사이트 footer 전체를 수집하지 않으며 DOM을 변경하거나 복제하지 않는다.

HtmlParser는 해당 각주 내부만 footer 제외 규칙의 예외로 처리한다. 그 안의 메뉴·양식 등은 계속 제외한다. SourceReferenceContext는 각주 전체 wrapper에 대한 참조를 여러 split 구간으로 연결할 수 있게 했다. wrapper 안쪽 일부를 가리킬 때 어느 split인지 확정할 수 없는 경우에는 여전히 연결하지 않는다. 이는 참조 위치의 보존이며 의미상 적용 여부의 판정이 아니다.

## 검증

새 일반 회귀4개: 역방향 각주 복구/푸터 메뉴 배제, 명시 역할·인코딩 ID, 일반 링크·숨김·중복 ID 제외, 읽기 영역 밖 사이트 footer 및 각주 내부 메뉴 제외. 기존 참조 검사도 통과. 전체617개 중604통과13조건부skip/실패0,bootJar 성공.

CC 실제 HTML은18→29구간으로 바뀌었다. 작성자 각주5개와 각주 내 추가 자료 링크가 복구됐고, 본문에서 각주로 향하는 참조5개가 생성됐다. Chrome에서 운영 source mapping으로29/29 원문 연결 일치. 설치 확장 전체 동작 검증은 아니다. 본문·각주에 남은 More info/안내 링크 잡음은 숨기지 않고 기록한다.

기존9개사이트(NASA/GOV.UK/Microsoft/Firefox/서울/대한민국정책/GitHub/Discourse/Signal) 저장 원문을 다시 추출했다. 본문 및 댓글의 ID·텍스트·selector가 모두 이전과 동일했다. 구간 연결 성공이나 동일 결과가 원문 의미 완전성을 증명하는 것은 아니다. 이번 실AI호출0회.

## 로컬 서버 반영

B724 본문 영역 선택 및 이번 각주 보존 수정을 검증한 JAR로 로컬 서버 재시작. `tmp/runtime-b725/scrollfact.jar`, launcher21220, health 정상, 암호화 local_profiles 전체행 해시 전후 동일. 기존 Gemini/Groq 설정 유지. JAR SHA는 deployment-check.json에 기록했다. 목록 AI 검토/보완 및 카드 감사 후보는 연구용으로 유지한다.

## 남은 범위

각주 역할/역방향 링크가 없는 footer 각주와 같은 페이지 절대주소#fragment는 이번 규칙에 포함되지 않는다. CC의 의미 분석과 보완은 아직 실행하지 않았다. 다음은 복구한 원문과 각주에서 버전별 조건을 섞지 않는지, 공동 조건·예외를 누락하지 않는지 고정된 의미 후보로 평가한다. 전체 목표는 미완료다.
