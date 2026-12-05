# 해설·관점 품질 검토 자료

이 폴더의 JSON은 연구를 위해 작성한 합성 원문이다. 실존 사용자의 댓글이나 키·계정 데이터가 아니다. `reviewCriteria`는 사람이 결과를 읽을 때 확인할 의미 기준이며, 해당 문자열이 출력에 있는지만 검사하는 정답 판정기가 아니다.

후속 묶음 `mixed-target-comments`, `quoted-opposition-comments`, `hours-reasons-comments`, `filled-template`, `unfilled-template`는 2026-12-03 연구 후 저장했다. 이미 모델 비교에 사용했으므로 이후 실험에서 새로운 holdout이라고 부르면 안 된다. 기존 `split=holdout` 자료도 처음 사용한 이후에는 개발 중 관찰한 자료다.

평가 시 구분할 것:

1. HTTP 응답 완료 여부
2. JSON·원문 ID·인용 연결의 계약 통과 여부
3. 인물·수치·조건·시점·발언자·판단 대상의 보존 여부
4. 같은 입장과 이유의 댓글을 합치고, 다른 입장이나 이유는 구별했는지
5. 해설만 읽어도 원문을 읽었을 때와 같은 핵심 질문에 답할 수 있는지

실제 Naver 기사·Rust·Kubernetes·GitHub·Stack Overflow 자료는 출처를 연구 일지에 기록하고 원본과 응답은 로컬 ignored 연구 폴더에 보관했다. 원본 링크를 삭제한 연구용 사본이나 수동 구성한 본문/댓글을 실제 페이지 추출 성공으로 세면 안 된다.

일반 `:backend:test`는 실제 API를 부르지 않는다. `QualityResearchRunnerTest`는 `SCROLLFACT_QUALITY_PLAN`이 지정된 경우에만 실행한다. 재실행은 절대경로 plan과 `--rerun-tasks`를 사용한다. 동일 label을 다시 사용하면 ledger가 중복 호출을 방지한다. 현재 runner의 여러 실험 계약은 운영 API와 다르며 `production-*` 계약만 해당 운영 메서드 자체를 호출한다.

실호출을 재개할 때는 해당 프로젝트의 무료/유료 등급과 사용자 허용 범위를 확인하고, 키는 저장소 밖 또는 ignored 로컬 파일에서만 읽는다. DB는 읽기 전용으로 연다. API 키·계정 DB·개인 설정·전체 응답 폴더를 테스트 자료와 함께 커밋하지 않는다.


`fresh-cutoff`, `fresh-scope`, `fresh-quotation`은 Q76 생성 전에 핵심 질문을 고정한 새 합성 자료였다. 첫 결과 검토 후에는 개발용 자료로 전환했다. 문서 길이·형식이 단순하므로 실제 장문 오류를 해결했다는 근거로 일반화하면 안 된다.


## 같은 메서드를 한 건 재실행하기

저장된 활성 Gemini 계정이 무료 프로젝트인지 확인한 뒤 사용한다. 실행 중인 서버의 활성 계정 설정을 바꾸거나 키를 출력하는 명령은 아니다. DB 복호화에 필요한 기존 로컬 환경도 있어야 한다. 다른 컴퓨터에 DB만 복사하면 키 복호화가 가능하다고 가정하지 않는다.

저장소 루트에서 아래 Python 코드를 실행하면 ignored 작업 폴더에 합성 자료와 단일 작업 계획을 만든다. 실제 API 호출은 그 다음 Gradle 명령에서 시작한다. 같은 label은 중복 실행되지 않으므로 반복 비교 시 label을 새 값으로 바꾼다. 실제 실험을 수행한 뒤에는 처음 보는 자료라고 집계하지 않는다.

```python
import json
from pathlib import Path

repo = Path.cwd()
work = repo / "tmp" / "quality-replay"
work.mkdir(parents=True, exist_ok=True)
fixture = repo / "backend/ScrollFact/src/test/resources/quality/fresh-cutoff.json"
(work / "input.json").write_bytes(fixture.read_bytes())
(work / "no-overlay.txt").write_text("", encoding="utf-8")
plan = {
    "freeTierConfirmed": True,
    "maximumHttpCalls": 4,
    "maximumCallsPerTask": 4,
    "database": str(repo / "backend/ScrollFact/scrollfact.db"),
    "tasks": [{
        "label": "replay-cutoff-r1",
        "model": "gemini-3.5-flash-lite",
        "credential": "existing",
        "case": "input.json",
        "prompt": "no-overlay.txt",
        "contract": "production-narrative"
    }]
}
(work / "plan.json").write_text(json.dumps(plan, indent=2), encoding="utf-8")
```

macOS/Linux:

```sh
SCROLLFACT_QUALITY_PLAN="$PWD/tmp/quality-replay/plan.json" ./gradlew :backend:test --tests '*QualityResearchRunnerTest' --rerun-tasks
```

Windows PowerShell:

```powershell
$env:SCROLLFACT_QUALITY_PLAN = (Resolve-Path 'tmp/quality-replay/plan.json').Path
try {
    .\gradlew.bat :backend:test --tests '*QualityResearchRunnerTest' --rerun-tasks
} finally {
    Remove-Item Env:SCROLLFACT_QUALITY_PLAN
}
```

`ledger.json`의 완료 여부와 오류를 먼저 보고, `*-completion.json`의 해설을 입력 `reviewCriteria`와 사람이 대조한다. 요청에 정답 기준을 전달하지 않는다. Gradle 작업 성공만으로 API 작업이나 의미 평가가 모두 통과했다고 판단하지 않는다. 실제 결과 상태는 ledger에서 확인한다. 위 명령은 기존 `reader`의 전체 화면·이미지·댓글 연결을 검증하는 명령이 아니다.

### R2 의견 조건·그룹 평가 자료

- `r2-b19-language-controls.json`: NASA 관리 주체 관계를 단독 쌍/언어별로 비교한 통제 자료. 외부 사실 검증 성능 평가가 아니다.
- `r2-b20-multi-target-library.json`: 그룹 단계만 분리 평가하는 수동 입장 주석. 이후 B22에서 실제 원문 추출도 별도로 검사했다.
- `r2-b22-translation-forum.json`, `r2-b24-app-conditions.json`: 복수 정책·조건부 허용·예외·질문·인용 전용 댓글을 포함한 합성 사례. 이미 실행한 자료이므로 이후 새 holdout으로 부르지 않는다.

입장 개수, 댓글 개수, 사람 개수는 같지 않다. 조건이 문자열로 남아도 본래 입장과 분리되면 실패할 수 있다. 그룹의 원문 ID 배정 검사는 의미상 올바른 묶기나 누락 없는 최초 해석을 보장하지 않는다.

- `r2-b27-archive-migration.json`: 새 합성 긴 댓글의 전제조건·선택·제외·정책 미정 평가. 실제 인터넷 발언이 아니다. 전체 분석과 분담 범위 분석을 비교한 뒤 이미 본 평가 자료로 전환했다.
- CommentWindowResearch/CommentActionsResearch는 test 소스의 연구 도구다. 문자 범위 분할·인용 소유권 검사를 통과해도 조건 충족이 의무를 뜻하는지 등 의미 정확성은 별도로 대조한다.

- `r2-b29-conditional-actions.json`: 영어/한국어 only-after, if-must, if-may와 조건부 행동+선택 사항의 최소 대조. 이미 평가한 자료이며 양태 구별 성공은 전체 해설의 내용 보존 성공과 다르다. actionConditions 옵션은 연구용 확장 계약이다.

- `r2-b31-archive-access.json`: 새 합성 기록관 기사. 의무화 반대/자발적 생성 허용, 일부 필요 수용, 발언자별 이유, 두 게재 전제/의무 부정, 미신고/무문제를 사전 기준으로 대조했다. 이미 평가한 자료이며 반복 결과 차이를 후보 효과와 구별한다.

- `r2-b34-date-roles.json`: 발표일·집계 종료일·시행일·계획일의 합성 대조와 누락/교환/충실한 재서술. QA 요청은 probeInput을 거쳐 expected 등 정답 정보를 제거한다. 질문 문장 자체의 정답 누설이나 의미 정확성을 이 필터가 보장하지는 않는다. questionGaps 부분 수정은 연구용이며 고정 질문 성공으로 전체 해설 정확성을 인증하지 않는다.

- `r2-b38-speaker-questions.json`: 기존 합성 기록관의 발언자·조건 고정 질문. 원문/실제 해설/충실 대조/발언자 교환본을 독립 입력으로 비교한다. 교환은 의도적 변형이며 실제 생성 오류가 아니다. QA 답·인용 형식 통과는 의미 정확성이나 전체 내용 보존을 보장하지 않는다.

- `r2-b41-community-fidelity.json`: 보증금 정책 미정, 학생 부담에 대한 반대 범위와 정상 부분해설의 합성 대조. SourceFidelityResearch.input은 expected 등 검토 정보를 제거한다. sentenceFidelity는 연구용 내부 문자열 분할이며 화면 문단·원문 탐색 계약을 바꾸지 않는다.

- `r2-b47-archive-relations.json`: 기존 합성 기록관에서 AI가 고른 관계 인용. 정확 인용이어도 관계가 올바르거나 모든 내용이 포함됐다는 뜻은 아니다. 관계 후보는 원문과 함께 생성 안내로만 사용하며 검증된 사실로 취급하지 않는다.

- `r2-b49-review-criteria.json`: 신규 공개 PEP387 정책과2020년 전체토론34게시물의 생성전기준. 문서시점을서로섞지않는다. 첫평가후회귀자료로전환했으며논의본문을현재정책인증자료로취급하지않는다.

- `r2-b51-pair-controls.json`: 의견 쌍 합침 사전 기준(합성8쌍/실제4쌍 ID 기준). expected는 요청 투영에서 제외한다. 전체 서비스 품질 점수가 아니다.

- `r2-b53-pair-controls.json`: 필요조건/의무, 인용 화자, 부분 동의 등 새로운 합성8쌍.
- `r2-b57-author-controls.json`: 동일 작성자/다른 입장 및 다른 작성자/같은 입장 대조. 작성자 동일성을 관점 동일성으로 사용하지 않는지 검사한다.

- `r2-b65-reading-room.json`: 새 한국어 합성 자료실 토론과 생성 전 기준. input만 별도로 요청하며 criteria는 전달하지 않는다. 기존 형식도 성공하여 후보의 개선 효과로 해석하지 않는다.
