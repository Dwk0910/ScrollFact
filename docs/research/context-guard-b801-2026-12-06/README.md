# B801 — 처음 보는 Proton 안내문에서도 조건 연결 누락

B800은 관계유형 후보를 구현·회귀검증하고 의미오류를 분리한 progress였다. 새 사이트의 [계정 삭제 안내](https://proton.me/support/delete-account)를 수집했다. 수집 전 docs/research, tmp/context-guard-*, backend 테스트자료에서 정확URL 검색 결과 없음. 이후 수정에 사용하면 개발자료로 전환한다.

## 추출과 사전 기준

공개HTML 310KB 내외, SHA와 운영 parseOriginal 결과를 보존했다. 본문12구간을 원문과 대조했으며 본문 누락은 관측되지 않았다. 지원·연락처5구간도 추출되는 잡음이 있다. 3이미지/8링크. 브라우저DOM·스크롤위치 연결은 이번 검사에 포함하지 않았다.

호출 전 expected-before-call.json으로 (1)실제 삭제 단계의 웹/데스크톱 제한 연결 (2)삭제 확인 뒤 추가 인증 가능성과2FA활성화조건 연결을 정했다. 계정삭제와사용자명재사용금지를모순으로만들지않기,도메인변경유료플랜을삭제자격으로오연결하지않기,연락처를조건으로쓰지않기를 음성 기준으로 두었다. 이 기준파일은AI입력에넣지않았다.

## 실호출

현재 ContextGuardReviewer 경로, 전체예시전달검사를통과한요청, 실제HIGH설정. 1HTTP200/12.843초(HTTP12.300초),입력29381/최종773/추론4182=34336보고토큰. 카드0/미검토0/completed이나필수연결0/2. 모든행동단계와조건문단을각각self_contained로처리했다. 오연결은관측되지않았지만빈결과이므로품질성공으로집계하지않는다.

## 기존 구현 대조와 다음 경계

ContextGuardConditionLinker와ContextGuardQualificationAudit는이미claimAction/qualifierAction에행위자·방법·대상·결과를적게하고same_action/narrows_general/different_action/uncertain을분류한다. ConditionClaimReview도원문별로전체조건을대조한다. 따라서이것을새해결책처럼재구현하지않는다. 최근B796~B800의쌍진단은후보가제공되어도오연결이발생함을보여준다. 본문수집문제·자동관계발견·관계의미판정·설명근거충분성을분리한평가가필요하다.

이번에는코드수정/운영승격없음. 준비·추출·실호출러너는성공했지만의미평가실패다. 최신전체회귀는B800의751개738통과13생략/bootJar성공. 같은자료재호출은하지않았고,서버B782유지/전체목표미완료다.
