# B770 — 문단 전체 anchor 후보와 새 CERN 보도자료

## 구현

wholeParagraphAnchor는 기본 비활성 연구 옵션이다. 1200 UTF-16문자 이내의 anchor는 sourceId만 선택하고 서버가 해당 문단 원문 전체를 복원한다. 짧은 문단에 임의 part범위를 제출하면 거부한다. 더 긴 문단은 기존 명시적 part범위를 유지하며 전체 문단을 임의로 자르지 않는다. related 및 질문 answerEvidence는 기존 part주소 방식이다. 초기응답은 독립적인 유효카드를 보존하고, 보완은 기존 트랜잭션 경로를 유지한다.

긴 문단과 짧은 문단이 함께 있으면 schema anyOf로 분리한다. 이 혼합 스키마의 실제 제공자 호환성은 아직 미검증이며 단위테스트만 통과했다. 전체 문단 인용은 잘못된 sourceId나 의미 관계를 고치지 않는다. 여러 독립 주장이 같은 문단에 있을 때 안내가 충분히 구체적인지도 후속 평가가 필요하다.

## Zotero 회귀 시도

B769와 같은 원문·질문 옵션·Groq gpt-oss-120b medium에서 anchor계약만 변경해 요청했다. HTTP413 rate_limit_exceeded, TPM8000/requested16223/requestTooLarge. 0.358초,1HTTP,생성 결과·사용토큰 없음. 같은 요청을 재시도하거나 제한을 우회하지 않았다. 이전 B769는 비슷한 크기의 요청에 성공했지만 이번 거절 원인을 그 사실만으로 단정하지 않는다. 이번엔 실제 품질 비교를 수행하지 못했다.

## 첫 미사용 CERN 자료

[ALPHA experiment at CERN observes the influence of gravity on antimatter](https://home.cern/alpha-experiment-at-cern-observes-the-influence-of-gravity-on-antimatter/). 기존 연구자료 home.cern 기록 없음. HTML SHA256 `9541db45624dd2bd8d0ed390244e9023efb7c21e8b88a7367b8be9177973775b`. 원문과 첫 추출·사전검토항목은 tmp/context-guard-b770/fresh에 보존했다. prompt를 CERN에 맞춰 수정하지 않았다.

22구간 추출/Chrome22매핑일치. 주제·날짜·태그 및 뉴스목록 링크·검색결과없음 안내가 함께 수집됨. 본문 주요 연구내용은5~14에 보존. 사이트 전용 제거코드는 넣지 않았고 이 혼입을 실패/한계로 기록한다. 설치확장E2E 아님.

기본 운영 지침 + wholeParagraphAnchor(질문 옵션 비활성),GeminiHIGH 1HTTP200/18.721초/13565토큰. 카드1: section6 연구결과→section12 정밀도약20%g. anchor가6문단전체와 정확히 일치하며 관련인용은 실제정밀도문장. 이미6에서정밀도내라는조건을명시하지만12의수치를붙인설명은유효한구체화; 반드시필요한경고로간주하지않는다. ‘반수소 원소’라는표현은‘반수소 원자’보다부정확하고설명도딱딱해개선여지가있다.

사전 부정대조: 출구상하20/80%와정밀도20%g를혼동한카드없음,2024미래계획을완료결과로연결한카드없음,다른실험14를ALPHA결과근거로붙인카드없음,21·22뉴스목록안내는no_claim처리. 다만관련카드미생성은모든의미비교가정확했다는증명이아니며조건이명시된자료라카드0도가능한사례다.

목표미완료. Groq회귀비교미실시/긴문단혼합실호출미검증이므로기본채택·서버배포하지않는다. 서비스는B768유지. 다음Zotero에서실제문단선택·관계누락을추가검증하고혼합길이자료및새플랫폼평가를분리한다.
