# B705 — 미사용 MDN 긴 문서 추출 실패

[MDN HTTP caching](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Caching)을 처음 수집하고 no-cache/no-store, 기존응답저장/재사용, private/shared 구분 기준을 AI호출 전에 고정했다. 원문을 임의로 일부 자르지 않았다.

현 파서는 document_too_complex로 중단했다. 실제 scope/collect 로직을 오프라인 진단한 결과 main에서241개구간31,405자를 수집했다. 끝에 기여안내 등 잡음이 조금 있지만 본문 자체가 길다. 20만자 상한이 아니라200문단 상한이다. API/AI호출은0회이며 분석성공으로 계산하지 않는다.

이 실패는 남아 있다. 단순히 상한만 늘리면 기존 원문분석 입력/출력·검토·원문맵 계약 전체가 감당하는지 확인되지 않는다. 다음에는 긴 문서의 원문ID와 먼 조건참조를 보존한 채 처리범위를 확장하고, 전체를 빠뜨리지 않는지 실제생성 및 원문맵까지 평가해야 한다. 이 글은 이후회귀자료로만 사용한다.
