# ScrollFact

글의 문장과 연결된 사람들의 의견·이유·원문을 함께 읽는 서비스의 프로토타입입니다. 원래의 문단별 분석 확장과 여러 탐색용 데모도 보존하고 있습니다.

**새 컴퓨터에서 AI와 이어서 작업할 때는 [AGENTS.md](AGENTS.md)와 [AI 인수인계](docs/ai/HANDOFF.md)를 먼저 읽게 하세요.** 이 자료는 프로젝트 대화의 주요 결정과 현재 코드를 정리한 것이며 Codex 채팅 세션 전체를 복원하는 파일은 아닙니다.

**새 프론트엔드 개발:** [현재·예정 API 인수인계](frontend/docs/api-handoff/README.md)에 모드별 응답, TypeScript 타입, JSON 예시, 원문 연결·의견 게이지·로딩 처리 및 Context Guard 현재 계약·외부 검증 예정 계약을 정리했습니다. 구현된 API와 미구현 설계안을 구분해서 사용하세요.

## 다른 컴퓨터에서 가장 간단하게 테스트

Windows에는 Git과 Docker Desktop만 설치하고 Docker를 실행하세요. Node.js/Java 설치는 필요 없습니다.

```powershell
git clone https://github.com/Dwk0910/ScrollFact.git
cd ScrollFact
.\start-test.cmd
```

서버가 준비되면 설치 안내 페이지가 열립니다. **확장 ZIP 내려받기 → 압축 해제 → 브라우저 확장 관리에서 로드**한 뒤, 확장 설정에서 로컬 ID와 AI 키·모델을 한 번 저장하세요. 다음 실행부터는 저장된 설정을 사용합니다.

macOS는 `./start-test.sh`. 두 OS 공통 명령은 `docker compose up --build -d --wait --wait-timeout 180`입니다. 종료는 `docker compose down`이며 데이터 볼륨을 유지합니다.

[업데이트·포트 충돌·데이터 보관·줄바꿈 안내](docs/development/docker-testing.md)

## 현재 확장 분석 연결 (2026-12-05)

기존 화면의 **이 페이지 분석하기**는 Groq 또는 Gemini의 `original` API를 사용합니다. 현재 로컬 운영 계정은 Groq `openai/gpt-oss-120b`를 사용합니다. 원문 문단과 문맥별 해설을 별도로 유지하고 댓글 관점·이미지 설명을 함께 받습니다. 설정 → 계정에서 로컬 ID를 선택하고 AI 연결에서 Groq 키·모델을 저장하세요. 전체 요약은 350자 이내로 별도 생성하고 문단 해설·원문 구절 분석·문맥 연결·댓글 분석은 독립 작업으로 실행합니다. Groq 원문 분석은 연구용 다중 재검토 대신 한 번의 원문 대조와 서버 연결 검사를 사용하며, 검토 누락은 partial로 표시합니다. 텍스트 전용 모델에서는 이미지 캡션만 전달하고 이미지 미분석을 명시합니다. OpenAI 설정은 기존 `reader` API용이며 현재 통합 분석의 대체 제공자가 아닙니다.

ReplyGuard는 분석된 글과 작성 중인 답글을 연결해 설정된 Groq 또는 NVIDIA로 검토하며, 제안은 사용자가 선택해야 입력됩니다. [API 시작 안내](frontend/docs/api-handoff/START-HERE.md)와 [ReplyGuard 실행 설정](frontend/docs/api-handoff/reply-guard.md)을 확인하세요. 키는 기존 암호화 저장을 사용합니다. 로컬 ID는 인증이 아니므로 현재 지원 범위는 신뢰된 개인 로컬 서버입니다. 외부 검증은 미확인 구절의 **AI Research** 버튼으로 별도 실행합니다. [로컬 실행 환경·API·현재 한계](backend/search/README.md)를 확인하세요. 기존 Docker 이미지의 검색 실행환경은 아직 연결하지 않았습니다.

## 실제 확장 개발: 페이지 전송 (2026-11-24)

기본 확장 패널을 `reader.html`로 전환했다. 분석·모든 관점·설정 북마크로 전환하며 현재 페이지를 서버로 보내 실제 추출 문단을 확인할 수 있다. 웹 첫 화면은 팀 시안의 고정 예시이며 이전 화면은 `legacy.html`에 보존했다. OpenAI 해설·관점 분류는 위 실행 안내에 따라 설정한다. [설치와 전송 확인](docs/development/extension-upload.md)을 따른다. 기존 festival 및 점수 기반 실험 화면은 비교용으로 보존했다.

## Windows에서 시작

Git과 Node.js 24.x를 설치합니다. 백엔드도 사용할 경우 JDK 17 이상이 필요합니다. 다음은 PowerShell 명령입니다.

```powershell
git clone https://github.com/Dwk0910/ScrollFact.git
cd ScrollFact
cd frontend
npm ci
npm run dev
```

PowerShell에서 `npm.ps1` 실행 정책 오류가 나면 `npm` 대신 `npm.cmd`를 사용합니다. 실행 정책을 바꿀 필요는 없습니다.

- 최신 1단계 데모: http://127.0.0.1:5173/festival.html
- 과거 데모 모음과 코칭 자료: http://127.0.0.1:5173/coaching.html
- 서버 연결 점검: http://127.0.0.1:5173/integration.html

일반 데모는 백엔드 없이 실행됩니다. `festival.html`에서 오른쪽 위 ScrollFact 버튼을 켠 뒤 밑줄 문장을 누르면 관련 의견과 이유가 표시됩니다. 넓은 화면에서는 오른쪽 패널, 좁은 화면에서는 하단 패널로 표시됩니다.

## 백엔드 실행 (선택)

별도 PowerShell을 열고 저장소 루트에서 실행합니다.

```powershell
.\gradlew.bat :backend:test :backend:bootJar
.\gradlew.bat :backend:bootRun
```

기본 주소는 `http://127.0.0.1:8080`입니다. macOS/Linux에서는 `./gradlew`를 사용합니다. Gradle은 wrapper가 내려받습니다.

진단 업로드·문단 추출·출처 수집·작업 조회는 구현되어 있습니다. **OpenAI 리더 분석은 서버 키·모델 설정 후 사용**하며, 과거 점수 기반 analysis 모드는 별도 제공자 설정 없이는 503을 반환합니다. 설정과 계약은 [백엔드 안내](backend/ScrollFact/README.md) 및 [API 명세](frontend/docs/backend-api.md)를 참고하세요. Spring은 `.env` 파일을 자동 로드하지 않습니다.

## 확장 프로그램과 검증

`frontend`에서:

```powershell
npm run lint
npm run build
npm run check:extension
npm run test:api
npm run test:feed
```

Chrome/웨일의 확장 관리 화면에서 개발자 모드를 켜고 `frontend/dist` 폴더를 압축 해제된 확장으로 로드합니다. 기본 확장은 페이지 전송과 문단 연결을 사용하는 새 리더입니다. 최신 festival의 AI 해설·의견 분석 데이터는 아직 연결되지 않았습니다. 개발 출력 `dist-dev`와 설치용 `dist`는 분리되어 있습니다.

**설치 후 다시 빌드한 경우:** 확장 관리에서 ScrollFact의 **새로고침**으로 새 버전을 적용하세요. 열린 기사에서는 도구 모음의 **ScrollFact 아이콘**을 누르면 끊긴 연결을 자동 복구하고 패널을 엽니다. 기사 새로고침 없이 작성 중인 댓글을 유지합니다. 연속 클릭은 복구 한 번으로 합칩니다. 브라우저 내부 페이지나 비활성화된 확장은 자동 복구 대상이 아닙니다. 복구 실패 시 아이콘의 `!`와 마우스를 올렸을 때 나오는 안내를 확인하세요.

## 자료 위치


| 자료 | 위치 |
| --- | --- |
| AI가 먼저 읽을 현재 맥락·결정·미완료 항목 | [docs/ai/HANDOFF.md](docs/ai/HANDOFF.md) |
| AI 조사·기획 자료 안내 | [docs/ai/REFERENCES.md](docs/ai/REFERENCES.md) |
| 프론트 구조 및 각 데모 설명 | [frontend/README.md](frontend/README.md) |
| 대회 요구·코칭 기록·연구 검토 | [docs/competition/](docs/competition/) |
| 축제 부스 원본 참고 HTML | [docs/references/festival-original.html](docs/references/festival-original.html) |
| 과거 시연 캡처·PDF | [output/](output/) |

`.env`, API 키, SQLite DB, 의존성·일반 빌드 출력과 임시 파일은 포함하지 않습니다. `frontend/public/coaching/deduction-scoring/`은 과거 감점판 비교를 위해 의도적으로 보관한 정적 결과물입니다. PDF는 이미 포함되어 있으므로 실행에 Python이 필요하지 않습니다. 다시 생성할 때만 Python의 `reportlab`, `pypdf`와 한글 TTF가 필요하며 Windows에서는 `SCROLLFACT_PDF_FONT`에 폰트 경로를 지정합니다.

## 새 Codex에 붙여 넣을 요청

```text
이 저장소의 AGENTS.md, docs/ai/HANDOFF.md, README.md를 먼저 읽어줘.
최신 방향은 문장에 연결된 사람들의 의견과 이유를 먼저 보여주는 것이고,
현재 reader.html의 실제 확장과 OpenAI 서버 연동 코드가 구현되어 있어.
실제 API 호출 검증 상태와 남은 작업은 최신 인수인계를 확인해줘.
이전 점수판과 11월 1일 코칭 자료는 역사적 참고 자료야.
현재 코드와 인수인계에서 확인되는 완료 상태·남은 작업을 짧게 정리한 뒤,
내 다음 요청에 맞춰 이어서 작업해줘.
```
