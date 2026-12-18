# B855 원문·추출·입력 범위 감사

질문 15구간과 답변 2개를 합치면 사전 31개 읽기 단위가 모두 보존됐다. 원본 DOM의 선택자 17개가 유일하게 맞고, 정규화 후 전체 게시글 3개의 텍스트가 일치한다. 코드 3개의 내부 들여쓰기/줄바꿈과 inline code 8개의 UTF-16 위치도 맞는다. 질문자 danielsoutar, 답변자 ffevotte/mkitti의 화자 연결과 게시물 순서가 정확하다.

필수 관계 2개에 필요한 조건은 모두 comment-1(ffevotte)의 답변에 있다. 현재 Context Guard는 제목+본문 15개만 주소화하고 운영 경로는 댓글 context도 제거한다. 답변 텍스트 추출 실패가 아니라 **대화 전체 사전 기준과 본문 전용 기능 사이의 입력 범위 불일치**다. AI 호출은 0회이며 의미 품질을 채점하지 않는다.

| 사전 관계 | 질문/주장 | 조건/주의 | 현재 Context Guard에서 가능 |
| --- | --- | --- | --- |
| instantiate와 Manifest 상태 | section-7 또는 comment-1의 일반 소개 | comment-1의 역할·상태 구분 | 아니오 |
| Manifest 재생성과 .julia 전체 삭제 구분 | section-8, 대조 section-7 | comment-1의 손실 가능성 및 새 사용자 상황 설명 | 아니오 |

인용 5개는 quotations로도 보존된다. 다만 질문자 인용 4개의 이름은 원문 텍스트에만 남고, 구조화된 quotations에는 인용자·topic·post 정보가 없다. 외부 topic93372의 미리보기는 현재 스레드의 세 번째 답글로 중복 추출되지 않았지만 외부 인용 역할/링크는 별도 정보로 유지되지 않는다. 전체 답변 작성자가 ffevotte라는 사실이 인용까지 자신의 주장이라는 뜻은 아니다.

게시글별 작성·수정 시각과 acceptedAnswer 역할은 context에 보존되지 않는다. 특히 두 번째 답변의 수정은 세 번째 게시물 생성보다 늦어 읽기/반박 순서를 추정하면 안 된다. 질문의 목록 구조는 유지되지만 답글의 목록·pre 유형은 별도 source 구조가 아니다. 코드 원문 자체의 내용/서식은 보존됐다.

사전 기준은 변경하지 않았고 답글을 본문 저자의 말로 합치지 않았다. 원본/기준 등 동결 파일 11개 해시는 모두 일치한다. 다음 단계는 화자·인용·답글 범위를 보존하는 전체 대화 경로를 정한 뒤 별도 평가하는 것이다. 단순히 현재 본문만 호출해 2개 관계를 AI가 놓쳤다고 판정하지 않는다.

전수 대조는 [JSON](static-source-audit.json), 기준 매핑은 [매핑 JSON](expectations-mapped.json), 변경하지 않은 기준은 [원본 기준](expectations-text.json)에 있다. 운영 파서/AI/Gradle 재실행 및 앱 코드 변경은 하지 않았다. 브라우저 실동작·최신 Julia 지식 검증은 범위 밖이다.

## 31개 원문 단위 전수 매핑

| 원문 단위 | 추출 source | 화자 | 역할 | 결과 |
| --- | --- | --- | --- | --- |
| post-1-unit-01 | section-1 | danielsoutar | own_post_text | 보존 |
| post-1-unit-02 | section-2 | danielsoutar | own_post_text | 보존 |
| post-1-unit-03 | section-3 | danielsoutar | code_example | 보존 |
| post-1-unit-04 | section-4 | danielsoutar | own_post_text | 보존 |
| post-1-unit-05 | section-5 | danielsoutar | code_example | 보존 |
| post-1-unit-06 | section-6 | danielsoutar | own_post_text | 보존 |
| post-1-unit-07 | section-7 | danielsoutar | own_post_text | 보존 |
| post-1-unit-08 | section-8 | danielsoutar | own_post_text | 보존 |
| post-1-unit-09 | section-9 | danielsoutar | own_post_text | 보존 |
| post-1-unit-10 | section-10 | danielsoutar | own_post_text | 보존 |
| post-1-unit-11 | section-11 | danielsoutar | own_post_text | 보존 |
| post-1-unit-12 | section-12 | danielsoutar | own_post_text | 보존 |
| post-1-unit-13 | section-13 | danielsoutar | own_post_text | 보존 |
| post-1-unit-14 | section-14 | danielsoutar | own_post_text | 보존 |
| post-1-unit-15 | section-15 | danielsoutar | own_post_text | 보존 |
| post-2-unit-01 | comment-1 | ffevotte | quoted_question | 보존 |
| post-2-unit-02 | comment-1 | ffevotte | own_post_text | 보존 |
| post-2-unit-03 | comment-1 | ffevotte | own_post_text | 보존 |
| post-2-unit-04 | comment-1 | ffevotte | own_post_text | 보존 |
| post-2-unit-05 | comment-1 | ffevotte | quoted_question | 보존 |
| post-2-unit-06 | comment-1 | ffevotte | own_post_text | 보존 |
| post-2-unit-07 | comment-1 | ffevotte | own_post_text | 보존 |
| post-2-unit-08 | comment-1 | ffevotte | quoted_question | 보존 |
| post-2-unit-09 | comment-1 | ffevotte | own_post_text | 보존 |
| post-2-unit-10 | comment-1 | ffevotte | quoted_question | 보존 |
| post-2-unit-11 | comment-1 | ffevotte | own_post_text | 보존 |
| post-2-unit-12 | comment-1 | ffevotte | own_post_text | 보존 |
| post-2-unit-13 | comment-1 | ffevotte | external_thread_quote | 보존 |
| post-3-unit-01 | comment-2 | mkitti | own_post_text | 보존 |
| post-3-unit-02 | comment-2 | mkitti | pasted_help_reference | 보존 |
| post-3-unit-03 | comment-2 | mkitti | own_post_text | 보존 |
