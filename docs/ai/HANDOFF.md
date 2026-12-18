## 2026-12-18 dong-UI 병합

- 현재 확장 화면과 API를 유지하고 Google 인증 모듈에 PKCE와 state 검사를 반영했다. 구버전 클라이언트는 비교용으로 `frontend/archive/dong-ui/`에 d42cd4c6의 frontend 트리 그대로 보관하며 현재 앱의 lint 대상에서 제외했다.
- 인증 정보가 들어 있는 연구용 HTML 원본 8개는 로컬에만 남기고 경로를 `.gitignore`에 등록했다.

## 2026-12-17 분석 연동 가변 걸림과 LED 회전

- 현재 Pico는 [ScrollFactAdaptive](../../firmware/ScrollFactAdaptive/README.md) SF2로 교체했다. 이전 SF1은 보존. USB만 연결한 상태에서 업로드 후 RETRY 1+3, EN=0 확인. 정지 후 이동 카운터 1348이 4회 동일했다. 드라이버 전원 연결 후 축을 비우고 1+3으로 보정해야 한다.
- 확장 연결 탭에서 활성 기사의 분석 단계·항목 수·강조 여부만 전송한다. 분석 중 해제, 문단 8~36칸, 필터된 의견 36~120칸, 확인할 문단·관점 묶음 전환 시 강도 상승. LED는 센서 각도 기준으로 기존 방향 반전. 2번 정지 우선.
- C++ 양방향 8~120칸 및 LED 시험, frontend lint/build/check:extension, 프로토콜 시험 4개 통과. 임시 Chrome 가상 입력과 결과로 문단·의견·필터·접힘 확인. 실제 macOS HID로 분석 중→문단 19→의견 82 강조→대기 응답 확인. 실물 12V 왕복·걸림 강도와 LED 방향, 설치한 확장과의 통합 체감은 미확인.

## 2026-12-17 ScrollFact 다이얼 연동

- 사용자가 ErmCheck 진동을 확인한 뒤 USB만 연결한 Pico에 [ScrollFactLink](../../firmware/ScrollFactLink/README.md) 업로드. BLDC는 꺼 둠. 15도마다 이동, 1·3번 이전·다음, 2번 ERM 전환. 시리얼 sensor=1 erm=1 hid=1과 macOS에서 실제 SF1 HID 입력 flags=7 resolution=24 확인.
- 확장 새로고침 후 기사도 새로고침. 설정 → Pico 다이얼 → Pico 연결에서 사용자 장치 허용 필요. 연결 탭 유지. 분석 완료 후 활성 기사 패널의 문맥 분석은 문단 이동, 의견 분석은 필터를 적용한 개별 의견 펼치기. 마우스 휠 이벤트나 댓글 전송은 없음.
- frontend lint, build, check:extension 및 node --test tests/pico.test.mjs 통과. 임시 Chrome에서 가상 HID·확장 메시지·분석 결과로 문단 이동, 숨긴 의견 펼치기, 필터, 접힘 상태 무시 확인. 실제 확장 장치 선택 및 실물 조작부터 기사 이동까지의 통합 검증은 남아 있음.

## 2026-12-17 진동 단독 시험으로 전환

- 사용자 요청으로 무한 스크롤 작업 중단. SpinDialV3는 보드에 올리지 않음. 12V 분리 후 GP6/7의 DRV2605L 및 3V 코인형 ERM용 [ErmCheck](../../firmware/ErmCheck/README.md) 업로드 완료. BLDC 비활성. USB 로그 ERM PLAYED pull11 bus11 ack1 alt00 reg224 fx47 n1 확인. DRV2605L 응답과 부팅 효과 47 시작·종료 확인, 물리적 진동과 버튼별 체감은 미확인.

## 2026-12-17 SpinDial V2

- V1에서 사용자 체감은 무전원과 유사. 실물에서 V371(37.1rad/s)과 K4 A2703, G0 J0 P0 확인. FLY가 감속 보조 중에만 코깅을 보상했고 순간 속도 조건 하나로 취소되는 문제를 확인했다.
- [SpinDialV2](../../firmware/SpinDialV2/README.md)로 교체. 빠른 튕김 추적과 감속 보조, 저속 GLIDE, LAST 명령 시간 표시. 빌드·양방향 모의 시험 통과, 실물 USB 버튼 HID와 V2 정지 로그 확인. 보정 후 실제 촉감은 미확인.

## 2026-12-17 SpinDial 물리 회전 보조

- 현재 Pico에 [SpinDial](../../firmware/SpinDial/README.md) 업로드. 마우스 휠 HID 제거 확인. 1+3을 1.5초 누르고 놓은 뒤 약 21초 자동 보정. FLY는 손으로 튕긴 속도가 떨어질 때 축에 최대 3.6초 감속 보조, 2번 해제. 기존 FreeScroll.uf2 보관.
- 고정 320카운트 초과 시 정지하던 처리를 시간에 따른 점프 필터로 변경. 신호 공백은 출력 해제 후 정지 대기, 100ms 초과 시 재보정. 모의 시험·빌드 통과, 실물 USB 대기 55초 G0 J0 P0. 회전 중 신호·보조 지속 시간과 실제 손맛은 미확인.

## 2026-12-17 FreeScroll 보정 및 무한 휠

- 현재 [FreeScroll](../../firmware/FreeScroll/README.md) 업로드. 1+3 1.5초 후 놓으면 정렬 및 한 바퀴씩 왕복해 양방향 위상차로 저항 추정. 시작은 INF, 1 이전·3 다음, 2 출력과 스크롤 정지. 기존 네 걸림 모드와 RAW/COG/GLD/INF 비교. 보정 결과는 RAM에만 유지.
- 빌드·모의 시험 통과, macOS 마우스와 버튼 HID 동시 인식. 초기 RETRY 후 실제 보정 성공(s2 m7 dir1 map1017 d70 ok1 f0), 회전 중 EN 전환과 속도 변화 확인. 화면 이동과 체감 개선은 별도 확인 필요. 이전 DetentDial UF2 보존.

## 2026-12-17 센서 기반 가상 걸림

- 현재 Pico는 [DetentDial](../../firmware/DetentDial/README.md). 부팅 5초 뒤 정렬·약 33도 왕복, 보정 후 24단 유지. 1 이전·3 다음(24/36/72/120), 2 정지, 1+3 1.5초 후 놓으면 재보정. 기존 DialAngle.uf2 보관.
- 빌드 및 양방향 안정점 개수·전압 제한 모의 시험 통과. 실물에서 RETRY·STOP 출력 해제, 이후 보정 성공(s2 en1 ok1 f0 n24 dir1 dx1528)과 회전 추적 확인. 각 모드별 실제 촉감·장시간 온도 미검증.

## 2026-12-17 GP16 내장 센서와 기본 걸림

- 현재 [DialAngle](../../firmware/DialAngle/README.md) 업로드. 부팅 시 원본 0.9V 고정 자기장 유지. GP16에서 AS5048A 형식 PWM을 읽어 LCD에 누적 각도 표시. 1 영점, 2 해제, 3 재개. 모의 시험 및 실물 USB 로그 OK1 F0, 누적 1800→2905→2276도 변화 확인. 실물 각도 정확도와 LCD는 별도 확인 필요.
- 센서값은 현재 표시용이다. 촘촘한 가상 걸림은 아직 미구현이며 전기각 영점·방향 보정 필요.

## 2026-12-16 GM3506 촉감 비교판

- 현재 [FeelCompare](../../firmware/FeelCompare/README.md) 업로드. 기존 PicoCheck UF2 보존. 1+3 2초로 왕복 없이 8초 시작, 1 이전·3 다음·2 정지. 1 원본, 2 방향 변조, 3 세기 변조, 4 혼합. 시간 기반 질감 실험이며 실제 걸림 위치 수는 늘리지 않는다.
- 빌드, 원본 걸림 일치·변조 범위·버튼·타이머 모의 시험 통과. 실물 USB에서 FEEL mode=1 SPI=1 EN=0 fault=0 확인. 12V 분리 상태로 실제 촉감과 화면은 미확인.

## 2026-12-16 GM3506 걸림 체감 확인

- 사용자가 PicoCheck에서 손으로 돌릴 때 걸림감을 확인했고 더 촘촘한 간격을 요청했다. 11극쌍 가정의 고정 자기장 방식은 이론상 약 32.7도 간격이다. 각도 센서 미장착으로 간격 변경은 보류하고 기존 펌웨어를 유지했다. 왕복 각도와 걸림 간격은 실측하지 않았다.

## 2026-12-16 새 RP2040 통합 점검

- 이전 백업과 2MiB 일치 확인 후 사용자 요청으로 0xFF 초기화·검증, [PicoCheck](../../firmware/PicoCheck/README.md) 업로드. 사용자가 코인형 DC 3V ERM으로 확인. USB HID 재인식, 시리얼 SPI1 PWM0 EN0 B0 S0 확인. 모터 프로파일 시험 통과. 실물 발광·버튼 조작·회전은 미확인.
- 50kHz Wire1에서 SDA/SCL=11 ACK5A=0 other=0x00 DRV-1 ERM0. 진동 재생 보류. 전원·공통 접지·GP6/7·모듈 EN 확인 필요. 모터는 1+3 2초로만 시작, 2번 정지.

## 2026-12-14 GC9A01 무점등 진단

- 사용자 보고로 V2에서 LCD 무점등. 현재 Pico에 [LCDCheck](../../firmware/LCDCheck/README.md) 업로드. 모터 비활성, 소프트웨어 SPI로 네 색상 반복. USB 로그 네 색상 순환, pinFault=0x0 EN=0 확인. 실물 표시, LCD 쪽 VCC·GND, 별도 BL 유무 미확인.

## 2026-12-14 GM3506 V2 진단판

- 사용자는 기존 왕복 무반응·걸림 간헐적이라고 보고. 현재 [GM3506Check](../../firmware/GM3506Check/README.md)로 교체. 15초 대기, 정렬, 90도 목표 왕복, 8초 고정 자기장. 재부팅 시 자동 실행.
- 빌드·프로파일 시험 통과. 12V 분리 후 업로드, USB 로그 V2 DONE EN=0 err=0 checks=50/150/50/150/400. Pico 패드 표본 검사만 통과. 드라이버 입력·12V 전원·실제 회전과 걸림은 미확인. 무반응 지속 시 Mini v1.0/v1.1 헤더 순서와 공통 접지 확인.

## 2026-12-14 GM3506 자동 시험

- 현재 Pico는 [GM3506Auto](../../firmware/GM3506Auto/README.md). USB 연결·재부팅 때마다 15초 뒤 자동 왕복 후 8초 고정 자기장으로 걸림 시험, 29초 후 종료. 버튼·HID·LRA 미사용. 이전 버튼판은 GM3506Test로 보존.
- 12V 분리 상태에서 빌드·업로드, 시간 경계·타이머 순환 모의 시험, Pico 시리얼 DONE EN=0 ms=1000/1000/8000 확인. 11극쌍 가정, 실제 회전·걸림·전류 미확인.

## 2026-12-14 Raspberry Pi Pico 입력 시험

- [펌웨어 안내](../../firmware/README.md). RP2040 기본 Pico용 버튼 3개, SPI1 LCD, LED 링, Wire1 주소 응답, USB HID 입력 구현. 확장 연동 전이며 별도 hid-test.html에서 확인한다. BLDC는 기본 비활성, 사양 설정 시에만 개루프 단기 시험. LRA 재생 미구현.
- Arduino-Pico 6.5.0 TinyUSB 빌드 및 UF2 RP2040 식별값 확인. 테스트 페이지 모의 입력 8개 조합과 연결 해제 통과. 실물 Pico에 UF2 업로드 후 macOS에서 RP2 Boot → Pico 전환과 HID(0xFF00/1) 보고서 서술자 일치 확인. 실제 버튼 입력과 주변 장치 동작은 미검증.

## 2026-12-13 ReplyGuard 시연 로딩 복구

- 경북도 호텔 기사의 의도 추측 구절은 확장 안에서 기존 시연 서버와 같은 속도로 표시. 입력 안정화 후 1.8초 로딩, 2.2초 동안 이유를 순차 표시. 세 탭 전환은 즉시 처리. 초안 변경 시 재생 취소, 같은 초안을 다시 입력해도 로딩 재생.
- 빌드·확장 검사·lint 및 관련 테스트 35개 통과. 격리 Chrome에서 두 입력창의 로딩·펼침·순차 표시·세 탭과 원격 검토 0건 확인.

## 2026-12-13 ReplyGuard 의도 추측 시연을 확장에서 직접 처리

- 경북도 행사 기사 056/0012310537에서 ‘아는 사람 챙겨주려는 거네’가 포함된 초안은 본문 분석 여부와 원문 선택 결과에 관계없이 확장에서 처리. 기존 8088 시연 서버의 필수 인용문 누락 시 422가 실제 AI 재요청으로 이어지는 경로를 거치지 않음. 세 탭은 scripts/demo-api/reply-guard.json을 빌드할 때 포함하며 해당 구절만 교체. 그 외 기사와 초안은 기존 경로 유지.
- lint, build, check:extension, 관련 프론트 테스트 131개와 Python 5개 통과. 격리 Chrome에서 빌드된 확장으로 단독 문장과 앞뒤 글이 있는 문장 모두 3개 탭 및 검토 요청 0건 확인. Whale 새로고침 후 원래 입력된 긴 초안으로 3개 탭 전환 확인. 댓글 적용·등록 없음.

## 2026-12-13 투자·고용 기준 수동 리서치

- 경북도 호텔 시연의 400억 원·40명 기준을 초기 확인 목록에서 제외해 4건만 미리 표시. 결과를 미리 알려주던 해설도 제거. 해당 밑줄에서 AI Research를 실행하면 저장한 도의회 회의록 발췌와 기사 수치 및 지원액을 대조함. 실시간 웹 검색·모델 호출 없음.
- 8088 재시작 및 Python 5개 통과. 별도 HTTP 요청으로 초기 미확인, 리서치 SSE 근거 반환, 저장된 원본 미확인 유지 확인.

## 2026-12-13 Whale 재로드 및 의도 단정 구절 매칭

- Whale 확장앱에서 ScrollFact 새로고침 완료 확인. 경북도 호텔 기사의 ReplyGuard 시연은 “아는 사람 챙겨주려는 거네”가 포함되면 세 탭 모두 해당 구절만 바꿈. 다른 시연과 적용 후 재검토는 전체 일치 기준 유지.
- 8088 시연 서버 재시작과 마지막 세션 복원 완료. Python 4개 및 임의 앞뒤 문구·이모지를 포함한 초안으로 8088 스트림과 프론트 수정 검증 세 탭 통과.

## 2026-12-13 스크롤에 따른 문맥 전환과 의견·제안 밑줄

- ReadingFlow에서 표시 중인 묶음의 첫 문단이 바뀔 때만 스크롤 방향에 맞춰 카드와 해설을 순차 표시. 전환은 기본 340ms, 빠른 연속 이동은 이전 효과 취소 후 145ms. 위치 표시선 추가. 같은 묶음·공백 구간 유지 및 동작 줄이기 설정 지원.
- 분석의 opinion 표시는 원문과 패널·범례·리서치 초기 상태에서 보라색으로 통일. 리서치 완료 시 해당 구절의 판정색 우선. 일반 분석에서 분류가 없는 구절은 계속 회색. 경북도 호텔 시연의 17문단 평가·제안 2개를 별도 표시하고 외부 근거 확인 5건과 분리. 8088 재시작 후 마지막 세션 복원.
- lint, build, check:extension 92파일, API·feed·extension-launch·tab-transition·panel-layout, 시연 Python 테스트 통과. 격리 Chrome에서 방향 전환·같은 묶음 유지·팝업과 밑줄 색, 8088 저장 결과의 원문·패널 표시 확인. Whale은 작성 중인 댓글이 있어 이번 빌드 재로드 보류.

## 2026-12-13 ReplyGuard 시연 세 탭과 추가 버튼 정렬

- 경북도 호텔 기사 시연 서버가 style을 무시해 같은 수정안을 반환하던 문제를 수정. 의도 단정·계약 범위·고용 시점 초안마다 0/1/2의 수정 구절과 이유를 분리. 각 결과를 정확히 일치할 때만 재검토하며 탭 전환 시 4초 지연을 제거. 8088 준비 서버 PID75264. 실모델 변경 및 호출 없음.
- 추가 버튼을 32px 원과 16px 대칭 SVG로 변경. 격리 Chrome에서 실제 8088 SSE와 위젯 연결 후 의도 단정 3안, 원문 유지, 클릭·Tab 순환, 재방문 캐시, 추가 요청 폼, 적용·되돌리기 통과. 390/800px에서 원·기호·옆 탭 중심 오차 0px. 캡처 tmp/guard-recovery/tabs-390.png, tabs-800.png.
- Python 3개, ReplyGuard 28개, lint/build/check:extension 92파일 통과. 설치 Whale 재로드 후 기사에서 패널 재연결 확인. 사용자 조작과 겹쳐 Whale 댓글창의 시각 검증은 완료하지 못함.

## 2026-12-12 후속: 부모 댓글 기반 관점 분류·ReplyGuard 기본 diff

- 전체 관점 그룹화 요청에서 빠지던 원래 comment sourceId와 부모 원문/연결을 전달. 개별 해석에도 동일 부모 체인을 제공하며 부모 입장 복사·중복 투표 금지. 질문·설명과 실제 판단 보류를 구분. 판단 보류는 회색으로 분포 분모에서 제외하고 무관/분류 대기 뒤에 표시, 부모 원문 이동 유지.
- 사용자 최신 요청으로 ReplyGuard 자동 검토의 deletionOnly 기본값을 false로 변경. 검증된 insert/delete/replace 패치만 적용하고 변경 내역을 기본 펼침. 삭제만 필요한 경우는 기존 삭제 UX 유지. 전체 대필/주장 반전 금지; 두 연산을 억지로 만들지 않음. 12/9 삭제 전용 기본 정책을 대체.
- 정확한 경북도 호텔 기사 준비 응답에 의도 단정 예시 추가: `그 호텔에 행사가 몰리는 거 보니 아는 사람 챙겨주려는 거네. 선정 근거부터 공개해야지.`에서 `아는 사람 챙겨주려는 거네`만 `좀 찜찜하네`로 교체. 공개 요구 보존. 수정 후 포함 총7개 준비 케이스. 시연 모드 표시/준비 응답 메타 유지, 이번 작업에서 새 실모델 호출 없음.
- 검증: lint/build/check:extension92, API/feed(12), ReplyGuard15, Python2 통과. backend 전체1204(1184통과/20skip), 실패0, bootJar 성공. 격리 Chrome 생산 widget 검사에서 기본 +/- 표시·적용 전 원문 불변·정확한 적용·Cmd+Z 복원, 관점의 부모 링크·회색 최하단·390px 가로 넘침 없음 확인.
- 운영8080 PID73081 `tmp/runtime-parent-diff/scrollfact.jar`: 기존 실행 jar에 검증한 GeminiPerspectiveReader 클래스 및 ReplyGuard 프롬프트만 교체, 기존 제공자/키 유지, DB백업. 준비8088 PID73100. 설치 Whale 확장 재로드 실행; 기존 기사 탭은 새로고침 후 빈 로딩 화면, 새 기사 탭에서는 본문/ScrollFact 버튼 정상 표시. 네이티브 한글 입력이 공백/문장부호로만 들어가 실제 기사 댓글 검증은 완료하지 못함. 등록하지 않고 새로고침으로 테스트 초안 정리. 격리 Chrome의 정확한 한글 diff 검증과 구분. 테스트 캡처 `tmp/guard-recovery/intent-diff-browser.png`, `parent-deferred-browser.png`.

## 2026-12-12 후속: 경북도 호텔 기사만 준비 응답 연결

- 표시 후속: 상단 `시연 모드`만 남김. 완료 문구는 공통 `분석 완료`, ReplyGuard는 `ScrollFact · AI` 배지, 분석 정보 엔진은 `ScrollFact`, 리서치 진행은 `연결된 근거 자료를 확인하고 있어요.`로 표시. 준비 응답 여부·조사일·실시간 검색 여부는 원본 API 메타와 문서에 보존. 특정 제공자 이름·가짜 토큰 사용량을 만들어 넣지 않음. 서버 PID57455로 재시작, lint/build/check:extension92/API83/ReplyGuard9 통과, 설치 확장 재로드 적용.

- 사용자 요청으로 기존 `scripts/demo-api/` 준비 자료를 재사용. 정확히 `https://n.news.naver.com/article/056/0012310537`에만 로컬8088로 연결(쿼리·해시 무관). 다른 기사·연결 점검·계정/AI 설정은 기존 서버 유지. 상단 문구는 사용자 지정 `시연 모드`. 실시간 생성으로 표시하지 않음.
- `shared/preparedArticle.ts` 공통 주소 판별, useUpload의 최초 요청·이어조회·리서치 서버를 일치시킴. ReplyGuard는 브라우저 sender.tab.url 기준으로 이 기사만 준비 서버 사용. 준비하지 않은 초안422는 기존 서버에서 실제 검토. 새 댓글은 임의 해석/가짜 완료하지 않고 준비 범위 밖으로 남기며 무한 이어 분석하지 않음.
- 실행: PID53210, `python3 scripts/demo-api/server.py --port 8088`, 로그 `tmp/demo-api/server.log`. 로컬에만 수신, 운영8080과 분리. OS 재시작 후에는 준비 서버를 다시 실행해야 함. 키·DB 변경 없음.
- 설치 Whale 재로드→기사 새로고침 없이 아이콘 복구→분석 확인. job `0e405fad-b584-4315-af7e-ee56346ac263`, 실제 수집 본문36/댓글51, 준비 문맥7카드·댓글51개 전부 해석·대기0. 문맥 및 관점 화면 표시 확인. 리서치 준비 응답1.23초(uncertain), ReplyGuard 삭제 제안4.02초 SSE 확인. 이 시간은 준비 응답 재생 시간이며 실모델 성능 측정 아님. 이번 리서치/ReplyGuard 검사는 HTTP 경로이며 브라우저 팝업 검증과 구분.
- 검증: lint/build/check:extension92, API83, feed11, 기사 주소 분리2 통과. 기존 준비 자료 내용 자체는 이번에 새로 작성/재검색하지 않음.

## 2026-12-11 후속: 분석 시작 Failed to fetch 복구

- 실제 원인: 설치 Whale의 저장된 서버 주소는 `http://127.0.0.1:8088`, 실행 서버는 PID21321/8080. 확장 설정에서 8080으로 수정하고 적용. 서버·AI 제공자·키 변경 없음.
- 최초 분석 업로드도 일시 연결 실패/타임아웃/502·503·504에 자동 재시도하도록 변경. 총 3회, 요청당 8초, 대기 1초/2초. 동일 FormData와 Idempotency-Key를 재사용하며 서버 snapshotId+digest 중복 방지 확인. 취소·잘못된 요청·인증·제공자 미설정은 재시도하지 않음. 복구 중 기존 진행 UI 유지. 모두 실패하면 원시 영어 예외 대신 서버 주소/실행 상태 안내. 잘못된 포트 자동 탐색이나 모든 서버 장애 복구를 보장하는 변경은 아님.
- 검증: frontend lint/build/check:extension91/test:api81 통과. 동일 요청 재전송·중복 방지·일시 503 복구·영구 장애 시도 상한·취소·재시도 제외 응답 및 복구 표시 회귀 포함. backend 코드 변경 없음.
- 설치 Whale 확장 다시 로드 후 기존 기사에서 아이콘으로 패널 복원(기사 새로고침 없음). 기사 `https://n.news.naver.com/article/056/0012310537?ntype=RANKING` 실제 분석: job `c889981f-38b3-4f0e-bfb6-37ebf8b60c74`, 문맥 completed/카드5개, 관점 analyzed/댓글51개, issues 없음. 실제 화면의 글 전체 맥락 표시 확인. 초기 부분 결과는 기존 자동 이어 분석으로 완료됨. 생성 지연 시간을 별도 계측한 검증은 아님.

## 2026-12-10 후속: 아이콘 클릭 자동 재연결

- `panelLauncher.ts`: 도구 모음 클릭은 `SF_OPEN_PANEL`로 항상 열기. 응답 없음/연결 끊김이면 현재 설치 manifest의 content loader/CSS만 재주입하고 준비 후 패널 열기. 페이지 reload 호출 없음. 탭별 중복 실행 방지, 응답 제한 시간, 내부 페이지/실패 구분. scripting 권한 및 패키지 JS 리소스 접근 추가; 기존 사이트 접근 범위 유지.
- content 재주입 시 기존 controller/ReplyGuard의 이벤트·관찰자·UI를 정리하고 새 연결을 마운트. 입력 원문은 수정하지 않음. 확장 관리에서 새 버전 적용은 필요하지만 기사 새로고침은 불필요.
- 검증: lint/build/check:extension91, test:api75, test:feed11, test:extension-launch10 통과. ReplyGuard 단독11 통과. 설치 Whale에서 테스트 페이지를 열어 둔 채 확장 재로드 두 번 → 매번 아이콘 클릭만으로 분석 패널 복원. 페이지 실행 번호 `twpdstsk049` 및 댓글 문자열 모두 유지. 정상 상태에서 다시 눌러도 패널 하나 유지. 로컬 검사 창/서버 정리, 설치 확장 최신 빌드 적용 완료. 실제 API 분석 품질 검증과는 별개이며 비활성 확장/브라우저 내부 페이지 복구 보장은 아님.

## 2026-12-10 후속: 확장 아이콘 무반응 복구

- 서버 PID21321/8080 정상 실행 확인. 사용자 신고는 분석 실패가 아니라 아이콘 클릭으로 패널이 열리지 않는 문제. 실제 Whale 기사에서 확장 메뉴 ScrollFact 클릭 무반응 재현. 설치 경로 frontend/dist 확인.
- Whale 확장 관리에서 ScrollFact 다시 로드 후, 작성 중 댓글 없는 기사 탭 새로고침. 페이지 ScrollFact 버튼 복원 및 클릭 후 분석 패널·이 페이지 분석하기 버튼 표시 확인. 코드 변경/새 AI 호출/서버 재시작 없음. 이전 빌드와 열린 탭 연결 문제로 추정하되 오류 상세 화면이 비어 정확한 예외는 수집하지 못함.

## 2026-12-09 후속: ReplyGuard 원문 취소선·삭제 전용 검토

- 사용자 최신 요청: 문맥과 맞지 않는 구절은 사용자 입력 원문 위 빨간 취소선으로 표시하고, 사용자가 삭제를 선택. 자동 검토는 `deletionOnly=true`로 서버·클라이언트 모두 delete/replacement=""만 허용. 기존 3개 탭도 동일 적용. 구체적인 + 사용자 요청은 기존 명시적 편집 모드 유지. 새 주제별 답안 하드코딩 없음.
- 기존 전체 수정문 textarea는 삭제 제안일 때 숨기고, 원문+빨간 취소선을 기본 펼침. `표시한 부분 삭제` 클릭/Enter가 검증된 패치만 원문에 적용. 나머지 문자열·입장·말투 보존, Ctrl/Cmd+Z로 되돌림. 수정하거나 다른 입력창으로 이동하면 표시 제거. 여러 패치는 원래 계약대로 함께 적용.
- `deletionMarks.ts`: textarea/input은 동일 글꼴·줄바꿈 미러 좌표로 장식만 그리며 사용자 값/DOM에 markup 삽입 안 함. 단순 contenteditable은 native Range 사용. 복잡한 줄바꿈 편집기는 좌표를 추측하지 않고 팝업의 원문 diff만 사용하며 기존 안전 적용 조건 유지. 제공자 의미 판단의 완전성 보장은 아님.
- 검증: lint/build/check:extension91, API74, ReplyGuard28 통과. Chrome 생산 widget+remote 제어응답 검사에서 실제 입력란 취소선, 원문 불변, 삭제, Cmd+Z, 표시 제거 확인/JS오류0. 설치 Whale 직접 검증과 구분. 스크린샷 `tmp/guard-recovery/reply-delete-on-draft.png`.
- backend 기존 build에 `Test 2.class` 중복 파일이 있어 첫 실행 실패. 별도 `/private/tmp/scrollfact-deletion-build`에서 전체1202개(1182통과/20skip), 실패·오류0, bootJar 성공. 운영은 기존 jar에 ReplyGuardController/ReplyPatchContract 클래스만 교체해 다른 실험 코드 승격 방지. PID21321, `tmp/runtime-deletion-only/scrollfact.jar`; 기존 프로필/Groq/NVIDIA 설정·키 유지, DB백업. 프론트 dist 갱신, 확장 다시 로드→기사 새로고침 필요.

- 실제 NVIDIA SSE 3건: 신고 댓글2.779초/첫텍스트937ms → ` 소년원은 장식인가보네.`만 삭제, 소년원 배치 질문 그대로. 도서관 사례2.069초/첫700ms → 직원 추측만 삭제, 야간 개방 요구 그대로. 조건을 이미 인정한 의견1.664초/첫565ms → no_issue/원문 유지. 마지막 해설에서 소년원 배치 입장을 형사처벌 찬성으로 부르는 의미 혼동은 남아 있어 완전한 의미 품질 달성으로 보고하지 않음. 결과 `tmp/guard-recovery/live-reply-delete-only.json`.

## 2026-12-09 후속: 발표 모드 취소

- 사용자 요청으로 별도 발표 페이지·준비 데이터·SSE 서버·빌드 항목을 제거. 기존 실제 분석 유지. 앞서 별도로 요청한 화면 애니메이션은 유지.

## 2026-12-09 후속: 136초 복구 반복·ReplyGuard 미완료/반복 생성

- 신고한 Context job `15459a4b-92b9-448d-ae0d-3608f351e7fd`: 52개 source ID(본문51+제목) 중49개를 검토했는데 historical rejected=4 때문에 focus를 null로 되돌려 매번 전체를 재전송. 기존 rejected를 max로 유지해 부분 복구가 성공해도 완료가 되지 않았음. `OriginalContentAnalysis`는 미검토 source ID 최대12개만 복구, 해당 범위를 모두 검토하고 새 rejected=0이면 과거 rejection 해소. 유효한 기존 카드/댓글 보존. `ContextLinkContract`는 거절된 카드의 실제 anchor를 reviewed receipt에서 제외해 거짓 완료 방지; 식별 불가 후보는 요청 범위를 미검토로 유지.
- 실제 서버 교체 후 사용자 브라우저의 기존 자동 복구 요청이 남은 section49~51을 처리. Groq429→NVIDIA 자동전환 포함 약1.57초, 마지막3개 receipt 병합 후52/52 completed, 댓글100 analyzed, issues 없음. `tmp/guard-recovery/live-recovery-loop.json`의31ms는 이미 완료된 결과 조회 시간이며 AI 전체 분석 시간이 아님. 새 기사 전체를1.57초에 분석했다는 주장 금지.
- ReplyGuard 초반 신고 로그: NVIDIA가 잘못된 condition replace를 생성→계약 거절→Groq20b/120b 모두429→미완료. 유효 HTTP의 잘못된 patch는 같은 제공자에 한 번 교정 기회, rejected 후보+실패코드를 보존하고 다음 호출의429로 교정 맥락이 사라지지 않게 수정. 전체 deadline20초 유지.
- 추가 실검사에서 첫 텍스트는0.8초인데6.5초 고정 요청 제한으로 생성 중 취소됨. 스트림은 첫/최근 텍스트 이후6.5초 무응답 기준과 전체20초 제한으로 분리. 한편 제한만 늘리니 같은 reason 문장을 반복해18.7초/2400토큰을 소모하고 미완료. `ReplyDraftText.validateProgress`가 reason240자 초과/긴 구절3회 반복을 생성 중 즉시 차단하고 같은 제공자 한 번 교정. 실제 검증을 생략한 채 시간제한만 올려 해결했다고 주장하면 안 됨.
- 프론트 `reviewRemote`: review_incomplete만 새 requestId로 자동1회 재요청, 원래 caller25초 deadline 유지. no_issue/정상 finding은 재호출 안 함. `retryable` 미완료는 widget completed 캐시에 저장하지 않음. 실패를 초록체크/정상으로 바꾸지 않음. backend 안내에서 사용자가 버튼을 눌러 다시 검토하라는 문구 제거.
- 중간 실제 모델3건은4.095/3.690/1.106초로 끝났지만 첫 건이 issue를 사실과 의견 혼동으로 바꿔 전체댓글 replace+새 인프라 우선 요구를 추가함. 이를 성공으로 인정하지 않고 `ReplyPatchContract`에서 unchanged complete sentence를 포함한 replace 거절(구체 userRequest 없을 때), 모든 issue에 적용. 프롬프트는 조건 인정과 조건 해결 전까지 요구 유보/새 정책 우선순위를 구별하도록 명시. 특정 주제 답안 하드코딩/새 approved few-shot 추가 없음.
- 후속 실제 모델 검사에서 전체 댓글 delete를 no_useful_edit으로 전환하던 경우 발견. `ReplyStanceGuard`의 요구 보호가 특정 동사만 인식하던 것을 일반적인 `…면 안되는거임?/안되나?` 형태로 확장해 전체 삭제를 재교정 대상으로 처리. 모든 의미를 판별하는 검증기는 아님. overlap/version 같은 구조 오류까지 입장 오류로만 설명하던 재교정 지시도 오류별로 분리; 원문 좌표 겹침/정수 schemaVersion/정확인용/변경 없는 문장/요구 삭제를 각각 설명. Nvidia 교정 호출 temperature0.3, 각 target당 교정 최대1회.
- 브라우저 제어 fixture: 처음 미완료→자동2차 요청→삭제diff1개 표시→주장 그대로 실제 입력란 적용, JS오류0. `tmp/guard-recovery/browser-auto-recovery.mjs`, `reply-auto-recovery.png`. 실제 설치 Whale 조작/실모델 브라우저 검사가 아니라 생산 widget/remote + 제어 응답 검증임. frontend lint/build/check:extension91/API74/ReplyGuard28 통과. dist 갱신, 기존 확장/기사에는 reload 필요.


- 최종 실제 생산 프론트 `reviewRemote`→로컬 SSE→NVIDIA 검사: 첫 설명1.586초, 최종3.479초, 요청1회. `그냥 소년원에 넣으면 안되는거임?` 그대로, ` 소년원은 장식인가보네.` delete만1개. 프론트 독립 검증까지 통과. 근거 문구는 원문에 존재. issue를 확실성 과장으로 잡은 설명은 여전히 다소 단순하므로 의미 판정 전체가 완벽하다는 주장은 금지. `tmp/guard-recovery/live-remote-recovery.json`; 실제 자동2차 요청은 이 최종 건에서 발생하지 않았으며 별도 브라우저/단위 fixture에서 확인함.
- 최종 backend1201개(1181통과/20skip),실패0,bootJar 통과. 스트림 idle/전체deadline, 반복 출력 조기 중단/자동 교정, 범위 복구/실제 거절anchor, 주장 전체삭제/정상삭제 회귀 포함. 이전 중간 실제 호출들에는 미완료와 잘못된 주장 변경이 있었고 각각 원인을 보고 보강했음; 최종 성공1건을 모든 상황 성공/30초 보장으로 확대하지 말 것.
- 운영 PID15069, `tmp/runtime-recovery-contract/scrollfact.jar`,sha256650edc272b831a2c63130aa419e16f366938ef15c58fdfb16d1497f8b1017cf6. 기존계정/Groq/ReplyNVIDIA/키 보존,before.db 백업. 임시Vite5177 종료, 별도 기존session6229 건드리지 않음. UI 미완료 자동 재요청/캐시 수정 반영은 확장 다시 로드→기사 새로고침 필요. 제공자 전체 장애/계속되는 잘못된 생성의 실패 가능성은 남아 있으며 완료 위장하지 않음.

## 2026-12-09 후속: ReplyGuard 주장 유지·삭제 중심 공통 규칙

- 사용자 교정: 소년원 문구는 고정 답안이 아닌 동작 예시. 특정 문장/주제 답안을 서비스에 하드코딩하거나 새 approved few-shot으로 넣지 않음. 공통 규칙은 주장·질문 유지 → 원문과 어긋난 분리 가능한 전제 지적/삭제 → 필요한 경우에만 짧은 조건 삽입. 뒤에 원문 요약/AI의 반박을 붙이면 문자 그대로 주장이 남아 있어도 논리 흐름이 뒤집힌다는 점 명시.
- `reply-guard-system.en.txt`: 정책 요구와 사실 전제를 문장별로 분리 검토. 질문/풍자/주관적 의견이라는 이유로 전체를 no_issue 처리하지 않음. 조건 추가는 정책 입장 양보와 구별. 삭제만으로 충분하면 추가 금지, 추가 조건은 기사 전체 요약 대신 같은 주장에 연결되는 짧은 절. 새 주제별 모범 답안 추가 없음.
- `ReplyPatchContract`: 구체적인 userRequest 없이 조건 누락을 고칠 때 insert/delete만 허용, insert당120자 한도. 3개 기본 탭 동일 적용. 실제 수치·사실 오독 등 다른 문제의 필요한 replace와 명시적 사용자 요청은 보존. 규칙 기반 검사가 모든 의미 반전을 잡는다는 보장은 아님.
- 폴백 보강: 패치 계약 실패 때 폐기한 후보의 문제/구절/근거를 다음 AI에 rejected DATA로 전달. 편집 방식 오류를 전체 검토 초기화/no_issue로 회피하지 않도록 지시하되, 최초 문제 판정 자체가 틀렸으면 원문에 근거해 재판단 허용. malformed 후보12000자 초과는 전달하지 않음. 원문·출처·기존 atomic patch 적용/증거 검증 유지.
- 첫 실검사: 신고 댓글 NVIDIA가 조건을 replace하여 거절→Groq가 주관적 의견이라며 no_issue 오판. 이를 숨기지 않고 위 폴백 정보 보존·문장별 검토를 추가. 다른 주제/이미 조건 반영 댓글까지3건씩 총2차 실검사. 첫 회 자료 `tmp/guard-recovery/live-reply-composition.json`.
- 최종 실제 NVIDIA 응답: 신고 기사 전체51문단과 초안 검토2.698초/첫텍스트784ms, `그냥 소년원에 넣으면 안되는거임?` 그대로+뒤 ` 소년원은 장식인가보네.` delete1개. 별도 도서관 기사/초안3.175초/첫501ms: 앞에 짧은 인력조건 insert, 뒤 직원 비난 delete, 야간 개방 요구 그대로. 이미 인프라 조건을 인정한 소년원 입장1.088초/첫570ms no_issue/원문 유지. 마지막 no_issue 해설에서 소년원 배치와 형사처벌을 엄밀하게 구별하지 않는 잔여 표현 있음. 테스트 답안을 프롬프트에 고정한 것이 아니며 전체 의미 정확성 보장 아님. `tmp/guard-recovery/live-reply-composition-final.json`.
- 검증: backend 전체1194개(1174통과/20skip),실패0/bootJar, 후속 HTTP 폴백 회귀도 별도 통과. 실제모델3건 검증, 브라우저/UI/프론트 코드는 이번 턴 변경 없음. 기존 diff는 실제 서버 patch를 표시하는 구조 유지.
- 운영 PID11541, `tmp/runtime-reply-composition-final/scrollfact.jar`,sha256b4c5cacb721e9fe2e333cee5372452de7b38d7b0c953fda6d9586264752e9d58. 기존 계정·Groq·ReplyNVIDIA·키 보존, before.db 백업. 새 검토부터 적용되며 기존 열린 제안 자체를 소급 수정하지 않음.

## 2026-12-09 후속: 고정 헤더 밑줄 침범·리서치 전환 중단

- 사용자 응답 선호: 최대한 짧은 한국어 음슴체. 불필요한 존댓말/긴 설명 생략.
- 헤더 침범 원인: 문서 최상단의 초고 z-index 밑줄 overlay가 사이트 fixed/sticky 헤더 위로 그림. `interventionMarks`는 지원 브라우저에서 CSS Custom Highlight API로 실제 원문 Range에 밑줄을 칠하도록 변경. 원문 DOM 수정 없이 원문의 stacking/clipping에 따름. 인스턴스별 고유 registry/style, 같은 Range는 스크롤 중 재생성하지 않음, dispose 정리. 미지원 브라우저용 기존 absolute overlay 유지하되 sentence/paragraph overlay z-index0. 낮은 fallback/문단 배경은 사이트 stacking에 따라 가려질 수 있어 모든 사이트 완전지원 주장 금지.
- 검증: Chrome fixed/sticky 헤더 각각 밑줄·문단배경 on/off 헤더 픽셀 동일, 본문 밑줄 영역은 실제 차이 있음. 20회 스크롤 registry 동일, cleanup. legacy fallback24개 위치 즉시 오차<1px/내부scroll. 리서치 SSE/5색/팝업/그룹 유지 회귀 통과. frontend lint/build/check:extension91 통과. 설치 Whale 직접 검사는 아님. 증거 `/private/tmp/scrollfact-highlight-occlusion/{fixed,sticky}.png`, 테스트 `frontend/tests/highlight-occlusion-browser.mjs`.
- 리서치 신고 오류46ad151e-21a0-4eba-b195-2b455f1ff760/job0460b28f-4e65-47fc-a591-8655fa6be3c3: Groq 호출 제한→NVIDIA6.5초 취소→Groq120b 성공→다음 턴에서120b 제한. 나머지 후보가30초 cooldown으로 제외돼 내부 research_provider_wait가 사용자 오류로 종료됨.
- `ResearchFallback`: cooldown은 우선순위만 변경, 후보를 제외하지 않음. 1.5초 무응답 시 대체 후보 병행, 명시적 실패/호출대기는 즉시 전환. 같은 payload/읽은 근거 유지, 가장 먼저 완료한 응답 사용/나머지 취소. 한 턴10초 상한, provider 후보마다 한 번만 시도. 모든 후보 불가 시 내부 전환 신호를 성공으로 위장하지 않음.
- 첫 실재검사18.233초 실패에서 추가 원인 발견: researchSession이 일반 분석의 최대4회 budget을 전체 검색 tool loop에서 공유해 NVIDIA 성공4회 후5번째 요청이 gemini_budget_exhausted. 검색의 정상 후속 턴과 네트워크 재시도를 분리해 턴별 budget 생성, 전체60초deadline 유지. reader공통 quota gate는 그대로 유지하여 제공자 한도를 우회하지 않음. 회귀: 같은 HTTP 세션6회 성공.
- 검색 끝없는 순환 방지: 읽은 페이지가 있고6턴 또는18초가 지나면 추가 검색 대신 현재 근거로 최종판정 요청. 정확인용/독립1차자료 검증 유지, 같은기사만 확인되면 uncertain. 전송/제공자 오류를 사실 확인 완료로 바꾸지 않음.
- 최종 backend1192개(1172통과/20skip),실패0/bootJar. 검색Node24개 통과. 최종 동일 신고 section-42 실재검사: 첫 진행93ms,22.048초 result반환/failure없음. Groq quota→NVIDIA/120b 자동 병행전환 확인. **정확성 완료 아님**: 2페이지를 읽었으나 정확인용 교정도 통과하지 못해 uncertain/인용없음. 속도·전환 경로 개선을 사실검증 성공으로 주장하지 말 것. 증거 `tmp/guard-recovery/live-research-turns.json`. 모든 제공자 장애 시 성공 보장은 불가능하며 여전히 실제 오류 반환 가능.
- 운영 PID8900, `tmp/runtime-research-turns/scrollfact.jar`,sha256482524d21a7ca432051d7165b794add0bb6e0ffffb5020263b0915f62af92230. 기존 neatore/Groq20b/ReplyNVIDIA/키 유지, before.db 백업. frontend dist 갱신됨; 밑줄 수정은 확장 다시 로드→기사 새로고침 필요. 새 리서치 서버 요청에는 즉시 적용. 전체 git diff-check의 기존 failure-lessons 두 파일 EOF 공백 경고는 이번 변경 아님; 대상 파일은 통과.

## 2026-12-09 후속: AI 구조화 해설·스크롤 지연·관점 긴 제목/무관 판정

- 사용자 교정: 카드에 긴 글을 넣고 접는 것만으로는 부족. AI가 짧은 핵심과 비교/조건을 직접 구성해야 함. `ContextLinkContract` 실서비스 selective 요청에 `layout:{comparison:[{label,text,sourceId}],conditions:[...]}` 추가. 핵심 explanation은 한 문장/100자 권장,180자 목표(필수 조건 손실 방지 기존700자 hard limit 유지). 비교0/2항목, 조건0~4, 항목160자/label24자. 적절한 구조는 모델이 선택, raw HTML 실행 없음. 추가 AI 재작성 호출 없이 같은 응답을 semantic HTML 비교열/조건 목록으로 렌더. 새 layout 내용은 접지 않음. 구형 결과의 접기 호환은 유지하며 저장된 옛 결과가 자동 AI 요약으로 바뀐 것은 아님.
- `ContextGuard.Card` optional layout + 기존7인자 생성자 보존. 서버와 frontend 둘 다 개수·길이·anchor/related sourceId 연결 검사. 복구 merge에서도 layout 유지. 기존 focusedPresentation 실험(별도 anchor-review 경로)은 변경하지 않음. 실호출 Groq120b:2.114초,completed/1card,짧은 핵심+사전신청/대출 조건2개. `tmp/guard-recovery/context-structured-live.json`; 조건형 실제 응답과 비교형 제어 fixture를 구분. 분석 의미 정확성의 전면 보장은 아님.
- 하이라이트 지연: sentence marks가 매 scroll마다 모든 Range 측정+고정좌표 DOM 재생성을 하던 경로 제거. 문서 absolute 좌표로 compositor 스크롤을 그대로 따라가게 하고 읽기/쓰기를 분리. ParagraphTarget 배경도 문서 좌표. 내부 스크롤/resize/load만 RAF합치기, ResizeObserver로 크기 변화 추적, dispose에 정리. 원문 active CSS transition 제거. Chrome24개 스크롤 위치에서 이벤트/RAF 전 즉시측정 오차<1px,동일밑줄노드 유지,내부스크롤/cleanup/기존리서치5색·팝업·그룹유지 테스트 통과. fixed/sticky 원문·복잡한 중첩 스크롤의 모든 사이트 동작을 보장한 것은 아님.
- 관점 요약의 두 열 flex→한 열 grid(label가변/비율·개수고정), 좁은320px에서도 숫자와 글자 겹침 없음. 실제 신고100댓글 결과로 440/320/다크 검사. screenshot `/private/tmp/scrollfact-structured-reading/opinions-*.png`.
- 무관 판정 조사: 신고 job b587dff5-6dea-4b9f-a1de-4b0cb1262e29,100댓글/17무관. comment9(연령 하향 지연),25(하향 반대자 비난),42·77(만나이),62(법 약함),78(나이 기준),94(미디어·학교 예방),100(보도 비판)은 명백히 기사 관련.16은 교화/강제교육 논의와 관련 있지만 풍자/정치적 비꼼을 엄벌 지지로 단정하면 안 됨.23(동의/식사·노동),80(애들보기 안부끄럽냐)은 부모댓글/대상 없이 입장·무관 여부 단정 금지.3~8 성경/찬송/영어/노래6개는 명확 무관. 세부 label25도 이중 부정 오독으로 찬반이 뒤집혀 있었음.
- broad grouping 같은 호출 안에서 category fitting과 relevance를 분리하도록 `offTopicSubjects` 생성 의무화: 다른 무엇을 논하는지 짧은 주제 근거를 먼저 작성. 무관ID와 근거ID가 정확히 일치해야 수락. 짧음/욕설/사실오류/분류명에 안 맞음은 무관 근거가 아니라는 지침. legacy3필드 regroup 호환 유지. 별도 분류 호출은 추가하지 않음.
- 실제 기사+문제17댓글만 Groq 재검사:10개 관련으로 변경/7개 무관. HTTP3.513초이나 직접 reader harness가 local quota10초 대기해 총13.907초(운영 fallback 경로의 대기측정이 아님). `tmp/guard-recovery/opinion17-relevance-audit.json`. **잔여 오분류**:23을 무관,80을 강경처벌로 단정,25의 broad label 반대 오독,극단적 평가어 남음. 전체100개를 다시 검증한 것이 아니고 저장job 결과를 덮어쓰지 않음. 개선을 완벽한 의미분류로 주장하지 말 것.
- 검증: frontend lint/API74/feed11/구조화단위2/build/check:extension91. backend1188개(1168통과/20skip),실패0/bootJar. 실제모델 구조화+17댓글검사,Chrome 레이아웃/스크롤/리서치 회귀. 설치된 Whale 직접 종단 확인과 구분.
- 운영 서버 PID6013, `tmp/runtime-structured-reading/scrollfact.jar`,sha25604ce6a7ba144d7b8ebbe401b83e72b896b0a85cac7544330a1066809cbc0c016. 기존 neatore/Groq20b/ReplyNVIDIA/키 보존, DB백업 before.db. 확장 dist 갱신, 확장 다시 로드→기사 새로고침. AI 구조화/분류 지침은 새 분석부터 적용.

## 2026-12-09 후속: 문맥 해설 HTML 가독성 개선

- 사용자 신고: 한 구절에 유사 해설이 끝없이 누적되어 읽기 어려움. ContextGuard가 같은 anchor의 recovery 카드 explanation을 문자열로 이어 붙이던 것이 직접 원인.
- `contextPresentation.ts`가 같은 구절 카드의 원문 연결만 합치고 해설은 기본/추가로 분리한다. 공백 정규화 후 동일 해설·boundary는 중복 제거, 다른 조건·해설은 삭제하지 않고 추가 해설에 보존. 입력 객체는 수정하지 않는다. 의미가 비슷하다는 추정으로 삭제하지 않는다.
- React semantic HTML의 제목/핵심/함께 볼 조건/연결 원문 섹션으로 표시. 기본 해설은 완전한 두 문장까지, 이후는 해설 더 보기; recovery 추가 해설은 별도 접힘. 원문 인용 2개 후 나머지 접기. boundary를 본문 조건 박스로 노출. 맥락 목록도 동일 구절 중복 제거. AI 추가 호출·새 요약·분석 의미 변경 없이 표시만 개선하며, AI의 법적 해석 정확성이 해결됐다는 뜻이 아니다.
- `Intl.Segmenter`로 숫자/완전한 문장 보존, Markdown 표·목록은 분할하지 않는다. 기존 ReaderMarkdown의 skipHtml/안전 링크 유지, 모델 HTML을 실행하지 않는다. 좁은 패널/실제 앱 다크 테마 호환.
- 검증: 순수 회귀2개, Chrome 제어 fixture에서 긴 신고형 텍스트·추가 해설·전체 내용 펼치기·원문 이동·320px overflow 없음·라이트/다크 이미지 확인. 리서치 SSE/5색/인접팝업/그룹 유지/맨위 overview 회귀 통과. 원문 마크 검사 fixture는 원문을 viewport에 고정(마크는 화면 안 원문에만 생성됨). 실제 Whale 종단 검사나 새 AI 호출은 수행하지 않음. 증거 `/private/tmp/scrollfact-context-readability/{light,narrow,dark}.png`.
- frontend lint/build/check:extension 실행. 새 dist 적용은 확장 다시 로드 후 기사 새로고침. 서버 변경 없음.

## 2026-12-09 후속: 동적 관점·자동 이어하기·독립 리서치·ReplyGuard 삭제

- **최신 사용자 방향**: 고정 찬반 enum을 전체 관점 기준으로 사용하지 않는다. 기사와 댓글을 읽은 AI가 소수의 기사별 대분류를 생성하고 기존 세부 관점을 그 아래에 표시한다. 촉법 제도 폐지 요구는 처벌 확대를 더 요구하는 방향이며, 단어 `폐지`만으로 반대로 분류하지 않는다. 무관 댓글은 회색 하단. 응답은 짧게 한다.
- `Perspective.overview`+`target` optional 추가. 관련 그룹은 overview/target, 무관은 stance=off_topic/target. 기존 JSON 호환. 최종 AI 요청에는 전체 기사와 댓글별 원문만 전달하고 오래된 생성 label/reason을 제외한다. `categories` a..f + `groups` g0..gN keyed object; 모든 ID/선언 category/인원 보존 검증. 배열 응답은 실제75개에서 개수 불일치가 발생해 폐기했다. 출력 상한1600+24N(최대4096), Groq8초/NVIDIA12초 후보. 분류 실패 시 기존 세부 결과 보존하고 자동 이어하기가 최종 단계만 다시 실행한다.
- 실제 승인된75댓글 최종 호출6.362초, 입력6915/출력2438토큰,75개 모두 배정. **의미 정확성 완성 아님**: 여전히 일부 관련 댓글의 무관 배정, 상반된 요구를 묶는 label, 평가적인 표현이 남음. `tmp/guard-recovery/reported-opinion75-dynamic.json`. 앞선 시도들의 지연/길이/계약 실패를 숨기지 말 것. 모든75개 분류를 모든99개 수집 댓글 완료로 보고하지 않는다.
- `useUpload`는 완성 결과를 즉시 보여주며 미완료 context/opinions/overview를 같은 job `/retry`로 자동 이어간다. 진행 있으면 즉시, 없으면2~30초 backoff, 사용자 취소·401/403/404/422 중단. 수집을 다시 하지 않고, 완료 카드/댓글/리서치 색 보존. Context는 남은12개씩 검토하되 전체 기사는 참조로 유지. Opinion은 미배정 댓글+필요한 부모만 다시 분류하고 최종 대분류만 전체 재정렬한다.
- 실제 동일 기사51문단: 첫텍스트1.085초/초기7.019초에14문단+제목 검토. 이어하기4회(839/812/1300/928ms) 후51문단+제목 전부 검토, issues=[]/completed. 수동 검사 사이 대기시간을 제외한 호출 시간이며 자동 브라우저 전체 벽시계 기록이 아니다. 카드 의미에는 잘못된 법적 범위 해석이 남아 있으므로 모델의 검토완료 receipt를 사실 검증으로 표현하지 않는다. `tmp/guard-recovery/context51-continuation-*.json`.
- AI Research: 후보6.5초 제한, rate/retry wait 즉시 다음 제공자, 성공 제공자로 다음 tool turn을 이어가고 실패 후보30초 cooldown. worker60초/host65초 상한. 중복 발췌·오래된 생성문 정리, 이전 근거 생략 시 재열람 필요 표시, 현재 요청에서 읽은 정확한 인용만 판정에 사용. 큰 원문/지침이 압축 불가능하면 오류 가능성은 남는다.
- 자기검증 방지: Naver canonical 기사ID/URL별칭/제목/원문 문단중복으로 같은 기사 판별. 본문은 로컬 비교에만 사용하고 검색 요청에 보내지 않는다. 같은 기사+무관한 독립 context로 사실일치를 통과시키지 않는다. 확인한1차근거 없으면 uncertain. 영문 해설은 한국어로 재생성. 인용 불일치 시 최대2회 자동 교정, 계속 안 맞으면 가짜 인용 없이 자료부족 반환. 실제 신고 구절은 첫시도 인용불일치 실패→수정 후12.816초,2페이지 열람, 독립 근거 없음/uncertain/인용없음으로 반환. `tmp/guard-recovery/live-research-independent.json`.
- supported 밑줄은 #17834a/3px, 패널·원문 동기화. API가 완료되기 전 임시 텍스트를 검증 완료로 칠하지 않는다.
- ReplyGuard 3개 탭(오해 바로잡기/뜻 분명히 하기/이유 보강하기)과 Tab 순환 복원, style0/1/2 각각 전달, + 동행 정렬. 기존 최대3문단 외 검증된 남은 본문을6,000자 예산에서 추가 전달(sources 최대5); AI summary는 근거가 아님. 반문의 전제/조건/제안과 확정/처벌가능성과 실제 재량을 구분하도록 지시.
- **사용자 최신 교정**: 테스트의 “수업 시간에도 쓰자는 거네.”를 “쉬는 시간에는…”로 바꾸는 것도 거부했다. “수업 시간에도 ”만 삭제하는 예시를 실제 요청 pairs에 추가. 이전 명시적 요청의 학교 교체 예시를 자동 검토의 필수 동작으로 일반화하지 않는다. 모델은 전체 새 글이 아니라 insert/delete/replace 패치를 반환, 서버와 클라이언트가 원문에서 조립한다. 실제 NVIDIA1.393초/첫텍스트725ms에 delete/replacement=""/“쓰자는 거네.” 확인. UI 검사는 제어 응답이며 실제 호출 검증과 구분한다.
- 실제 형사처벌 반문은 잘못된 전제를 감지했지만, 후속 정책 요구를 지우고 모델 해설로 바꾸는 응답도 있었다. 좁은 명시적 요구형 보호와 모든 탭의 입장 반전 검사 및 실패 시 교정 지침을 동반한 제공자 폴백 추가. 이는 모든 한국어 의미 반전 탐지 보장이 아니다.
- 검증 범위: frontend lint/API73/feed11/Reply26/build/check:extension91파일, search23개. Chrome 실제 위젯3탭·+정렬·삭제 diff·스트리밍/취소, 관점320px/다크, 리서치5색/인접팝업 검사. 설치된 Whale 직접 종단 검증과 구분한다. 서버 최종 검증/배포 정보는 아래 후속 기록 참고.

- 최종 backend1,187개(1,167통과/20생략), 실패0, bootJar 성공. 마지막 요청의 학교 삭제 사례를 실제 요청에 보내는 regression 포함. 세 기존 테스트는 예시4쌍→5쌍에 맞춰 실제 wire message수10→12로 갱신했다.
- 최종 정책 요구 보존 실호출: 첫텍스트1.432초/총5.094초, 수정안이 “그냥 없애버리면 안되나”를 그대로 보존. 다만 앞 문장을 기소 재량에 대한 반문으로 교체했으므로 최소 삭제 품질까지 해결됐다고 주장하지 않는다. `tmp/guard-recovery/live-reply-demand-final.json`.
- 최종 운영 PID1908, `tmp/runtime-guard-final/scrollfact.jar`, SHA256 `2d105a32a0c8f652c6b2e22f37b5b6cc44a4c95c39656d8bb477c12b94d73664`. 기존 neatore/Groq20b/ReplyNVIDIA/암호화키 보존, before.db 백업. 확장 dist 빌드 완료. 설치 확장 다시 로드→기사 새로고침 필요.

## 2026-12-09 후속: 전체 75개 입장 미분류의 요청 용량 원인 수정

- 신고 job `edc661a9-367d-479e-b6a1-d1824c4709f7`: 99개 수집/75개 세부 분류 후 최종 요청이 33,161바이트·예약 9,059토큰으로 Groq 로컬 한도 8,000을 넘겨 HTTP 이전에 거절됨. NVIDIA도 4초 제한으로 취소되어 전체 입장 metadata 없이 기존 결과만 남았다. 이를 모델 지침 무시로 설명하지 말 것.
- 최종 요청에서 원문 댓글과 중복되던 생성 해설을 제외한다. 기사 51문단 및 기존 분류에 포함된 원문 댓글 75개는 유지. 반환은 고정 g0/g1별 stance 문자열만 요청하고 기존 세부 label/entry/reason은 서버가 보존한다. 출력 상한 256+20N(최대 4,096), 실제 신고 입력은 25,161바이트·예약 6,987토큰으로 감소. 이전 절의 `{stance,label}` 응답/300+90N 상한은 이 변경으로 대체된다.
- NVIDIA 최종 입장 후보 제한 6초, Groq 4초. 댓글 batch 동시 처리 3개, 초기 분류 예산 20초/전체 coordinator 27초 유지. 제공자별 요청 한도와 자동 폴백은 유지한다. 과거 명시적 off-topic label `무관한 반복·광고성 댓글`도 회색 하단으로 이동하도록 UI 호환 처리. 키워드로 찬반을 임의 생성하지 않는다.
- 실제 기사/75댓글의 외부 재전송은 자동 승인 검토가 먼저 거절했고, 사용자가 명시적으로 허용한 후 동일 범위의 최종 단계만 1회 실행했다. Groq120b 3.003초(HTTP 2.893초), 입력 6,227/출력 632토큰. 75개 모두 stance 반환: 지지48/반대5/회의7/관련기타8/무관7. 파일 `tmp/guard-recovery/reported-opinion75-{result,repaired}.json`. 최종 분류 성공은 의미 정확성 보장이 아니다. 실제 결과에는 ‘기타/불분명’의 반대 배정, 교화 관련 잘못된 기존 label 등 오류가 남는다. 이 수치를 검증된 여론 분포로 홍보하지 말 것.
- 별도 합성 99댓글의 전체 서비스 실호출 1회 `90585a87-715a-41f6-878c-f8efd3f9d4e2`: 첫 텍스트 1.454초/총23.880초. 75개 세부+전체 분류, 24개 미완료. 최종 분류는 NVIDIA 자동 폴백으로 반환, 공통 target 1개. Context도 partial이며 전체99개 완료가 아니다. 증거 `tmp/guard-recovery/opinions99-capacity-{result,frames,summary}.json`.
- 실제75개 반환값을 React 관점 화면에 넣은 Chrome 검사 통과: 관련68개 분모, 무관7개 회색 하단, 미분류24개 별도. 스크린샷 `/private/tmp/scrollfact-perspectives/reported-overview-{top,bottom}.png` 시각 확인. 설치 Whale의 직접 종단 검증과는 구분한다.
- 검증: backend 1,184개(1,164통과/20생략), 실패0, bootJar 성공. frontend lint/API71/feed10/build/check:extension91파일 통과. 원문75개 보존/중복 해설 제외/요청8,000미만 회귀 추가.
- 운영 서버 PID93899, `tmp/runtime-opinion-capacity/scrollfact.jar`, SHA256 `64d98c15b8a88ba949b928cd579b9dcddbe83cd6a5877d6a1ca10d7c57fccc21`. 기존 계정/API키/ReplyGuard NVIDIA 보존, before.db 백업. frontend/dist 빌드 완료. 기존 저장 job은 수정하지 않았으며 재검증 결과는 별도 파일이다. 새 동작은 확장 새로고침→기사 새로고침→새 분석에 적용된다.

## 2026-12-09 후속: 전체 입장 분포 + 세부 관점 계층

- 사용자 신고: 99댓글/75분류 화면에서 무관12개가 첫 행 파란색으로 강조되고, 관련 의견을 세밀하게만 나눠 전체 방향이 보이지 않음. 새 표시 기준은 공통 쟁점에 대한 지지·반대·회의/우려·관련 기타, 무관은 회색 하단.
- `Perspective`에 optional `stance`, `target` 추가. 기존2필드 JSON 호환. 함께 존재/enum/길이/알 수 없는 필드 검사. 전체 묶음 통합 요청에 기사 본문과 원문 댓글·기존 해석을 전달하고 공통 쟁점을 생성한다. 명시적 반대와 회의 구분, 인프라 부족 논거를 비판하는 댓글을 정책 반대로 오독하지 않도록 지시. 최종 응답은 서버가 준 g0/g1별 `{stance,label}`을 채우는 object이며 임의 groupIds 목록 생성 제거. 알 수 없는 ID는 거부, 누락된 그룹은 기존 원문·세부해석을 미분류 상태로 보존. 같은 stance+동일canonical label만 서버가 합침. 모든 entry/원문/해석 보존. 통합 응답 상한은 그룹수에 따라 300+90N(최대4096)으로 조정.
- UI: 관련·입장분류 완료 댓글만 분모인 단일 게이지+4개 범례, 공통 쟁점 표시, 범례 클릭 필터, 하위 세부 관점 유지(입장별3개+더보기), 행별 반복 막대 제거. 무관 댓글은 회색 접힘 영역으로 맨 아래, 누락 댓글은 그 아래 별도 표시. 무관·미분류 제외 개수를 명시. 과거 결과는 키워드로 찬반 추측하지 않고 전체 입장 미분류 처리하며 명시적으로 무관인 옛 label만 하단 이동. 사실확인5색과 별개.
- 첫 실호출 합성99댓글 `e2d7f797-e86a-459b-962c-e9b3fc300bdc`: first1.836초,total24.550초,51/99,관점partial. Nvidia timeout/compact형식오류·Groq로컬쿼터. 20초이상 소요 시 전체 입장 단계를 생략하던 조건 때문에 metadata도 없었음. 수정: 의견batch20초+최종통합시간확보(전체coordinator27초 유지),20초경과생략조건 제거. 완료한 분류 checkpoint 보존. 최종단계 실패를 가짜 입장으로 채우지 않음.
- 추가 실호출 99댓글 `1b6219a8-48d3-4a42-819a-1ceeda58cc8e`: first1.423초,total27.561초,24/99만 분류,통합중 잘못된 groupIds로 거절. 이 실패를 계기로 고정 ID object 형식으로 변경. 전체99개 재호출을 계속 반복하지 않고 저장된 첫 결과51댓글에 최종단계만 재실행:20b는2.406초/51개모두입장배정했지만 관련시각질문3개를무관으로오분류. ‘전체기사와관련있는지’를먼저판단하도록보강하고최종단계는Groq120b→20b→나머지순서로변경.
- 최종 120b 단계재검증: 저장51댓글 모두 배정,3.748초,input5265/output1230. 지지6/반대8/회의10/관련기타21/무관6. 종료시각질문3개는기타로정정, 무관6개는실제저녁·축구잡담. 조건부지지와회의 경계는여전히모델판단편차가있으며모든글의의미정확성을보장하지않음. 파일 `tmp/guard-recovery/opinions-overview-replay-{result,120b-result}.json`, 실서비스 GeminiCaller/OriginalStageFallback 경유, 기존분류결과재활용으로최종분류만각1회(전체99호출은2회). 최종 단계만 검사한 것을99개전체완료로보고하지말것.
- 실제AI결과를React화면에넣은브라우저검증도통과:관련45개분모/무관6/누락48표시,스크린샷 `actual-overview-top.png`, `actual-overview-bottom.png`(위와같은임시폴더). 기존99개전체분류미완료·공급자지연/형식오류는남은한계.
- 검증: backend1183개(1163통과/20생략),실패0,bootJar성공. frontend lint/API71/feed9/build/check:extension성공. 실제React 브라우저 fixture99개(75분류=관련63/무관12,누락24)에서 분모·비율·순서·필터·세부더보기·원문이동·320px·다크 확인. `/private/tmp/scrollfact-perspectives/overview-light.png`, `overview-narrow.png`, `overview-dark.png`.
- 서버PID92118, `tmp/runtime-opinion-overview-keyed/scrollfact.jar`, 기존neatore/Groq/NVIDIA ReplyGuard/키 유지, DB백업. 설치Whale 직접 종단검증은 아님. 기존 결과에는 새 분류가 없으므로 확장관리새로고침→기사새로고침→재분석 필요.

## 2026-12-09 관점 해석·표시 방식 개편 및 묶음 간 중복 통합

- 사용자 신고: 55댓글 중24개 미분류, 15개 관점의 긴 4열 범례, ‘이유가 명시되지 않았습니다’ 반복, 본문에 대한 반문을 반대 입장으로 잘못 읽음. 사용자가 원하는 것은 명시적 인과 이유만 추출하는 것이 아니라 본문에 비춰 댓글의 입장을 간략히 설명하는 것.
- 실제 신고 job `3b135b06-6374-4634-ab67-85b3f1087f17` 로그: Groq120b 불완전 응답→Groq20b UNKNOWN_QUOTE_REF→NVIDIA16초 transport timeout. 수집 문제가 아닌 생성/참조/대체 시간 문제. 기사 본문은 종전부터 전송했지만 이유 추출 지침이 좁았음.
- compact(Groq/NVIDIA) 출력은 배정마다 groupId+reason 두 필드. 서버가 해당 댓글 전체 원문을 연결하고 quoteRef/reasonKind 생성 제거. 필수 댓글ID/누락/중복/없는ID 검증 유지. reason은 본문·부모댓글을 읽고 어떤 입장을 말하는지 설명하도록 변경, 빈 해설/‘이유가 명시되지’ 반환은 거부. 질문의 표면 단어만 보고 시설 부족을 걱정하는 입장으로 분류하지 않게 반문 목표를 읽는 지침 추가. 개인적 동기나 이유를 지어내지는 않는다. 비Groq Gemini의 기존2단계 경로는 이번에 변경하지 않았음.
- 여러 batch의 서로 다른 label을 합치는 마지막 compact_grouping 호출 추가. 입력은 원문에서 나온 그룹 label/해석, 출력은 기존group ID 배정과짧은label. 원문댓글과개별해석은 그대로, 전체group ID 정확히1회여야통과. 찬반·대상·수치·조건 차이 유지 지침.20초초과시생략/후보4초/전체deadline유지. 실패하면 기존분류보존. 단일batch도 통합 전에checkpoint를 저장해 통합timeout이 완료결과를 지우지 않도록회귀검증.
- UI: 탭외곽 유지. 4열범례와전체여러색게이지 제거, 수집댓글수/분류수+댓글수순 접이식행으로 변경. 처음4관점, 나머지추가관점버튼. 제목/댓글수/전체수집댓글비율/작은가로막대. 미분류는별도접힘영역이며관점수에넣지않음. 댓글중복으로보이던미확인체크영역제거. ‘이댓글의입장’ 아래해석. 과거저장결과의‘이유가명시되지’는노출하지않되 AI해석을지어채우지않음. 새해석은재분석필요.
- 검증: frontend lint/API70/feed6/build/check:extension 통과. `frontend/tests/perspectives-browser.mjs` 실제React 55댓글/24미분류/14관점fixture: 초기4행,전체펼치기,원문이동,중복체크없음,320px가로넘침없음,다크모드확인. screenshot `/private/tmp/scrollfact-perspectives/compact-light.png`, `compact-dark-expanded.png` 시각확인. 설치Whale종단검증은아님.
- 실호출(직접작성학교기사/55댓글): 개선해석만 적용한 `dc9611d2-c353-4722-ad1d-addcb2b5f502` first1.328초,total11.621초,55/55배정·이유없음0,그룹27개중복. 통합추가후 `9ee85433-2e5b-4468-96b6-a3c66e9e4e72` first1.429초,total21.675초,55/55배정·10그룹·이유없음0. 찬반/선착순vs추첨각분리,시간대나눔의2유사표현만동일그룹. opinions input13971/output3284(통합포함),context3180/458,overview596/227. 원시결과 `tmp/guard-recovery/opinions55-{reading,grouped}-{result,frames,summary}.json`, 의미대조grouped-quality.json. 총2회전체분석. 사용자실제55댓글은제공자에재전송하지않았음.
- 한계: 두실호출모두ContextGuardpartial. 의미통합은모델판단이고모든실제기사정확성/30초내성공보장아님. 일반기사55댓글전체를완료했다고보고하지말것. 기존결과자동재생성없음.

- 최종 백엔드1181개(1161통과/20생략), 실패0, bootJar성공. 운영PID84061 / tmp/runtime-opinion-reading-final/scrollfact.jar / localhost8080. 기존neatore/API키/ReplyNVIDIA보존, before.db백업. 확장관리새로고침→기사새로고침→새분석필요. 마지막수정은통합대기중단시checkpoint보존이며실제추가생성없이회귀검증.

## 2026-12-08 후속: 댓글 52개 분류 종료 원인 수정·클릭 구절 위 소형 리서치 창

- 이번 신고의 실제 job `c4f959c0-db01-4928-a491-935c75ded531`은 52댓글 수집 후 분류 중단. 직전 작업과 겹쳐 Groq/NVIDIA의 로컬 동시 실행 한도가 차자 각 후보를 한 번씩 건너뛰고 전체 관점을 포기했다. OpinionBatches 역시 한 묶음 오류가 다른 성공 묶음까지 버리는 구조였음.
- OriginalStageFallback: 실제 HTTP 전 admission 대기만 별도 식별, 다른 후보부터 시도하고 남은 예산 안에서 재방문한다. 실제 Retry-After/쿼터는 유지하며 사용 불가능한 제공자로 무한 요청하지 않는다. OpinionBatches는 완료 순서 수집·checkpoint 보존, 최대 24댓글 또는 텍스트 5,000 UTF-8 바이트(부모/본문은 별도 유지), 2개 동시, 24초 예산. 상위27초 coordinator가 끝나도 완료 checkpoint를 반환. `opinionStatus=partial`을 서버·클라이언트·API 문서에 추가했고 미분류는 회색, 성공으로 위장하지 않음. 기존 수동 recover API는 부분 댓글 전용 복구를 지원하지 않으며 현재 확장에서는 호출하지 않는다.
- 사용자 최신 디자인 정정: 중앙 대형 모달을 제거. native 비모달 popover가 클릭 구절 바로 위에 최대 폭320/높이320px로 표시된다. 위 공간 부족 시 아래, viewport 경계 안으로 보정. 배경 dim 없음, 바깥 클릭/Escape 닫기, 기존 작업/결과 유지. 실제 Chrome에서 좌표/크기/비모달/5색 변경/원문 동시 변경/닫기/재열기 검증, `/private/tmp/scrollfact-research-popup/research-popup.png` 시각 확인.
- `research_no_independent_evidence`는 선택한 기사를 다시 인용해 검증하려던 경로. 같은 기사만 인용하면 최대2회 다른 원문 검색·읽기를 요구하고, 끝내 독립 근거가 없으면 `uncertain`과 한계를 반환한다. 단순 오류 문구 숨김이 아님. 실제 외부 출처가 발견되면 정상 판정, 읽지 않은/부정확한 인용 검사는 유지. 검색 원문은 untrusted data. 원래 기사만 근거로 supported/contradicted/overstated 허용하지 않는다.
- 실호출 새 합성 도서관52댓글 1회: `fd0b372f-5999-45a7-a83e-d0c2e9c94d64`, first text1.538초/총10.335초,52/52배정, Context completed3cards,issues0. Groq120b+NVIDIA 자동전환 및 로컬busy후 재진입 실제 확인. opinions input12712/output3049,context3018/460,overview432/183. 원시 결과/시간 `tmp/guard-recovery/opinions52-popover-{result,frames,summary}.json`.
- 품질 한계는 별도: 배정은52/52이나 비슷한5가지입장이14개label로 과분화. Groq120b 첫24댓글은 명시된 이유가 있는데도 not_stated를 반환한 사례 포함. 그러므로 분류 가용성 회복/연결 통과를 의미 품질 완성으로 주장하면 안 된다. 이번에 실제 사용자의52댓글을 제공자에 다시 보내지는 않았다. 실제 웹 리서치·설치Whale의 사용자 계정 종단 확인도 별도이며, 제어된 SSE/브라우저와 검색 엔진 단위 검증을 구분한다.
- 검증: frontend lint/API70/feed6/build/check:extension, search Node16 통과. backend1178개(1158통과/20생략), 실패0·bootJar 성공. 소형 팝오버·지역 그룹·같은 그룹 이동 안정성·비개입 이전 설명 유지·최상단overview-only 브라우저 검증 통과.
- 운영서버 PID77308, `tmp/runtime-opinion-recovery-popover/scrollfact.jar`, localhost8080. 기존 neatore/API키/ReplyNVIDIA 설정 보존, before.db백업. frontend/dist 새 빌드. 적용하려면 확장 관리 새로고침 → 기사 새로고침. 영구 저장된 기존 분석이 저절로 재분석되지는 않음.

## 2026-12-08 후속: 밑줄 클릭 리서치 팝업·지역 문단 묶음·댓글 분할 폴백

- 최신 사용자 요청 구현: 패널 하단에 반복되던 미확인/AI Research 구절 목록 제거. ContextGuard 원문 인용 밑줄 클릭 → native dialog 팝업 → 선택 구절의 AI Research 실행. 진행/중단/근거/출처/다른 웹 관점을 팝업 안에 표시. 닫기는 작업 취소가 아니며 재열기만으로 추가 호출하지 않는다. 완료 시 같은 sourceId+quote의 패널 밑줄과 content script 원문 밑줄 즉시 갱신. 미완료/중단은 회색 유지. 완료되지 않은 preview에서는 연구 버튼을 활성화하지 않는다.
- 기존 supported(초록), contradicted(빨강), uncertain(노랑)에 overstated(주황)를 검색 출력 계약·클라이언트·content script에 추가. gray unchecked와 합쳐 기존 5단계. 과장은 실제 읽은 1차 자료의 범위/확실성 반증 인용이 필요하고, 자료 부족을 거짓/과장으로 인증하지 않는다. 서버 research claim 검증은 저장된 원문 속 정확한 ContextGuard anchor/related 인용도 허용한다. 임의 미연결 문장은 여전히 거부. 제목 $title 밑줄은 연구 버튼 대상에서 제외되어 있다.
- contextGroups는 의미적 원거리 연결과 시각적 묶음을 분리: 연속한 인접 원문만 묶고 최대 4문단. 같은 카드는 떨어진 지역 그룹에서 재등장할 수 있고, 원거리 근거는 인용 링크로 남긴다. content controller는 같은 묶음 안 이동 시 active class/ParagraphTarget overlay를 제거 후 재생성하지 않는다. ReadingFlow는 같은 묶음/비개입 구간에서 설명을 유지하며 맨 위에서는 전체 맥락만 보여준다.
- 관점 원인: 댓글 >12개는 거대한 2호출/반복 schema 경로를 사용하여 45댓글 예약 토큰 13665가 Groq 8k 한도를 넘었음. OpinionBatches는 소유 댓글 12개씩, 부모 댓글은 맥락으로 보존하되 중복 투표 제외, 각 batch 별 OriginalStageFallback. Groq/NVIDIA shared assignment schema 단일 호출 사용. 4개 동시 batch가 로컬 모델 semaphore를 고갈시켜 모든 대체를 건너뛴 실제 실행을 확인해 2개 동시 실행으로 제한. validationReason/path 로그 추가. 이미 성공한 batch는 다른 batch 폴백 때문에 다시 호출하지 않음.
- 관점 한계: batch 간 정확히 같은 label만 병합한다. 유사한 label의 의미 병합은 아직 없으며, 전체 한 batch 실패 시 전체 관점 계약을 통과하지 못할 수 있다. 두 번째 실호출(새 합성 도서관 45댓글)은 first text 1437ms, total15070ms, 45/45 배정, NVIDIA input15708/output3096. 그러나 21개 그룹으로 과분화했고 첫 batch에서 7개 댓글을 순서 메모로 잘못 해석한 의미 오류가 확인됨. 따라서 45개 배정 성공이 분류 품질 완성을 뜻하지 않는다. ContextGuard는 1카드, 2개 source unreviewed로 여전히 partial. 원시 내용은 tmp/guard-recovery/opinions45-final-result.json, 측정 summary/frames 같은 접두 경로. 직전 4동시 실패 실행은 opinions45-live-* 보존. 외부 생성은 이 2회 전체 분석만 수행.
- ReplyGuard: 반문/물음표만으로 no_issue 판단 금지, 가용성/수용능력/이미 시행 중인지 전제를 원문과 비교하되 정책 입장을 반대로 바꾸지 않도록 지침 강화. 새 긍정 예시를 승인 없이 넣지 않음. 제안 없는 화면의 빈 ‘수정 제안’ 제목을 숨기고 + 사용자 추가 요청은 보존. 이 수정의 실제 모델 의미 품질 재검증은 아직 수행하지 않았음.
- 검증: backend1172개(1152통과/20생략), bootJar. frontend lint/API69/feed6/build/check:extension. search Node14개. Chrome 실제 React/useResearch/SSE+DOM 제어 응답으로 5단계 색, 팝업 클릭/Escape/재열기, 패널+원문 동시색, 지역 그룹/같은 그룹 안정성/비개입 유지/top-only 확인. 테스트 frontend/tests/research-popup-browser.mjs. 실제 웹 검색 제공자와 설치 Whale 종단 검증은 이번에 수행하지 않았음. 리서치 결과 리로드 후 영구 보존도 미구현.
- 운영 서버 PID73541, tmp/runtime-research-popup-final/scrollfact.jar, localhost8080. neatore/기존 암호화 키/Context Groq20b/Reply NVIDIA 설정 보존, DB backup before.db. 최신 frontend/dist 빌드 완료. 확장 관리 새로고침 → 기사 새로고침 필요. API 문서 README 마지막 ‘밑줄에서 여는 외부 리서치’ 항목 추가.

## 2026-12-08 후속: 수동 재시도 화면 제거·관점 자동 폴백 시간 보완

- 사용자 요청: ‘확인된 내용부터…남은 부분 재시도’ 문구/버튼 제거, 복구는 자동으로 수행. main/useUpload에서 수동 recover 함수·상태·클릭 경로 삭제. 관점 화면의 ‘다시 분석하기’ 버튼도 제거. 최초 서버 작업의 OriginalStageFallback가 미완료 단계만 자동 전환한다. 기존 retry API는 호환용이며 현재 확장은 호출하지 않는다. 전체 분석 새로 시작/네트워크 연결 재개는 별개.
- 실제 사용자 최근 job 6fe65bec-baed-4b6f-82bd-560468b59cc1 로그는 이미 Groq20b→NVIDIA→Groq120b 자동전환을 보여줌. Groq 댓글 token_capacity, NVIDIA 댓글8000ms timeout, context NVIDIA partial 및 Groq120b invalid_reader_output 후 종료. 따라서 버튼만 눌러야 폴백이 시작되는 상황은 아니었으나, 종료 후 남겨 둔 수동 복구 UI가 사용자 요구에 어긋났음.
- NVIDIA 댓글 후보도 문맥과 같이 최대18초 허용해 과도한8초 중단을 보완. 요약4초/Groq8초, 전체27초 coordinator·접수28초 예산·29초 watchdog 유지. 전 후보가 불가하면 완료 내용을 유지하고 partial 상태·관점 원문은 보존. 완료 판정을 위조하거나 무한 재호출하지 않는다. 이 변경이 모든 원문의 의미 품질/성공을 보장하지 않음.
- 검증: 백엔드1168개(1148통과/20생략), bootJar. API68/feed6/lint/build/check:extension 통과. 실제 Perspectives/LoadingProgress 렌더에서 수동 버튼 없음·자동전환 상태 유지, reader 번들에서 신고 문구/버튼 제거 확인. 서버 댓글 실패→다른 후보 자동호출 및 NVIDIA 후보별 시간 회귀 추가. 새 외부 AI 호출은 하지 않았고 설치 Whale 종단 검사는 별도.
- 적용 PID71172 / tmp/runtime-automatic-fallback-only/scrollfact.jar / localhost8080. 기존 계정/암호화키/모델 보존, before.db 백업. frontend/dist 새 빌드 적용을 위해 확장 관리 새로고침→기사 새로고침 필요.

## 2026-12-08 후속: ReplyGuard 실제 삽입·삭제·교체 / 대기 즉시 전환

- 최신 사용자 정정: 문제를 발견하면 수정하되 완성 댓글을 먼저 생성해 diff처럼 표시하지 말 것. 필요한 추가만·삭제만·교체를 모델이 결정하고 원문 나머지와 입장은 보존. ‘수정하지 않기’를 대안으로 삼지 않는다. 단, 허위·반대 의견 생성이나 잘못된 검토를 성공으로 위장하지 않는다.
- ReplyPatchContract schemaVersion2에 insert와 placement(before/after/빈 문자열) 추가. insert는 유일한 원문 anchor를 지우지 않는 start=end 연산. replace/delete는 기존 호환 유지. 서버 조립→프론트 독립 검증→위젯 diff 표시→입력창 적용까지 같은 edits 사용. 사용자가 제안을 직접 고친 경우에만 로컬 diff. 모델 전체 text는 여전히 무시. 설명만 먼저 스트림하고 패치 내용은 검증 후 표시한다.
- 지침은 전체 댓글 작성이 아닌 원문 연산 계획부터 요청하도록 수정. 삭제·삽입만도 완전한 제안임을 명시. 새 모범 답안은 승인 없이 추가하지 않았다. 신고된 ‘보내면 되잖아→보내면 되겠어?’처럼 요구를 반대로 바꾸는 좁은 형태 검사를 추가(완전한 의미 검증 아님), 거절하면 기존 자동 폴백으로 진행.
- ScrollFact original selective: rate_wait/retry_wait 직전에 후보를 중단하고 다른 제공자로 자동 전환. 일반 요약 후보4초/단계 후보8초, NVIDIA 문맥 후보는 기존 측정 지연을 감안해18초까지 허용하되 전체 coordinator27초로 제한. 서버 접수부터 경과한 시간을 빼 모델 작업 최대28초 예산, 큐 포함29초+1초 주기 watchdog. 남은 예산 없으면 새 호출하지 않음. recovery27초/client30초. ReplyGuard 기존 후보6.5초/전체20초 유지. 전부 불가하면 검증된 내용 보존/미완료 상태로 종료하며 30초 안에 모든 AI 의미 검증이 성공한다는 보장은 아님. 로컬 서버/네트워크 자체 지연은 별도.
- 검증: 백엔드1166개(1146통과/20생략), bootJar; 프론트 Reply24/API67/feed6, lint/build/check:extension 통과. 남은 시간 예산·취소·대기 즉시 전환·혼합 찬반 보존 회귀 포함. 실제 로컬 Chrome textarea/contenteditable에 삽입만/삭제만을 표시·적용·undo한4경우 통과. 설치 Whale 종단 검사와 구분.
- 실제 운영 SSE 새 합성 사례2건(모범답안 추가 아님): 조건 삽입 첫설명745ms/최종5716ms, NVIDIA patch_item 거절→Groq20b 자동복구; 삭제만 첫설명422ms/최종2006ms NVIDIA완료. 기존 입장 보존. 괄호 삽입/삭제 뒤 공백은 남아 표현 품질까지 완벽한 것은 아님. 사용자 정치 댓글 등 과거 외부 전송 거절 건 재전송하지 않음. 증거 tmp/guard-recovery/live-patch-operations.json, patch-operations-browser-result.json.
- 운영 적용 PID67960 / tmp/runtime-reply-patch-operations-final/scrollfact.jar / localhost8080. 기존 neatore·암호화키·Groq20b·Reply NVIDIA 유지, 같은 폴더 before.db. frontend/dist 빌드 완료. 확장관리 새로고침→기사 새로고침 필요. 임시 검사 Vite 종료.

## 2026-12-08 후속: ScrollFact 단계 내 자동 폴백

- 요청: 본문/관점에도 폴백, 중간 노란 경고창 제거. 운영 original(Groq selective)에 `OriginalStageFallback` 연결. 현재 계정 모델 → NVIDIA(기존 키가 있을 때) → 다른 Groq20b/120b. 같은 원문 스냅샷/검증 계약을 사용하며 무작위 재생성·키 교대는 하지 않는다. 기존 Gemini 비selective 경로는 이번 폴백 변경 대상이 아니다.
- 요약 후보당5초, 문맥/댓글 후보당16초, 최대3후보. 기존 전체55초 마감 유지. 실패한 단계만 전환하며 이미 완료된 요약/댓글/검증된 문맥 카드는 보존한다. partial context는 원문 ID·인용 재검사 후 병합. 이전 후보의 늦은 스트림/결과는 무시하며 취소 시 다음 모델을 호출하지 않는다. 후보별 원인/소요시간 로그 추가, 문맥 합산 토큰의 model 필드는 참여 모델을 ` + `로 표시한다. 거절된 생성의 토큰은 기존 caller 로그에서 별도 확인해야 한다.
- NVIDIA는 기존 JSON+SSE 어댑터 사용, max_tokens/enable_thinking:false, 원문 연결 검증/필수 예시 그대로 유지. 현재 입력·원문은 자르지 않으며 큰 댓글 입력의 분할 처리를 구현한 것은 아니다.
- 추가 원인: 실제 폴백 결과를 프론트 isOriginalResult에 통과시키자 compact 댓글 경로가 commentInterpretations를 비워 전체 성공 결과를 거절하는 계약 불일치 확인. 기존 검증된 그룹 라벨/이유를 해당 필드로 투영하고 target/qualification은 빈 값으로 유지(새 사실 추정 없음). 저장된 기존 완료 결과도 GET 시 원문·전체 댓글 배정을 검증한 뒤 같은 호환 투영을 제공하며 DB/AI 재호출 없이 복구한다. 누락된 댓글 배정이나 가짜 인용은 계속 거절한다. 최종 서버에서 위 합성 분석을 GET으로 재조회하여 댓글3/해석3과 실제 프론트 isOriginalResult 통과를 확인(tmp/guard-recovery/original-live-projected.json).
- 프론트: 서버 내부 폴백 후 다시 전체 복구 체인을 자동으로 호출하던 중복 제거. 진행은 회색 한 줄, 노란 notice 박스 제거. 전부 소진해도 검증된 내용을 유지하며 남은 부분 재시도만 제공한다. 실패를 성공/검토 완료로 바꾸지 않는다. 수동 retry는50초 서버/55초 클라이언트, 외부 Research 밑줄도 유지.
- 검증: 전체 백엔드1159개(1139통과/20생략), API67/feed6, lint/build/check:extension. 새7개 서버 테스트는429→다른 후보, JSON 오류, 부분 카드 보존, 타임아웃/늦은 청크, 취소, 성공 단계 중복 방지, 실제 NVIDIA 형식의 모의HTTP/SSE를 검사. 프론트는 실제 LoadingProgress 렌더에서 model_fallback 회색 진행 확인(설치 Whale 종단 검증과 다름).
- 실 API 새 합성 도서관 글1건: 첫 의미 텍스트1439ms/전체5285ms, 본문3/댓글3 모두 보존·배정, overview/context/opinions 완료, issues없음. Groq20b 댓글 invalid_reader_output 및 context partial → NVIDIA로 복구. 요약은 재호출하지 않음. 생성5회이며 일반 성공률/품질 완성의 증거는 아님. 카드의 ‘일반 방문객은 참여 불가능’ 표현은 회원 등록 가능성을 풀어 설명하지 않은 의미 품질 한계가 남는다. 증거 tmp/guard-recovery/original-live-{result,frames,summary}.json.
- 실행 중 계정 neatore/Groq20b·Reply NVIDIA 및 암호화 키 보존. 최종 운영 PID65412, tmp/runtime-original-stage-fallback-contract/scrollfact.jar, localhost8080; before.db 백업. 확장 관리 새로고침 후 기사 새로고침 필요.

## 2026-12-08 후속: ReplyGuard 스트리밍·폴백·입력 종료 / 부분 복구

- 사용자 최신 요청: ReplyGuard 첫 글자부터 실제 HTTP 스트리밍, 응답 전 원형 로딩→첫 글자에 확대→글자 누적, 다중 폴백, 입력 종료 인식 개선. ScrollFact 미완료 단계만 복구, 비개입 문단에서는 이전 묶음 유지, 맨 위는 전체 맥락만 표시.
- **노란 오류창 직접 원인 확인**: 실제 저장된 두 결과(cd849997…,c861178d…)의 요약·문맥 카드·인용은 유효했지만 서버 NON_NULL이 생략한 `issues.providerHttpStatus`를 프론트가 거절해 전체 결과를 버렸다. optional/null 허용 후 저장 결과 두 건 모두 isOriginalResult 통과. 인용 검사/완료 상태를 느슨하게 만든 것이 아니다.
- `/v1/analyses/{id}/retry`: 기존 selective original의 미완료 단계만 재호출, 성공한 단계와 검증 카드 보존/병합, 전체22초, 중복409. 자동1회+사용자 재시도. 동일 snapshot 기반이며 원문 재수집 없음. 복구는 Groq 반대 모델20b/120b. 큰 댓글 집합 입력 초과는 여전히 남으며 이 작업을 댓글 분할 해결로 표현하지 않는다.
- ReplyGuard `/stream` SSE 추가. 제공자 stream:true→실제 바이트 청크→public reason/replacement의 누적 draft→검증된 result. 내부 생각/ID/인용은 중간 노출하지 않는다. 기존 JSON도 유지. 초안버전 확인/적용 직전 검증 유지, 생성 중 apply 불가, 입력 포커스 유지. 다른 attempt에서는 임시 내용 초기화. 키 있는 NVIDIA→Groq20b→Groq120b, 후보6.5초/총20초, 실패 후보 cooldown, 동일 세션 이전 작업 interrupt. 전부 실패는 review_incomplete 중립 안내이며 체크 아님. Together 인증 실패 키는 자동사용하지 않음.
- IME: isComposing 실제 값, compositionend/keyup 종료, nested contenteditable input/MutationObserver, 같은 내용의 중복 이벤트는 재예약하지 않음. debounce650ms. sourceKey는 실제 원문 ID/본문으로 비교하여 스트리밍 해설의 변경 때문에 무한 재검토하지 않음. 문맥 갱신 이벤트가 작성 중 위젯을 무조건 초기화하던 것도 수정.
- ReadingFlow는 이전 방문 그룹을 기억하고 비개입 문단에서 유지. top은 overview만, 카드/범례/이미지 목록 제외. top 스크롤은 과거 수동 선택보다 우선한다. 부분 실패는 작은 복구 상태로 표시하고 완료 결과를 유지한다.
- 검증: 백엔드1150개(1130통과/20생략), bootJar; API66/feed6/Reply22, lint/build/check:extension. 실제 로컬 Chrome widget+React 제어 응답으로 IME·중복 이벤트·첫 글자 확대·검증 전 적용 잠금·포커스 유지·옛 초안 무효화·비개입 유지·top-only 통과. 실제 Spring HTTP 스트림에서 최종 result 전에 draft 수신을 테스트했다. 설치 Whale 종단 검증과 구분한다.
- 실 API **새 합성 도서관 사례 한 건만** 호출: 첫draft1076ms/최종11742ms,19 draft 이벤트,NVIDIA patch_item 거절→Groq20b6.5초 지연→Groq120b 성공. 원래 요청된 정치 댓글/승인 사례3건 외부 전송은 이전 승인 거절/질문 미응답 상태라 우회 재실험하지 않았다. 새 합성 출력은 ‘월요일에만’이라는 불필요한 한정을 추가한 한계가 있어 의미품질 완성으로 보고하지 않는다. 증거 tmp/guard-recovery/live-stream.json/browser-result.json.
- 운영 적용 PID59663, tmp/runtime-reply-stream-recovery/scrollfact.jar, localhost8080. neatore/암호화키/본문 Groq20b/Reply NVIDIA 유지. active 분석 없음 확인, 같은 폴더 before.db 백업. 확장관리 새로고침→기사 새로고침 필요. API문서는 reply-guard-v2.md/streaming.md 추가 항목 참조.

## 2026-12-08 후속: 통합 명세 ReplyGuard v2 1차 구현

- 사용자 지시에 따라 1차 구현. ReplyPatchContract: schemaVersion2/status/edits/findings, 교체·삭제 다중 패치, 정확한 원본 구간/유일성/겹침/인용/타입/결과 검증, UTF-16 위치는 서버 계산. 모델의 최종 text는 신뢰하지 않고 패치로 조립. 전부 삭제/문장부호만 남는 결과는 no_useful_edit findings로 전환. 모든 edits는 atomic 한 묶음 적용이며 개별 선택은 후속.
- source/logic/user_request 근거 구분. 근거 없는 인과관계·논리적 비약 타입 추가. 독립 추론에는 가짜 기사 인용을 강제하지 않지만 source와 다른 허용 타입을 검증. 보류 결과는 review_incomplete로 분리하여 no_issue로 위장하지 않음.
- system prompt를 판단 순서·보존 대상·확실성과 근거 부족의 차이·패치/피드백 역할·출력 계약으로 재구성. 정치 댓글의 반박형 출력은 금지 사례이며 새 승인 답안은 추가하지 않음. 승인된 4쌍은 내용 동일/형식만 새 계약으로 변환하여 실제 messages 전송; 테스트로 최종 문장 동일성 검증.
- 클라이언트 patches.ts가 독립 조립/인용/구간 재검사. 요청 UUID 및 draft/source SHA256 echo 검증, 기존 적용 직전 fresh/IME/취소 유지. 캐시 키는 프롬프트·모델·제공자 포함하고 요청 ID는 응답별 재부착. UI findings와 중립 안내 원형 badge, 체크와 구분, 수정 없으면 apply 숨김. 기존 디자인·+템플릿·사용자 직접 수정 유지.
- 검증: 백엔드1143개(1123통과/20생략), bootJar; 프론트 lint/build/check:extension/API65/feed6/Reply20. 로컬 Chrome 실제 widget/검증 코드+제어 응답으로 안내/체크/포커스/원형/교체·삭제 적용/실행취소 확인. 두 구간 수정은 undo2회 필요. 설치 Whale 실기사/실AI 검증과 구분한다.
- 실제 NVIDIA 3사례 생성 검사는 자동 승인 검토가 구체적 정치 댓글/승인 예시의 외부 전송에 명시 승인 필요하다고 거절하여 실행하지 못함. 사용자에게 전체3/정치제외2/로컬만 선택 질문 대기. 우회 호출하지 말 것. 새 계약 실제 AI 품질은 미측정.
- 서버 적용 PID53078, tmp/runtime-reply-patches-v2/scrollfact.jar, localhost8080. 기존 neatore/암호화 키/Context Groq20b/Reply NVIDIA 설정 유지, 적용 전 active job 없음 확인 및 DB before.db 백업. dist 빌드 완료, 확장 관리 및 기사 새로고침 필요. docs: frontend/docs/api-handoff/reply-guard-v2.md. 증거 tmp/reply-patches-v2/browser-result.json. Context 의미 품질 미해결 상태는 바뀌지 않음.

## 2026-12-08 후속: 통합 명세 검토 및 문맥 묶음 UI 동기화

- 사용자 첨부 52df4b3c… 통합 기술 명세 937줄/30항 전체 검토. 원본 보존본 및 항목별 현재 구현 대조는 docs/ai/specifications/2026-12-08-integrated-guard-{user-spec,review.ko}.txt. **새 ReplyGuard edits/findings/status 계약을 구현 완료한 것이 아니다.** 최신 방향은 교체·삭제·문제 안내·유지를 구분하고 사용자 입장/말투를 보존하는 것이다. 근거 없는 인과관계의 단순 완곡화는 해결로 보지 않지만, 원문 밖 주장이라는 이유만으로 삭제하지 않는다.
- pending: 정치 댓글의 수정 예시를 사용자에게 요청했으나 아직 승인받지 않음. 임의의 모범 정치 댓글을 추가하지 않았다. ReplyGuard의 현재 needed=false→clear 표시 경로와 단일 draftQuote/replacement 계약은 새 명세 적용 시 변경 필요. findings 스키마, 상태 불변식, 의존 패치 묶음, 반복 인용 위치, 스키마/캐시 버전, 기술 실패와 no_issue 구분을 먼저 정해야 한다.
- 별도 버그 수정: ContextGuard가 current 문단을 related 인용에서 제외해 같은 강조 묶음의 29→30 이동 때 우측 인용이 뒤집혔다. contextGroups를 page intervention 그룹과 패널에서 공유하고 연결된 body ID의 전체 컴포넌트를 표시. related 전부 함께 표시, 그룹 번호/이동/Research 대상도 묶음 단위로 유지. 같은 제목만 공유하는 별개 body 그룹은 합치지 않음.
- 로컬 Chrome에서 실제 ContextGuard/Interventions 모듈과 제어된 기사 인용으로 두 구절 동시 표시·29→30 원문 이동 후 DOM 동일·source jump를 확인. tmp/context-group-sync/browser-result.json 및 group.png. AI 재호출 없이 UI 동작만 검사했고 임시 서버 종료.
- 검증: frontend lint/build/check:extension/API65 통과. 렌더 테스트에 같은 묶음의 완전 동일성(간접 연결 포함), 다른 묶음 전환, 공유 제목 분리, Research 안정성 추가. 서버/AI 제공자/키/DB는 이번 작업에서 변경하지 않음. 확장 dist 빌드됨. 설치 Whale 실기사 재검증은 수행하지 않았으므로 확인했다고 말하지 않는다.

## 2026-12-08 후속: 사용자 첨부 ContextGuard 개선안 적용

- 첨부 bf97d295…의 방향을 적용했다. `ContextLinkContract`와 `prompts/context-guard-selective.en.txt`: 부분 읽기/전체 맥락/해석 차이 기준, 조건·범위·주체·확실성·통계·원문 내 상충정보. 요약/외부판정/저자 가치평가와 구분. 새 지침은 실제 Groq 호출에 사용되며 wire 테스트로 예시 포함 확인.
- 모델 출력은 `cards`(kind,heading,explanation,anchor,related)와 `reviewedSourceIds`로 축소. 상세 inspections, 모든 숫자 후보 comparisons, verdict/target/time/scope/relation, 강제 시간 문구/빈 boundary 출력을 제거. 숫자 문자열 일치 후보를 더 이상 강제하지 않으며 전체 원문에서 의미 관계를 찾게 한다. 원문·제목·메타데이터 입력은 유지. 기존 `ContextGuardComparisons`는 연구 비교용으로 보존하며 Groq 운영 경로에서는 호출하지 않음.
- 공개 API 카드 id/boundary/coverage는 호환 유지. 서버 exact 원문 인용, 자기 인용/중복 검증 유지. 누락된 ID는 partial이나 유효 인용 카드까지 버리지는 않음. ID 목록은 모델의 검토 영수증이지 의미 누락 없음의 증거가 아님. Overview는 핵심 제한·최대추산/대상/확정여부·복수 원인을 우선하여 350자 제한 유지.
- 필요/불필요/부정 조건 반전의 3개 대조 예시를 별도 리소스에 두고 system에 실제 포함. 기존 단계별 실패 사례도 유지. 자동 예시 검사에 ReplyGuard 사례 승인을 재사용한 것이 아니며 ReplyGuard는 변경하지 않음.
- SSE 신규 cards 공개 prose 추출 유지. 추가 발견: 소스만 도착한 첫 preview(overview 빈 문자열/contextGuard null)를 프론트가 거절하던 것을 허용하여 초기 contextDraft 유실 방지. 모델 내부 사고/ID/인용은 draft로 노출하지 않음.
- 출력 예산 2048~4096 동적, `SCROLLFACT_CONTEXT_REASONING_EFFORT` low/medium/high 지원. low/medium 비교에서 품질 우위를 확인하지 못해 기본 low 유지. Groq 공식 문서 https://console.groq.com/docs/reasoning 확인. 응답을 더 빨리 얻는 것과 의미 품질 개선을 구분.
- 실호출7회 입력26165/출력3062토큰. 초기2회는 동일 GeminiCaller 구현+GeminiCallPolicy.production rate값; 후속5회는 GeminiCaller.groq 공유 운영 제한 정책. 기존 재시도/503 정책 수정 없음. 최종 negative 통제 사례만 불필요 카드1→0 개선. 실제 기사 최종1.708초지만 오인용/조건오해로0카드 partial, Signal 이전 후보 의미 반전 미해결(최종 재호출 없음). **프롬프트 적용을 기능 품질 해결로 보고하면 안 됨.** 반복 연구는 여기서 멈추고 실패를 기록했다.
- 백엔드1136개(1116통과/20생략)/bootJar, 프론트lint/build/check:extension/API63 통과. output/contextguard-benefit-revision/에 현재 요청 전문·JSON·ZIP·의미검토 포함CSV·한계 txt. 과거 output/contextguard-prompt-audit는 그대로 보존. wire는 저장된 기사로 로컬재구성, 과거 실통신 캡처라고 표현하지 않음.
- 서버 적용 PID47091 / tmp/runtime-context-benefit/scrollfact.jar / localhost8080. neatore·암호화 키·Groq20b·ReplyGuard NVIDIA 설정 유지, DB before.db 백업. 적용 전 진행 분석 없음 확인. 확장 관리 새로고침→기사 새로고침 필요. 설치 Whale 시각 종단 재검사는 이번 범위에 포함하지 않았음.

## 2026-12-08 후속: Context Guard HTTP 스트리밍 표시 경로 수정

- 사용자 요청: 전체 50초보다 ‘그동안 생성되는 글이 안 보이는 것’을 해결하고 실제 Context Guard 요청문 전문을 제공. HTTP SSE를 통해 제공자 응답 생성 중의 공개 텍스트를 보내며 완료 후 가짜 타이핑을 추가하지 않았다.
- 원인: ContextDraftText가 구형 decisions/rows.card만 읽고 현재 Groq comparisons의 heading/explanation을 버림. 첫 contextDraft가 기존 preview가 없으면 폐기됨. ReadingFlow는 기사 중간에서 overview draft를, 기사 맨 위에서 context draft를 숨김. HTTP 완료 시 검증 보고서를 전달하기 전 초안을 지움.
- 수정: comparisons 공개 필드 디코딩, 본문 준비를 기다리지 않는 revision=1 첫 preview, 성공한 초안을 검증 보고서 교체 시점까지 유지(실패 시 제거). 분석 중에는 스크롤 위치와 상관없이 전체 맥락·생성 중 해설을 표시하고 먼저 완료된 연결 카드도 유지. 완료 후에는 기존 ‘맨 위는 전체 맥락/본문은 해당 연결’ 정책 유지. 원문 이동 가능하며 입력을 가리는 화면/스피너 없음.
- 실제 전송 구성 코드로 저장된 기사 입력을 재구성해 output/contextguard-prompt-audit/ContextGuard-전체-요청문.txt 및 ZIP 제공. 두 요청(context/overview) 모두 stream=true, 전체 시스템·예시·스키마·원문·옵션 포함. 인증 헤더 없음. 과거 마지막 네트워크 요청 캡처라고 주장하지 않는다.
- 검증: Groq 실제 wire 형식의 로컬 HTTP SSE 통합 테스트에서 응답 종료 전 공개 해설 callback 확인; 내부 이유/ID/사고 텍스트 미노출, 실패 시 초기화 검증. 실제 React 컴포넌트 브라우저 검사에서 위/중간 위치 총6회 부분 텍스트 증가·분석 중 원문 이동 확인. 브라우저 검사는 제어된 텍스트 재생이며 설치 Whale 실호출 화면 검사와 구분한다. 임시 검사 화면과 서버 삭제/종료.
- 동일 기사 실제 전체 job 254a4692-b84b-460a-ab02-2f0863d41bb9: 첫 텍스트 HTTP수신1.803초, 전체47.521초. 34문단/9댓글원문보존,9댓글분류. Context partial/0카드/35항목미확정은 여전히 품질 미해결. 자동재시도 실험 반복하지 않음. 입력11,689/출력2,419토큰. 증거 tmp/context-stream-fix/replay-{events,result,report}.json. 첫 수신 시각을 실제 사용자 브라우저 페인트 시간으로 표현하지 않는다.
- 최신 서버 PID43680 / tmp/runtime-context-stream-final/scrollfact.jar / localhost8080. neatore와 암호화 키·Groq20b·ReplyGuard NVIDIA 유지. DB 백업 같은 폴더 before.db. 프론트 dist 빌드 완료, 확장 관리에서 새로고침 후 기사 새로고침 필요.
- 프론트 lint/build/check:extension/API63 통과. 백엔드 최종 전체1129개(1109통과/20생략)·bootJar 통과.

## 2026-12-08 후속: 사용자 제공 ReplyGuard 판단 절차·UI·전체 재검증

- 최신 로컬 운영 PID41459 / `tmp/runtime-reply-process-final/scrollfact.jar` / localhost8080. neatore 계정·암호화 키·본문 Groq20b·ReplyGuard NVIDIA 설정 유지. 빌드 테스트 후 재시작했고 기존 DB 백업은 같은 tmp 폴더의 before.db. 실행 중인 분석이 없음을 확인 후 교체했다.
- 사용자가 보낸 영문 판단 절차를 `prompts/reply-guard-system.en.txt`에서 실제 system 메시지로 로드한다. 기존 system 내부 중복 장문 예시는 전송하지 않고, 승인된 3쌍+버스 명시적 요청 1쌍을 포함해 총10개 메시지를 전송한다. 사용자 입장과 잘못된 추론을 구분하고 판단→최소 수정→재검증을 지시한다. 자동 검토가 명백히 반말을 존댓말로 바꾸면 제안을 보류하며 검증 성공으로 위장하지 않는다.
- 고정 대안3개 제거. 수정 제안1개와 + 안의 사용자 요청 템플릿3개/직접 입력. 템플릿 선택은 입력만 하고 제출 때 호출한다. API style1/2는 호환용, UI 추가 요청은 style3. 최대폭560px, 변경 내역 기본 접힘/원문 문장 속 인라인diff, 나머지 초안 보존 적용. 로컬 브라우저에서 실제 위젯 승인답안 재생으로 확인했으며 설치Whale 종단 검사와 다르다. 확장 관리 새로고침→기사 새로고침 필요.
- 실호출 Reply4건 0.700~2.425초. 승인된 최소수정/버스자동/버스요청은 적합. 기사 밖 정치 원인 초안은 말투를 보존했지만 여전히 ‘원문 왜곡’이라고 설명해 품질 미해결. 승인 예시 통과를 일반화 성능으로 보고하지 않는다.
- Context: 사실 진술을 ‘주장인지 불명확’이라 하여 전체uncertain 처리하던 지침 혼동은 완화했지만 제목36조의 범위 연결은 Groq20b/120b 모두 미달. NVIDIA Context1회는40초 응답 제한. 검증을 끄거나 미완료를 completed로 바꾸지 않는다. 이제 `context_review_incomplete`와 검토/대기/거절/카드 수 로그로 HTTP성공과 검토 미완료를 구분한다.
- 댓글 배정 스키마 반복을 축소하며 모든 원문·댓글·필수ID/인용검증을 보존. 실제 전체 job d2d6b25f-8606-4318-b241-cf35fc4c411b: 첫텍스트1.624초/전체50.026초,34문단·9댓글원문보존,댓글전부배정,Context partial/0카드. **여전히 핵심 문맥 기능이 완성된 것은 아니다.**
- 백엔드1127개(1107통과/20생략)와bootJar, 프론트lint/build/check:extension/API61/feed6/Reply16 통과. 실제 생성11회 중 timeout1회 사용량미상; 알려진 입력44,222/출력10,030. Together 새키 공식목록HTTP403이라 사용가능미확인. [기록](../research/replyguard-process-2026-12-08.md), [CSV](../research/replyguard-process-2026-12-08.csv). 지침 전문/JSON/ZIP은 output/replyguard-prompt-audit. 그중 ‘현재본’은 최초링크보존용 **수정전**, ‘수정본’이 적용본. 마지막user입력은 자리표시자이지 과거실요청복원아님.

## 2026-12-08: ReplyGuard NVIDIA 운영 연결·Context 연결 누락 원인 수정

- 최신 운영 서버 PID37865 / tmp/runtime-nvidia-reply-final/scrollfact.jar / localhost8080. neatore 계정·암호화 키·본문 Groq openai/gpt-oss-20b 유지. ReplyGuard만 NVIDIA nvidia/nemotron-3.5-super-vl-120b-a12b, thinking off. 기존 OS Keychain 키를 환경으로 전달했으며 키 값은 파일/명령행/로그에 기록하지 않는다. 재실행은 `python3 scripts/run-backend-with-groq.py --reply-provider nvidia [--jar 경로]`. Windows는 NVIDIA_API_KEY 환경변수 필요. 기존 본문 `/status`는 ReplyGuard 상태가 아니다.
- 실제 ReplyGuard HTTP3건 1.359~2.353초, 반어의 근거 없는 비약 교정/개인 경험 유지/새 재택 오독의 최소 수정 확인. 마지막은 마침표 중복이 있어 서버 조립을 수정하고 저장 응답·회귀로 확인했다. 프론트는 NVIDIA AI 표시와 전송 제공자 안내만 바꾸고 디자인 유지. 설치 Whale 새 버전 위젯의 종단 재검사는 이번 차수에 하지 않았다.
- Context 원인: 본문별 reviewed만 있고 실제 연결 판단이 없었음, qualifies 판단과 별도 카드 생성 불일치, 복합 제목의 다른 수치 혼동, 원문 굽은 따옴표를 직선으로 바꿔 인용 거절. 제목-본문 수치 후보의 명시 대조, 해당 수치의 정확한 제목 구절 전달, 검증된 qualifies→카드 직접 조립, 원문 ID 내 유일한 표기 차이 복원을 구현했다. 사이트나 정답 문장을 하드코딩하지 않는다. 단일 문맥 호출 유지.
- **Context 의미 품질은 해결 완료가 아니다.** NVIDIA 동일 글 두 번에 핵심36조 연결2개가 남았지만 한 번은 다른 문단 검토 partial·내부 ID/문체 문제. 실제 운영 Groq20b는 같은 글에서 여전히 연결 누락/대상 오분류. 작은 쌍별 추가 대조 호출도 개선 실패여서 운영에서 제거했다. 추가 호출 반복이나 성공 위장 금지. 후보/원본응답은 무시 대상 tmp/context-comparison-check에 보존.
- 실제 생성12회, 총 입력43,851/출력20,439토큰. HTTP200과 제품 품질을 분리한다. [실험·원인·한계](../research/guard-connection-2026-12-08.md), [계측CSV](../research/guard-connection-2026-12-08.csv). 백엔드1124개(1104통과/20생략)·bootJar, 프론트 lint/API/feed/ReplyGuard diff·remote/build/check:extension 통과. 최신 dist 적용은 확장 관리 새로고침→기사 새로고침.
- Together 새 키를 전용 로컬 입력창으로 다시 받는 단계다. 새 키의 공식 API 인증·모델 검사는 입력 완료 후 별도 수행해야 한다. 저장 성공을 인증 성공으로 표현하지 않는다.

## 2026-12-07: Together·NVIDIA 두 Guard 실호출 비교

- 사용자 요청으로 저장된 두 키를 실제 공식 API에 검사했다. Together는 모델 목록·생성 모두401, 생성 오류코드 invalid_api_key. 저장 성공과 인증 성공을 구분한다. 사용자에게 실제 발급 서비스 확인 질문을 남겼으며 키를 채팅으로 요청하지 않았다.
- NVIDIA17회, Together 생성 거절1회. NVIDIA Lightning은 빠르지만 문장·형식 오류, 추론 켜면 Reply11초/Context47초로 불리했다. Super VL120B 추론 끔이 후속 후보. 운영 지침·승인 예시·현재 Java 검증기를 재사용했지만 제공자 전송은 별도 제한된 실험 호출기이며 운영 전체큐/확장 종단 검사는 아니다.
- Super 명확화 후보의 새 Reply 오독 교정은2.01초/반복1.88초, 두 번 모두 말투·입장·타인 경험을 보존. 실제34문단 Context는22.24초에 제목36조원 범위를 연결했지만 같은 입력 반복18.34초에는 연결0개로 다시 누락했다. **Context 품질/재현성 미달, HTTP성공을 제품 성공으로 포장하지 않는다.** 기존 운영 Groq 서버·계정·UI는 변경하지 않았다.
- 결과/한계/후속 설계는 [실험 보고서](../research/provider-guard-2026-12-07.md), PPT용 계측은 [CSV](../research/provider-guard-2026-12-07.csv). 키 없는 원본 실험 기록은 무시 대상 tmp/provider-guard-check. 총 입력47,089/출력13,814토큰(추론 포함), 소규모17회 HTTP200/재시도0을 서비스 전체 성공률로 일반화하지 않는다. 첫 content는 JSON일 수 있어 첫 의미 문장 표시 시간과 다르다.

## 2026-12-07 후속: Groq 20b·댓글 9개·ReplyGuard 실검토·추가 키 보관

- 사용자의 “댓글은 9개” 정정이 우선한다. 이전 저장 스냅샷의 5개는 전체 수가 아니었다. 실제 공개 전체 댓글 페이지에서 9개를 확인했다. 전체 댓글 링크가 이미 열린 탭이면 재사용하고, 없으면 동일 출처 iframe에서 공개 댓글 DOM을 수집한다. 새 탭은 열지 않는다. 게시자 정책으로 읽지 못하면 현재 화면 댓글과 실제 전체 수를 partial로 보존한다. 다른 출처/자격증명 URL은 거절한다. 로컬 실제 브라우저 DOM에서 9/9 수집·프레임 제거를 확인했다. **설치 Whale에서 새 iframe 경로로 네이버 9개를 자동 수집하는 최종 검사는 아직 완료되지 않았다**(Whale 기사 본문이 AX/화면에 나타나지 않는 상태).
- Groq `openai/gpt-oss-20b`로 전환했다. 기존 neatore 계정/암호화 키 유지. 실행본 `tmp/runtime-groq-20b-complete/scrollfact.jar`, PID13152, localhost8080. ReplyGuard도 같은 20b. Together/NVIDIA로 자동 전환하지 않는다.
- 429 거절 시 제공자 잔여 토큰 헤더가 있으면 로컬 예약 토큰을 중복 차감하지 않는다. RPM/Retry-After 제한과 503 재시도는 유지한다. 소규모 댓글 단일 호출은 commentInterpretations가 비어 있어도 검증된 perspectives가 있으면 opinionStatus=analyzed로 반환한다. 이전에는 결과가 있어도 게이지가 숨겨질 수 있었다.
- 현재 공개 댓글9개와 저장 본문34개를 내용 그대로 재구성해 실제 업로드→AI→SSE→결과 경로로 검사했다. job c472d4b1-d0e4-4509-9008-3930ee9cb527: 첫 생성텍스트1.342초, 전체50.265초, completed/issues없음, 원문·댓글 텍스트 유지, 댓글9개 각각1회 배정. 설치 확장의 캡처시간은 제외한다. Context Guard completed/카드0이며 정확성을 보장하지 않는다. **의미 품질 한계:** “돈에 코인에 욕심부리지 말고 사세요”를 투자 독려로 오분류했고 이유가 있는 댓글도 이유 미명시로 반환했다. 전체 처리 성공과 의미 품질을 구분하며 이 결과를 완성된 관점 분석으로 홍보하지 않는다.
- 설치된 Whale의 실제 댓글창에서 ReplyGuard 원형 버튼→실제 Groq 검토→제안 표시를 확인했다. “양자컴퓨터가 이미 비트코인 암호를 해독했다는 얘기네.”를 가능성 표현으로 정정, provider HTTP200/1.451초/검증통과. 테스트 초안은 삭제했으며 게시하지 않았다. 승인 반어 사례는 별도 실호출에서 여전히 개입을 보류했으므로 품질 미해결이다.
- Together AI와 NVIDIA NIM 키는 둘 다 macOS Keychain 저장/재조회 성공. `scripts/together-key-input.py`는 localhost 전용 ThreadingHTTPServer 입력창이며 키를 명령행·파일·로그에 남기지 않고 security stdin으로 저장한다. service `org.scrollfact.together.api-key.v1`/account `together`, `org.scrollfact.nvidia-nim.api-key.v1`/account `nvidia`. Keychain 값은 base64 인코딩된 키이며 보안 저장은 OS Keychain이 담당한다. **두 제공자의 인증/생성 호출이나 서비스 통합은 아직 하지 않았다.** 키/DB/tmp는 커밋 금지.
- 검증: 백엔드 전체 test/bootJar 및 프론트 lint/test:api/test:feed/test:extension-launch/build/check:extension 통과. 실제 호출 기록은 무시 대상 `tmp/groq-20b-check/`, `tmp/groq-nine-check/`. 최신 확장 dist 빌드는 완료했으며 설치 확장 재로드가 필요하다.

## 2026-12-07: 호출 한도 오진·첫 답변·ReplyGuard 연결 복구

- Groq 공용 게이트가 기존 TPM 180,000/동시 3으로 동작했지만 현재 계정 gpt-oss-120b의 응답 헤더는 TPM 8,000이었다. 기본 동시 1/8,000으로 조정하고 응답 헤더의 실제 한도/잔량과 입력+출력 사용량을 반영한다. 분당 용량은 연속 보충하고 503 재시도는 유지한다.
- 추가 실제 진단에서 **TPD 200,000 / Used 198,911 / Requested 4,144** 일일 한도 거절도 확인했다. 분당 제한만이 원인이 아니었다. `tokens per day (TPD)`를 분류하고 원래 오류를 보존한다. 제공자 재시도 안내와 로컬 한도 대기를 일반 시간 초과와 구분한다. 원문/키/상위 API의 자유 텍스트는 로그에 노출하지 않는다.
- 전체 맥락은 실제 Groq SSE 텍스트를 즉시 표시한다. 다른 단계는 전체 맥락 요청이 시작된 뒤 한도 게이트를 이용하며, 완성된 해설을 입력으로 기다리지 않는다. 중간 텍스트는 최종 검증 후 확정된 내용으로 교체한다.
- 원문 파싱 직후 미검토 source preview를 보낸다. 확장은 이를 원문 탐색과 ReplyGuard에 연결한다. AI 한도/오류 때문에 ReplyGuard의 원문 컨텍스트 전달까지 기다리지 않는다. 원문만 왔을 때는 AI 답변으로 간주하지 않고 책갈피 분리도 기다린다. 댓글창 포커스가 있어야 버튼 표시.
- 실제 공개 기사 215/0001275308의 저장 원문 34개+댓글 5개를 내용 그대로 HTML로 재구성해 운영 업로드→분석→SSE 경로에서 시험했다. 원문/댓글 텍스트 동일 확인, 첫 생성 텍스트/전체 맥락 도착 1.33초. **전체 분석 성공 아님**: 문맥과 의견은 일일 한도로 미완료. 설치 확장의 클릭→캡처까지 포함한 종단 10초 보장은 검증하지 않았다. 다른 무료 Groq 모델 전환 여부는 사용자에게 질문했으며 답변 전에는 모델을 바꾸지 않는다.
- 최종 검증: 백엔드1112개(1092통과/20생략/실패0), 프론트 API61개·feed6개·ReplyGuard15개, lint/build/check:extension 통과. 로컬 브라우저에서 실제 widget/linkedContext로 연결 전 숨김, 원문 연결 후 포커스 시 원형 버튼 표시, 포커스 해제 시 숨김 확인. AI 응답은 모의였으며 실제 ReplyGuard 검토 성공률 측정이 아니다.
- 실행본: `tmp/runtime-quota-final/scrollfact.jar`, 기존 neatore 계정/Groq gpt-oss-120b/암호화 키 유지. DB 백업은 해당 폴더 무시 대상. 실제 실험/한도 보고서는 무시 대상 `tmp/scrollfact-recovery/`. 키·DB·진단 임시 파일을 커밋하지 않는다.

# ScrollFact AI 인수인계

## 2026-12-07: ReplyGuard 말투 보존·승인 예시·diff 적용 (후속 우선)

사용자가 세 예시를 직접 검토했다. (1) 양자컴퓨터 반어 자체는 상용화 단정이 아니지만 기술 위험 우려→투자자의 비합리성/자산 무가치함으로 넘어가는 연결을 짚는다. (2) 수업 시간/쉬는 시간 오독 구절만 바꾸고 나머지 입장·반말은 보존한다. (3) 기사 밖 버스 이용 경험은 보존한다. 요청 없으면 반문/반대 의견에 개입하지 않고, 요청이 있으면 경험과 반대 이유를 명확히 한다. 단 “서비스 개선보다 요금을 먼저 검토한다”는 실제 우선순위 단정은 사용자가 한계로 지적했다.

승인 기준은 backend/ScrollFact/src/main/resources/prompts/reply-guard-approved.ko.txt, 실제 대화형 입력/출력 세 쌍(1,2,3의 자동 검토)은 reply-guard-approved.json이다. Controller의 실제 messages에 삽입하며 테스트로 포함을 검증했다. 3번의 사용자가 지적한 우선순위 단정 문장은 활성 예시에서 제외하고 승인 답안의 앞부분만 참고한다. 기존 미승인 모델 지침은 docs/ai/reply-guard-unapproved-prompt.txt로 보존하며 전송하지 않는다. 새 모범 답안은 원문상황·초안·요청 세 항목을 사용자에게 먼저 보여 주고 답안을 승인받는다.

기존 칩을 오해한 부분만 고치기/상대 뜻을 묻기/내 생각을 더 분명하게로 변경. +로 최대500자 사용자 요청을 추가한다(style3,userRequest). 사용자 요청 없는 자동검토와 표현 다듬기를 구분한다. 없는 외부 근거/원문 인용을 억지로 만들어야만 스타일 편집이 통과하던 검증을 제거했다. 수정 불필요 응답도 reason을 전하며 원형 체크를 누르면 열린다. AI 응답과 서버 보호 규칙 설명은 source/basis로 구분하며 오류를 체크로 위장하지 않는다.

자동/오독 교정은 정확한 draftQuote+replacement로 서버가 최종문을 조립해 구절 밖 원문을 보존한다. 명시적 표현 다듬기는 최종문을 받는다. 프론트는 양쪽 모두 원문/제안의 실제 토큰 diff를 계산해 삭제·삽입 구절을 표시하고, 적용 시 textarea/input과 텍스트가 정확히 매핑되는 contenteditable의 변경 구간만 역순 치환한다. 복잡한 서식은 덮어쓰지 않는다. 전체선택 후 교체를 제거했다. 되돌리기는 브라우저 실행취소이며 여러 변경 구간이면 여러 번 필요할 수 있다. 추가 요청 입력의 Enter가 추천 적용을 가로채지 않으며 제출 후 포커스를 유지한다.

실제 Groq 9회 요청으로 확인했다(제공자 재시도 제외). 첫 시도에서 휴대전화 예시는 승인 문장과 일치. 양자컴퓨터는 대화형 예시 추가 후 근거 없는 일반화로 짚고 반말을 보존했다. 버스 자동 검토는 예시를 전달해도 반문을 확정 주장으로 오독했고 명시적 요청은 원문 구절 검증 실패1회/잘못된 표현1회가 있었다. medium 추론(출력상한2400) 후보에서는 요청한 경험의 의미와 반말은 개선됐으나 확인되지 않은 정책 우선순위를 덧붙였다. **아직 이 의미 품질 문제는 해결되지 않았으며 전체 성공으로 보고하지 않는다.** 승인 예시만 검사한 결과로 다른 글의 성능을 일반화하지 않는다. 기록 tmp/reply-voice/live*.json은 무시된 로컬 파일.

최종적으로 확실성 과장 판단이 오직 물음표로 끝나는 구절에 근거하며 명시적 확정/이미/완료 등의 단정 표현이 없으면 그 제안을 보류하는 일반 보호 규칙을 추가했다. 반문만으로 사실 확정을 단정하지 않고 해당 구절을 유지한다고 짧게 설명한다. 이전 반어 보호도 유지. 이 보호는 서버 규칙이지 모델이 정확히 이해했다는 증거가 아니다. 최종 보호 후 추가 AI 호출은 하지 않았고 저장 오답/다른 주제의 반문과 실제 단정문으로 회귀 검사했다. 외부 사실 검증은 수행하지 않는다.

검증: 변경 초기 전체 백엔드 테스트 통과, 이후 변경은 ReplyGuard14개 중12통과/실호출2생략 및 bootJar 통과. 프론트 ReplyGuard15/API60/feed6 통과, lint/build/check:extension 통과. 실제 위젯+모의 응답 브라우저에서 원형 체크→이유→+ 요청→원문과 변경 구절→해당 구절만 적용→Cmd+Z 복원 확인. UI 검사와 실제AI 검사 구분. 설치된 Whale은 확장 관리 새로고침 후 기사 새로고침 필요. 최종 로컬8080은 PID3295, tmp/runtime-reply-voice-final/scrollfact.jar이며 neatore 계정·암호화 키·Groq 설정을 유지했다.


## 2026-12-07: ReplyGuard 원형·포커스 복구, 429 자동 복구와 소규모 댓글 단일 호출

댓글 입력창을 발견/스크롤/분석 완료했다는 이유만으로 ReplyGuard를 자동 활성화하던 discover 경로를 제거했다. 실제 입력 포커스에만 활성화하며 밖으로 나가면 대기 요청도 취소하고 배지를 숨긴다. 상태 문구가 min-width:180px를 적용하던 CSS를 제거해 기본·대기·수정 없음·오류 상태는 기존 42px 원형을 유지한다. 상태 설명은 접근성 텍스트와 툴팁에 남고, 실제 제안/소개를 펼치는 동작만 기존처럼 확장한다.

실제 이전 서버 로그에서 ReplyGuard HTTP429가 반복됐고, 댓글3개 의견 단계도429로 종료됐다. ReplyGuard는 최대38초 안에429/502/503/504를 Retry-After에 맞춰 최대3회 복구한다. 동일한 입력·근거·방식의 성공 결과는 메모리에만2분 보관(최대64개)해 재요청을 줄인다. 입력/응답 본문은 로그/DB에 저장하지 않는다. 프록시42초/위젯45초로 서버보다 먼저 끊지 않는다. 인용의 공백 차이는 실제 원문의 정확한 연속 구간으로만 복원하고, 설명 길이75→240자/인용140→400자로 불필요한 거절을 줄였다. 인용·ID 검증은 유지하고 거절 필드를 내용 없이 로그에 남긴다.

Groq 댓글12개 이하는 독립 읽기→그룹 배정의2회 요청을1회로 합쳤다. 모든 댓글을 정확히1개 그룹에 배정하고 실제 quoteRef를 복원·검증한다. 명시된 조건은 그룹명/이유에 보존한다. 이 경로의 commentInterpretations는빈 배열이다. 13개 이상은 기존2단계 경로를 유지하며 많은 댓글의 속도/성공을 보장하지 않는다. Groq 교훈 선택에서 commentReadings/perspectiveGroups를 의견 단계로 인식하게 고쳤다. 의견 분석이 준비되지 않아도 확보한 모든 댓글과 원문 이동/다시 분석을 표시하며 허위 게이지는 만들지 않는다.

실제 문제가 났던 공개 기사215/0001275308의 저장 원문·댓글3개를 재검사했다. 의견 분석은 각각3.31초/2.276초, 입력4655/4726·출력989/590토큰,3개 모두 배정됐다. 두 번째 결과는 반어와 투자 비판을 함께 묶고 댓글 전체를 인용했다. ReplyGuard는429후 자동 복구해4.78초에 응답했으나 반어를 사실 주장으로 오독했다. 지침 보강 후에도 같은 오독이 있어 성공으로 간주하지 않았고, ‘누가 보면 …줄 알겠다’ 구절 자체를 정정하려는 제안은 분류명과 무관하게 서버에서 보류하도록 제한했다. 이는 특정 표현의 보호 규칙이며 모든 반어/의미 오류를 해결한 것은 아니다. 일반 사실 주장과 다른 문장에 대한 검토는 유지한다. 외부 장애 없는100% 성공/모든 의미 판단의 정확성은 보장하지 않는다.

브라우저에서 실제 위젯+모의 응답으로 최초/결과 갱신시 숨김, textarea 포커스시 원형, 외부 클릭시 숨김, contenteditable와 오류 상태 원형을 확인했다. 실제AI검사와 모의UI검사를 구분한다. 기존 설치 Whale에는 확장 관리 새로고침→기사 새로고침이 필요하다. 테스트 기록은 무시된 tmp/reply-recovery에 있고 키/DB는 커밋 금지다.

검증·적용: 전체 백엔드1104개 중1084통과/20생략, 후속 반어 보호 관련 검사도 통과. 프론트API60개·ReplyGuard11개·feed6개 및 lint/build/check:extension 통과. 최종 로컬8080 서버PID99648, tmp/runtime-reply-final/scrollfact.jar. 기존 neatore 계정·Groq 모델·암호화 키 유지 확인. 최종 보호 규칙은 실제 오답을 바탕으로 회귀 검증했으며 적용 후 추가AI생성 호출은 하지 않았다. 이전에 받은 분석은 새 코드로 자동 재분석되지 않는다.

## 2026-12-07: AI Research 413·재시도 표시와 개입 없는 문단 화면

사용자 오류59fb…는 외부 리서치3번째 모델 호출에서 발생했다. 앞의2번은 성공했고8KB→18KB→27KB로 누적됐다. GeminiCaller 오류 문구에서 전체 단계 호출 수를 재시도 수로 쓰던 문제를 현재 호출attempt로 수정했다. 검색 이력의 중복 발췌 제거·전체18KB예산·출력2048토큰·413때 실제로 줄인12KB요청1회 복구를 추가했다. 출처/인용 검증과503재시도는 유지한다.

실호출: 같은 기사 저장 결과의section-5 구절을 격리 서버에서 재검사. 요청 최대16,863바이트,413없음,429한 번 후HTTP200. 전체23.34초에research_unread_or_inexact_citation으로 실패했다. 요청 크기 문제와 최종 인용 품질의 미해결을 구분한다. 검사 구절이 사용자의 이전 클릭 구절과 동일한지는 확인되지 않았다. 기록tmp/research-size-fix는 커밋 금지.

개입 없는 문단에는 기존 짧은 전체 요약을 ‘이 글의 흐름’으로 표시하고 실제ContextGuard카드의 원문으로 이동하는 ‘함께 읽을 대목’을 제공한다. 새AI호출/모든 문단 해설/문제없음 판정을 추가하지 않는다. 헤더·책갈피·테마를 유지한다. 로컬 브라우저에서 요약→관련 대목 이동→복귀를 확인했으며 설치Whale 검사와 다르다. 검색 연결부13개·프론트API59개·lint/build/check:extension 통과. 백엔드1099개 중1080통과/19생략. 로컬8080에PID98421, tmp/runtime-research-size/scrollfact.jar로 적용했고 neatore 계정·Groq 모델·암호화 키를 유지했다(후속 배포는 위 기록 우선).

## 2026-12-07: 본문 오수집·거짓 진행 표시 수정, 기본 분석 대기 제한 적용

원인: Naver의 `_article_body`/`_article_content` 같은 선행 밑줄 클래스가 일반 본문 식별 규칙에서 빠져 outer main의 메뉴·추천 영역까지 수집됐다. 특정 도메인 분기를 추가하지 않고 의미 클래스의 선행 밑줄을 정규화했다. 실제 공개 기사 HTML과 확장 XML 스냅샷 형태를 각각 재현해 authored body의 전체 텍스트/이미지와 동일함을 확인했다. 일반 뉴스:17문단/0이미지/794자, 스포츠:17문단/4이미지/1434자. 과거 로그의124문단/61이미지 등의 추천 영역 혼입을 제거했다. 본문 안의 제보/방송 크레딧 문구는 일부 남아 있으며 완벽한 정제라고 주장하지 않는다.

Groq 문맥 요청의 구조 맥락도 실제 본문 sourceIds로 범위를 맞춘다. 전체 요약/선택적 문맥/댓글은 독립 작업을 유지하고, 공동55초 기한을 적용한다. 늦은 단계는 취소하며 다른 완료 결과는 보존한다. 서버 original 작업 watchdog은 수신 후58초 초과 시1초 주기로 종료하고, 확장은 수집 포함60초에 대기를 중단한다. 이는 모든 분석이1분 안에 성공한다는 보장이 아니며 제한 초과는 issues에 명시한다. AI Research 시간 제한은 별도 유지한다.

`issues[]`에 stage/code/message/providerHttpStatus를 반환한다. 부분 실패는 완료 후 ‘확인 중’으로 표시하지 않는다. Context Guard가 실패해 카드가 없으면 확보한 전체 요약을 보여주고 구체적 이유/접힌 오류 정보를 제공한다. 댓글 분석 실패를 댓글 없음으로 표현하지 않는다. 진행 중에는 회색 inline 상태에 경과 초를 표시하고 다른 조작을 허용한다. 원문 변경 경고 제거는 유지한다.

실호출 검증(기존 암호화 계정 복사한 격리 서버, Groq openai/gpt-oss-120b): 일반 뉴스 전체5.37초/요약3.57초/context completed/카드0, 스포츠 전체6.65초/요약2.53초/context completed/카드2. 두 건 모두 issues없음. 일반 뉴스 입력3642·출력1037토큰, 스포츠 입력4433·출력2012토큰. 두 건은 전체 서비스 성공률이나 의미 품질 보장이 아니다. 스포츠 카드 중 한 개는 동일 내용의 인용을 연결해 추가 효용이 약하고, 요약 해요체 지침도 완전히 지켜지지 않았다. 이미지4개는 본문에서 정확히 수집했지만 텍스트 모델이므로 이미지 자체는 미분석이며 캡션만 전달했다. 댓글은 두 원문에서0개여서 이번 실호출은 다댓글 품질 검증이 아니다.

검증: 백엔드1097개 중1078통과/19생략/실패0. 프론트 API·화면·시간 제한 회귀58개 통과, lint/build/check:extension 통과. 실제 React 컴포넌트를 로컬 브라우저에서 모의 진행/실패 상태로 열어 경과시간, 대기 중 클릭, 완료 후 진행 문구 제거, 요약 보존, HTTP413 오류 펼침을 확인했다. 설치 Whale의 직접 시연과는 구분한다.

로컬8080 서버 재시작 적용 완료: PID96303, `tmp/runtime-deadline/scrollfact.jar`. 기존 neatore 계정/Groq 모델·설정 유지 확인. 암호화 DB 백업 `tmp/runtime-deadline/before.db`, 계측/결과는 `tmp/analysis-deadline/`에 보관하며 커밋 금지. 사용자 적용은 확장 관리 새로고침→기사 새로고침→새 분석. 이전 분석 결과는 새 코드로 자동 재생성되지 않는다. API 인수인계의 optional issues/readingMode/not_analyzed도 갱신했다.

## 2026-12-07: 페이지 변경 경고·자동 결과 초기화 제거

사용자 요청으로 DOM 변화 때 분석을 취소하거나 결과를 지우고 원문 재전송을 요구하는 동작을 제거했다. 하이라이트 연결 실패·미연결 항목도 완료 결과 표시를 막지 않는다. 완료 결과를 먼저 표시하고 원문 연결은 순서대로 비동기 적용한다. 실제로 문구가 맞지 않는 대상의 강조만 해제하며, 다른 원문에 억지로 연결하지 않는다. 실제 URL 이동 시 오래된 원문 표시만 해제하고 이미 받은 결과는 유지한다. 사용자가 새 분석을 시작하면 기존처럼 결과를 교체한다.

프론트 API/업로드 회귀55개 및 lint/build/check:extension 통과. 설치 Whale의 시각 검사는 별도이며 최신 dist를 적용하려면 확장 관리 새로고침 후 기사 새로고침이 필요하다. 서버 재시작·AI 실호출 없음. 직전 조사 중 변경한 본문 추출 범위와 Groq 문맥 입력 축소는 아직 서버에 배포하지 않았다. 1분 내 처리/완료 상태 표시 개선도 별도 진행 사항이며 이 경고 제거만으로 해결됐다고 보지 않는다.

## 2026-12-07 시연 직전 정정: 필요한 맥락만 묶어서 안내

전체 백엔드 검사 및 후속 선택형 회귀, 프론트API53개·확장8개·lint/build/check:extension 통과. 최신 서버PID91293 / tmp/runtime-selective/scrollfact.jar. 새 경로의 실제 AI 품질/소요 시간은 추가 계측하지 않았다.

사용자 재정정: 전체 문단 해설은 요구가 아니다. Groq 기본 original은 `readingMode:selective`로 전체 요약+선택적 Context Guard+댓글 관점만 생성한다. readingUnits는 빈 배열이며 누락 오류가 아니라 해설 미요청이다. raw sourceBlocks는 원문과 미확인 상태를 보관하고 생성 분류를 가장하지 않는다. 댓글 분석 실패 시 opinionStatus:not_analyzed, 다른 정상 결과를 유지한다. 해당 상태는 댓글 없음과 구분한다. 예전 narrative 경로는 보존한다.

본문 탭의 문단별 반복 해설·원문 반복·상시 안내를 제거했다. 같은 주장에 연결된 조건은 하나의 카드로 모아 보여주며, 연결된 원문 문단들도 함께 하이라이트한다. 선택적 카드가 없는 문단은 자동 강조하지 않는다. 시작 화면의 답글 문구를 글 읽기 문구로 바꿨다. 댓글 수집은 이미 열린 동일 댓글 페이지를 재사용하며 자동 새 탭은 만들지 않는다. 댓글 원문 위치를 명시적으로 누른 경우만 새 탭을 허용한다. 열리지 않은 별도 댓글 페이지의 전체 댓글은 자동 수집하지 않으며 현재 화면 수집 범위를 표시한다.

검증된 preview는 후속 오류에도 유지한다. 임시 해설 텍스트는 원문 연결 근거로 쓰지 않는다. 이 정정은 바로 아래의 모든 문단 해설 병행 설명보다 우선한다.

## 2026-12-07 17:50 마감: Groq 전환·짧은 전체 요약·독립 분석

사용자 요청으로 현재 로컬 계정 `neatore`를 Groq `openai/gpt-oss-120b`로 전환했다. 기본 분석의 전체 요약·문단 해설·구절 분류·문맥 연결·댓글 관점, 선택형 AI Research 생성 호출은 저장된 동일 제공자 스냅샷을 사용한다. ReplyGuard는 기존 Groq 경로를 유지하며 실행 환경에 저장 키를 전달했다. Gemini로 자동 폴백하지 않는다. 설정에서 Groq 모델 목록 조회/생성 검사/암호화 저장을 지원한다.

전체 요약은 별도 `overview` 필드로 2–3문장·350자 이내 생성한다. 문단 해설을 모두 이어 붙여 전체 맥락으로 보여주지 않는다. 맨 위에서는 짧은 전체 요약, 아래에서는 현재 원문 문단에 연결된 해설/선택형 Context Guard가 표시된다. 독립 단계는 같은 원문을 받아 병행 실행하고 summary/context preview가 먼저 도착해도 본문 스트리밍을 차단하지 않는다. 기존 헤더·책갈피·테마는 유지한다.

Groq 네이티브 chat completions/SSE·Bearer·tool call ID를 기존 내부 계약으로 변환한다. 구조화 출력과 스트리밍 동시 지원 제약 때문에 JSON object + 명시 스키마 지침을 사용하고 서버 검증을 유지한다. Groq 429의 Retry-After를 실제 값으로 적용한다. Gemini 전용 최소60초 대기를 Groq에 적용하지 않는다. HTTP413은 입력/출력 토큰 허용량 문제로 표시한다. 입력/출력 토큰은 실제 provider usage로 기록하며 reasoning을 중복 합산하지 않는다.

속도 변경: Groq에서는 연구용 여러 차례의 조건 수집·연결·재검토 대신 원문 전체를 직접 읽는 독립 단일 문맥 검토를 해설과 함께 실행한다. 원문ID·정확 인용·source coverage·관계 차원 검증은 유지한다. 검토 누락/실패는 partial이며 모든 의미 관계를 찾았다는 보장이 아니다. 103개 전체 오답 자료를 매 요청에 넣으면 실호출413이 발생하여 원본 자료는 보존하되 단계별 판단 원칙+해당 단계의 완전한 오답 사례3개를 전송한다. 전송 직전 실제 지침 포함 여부를 검사/기록한다. 품질과 호출 크기의 절충이며 이전 연구와 동일한 다중 검토가 아니다.

이미지 제한: 현재 선택한 Groq 모델은 텍스트 모델이다. 이미지 바이트를 지원하지 않으므로 이미지 캡션만 분석하고 이미지 자체는 미분석으로 표시한다. 이미지가 성공한 것처럼 만들거나 Gemini로 몰래 보내지 않는다. 긴 글·많은 댓글은 무료 플랜의 분당 토큰 제한으로 여전히 대기/실패할 수 있다. 전체 기사 처리 성공률이나 모든 글에서의 무누락을 검증한 상태가 아니다.

검증: 백엔드1092개 중1073통과·19생략·실패0, 프론트 lint/API/build/check:extension 통과. 별도 build 경로는 `/private/tmp/scrollfact-research-build`. Groq 실제 원문3문단 단일 실호출에서 요약1.32초·검증된 문단 해설1.75초·문맥 검토 포함3.96초, 문맥 coverage completed/카드2개/인용 거절0. 소형 입력 한 건이며 평균 성능/정확도 자료로 일반화하지 않는다. 실제 React 로컬 화면에서 요약/현재 문단 분리 및 로딩 중 문단 이동 확인. 설치 Whale의 최종 시각 검사는 별도다. Groq AI Research 도구 변환은 회귀로 확인했지만 Groq+외부검색 전체 실호출은 이번 변경에서 확인하지 않았다.

추가 실호출: 기존 암호화 프로필을 복사한 격리 서버에서 키 재입력 없이 Groq 복원을 확인했다. 원문3문단+댓글3개에서 요약1.62초, 전체37.8초. 세 댓글 모두 원문ID/정확 인용을 유지하고 찬성·조건부 찬성·비용 우려를 구분했다. 단, Groq429가 반복되어 Context Guard는 partial/검토0개였다. 성공한 본문·관점과 미완료 문맥 검토를 구분한다. 무료 TPM 제한 때문에 Groq 전환만으로 긴 대기/모든 단계 성공이 해결되지는 않는다. 현재 논리상 독립 단계는 병행하지만 공유 호출 동시성/제한 대기가 본문 도착도 늦출 수 있다. 소형 무댓글4초 결과만으로 속도 개선을 일반화하지 않는다.

운영8080 서버PID89681, `tmp/runtime-groq/scrollfact.jar`. 이전 실행 중 Gemini 분석은 사용자의 명시적 승인을 받아 취소했다. 기존 완료 기록·계정은 유지, 이전 설정/키는 무시된 `tmp/runtime-groq/before.db`에 암호화 DB로 백업. 현재 활성 키는 Groq로 변경했으며 백업/키/DB는 커밋하지 않는다. 사용자는 확장 관리 새로고침→기사 새로고침→새 분석 실행. 이전 생성 결과는 새 모델 결과로 자동 변환하지 않는다.

## 2026-12-07: 연속 읽기·댓글 수집·선택형 AI Research 및 브랜드 반영

최신 슬로건은 **같은 글, 다른 생각. 스크롤로 서로의 이유를 읽다.** 확장 manifest 설명에 반영했다. 툴바/확장 관리 아이콘16·48·128은 사용자 원본 로고의 S 심벌을 원래 비율/색상으로 잘라 사용한다. 기존 세로·겹침 책갈피와 헤더는 유지한다.

로딩 중 결과 화면을 교체하던 busy 분기를 제거했다. 같은 ReadingFlow 안에서 회색 shimmer 진행 문구·실제 draft·검증된 preview를 보여주고 원문 이동을 허용한다. 원문 페이지 맨 위는 전체 맥락, 아래는 현재 대목의 Context Guard와 접힌 원문을 표시한다. 스피너/GIF/단계별 가림 화면 없음. 검증된 중간 결과도 원문 탐색/밑줄에 연결하며 후속 업데이트가 탐색을 초기화하지 않는다. 5색 표시 정의를 분리했고 외부 검증 전의 해당 구절은 회색이다. `opinion`을 위험 판정으로 바꾸지 않는다. 범주 정의와 실제 외부 근거 판정은 구분한다.

댓글3개 문제: 실제 네이버 원문에는 베스트3개만 있고 전체 댓글은 별도 페이지였다. 같은 출처의 실제 댓글 페이지 링크가 있으면 임시 비활성 탭에서 공개 댓글과 더보기/답글을 수집(최대20초·200개)하고 업로드 복사본에 독립 댓글로 담는다. 원본 페이지는 수정하지 않는다. 댓글 원문 이동은 해당 댓글 페이지를 열어 정확 문구를 재대조한다. 삭제·미수집 범위와 실제 분석 수는 구분한다. 모의 브라우저3→9 수집, 실제 서버 파서42개 분리/경로 일치 회귀는 통과했으나 설치 Whale에서 해당 기사의 현재 전체 댓글 수집 완료를 검증한 것은 아니다. 지원하지 않는 위젯/읽기 제한은 여전히 부분 수집일 수 있다.

사용자 검색 인수인계 ZIP을 `backend/search/gemini-web-handoff`에 원본 그대로 보관하고 전 파일SHA256을 확인했다. 새 `research.mjs`/`worker.mjs`가 검색+사전 원문읽기, compact output, 진전 가드 및 최종 원문 가드의 check를 실제 적용한다. 생성 호출은 Java 기존 GeminiCaller(계정·키·503재시도/한도 유지)로만 보내며 Node에 키를 보내지 않는다. 원래 Gemini model parts/thought signatures를 유지하고 MCP 스키마를 native Schema로 변환한다.

**원문 분석 → 회색 ‘확인되지 않음’ → 사용자가 AI Research 선택 → 외부 검색/인용 검증**. `POST /v1/analyses/{id}/research`는 정확히 연결된 needs_verification 구절만 허용하고 SSE progress/result/failure를 반환한다. 검색 요약·읽지 않은 URL·원문에 없는 인용으로 사실 판정을 표시하지 않는다. 외부 관점은 별도 출처와 이유로 보여주며 페이지 댓글 게이지에 합치지 않는다. 2차 보도/의견/당사자 주장만으로 외부 사실을 확정하지 않고 uncertain으로 낮춘다. 출처 유형 및 주장-근거 의미의 타당성에는 모델 판단 한계가 남는다. 180초·동시2·기존생성예산, 취소/프로세스 정리, 실패번호와 단계별 토큰 로그 추가. 현재 결과는 패널 세션에만 보관. [실행 환경/API/한계](../../backend/search/README.md). Node22+Chrome/Edge가 있는 로컬 서버 대상이며 기존 Docker 이미지는 아직 검색 실행환경을 포함하지 않는다.

검증: 전달 모듈65개, 새 연결부9개, 프론트API52개·댓글/확장7개·feed6개, lint/build/check:extension 통과. 백엔드 전체1085개 중1066통과/19생략/실패0, 후속 변경 관련 호출기/리서치 및 댓글42개 회귀도 통과. 기존 build 폴더에 이름이 `… 2.class`인 중복 산출물이 있어 전체 검사는 별도 `/private/tmp/scrollfact-research-build`에서 수행했다. 운영 source 삭제/수정으로 우회하지 않았다.

실제 검색: 첫DNS시간초과 후 1회 재시도, 검색6개/원문발췌2개(블로그22자 껍데기 포함, 질적 근거로 보지 않음). 실제 Gemini+검색통합: 최초스키마400 1회 → 수정후 생성3회HTTP200, 약9.63초, 입력13549/출력286토큰. 선택구절의 다른기사 인용은 반환됐지만 최초 모델의 supported를 사실 확정으로 채택하지 않았다. 이후 1차근거 없는 판정은 uncertain으로 낮추는 회귀 추가(추가유료/생성호출 없음). 단일사례는 정확도/성공률/평균시간을 증명하지 않는다. 원문분석 전체를 다시 생성하지 않고 저장응답과 격리DB로 확인했다.

현재8080 서버PID84523, `tmp/runtime-research/scrollfact.jar`. 기존프로필/암호화키/모델 유지 검증. 검증로그·DB복사본·배포백업은 무시된 tmp에 있으며 커밋 금지. UI 확인은 실제 React 컴포넌트와 모의 진행/수집 신호를 사용하는 로컬 브라우저 검사다. 설치본 최신 반영은 **확장 관리 새로고침 → 기사 새로고침**. 추가배포/커밋/푸시는 하지 않았다.

## 2026-12-07: 세로·겹침 책갈피 디자인 복구

사용자 최종 정정: 기존 세로·겹침 책갈피 규격을 그대로 유지한다. 가로형 전체 로고 버튼과 무지개 배경 채움은 철회했다. 분석 전 위 책갈피에는 제공된 로고의 S 심벌만 SVG viewport로 표시하고, 중립색 배경에 1.5px 무지개 테두리만 둔다. 원본 로고 파일은 변경하지 않는다. 닫힘 폭42px·높이89px·모서리8px, 열림 폭34px 및 기존 분석 탭16px/설정10px 겹침을 유지한다. 설정은 항상 남고 실제 응답 시작 시에만 위 책갈피가 문맥 분석·의견 분석으로 분리된다.

lint/build/check:extension 통과. 실제 content controller의 로컬 브라우저 검사에서 S 심벌·얇은 테두리·기존 세로 크기와 겹침, 응답 신호 후 두 분석 탭 분리, 설정 접근, 초기화 후 접힘 상태를 확인했다. AI 응답은 검사 신호로 재현했으며 실호출은 하지 않았다. 설치 Whale의 최종 렌더링 검증과 구분한다. 임시 검사 서버와 파일은 제거했다. 최신 dist 사용에는 확장 관리 새로고침 후 기사 새로고침이 필요하다.

## 2026-12-07: 설정 책갈피 상시 유지 — 직전 해석 정정

사용자는 설정 책갈피 제거를 요청하지 않았다. **분석 전: 무지개 로고 + 설정(2개), 실제 AI 응답 시작 후: 문맥 분석 + 의견 분석 + 설정(3개)**이 정확한 요구다. 직전 항목의 ‘세 번째 설정 책갈피는 없다’는 구현 오류로 철회한다. 설정 탭을 원본 마크업으로 복구하고, 숨김/inert/분리 애니메이션은 위 두 분석 탭에만 적용한다. 설정은 초기 상태·대기·응답 후·패널 접힘·오류 복귀에 모두 유지한다. 설정 화면에서 무지개 버튼을 누르면 메인으로 이동한다.

lint/build/check:extension 통과. 실제 content controller를 사용하는 로컬 브라우저 검사에서 초기 로고+설정 표시, 분석 전 설정 열기, 로고로 메인 복귀, 모의 첫 응답 후 세 책갈피, 응답 후 설정 열기, 초기화해도 설정 유지까지 확인했다. AI 실호출 없음. 임시 검사 서버·파일은 제거했다. 설치 Whale에서 갱신 전 기사의 버튼 부재는 관찰했으나 실제 원인 확정/설치본 최종 시각 검증은 하지 않았다.

## 2026-12-07: 단일 로고 시작 버튼 → 응답 시 두 책갈피

기본 세 책갈피를 제거하고 은은한 무지개 그라데이션에 제공된 원본 로고를 넣은 시작 버튼 하나를 표시한다. 클릭하면 기존 iframe 패널의 중앙 시작 화면이 열린다. 서버 요청/대기만으로 펼치지 않고 실제 draft/contextDraft 텍스트 또는 검증된 preview가 도착하면 320ms 전환으로 ‘문맥 분석’/‘의견 분석’ 두 책갈피가 펼쳐진다. 완료 결과만 도착하는 경우도 처리한다. 응답 이후 재시도/탭 변경/패널 접힘에서는 상태를 유지하고 취소·오류·새 원문·새 분석에서는 로고로 복귀한다. 숨긴 컨트롤은 inert로 키보드 접근도 막고 모션 감소 설정을 따른다. 설정은 문맥/의견 화면 상단 버튼 및 설정 홈의 뒤로 가기로 접근한다. 우측 X와 기존 세 번째 설정 책갈피는 없다. 사용자 최신 표현에 맞춰 ‘관점 분석’을 ‘의견 분석’으로 변경했다.

API/업로드 회귀48개(새 상태 전환3개 포함), 확장 실행4개·탭 전환4개·본문 동기화3개, lint/build/check:extension 통과. 임시 로컬 검사 페이지에서 실제 content controller에 응답 상태를 재현해 단일 로고, 대기 유지, 두 책갈피 분리, 탭 전환, 접힘 유지, 초기화 복귀를 브라우저로 확인했다. 실제 reader 시작 화면/설정 접근·복귀도 확인했다. 추가 AI 실호출이나 설치 Whale 갱신은 수행하지 않았다. 임시 검사 서버/파일은 종료·제거했다. 최신 dist 반영은 확장 관리 새로고침 → 기사 새로고침이 필요하다.

## 2026-12-07: 탭 제목 위치 통일·명칭 변경

실제 reader의 문맥/관점/설정 홈을 공통 `ReaderHeader`로 통일했다. 문맥 탭에만 적용되던 brand의 -16px 이동과 각 탭의 다른 padding/grid 배치를 제거하고 높이48px·같은 로고 크기·제목 기준선을 사용한다. 화면 제목·책갈피 접근성 이름/툴팁·안내 문구를 ‘문맥 분석’/‘관점 분석’으로 변경했다. 설정 하위 화면은 기존 뒤로 가기 구조를 유지한다.

lint/build/check:extension 통과. 로컬 reader를 실제 in-app 브라우저에서 열어 세 탭을 전환하고 제목 좌표가 모두 x144/y14.5/높이18px로 일치함을 확인했다. 설정의 기존 다크 테마도 스크린샷으로 확인했다. 설치 Whale 확장 갱신은 이번 검사에 포함하지 않았으므로 최신 dist 사용 시 확장 관리 새로고침 후 기사도 새로고침해야 한다.

## 2026-12-07: 프론트 개발자의 기존 다크모드 연결 복구

사용자 지적대로 기존 `preview.css`의 `html.dark-mode`가 원본 다크 테마다. 해당 블록을 변경 없이 `frontend/src/theme/dark.css`로 추출하고 preview와 실제 reader가 함께 사용한다. reader의 별도 `.night` 일괄 덮어쓰기와 책갈피 brightness 필터는 제거했다. 책갈피 shadow에도 같은 테마를 적용한다. React 전용 설정/Context Guard 클래스만 원본 팔레트에 맞춰 `reader/theme.css`에서 연결한다. 시스템 테마 동기화·다크 로고·우측 X 제거는 유지한다. 이후 색상을 바꿀 때 원본을 무시하고 별도 다크 테마를 만들지 않는다.

원본 CSS 블록과 추출 파일의 내용 동일성 확인, lint/build/check:extension 통과. Whale 확장 새로고침과 기사 재로드 후 접근성 트리에서 설정 패널은 확인했으나, 이후 기사와 로컬 reader의 화면 캡처가 빈 브라우저 영역으로 나와 이번 최종 색상 렌더링 검증은 완료하지 못했다. 빌드 통과와 실제 시각 검증을 구분한다. 서버·AI·계정·키 변경 없음.

## 2026-12-07: 시스템 테마 동기화·우측 X 제거

기존 iframe 패널 복구와 함께 시스템 테마 동기화를 기본으로 활성화했다. 기존 저장 설정에 syncTheme가 없으면 활성 상태로 시작하며 prefers-color-scheme 변경을 즉시 반영한다. 설정에서 동기화를 끄면 수동 다크 모드를 선택할 수 있다. 다른 기사 탭에도 테마 설정을 storage 이벤트로 반영한다. 실제 적용 색을 책갈피로 전달하고 제공된 다크 로고를 사용한다. 관점·설정·소개 화면의 오른쪽 X를 제거했고 소개만 왼쪽 뒤로 가기를 둔다. 책갈피 토글·Escape·설정 하위 페이지 뒤로 가기는 유지한다.

lint/build/check:extension 및 실행4개·본문 동기화3개·탭 전환4개 통과. Whale 설치 확장을 갱신하고 새 뉴스핌 기사에서 기존 iframe 패널 복구, 시스템 테마 동기화 on, 다크 설정 화면과 로고, 우측 X 없는 설정·관점 및 분석 복귀를 직접 확인했다. OS 테마 변경 자체와 여러 탭 사이 storage 이벤트는 이번 UI 검사에서 조작하지 않았다. 기존 계정·키는 유지한다.

## 2026-12-07: 브라우저 기본 사이드패널 실험 철회

사용자 요청으로 책갈피는 페이지에 남기고 내용만 native sidePanel로 여는 방식을 시험했으나, Whale의 스크롤바·테마·열림 동작 및 추가 사이드바가 원하는 UX와 맞지 않아 즉시 철회했다. 이번 nativePanel/nativeBookmarks/port 연결/sidePanel 권한 변경만 제거했다. 기존 페이지 내부 iframe 패널, 책갈피, 100ms 탭 페이드 및 본문 너비 동기화는 유지한다. 사용자에게 이 방식을 다시 임의 적용하지 않는다.

## 2026-12-07: 기사 본문 공간과 패널 슬라이드 동기화

열림/접힘 직후 본문에 최종 패널 너비를 먼저 적용해 기사가 순간 이동하던 처리를 수정했다. `panelLayout.ts`가 실제 패널 transform 위치를 읽고 requestAnimationFrame마다 보이는 너비만큼 본문 공간을 반영한다. 300ms 패널 전환을 그대로 따르며 중간 반전은 기존 루프를 취소하고 현재 위치부터 이어간다. 모션 감소 시 즉시 반영하고 패널 제거 시 루프도 취소한다. 원문 하이라이트 위치도 함께 다시 계산한다. 탭 내부 페이드·AI·서버 변경 없음.

열기/닫기 중간 너비, 도중 반전, 모션 감소·취소 회귀 3개 및 lint/build/check:extension 통과. Whale 설치 확장을 갱신하고 새 뉴스핌 기사 탭에서 기본 책갈피, 패널 열기/접기, 본문 공간 복원까지 확인했다. 실제 브라우저의 프레임별 성능은 계측하지 않았으며 모든 사이트의 레이아웃 성능을 보장하는 것은 아니다.

## 2026-12-07: 탭 전환의 미세한 깊이 변화

사용자가 화면이 살짝 들어갔다 나오는 느낌도 요청했다. 공통100ms ease-in-out 페이드를 유지하면서 이전 화면은100%→99%로 줄며 사라지고 다음 화면은99%→100%로 복원되도록 변경했다. 중앙 기준이며 오버슈트나 방향 이동은 없다. `--reader-tab-scale:.99`로 강도를 관리하고 기존 모션 감소 처리를 유지한다. CSS 조정이며 API·분석·탭 선택 로직은 변경하지 않는다.

## 2026-12-07: 사용자 설명에 따른 페이드 속도 조정

사용자가 원하는 전환은 페이드가 맞으며 훨씬 빠른 ease-in-out이라고 정정했다. 세 탭 공통 전환을 기존180ms cubic-bezier(.4,0,.2,1)에서 **100ms ease-in-out**으로 조정했다. `design.css`의 --reader-tab-duration/--reader-tab-easing 변수로 동일하게 관리한다. 외부 패널 슬라이드·탭 배치·분석 로직은 유지한다. Apple 고유 애니메이션의 정확한 복제라고 주장하지 않는다.

## 2026-12-07: 세 탭 전환 효과 통일

분석↔모든 관점↔설정은 `tabTransition.ts`의 단일 View Transition 경로와 180ms opacity 교차 페이드를 사용한다. 개별 sheet translateX 등장 효과를 제거했고 분석 복귀/닫기/Escape도 같은 경로다. React DOM 변경과 dialog 개폐를 캡처 전에 반영한다. 책갈피 패널의 최초 펼침은 기존 외부 슬라이드만 적용하여 효과를 중첩하지 않는다. 빠른 선택 시 revision으로 오래된 콜백을 무시하고 모션 감소/미지원 브라우저는 즉시 전환한다. 분석 컴포넌트 재마운트나 API 재호출은 추가하지 않았다.

Apple HIG Motion의 절제·일관성 원칙을 참고한 웹 구현이며 Apple 고유 효과/정확한 시스템 타이밍 복제라는 뜻은 아니다: https://developer.apple.com/design/human-interface-guidelines/motion . API 동작은 MDN startViewTransition 참고.

새 회귀4개(6방향/빠른 선택/모션 감소·미지원·최초 펼침/동일 탭·취소), 기존 실행4개, lint/build/check:extension 통과. Whale 설치 확장 재로드 후 뉴스핌에서 분석→관점→설정→분석 화면과 선택 탭 일치를 직접 확인했다. 프레임별 렌더링 시간은 측정하지 않았다. 서버·AI 호출 변경 없음.

## 2026-12-07: 책갈피 기본 표시·패널 슬라이드

사용자 요청에 따라 실제 기본 확장의 content controller에 `startCollapsed`를 전달한다. HTTP/HTTPS 페이지 로드 시 분석서/모든 관점/설정 책갈피만 먼저 표시하며 분석을 자동 실행하지 않는다. 패널은 300ms transform 전환으로 열고 접으며 iframe 너비와 상태를 유지한다. 확장 아이콘도 이제 패널을 제거하지 않고 펼침/접힘을 토글한다. 접힌 iframe은 inert 처리하고 모션 감소 설정을 존중한다. 이전 시뮬레이터는 startCollapsed를 명시하지 않으면 기존 수동 시작을 유지한다.

lint/build/check:extension 및 기존 실행 회귀4개 통과. 설치된 Whale 확장을 갱신하고 새 뉴스핌 기사 탭에서 아이콘 클릭 전 책갈피 표시를 스크린샷으로 확인했다. 책갈피 선택 후 패널/분석 버튼 표시, 다시 선택 후 본문 패널이 접히고 책갈피가 유지됨을 실제 UI에서 확인했다. 애니메이션 프레임별 성능 측정은 하지 않았다. 서버/AI/계정 변경 없음.

## 2026-12-07: 확장 아이콘 무반응 복구

실제 Whale의 설치 확장(`frontend/dist`)이 재빌드 전 content script 파일명을 유지하여 `assets/src-content-index.ts-BmCBNmFC.js`에서 ERR_FILE_NOT_FOUND / Failed to fetch dynamically imported module이 발생했다. 기사 새로고침만으로는 복구되지 않았다. 최신 빌드 후 확장 관리에서 ScrollFact 새로고침 → 기사 새로고침 → 아이콘 클릭으로 실제 분석 패널과 ‘이 페이지 분석하기’ 버튼 표시를 확인했다. 서버 오류가 아니며 기존 계정·키·서버는 변경하지 않았다.

background의 실행 실패 무시를 제거하고 top frame에 요청하여 패널 생성 응답을 기다리게 했다. 콘텐츠 컨트롤러는 비동기 생성 성공/실패를 응답한다. 실패 시 실제 오류 로그와 아이콘 `!`/복구 안내 툴팁을 표시하고 성공 시 해제한다. 페이지 자동 새로고침은 작성 중 내용 손실을 피하기 위해 하지 않는다. 추가 권한 없음. `test:extension-launch` 4개, lint/build/check:extension(90파일) 통과. AI 호출·분석 품질 재검사는 수행하지 않았다.

**설치 중인 dist를 재빌드하면 확장 관리의 새로고침과 열려 있는 기사 새로고침까지 수행해야 한다.** 이번 수정은 이 갱신 절차를 자동화한 것이 아니라 실제 실행 복구 및 오류 진단 보완이다. 후속 배포 때 빌드 성공만으로 설치 확장 갱신을 완료했다고 보고하지 않는다.

## B870: 사용자 마감에 따른 최종 반영·반복 연구 종료

[최종 상태와 한계](../development/context-guard-service-status.md), [실제 평가](../research/context-guard-b870-2026-12-07/result-audit.json). 사용자가 **코드 결함은 보완하되 AI가 지침을 따르지 않는 문제는 한계로 남기고 누적17시간30분 전에 마무리**하도록 요청했다. 이에 추가 자동 연구를 종료한다. 모든 글의 누락·오연결 해결이나 상용 품질 달성을 선언한 것이 아니다. 사용자가 새로 요청하기 전 동일 실험을 자동 재개하지 않는다.

조건 수집에서 단순 수량/목적/일반 권고와 실제 조건을 구분하는 지침을103개 오답 예시 뒤에 추가했다. 첫 후보는109→65개로 줄였지만 중요6구간을 놓쳐 폐기했다. 최종 후보는80개이며 동결 중요 source37곳의 후보를 모두 수집했다. 중간 안내의38곳은 집계 오류로37곳으로 정정. 단순 숫자를 제한으로 본 오분류1곳·비배타적 권한을 필요조건처럼 설명하는 오류는 남았다. 수집 설명은 최종 연결 검토에 원문 사실로 전달하지 않는다. 미래 계획의 불확실성과 모델의 검토 불확실성을 구분하도록 명시했다.

처음 보는 Wikipedia Assume good faith 글:83본문+제목,18조건 수집,84구간 검토 기록,공개카드0/조건14미해결/partial. AI가 문단 자체의 완결성을 이유로 다른 주장의 실제 예외 관계를 부정했고, 정의의 범위 누락과 비교 인용의 생략부호 오류가 남았다. 의미 품질 실패를 완료로 변경하지 않았다. 정적 대조의7개 불일치는 모두 선택 노드 안 display:none 중복 shortcut 텍스트였고 실제 다른 문단 연결은 아니었다. 합성선택자5개/동적DOM/이미지 픽셀/브라우저 UI 미검증. Mozilla는 로딩 오류 HTML만 받아 AI에 보내지 않았다.

이번 총15HTTP(첫 후보4+최종 후보4+새 글7),보고 입력593,541/출력·추론50,573토큰. 새 글 연구115.696초는 기본 서비스 시간과 다름. 운영 기본4회/90초로 긴 글이 중단되는 것은 AI 의미 오류와 구분할 **프로그램 운영 한계**이며 그대로 유지했다. 외부 사실검증은 미구현이다.

응답 형식 오류까지 원문 연결 불일치로 단정하던 진단 문구를 일반 검증 실패로 바로잡고 세부 location/reason은 보존했다. 전체 첫 검사에서 Set.of 순서를 고정 가정한 테스트2개가 실패하여 sourceId로 검사하게 수정했다. 최종 전체1,083중1,064통과19skip·실패0·bootJar 성공. 새 모델 호출 없음.

운영8080 **B870 PID40891**, tmp/runtime-b870/scrollfact.jar, SHA0be5c11ed4effa8e77142e52a8bd7ca7aa957b0109d7abb0313be9f2c4282f39. B869에서 ContextGuardConditionInventory/ContextInventoryIsolation 두 클래스만 교체.103예시·계정·키·설정 보존 확인. rollback tmp/runtime-b869/scrollfact.jar. 프론트 변경·커밋·푸시 없음. 새 UI 미검증. 연구 프로세스 종료 확인, 서버와 기존 프론트 개발 서버만 유지한다.

## B869: 검토 대기와 거절 구분·후속 안내 갱신 버그 수정

[검증 기록](../research/context-guard-b869-2026-12-07/result-audit.json). 다른 구간의 검토를 기다리는 카드를 rejected에 포함하고, 이후 rejected가 감소하면 프리뷰 갱신을 막던 오류를 수정했다. 이제 대기는 미검토 범위로 남고 상대 구간 검토 완료 시 유효 카드가 전달된다. 원문 인용 검사·상대 구간 검사·이전 카드/검토 범위 롤백 방지는 유지한다. 교차 batch 대기→표시 및 실제 거절 감소 회귀 검사 추가. 전체 backend1,082중1,063통과19skip·실패0·bootJar 성공. 브라우저 확인은 하지 않았다.

B868의 알려진 Discourse 원문 전체와103오답 예시를 유지하고5개 출력 구간만 선택해 비교했다. 주석 경로 전/후 각1회 모두71→74 관계를 제안했으므로 경로 추가의 의미 품질 개선은 입증되지 않았다. 조건 비율의 설명 누락과103의 범위 누락이 남았다. 상대 구간이 출력 검토 대상 밖이므로 raw 제안은 공개 카드 성공으로 세지 않는다. 별도 crossSourceReview 후보는 자기 참조/원문에 없는 생략부호 등4개 비교가 보류되고 유효 관계도 줄어 승격하지 않았다. Hydrogen 비교는60초 타임아웃 후429로 답변을 받지 못했다. 총5HTTP 시도, 보고152,151토큰; 타임아웃/429 사용량 미보고. 새 자료 성공/품질 완료 아님.

운영8080 **B869 PID39563**, tmp/runtime-b869/scrollfact.jar, SHAc3dfa302f55df7e8e4cfd84293beca7263373c54f301149d885b7c79a1b7c34d. ContextGuard/AnalysisService 클래스만 B868에서 교체. 계정·키·설정·103예시 보존, 상태 응답 재확인. rollback tmp/runtime-b868/scrollfact.jar. UI 변경/추가 AI 호출/커밋·푸시 없음. 목표active, 의미 누락과 긴 문서의 과잉 후보/검토 지연은 미해결이다.

## B868: 강제 보충 문구 제거·별표 주석 연결 복구, 새 글 의미 검토는 미완료

[실제 평가·남은 오류](../research/context-guard-b868-2026-12-07/result-audit.json). source-review는 `boundary`를 빈 문자열로 요청하고 필요한 조건/예외를 explanation에 쓰게 했다. API 필드는 유지하며 구버전 비어 있지 않은 문구는 보존한다. 서버·프론트는 정확한 빈 문자열을 허용하고 null/누락/공백만/잘못된 타입/350자 초과는 거절한다. 프론트는 빈 보충 영역만 숨기며 제목·외부 배치는 유지한다. graph-anchor의 기존 필수 문구 계약은 별도로 유지했다. 전체 첫 검사에서 graph의 빈 문구 음성 대조가 깨진 것을 고친 뒤 재검사했다.

처음 보는 Discourse Trust Levels 글을 기준 동결 후 전체 추출/검토했다. 본문123+제목, 정적 선택자 텍스트 불일치0/main p 누락0. newsletter 혼입·그림 픽셀/동적 내용 미검증. 수집109후보/미검토0이지만 일반 홍보/안내문까지 수집된 과잉 후보가 있다. 현재 후보8개 분할은14검토 요청을 요구하여 비용·지연을 키운다. 이것을 완료나 좋은 후보 수로 해석하지 않는다.

실제 수집5HTTP(2004·5031),77.289초/164,857보고토큰. 검토5HTTP(2003·5032),130.450초/183,412보고토큰. 합계10HTTP·348,269보고토큰, 실패 사용량 미보고. 4번째 검토가 기존503재시도 뒤 중단됐고 이전1카드/검토57·미검토67을 보존했다. 사용자 전체 분석 시간 측정이 아니다. 카드의 TL0 쪽지 제한→관리자 변경 가능 연결은 타당하고 근거 없는 별도 무영향 보장은 없었지만, 한 카드로 품질 개선을 주장하지 않는다. section71 좋아요 수 조건을 self_contained로 잘못 처리하여74의 사람/날짜/PM제외 주석 누락, 뒤의103→81 신고 범위는 호출되지 않았다. 일부 needs_link도 단순 부연을 관계로 오판했다. 품질 통과 아님.

실패에서 파서의 실제 누락을 확인했다. 기존 listNotes는 `문장.*`/`* 주석`의 마침표·공백을 인식하지 못했다. 문장 끝 문장부호·숫자 뒤 표식 및 공백 있는 주석 선언을 지원하고 코드 표식은 제외했다. 동일 HTML 재생에서 본문123개 내용/ID/순서 그대로, references=[]→71→74 한 경로만 추가. 중복 주석·다른 heading/list·숨김·강조·code glob은 추정 연결하지 않는다. 이는 저자의 읽기 경로이지 의미/사실 판정이 아니다. 수정 후 AI 재호출은 아직 없으며 원래 실패 성적을 소급 변경하지 않는다.

전체backend1,078중1,060통과18skip·실패0·bootJar, frontend API45·lint/build/check:extension 통과. 전체 첫 실패 원인 수정 후 재검사 완료. 브라우저 시각 검사 없음. 실행8080 **B868 PID39052**, `tmp/runtime-b868/scrollfact.jar`, SHAe83bd7bbd2123a44aa1a948139312af3da16ed97a9dc6518cd85409bb321fcf9. 계정·키·설정 보존 확인. 변경은 ContextGuard/Reviewer/AnchorReview/SourceReferenceContext와 오답예시2리소스뿐이며 이제 운영/연구 모두103예시다. rollback tmp/runtime-b867/scrollfact.jar. 기본source_review,graph/conversation off,기본4호출/90초 유지. frontend dist 갱신, 설치 확장 새로고침 필요. 재시작 외부AI0,커밋·푸시 없음.

목표active. 다음은 새 글을 성공으로 세지 말고 과잉 조건 수집·중복 검토량 및 주석 읽기 활용을 검증한다. 동일 수집 전량을 다시 호출하지 않는다. 바뀐 context는 기존 checkpoint fingerprint와 다르므로 원문 같다는 이유로 검증을 우회해서 재사용하지 않는다.


## B867: 전체 문맥을 유지한 분할 검토·누적 안내 전달

[실호출·품질 감사](../research/context-guard-b867-2026-12-07/result-audit.json). B866의 71source·34조건 한 응답 MAX_TOKENS 실패를 근거로 ContextReviewBatches를 추가했다. 문단24/조건8의 출력 작업만 분할하고 매번 전체 원문·구조·모든 조건·오답예시를 유지한다. 출력 범위 ID enum과 서버 검사를 함께 적용하며, 누락 행은 미검토로 남는다. 후보만 있는 후반 batch는 inspections=[]다. 보완도24source 단위이며 앞의 검증 결과는 뒤의 잘림·계약·예산 실패로 지우지 않는다. 누적25개 이상의 카드를 기존24개 상한 때문에 전부 버리는 문제도 내부 조립 검증·프리뷰·API 클라이언트에서 수정했다. 단일 제공자 응답 제한과 인용/범위 검증은 유지한다.

같은 MDN 개발 회귀에 수집 checkpoint 재사용, 실제6HTTP 모두200/STOP, 총123.209초, 입력273,377+출력/추론52,233=325,610보고토큰. 최초5검토 출력 모두 정상 종료,2→3→5→8→8카드 보존. 마지막 보완은 대상 밖 기존 카드를 오타/변형해 반복하여 repair_unrelated 거절; 기존8카드는 유지. 이전0카드/MAX_TOKENS에서 결과 반환 구조는 개선했으나 시간·비용은 증가했다. 첫 batch 제공자28.128초는 전체 기사 분석/사용자 화면 시간과 다르다.

품질 통과 아님: 사전 기준 중 권한 요청17→7/8(제스처/HTTPS·iframe), 이벤트42→52 관계는 회복했으나 모바일 조건은36의 코드에만 연결되어 예정된33의 일반 설명 누락이 남았다. 안내6/7의 ‘다른 기능에는 영향 없음’은 근거 없는 부가 단정이며,4/8은 불필요한 연결이다. 일부 카드가 조건·현재 차단 여부를 설명하면서 그 앞뒤 근거까지 인용하지 않았다. source 검사기록69/71,조건 미해결27/34,공개partial. 새 플랫폼 성공으로 세지 않는다.

실호출 뒤 누적 report를 기존 contextReady/SSE 프리뷰에 연결했다. 제어 HTTP/SSE 검사에서1/2/3번째 호출 직후 각각 전달되는 것을 확인했고 마지막 응답을 기다리지 않는다. 취소는 부분 성공으로 삼키지 않는다. 전체backend1,074중1,055통과19skip·실패0·bootJar성공, frontend API44·lint/build/check:extension90파일 통과. 화면 배치 변경/브라우저 시각 검증 없음. 실제 모델 재호출 없이 전달 동작을 검사했다.

로컬8080 **B867 PID37252**, tmp/runtime-b867/scrollfact.jar, SHAeabd7b1e72f9756c93c35085f80cd41a46c0c59c795bfbf36b7c1dbfcc226535. B866에서 ContextGuard/Reviewer/ReviewBatches/AnalysisService 클래스만 변경, 기존101예시·계정·키·설정·UI·기본source_review 유지. 연구 실호출은 소스의103예시이며 운영101과 구분한다. rollback tmp/runtime-b866/scrollfact.jar. 프론트dist 갱신, 설치 확장은 새로고침 필요. 재시작 외부AI0, 커밋·푸시 없음.

운영 MAX_CALLS4/90초 기본 한도는 올리지 않았으므로 긴 문서는 여전히 중간 종료될 수 있다. 이번 실험의 checkpoint·8HTTP/210초와 실제 전체 서비스 시간을 혼동하지 않는다. 다음은 불필요한 개입/근거 없는 부가 단정 제어, 비용·시간 및 검토 재개 설계, 다른 새 플랫폼의 누락·오연결 평가다. 목표active이며 출력 분할 성공을 의미 품질 완료로 간주하지 않는다.


## B866: 원문 재작성 제거·같은 문장 조건 중복 폐기 수정

[검증 기록](../research/context-guard-b866-2026-12-07/result-audit.json). 조건 수집은 원문을 AI에게 재작성시키지 않고 source별 quoteParts 시작/끝 주소를 선택하게 변경했다. 서버가 원문을 정확히 복원한다. 잘못된 주소·다른 source 지정·추가 quote 필드는 보류하며 다른 원문으로 자동 이동하지 않는다. 선택된 source 전문/주소를 요청 끝에 함께 제시하고 전체 원문도 유지한다.

MDN 개발 회귀의 실제1HTTP200(3.639초·입력35,328/출력473토큰)에서 기존 두 재작성 오류는 사라졌으나, HTTPS/교차출처 iframe의 두 조건이 동일 구간을 선택해 중복으로 폐기됐다. 동일 source·유효한 동일 주소는 인용 하나에 두 설명과 원래 분류를 보존하도록 수정했다. 최초 분류는 수집 메타데이터이며 사실 판정이 아니다. 실제 응답의 오프라인 재생에서34후보·수집 미검토0을 확인했다. 최종 안내의 관계 정확성/누락 해결을 뜻하지 않는다. 코드의 기계적 주소 경계가 어색한 위치에서 끝날 수 있다는 한계도 남는다.

전체 backend1,068중1,049통과19skip·실패0·bootJar성공. 로컬8080 **B866 PID35608**, tmp/runtime-b866/scrollfact.jar, SHA3333f67fc0e34201c1c424ab993d48aa6235863696230284cde99d2408c4e5a5. B865에서 Transport/Collector 두 클래스만 변경. 기존101예시·계정·API키·설정·UI 유지 확인, 재시작 외부AI0. rollback tmp/runtime-b865/scrollfact.jar. 최종 안내 실호출2회(503→200),39.692초,입력43,017/출력·추론15,983토큰. MAX_TOKENS에서 잘려 공개partial·안내0이었다. 수집 복구의 최종 품질 개선은 입증하지 못했다. 잘린 응답을 성공으로 처리하지 않았으며 같은 요청 반복 호출은 중단했다. 상세 기록 tmp/context-guard-b866/final-review. 긴 문서 검토 응답 잘림과 범용 의미 검증은 아직 해결하지 못했다. 목표active, 커밋·푸시 없음.


## B864–B865: 새 문서 안내 복구·남은 인용/출력 한도 문제 확인

[실제 평가와 실패 기록](../research/context-guard-b865-2026-12-07/result-audit.json). B864 후보는 전체 원문을 유지하면서 선택된 inspectionSources를 다시 제시한다. shutil 미검토9→6, 이어 운영 source-review 재개에서 수집170후보/미검토0. 하지만 선언문 설명에 다른 문단의 내용을 빌린 의미 오류가 남았고, 239source·170후보 전체 검토 응답은503재시도 후200/MAX_TOKENS로 안내0이었다. 수집 형식 성공은 의미 성공이 아니다. focused prompt는 승격하지 않았다.

수집 checkpoint를 원문/지침 fingerprint로 검증한 후 ContextGuardReviewer에서 재사용하는 overload를 추가했다. 완료 수집은 재호출하지 않고 후보 원문을 반드시 의미 검토로 넘긴다. 원문 변경/비수집/graph 모드 checkpoint는 거절한다. 제공자 raw 응답을 STOP 검사 전에 진단 observer에 남기며, repair_* 내부 형식 오류의 세부 위치도 기록한다. 키나 임의 예외 메시지는 기록하지 않는다.

처음 보는 MDN Using the Notifications API를 사전 기준 고정 후 운영 파서로 추출:70구간+제목,12,243자. 정적CSS66개 텍스트 일치/main p 누락0, 합성 위치4개·그림 픽셀·동적 DOM은 미검증. 코드언어/피드백 양식/기여 footer 혼입은 남았다. 첫 실호출5HTTP200·223,426보고토큰·86.712초(연구 대기 포함). 최초 안내3개, 필수3관계 중2완전·권한 요청 조건 누락1. 모바일 생성자 예외와 알림 이벤트 종류 구분은 연결됐다. 수집은 i.e.→e.g. 재작성과 코드 주석 줄 합치기로2구간 오인용 거절.

보완은64개 검사+새 안내1개를 반환했으나, 기존 안내0의 인용에 앞 문장만 붙인 대상 밖 반복 때문에 repair_unrelated로 전체 폐기됐다. 서버 수정 후 같은 complete 응답을 오프라인 재생해 기존3카드 변경 없이 새1카드 복구(총4), source 검토기록7→71. 공개 보고서는 여전히partial: 수집/후보관계 미검토19source·미연결19후보 남음. source-only coverage 완료를 서비스 완료로 세지 않는다. 권한 요청의 사용자 제스처만 복구했으며 HTTPS/교차출처 iframe 제한은 아직 누락: 필수 완전2/3 그대로. 수정 후 같은 문서는 개발 회귀이며 추가 AI호출0.

전체backend1,064중1,046통과18skip·실패0·bootJar성공. 이후 공개 보고서 재생·정적 대조 집중검사 통과. 연구 설정 오류(잘못된 manifest 이름/허용 대기시간 초과)와 정적 CSS 합성선택자 실패는 감사에 기록했고, 입력0 처리 연구 실행은 이제 실패한다.

로컬8080 **B865 PID34525**, `tmp/runtime-b865/scrollfact.jar`, SHA0cd643b69e337b59246e2644ec16f9d45758f5320fba9afbbc958939eb9963c5. B863 artifact에서 ContextGuard/Reviewer 두 클래스만 변경; 나머지 zip 항목 동일. 기존101예시·키·계정·설정·UI 유지. focused 수집 지침/103예시/graph 대화 후보 미승격. 재시작 상태·계정 해시 검증, 재시작 외부AI0. rollback tmp/runtime-b863/scrollfact.jar. 커밋·푸시 없음.

목표active. 다음 핵심은 (1) 수집 quote를 원문 주소 선택으로 바꿔 재작성 오류 제거, (2) 긴 문서의 source+후보 상세 검토를 한 응답에 몰아 잘리는 구조 분할, (3) 다른 새 플랫폼에서 최종 안내 누락/오연결 검증이다. 과거 파일·기록의 successful build/coverage/HTTP200만으로 의미 완료를 선언하지 않는다.


## B862–B863: 일부 오인용 뒤 전체 검토가 중단되는 문제 수정

[실제 결과와 제한](../research/context-guard-b863-2026-12-07/result-audit.json). B862는 원문별 object 슬롯 응답을 도입했다. 반복 enum의 schema_complexity 400을 확인해 슬롯 내부 enum은 서버 검증으로 남겼고, version→limit / alternatives→condition 두 명칭만 정규화한다. 원문/인용/설명은 바꾸지 않는다. 중복 JSON key·뒤에 붙은 JSON은 거절하며 추가 identity/history 필드로 원문 번호를 덮어쓸 수 없다. 저장 배열·checkpoint 입력 검증은 유지한다.

B862 마지막 실호출에서 73번 인용을72번에 넣는 오류가 발생해88개 응답/73후보/152미검토로 중단됐다. B863은 완전한 응답에서 개별 오류를 격리한 경우 후속 batch를 계속하도록 수정했다. API·예산·잘린 응답·잘못된 JSON/envelope는 계속 중단한다. 오류 구간의 인용을 자동 이동하거나 none으로 바꾸지 않는다.

동일 shutil 전체239source와 기존 정상 결과를 재사용해152개만 명시 재개. 실제5HTTP 모두200, 전체239개 응답 수신·후보161개·미실행0·미검토9개. 남은source는72/119/121/122/153/170/180/189/191. 함수 서명6개에 인접 설명을 붙이는 오류와 해당 설명의 none3개를 보류했다. 273,944보고토큰·연구 전체123.857초(호출 간 대기 포함). 기존 세 평가 기준의 중요 조건 인용은 수집됐으나 관계/최종카드 품질은 미검증이다. 이 문서는 개발 회귀이며 새로운 자료 성공으로 세지 않는다.

실제72/73실패 응답 fixture로 오연결 격리·후속 실행을 검사했다. 통제 후속 응답을 AI 품질 성공으로 세지 않는다. 전체backend1,059중1,042통과17skip·실패0, bootJar성공.

로컬8080은 **B863 PID32647**, `tmp/runtime-b863/scrollfact.jar`, SHA7944091950be147d802e0225d420d975f486dd2e44a2b8d9acfc139b9a714565. B861 artifact의 Collector(새 Batch 포함)/Transport/Checkpoint 클래스만 반영, 나머지 zip 항목 동일. 기존101오답예시/계정/키/모델/화면/기본 source_review 유지. 연구103예시 및 graph 대화 후보는 승격하지 않았다. 설정 상태·계정 해시 재확인, 재시작 외부AI0. rollback은tmp/runtime-b861/scrollfact.jar. 커밋·푸시 없음.

목표active. 다음은 서명과 설명의 출처 혼동 개선 및 전체 관계/독자 안내 의미 평가다. 미검토9를0으로 만드는 것만으로 목표 완료를 선언하지 않는다. 새로운 플랫폼의 미사용 평가도 남아 있다.


## B860–B861: 연결 방향 개선과 긴 문서 출력 범위 수정

[B860 실제 연결 평가](../research/context-guard-b860-2026-12-07/result-audit.json): 대화 범위에서 동일 댓글 안의 겹치지 않는 구절 연결을 허용하고, 후보 인용의 모든 발생 위치를 포함하는 구간은 거절한다. 기존 body의 동일-source 금지는 유지했다. 오답 예시103개 뒤에 현재 작업의 주장/조건 방향을 명확히 제시하고, 양성 targets·음성 considered·uncertain 응답을 조건별 schema로 분리했다. 같은 Julia 개발 원문 실호출2회 중 최종 응답은 동결 필수 연결0/2→2/2였지만, 일반 질문/Manifest 삭제/버전 제약에 대한 오연결이 남았다. 11제안 중 최종 안내 의미 품질 미평가. 운영 승격하지 않았다. 그래프 후보의 양성 연결 증가를 서비스 성공으로 세지 않는다.

[B861 미사용 문서 및 후속 수정](../research/context-guard-b861-2026-12-07/result-audit.json): 처음 보는 Python shutil 공식 문서 전체를 사전 기준 동결 후 운영 파서로 추출했다. 본문238개·제목 포함239source, 31,466 UTF-16자. 처음에는 전체 inspection 요청이 MAX_TOKENS로 실패했다. 이어 32개를 요청해도 모델이200개 넘게 출력해 잘렸다. 분할 수집 코드는 있었지만 실제 Reviewer/Collector 기본값은 Integer.MAX_VALUE였다. 따라서 기본값을32로 바꾸고 실제 운영 연구 실행기의 기본값도 동일하게 맞췄다. 입력은 매번239source 전체를 보존한다.

허용 sourceId enum과 길이 minItems/maxItems를 함께 준 요청은 HTTP400 provider_schema_complexity였다. 공식 구조화 출력 문서의 제약을 확인하고 길이 제약은 제거했다. ID enum과 예시 뒤 출력 범위 지침을 유지한 운영 수집기 실호출은7.190초·HTTP200/STOP, 정상31source·조건14개 보존. 마지막 section-31 ID를8번 반복한 오류로 해당 구간과 미실행분 총208source는 미검토다. 단회239source 입력의 수집0→14 회복이며, 전체 의미 품질/관계 연결/최종 카드 성공이 아니다. 해당 문서는 첫 호출 뒤 개발 회귀로 분류한다. B861 총4HTTP(400 포함), 보고191,221토큰. B860 2HTTP·70,706토큰과 구분한다.

마지막 전체backend1,050개 중1,033통과17skip·실패0·bootJar성공. 기본 Reviewer 실제HTTP 경로65source가32/32/1로 나뉘면서 매번65source 전문을 유지하는 검사, 중간 오류/예산 중단 시 후보·미검토 보존 검사를 포함한다. 작업 중 새 테스트 인자 컴파일 오류1회, 기존 prompt/schema 동일성 assertion 오류2회를 수정했고 마지막 전체 검사 통과했다.

로컬8080 **B861 PID30877**, `tmp/runtime-b861/scrollfact.jar`, SHA76fcc6bade495917e105d7c7f3f9654ee9490d4bd60accde6d488a469be6c871로 재시작했다. B857 artifact에서 Collector/Reviewer/ConditionInventory 세 클래스만 교체했고 다른 zip 항목 바이트 동일. 계정 행 해시와 모델/설정 HTTP 상태 동일, 실행 중 분석 없음 확인 후 교체. 기존101오답예시 유지, 소스103예시와 B860 graph/dynamic conversation은 승격하지 않았다. UI/키/DB설정/기본 source_review 유지, 재시작 외부AI0. rollback은 tmp/runtime-b857/scrollfact.jar. 최종 실행 artifact는 전체 source jar와 구분된다.

목표active. 다음은 (1) 허용 ID 반복을 의미가 다른 원문에 재배정하지 않고 막는 출력 계약, (2) 남은208source의 명시적 재검토와 부분 결과 보존, (3) 질문/전언/다른 동작을 연결하는 오제안의 검증, (4) 새 자료와 기존 회귀를 분리한 최종 카드 품질 평가다. B860 raw inventory fingerprint는 B861 수집 요청 변경으로 최신 계약과 다르므로 과거 결과에 새 hash만 임의 부착하지 않는다. 기록된 당시 요청을 검증하는 정식 경로를 사용한다.


## B859: 실제 대화 수집 성공·관계 연결 실패

[B859 감사](../research/context-guard-b859-2026-12-07/result-audit.json). Julia 개발 회귀에 전체18source와103오답예시를 전달해 Lite 실제2회 호출했다. 수집은 필수3구절을 보존했지만, 연결은 필수2관계 모두 실패했다. 8개 resolution 모두 미검토로 남았으며 자기 source 참조와 잘못된 범위가 관측됐다. 유일한 cross-source 제안도 삭제 경고와 동료 발언의 claim/qualifier 방향을 뒤집었고 considered 범위가 잘못됐다. HTTP200/STOP/구조 보고서 반환을 의미 성공으로 세지 않는다.

수집5.373초·graph3.957초, graph 제공자 호출 후 첫 내용1.673초, 총68,658보고토큰. 이 타이밍은 사용자 화면 첫 표시가 아니다. 외부 호출 추가 없이 결과 기록. 대화 전체 댓글을 하나의 source로 다루면서 동일 댓글 내 다른 위치 관계까지 금지하는 계약 한계도 확인했지만, 다른 source인 section-7로 연결하지 않은 실패의 전부를 설명하지는 않는다. 최종 안내 미평가·운영 승격 없음·목표active. 추가 호출보다 연결 대상 주소와 의미 역할 계약을 먼저 보완해야 한다.



## B858: 대화 수집 결과의 원문 결합과 전체 입력 준비

[B858 기록](../research/context-guard-b858-2026-12-07/README.md). 대화 수집 보고서에 입력/지침 fingerprint를 붙이고 ConditionReview.data가 scope와 fingerprint를 보존한다. Graph/Linker는 불일치·누락 식별값을 거절한다. 같은 텍스트라도 작성자·인용 context·URL·답글이 바뀐 과거 결과의 재사용 거절을 검사했다. body 기본 계약은 그대로다. 이 메타데이터는 서명/인증이 아니며 출처 불명 raw 결과에 새 식별값을 임의 생성해 붙이는 모든 경로를 보증하지 않는다.

신규3회귀 포함 전체backend1,044중1,027통과17skip·실패0·bootJar성공. 최초1실패는 요청과 보고서 메타데이터가 같다는 이전 assertion이며 보고서에만 식별값이 추가되는 새 계약으로 수정 후 전체 재검사했다. B855 Julia 개발 회귀 실제요청에 제목+본문15+댓글2=18개 전문·작성자·103오답예시 포함 확인. 댓글2,961/1,073자 무손실, 요청SHA 4e084ec7cedb82c2331be297a4b90006ee70aa62f9b2752d1c6058547a65a0d7. tmp/context-guard-b858/request.json/case.json/prepare.json 보존. 외부AI0·의미 품질 미평가·미사용 성공 아님.

실행 중 B857 PID27535와 jar hash 재확인. 이번 연구범위 변경의 운영 기본off 유지, 서버재시작/키변경/커밋/푸시 없음. 목표active. 다음은 준비된 대화 전체 요청의 실호출과 B855 동결 기준 대조이며 개발 회귀/미사용 평가는 분리한다.


## B856–B857: 대화 범위 후보 보존·Context Guard 스트리밍 실제 연결

사용자의 “Streamable HTTP로 했는데 그래?” 질문에 같은 설명을 반복하면서 다른 연구를 진행한 문제가 있었다. 사용자가 지적한 뒤 스트리밍 구현을 우선 마무리했다.

[B857](../research/context-guard-b857-2026-12-07/README.md): 실제 original 분석에서 Context Guard의 조건 수집·graph·source review·안내 작성·repair 호출도 기존 GeminiCaller의 제공자 SSE를 사용한다. 본문 draft/검증 preview와 독립된 `contextDraft {revision,stage,text}|null`을 서버 SSE와 화면에 연결했다. 본문 선표시를 유지하며 생성 중 카드 문구(heading/explanation/boundary)만 표시한다. 내부 검토 이유·원문 인용 주소·ID·thought는 표시하지 않는다. 수집/graph 단계에는 아직 독자용 문구가 없으므로 스트리밍이 전체 대기를 없앤다는 주장은 하지 않는다.

초안은 카드/하이라이트/ReplyGuard 입력으로 승격하지 않는다. STOP·원문 검증 후 기존 카드 반영을 유지한다. 재시도 문자열 교체, 작업/페이지/원문 불일치 거절, 실패·완료·끊김·취소 시 삭제와 늦은 revision 무시를 검사했다. 독립 검토에서 생성 중 Markdown 링크 활성화를 발견해 초안에만 링크 비활성 표시를 적용했다. 기존 완료 Markdown 동작과 바깥 UI는 유지했다.

실제 로컬 HTTP에서 마지막 조각/STOP 전 한국어 글자 도착, 503 재시도 유지, 미완성 초안 삭제를 확인했다. 전체 backend 1,041개 중 1,024통과17skip·실패0·bootJar성공. 첫 전체 검사에서 기존 모의서버2개가 일반JSON을 반환해 실패했으나 SSE fixture 수정 후 전체 재검사 통과. frontend API43통과·lint/build/check:extension90파일·독립 API타입 검사, Chrome420/360px 제어형 화면검사 통과. 외부AI0회이며 Gemini 실측 최초 토큰/전체 시간 개선이나 의미 정확성 증거는 아니다.

로컬8080 **B857 PID27535로 재시작 완료**. `tmp/runtime-b857/scrollfact.jar` SHA f84556456e5169a23243839f35fbb67c9e819ec4a9a7d50010c89e687a5f9350. 기존 계정 행 해시·활성키/모델 설정 유지, 진단 업로드/SSE/contextDraft null/원문2개 확인 후 검사 작업 삭제. 실행 artifact는 검사한 current build에서 기존 B843의 KO/EN 오답 사례101개 리소스 두 파일만 유지했다. 소스103개 연구후보는 보존하고 의미 품질 후보를 스트리밍 때문에 승격하지 않았다. 나머지 jar 항목 일치 확인. 이전 B843 jar는 rollback용 보존. 기본 source_review 유지·대화 범위off. frontend/dist 빌드 완료, 설치 확장은 사용자 새로고침 필요. 커밋·푸시 없음.

[B856](../research/context-guard-b856-2026-12-07/README.md)은 명시적인 body-v1/conversation-v1 범위 registry와 수집·검증·checkpoint·graph/linker/qualification/comparison 연결을 구현한 연구 후보다. 댓글 전문/ID/작성자/인용문 소유 구분을 유지하고 준비·Groq 실행·재생의 별도 comments 누락을 막았다. 지원 계약만 대화 범위를 허용하며 본문 UI/카드에는 연결하지 않는다. 추가 회귀20개 통과·실호출0. snapshot을 묶지 않은 과거 raw 결과 재사용 전체까지 검증한 것은 아니며, B855는 이후 개발 회귀로 구분한다. 신규 의미품질 성공/목표 완료로 세지 않는다.

목표active·누락/오연결의 범용 의미 품질은 미완료다. 다음 연구는 B856의 실제 전체 대화 입력을 사전 기준과 대조하되 사용자 스트리밍 피드백을 우선한다. 이미 해결한 스트리밍 경로를 미구현이라고 반복해서 설명하지 않는다.

## B853–B855: 검토 상태 복원·문장 수집 비교·대화 범위 확인

[B853](../research/context-guard-b853-2026-12-07/README.md)은 표식별 `signalReviews`를 추가했다. 정확한 문맥 인용을 가진 `no_qualification`은 `reviewed_no_qualification`으로 기록하되 semanticValidated=false이며 사실 검증이나 조건 없음의 보증이 아니다. uncertain·잘못된 인용·중복은 미검토로 남기고 정상 후보를 보존한다. 정상 수식의 영구 미검토를 해소할 계약은 생겼지만 이 모델 판단의 실호출 정확도는 아직 검증하지 않았다.

독립 검토에서 재개 상태 오류를 발견해 수정했다. 새 정상 후보가 표식을 포함하면 이전 uncertain/잘못된 receipt 때문에 영구 미검토로 남지 않는다. 누적 found 후보에 `latestInspection` 원시 행을 보존해 최신 source-level uncertain이 사라지지 않도록 했다. 긴 원문의 `± `처럼 공백만 붙인 문맥 인용도 거절한다. unknown/null receipt는 최초 요청의 영향 범위를 `rejectedReceipt`로 고정하고 원래 값을 보존한다. 다른 batch로 영향을 퍼뜨리지 않으며 해당 범위의 새 정상 검토만 과거 활성 거절을 해소한다. 표식 없는 원문에 새 신호를 만들지 않는다. 관련 회귀18개와 checkpoint/Linker 전파 검사를 포함했다. 요청/반환 필드는 프론트 API 문서·타입에 반영했으며 UI는 바꾸지 않았다.

[B854](../research/context-guard-b854-2026-12-07/README.md)은 B852 ENERGY STAR 글의 개발 회귀다. 연구 전용 `statementInventory:true`로 전체41source를 무손실74문장 주소로 다시 제시하고 문장별 found/none/uncertain 및 후보 참조를 기록한다. 기본 경로·문단 이동·원문·103예시는 그대로다. `useCapturedThinking:true`로 연구 실행기의 자동 HIGH 삽입을 선택적으로 끄고, 캡처된 추론 설정의 부재까지 그대로 보존할 수 있게 했다. 운영 기본 모델/추론 설정은 바꾸지 않았다.

Lite 동일 설정 단회에서 동결 수집 필수0/4→2/4, 부분 회복1·누락1, PDF 용량 정상 대조는 실패→통과였다. 74/74 검토 기록이 있어도 의미 누락이 남았고 reason의 권고 강도·필요조건 강화도 관측됐다. 작업7.656→13.876초, 보고33,392→41,143토큰으로 비용·시간은 늘었다. 이 결과는 수집 단계의 제한된 개선이며 B852 graph0/3은 그대로다. 최종 작성은 호출하지 않았다.

Hydrogen에 Lite와 바이트까지 같은 요청을1회 보냈다. 일부 누락 의미는 회복했으나41source 중22개만 반환하고 마지막 source의 none/items가 모순돼 최초 엄격 검증 실패. 53.851초·46,309보고토큰(추론9,504포함), STOP/HTTP200도 서비스 성공은 아니다. 양쪽 thinkingConfig 미전송이지 모델별 추론량 동일을 뜻하지 않는다. Hydrogen 시도90초/작업180초, Lite45/90초 차이도 기록했다. 신규 AI는 총2HTTP200·보고87,452토큰, Lite 추론 별도사용량은 미보고. 추가 반복 호출·프롬프트/교육 사례 추가·후보 승격 없음.

연구 validator도 생산 B843의 오류 행 격리와 맞췄다. 실제 Hydrogen 응답 오프라인 재생에서27정상인용 보존, source21 오류+누락19source=20미검토, 문장49/74검토·25미검토를 확인했다. 누락을 none 행으로 채우지 않았다. Lite16후보·41검사행은 그대로다. 최초 실패 장부/감사는 소급 수정하지 않았다. 명시적 연구 테스트가 Gradle 캐시로 건너뛰는 문제를 발견해 실호출/준비/재생/추출 환경 변수9개에 캐시 비사용을 적용했고, 같은 오프라인 계획을 연속 실행해 실제 test 실행을 확인했다. 모델 추가 호출0.

[B855](../research/context-guard-b855-2026-12-07/README.md)은 처음 보는 Julia Discourse 공개 스레드다. 원문·사전 필수2/대조6/금지20·해시를 모델/파서 전에 고정했다. 원문31단위·17선택자·코드3개·inline code8개·3명 화자 연결을 정적 대조했다. 질문본문15+답글2는 보존됐지만 필수 설명은 comment-1에 있고 Context Guard는 본문만 입력받는다. 따라서 AI 호출 없이 범위 불일치로 기록했으며 추출 누락/AI 의미 실패로 세지 않았다. 게시글 날짜·인용별 화자·acceptedAnswer 역할은 구조화되지 않았다. [본문/답글 역할을 보존하는 후속 연구안](../research/context-guard-b855-2026-12-07/conversation-scope-plan.md)은 미구현이다. 댓글 ID를 바꾸거나 body 필터를 전역 제거하면 안 되며, 준비/실호출/검증/UI가 같은 명시 범위를 보도록 해야 한다.

최종 집중101개 통과, 전체backend1011개 중994통과17skip·실패0, bootJar/API 타입 검사 통과. 전체 diff whitespace 검사는 이전 예시집2파일의 EOF 빈 줄만 지적했으며 이번에 그 예시집을 변경하지 않았다. 서버8080은 B843 PID5534/불변jar SHA a5c7d1ef908ae68387dec9fae708c449864b162ca0f22961bb100f1e33b31bdf 유지. 계정·키·UI·서버재시작·커밋·푸시 없음. 소스103예시는 후보이고 실행본101예시와 구분한다. 목표active·의미 품질 미완료. 다음은 잘못된 none/권고 강도와 출력 누락을 구분해 개선하고, 대화 전체 원문을 화자/인용 역할과 함께 다루는 명시 연구 범위를 구현·검증하는 것이다.

## B851–B852: 명시 표식 미검토 추적·재개 후보 보존, 새 글 연결은 실패

[B851](../research/context-guard-b851-2026-12-07/README.md): `±`/독립 영어구절 `plus or minus`/`오차 범위`를 원문 UTF-16 위치와 함께 `sourceSignals`에 기록한다. 숫자/날짜 전체 판정 아님, 조건/카드/밑줄/연결 자동 생성 없음, semanticValidated=false. 동일 source의 유일한 정확 후보 인용이 표식 전체를 포함해야 represented_by_candidate, 아니면 unreviewedSourceIds에 남는다. 원문/103예시/기존 응답 스키마 유지, 표식 있는 선택 source만 중립 힌트. checkpoint/후속 linker에서 재계산하고 명시 재개만 누락구간을 다시 요청한다. 자동 추가 호출 없음.

독립 리뷰에서 재개 응답이 이전 found 후보를 덮어 지우는 문제를 찾아 수정했다. 이전 항목 순서·ID·메타데이터 유지, 새 정확 quote만 추가, none/uncertain/잘못된 응답/예산소진에서 기존 후보와 미검토 표식 보존. 신규12 helper+9통합 회귀. B846 실제 응답 오프라인 재생: 기존27행/4후보 그대로, 누락된 section11 `plus or minus` 위치281–294를 미검토로 기록. 새AI0, 원래 의미 실패 불변.

정상 수식/문자 설명의 none도 계속 미검토로 남을 수 있다. 표식별 명시적 비조건 판단 계약이 아직 없기 때문이며 위험표시로 쓰면 안 된다. 지원범위 밖 누락도 해결하지 못한다. 이 후보 운영승격 보류.

[B852](../research/context-guard-b852-2026-12-07/README.md): 처음 보는 ENERGY STAR Air-Source Heat Pumps 공개 설명문, URL/제목/도메인 이전기록0. 모델/파서 전 필수3·대조5·금지20 고정. 27문단 전부보존/40구간 정적 text·순서·selector 일치, 내부 홍보·CTA10개 혼입은 남음. 이미지7개는 개수만 기록되어 개별연결/픽셀 미검증. 전체40+제목·103예시 실제전송 확인.

첫 수집은11후보/미검토0이지만 낮은온도 계속작동/보조열원효율·이중연료선택효과를 놓치고 PDF543KB를 제한으로 수집. 후속 전체11후보 연결은제안2개, 필수11→17·18/13→15/26→16 모두누락(0/3). 뒤두기준은 원문오류 객관판정이 아니라 연결편익 제품가설임을 분리. 최종writer미호출, 소급통과/교육추가/운영승격없음. 준비case에 가공inventory전체를 넣은 로컬형식오류는 운영과같은 inspections전용형태로 고쳐 검사통과, 그 실패때API0.

API2HTTP200·알려진74,070토큰. 수집7.656초/provider default/33,392, graph실제HIGH스트리밍16.596초/40,678. graph첫answer는작업기준15.481초·호출기준14.851초,21snapshot. 최초네트워크바이트/검증UI표시시간아님. 본문draft+화면SSE는운영구현이나 ContextGuard제공자검토는여전히일반생성이다. 서로다른단계의시간으로스트리밍속도효과를비교하지않는다.

전체backend971중954통과17skip·bootJar/API타입검사통과. 로컬8080은B843 PID5534/불변jar SHA a5c7d1ef908ae68387dec9fae708c449864b162ca0f22961bb100f1e33b31bdf 재확인. 기존키·계정·UI·서버재시작없음. 새코드103예시는후보,실행본101예시와구분. goal active·의미품질미완료. 다음은 정상표식의검토종료계약과 후보수집누락/근접문단만본연결누락 보완이며, 같은글재평가는개발회귀로구분한다.

## B850: 실제 옵션 이름·설명을 함께 제공한 진단도 품질 개선 미확인

[B850 기록](../research/context-guard-b850-2026-12-07/README.md). 연구전용 `inlineDefinitionContext` 기본false. 기존DOM정의목록의실제이름/설명을pair옆에반복하며정답/추론관계를넣지않는다. 전체49원문/context/103예시/system/schema/HIGH설정동일,실제요청차이는세pair의a/bDefinitionContext6필드뿐이다. 잘못된ID/중복소속은거부,형제/중첩/다중dt·dd보존과가짜합성인용거부7회귀추가.

Lite1HTTP200·10.497초·첫answer9.186초·보고34,970토큰. 동결판정은B848의2/3→1/3,정확인용2/3→3/3,둘다충족은1/3유지. 이전조건관계pair2도별개방식으로판정했다. 단회확률변동과입력배치효과를분리할수없으며개선/일반화주장금지. 최종writer미호출·동일추가실호출중단·운영승격안함.

전체backend950개중933통과17skip·bootJar성공. 초기새testfixture문서/context누락을고친뒤집중34개통과,API호출은그후실행했다. 앱실행코드/UI/API변경없음·서버B843유지. B845–B850총10HTTP(2008·5032),보고283,562토큰+실패미보고2회. 스트리밍이어도첫answer전대기는남으며위시간은UI최초표시나서비스전체지연이아니다.

목표active·의미품질미완료. 다음은원문의동작차이를안내하는관계와필수적용조건을분리하되,별개기능조건오연결과중복개입을막는기준을검토한다. B848/B850의고정평가를새분류로소급통과시키지않고,과거전쌍/예시누적실패를반복하지않는다. 원문·예시전송및설정기록증거를계속보존한다.

## B845–B849: 새 기사 의미 누락·교육 후보의 선택성 실패·연구 설정 기록 정정

[B845](../research/context-guard-b845-2026-12-07/README.md) Blender 전체 연결에서 Hydrogen MEDIUM은2HTTP503으로 평가불가. Lite 실제HIGH는 전체19후보에서필수0/3,첫4후보만선택해도첫필수연결누락. 전체원문49개·19조건·101예시·정의목록유지. 출력범위를줄이는것만으로해결되지않았고최종작성미호출.

[B846](../research/context-guard-b846-2026-12-07/README.md) 처음보는 NASA DART 기사에서22문단+4캡션/크레딧의원문26구간이정확히보존됐지만최초의미평가는필수0/2. 수집은명시된33분±1분을놓쳤고,수집된최소몇년/권장수십년경고시간조건도일반효과주장에연결하지못했다. 2HTTP200·보고66,199토큰. 사진/영상픽셀은미검증. NASA도메인은과거사용했으나해당글은처음이었고,B847교육후에는개발회귀로구분한다.

[B847](../research/context-guard-b847-2026-12-07/README.md) 기존101예시를변경없이보존하고최근실패2개를KO/EN추가해103개후보. 직접가르친첫4후보에서는단일파일공유연결이복원됐으나전체19후보에서는필수범위완전0·부분1·누락2,역방향/메뉴/인접옵션제안증가. 2HTTP200·76,069토큰. 대상문단도달과정확한주장선택을분리,최종writer미호출,운영승격안함.

[B848](../research/context-guard-b848-2026-12-07/README.md) 사람이실패관계2+반례1쌍을지정한진단. 전체원문/context/103예시유지,수집19후보는case에만있고pair wire에는없다. 동결판정2/3·정확인용2/3·둘다충족1/3. 별개기능반례의Actual→Exactly인용변형은기존검증이거부했다. LiteHIGH1HTTP200·3.441초·31,701보고토큰,추론필드미보고. 탐색만문제라는결론불가. 같은기능의동작차이안내와적용조건의분류를향후구분할필요가있으나기존동결결과를소급통과시키지않는다.

[B849](../research/context-guard-b849-2026-12-07/README.md) captured연구요청은실제HIGH를보내는데빈계획값때문에provider_default로기록하던오류수정. 최종bytes/운영observer로실제설정·요청값·출처·부분관측·혼합설정분리,설정별JSON/CSV집계추가. B845Lite2/B846graph1/B8472총5작업의실제HIGH정정문서를추가하고원시장부/지표34파일보존. B834–B844추가불일치0. 호출설정자체불변. 새8회귀포함전체backend943중926통과17skip·bootJar성공. B848실전송/장부/통계일치확인.

이번묶음AI9HTTP(2007·5032),보고248,592토큰+실패미보고2회. 서비스일반성공률이나의미품질성공률이아니다. 새생성호출없이할수있는검증을우선했고,Groq는전체예시입력의기존413및공식무료제약을확인해무의미한재시도하지않았다.

로컬8080 PID5534는B843의불변jar실행을재확인했다(SHA a5c7d1ef908ae68387dec9fae708c449864b162ca0f22961bb100f1e33b31bdf). 계정·키·UI·서버재시작없음. 작업트리의103예시는연구후보이며현재실행본101예시와구분한다. 기본source_review유지. 목표active·의미품질미완료. 다음은동작차이와조건판정의경계,정의목록의이름/설명같은원문관계가실제판단직전에충분히보이는지확인한다. 무제한전쌍호출/같은오답예시누적만을되풀이하지않는다.

## B841–B844: 최종 안내 회귀2/2·새 문서 수집 실패 격리·정의 목록 반영

[B841](../research/context-guard-b841-2026-12-07/README.md) WordPress의 선정38/39/44에 전체원문·15조건·38제안·101+4예시를 유지한 집중 작성 후보를 실호출했다. 사전 필수2/2와 리디렉션 quiet control1/1 통과, 선정 범위 중대 의미 오류0. Hydrogen MEDIUM 1HTTP200·24.622초·첫 answer18.766초·보고43,647토큰. 조건 범위 보존은 개선 관찰이지만 같은 개발 자료이며, 남은 묶음2/4와 전체 후보 승격은 미완료다.

[B842](../research/context-guard-b842-2026-12-07/README.md) 처음 보는 Blender 안내의 최초 의미 수집은 실패했다. Lite49행 중 인용14개에 주소오류1개(37옵션명에38설명)를 반환해 기존전체폐기, 별도로 자동묶기만끄기·실제쓰기/재읽기없는해제 조건2개를 none으로 놓쳤다. Lite1HTTP200·7.727초·보고31,583토큰. 같은입력 Hydrogen MEDIUM 스트리밍 비교는503→60초timeout·62.697초, 첫answer49.647초/사용량미보고. 부분답변은 품질평가에 쓰지 않았다.

[B843](../research/context-guard-b843-2026-12-07/README.md) 완결 수집 응답의 오류 행·중복·오염된none만 격리하고 정상형제를 보존한다. 자동 원문주소이동은 없다. 실제B842응답 오프라인 재생으로13정상후보 유지/37·38미검토 확인. 독립리뷰에서 중복거절행 추적 누락·null행전체폐기를 발견해 수정·회귀추가했다. HTML dl/dt/dd 관계를 context.definitionLists에 추가, 원문48구간과 기존문맥 모두불변·7목록15관계 DOM일치 확인. 정의목록은 작성된 구조이지 AI논리연결이 아니다. API문서/타입 갱신.

[B844](../research/context-guard-b844-2026-12-07/README.md) 동일 Lite·동일지침/생성설정·전체원문에 정의목록만 추가해 개발회귀1회.19후보 정확인용·미검토0, 기존누락29/32수집·37→38오주소는원시답변에서수정.1HTTP200·9.233초·보고33,362토큰. 새기능정의·아이콘등도수집되어 최종선택과구분. 필수3관계의 최종연결·표현미평가, 재현성/범용성/속도향상주장금지.

전체backend935개중918통과17skip·bootJar, API문서타입검사통과. 실제실패응답재생/추출평가는별도통과·외부AI0. 로컬8080은 **B843으로 재시작 완료**, 프로필행해시·활성설정동일·기존키/모델유지. 실행 tmp/runtime-b843/scrollfact.jar, 이전B840보존. 진단전송/SSE/원문2개확인후검사작업삭제. 프론트실행코드변경없음. 기본source_review유지,연구집중작성/모델조합은승격안함.

이번묶음AI HTTP5회(2003·5031·timeout1), 보고108,592토큰+실패2회미보고. 서비스일반성공률이아니다. 본문draft스트리밍/B840본문선표시·검증묶음SSE는유지하나 ContextGuard 운영제공자호출자체는여전히일반생성이다. 목표active·의미품질미완료. 다음은Blender전체후속연결검증·남은개발회귀·새미사용글평가이며 같은글성공을최초미사용성과로세지않는다.

## B838–B840: 설명 후보 첫 묶음 2/2·새 원문 추출·중간 결과 실제 반영

[B838](../research/context-guard-b838-2026-12-07/README.md) WordPress 개발 회귀 첫 묶음18/27/29에 focusedPresentation 후보를 1회 실호출했다. 필수2/2, 선정 범위 중대 의미 오류0, 전체원문/15조건/38제안/기존101예시+실패4예시 전송 확인. Hydrogen MEDIUM HTTP200 1회, 작업29.042초·첫 answer23.301초·보고45,013토큰. 제목/경계는 서버 중립 문구, 설명은 모델 생성이다. 앞선 실험과 지침·schema·스트리밍 등도 달라 단일 요인 효과/모델 우열로 해석하지 않는다. Jetpack·리디렉션38/39/44의 다음 묶음은 사전 기준만 준비했고 미호출, 전체 후보 승격 전이다.

[B839](../research/context-guard-b839-2026-12-07/README.md) 처음 확보한 Blender3.6 Packed Data 전체HTML을 운영 추출했다. p33+dt15=48구간 모두 텍스트·순서·선택자 일치, 본문 밖 혼입0, 필수3관계의 원문 모두 존재. dt/dd 짝·역할 메타데이터는 없고 내부 라벨11개가 별도 구간으로 남는다. API0·최종 의미 품질 미평가. Firefox 후보는 Client Challenge로 본문 확보 불가여서 제외/우회하지 않았다. 사전기준·원문해시 보존. 다음에 전체입력 그대로 평가하며 이 글로 코드/프롬프트를 조정하면 개발 회귀로 전환한다.

[B840](../research/context-guard-b840-2026-12-07/README.md) 본문을 검증한 뒤 맥락 검토 반환까지 preview를 미루던 경로를 분리했다. bodyReady 즉시 본문, contextReady에는 누적 검증 카드 전달. 새 preview는 revision/document/passages/contextGuard 포함·첫 contextGuard:null 명시. job/snapshot/원문·정확 인용·미검토 범위·역행·취소를 검사하고, 화면은 로딩 본문 안에서 선표시와 카드 추가를 처리한다. 제목+첫문단 탐색 고정/같은문단 관련 구절 숨김 수정. 원문1000구간 계약과 preview의 이전200개 제한도 맞췄다. API인수인계 갱신.

ContextGuard 운영 제공자 호출 자체는 여전히 일반 생성이다. 기본 source_review에서는 본문 선표시 뒤 검토 결과 갱신, 선택형 connection_graph에서는 검증 완료 묶음별 갱신이다. 미완성JSON을 카드로 표시하지 않는다. 모델 첫응답·실제 전체시간 개선 실측은 없으며, Chrome검사는 실제컴포넌트+통제응답으로 설치확장/Gemini 종단간 검사와 구분한다.

전체backend915중903통과12skip·bootJar, frontend API33통과·lint/build/check:extension 통과(90파일), Chrome회귀 통과. B840 외부AI0회. 로컬8080은 **B840로 재시작 완료**, 프로필 행 해시·활성설정 동일, 선택모델 gemini-3.5-flash-lite 유지. 진단HTML 전송/SSE/정확문단2개 확인 후 검사작업 삭제. 이전 tmp/runtime-b782/scrollfact.jar 보존, 새 tmp/runtime-b840/scrollfact.jar 사용. frontend/dist 재빌드 완료·설치확장은 새로고침 필요. 아래의 B782실행중/카드SSE미구현/focused실호출전 기록은 당시 상태다. 현재 목표active·범용 의미품질 미완료.

## B835–B837: 새 글 연결 2/2·서버 경로 통합·본문 범위 혼입 수정

[B835](../research/context-guard-b835-2026-12-07/README.md) Krita 안내를 조건 수집→연결→최종 카드까지 완료했다. 사전에 고정한 필수 관계 2/2 통과, 중대한 오연결은 관찰되지 않았다. 최종 카드 2개에 반복과 원문 부재를 너무 넓게 주장한 문구는 남는다. 전체 4HTTP=200 3회+503 1회, 보고된 토큰 89,241. 작업 시간 합 79.164초는 중간 준비와 서비스 전체 흐름을 포함하지 않는다. 연결 단계 첫 answer 조각 26.030초/완료 27.063초, 최종 작성 첫 조각 43.492초/완료 48.527초. 스트리밍으로 첫 조각 전 대기가 해결된 것은 아니며 UI 첫 표시 시간도 아니다. 실패 사용량과 수집 단계의 별도 추론 사용량은 미보고다.

[B837](../research/context-guard-b837-2026-12-07/README.md) 연구용 주장별 검토를 `ContextGuardAnchorReview` 공통 코드로 옮기고 `ContextGuardGraphReviewer`를 실제 `GeminiNarrativeReader` 경로에 연결했다. 서버 `SCROLLFACT_CONTEXT_REVIEW_MODE=connection_graph`로 선택하며 기본 `source_review`는 유지한다. 초기 본문에 카드가 없어도 선택 경로 실행, 같은 호출기·작업 예산 공유, 전체 원문/101오답 예시 유지, 마지막 작성에는 표현 실패4개 추가. 최대3개 주장씩 출력 범위만 나누고 묶음별 검증 후 합산한다. 후속 호출 실패·예산 부족에서 앞선 정상 카드와 보류 기록을 보존한다. 제안된 연결만 검토했으므로 공개 `partial`·전수 미검토 범위와 의미 정확성 미입증 상태를 유지한다. 연구의 모델 조합/MEDIUM/60초 설정은 운영 기본에 자동 적용하지 않았다. 검토 카드 SSE는 아직 미구현이다.

B831 기존 결과 재생은 동일하고, B835 저장 답변을 실제 운영 coordinator의 로컬 HTTP 경로로 재생해 요청 전문·오답 예시·최종 카드 일치를 확인했다. 스키마 `required` 배열 순서만 의미 동등으로 비교하고 원시 차이는 보존한다. 새 모델 호출로 세지 않는다. `focusedPresentation:true`는 제목·경계의 별도 사실 생성을 줄이고 설명 하나를 쓰는 연구 후보로 구현·단위 검사했지만 실호출하지 않았고 운영 경로에서도 켜지 않는다.

[B836](../research/context-guard-b836-2026-12-07/README.md) 처음 보는 서울식물원 안내에서 본문9개·표2개는 추출됐으나 AI 요약·공유·댓글 수칙 등27개가 섞였다. 구조화 원문과 본문 선언·캡션 일치 로직을 일반적으로 수정했다. 동일 HTML 재추출로 본문52조각의 텍스트·순서·선택자, 표34셀·병합, 캡션을 그대로 보존하고 주변27개 제외, 이미지15→3개를 확인했다. 날짜 구조화 필드는 아직 빈 값, 이미지 픽셀 미검증. API0회이며 의미 품질 성공으로 세지 않는다. 이 글은 추출 수정에 사용했으므로 이후 평가 시 개발 회귀로 구분한다.

전체 backend 901개 중889통과12skip·실패0, bootJar성공. frontend 코드는 이번 변경에서 수정하지 않았다. 실행 중인 8080 서버는 B782 그대로이고 재시작/배포하지 않았다. 계정·키 보존. 목표active·미완료. 다음은 새 운영 경로의 지연/예산과 표시 연결, 설명 후보의 소규모 실호출, 새로운 미사용 자료 평가다. 아래 B834–B835의 ‘최종카드미실행’은 당시 상태이며 위 기록으로 갱신한다.

## B834–B835: 연구 스트리밍 누락 확인·측정 연결, 문구 품질은 미완료

[B834 기록](../research/context-guard-b834-2026-12-07/README.md). 실제 오답4개(제목 목적/범위·닫힌 목록·근사치·실패 조건)를 명시적 presentationFidelity 연구 모드에 추가했다. 기존101예시·전체원문·15조건·38제안은 보존한다. 선정38/39/44만 개발 회귀: Hydrogen MEDIUM 일반 호출90.032초 timeout, Lite MEDIUM5.761초 HTTP200이나 선정3기준 모두 미충족. 인용15개는 정확하지만 제목 조건 누락과 리디렉션 오연결이 남는다. 모델·지침 동시변경이어서 효과/일반우열을 주장하지 않는다.

사용자 ‘Streamable HTTP인데?’ 확인 결과: 해설 생성 draft와 화면 SSE는 연결돼 있으나 ContextGuardReviewer 검토/보완 및 직접 연구 호출은 일반 generateContent였다. 기존90초 timeout을 스트리밍 결과처럼 설명하면 안 된다. 연구 실행기에 strict boolean streamResponse:true를 추가해 **동일 GeminiCaller**의 streamGenerateContent 경로를 사용하도록 했다. requesting 번호로 시도 분리, 첫 answer텍스트/완료/초기화/부분응답/CSV 기록, 무응답null 유지. 첫 callback은 JSON기호일 수 있어 첫 유용한 UI문장이 아니다. 원래 전체시간·503정책 보존, 미검증 부분텍스트는 관찰파일로만 저장한다. production-* 내부 단계에 옵션을 조용히 무시하지 않고 거부한다.

실제 요청바이트·모델·MEDIUM·90초제한 동일하게 스트리밍1회 비교했지만 HTTP503·15.565초/텍스트0회였다. 속도 개선은 아직 측정불가. 호출3개 중 Lite만 완료, 알려진41,765토큰+실패2개의 미보고 사용량. 앞선 timeout의 첫내용시간은 **미측정**, 새503의 첫내용은 **수신없음**을 구분한다. 운영ContextGuard의 단계별 카드 스트리밍은 이번 측정 연결과 별도이며 아직 구현하지 않았다.

[B835 기록](../research/context-guard-b835-2026-12-07/README.md). 처음 보는 Krita Snapshot Docker 안내의 원문3문단908자·원문연결 보존. 사전필수2/금지13 고정 뒤 Lite 생산 수집1회200·3.574초, 필수관계에 필요한4조건 정확수집/101예시실전송. 입력26,710·출력505·추론미보고. 이미지1개 픽셀미검증, **최종연결·카드미실행**, 최종기능성공으로계산금지. 다음은 뒤문단의조건이소개문에연결되는지와전환/종료·저장/내보내기범위보존을평가한다.

집중 회귀 및 전체backend857개 중844통과13skip/bootJar성공. live연구는 별도명시실행, 전체테스트에서재호출하지않음. 시도중계속텍스트가와도전체deadline연장없음/종료뒤callback차단확인. 서버8080 B782·UI·계정·키는 보존, 새배포없음. 목표active·미완료.

## B831–B833: 주장별 최종 안내 분리로 연결4/4, 제목·범위 표현은 미완료

[B831](../research/context-guard-b831-2026-12-07/README.md): 새 `ContextGraphAnchorReviewReplay` 연구계약. 전체59+제목/15조건/38제안/101예시 보존, 원문순3주장씩4묶음. 각 제안 판단과 같은 anchor 카드 함께 작성, 번호를원문인용으로복원. 승인/거절/카드모순·누락·잘못된범위는보류. 각묶음검증후합산(다른묶음출력을합산뒤합법화하지않음),>24anchors도각묶음검증.

무료 Hydrogen MEDIUM4HTTP200·175,534보고토큰·작업합142.664초(호출간대기/준비/기존수집·graph생성별도). 38제안32채택6거절,12anchor·10카드. 필수4관계 모두최종도달. 그러나 section38제목 Jetpack설치무조건필수화,section30닫힌목록으로범위축소,일부제목이미지이전조건생략으로전체품질미통과. 의미정확도/graph밖관계/원문전수검증false유지. 첫묶음감사와10카드전체감사분리보존.

[B833](../research/context-guard-b833-2026-12-07/README.md): 첫묶음실제요청바이트동일,모델만Lite MEDIUM으로비교. 1HTTP200·13.488초·43,596보고토큰(동일Hydrogen56.254초). 연결2/2도달하나약1000→1000이상확정,오류조건누락,포함범위축소잔존. 속도만보고교체하지않음. 단일개발자료비교/모델일반우열아님.

[B832](../research/context-guard-b832-2026-12-07/README.md): 새Python포럼원문3게시글직접16블록,본문7+답글2·화자·코드서식보존/selector9유일. 필수조건이다른화자의답글에있어현ContextGuard본문전용경로와평가범위불일치. AI호출0·추출누락/모델실패로세지않음. 게시글별날짜/외부미리보기인용역할미보존. 후속은대화전체의주체/답글관계를보존하는경로검토이며다른답변을저자사실로승격금지.

전체backend842개중832통과10skip/bootJar성공(명시B833실호출·B831합산·B832추출포함). 이후코드변경없음. 이번B829/830/831/833총8HTTP·347,643보고토큰,배포없음·서버B782/UI/키보존. 다음은조건을지운제목·닫힌목록오류를최종표시전검증하고,개발자료성공과미사용글평가를분리한다. 원문·101예시실전송검증을유지한다. 목표active·미완료.

## B829–B830: 연결 발견과 최종 안내 간 실패 분리, 새 기사 필수 1/3

[B829](../research/context-guard-b829-2026-12-07/README.md): 전체59구간+제목/15조건/38제안/101예시 보존. 무료 Lite MEDIUM 1HTTP200·27.428초·53,310보고토큰. 기존 Reviewer는 6카드 모두 자기 인용==anchor로 거부했고 최종필수0/4. 그 중복만 제거해도 조건 문단 재요약/잘못된 anchor/약1000 확정화가 남는다. 연구용 graph 제안별 승인·거절·미검토 추적을 구현했고 실제14승인영수증/24미검토. 모순 카드 보류 및 정상 형제 보존을 포함한다. 운영 미채택.

[B830](../research/context-guard-b830-2026-12-07/README.md): 새 서울시 자율주행셔틀 기사. 저자14문단 정확보존/주변잡음14혼입/본문누락관측0. 전체28+제목/101예시·수집20조건 실제 전송 확인. 무료 Lite 생산 수집→검토2HTTP200·29.936초·75,203보고토큰. 필수3중정류소1개만표시, 동승·무료탑승조건 누락. 최종2카드의출처연결은타당하나무근거영향부정/예정·상대시점약화. 빈비교18개완료불승인/partial보존. source inspection행전부있음≠의미완전성. 게시메타와JSON-LD시점충돌도기록.

다음 B831은 동일 WordPress 전체입력을 보존하고 같은 주장에 연결된 모든 제안+최종카드 출력만 원문순3anchor 묶음으로 분리하는 연구다. 이전 B744 관계판정 분할/B814·815 초안보완과 구분한다. 미실행 묶음/graph밖관계는 미검토다. 서버8080 B782·UI·키·503정책 보존, 배포없음/목표active·미완료.

## B825–B828: 무료 강한 모델의 연결 발견 개선·한국어 수집 시간 초과·보존 검사

[B825](../research/context-guard-b825-2026-12-07/README.md): Google 공식 무료 등급/GenerateContent 지원 확인 후 연구 허용 모델에 Gemini4Hydrogen 추가. WordPress 동일 실제 요청 JSON·101예시·MEDIUM 1HTTP200/41.633초/40,252보고토큰. 필수 연결 제안0/4→4/4이나38쌍 중29타당후보/3부가구체화/2반복/4잘못 제한할 위험. 최종카드·미사용 성공 아님, 운영 모델 변경 없음.

[B826](../research/context-guard-b826-2026-12-07/README.md): 새 국립민속박물관 안내 원문74구간(본문45+주변29)을 수정 없이 실제 수집→검토 경로 평가. 수집2회 CLIENT_TIMEOUT/전체150.094초, 후속 검토 미호출. [B827](../research/context-guard-b827-2026-12-07/README.md): 의미입력 동일·명시MEDIUM 1회도60.023초 시간초과. 스키마required순서/JSON정렬 차이는 있어 엄격 단일변수라 하지 않음. 새자료 의미품질 평가불가/미보고사용량0아님/추가동일요청 중단.

[B828](../research/context-guard-b828-2026-12-07/README.md): 명시적 본문 바로가기 fallback 후보·외부 일반p/div/각주 보존 방어. 실제5문서(271/68/74/17/59구간) 전후 전체입력 동일; NFM 주변문구 제거는 해결 못함. ResearchMetrics 부분종료·시간초과의 지연 집계 누락 수정, unknown토큰 유지. 집중16통과, 전체800개 중787통과13skip/bootJar성공. 이번3작업4HTTP(2001/timeout3)/알려진40,252토큰+미보고3. 서버8080 B782·UI·키·503기본정책 보존, 배포없음/목표active·미완료. 사용자 멘토링 피드백과 작업분할 제안의 반영 범위는 B825에 기록했다. 다음은 출력부담·검토책임을 나누되 기존 실패한 분할을 반복하지 않고 실제 전송·누락·최종문구를 평가한다.

## B824: 선택적 개입 화면 검증·출력 축소 후보는 의미 품질 하락으로 미채택

사용자가 연구를 재개했으므로 아래 B823의 중단·답변 대기 상태는 현재 상태가 아니다. [B824 기록](../research/context-guard-b824-2026-12-07/README.md). 최신 지시는 필요한 대목에만 개입하고, UI는 탭 본문 안에서만 변경하는 것이다. 실제 카드가 연결한 문단만 강조하고 정확한 구절만 밑줄로 연결한다. 일반 해설은 접고 연결 안내 중심 이동을 추가했다. Chrome에서 실제 모듈·대체 메시지로 위치/재렌더/접기/복원/탐색을 검증했다. 설치 확장 종단간·모델 품질 검증과 구분한다.

연구 전용 `context-connection-graph`는 전체 원문·101예시를 유지하며 주소만 출력하고 의미 검증 대기를 보존한다. WordPress 개발 회귀 1HTTP200/14.224초/38,679보고토큰: 답변은822토큰으로 줄었지만 필수0/4, 제공자 복구↔사용자 유료 백업 오연결 잔존. 운영 미채택·서버 교체 없음. GitLab183후보/6묶음 요청 준비만 검증, 실호출 없음. 전체 목표 active·미완료. 외부 사실 확인 전 회색과 현재 API의 다섯 상태를 보존했으며, 멘토링 기록의 별도 5분류로 임의 재해석하지 않았다.

## B823: 요청한10시간 시점, 목표 미완료 점검

[요구별 점검](../research/context-guard-b823-2026-12-07/README.md). 수집·추적·재개 개선과 연결 의미 품질 실패를 분리했다. 현재8080 PID51103 실행 파일은 runtime-b782/scrollfact.jar로 재확인했다. 최신 전체778/765통과13skip은 의미 품질 인증이 아니다. 추가 관계 검증은 아직 구현/호출하지 않았다. 사용자10시간 요청에 따라 추가 연구 종료/계속 질문을 보냈으며 답변 대기 중이다. 목표 완료·배포·범용 성공을 주장하지 않는다.

## B822: 수집 재개 검증과 GitLab 전체272구간 확보

[B822 기록](../research/context-guard-b822-2026-12-07/README.md). 원문/맥락/전체 지침 해시·저장 실제 요청 대조로 재사용을 검증하고 누락/uncertain만 재개한다. 기존96행 보존, 신규96+80 검토로 총272행/183후보/미검토0. 503→200 후 예산차단도 이전 결과 보존. 이번3HTTP/110,596보고토큰, 연결 의미 품질은 미평가. QUALITY_PLAN 테스트의 Gradle 캐시 건너뛰기 수정·중복 계획 API0 검증. 전체778/765통과13skip·bootJar. 서버B782/미배포/목표미완료.

## B821: 첫96구간 수집 성공·전체 연결 미평가

[B821 기록](../research/context-guard-b821-2026-12-07/README.md). 첫HTTP200검증실패는 원응답/location누락으로 원인미확정. 기록보완·전체773/760통과13skip후 동일첫요청1회진단:96행69조건보존/176미검토·예산차단. 합계2HTTP120,226보고토큰/연결의미품질미평가/생성이유번역품질주의. 연구 inventoryOnly·순번별요청/응답보존 연결. 기본분할미활성/운영B782/목표미완료.

## B820: 긴 목록 추출 보존·조건 수집 분할 후보

[B820 기록](../research/context-guard-b820-2026-12-07/README.md). original 원문 구간 상한1000/20만 자 유지, 같은 GitLab271구간19,771자 확보. 수집 inspectionSourceIds 묶음·전체원문/101예시 유지·실패 전 결과 보존/뒤 미검토·공유 예산 회귀. 기본 단일요청 유지, 연구 inventoryBatchSize 옵션 연결. 전체773/760통과13skip·bootJar. API0/의미평가 전4관계 고정/최종 검토 길이 문제 남음/미배포 B782/목표미완료.

## B819: 새 GitLab 원문 271구간으로 추출 상한 실패

[B819 기록](../research/context-guard-b819-2026-12-07/README.md). 미사용 공개 HTML 전체 운영 추출에서 19,771자·271구간으로 document_too_complex. 일부 절단 없음/API0/새101예시 효과 미검증. 테스트 실행 성공과 추출 실패 구분. 긴 목록 원문 단위와 분석 작업 단위 분리 검토 필요. 코드·운영 B782 불변/목표 미완료.

## B818: 주체·복원기능오연결교육추가,총101예시

[B818 기록](../research/context-guard-b818-2026-12-07/README.md). B817실원문/오답보존하여제공자장애복구vs사용자유료백업구분교육KO/EN추가. 다른주체의명시적절차연결은허용하는경계. 전체101전송/언어판증거동일성검사,전체768개755통과13skip/bootJar. API0/효과미검증/WordPress는교육자료로전환/운영B782/목표active.

## B817: 연결전용응답완료, 모순후보격리·의미필수2/4

[B817 기록](../research/context-guard-b817-2026-12-07/README.md). 저장조건15재사용/전체100유지,1HTTP20010.466초34445보고토큰. 상태/대상모순으로거부→알려진해당후보만미해결격리코드/정상형제보존회귀. 전체768개755통과13skip/bootJar. API0재생8제안7미해결7거부/필수제안2/4,사업자복원vs유료백업오연결·약1000강화잔존. 준비형식/누락파일호출전실패2건기록. 운영B782/미배포/목표active.

## B816: 새 WordPress 안내문 검토는MAX_TOKENS로미완료

[B816 기록](../research/context-guard-b816-2026-12-07/README.md). 미사용URL/튜닝없음/59구간중14탐색잡음/핵심누락관측0. 사전4그룹고정,15조건수집·모두전달. 2HTTP20045.810초87295보고토큰이나검토8058답+7924추론MAX_TOKENS. 의미평가불가/카드0후보15미해결partial/재호출없음. 출력검토중복량축소·표현생성분리검토필요. 운영불변B782/목표active.

## B815: 이전 생성 설명 제외 연구후보, 필수2/4로 일부 개선

[B815 기록](../research/context-guard-b815-2026-12-07/README.md). 직접지침충돌확인못함. 연구repairEvidenceOnly로이전판정/설명만제외·원문69/후보16/제안쌍8/전체100유지·안내지시추가. 1HTTP20011.679초44025토큰,새9→21정확/기존반복없음,필수1→2/4. 맞교환도입문연결·특수권한누락·이전무근거보장잔존. 전체767개754통과13skip/bootJar. 기본false/운영미채택/서버B782/목표active.

## B814: 저장 응답 보완 호출은 기존 카드 반복으로 실패

[B814 기록](../research/context-guard-b814-2026-12-07/README.md). 연구재생에서저장수집/검토를원문재검증후현재보완요청사용. 전체766개753통과13skip/bootJar. 1HTTP2005.834초49067보고토큰/전체100예시확인이나기존카드2개반복·11대상self_contained·새필수0. 대상밖카드repair_unrelated를오프라인재생확인(API0). 기존1/4개선없음/미배포/서버B782/목표active. 동일요청재시도중단.

## B813: 중간 조건 관계의 최종 카드 누락 보완 연결

[B813 기록](../research/context-guard-b813-2026-12-07/README.md). missingConditionLinks를미해결집계/보완대상에공유,양쪽원문·제안을실제보완요청에전달. 전체source self_contained라도카드누락탐지,예산차단시기존후보/partial보존/자동카드생성없음회귀. 전체766개753통과13skip·bootJar성공/API0/의미개선미검증/운영B782유지. 다음저장응답보완단계재생및미사용평가필요. 목표active.

## B812: 목록 원문 전달 후 최종 필수1/4, 중간 관계의 출력 누락 확인

[B812 기록](../research/context-guard-b812-2026-12-07/README.md). 전체원문/16후보 전달·7목록원문일치 확인. 2HTTP200/46.099초/89709보고토큰. 필수4관계 중 최종1개, 다른2개는중간제안에만있고맞교환은도입문에연결. 무근거영향없음보장잔존/partial16후보. 전체766개753통과13skip·bootJar. 다음 후보제안-최종카드 누락의 보완대상 연결 필요, 자동카드변환금지. 개발회귀/미배포/서버B782/목표active.

## B811: 새 자료 필수0/4, 보완 실패 시 후보 검토 기록 유실 수정

[B811 기록](../research/context-guard-b811-2026-12-07/README.md). 언어메뉴는같은origin/query·언어경로제외동일문서만제외/다른자료목록보존,실제68구간동일. 새MediaWiki2HTTP20033.307초81977보고토큰,조건19수집/검토하나필수0/4·카드3개는자체조건/이미조건있는문장연결. 목록도입문오연결잔존. 보완예산소진시이미받은조건검토기록19개가최종반영되지않는코드수정(보완전checkpoint),수정후전체764개751통과13skip/bootJar. 추가AI0/운영B782유지/미배포/목표active.

## B810: 언어 메뉴40개만 제외, 새 자료 AI평가는503으로 미실시

[B810 기록](../research/context-guard-b810-2026-12-06/README.md). NavigationChrome범용언어표시목록검사추가/다국어본문·서지·인용보존회귀. 동일HTML108→68구간/나머지텍스트·순서완전동일. 전체762개749통과13skip/bootJar. 새MediaWiki모델평가전4관계그룹고정,2HTTP503/4.389초로수집실패·후속검토예산차단. 품질미평가/사용량미보고0아님. 운영B782/미배포/목표active.

## B809: 부정 비교 방향·전체 인용 검사, 새 MediaWiki 입력에 언어 메뉴40개

[B809 기록](../research/context-guard-b809-2026-12-06/README.md). 기존긍정권한예시전달확인/단순누락아님. 부정비교claimMeaning·conditionEffectOnClaim및1200자이하원문전체인용요구,누락은unresolved. 전체760개747통과13skip/bootJar. 새MediaWiki이동안내원본보존/기존정확URL0일치/운영추출108구간중언어메뉴40개. AI미호출;다음NavigationChrome범용언어메뉴판별+본문보존반례후재추출. 모델품질개선미검증/운영B782/목표active.

## B808: 후보별 검토 기록 연결, 의미 방향 뒤집힘으로 필수0/2

[B808 기록](../research/context-guard-b808-2026-12-06/README.md). 기존Linker/QualificationAudit main이동, 같은검토호출에conditionResolutions추가/중복·누락·카드미반영후보pending보존. 전체759개746통과13skip/bootJar. Proton회귀2HTTP20024.863초67479보고토큰,후보11개전달/모두no_applicable_claim/카드0·필수0/2. 모델이조건→주장적용방향을반대로설명하고짧은인용으로다른단계라고부정. completed반환은품질통과아님,운영미배포. 다음부정비교의역할·적용방향및검토대상누락보완. B782유지/목표active.

## B807: 실제 분석 경로 조건 수집 연결, 필수 연결은 여전히0/2

[B807 기록](../research/context-guard-b807-2026-12-06/README.md). Narrative→조건수집→검토 코드 연결, conditionInventory 응답추가/미연결후보있으면partial. 전체756개743통과13skip/bootJar. Proton기존회귀2HTTP20014.376초/보고61739토큰,후보7개전부실제전달(생성reason제외)확인이나카드0/필수0/2. 현재후보전부미연결보존,후보별해결계약미완료. 입력준비파일누락1회호출전실패후복구. 운영서버B782유지/배포안함/목표active.

## B806: 조건 수집 호출부 추가, 운영 흐름 연결은 아직 미완료

[B806 기록](../research/context-guard-b806-2026-12-06/README.md). 서버 ContextGuardInventoryCollector가 기존 caller/공유 예산/100예시 검사를 사용한다. 로컬 HTTP로503재시도 실제payload동일·기록기격리·인용오류/잘림/예산소진 전체미검토 검증. 전체755개742통과13skip/bootJar성공. 외부API0회. B805 main 이동 요청은 내부JSON키순서만 차이/정규화동일 확인. 실제운영호출/API응답연결/의미품질검증 미완료, 서버B782유지/목표active.

## B804: 3.8 무료 모델 동일요청 비교는120초 시간초과

[B804 기록](../research/context-guard-b804-2026-12-06/README.md). 공식가격무료확인후B800과동일8쌍·100예시·MEDIUM·실제payload로3.8만변경. 2시도CLIENT_TIMEOUT90.012/28.519초,작업120.011초/provider_transport. 응답없어의미품질미평가/사용량미보고0아님/503과구별. 2.5Flash는공식상3.5Lite자동라우팅이라독립비교제외. 예산증액·키전환반복없음/운영B782유지/목표active.

## B803: 생성 수집 이유 제외 비교도 필수0/2

[B803 기록](../research/context-guard-b803-2026-12-06/README.md). 연구옵션omitCandidateReasons추가,실제payload의candidate.reason만제외/9후보전체·원문·지침·100예시·설정동일확인. 1HTTP20021.086초35639보고토큰,제안6→1이나필수0/2유지. 인증12→삭제10을직접비교하고도자체완결로부정. 생성이유재사용만으로설명안됨/운영미채택/같은글반복중단. 컴파일괄호실패수정후전체752개739통과13skip/bootJar성공. 서버B782/목표active.

## B802: 자동조건9개에서 핵심2개 수집, 적용대상 연결은 여전히 누락

[B802 기록](../research/context-guard-b802-2026-12-06/README.md). 기존Inventory→Linker에Proton원문전체/100예시전달. 수집9후보수정없이모두연결요청전달확인. 2HTTP20038.077초71069토큰. 웹/데스크톱·조건부인증모두수집,웹조건은설정진입7번에만연결/삭제8·10누락,인증은자체완결로누락. 사전필수0/2이나웹조건부분연결구분. 수집reason이can→해야함강화,그생성설명이후속입력에전달됨확인(인과미확인). 다음원문후보보존하면서생성이유전달영향분리검토. 코드·운영불변/목표active.

## B801: 새 Proton 안내문 첫 평가, 조건 연결0/2

[B801 기록](../research/context-guard-b801-2026-12-06/README.md). 미사용URL사전검색/공개HTML운영추출17구간(본문12+연락처잡음5),본문대조누락관측0/DOM미검증. 호출전삭제앱범위·조건부인증2관계및오연결금지기준고정. 운영Reviewer1HTTP20012.843초34336보고토큰,카드0/미검토0/completed이나필수0/2. 오연결0은빈결과로품질성공아님. 기존Linker/QualificationAudit에행위자·방법·대상·결과분리이미존재확인/중복구현안함. 운영변경없음/목표active/대표예시선별질문대기.

## B800: 관계 유형 명시 후보5/8, 별개효과·도입부 오연결 잔존

[B800 기록](../research/context-guard-b800-2026-12-06/README.md). PairProbe연구옵션typedPairRelations추가,유형/최종판정불일치미검토유지·통합양성제안차단회귀. 같은8쌍/원문/100예시/MEDIUM,지침과relationType필드만변경. 1HTTP2005.181초32013보고토큰. 3/8→5/8이나별개결과·도입부를scope로오연결/불충분인용잔존. 단일개발회귀,운영미승격. 전체751개738통과13skip/bootJar성공. 같은8쌍지침누적반복중단,기존대상·행동·상태추출구현확인후새자료비교예정. 서버B782/전체목표active.

## B799: 8쌍 축소 진단도 오연결 — 단순 배치 조절 미채택

[B799 기록](../research/context-guard-b799-2026-12-06/README.md). B798의연속25~32번8쌍만요구,실제pairs외원문/지침/설정동일/100예시확인. 503→200/8.279초/성공31913보고토큰. 원문대상교환은줄고5→6예외복구이나별개결과·도입부·대체경로를오연결,관계라벨3/8. 형식미검토0이품질증명아님. 인용0번만으로예외뒤문장근거빠짐도잔존. 연구자선택실패진단/미사용평가아님,배치축소운영미채택. 평가오답/이유저장(자동모델전송아님). 운영B782/목표active.

## B798: 40쌍 출력 완성 회복, 대상 혼동과 예외 누락은 잔존

[B798 기록](../research/context-guard-b798-2026-12-06/README.md). B797과 실제요청동일/추론HIGH→MEDIUM만 변경,전체100예시확인. 1HTTP20017.638초41949보고토큰/STOP40판정이나4인용오류·5→6예외누락·p280다른원문설명. 의미품질실패로미채택. 별도API0 round-robin순서 연구옵션으로322쌍보존/첫40모든14조건분산,필수관계순위개선·악화혼재. 합산40검토286미검토/partial/유효제안0. 전체749중737통과12skip/bootJar성공. 운영B782/목표active/대표예시질문대기. 다음대량후보의대상혼동줄이기,단순설정반복안함.

## B797: 자동조건14개→전체322쌍, 첫40쌍 출력 한도 실패

[B797 기록](../research/context-guard-b797-2026-12-06/README.md). 기존inventory가실제로조건14수집(1HTTP20019.559초35479토큰), PairCoverage에전쌍보존 lexical-v1 순서만추가/미검토유지테스트. 자동322쌍9묶음,사전고정첫40쌍만호출. 503→200/37.094초/46893알려진토큰이나MAX_TOKENS(추론9081+최종2904)실패. 합계3HTTP82372보고토큰+503미상. 잘린판정미채택/322모두미검토. 의미판정실패와구분. 다음조건별순서분산/출력예산분리조정검토. 운영B782/목표active/대표예시질문대기.

## B796: 후보를 사람이 주면 관계 판정6/6, 자동 발견은 미검증

[B796 기록](../research/context-guard-b796-2026-12-06/README.md). 기존 PairProbe에 전체100예시 연결/후행옵션 추가 후 GitHub 관련3·무관3 수동후보 진단. 1HTTP20015.641초35452토큰, 관련3/3·무관3/3·미검토0. 자동발견/미사용성능으로집계금지. pair-4설명에무근거영향없음보장잔존/문구품질실패. 다음 기존 PairCoverage 자동후보+검토우선순위/미검토보존 검토, 조건수집누락별도. 운영B782/목표active/대표예시질문대기.

## B795: 원문 연결 작업지침 후행 비교도0/3

[B795 기록](../research/context-guard-b795-2026-12-06/README.md). Reviewer연구옵션taskPromptLast추가/기본false. GitHub동일자료입력·스키마·설정보존,전체100예시뒤로작업지침이동. 2HTTP503→20017.975초/성공알려진37299토큰(503미상). card0/completed/미검토0/필수0/3변화없음. 출력검증에서본변화일반화금지,반복배치실험중단. 다음기존조건-대상쌍대조코드재검토,목표active/서버B782/대표예시질문대기.

## B794: 새 GitHub 안내문에서 관계 생성0/3 — 검증기 이전 단계 실패

[B794 기록](../research/context-guard-b794-2026-12-06/README.md). Firefox직접HTML로딩오류1구간이라AI미호출/수집실패보존. 새GitHub멤버제거원문23구간추출,사전포크예외/소유자권한/SCIM수동제거조건3관계로평가. 운영검토카드0/completed미검토0이나필수0/3. 카드없어B793출력검증미호출,빈출력성공처리안함. 다음우선원문조건→적용대상연결복구,출력문구검증과구분. 운영B782/목표active/대표예시질문대기.

## B793: 검증 대상 구절 주소화로 실제 오답 비교 통과

[B793 기록](../research/context-guard-b793-2026-12-06/README.md). 연구용 candidateQuoteReferences로 입력 필드 구절번호만 받아 서버복원, 누락/중복/범위초과/재작성quote거부. 기존원문주소유틸재사용, 의미주장분류라고간주하지않음. 전체100예시+task후행, 동일Bitwarden개발회귀1HTTP20017.552초36734토큰. 오답2표시/정상2통과·문구변조없음. 미사용성능증명아님/운영미승격. 전체745중732통과13skip/bootJar. 다음새자료평가진행:Firefox직접HTML은로딩오류뿐이라AI미호출,GitHub멤버제거문서로변경. 서버B782/목표active.

## B792: 작업지침 후행 단일 비교 — 판정 변화·문구 변조 잔존

[B792 기록](../research/context-guard-b792-2026-12-06/README.md). 전체100예시 유지하고 작업지침만 뒤로 옮긴 연구옵션. 실제 정규화 전송 contents/config 동일확인(준비파일문자열은 Map키순서로 차이). 동일Bitwarden회귀1HTTP20022.486초38759토큰. 두 무근거 보장 raw판정 supported→absent이나 field-6문구재작성으로 candidate_coverage 거부. 단일비교라효과인과/안정성미확인,운영미승격. 다음 기존원문인용주소방식 재사용해 검증대상문구도 서버복원 검토. 대표예시질문대기/정책미변경,목표active/서버B782.

## B791: Groq 한도·실전송 검사 보완, 새 플랫폼 조건 연결1/2

[B791 기록](../research/context-guard-b791-2026-12-06/README.md). 공식및계정기존헤더GroqTPM8K확인,100예시입력약29K요청비교는미실행. 대표예시사전고정실험여부사용자질문대기/선별미적용. Groq변환후최종system전체예시검사및해시기록추가;전체742중729통과13skip/bootJar. 새StackOverflow댓글안내HTML보존/22구간운영추출후첫평가1HTTP20016.694초36295토큰,100예시누락0. 알림8→9정확,권한1→본인게시물예외3누락/필수1/2. 모순오탐없음,completed미검토0이어도품질실패. 운영B782그대로/목표active.

## B790: 개별 주장 검증 연구 후보 — 형식 거부·의미 실패

[B790 기록](../research/context-guard-b790-2026-12-06/README.md). ContextGuardAtomicAudit 연구 옵션 추가, 원문 근거 없음과 반대됨 구분·반례 강제 제거·답변 구절 전체 복원 및 정확한 근거 인용 검사. 기존 claim-audit 기본 유지. 100예시전문전달확인, 동일Bitwarden회귀1HTTP200/7.327초/31,186보고토큰(추론미보고). 대상문구변조로 candidate_coverage 거부. 원시응답은 두 무근거 보장을 여전히 supported 처리, 이유에서 ‘명시안됐으나수용가능’ 정당화. 운영미승격, 서버B782유지. 동일자료 프롬프트누적 재호출 중단, 다음 좁은 판단단위·모델/문맥 비교 검토. 전체목표active/미사용평가미완료.

## B789: 문구별 검증기도 근거 없는 보장을 놓침

[B789 기록](../research/context-guard-b789-2026-12-06/README.md). 기존 연구용 세 Audit 요청에 전체 오답 예시를 연결하고 직렬화 검사 테스트를 추가했다. 기존 공통 전송 검사는 누락 요청을 차단하므로 예시 없는 실험을 다시 진행한 것은 아니다. Bitwarden 저장 오답 두 개·정상 대조 두 개에 전체100예시를 실제 전달했다. 1HTTP200/13.644초/34,621토큰. 근거 없는 영향 부재 보장 탐지0/2, 정상 대조 통과2/2. 단순 별도 검증 호출은 운영 미채택. 다음 개별 주장 분해·직접 근거 대조 후보 검토. 미사용 평가 아님, 운영B782/전체목표active 유지.

## B787/B788: 전송 보존 확인·개발자 커뮤니티 신뢰성 조사

[B787](../research/context-guard-b787-2026-12-06/README.md): 실제HTTP최초/503재시도본문동일테스트추가.완전object분기후보736중723통과13skip/bootJar.2HTTP20039.712초84290토큰.100예시누락0,관계2/3/피상적비교로completed미검토0이나품질실패.운영미승격/서버B782.

[B788](../research/community-reliability-b788-2026-12-06/README.md): 사용자요청으로커뮤니티·공식지침·Elicit논문조사.추가생성호출0.전체오답보존과매호출전부전달구분,대표예시실험/주장별근거검증/unknown경로/미사용평가제안.현재100개전달정책미변경,선별시에도버전별필수예시실전송검사유지해야함.이미시도한단계분할을새해법으로주장하지않음.전체목표active.

## B786: 대조 선행 후보 — 일부 복구·스키마 비준수와 보장 발명

[B786](../research/context-guard-b786-2026-12-06/README.md). crossSourceReview속성순서대조선행/anyOf조건분기추가.전체735중722통과13skip/bootJar성공.동일Bitwarden2HTTP20032.071초기록80779토큰,100예시검토·보완누락0.기대관계2/3,오프라인예외누락+context1/2영향없음보장발명.실제요청에anyOf있으나빈비교자기완결응답발생→서버검사미검토14partial.형식수용과강제구분.운영미승격/서버B782.다음완전object분기계약검토및의미오류별도평가,목표active.

## B785: 대조 증거 연구 후보 — 누락 노출 개선, 의미 품질 미달

[B785](../research/context-guard-b785-2026-12-06/README.md). crossSourceReview연구옵션/검토·보완에다른원문인용비교필수검사.기본운영미변경.전체735중722통과13skip/bootJar성공.100예시검토·보완모두누락0,Bitwarden회귀2HTTP20043.608초86797토큰.3기대관계중1복구,나머지누락/비교빈배열반복으로미검토21partial.근거없는완료노출은개선이나품질·지연미달,운영미승격.서버B782유지.다음작업실제대조수행단위검토,목표active.

## B784: 새 Bitwarden 안내문에서도 관계 누락

[B784](../research/context-guard-b784-2026-12-06/README.md). 미사용URL 원본HTML 기본보이는탭37구간(메뉴잡음포함),전체탭/브라우저매핑미검증.100예시전문누락0.2HTTP503→20022.711초/알려진38114토큰. completed/카드0이나 사전3관계모두누락:오프라인26→인터넷필수30,기본잠금24/25→예외29,기본암호18→PIN19. 자기문장설명을전역자기완결로오판. 운영B782그대로. 다음 작업은 이 부정판정의 비교 방식 보완; 이자료수정사용후미사용집계금지. 목표active.

## B783: 권한 연결 복구와 예외 연결 소실이 동시에 발생

[B783](../research/context-guard-b783-2026-12-06/README.md). 교육사용 Discord 회귀/실요청100예시 전문누락0. 운영검토1HTTP20016.096초36455토큰. 절차4·8→권한2복구, 기존1→20리액션예외소실. completed/미검토0이나 의미품질실패. 단일호출로 예시 효과 인과 주장 금지. 코드·서버B782유지,추가호출없음. 다음 미사용 평가와 기존 회귀 구분,자기완결 오판은 예시만으로 해결되지 않음. 목표active.

## B782: 조건 충족→확인 절차 약화 오답 반영

[B782](../research/failure-lessons-b782-2026-12-06/README.md). B723 실제 원문/응답 대조 후 상태 조건·양쪽 라이선스 공동 의무 보존 예시 추가(99→100), KO/EN 동시 반영. 전체731중718통과13skip/실패0·bootJar성공. 실제 JAR100예시 확인 후 tmp/runtime-b782/scrollfact.jar 반영, health200/계정행동일, launcher51102. API0, 실모델 품질 향상은 미검증. B725기술수정/B726의미오류 대기 구분 기록; 전체 과거 감사는 미완료. 직전 상태 재확인만으로 품질 진척으로 세지 않음. 목표active.

## B781: 실제 오답99개·영문26개 정비

[B781](../research/failure-lessons-b781-2026-12-06/README.md). source/bad실저장·good검토자작성 구분하여최근오답6추가(93→99). 영문26개title/why/boundary임시한국어완전번역. 모든source/bad/why/good/boundary직렬화본문포함검사강화. DiscordTimeOutFAQ는이후교육사용회귀. 과거README오류기록검토대기목록생성,자동B번호매칭은완전감사아님/전체과거오답수록미완료. API0,의미품질향상미검증. 전체731중718통과13skip/실패0·bootJar성공. 서버tmp/runtime-b781/scrollfact.jar에99예시패키징확인후반영,health200/계정전체행동일,launcher50043. 목표active.

## B780: 새 Discord 평가·정상 보완 응답 거절 버그 수정

[B780](../research/context-guard-b780-2026-12-06/README.md). linkRef단일형식수용되나Zotero HIGH출력한도/중간추론응답완성도정상연결1·미해결30,후보미채택. 새DiscordTimeOutFAQ HTML403→공식API body원형26문단,현재운영검토2HTTP200/26.802초. 반응금지↔기존반응참여예외정확,권한조건연결누락. 실제동일카드+대체메타데이터반복이전체보완거절원인임확인,정확한기존index·내용동일한경우만무시수정. 저장응답재생으로미검토6→0/카드동일,의미무누락성공아님. 전체730중717통과13skip/실패0·bootJar성공. 서버tmp/runtime-b780/scrollfact.jar,health200/계정전체행동일,launcher49203. 다음최근오답교육추가/영문번역과전체과거실패감사우선;연결연구후보운영미승격. 목표active.

## B779: 자기 연결 거부·대형 스키마는 제공자 복잡도 한계

[B779](../research/context-guard-b779-2026-12-06/README.md). B778조건31개새계약회귀1HTTP200/19.288초35007토큰,30후보자기연결거부/정상0 partial. 93예시누락없음. 자기출처제외anyOf/고정조건키schema두후보는각1HTTP400 provider_schema_complexity로답변없음;이형태추가호출금지. 연구옵션만보존/운영미반영. 다음허용조건-주장쌍참조방식등공통단순schema로제약표현검토. 새자료DiscordTimeOutFAQ검색만/원문수집미완료. 목표active/서버B776.

## B778: 조건은 수집되나 연결 없음 오판 — 부정 판정 비교 근거 추가

[B778](../research/context-guard-b778-2026-12-06/README.md). 기존inventory/linker/claimReview 전체93예시연결. Zotero회귀 조건31개수집(21.372초33549토큰)→정답미주입연결14.763초32703토큰,모두self_contained/연결0. 두요청200/예시누락0. 이후연구용 no_applicable_claim+consideredClaims 비교근거 계약추가:비교없음/자기·외부·변형인용은미해결. 후보실모델미검증,다음새계약회귀후미사용자료평가. 운영서버B776유지/목표active.

## B777: 93개 전달 검증 후에도 제한 연결 누락 재현

[B777 검증](../research/context-guard-b777-2026-12-06/README.md). 실제 systemInstruction에93개 누락0,검토/보완 모두확인. 같은Zotero20원문 회귀: 질문형43.067초/80935토큰 partial(보완반복),운영기본35.818초/37683토큰 완료표시지만6→9 WebDAV 개인용제한연결누락. 가능→의무문장도잔존. 두작업총4HTTP,품질통과아님/새자료평가아님. 다음제한→적용주장 역방향연결의 명시검토,기존inventory/linker재사용우선. 서버B776유지,목표active.

## B776: 필수 오답 예시 전송 누락 차단 (2026-12-06)

사용자 지적에 따라 품질 연구보다 요청 무결성 복구를 우선한다. 연구 시간 10시간 전에 마무리하라는 기한을 유지한다. ContextGuardReviewer의 검토/재검토에 기존 예시집이 전달되지 않았고 B773 댓글 묶기는 전용 지침만 사용했다. 이 요청들의 응답은 당시 설정의 관찰 기록으로 보존하되 **전체 오답 예시를 적용한 개선안의 효과를 판정하는 근거로 사용하지 않는다.** 기록을 소급 변경하거나 모델 자체의 실패로 일반화하지 않는다.

현재 예시 93개(기존67+최근26). 전체 연구 오답을 빠짐없이 수록했다는 최종 감사는 아직 완료되지 않았다. 최신 예시집 전체를 Context Guard 검토·재검토 및 댓글 읽기·묶기에 연결했다. FailureLessons는 마커 존재만으로 통과시키지 않고 현재 KO/EN 본문 전체와 단일 마커를 검사한다. Gemini 본문/구절/댓글/맥락 검토 호출은 callWithLessons에서 **직렬화된 실제 systemInstruction**을 전송 전에 검사한다. 빠짐·잘림·변조·중복이면 prompt_material_missing으로 HTTP 호출 전에 중단한다. 로그는 요청 SHA-256과 요청 ID 및 통과 상태만 남기며 키나 원문은 기록하지 않는다. QualityResearchRunner의 직접 호출도 검사하고 검증 해시를 원장에 남긴다. 예시 없는 기준선 실험을 다시 할 경우 암묵적으로 우회하지 말고 별도 명시적 실험 계약과 평가 제외 규칙부터 마련해야 한다.

검증 범위: 예시집 무결성은 판단 품질이나 기본 지침의 의미적 충분성을 보증하지 않는다. 모델 탐색용 단순 연결 점검은 분석 요청이 아니므로 예외다. 이 검사로 외부 API 품질이 개선됐다고 주장하지 않는다. 영문 신규26개 설명 번역과 전체 과거 오답 감사는 후속 작업이다. [검증 기록](../research/prompt-integrity-b776-2026-12-06.json): 전체724개 중711통과/13환경 의존 생략/실패0, bootJar 성공. HTTP 없는 누락 차단 회귀 통과. 서버 tmp/runtime-b776/scrollfact.jar 반영, health200, 계정 전체행 해시 동일, launcher46558. 외부 AI 호출0이며 의미 품질 향상은 아직 검증하지 않았다.


## 원문 해석 후보·새 사진 대화 실패 — B774 (2026-12-06)

목표active. [B774](../research/context-guard-b774-2026-12-06/README.md). 기존원문읽기+전체lessons에확신/이유/조건보완addon. SO회귀2HTTP503→200/20771토큰:원인추정줄지만and대신&추가/부자연스러운말남음. 새photo.SE92776질문답변8(API텍스트만,HTML403,DOM·이미지미검증)기존503→200/21704토큰. 후보첫2HTTP503→동일입력재개응답,6조건보존개선/3·4불확실성유지하나1보통속도정상조건→문제없을가능성변형·특수삼각대모드누락/7명시이유빈칸. 후보미채택·운영코드변경없음·서버B773유지. 총8HTTP/알려진64873토큰(503미보고). 다음기존CommentPositionsResearch(대상별입장+이유참조)활용해한댓글한입장압축의조건손실검증,새스키마중복제작금지. 전체목표미완료.

## 새 Stack Overflow 평가·분류 지침 운영 적용 — B773 (2026-12-06)

목표active. [B773](../research/context-guard-b773-2026-12-06/README.md). 새질문4740419+답변7개;HTML403→공식StackExchangeAPI withbody,has_morefalse. 텍스트의미평가이며실제DOM검증아님(API selector). 운영2HTTP200/6.514초40271토큰:가독성1·5병합적절,설명4+권고6혼합/원문I believe확신소실·7원인추가. 변경없는B772cluster후보같은읽기재사용1HTTP200/2.569초3577토큰:1·5병합유지/4·6분리/3·7분리. 총43848토큰. 후보prompts/perspective-clustering.en.txt로운영분류만적용,첫읽기는기존전체FailureLessons유지,분류는전용지침만. 통합시이전별칭/대상/허용→의무금지명시보존문장추가(실호출과바이트동일주장금지). 스키마·인용/이유/배정·재시도불변. 의미전체완료아님:첫읽기이유/확신오류·후보제목강도남음. 전체720개 중707통과/13환경의존제외,bootJar성공. 서버tmp/runtime-b773/scrollfact.jar 반영,health200/계정전체행해시동일,launcher44181. 다음원문읽기에서추측·조건·이유정확성보완및새자료계속.

## 댓글 연구 입력 복구·관점 합침 비교 — B772 (2026-12-06)

목표active. [B772](../research/context-guard-b772-2026-12-06/README.md). B771정정: 운영Original은본문ContextGuard/댓글Perspective별도이며본문검토제외자체는댓글누락증거아님. 실제연구QualityRunner는별도comments배열무시. ResearchPassages 통합/분리양식결합·동일중복통합/상충ID거부·회귀2/본문댓글수별도원장. 같은포럼 운영댓글분석첫실행2HTTP200/8.356초45142토큰:12댓글전부인용복원,그러나반대입장8·9·10·11·12를공방그룹으로합침/요청6과응답7도합침/이유과잉인과남음. 기존읽기재사용영문간결cluster후보1HTTP200/3.253초6234토큰,11그룹·반대입장/요청응답분리(10·12병합). 첫읽기오류잔존/과분할검증필요/후보미승격. 총3HTTP51376토큰. 다음다른플랫폼미사용대화평가필요. 서버B771유지,코드변경연구도구만.

## 포럼 댓글 수집 복구·검토 범위 오류 — B771 (2026-12-06)

목표active. [B771](../research/context-guard-b771-2026-12-06/README.md). 기존NASA wholeParagraphAnchor 혼합길이계약 1HTTP200/15.617초/12555토큰,5→6 LHS1140b 조건카드 적절; 긴문단anchor 자체선택미검증. 새Zotero포럼 최초본문7/댓글0실패. ForumMarkup 도메인무관 Vanilla 명시계층/유일주게시글/댓글작성자 연결,인용·숨김·임의Message차단. 수정후본문3/댓글12/Chrome15모두원문일치. 회귀2추가,전체718/705pass13skip·bootJar. 운영검토실험503→200/6.875초/4316토큰했으나 ContextGuard는body만전송하여댓글12개빠짐: 카드0completed를댓글품질성공으로세지않음. 다음댓글관점분석운영경로·플랫폼별검토범위확인필요. 서버tmp/runtime-b771반영,계정DB해시검증 deployment.json. 연구옵션기본비활성. 최초실패/후회귀/범위잘못된AI실험구분. 총3HTTP16871토큰. 전체목표미완료.

## 문단 anchor 후보·새 CERN 평가 — B770 (2026-12-06)

목표active. [B770](../research/context-guard-b770-2026-12-06/README.md). wholeParagraphAnchor 기본비활성옵션:≤1200 UTF16 anchor sourceId만→원문전체,긴문단기존part범위(임의자르기없음),related/질문근거기존주소. request/restore/partial/repair/GroqReplay·prepare연결,테스트3. Zotero동일Groq시도HTTP413 TPM8000/request16223 0.358초/생성없음·재시도안함. 새CERN ALPHA2023 처음22구간/Chrome22일치,뉴스목록·태그혼입남음. Gemini기본지침+wholeAnchor1HTTP200/18.721초/13565토큰,6전체→12정밀도20%g카드1 적절구체화,다른20%출구비율/미래계획/타실험혼동카드없음(모든의미검증성공증거아님). 이미정밀도명시되어필수경고는아님. 전체716/703pass13skip·bootJar. 긴문단혼합anyOf실호출·Zotero회귀비교미검증,서버B768유지미배포. 다음범위·의미분리검증계속. tmp/context-guard-b770/fresh원본·사전체크·응답보존.

## 질문·근거 후보 및 Gemini/Groq 비교 — B769 (2026-12-06)

목표active. [B769](../research/context-guard-b769-2026-12-06/README.md). ContextQuestionReview 연구옵션(question/answer/answerScope/answerEvidence파트주소)·원문주소/외부ID일치/local↔outgoing카드모순검증. 기본비활성 withQuestionReview/runner questionReview. GroqReplay case.questionReview동일검증. Zotero회귀Gemini1HTTP200/15.604초/12692토큰/카드0: 조건읽지만쉬운회상질문으로local판정. 동일요청Groq120bmedium1HTTP200/20.762초/16146토큰/6카드:6→9의도맞으나anchorpart0은다른주장(허용문장은part1),6·9local판정과outgoing카드충돌/일반절차과잉연결·내부ID·평어. 총2호출28838토큰,채택안함. 모순검증재생partial6·9/카드2(품질통과아님). 전체713/700pass13skip·bootJar. 서버B768유지미배포. 다음문단ID·문단내인용범위·의미관계오류분리,anchor선택단순화후새자료평가. tmp/context-guard-b769실호출·재생보존.

## 실호출 교체 검증·새 Zotero 실패·서버 반영 — B768 (2026-12-06)

목표active. [B768](../research/context-guard-b768-2026-12-06/README.md). 기존캡처초기응답→현재운영보완request 실호출1HTTP200/14.491초/15930토큰,교체index0·1정상/중복없음. 빠진조건실제추가안해partial4·5유지(의미성공아님). 새Zotero sync 최초20구간/Chrome20일치,운영기본1HTTP200/15.263초/11984토큰,21reviewed지만카드0·WebDAV개인범위/파일별도설정연결누락. 총2호출27914토큰,후보기본비활성. B766목록items·B767명시교체를검증빌드로서버반영 tmp/runtime-b768/scrollfact.jar,launcher40326,health200,계정DB전체행해시불변(deployment.json). 동일전체708/695pass13skip. 다음질문답변+근거연결후보로조건독해와관계부정분리,새자료평가계속. 원본/사전체크/응답tmp/context-guard-b768/fresh.

## 지침 비교 실패·명시적 보완 카드 교체 — B767 (2026-12-06)

목표active. [B767](../research/context-guard-b767-2026-12-06/README.md). Nextcloud회귀동일입력기본items-only 2HTTP/45.633초/37070토큰 partial; 간결readingPathReview후보2HTTP/45.799초/34322토큰 completed이나복원경계누락·반복설명·보완전후중복. 총4HTTP200/71392토큰,후보기본비활성(의미개선실패). 운영repair요청replacesDecisionIndex(-1새카드/이전decision인덱스)추가,동일kind/anchor·기존모든related인용포함/유효인덱스·중복교체검증후명시교체,별도카드보존. 기존실패트랜잭션유지. 3테스트추가(후보격리1/교체2),전체708/695pass13skip·bootJar. 캡처응답에인덱스수동주입오프라인재생5→3,모델인덱스생성아직미검증. API인수인계items설명갱신. 서버B765유지·미배포. 다음실호출repair계약검증/새자료와회귀분리/의미누락해결계속. tmp/context-guard-b767에baseline프롬프트·모든실호출·오프라인재생보존.

## 새 Nextcloud 평가·목록 항목 보존 — B766 (2026-12-06)

목표 active. [B766](../research/context-guard-b766-2026-12-06/README.md). 새 deleted_file_management 실제33구간 Chrome33일치. 운영HIGH 1HTTP200/17.342초/13756토큰,34reviewed지만카드0: 복원-영구삭제/용량정리-최소보관기간 연결누락. 사전6체크는정답카드6개아님(정상절차·이미default인규칙도포함),0/6수치화금지. SourceList.items 선택필드로같은li의여러문단경계보존·중첩분리·투영·구JSON호환. 전체705/692pass13skip·bootJar. 실문서33원문IDselector동일/14,15와16,17항목분리. 구조개선만이며AI개선아직미검증,서버B765유지·미배포. 다음조건관계누락계속보완/새자료분리평가. 원본tmp/context-guard-b766,회귀tmp/context-guard-b766-regression.

## 별표 주석 연결·서버 반영 — B765 (2026-12-06)

목표active. [B765](../research/context-guard-b765-2026-12-06/README.md). SourceReferenceContext지역목록별표주석연결/유일기호·경계·숨김·댓글·강조·중복검증,회귀2. 전체704/691pass13skip·bootJar. Proton87본문동일,19→23/20→24읽기경로추가. 운영실호출2HTTP200/32.730초/36559토큰,편집자권한누락복구·목차중복없음;나가기주의여전히누락/단일회귀·여러변경효과분리안됨/품질미완료. 수집층수정서버반영:tmp/runtime-b765/scrollfact.jar,launcher38827,server.log,health200/profile해시불변. 연구옵션기본비활성. 다음새자료주석오연결평가및동작결과조건누락보완.

## 제목 이동 목록 판별 — B764 (2026-12-06)

목표active. [B764](../research/context-guard-b764-2026-12-06/README.md). NavigationChrome순수내부링크목록→유일실제제목/동일텍스트일때만목차제외,설명/근거/참고문헌/중복ID보존회귀2추가. Proton95→87,제외8하위목차/Chrome87일치/이미지22유지. 상위목차는텍스트불일치·없는fragment때문에남음/중복안내완전해결아님. AI0/서버B755미배포. 별표참조·목차잔여·의미누락계속해결필요.

## Proton 첫 운영 의미평가 — B763 (2026-12-06)

목표 active. [B763](../research/context-guard-b763-2026-12-06/README.md). 실제95구간+제목 운영Reviewer첫의미평가(추출은B762회귀).2HTTP200/40.072초/43016토큰.3카드:27→31앨범대상,33→34사진플랫폼타당,3→31목차중복.28→32Editor별표권한및나가기75/79/82→76주의누락.96reviewed/completed이지만품질미통과.100명/100장오연결없음은관련안내미생성이라성공증거아님. SourceReferenceContext현재fragment만지원·텍스트별표없음,context빈필드생략정상. 다음주석/목차구조보강및새자료분리평가. 서버B755/코드변경없음/전체미완료.

## 이미지 수집 전체거부 수정 — B762 (2026-12-06)

목표 active. [B762](../research/context-guard-b762-2026-12-06/README.md). HtmlParser 이미지20상한제거/전체URL·설명보존,25그림마지막캡션·문장·선택자회귀1개. 실제Proton 이미지22/본문95추출·Chrome95일치. 하단연락처5혼입남음/무조건article축소안함. AnalysisService 기존이미지별실패/전체12MB예산상태유지,AI이미지분할신규구현아님. AI0/서버B755미배포/전체미완료.

## Groq 비교·새 Proton 추출 실패 — B761 (2026-12-06)

목표 active. [B761](../research/context-guard-b761-2026-12-06/README.md). 기존동일10쌍 Groq gpt-oss120b medium1HTTP200/11.532초/12045토큰. p4누락회복하나p2반대조작/p3세포돌기/p6대사오연결. p5타출처범위인용,p10관찰충돌미검토. 모델교체미채택. 새로운Proton drive-album-share-manage 실제HTML첫추출too_many_images(20상한),main95구간하단연락처혼입,AI0/매핑미실행. tmp/context-guard-b761/fresh/원본·해시·오류보존. 다음본문영역/이미지많은문서전체거부개선,동일결과·방향관계검증. 서버B755/코드변경없음/전체미완료.

## 범위 판정 모순 검증 — B760 (2026-12-06)

목표 active. [B760](../research/context-guard-b760-2026-12-06/README.md). PairProbe.scopePairEvidence 범위차원/양쪽인용/긍정충돌검증·회귀2개. 동일40쌍1회MAX_TOKENS실패,자동첫10쌍1회10응답중7개범위긍정↔최종부정충돌미검토. p4범위인용맞지만p10탐색라벨등범위오판도있어강제긍정변환금지. 총2HTTP200/33572토큰,24.328·7.910초,503없음. 품질미통과/연구옵션만/서버B755. 다음동일작은입력다른무료모델비교로모델·계약문제분리후새글평가. 전체미완료.

## 조건 수집·관계 판정 실패 분리 — B759 (2026-12-06)

목표 active. [B759](../research/context-guard-b759-2026-12-06/README.md). 기존ScienceDaily 전체조건수집10후보9출처→자동360쌍/9묶음. 첫40쌍만실호출,전부no_dependency. 제목→늙은쥐실험p4가후보/관찰에는있으나조건관계아니라며거부: 탐색아닌관계의미판정실패. 합산partial/40검토320미검토/링크0. 2HTTP200/26831토큰/수집10.741초·관계19.040초. 무익한나머지8묶음미호출. 다음 scope를조건문으로좁히는판정계약개선,다른대상/조작오연결방지와새자료평가별도. 코드변경없음/서버B755/전체미완료.

## 동일출처 검토근거 후보 미채택 — B758 (2026-12-06)

목표 active. [B758](../research/context-guard-b758-2026-12-06/README.md). ContextInspectionEvidence basis/claimQuote/localScopeQuote 후보·동일출처/필드/판정검증, 실패uncertain 및기존보완연결. Reviewer.withInspectionEvidence 연구옵션/runner설정/회귀3개. ScienceDaily기존회귀실호출1HTTP200/23.888초/18069토큰: 정확인용은제출하나제목·캡션을independent로분류,카드0·범위누락동일. 의미개선실패/기본미활성/서버B755유지. 더긴지침반복대신기존조건후보·관계비교도구의운영결합과비용·오연결문제를검토할것. 전체미완료.

## 운영 실호출 의미 누락 확인 — B757 (2026-12-06)

목표 active. [B757](../research/context-guard-b757-2026-12-06/README.md). 검증된 추천피드 뒤 순수링크제외·설명/근거/참고문헌보존 테스트보강. ScienceDaily40구간/핵심14보존/Chrome40일치. 운영 ContextGuardReviewer 실제호출+지침후보 비교2HTTP200/25101토큰,각12.023·17.432초. 둘다카드0/형식completed이나 제목·사진설명의쥐실험범위 누락. 후보는제목에없는범위를self_contained이유로끌어옴. 효과없어프롬프트원복·후보tmp보존. 자료는B756이후회귀로분류. 다음 self_contained의동일출처주장·제한인용검증 구현검토;모델자기보고를의미완료로간주금지. 서버B755유지/전체미완료.

## 미사용 기사 수집 오염 발견 — B756 (2026-12-06)

목표 active. [B756](../research/context-guard-b756-2026-12-06/README.md). 첫 ScienceDaily 기사 실제 추출72개에 추천목록 혼입 발견. NavigationChrome 범용 날짜·제목·요약 반복쌍/순수 nav 링크 제외, 회귀2개 추가. 수정 후44개/핵심14구간 보존/Chrome44매핑 일치. 말미 추천링크 남아 수집 품질 미통과. 전체694개(681pass13skip),bootJar. AI0회/운영검토 실호출 미실행, 서버B755 유지·미배포. 최초실패와 수정후회귀 분리. 다음 잔여 혼입 처리 후 실제 ContextGuardReviewer 및 새 사이트 평가.

## 운영 참조 오류 격리·보완 보존 — B755 (2026-12-06)

목표 active/progress. [B755](../research/context-guard-b755-2026-12-06/README.md). 실제 ContextGuardReviewer 첫검토에 restorePartial 적용: 유효카드보존/실패카드제거/관련출처미검토·거부수·partial유지,알수없는출처는전체미검토. 실패출처를보완대상에합치고실패메타데이터전송. 보완은엄격한트랜잭션유지,503실패시첫검토유효안내보존. 회귀3개(모의HTTP공통호출기포함),외부AI0회. 전체692/679pass13skip·bootJar. B755서버배포/HTTP200/profile해시불변,launcher34852,tmp/runtime-b755/server.log. 연구PairProbe전체미승격/새글의미평가아님/전체미완료.

## 참조 복원 재사용·운영 입력 개선 — B754 (2026-12-06)

목표 active/progress. [B754](../research/context-guard-b754-2026-12-06/README.md). 연구PairProbe referencedPairEvidence: A/B고정출처의구간번호→공통restoreQuote정확복원,검증인용합산보존,회귀3추가. 기존RTD10쌍첫호출은글자위치를번호로오해해10미검토. 모델입력에서start/end제거(index/text만),내부위치유지 후 같은지침/schema재호출10복원·미검토0. 의미상p7예외표현과함은남음. 2HTTP14653토큰/503없음. 공통운영quoteParts도주소만제공하도록반영하여B754서버재시작/health200/profile해시불변. launcher34235,tmp/runtime-b754/server.log. 연구판정전체미승격. 전체689/676pass13skip·bootJar. 원문참조개선과의미품질구분/전체미완료.

## 미사용 Read the Docs·인용 오류 개별 격리 — B753 (2026-12-06)

목표 active/progress. [B753](../research/context-guard-b753-2026-12-06/README.md). B752고정 새 hiding-a-version 문서: 실제제목/본문5 Chrome5일치,조건3/자동10쌍. 캡션장식 U+F0C1을 두인용에서잘못복사하여 최초전체검증실패. PairProbe 인용·관찰오류를 관계별 rejectedEvidence/미검토격리로변경·회귀1추가,동일응답재생partial/p5,p6미검토/p7제안. p7관련맥락타당하지만이미A에온라인유지명시되어예외표현은과함; 엉뚱한연결/비공개왜곡은아님. 다른메뉴/비활성화혼동없음. 2HTTP9189토큰/503없음;새자료후오프라인수정은회귀로구분. 서비스B737유지/미승격/전체미완료.

## 조건 문단 문장별 검토 — B752 (2026-12-06)

목표 active/progress. [B752](../research/context-guard-b752-2026-12-06/README.md). PairProbe statementPairEvidence: B원문 무손실 구간ID/효과/판정, 누락·불확실·최종불일치 미검토 유지, PairCoverage가 미검토 긍정 게시차단, 회귀4개. 기존Syncthing19쌍1HTTP12947토큰15.010초/p82,p83모두연결·관찰미응답0. p83는되돌리기시충돌복사삭제근거; 클러스터승리만으로모든수정유실이라고본이전평가교정(복사본보존구분). 단일관측/품질완료아님/비용지연증가. 새Discord forwarding 검색·조회했으나 원본HTML403, DOM/AI미평가로기록. 운영B737유지. 다음 후보고정새원문평가 및 의미/관찰누락분리. 전체미완료.

## 판정 근거 인용과 상태·효과 관찰 — B751 (2026-12-06)

목표 active/progress. [B751](../research/context-guard-b751-2026-12-06/README.md). 연구 PairProbe groundedPairEvidence 옵션: A/B정확인용·관찰을 verdict앞에 생성, 출처별포함/길이/빈값/관찰누락검증,회귀3개. 동일 Syncthing19쌍1HTTP8136토큰8.819초. p82되돌리기 예외복구, p83충돌처리 예외누락유지: 핵심 클러스터버전승리 문장 선택안됨. 인용존재통과는선택완전성·판정정확성아님. 출력/지침함께변경/단일관측/신규자료아님/품질미통과/운영B737유지. 다음 문단명제선택과관찰-판정일관성검토 필요. 전체미완료.

## 상태 종료 조건 지침 비교 — B750 (2026-12-06)

목표 active/progress. [B750](../research/context-guard-b750-2026-12-06/README.md). PairProbe 지침: 다른 동작명도 동일 상태 종료 조건일 수 있음을 예약 유지/취소 예시로 추가. 동일 Chrome40/Syncthing19쌍, 원문/schema고정. Chrome 기존 오연결 감소·p84유지지만 쿠키 허용정책→보관기간 p83 오연결. Syncthing p82/p83 예외 여전히 누락/제안0. 2HTTP16877토큰/503없음. 신규 자료 평가 아님/품질 미통과/운영B737 유지. 다음 지침 추가 반복 대신 실제 인용에 근거한 상태·효과 판정을 먼저 받는 계약과 검증 도입 검토. 전체 미완료.

## 조건·조작 구분과 미사용 문서 평가 — B749 (2026-12-06)

목표 active/progress. [B749](../research/context-guard-b749-2026-12-06/README.md). 연구 PairProbe 지침에 범용 보증/문의 대비와 동작 방향 구분 추가. 기존 Chrome 단축키 오연결은 줄었으나 범위 혼동 남음. 지침 고정 후 최초 Syncthing Folder Types: 본문11 브라우저11일치, 조건9/자동99쌍 전부응답/제안3. 모드 전이는 없으나 로컬변경 보존의 되돌리기·원격충돌 예외(p82/p83)를 놓침. 수집도 section-8 제한 대신 용도 선택, section-9 장치 관찰 차이 누락. 의미품질 실패/서비스 미승격/운영B737 유지. 6HTTP(503 1회 포함), 보고35147토큰+실패미상. 전체678/665pass13skip·bootJar. 다음 단순 실행 절차와 동일 상태를 종료하는 조건을 구분하여 회귀 후 새 자료 평가. 전체 미완료.

## 자동 조합 원문 인접 배치 — B748 (2026-12-06)

목표 active/progress. [B748](../research/context-guard-b748-2026-12-06/README.md). 연구 PairProbe inlinePairSources 옵션: 검증원문에서 A/B텍스트·headingPath만쌍옆추가/원문전체보존/기본ID경로유지,회귀1개. B747자동묶음3의40쌍고정·지침/schema불변확인. 1HTTP9432토큰:긍정0→6/세션종료관계p84복구지만p81/82데이터삭제←새창열기단축키오연결,실행방법부연도조건으로연결. 단일관측/품질성공아님/전체재호출안함/운영B737유지. 다음 실행방법부연과의미제한조건 구분지침을고정입력에서비교하고새미사용글평가. 전체미완료.

## 자동 관계 후보·전체 검토 — B747 (2026-12-06)

목표 active/progress. [B747](../research/context-guard-b747-2026-12-06/README.md). 연구 PairCoverage: 조건출처×다른원문 전조합/자기출처만제외/동일출처조건묶기·candidateIds보존/자동manifest·묶음·합산(변조/중복거부·누락쌍보존),회귀3개. Chrome기존회귀351쌍9묶음/9HTTP41912토큰/응답351이나 긍정0·알려진조건3개놓침. 수동5쌍모두자동후보에포함되어 검색누락과판정실패분리됨. 의미품질실패/비용지연증가/운영B737유지. 다음 자동묶음하나고정 후 A/B원문을쌍옆에배치해 ID조회부담과판정문제를분리하고 이후새미사용평가. 전체미완료.

## 간결한 관계 판정 진단 — B746 (2026-12-06)

목표 active/progress. [B746](../research/context-guard-b746-2026-12-06/README.md). 연구 PairProbe/계약 context-pair-probe 추가: 전체원문+수동선정쌍에 관계유형·이유만, 정답누설차단/ID·중복·누락 검증/항상진단범위표시. Chrome수동5쌍 Gemini/Groq각4/5(서로다른오류), 반복누락 세션종료관계는 둘다찾음. 탐색+출력복잡도 분리근거이나 두요인동시변경이라 기여도분리안됨/전체성능아님. Gemini503후한정재시도성공,Groq정상JSON;총3HTTP6326알려진토큰+503미상. 운영B737유지. 다음 자동후보쌍생성+작은판정연결하여 검색누락/관계오판 분리하고새미사용평가. 전체미완료.

## 무료 모델 동일입력 비교·형식 실패 — B745 (2026-12-06)

목표 active/progress. [B745](../research/context-guard-b745-2026-12-06/README.md). 기존Chrome동일원문/지침/schema: Groq gpt-oss-120b1차HTTP200/8194토큰이나JsonParseException, Gemini7136토큰/제안0·대상14거부. 최종답변만안전보존·파싱위치·미검토지표연구도구보강 후 Groq진단1회HTTP400 json_validate_failed/토큰미상. 총3HTTP/알려진15330토큰+미상. 모델우열판단불가/추가호출중지/운영B737유지. 다음 작은동일입력·간결한판정계약으로 내용판단과출력형식영향분리 필요. 전체미완료.

## 원문 전체 보존 묶음 검토 — B744 (2026-12-06)

목표 active/progress. [B744](../research/context-guard-b744-2026-12-06/README.md). 연구 requestedSourceIds/batches/merge 및 준비·합산도구 추가, 원문전체유지/범위외응답·중복묶음·입력변조 거부/누락원문보존 회귀2개. Chrome본문27+제목1=28,9개씩4묶음. 실행계획3묶음 실수로 누락1을 합산검사에서 잡고 마지막묶음처리. 총4HTTP18867토큰/최종제안0·자기연결7거부·후보14미연결. 미응답원문0과 의미누락0은별개. 품질개선채택안함/도구만보존/운영B737유지. 전체670/657pass13skip·bootJar. 다음 동일입력·계약으로 다른무료모델 제한비교 후 새미사용글평가. 전체미완료.

## 대상별 허용 목록 후보 기각 — B743 (2026-12-06)

목표 active/progress. [B743](../research/context-guard-b743-2026-12-06/README.md). 대상마다 자기출처 제외 eligibleCandidateIds를 붙인 후보는 기존Chrome1HTTP5311ms8651토큰에서 자기연결12→0이나 제안4→0/누락복구없음, 입력3155→6767 증가. 후보 기각, 연구코드 B742 해시까지 정확히복원/실험코드문서보존. 운영B737변경없음. 다음 소규모 주장·조건쌍 검토로 판단단위를 줄여 비교하되 전체범위검토와 의미품질을 분리하고 새자료평가 지속. 전체미완료.

## 주장별 조건 검토 — B742 (2026-12-06)

목표 active/progress. [B742](../research/context-guard-b742-2026-12-06/README.md). 연구 ConditionClaimReview/계약 context-condition-claim-review 추가: 각 원문 대상에 전체조건 비교, 문단 검토누락 unreviewedClaimSourceIds 분리, no_link→자체완결 자동확정 금지, 기존 인용·대상격리 재사용. 회귀6개 추가/전체 backend:test·bootJar 성공.

기존 실패 Chrome1HTTP11.030초7909토큰: 검토27, 제안4(저장범위에 북마크 유지 등), 자기연결12거부, 미연결후보14. 모든창종료→세션종료후삭제 연결은 여전히누락, 일부 단순부연. 연구미승격/운영B737유지. 다음 입력에서 대상별 자기출처 제외 조건후보를 명시하는 구조를 검증하고 또다른미사용글 평가 필요. 전체미완료.

## 자체 완결 지침·새 Chrome 글 누락 — B741 (2026-12-06)

목표 active/progress. [B741](../research/context-guard-b741-2026-12-06/README.md). 일반 예약/복구/안내 예시로 자체완결과 다른 주장 연결을 설명하고 한국어 대상·시점·범위 지침 보강. Pages 회귀1HTTP4400토큰: 자기연결6제거/연결6·자체완결1, 일부 단순 부연·범위 설명 부정확 남음.

고정 후보 새 Chrome 시크릿 도움말27구간/Chrome전부일치. 브라우저 검사 fixture charset누락으로 문자깨짐7건 수정(운영버그로 세지 않음). 조건수집1HTTP4488토큰14개, 연결1HTTP4480토큰 모두self_contained/연결0. 모든창종료→세션종료후삭제 등 필요한 관계 누락. unlinked0은 의미상누락0 아님. 총3호출13368토큰, 전체662/649pass13skip·bootJar. 운영B737/연구미승격. 다음 자체완결 전 실제 다른대상 검토를 구조화하고 또 다른미사용글 평가. 전체미완료.

## 조건별 연결 검토·오류 격리 — B740 (2026-12-06)

목표 active/progress. [B740](../research/context-guard-b740-2026-12-06/README.md). 연구 ConditionLinker 추가: 후보ID별 linked/self_contained/unresolved, 누락 보존, 원문 인용/대상 검증 재사용. 잘못된 대상은 후보별 rejectedTargets로 격리하고 정상 형제 연결은 보존하되 해당 후보는 미해결 유지. 새 회귀7개.

기존 Pages 회귀1HTTP200/3.615초/3813토큰: 연결1개 개선이나 자기연결6개로 최초 검증실패. 저장응답 재검증(추가호출0) 후 proposed1/rejected6/unlinked6. 대상 설명·역할 품질 부족으로 연구 미승격, 운영B737유지. 전체 backend:test/bootJar 성공. 다음 연결 품질 보완 후 후보 고정·새 미사용 출처평가 필요. 전체 목표 미완료.

## 원문 조건 수집 분리 — B739 (2026-12-06)

목표 active/progress. [B739](../research/context-guard-b739-2026-12-06/README.md). 연구 ConditionInventory 추가: 출처 내부 조건을 대상연결 판단 없이 exact quote로 수집, found/none/uncertain, 출처누락과 불확실 보존, 후보 전부 unlinkedCandidateIds 유지. 계약 context-condition-inventory, 준비 conditionInventory:true, 공통연구/리플레이 연결, 회귀5개.

기존 Pages 실패회귀1HTTP3994ms3464토큰/STOP: 요금제·공개범위 등 후보7개 수집/인용일치, 전부 미연결 유지. 단일 회귀의 수집개선이며 완전성·연결품질 증거 아님. tmp/context-guard-b739/link-stage-input.json 원문+raw conditionInventory 보존. 다음 후보ID별 실제대상/자체완결/미해결을 판정하는 연결단계 구현 필요(아직미구현), 통합후 새 미사용 출처평가. 운영B737유지/연구미승격/전체미완료.

## 대상 인용 보강·새 Pages 조건 수집 실패 — B738 (2026-12-06)

목표 active/progress. [B738](../research/context-guard-b738-2026-12-06/README.md). 연구 QualificationAudit claimQuote/claimRole 추가: 원문 연속구절 검증, navigation/uncertain 보류·양끝미검토. Cards 선택인용 그대로 전달. 회귀3개. Dropbox 기존회귀1HTTP14089ms12903토큰: 잘못된 안내anchor9→실제설명11/명령15 개선, 다른OS·해제명령 적용누락남음.

새 support.mozilla 문서는 Client Challenge라 평가제외/AI0. 새 docs.github.com Pages 소개22구간/표1/Chrome22일치. 고정 후보 첫 평가1HTTP6609ms4904토큰: 모두none/연결0, 요금제·공개범위조건2→호스팅설명1 연결누락. 총2호출17807토큰. 운영B737유지/연구미승격. 다음 출처내부 조건후보 수집을 대상연결과 분리해, 연결못찾음을 조건없음으로 기록하지 않는 구조 필요. 전체미완료.

## 새 Dropbox 글 SVG 오연결 수정·첫 의미 평가 — B737 (2026-12-06)

목표 active/progress. [B737](../research/context-guard-b737-2026-12-06/README.md). 의미 후보 B736 고정, 새 help.dropbox.com/sync/ignored-files 첫 평가. 최초116구간 중 SVG title 아이콘6개가 Chrome 연결 실패. HtmlParser SVG 내부 title/desc/metadata 제외(경계 생성 안함), 일반 본문·figcaption 보존 회귀2추가. 110구간 전부 Chrome 일치, 기존9사이트 passage/comment 완전 동일. 전체647/634pass/13skip/bootJar.

고정 의미 감사1HTTP15.887초13797토큰: 조건2개 발견했지만 모두 실제 주장 아닌 지침 안내 section9에 연결, 위치 수정 조건의 무시 해제 적용도 미표시. 같은 문단에서 완결된 병합 조건은 별도 연결 부재를 오류로 세지 않음. 도움말·커뮤니티 링크 잡음 남음. 연구미승격, 다음 실제 주장 후보와 적용 대상 여러 개 연결 검토. 운영B737에 SVG수집 수정만 배포, launcher26964/tmp/runtime-b737/server.log, health200/profile전행해시불변. 설치확장E2E미검사/전체목표미완료.

## 방법 적용 범위·제목 배치 비교 — B736 (2026-12-06)

목표 active/progress. [B736](../research/context-guard-b736-2026-12-06/README.md). 연구 QualificationAudit에 claimAction/qualifierAction/applicability 추가. different_action/uncertain은 heldLinks로 보류하고 양끝 미검토 유지, 카드변환도 보존. 각 원문 옆 headingPath 배치 추가. 신규 회귀3개. Proton 기존 실패 회귀 첫 호출은 연결3/미검토14이나 복구문구52→이메일절30 오연결과 claimAction 데이터유지 추가 왜곡. 제목 인접 배치 두 번째는 모두none/연결0으로 유용성·누락 개선 입증 못함. 총2HTTP19891토큰, 연구미승격/운영B735유지. 다음은 일반 주장과 명시 조건이 떨어진 자료에서 올바른 연결 유지와 다른 행위 배제 동시검증. 전체 목표 미완료.

## 새 Proton 문서 캡션 복구·오연결 — B735 (2026-12-06)

목표 active/progress. [B735](../research/context-guard-b735-2026-12-06/README.md). B734 고정 문구 감사자 합성 익명 대조는 오류4 검출/정상4 유지(1HTTP4854토큰), 일반화 증거 아님. 새 Proton 도움말 첫 추출에서 figure/figcaption 제외로 조건 캡션9개 누락 발견. HtmlParser·sourceSegments 함께 수정, 회귀2추가. 77→86구간/삭제0, Chrome86일치. 기존9사이트 삭제0/댓글불변, NASA캡션3추가/Chrome19일치. 전체642/629pass/13skip/bootJar, 프론트lint/build/extension통과.

고정 역방향 의미 감사자 첫 Proton 입력1HTTP13006ms10834토큰: 86검토/미검토0이나 연결1개가 이메일·SMS 제한→복구문구 방법으로 오연결. 연구미승격. 이 문서는 이제 회귀, 다음 행위·방법 동일성/대비와 제한 구분 개선 후 또 다른 미사용 글 평가 필요. 총2호출15688토큰. 운영B735로 캡션수집 수정 배포, launcher26014/tmp/runtime-b735/server.log, health200/profile전체해시불변. 확장 새dist 재로드 필요. 설치확장E2E는 미검사. 목표 미완료.

## 문구별 감사 대조 실패 — B734 (2026-12-06)

목표 active/progress. [B734](../research/context-guard-b734-2026-12-06/README.md). 연구ClaimAudit 제목/설명/범위각fieldId,후보의미·원문의미·반례분리,필드/근거/판정모순검증. 같은인용다른문구개별허용/cardId중복금지,5회귀. PEP541오류2+조건복원2익명대조1HTTP10.365초11945토큰/STOP. 여전히모두통과,누락조건차이를적고도supported→효과입증실패. 운영B730/연구미승격. 합성4종8문구diagnostic-case미호출,다음순서ID익명화후기초논리와복잡문맥영향구분필요(실제새출처평가대체불가).

## 독립 감사 연결·거짓 통과 — B733 (2026-12-06)

목표 active/progress. [B733](../research/context-guard-b733-2026-12-06/README.md). 연구QualificationCards 역방향→원문전체인용+원래설명보존→CardAudit,탈락/한도초과/원래미검토보존,후보0호출불필요.5회귀,전체635/622pass/13skip/bootJar. 고정감사자에B732후보4개1HTTP2.783초7833토큰/STOP. 알려진의사반대조건누락오류2개를포함4개모두faithful,검출0. 원문조건을reason에서복원하며실제후보오류를못봄. 저장결과파이프라인재현도accepted4/미검토0→품질완료증거아님. 자동게시안전장치로신뢰불가. contrast-case(오류2+조건복원2)저장/미호출,다음후보실제서술감사개선필요. 운영B730그대로.

## 역방향 적용 조건 감사 — B732 (2026-12-06)

목표 active/progress. [B732](../research/context-guard-b732-2026-12-06/README.md). 연구ContextGuardQualificationAudit: 전체원문각ID qualifies/none/uncertain,영향받는claim+대상/시점/범위/관계,제안4개연결과미검토분리. 자기/없는/중복연결·불완전관계거부,repairTargets연결양끝합침. request준비/replay/공통연구러너연결,5회귀추가. PEP541기존회귀1HTTP16.345초13920토큰/STOP.108→67/75회복,73→67/75는의사반대조건삭제로금지과장.61→63연락기간관계누락/none반복문구/관계영어. 의미품질미통과,운영B730유지. 아직최종카드생성연결·의미검증·새출처평가필요.

## MEDIUM 비교·대상 밖 목록 설명 보존 — B731 (2026-12-06)

목표 active/progress. [B731](../research/context-guard-b731-2026-12-06/README.md). PEP541보완 동일요청 thinkingLevel만MEDIUM,1HTTP20022.227초/STOP/33473토큰. 연구captured경로HIGH강제덮어쓰기수정(기본HIGH유지),운영강도그대로.4카드생성했지만53행/52대상 section-68충돌중복. 대상밖listreason번역때문에전체거부되는부분수정: 관계/적용대상불변이면기존receipt그대로보존,판정변경거부. 저장실응답재생은repair_source중복거부로정상방어. 의미상대안누락/통계미사용→통계확인약화/포크부적절→불가왜곡/재량예외누락남음. 연구후보미승격/운영B730. 다음역방향조건판정분리필요.

## 보완 스키마 복잡성 수정·B730 반영 (2026-12-06)

목표 active/progress. [B730](../research/context-guard-b730-2026-12-06/README.md). 동일PEP541보완400재현으로provider_schema_complexity확인. 안전분류/지원안내 추가. Reviewer inspections minItems/maxItems만 제거,대상enum·서버정확집합검증유지. 동일의미요청1회HTTP20032.817초이나비정상종료,38605토큰,finishReason당시미저장으로원인미확정(15984출력+추론/16000한도근접). 연구기록에종료사유/미완성일반출력보존추가,추가호출안함. 60대상누락·중복거부회귀와오류분류테스트,625/612pass/13skip/bootJar. 운영B730재시작,launcher23489,tmp/runtime-b730/server.log,health200/profile전행해시불변. B728병합수정함께반영,목록후보미승격. 다음완성출력및역방향조건연결검증필요.

## 새 출처 PEP541 — B729 (2026-12-06)

목표 active/progress. [B729](../research/context-guard-b729-2026-12-06/README.md). B728 후보 고정 신규 peps.python.org/pep-0541 첫 평가.123구간/12178자,Chrome123연결일치(설치확장E2E아님),목차잡음있음. 초기30초2타임아웃→같은요청90초한번은28.416초성공(긴제한원인단정불가). ALL/ANY와승계·재사용구분했지만0카드,검증partial/미검토26. 역방향 조건73/74/108과연락불가63은self_contained라필요연결미탐. 보완52대상/43links/4listlinks,단일HTTP400 INVALID_ARGUMENT으로미평가. 세부원인로그부재/스키마복잡성은가설. 총4HTTP/보고30233토큰+실패3회미보고. 코드변경없음/운영B725. 다음400안전분류및역방향조건판정분리검토. 이문서는이후회귀로분류.

## 공동 조건 보완·중복 병합 — B728 (2026-12-06)

목표 active/progress. [B728](../research/context-guard-b728-2026-12-06/README.md). B727 최종 명시 목록 보완 필드 실호출1회 HTTP200/20.105초/19535토큰. CC 기존 회귀에서 공유·각색 각각→조건6+7 카드 생성. 예외 누락/기술 제한 범위 과장 등 남아 품질 실패. 인용 확대 중복3개 발견하여 mergeRepair 유일한 동일 안내·동일 출처 포함관계 갱신 구현. 같은 저장 응답 오프라인10→7카드, 기존5+새2 유지, partial/미검토4 유지. 연구후보 운영 미승격, 서버B725. 신규출처 일반화 미확인.

## 제목 기반 목록·명시 보완 관계 — B727 (2026-12-06)

목표 active/progress. [B727](../research/context-guard-b727-2026-12-06/README.md). 연구ContextGuardListReview no-lead목록포함/appliesToSourceIds 실제비멤버원문ID 검증/전체공동조건카드요구/주장+멤버미검토. 가짜제목ID/자기대상거부,메뉴·선택지카드강제없음. 회귀4추가,최종전체621개608통과13skip/bootJar.

CC기존회귀2HTTP200총35846토큰,24.451/19.822초. list2적용3·4발견/자료목록독립,가이드안내카드안생김. 하지만5→7카드/미검토7→4(3·4·6·7),공동조건묶음미생성. 이후보완요청에missingListConnections추가: 기존missingLinks는문단선언만포함해목록공동관계명시누락. 현재repair-explicit-request는주장3·4→조건6·7명시. 최종필드추가후실호출아직안함(오프라인요청/검사만), tmp/context-guard-b727/explicit-plan.json 다음제한호출용. frozen-candidate최종해시. 운영B725유지/연구후보미승격. 이후새출처검증필요,전체미완료.


## CC 각주 의미 평가·보완의 가짜 완료 — B726 (2026-12-06)

목표 active/progress. [B726](../research/context-guard-b726-2026-12-06/README.md). B723후보고정,CC첫AI평가(추출기이미수정하여전체미사용아님). 최초1HTTP18.334초14172토큰,5카드/미검토1:6→19supplied와6→21수정이력유지,구버전조건이식관찰없음. 허용행위→조건/조건→면제누락.6→22Marking guide필수연결선언.

보완1HTTP13.023초14021토큰:기존설명유지/2인용확장/3카드그대로,단순가이드condition카드추가해6카드/completed지만핵심누락여전. 총28193토큰,품질실패. list1/2는제목lead라sourceID없어감사제외,실제감사list3소개링크뿐→공동목록성공아님. 다음제목기반목록과실제적용주장연결/자료링크와해석상조건분리필요.운영B725유지,코드변경없음. 전체목표미완료.


## 참조 footer 각주 복구·B725 운영 반영 (2026-12-06)

목표 active/progress. [B725](../research/context-guard-b725-2026-12-06/README.md). ReferencedFooterNotes: 읽기영역→고유footer각주ID+역링크 또는명시각주역할이면각주내부만수집. 사이트footer/메뉴/숨김/중복제외,DOM불변. HtmlParser retainedNote범위footer예외. SourceReferenceContext split wrapper전체참조대상보존(내부부분모호함은제외). 일반회귀4개,전체617개604통과13skip/bootJar.

CC18→29구간,각주5/참조5복구,Chrome29일치. 기존9사이트본문·댓글ID/text/selector모두동일. AI0회,안내링크잡음남음. 절대URL#참조/역링크·role없는footer각주는미지원. tmp/runtime-b725/scrollfact.jar launcher21220서버반영,health정상/local_profiles행해시동일. 목록AI/카드감사후보연구용유지. 다음CC완전입력의고정후보의미검토·조건부보완필요. 전체목표미완료.


## 새 CC 문서 본문 오선택 수정·footer 각주 누락 — B724 (2026-12-06)

목표 active/progress. [B724](../research/context-guard-b724-2026-12-06/README.md). 새creativecommons.org/licenses/by/4.0/에서AI전추출실패: article우선으로main밖기부안내1구간150자선택. HtmlParser unique visible nonempty main/role=main 우선(명시적내부작성자wrapper우선유지,외부wrapper/숨김댓글후보제외),도메인하드코딩없음. 일반회귀4추가,전체613개600통과13skip/bootJar. 재추출18구간1846자/Chrome18연결일치이나footer안각주5개누락,URL/소개링크잡음남음. 18일치는완전성증거아님. 실AI0회, B723의미후보해시유지. 다음은main원문이명시참조한footer각주보존/연결테스트후의미평가. 아직미배포/서버B718. 전체목표미완료.


## 목록 보완 연결 구현·회귀 복구 — B723 (2026-12-06)

목표 active/progress. [B723](../research/context-guard-b723-2026-12-06/README.md). 연구 ContextGuardListReview repairTargets/repairRequest/checkedRepair 추가. 공동목록미완료ID+일반누락합집합→공통Reviewer repairRequest target오버로드(기존운영행동유지)→구절참조→검증병합. 목록감사전체행필수/대상밖판정불변/잘못된인용병합전거부/기존결정보존. 준비도구repair+list허용,계약context-list-repair-references Gemini연결. 빈/부분보완/오류/선택지재분류/대상밖변경 등5테스트추가. 전체609개596통과13skip/bootJar.

B722초안보완만1HTTP20014.959초입력18235답변1916추론4528총24679. 공동조건2카드복구0→2/미검토8→0/원문8인용정확. 설명은비호환금지→여부확인약화,두라이선스제공명시부족,수정·외부배포범위생략으로품질미통과. 비목록누락여전. 기존카드보존은자동테스트만(실초안카드0). 연구미승격/서버B718. frozen-candidate.json유지후새출처첫목록검토+보완통합검증필요. 전체목표미완료.


## 새 Mozilla FAQ 누락·목록 보완 필요 — B722 (2026-12-06)

목표 active/progress. [B722](../research/context-guard-b722-2026-12-06/README.md). 신규문서(기존Mozilla도메인),사전기준/후보해시고정. 전체60구간/ChromeDOM60일치. 운영1HTTP20022.738초25,063토큰,3카드/completed/미검토0이나9→49예외/32→33·34·35공동조건/24앞질문상세누락. 54→55예외는찾음. 카드3재배포→수령행위변형,카드1예외확정표현약화,카드2무영향보장문제. 품질실패.

같은글기존B715목록후보1HTTP20021.292초24,503토큰:공동조건2목록/독립비교1목록구분하지만decisions0. 검증이8구간미검토로가려잘못된완료막음,카드생성개선없음. 총49,566토큰,운영미반영/B718. 다음은목록검토의누락을실제보완대상으로전달/기존유효카드보존하는연결구현과검증(현재list repair미구현),별도미사용자료계속. 최초새자료평가와이후회귀비교구분. 소스변경없음,전체목표미완료.


## 고정 카드 감사 출처 비교·평가 기준 보정 — B721 (2026-12-06)

목표 active/progress. [B721](../research/context-guard-b721-2026-12-06/README.md). B720 SHA 동일, Docker 기존 반복카드 flagged, npm 기존/작성정상 카드 모두 accepted. 3HTTP200 총15,168토큰,6.597/8.264/5.145초. 기존회귀의 첫 감사 평가이지 새글검증 아님. npm 기존 설명은 >72h에도 적용되는 요건이고 only라 하지 않아 심각한 허위조건 정답으로 계산하지 않음; regardless 범위손실/강조 모호함으로 보정. 감사 anchorAction이 카드 표현 따라 달라지는 관측은 있으나 원인 미입증. Steam 예외누락 미해결. 운영미반영/서버B718,코드변경없음. 중복인용 두카드 준비거부→입력별분리,첫러너 Docker후 npm요청없어실패했으나 Docker재호출안함,최종ledger3호출보존. 다음 새출처 원문을 먼저 독립 분해한 행위/범위/예외 기준으로 자연카드 누락·오연결 검증. 자동감사승격금지,전체목표미완료.


## 별도 카드 의미 검토 부분 효과 — B720 (2026-12-06)

목표 active/progress. [B720](../research/context-guard-b720-2026-12-06/README.md). 연구 ContextGuardCardAudit: 전체원문+기존카드,anchor/related행위분리→changes_interpretation/repetition/different_action/unestablished,별도fidelity와근거IDs. 카드누락/중복/외부IDs/입력인용오류거부. context-card-audit 계약과준비도구cardAudit옵션(Gemini연결). coverage와혼동않게accepted/flagged개수만기록. 운영미연결.

B719기존4카드+예외포함작성대조1,정답표시없음.1HTTP20015.658초입력3315답변926추론5169총9410. context3반복/예외축소와context4다른행위혼합탐지,context5대조유지. context2예외누락은놓침. 기대3중2이나선택표본으로정확도산출금지. 기존회귀+작성대조이며새자료아님. 추가지연/비용고려해운영즉시추가안함. frozen-audit.json유지후다른출처카드탐지/오거부평가필요. 전체604개591통과13skip/bootJar,집계변경후관련검사및실호출확인. 서버B718. 생성안된카드누락은이검토로해결못함,전체목표미완료.


## 저장 초안의 실AI 보완·의미 실패 — B719 (2026-12-06)

목표 active/progress. [B719](../research/context-guard-b719-2026-12-06/README.md). 연구 context-repair-references 추가: 저장previousReview→운영repairRequest→구절참조→GeminiCaller→restore/checkedRepair/reviewed. 준비도구repair+references허용,list+repair미구현거부. 운영변경없음.

B711 Qwen초안(0카드6미검토)을Gemini로보완만호출.503→200총2HTTP32.624초,성공입력9056답변2601추론8115합19772(실패사용량미제공).4카드/1미검토,8인용정확복원,타사아이템↔DLC오연결철회. 그러나악용차단예외누락/사전구매시점·베타조건축소/구독취소권유지와환불자격모호결합으로품질실패. 같은제공자종단실험아님. 다음은관계실제제한vs반복vs다른행위및설명예외누락을작은독립검토로평가,카드수/검토행완료를성공지표로삼지않기. 서버B718유지. 긴문서/새자료/확장종단/의미품질미완료,목표완료금지.


## 원문 구절 복원 운영 반영 — B718 (2026-12-06)

목표 active/progress. [B718](../research/context-guard-b718-2026-12-06/README.md). ContextGuardQuoteReferences를test→main으로이동, Reviewer.review 최초/보완 모두 참조요청→restore→기존검증/병합. request()는기존canonical기본요청이며실제wire는참조변환후다. observer에 context-review-reference-output/context-repair-reference-output 추가, 기존-output은복원결과. ReaderValidationFailure.reason을ApiFailure보다먼저분류해세부코드유지. 목록감사후보는연구전용.

모의HTTP최초카드/누락보완/잘못된번호시기존카드보존/토큰합산검증. 전체601개588통과13skip/bootJar. 운영Reviewer Docker회귀1HTTP200/11.758초입력9522답변1704추론2987총14213,카드0completed(품질통과증거아님). 이번에는보완실호출없었음,통합모의HTTP만검증. 이전B716/B717실제참조복원증거와구분.

서버tmp/runtime-b718/scrollfact.jar PID18224(launcher파일참조),health정상,local_profiles전체행해시전후동일. 공개sourceId/quote계약유지,프론트변경없음. 기존503재시도/1회보완유지. 다음은실AI보완과새플랫폼검증,의미누락/오연결/긴문서/설치확장종단미완료. 목표완료금지. 과거frozen-candidate의test파일경로는이동되어현재경로와다름(역사기록은유지).


## 고정 후보·새 Docker 문서 부분 실패 — B717 (2026-12-06)

목표 active/progress. [B717](../research/context-guard-b717-2026-12-06/README.md). B716해시동일후보유지, 처음보는Dockerpruning전체39본문/ChromeDOM39일치. 코드블록나열은HTML목록아니므로listReviews0(목록양성검증아님). Gemini1HTTP200/21.371초 입력9713답변2791추론7126총19630. 카드1/인용2정확복원, 해당카드에명령간조건이식관찰안됨.

하지만32에이미완결된볼륨조건을35예시경고와반복연결,32↔33/35↔34필요선언미구현으로32,33,35미검토partial. 없는카드모두필수누락으로간주하지않음; 문제는불필요반복연결과미완성검토. 새자료품질통과아님,이후회귀. 운영서버B710변경없음. 다음은검증된구절참조복원운영연결검토시초기/보완계약호환테스트,의미관계필요성은별도보완. 긴문서/표각주/다양한플랫폼/설치확장종단미완료. 목표완료금지.


## Gemini 목록 복구 부분 개선 — B716 (2026-12-06)

목표 active/progress. [B716](../research/context-guard-b716-2026-12-06/README.md). QualityResearchRunnerTest에 context-quote-references/context-list-references 캡처계약연결, 기존GeminiCaller재시도/예산/암호화계정/사용량유지. 최종JSON만저장하고추론원문미저장. 전체backend:test/bootJar통과.

npm회귀Gemini3.5flashliteHIGH 1HTTP200/14.496초 입력5977답변2444추론3649총12070. 누락된7→8,9,10 공동조건카드1복구, 참조복원인용4모두정확. 그러나설명이72시간지난경우로범위를좁혀전달(원문regardless), 선택지17~19를needs_link로남겨partial3미검토. 품질완전통과아님. Qwenbaseline과모델도달라효과분리안됨. 다음은 frozen-candidate.json 코드해시 유지한채 새로운미사용글평가,추가프롬프트튜닝먼저하지않기. 서버B710,운영미변경. 긴문서/표각주/의미오연결/확장종단미완료,목표완료금지.


## 목록 관계 별도 검토 후보·Groq 요청 크기 제한 — B715 (2026-12-06)

목표 active/progress. [B715](../research/context-guard-b715-2026-12-06/README.md). 연구 ContextGuardListReview 추가: 실제 lead+members 있는 작성자목록별 joint_conditions/alternatives/procedure/examples/independent/uncertain와 이유. joint이면한카드에lead→모든조건연결없을때그룹미검토처리. 목록인접성만으로조건강제안함; 모델의관계오판은여전히가능. 표/각주아직범위아님. Groq context-list-references +준비도구 listReviews옵션, 기존번호참조와함께실험. 운영미변경.

전체backend:test/bootJar600개중587통과13skip. npm회귀Qwen1회는HTTP429/390ms, OTPM한도1000요청3819/SINGLE_REQUEST_EXCEEDS_LIMIT. 출력없고사용량미제공. 동일요청재시도/원문축소/키우회안함. 후보실효성미검증. 다음은기존GeminiCaller경로에서같은전체원문후보비교. 서버B710/프론트유지. 긴문서/오연결/새자료/설치확장종단미완료. 목표완료금지.


## 고정 구절 참조·새 npm 문서 누락 — B714 (2026-12-06)

목표 active/progress. [B714](../research/context-guard-b714-2026-12-06/README.md). 연구용 ContextGuardQuoteReferences: 원문문자보존 구절(max600 UTF-16)→sourceId/startPart/endPart 출력→서버연속인용복원(max1200)→기존검증. 범위/추가quote/외부ID/실수거부. Groq context-quote-references 계약, 준비도구 quoteReferences 옵션(보완과동시사용금지) 추가. 운영변경아님. 다국어/이모지/공백/범위/불변/누락회귀 및 전체backend:test/bootJar 통과.

처음보는 npm Unpublish Policy 전체26구간 DOM26일치(건너뛰기/목차2잡음), 1HTTP200/6.070초 입력5721출력2632추론1024포함. 카드0/27검토행 completed지만 section-7의 all conditions 주장과별도section8~10 공동조건누락. 모델이목록구조를같은문단으로취급. 의미품질실패이며 인용참조를출력하지않아방식효과도미입증. 이후이문서는회귀자료. 서버B710. 다음은저자목록/표/각주에대한의미의존검토를명시화하되모든인접목록을강제경고하지않기. 긴문서/의미오연결/설치확장종단미완료,목표완료금지.


## Qwen 보완 실호출 실패 — B713 (2026-12-06)

목표 active/progress. [B713 결과](../research/context-guard-b713-2026-12-06/README.md). B711 저장 응답에 운영 공통 repairRequest로 보완 1회. HTTP200/17.965초 입력6119 출력8296(추론1024포함), 카드16제안이나 원문 인용3곳 변경으로 checkedRepair 거부. 기존0카드/미검토6을 유지해야 함. Valve아이템↔타사/DLC 오연결, 비디오 아닌 제품→무보수 제품 오역, 한중일 혼입도 있어 의미품질 실패. 모델교체/운영변경 없음. 새글성적 아님.

오프라인 요청 생성 ContextGuardPreparationResearchTest 추가; SCROLLFACT_CONTEXT_PREPARE=plan(case,repair,output), 실제운영경로/캡처검증/덮어쓰기거부. 연구 러너 ApiFailure.code 기록 추가. 원시 ledger는수정하지않고 assessment로진단분리. 전체백엔드검사결과 연구폴더 기록. 다음은 원문고정구절참조 생성으로 인용재작성 실패를 줄이는 방식을 검토하되 의미오연결해결로간주금지. 미사용자료/긴문서/설치확장종단 계속미완료. 서버 B710, 목표완료금지.


## 보완 요청 공통 경로 — B712 (2026-12-06)

목표 active/progress. [B712 기록](../research/context-guard-b712-2026-12-06/README.md). ContextGuardReviewer.repairRequest로 운영 보완 요청 생성을 추출하고 운영 호출에서도 사용한다. 전체 원문/대상 스키마/기존 지침/503 예산은 유지한다. Groq 연구 계약 context-repair-replay 추가: case.previousReview로 운영 예상 요청을 재생성해 캡처와 비교, 출력은 checkedRepair→reviewed로 병합. 연구 ledger에 reviewStatus/unreviewedSources 별도 기록.

전체 backend:test/bootJar 통과, 추가 정상 병합 단언 후 관련 클래스 재검사. 이번 실 API 0회/미사용 글 평가0건이며 모델 복구 성공 증거는 아니다. 서버 B710 유지. 다음은 B711 Qwen 출력으로 공유 보완 요청을 준비하고 1회 제한 실호출로 평가. 이후 별도 새자료 검증 필요. 목표 완료 아님.


## 무료 Groq 동일 원문 비교 — B711 (2026-12-06)

목표 active/progress. [실험 및 원시 결과](../research/context-guard-b711-2026-12-06/README.md). 연구 러너에 context-review-replay를 추가해 실제 운영 검토 요청의 입력·지침·스키마 일치와 반환 원문/검토 범위를 검증한다. 운영 경로와 모델은 변경하지 않았다.

기존 Steam 실패 회귀를 모델별 한 번씩 호출했다. GPT-OSS 120B는 34.410초 HTTP400 json_validate_failed, 사용량 미제공. Qwen 3.8 27B는 6.020초 HTTP200이나 needs_link만 작성하고 decisions는 빈 목록: 카드0/미검토6개. 자기 source를 counterpart로 지정한 행도 있다. 입력3972/출력2662(추론1024 포함), 합계6634. 빠른 답변이 품질 개선을 입증하지 않으며 새 자료 성적으로 세지 않는다. Groq 최초 검토만 실행했으므로 Gemini 보완 포함 결과와 동등 비교 금지.

전체 backend:test/bootJar 591개 중579통과12조건부skip, 실패0. 프론트 변경없음, 서버 B710 유지. 다음은 동일 보완 경로의 실제 복구 효과 확인 후 별도 미사용 자료 평가. 긴문서/의미오연결/설치확장종단 미해결. 목표 완료 아님.


## 보완 무해 반복 처리·새 한국어 조건 혼합 실패 — B709/B710 (2026-12-06)

목표active/progress. [B709](../research/context-guard-b709-2026-12-06/README.md) Cloudflare후보없는회귀 최초109행전부있어 B708누락행복구 실모델성공증거아님. 보완이대상밖기존2decision을완전동일재전송하면서전체거부됨. mergeRepair는 원본decision과모든필드가완전동일하면no-op, 변경/신규대상밖은계속거부. 회귀검사와실제응답오프라인재실행으로2→4카드/미검토2→0복구. 설명품질보증아님.

새Steam한국어원문21구간 Chrome21원문일치, 최초미사용검토5카드/completed이나심각오류:14일기산과2시간누적조건을사전구매전체에출시일부터라고합쳐기술(원문은앞서해보기출시전시간도합산). 요청가능/승인혼동 및 무영향보장도남음. 품질실패. 해당자료는이후회귀.

[B710](../research/context-guard-b710-2026-12-06/README.md) 사이트무관독립조건/시점지침추가 단회회귀는잘못합친문장은사라졌지만3카드/14미검토, DLC의넘지않음을미만으로변환하고예외누락. 전반개선입증안되어실험지침운영에서되돌림/자료보존. 이번총5HTTP 입력36891/출력추론47568,503없음. 무제한재시도안함. 다음은다른사용가능무료모델과동일원문조건비교로모델/지침효과분리필요. Groq연구러너기존에있지만이번호출없음.

전체backend:test/bootJar통과(개수B709 backend-checks.json), 프론트변경없음. 최신서버tmp/runtime-b710/scrollfact.jar(지침B707,코드중복보완수정) 계정설정보존, 미커밋. 긴MDN241구간·누락행복구실모델·설명의미검증·설치확장종단미해결. 목표완료금지.


## 근거란 실험 기각·미검토 원문 복구 — B708 (2026-12-06)

목표 active/progress. [B708](../research/context-guard-b708-2026-12-06/README.md). Cloudflare 기존5카드를 후보로 주고 관계/wordingBasis→최종카드 순서로 생성실험. 입력109source 중28inspection만 반환, 근거란은 기존 허구 무영향단정을 반복, 기존5카드복제+불필요한양방향참조카드 추가. 최종8카드/81미검토, 품질실패. 이 실험계약/지침/검사는 운영코드에서 되돌리고 연구폴더에 보존했다. 후보도달라 단일원인효과 입증아님.3HTTP(200/503/200)50.463초 입력23401/출력추론21000. 이번 새자료평가 아님.

실제코드수정: repairTargets가 기존미완료관계뿐 아니라 coverage미검토원문도 포함. mergeRepair는 원래목록에없던 source의 명시적 검토행을추가(기존은교체만). 보완대상중복은단일새행으로대체, 나머지중복거부. 모의HTTP통합검사로 needs_link없는누락도 보완요청대상/전체원문입력/최종coverage까지복구 확인. uncertain은미검토유지. 모델81누락실제복구는미검증. 생성회수추가없음, 기존1회보완/503예산유지.

백엔드전체검사/bootJar통과(정확개수연구폴더backend-checks.json). 프론트변경없음. 최신서버tmp/runtime-b708/scrollfact.jar 기존계정/AI설정유지, 미커밋. 긴MDN241구간·설명의미근거·새글평가·설치확장종단미해결. 목표완료금지. 다음은 누락복구 실호출을 후보편향과구분하여평가하고 긴글처리보완.


## 표 예외 인용 제한 수정·새 Cloudflare 실패 — B707 (2026-12-06)

목표 active, progress. [B707](../research/context-guard-b707-2026-12-06/README.md). boundary/heading/explanation 전체 문장의 근거 확인 지침 추가. Tailscale 회귀 무영향 단정 제거됐으나3→1카드, 전체 개선 입증 아님. 처음 보는Cloudflare108구간/표3개, Chrome DOM108개 일치. 최초2카드/미검토13, 보완3카드 중TTL표7인용이 기존6개제한에 걸려 context_repair_invalid. 서버/프론트 모두 인용 개수 대신 관련 quote총12000자 제한(개별1200 유지), 예외 자르지 않음. 합성8인용·초과거부 테스트 추가. ContextGuardReplayResearchTest로 저장된 실제응답 오프라인 재실행5카드/미검토0 복구, 추가API0.

그러나 새 Cloudflare 결과도 캐시 파일 크기 제한이 일반 캐시 동작에 영향 없다는 근거 없는 보장을 생성. 정확인용 검사/지침만으로 설명의 의미 근거를 보장하지 못함. 품질 통과 아님. 총3HTTP 입력27236·출력추론29624, 503없음. 새글검토46.280초, 회귀17.684초. 전체백엔드586검사574통과12skip/bootJar, 프론트lint/build/check:extension/API30통과. 최신서버tmp/runtime-b707/scrollfact.jar 계정설정보존, dist 재생성. 미커밋. 긴MDN241구간 미해결, 설치확장종단미검증. 다음은 설명 개별 주장의 근거 확인과 긴글 전체보존, 새자료평가. 목표완료금지.


## 보완 인용 교체 검증·새 Tailscale 평가 — B706 (2026-12-06)

목표 active, progress. checkedRepair에서 카드 교체 전에 정확 인용/ID/필드/판정/관계 차원 검증, 실패하면 기존 검토를 유지하고 context_repair_invalid 기록. 잘못된 각주 확장 인용이 기존 유효 카드를 덮어써 제거하는 경로 회귀 테스트와 정상 unrelated 철회 테스트 추가. 전체 backend:test/bootJar 통과. 서버 tmp/runtime-b706/scrollfact.jar, 계정/제공자 설정 유지. 프론트 변경 없음, 미커밋.

[B706](../research/context-guard-b706-2026-12-06/README.md) 미사용 Tailscale HTTPS 안내45본문, Chrome DOM45개 모두 원문 일치. 사전 기준 고정 후 실제 검토1HTTP24.614초 입력5001/출력추론10699. 상태 확인의 온라인/버전 조건, 갱신 방식, 비활성화≠철회3카드 적절. 그러나 boundary가 일반 연결 무영향을 근거 없이 단정하므로 품질 통과 아님. 공개 이름≠접근 공개/자동 발급≠갱신 항목은 카드 미표시이나 모두 필수 카드 누락이라고 단정하지 않음. 자체 완결된 서로 다른 동작을 억지 경고로 묶지 않도록 평가해야 한다. GNU403 획득 실패는 평가 제외. 설치 확장/전체해설/댓글/외부검증은 범위아님.

긴 MDN은 여전히 미해결. 파서200구간, narrative입력120000자, 프론트해설200항목 경계 확인했으며 무작정 상한만 올리지 않았다. 다음은 긴 글 전체 보존 처리와 근거 없는 boundary 보장 개선, 별도 새 자료 평가. 목표 완료 금지.


## 원문 각주 참조 전달·미사용 긴 문서 실패 — B704/B705 (2026-12-06)

목표 active, 이번 턴 progress. SourceReferenceContext 추가: 원문 #fragment를 고유 DOM ID에 연결하고 실제 source IDs로 DocumentContext.references(sourceId,targetSourceIds,label)에 저장한다. 숨김/중복ID/외부링크/doc-backlink/다른댓글소유 참조는 제외한다. split문단은 소유구절을 정확히 특정할 수 없어 임의매칭하지 않는다. 구형context JSON 및 생성자호환 빈목록. forSourceIds는 source+target전체 보존 시만 참조유지. 본문해설/ContextGuard입력 전달, 공개카드계약변경 없음. 링크는 원저자읽기경로일 뿐 적용관계/사실판정아님을 지침에 명시.

[B704](../research/context-guard-b704-2026-12-06/README.md) Signal의3참조11→38/19→39/26→40복구. 기존실패회귀2HTTP32.635초 입력13712·출력추론13563. 이전누락된username평문제공→현재계정연결가능 각주카드 생성, 버전/90일각주카드 생성, 보완이 번호공개설정카드를 실제추가. 최종3카드/완료표시이나 단회이며 모든의미검토/범용품질보증아님. 미사용성적으로 세지않음.

[B705](../research/context-guard-b705-2026-12-06/README.md) 처음보는 MDN Caching전체는 document_too_complex. 실제파서scope/collect 진단241구간31,405자, 200문단상한실패. 일부잡음있으나 문서자체도김. 임의발췌/상한만늘려성공처리/AI호출 안함. 미해결이며 다음턴 긴문서처리(원문ID·먼조건참조·입출력/검토계약 보존) 및 새자료 검증 필요. 진단은 연구테스트에서실제parser private로직을반영하고 원본API에는추가진단문자열노출안함.

백엔드582검사 중571통과/11skip 및bootJar. 최신서버tmp/runtime-b704/scrollfact.jar, 계정/제공자설정보존. 프론트이번턴변경없음. 아직미커밋. 새로운각주참조의다른사이트실AI·설치확장종단·긴문서지원 모두완료아님. 목표완료금지.


## 넓은 회귀·미사용 Signal 실패·본문 잡음 제거 — B701~B703 (2026-12-06)

목표 active, 이번 턴 progress. [B701](../research/context-guard-b701-2026-12-06/README.md) 현재 로직 Firefox 회귀는 격리→Storage Access 예외를 올바르게 연결했고 불필요 first-party 안내는 사라졌다. 단회이며 반복된 넓은 주장/기본모드 조건까지 완전성 입증은 아님. 한국어37본문은 하단 저작권 안내에만 집중했다. HtmlParser.contentRoot에서 고유한 명시 authored-body wrapper를 main보다 먼저 사용하도록 개선했다. 동일 계층에 여러 post-body가 있으면 첫 글을 임의 선택하지 않는다. 원문 뒤 예외 보존/다중 본문 테스트 추가.

[B702](../research/context-guard-b702-2026-12-06/README.md) 미사용 Signal 글41본문은 저장연락처·양측 최신버전 조건을 연결했으나 본문username 비평문 저장 주장과 먼 각주(이미 알려진username→현재계정 연결가능)의 조건을 누락했다. 형식이 소제목/각주라는 이유로 면제한 문제. 미사용 품질 실패. 2HTTP/33.596초 입력12946·출력추론14568. 보완에서 인용각주번호1만 다른 동일 안내 중복도 발견하여 mergeRepair에서 동일 안내의 관련인용 갱신을 기존버전 치환으로 처리(다른설명은 보존). 형식만으로 no_claim 금지와 조회입력/출력 구분 지침은 추가했으나 실제효과 미검증. Signal은 이후회귀자료.

한국어 본문7개로 줄인 회귀는7.587초/1HTTP 입력2367·출력추론3013, 빈카드. 비용·재방문 조건은 절차문단 안에 함께 있어 빈카드 자체를 누락실패로 단정하지 않는다. 서로 다른 방식 조건의 이식은 없었다. 전체해설/관점/설치확장 종단은 범위아님.

[B703](../research/context-guard-b703-2026-12-06/README.md) 9사이트 오프라인 추출+Chrome 실제DOM 대조: 서울36/깃허브3+댓글4/NASA16/GOV.UK25/MS75/Firefox22/한국어7/Discourse2+댓글6/Signal41 =237구절 모두 고유selector+원문일치. 저장HTML의 대응만 검증한 것으로 의미완전성/동적웹/모든사이트 보증 아님.

백엔드579검사 중568통과/11skip, bootJar. 프론트 이번턴 수정없음(직전lint/build/check/API/feed 통과). 현재 서버tmp/runtime-b703/scrollfact.jar, 기존계정·키/제공자설정 보존. 미커밋. 다음은 각주/소제목 의미누락 개선 실효성, 보완이 미구현쌍을 실제 완성하는지, 새자료 평가와 설치확장종단. 이번6HTTP 중 결과제공된4작업 입력22645/출력추론33570토큰(503 실패사용량 미제공 포함)이며 무제한 반복호출 하지 않았다. 목표완료 금지.


## 실제 주장 연결·숨김 복제·커뮤니티 귀속 — B698~B700 (2026-12-06)

목표 active이며 이번 턴도 구현/실제 실패증거/브라우저 검증 progress다. [B698](../research/context-guard-b698-2026-12-06/README.md) Firefox 회귀에서 '예외가 바꾸는 구체적인 주장/동작'을 판단하도록 지침을 개선했다. 올바른 격리→예외 연결은 생성했으나 불필요한 first-party 기능 연결과 미완료 쌍이 남았다. 2HTTP/28.163초 입력8553·출력추론12017. 완전 통과 아님. 후속으로 ContextGuard의 개별 edge 유효성과 전체 inspection 완료를 분리했다. 다른 needs_link 미완료 때문에 유효 카드를 연쇄 삭제하지 않고 coverage만 미완료로 둔다. uncertain/누락 inspection은 여전히 카드 제외. 보완 입력에 missingLinks를 명시했다. 후속 변경의 실제 보완 호출 효과는 아직 검증하지 않았다.

[B699](../research/context-guard-b699-2026-12-06/README.md) 새 한국어 정책 안내에서 숨김 인쇄용 복제로69본문을 수집하는 문제 발견. 일반 hidden 규칙을 본문/inline에도 적용하고 브라우저 sourceSegments와 맞춰37개로 감소했다. 비용·재방문 조건 보존, 메뉴/공유잡음은 남음. Chrome에서37개 원문 고유selector/본문 일치 확인. 의미 검토는503두번/8.922초로 평가불가. 사용량이 미제공인 실패를0비용으로 해석하지 말 것. B699부터 실제 productionPromptSha256/생성설정 기록(이전 promptSha256은 연구 placeholder였다).

[B700](../research/context-guard-b700-2026-12-06/README.md) 처음 보는 Discourse 토론은54본문/0댓글로 질문·답변·AI요약·관련글까지 섞였다. 표준 QAPage/mainEntity Question의 소유 text를 본문으로, Answer를 댓글로, 각 scope의 author를 작성자로 처리하여2본문/6댓글/8작성자 복구. 도메인/ID별 분기 없음. 브라우저에서 댓글 인용 aside가 빠지던 sourceText 규칙도 서버와 정렬하여8개 모두 원문 일치. AI 관점/Context Guard 의미 호출은 하지 않았다. 추출 수정에 사용한 B699/B700은 완전 미사용 종단 통과가 아니고 이후 회귀 자료다.

검증: 백엔드576검사 중565통과/11skip 및bootJar, 프론트 lint/build/check:extension/API29/feed6통과. 설치 확장 종단은 아직 별도 미검증. 실행 서버 tmp/runtime-b700/scrollfact.jar 기존 계정/제공자 설정 보존. 프론트 dist 재빌드, 변경 미커밋. 다음: 생성된 올바른 연결을 유지하면서 불필요한 관계·검토목록만 반복하는 보완 응답 개선, 한국어/커뮤니티 의미 평가, 수정에 쓰지 않은 새 자료 평가 및 실제 확장 종단. 전체 의미 누락/오연결 목표 완료 금지.


## 조건 후보·누락 연결 보완과 미사용 실패 — B696/B697 (2026-12-06)

목표 active, 이번 턴도 구현과 실제 실패 증거를 얻은 progress다. ContextGuardProbes가 범위/조건 표현을 검토 단서로 제공하되 판정으로 사용하지 않는다. ContextGuardReviewer는 발견된 needs_link가 구현되지 않았을 때 동일 GeminiCaller 예산 안에서 한 번만 보완한다. 실패하면 첫 검토의 유효 카드를 유지한다. 보완 대상 이외 inspection/무관 card를 차단하고 정확 인용과 기존 coverage 검사를 다시 실행한다. 보완 종료 사유/사용량도 기록한다.

[B696](../research/context-guard-b696-2026-12-06/README.md): 기존 Microsoft 회귀. 두 유효 조건 카드 생성, section-7/16 미완료. 보완 응답이 전체 inspections를 반환해 실패했다. 후속 schema에 대상 ID enum 및 개수 제한 추가했으나 실제 보완 단계의 성공은 아직 미검증이다. 55.482초/3HTTP(503포함), 입력11,861·출력추론22,001.

[B697](../research/context-guard-b697-2026-12-06/README.md): 수정에 사용하지 않은 Firefox 문서, 원본 추출 후 사전 기준 고정. API completed였지만 쿠키 격리의 예외를 격리 주장 대신 일반 first-party 기능에 붙였다. 핵심 누락/잘못된 연결 대상 선택으로 **품질 실패**다. 기본 Standard 모드 연결은 적합했다. 17.157초/1HTTP, 입력2,801·출력추론7,031. Mozilla 도움말 접근 확인 화면은 제외. 본문22개 중 후행CTA2개 잡음 남음. 전체 해설/의견/확장 종단은 이번 실험 범위가 아니다.

백엔드 전체572검사 중561통과/11skip, bootJar 성공. 로컬 runtime-b697로 반영하며 계정/키 설정 보존. 프론트 신규 수정 없음. 미커밋 상태. 다음은 '같은 주제'와 '예외가 실제로 제한하는 주장'을 구분하는 관계 생성 개선, B697 회귀 확인 뒤 새 한국어/커뮤니티 미사용 평가, 실제 확장 원문 연결 검증이다. reviewed 전부라도 의미 완전성을 보장하지 않음이 확인되었으므로 목표 완료 금지.


## 조건 목록·검토 불일치와 토론 질문 복구 — B693~B695 (2026-12-06)

목표는 여전히 진행 중이다. 직전 턴은 코드 변경 및 새 실패 증거를 얻었으므로 progress로 분류했다. Context Guard 검토 inspections에 finding(no_claim/self_contained/needs_link/uncertain), relatedSourceIds를 추가했다. 조건을 찾았는데 최종 카드에 빠졌거나 uncertain이면 해당 원문을 unreviewed로 남긴다. 표시하지 못한 연결에 의존하는 원문도 반복 검사한다. 사용자가 요구한 의미 완전성이 달성됐다는 뜻은 아니다.

Microsoft 회귀의 검토 단계만 실행하는 production-context-review 계약을 기존 QualityResearchRunnerTest에 추가했다. B693은 추가 연결을 목록에 기록하고도 최종 카드에는 기존 불필요한 iOS/Android 카드만 유지했으며 핵심 동기화 관계도 누락했다. B694는 기존 후보만 제외한 비교였으나12,000출력 한도에 걸려 완성 응답을 얻지 못했다. 따라서 후보 편향 가설을 입증했다고 주장할 수 없다. 상한16,000 및 종료 사유/사용량 observer 이벤트를 추가했다. 실패 코드는 context_review_incomplete로 구분한다. [B693](../research/context-guard-b693-2026-12-06/README.md), [B694](../research/context-guard-b694-2026-12-06/README.md).

새 서울시 안내·GitHub 공개 질문에서 추출 문제를 먼저 발견했다. 서울시147문단에 메뉴가 섞였고 GitHub 질문은 댓글로 잘못 분류되어 본문에서 빠졌다. StructuredContentRoot는 JSON-LD Article류 및 QAPage Question의 텍스트를 실제 DOM의 선언 본문과 대조한다. 도메인/페이지ID 전용 분기 없음. 메타데이터를 원문으로 대신 쓰지 않고 선택한 DOM 전체를 보존한다. 기사 메타데이터가 앞부분만 담으면 나머지 실제 본문을 자르지 않는다. 질문은 답글과 합쳐 잡히지 않도록 전체 일치를 요구한다. 중복 위치/숨김 요소는 채택하지 않는다. CommentExtractor는 확인된 질문 본문을 본문으로 남기고 답글만 추출한다.

최종 오프라인 추출: 서울시147→36(후행 공유/댓글 안내 잡음은 일부 남음), GitHub34→3본문/4댓글. 핵심 조건·수치·작성자 질문이 남았는지 확인했고 과거NASA/GOV.UK/Microsoft도 함께 재추출했다. 새 두 글의 첫 의미 검토는 파서 수정을 거친 입력이므로 완전 미사용 종단 평가라고 하지 않는다. 서울시는 수정 전147문단으로 검토해 T1/T2 하차허용/승차불가를 연결했으나 '출국 목적만 적용'처럼 목적 설명을 조건으로 강화할 여지가 남는다. GitHub3본문은 빈 카드로 질문 의도를 지어내지 않았다. 댓글 관점 AI는 이 실험에서 호출하지 않았다. [B695](../research/context-guard-b695-2026-12-06/README.md).

전체 백엔드567검사 중556통과/11조건부skip 및bootJar, 프론트API29/feed6 통과. 이번 턴 신규 실AI는 검토4작업/5HTTP(시간초과 재시도1포함), 사용량은 B695/turn-usage.json에 보존. 최신 서버 tmp/runtime-b695/scrollfact.jar, 기존 계정/키 설정 보존. 설치 확장 시각·원문 이동 종단은 새로 확인하지 않았다. 코드 및 결과는 아직 미커밋이다.

다음: (1) Microsoft에서 발견한 조건을 최종 카드로 만드는 누락과 광범위 주장 self_contained 오판을 실제로 개선할 것. 단지 partial로 숨기는 것을 성공으로 삼지 말 것. (2) 목적 설명을 적용 제한으로 강화하는 의미 오류를 막을 것. (3) 이번 자료들은 회귀로 옮기고 새 한국어/다른 커뮤니티 원문을 사전 기준과 함께 평가할 것. (4) 신규 추출이 원문 선택·하이라이트 흐름에 연결되는지도 실제 확장에서 확인할 것. 목표 완료 금지.


## 누락·오연결 목표와 처음 보는 글 평가 — B691 (2026-12-06)

사용자 요청으로 목표를 새로 등록했고 **진행 중**이다. 몇 가지 예시 통과를 완료로 보지 않는다. ContextGuardReviewer를 추가하여 후보 생성 후 전체 원문을 별도 호출로 검토한다. 카드별 대상/시점/범위/관계와 원문별 inspections를 요구하며 정확한 인용이어도 unrelated/uncertain 후보는 제외한다. coverage(model_review, reviewedSourceIds, unreviewedSourceIds)를 original.contextGuard에 추가했다. 구조 누락/실패는 partial로 표시하며 현재 문단 미검토와 안내 없음도 구분한다. 기존 503 재시도/gate/예산을 사용하고 검토 사용량을 본문 단계 합계에 포함한다. 모델의 reviewed 기록은 의미 완전성 증명이 아니다.

처음 보는 공개 URL 3개(NASA/GOV.UK/Microsoft)를 원본 HTML로 업로드했다. 사전 기대 관계와 금지 연결을 고정했다. NASA는 503 2회로 평가 불가, 나머지 2건은 HTTP 완료했으나 제목 검토 누락 및 핵심 조건 연결 누락으로 품질 실패다. Microsoft는 이미 자체 조건이 있는 iOS/Android 항목을 불필요하게 연결했다. 평가 통과 0, 개선 입증 아님. 전체 9 HTTP 시도/503 3회, 완료 작업 입력99,127·출력33,096토큰. [기록](../research/context-guard-b691-2026-12-06/README.md). 두 완료 문서의 핵심 조건은 추출에 존재했으므로 생성/검토 실패와 추출을 구분한다.

제목 누락 대응으로 검토 입력의 passages에도 $title을 명시했다. 검토 실패 로그는 작업ID·오류코드·유형을 남기며 원문이나 키를 로그에 쓰지 않는다. 이 수정 후 Microsoft 단일 회귀 진단으로 기존 QualityResearchRunnerTest observer를 이용해 최초 후보와 검토 출력까지 보존한다(tmp/context-guard-b692). 추가 진단은 새 글 평가로 계산하지 않는다. B692 진단도 최초 생성 503 두 번으로 실패하여 단계별 응답을 받지 못했다. 반복 수동 재시도는 하지 않았고 제목 수정의 실효성은 미검증이다. [실패 기록](../research/context-guard-b692-2026-12-06/README.md). 다음 작업은 최초 수집 누락/검토 기각/복구 실패 구분, 조건 후보 수집 강화, 새 한국어/커뮤니티 미사용 자료 평가다. 아직 배포 품질 목표 완료가 아니다.


검증: 백엔드 전체 test/bootJar 통과(별도 실제 호출 진단은 테스트 실행 자체 성공과 AI 성공을 구분). 프론트 lint/build/check:extension 통과, API29 통과. 검토 HTTP 테스트는 기존 503 재시도·사용량 합계·공유 호출 예산 소진·observer 격리를 확인했다. 최신 실행 서버는 tmp/runtime-b692/scrollfact.jar이며 기존 프로필/제공자 설정 유지 확인. 이번 작은 상태 표시 변경은 브라우저에서 별도 재검증하지 않았다. 변경은 아직 커밋하지 않았으며 목표 진행 중이다. UI/AI 결과의 범용 품질은 미달이므로 성공 보고·목표 완료 금지.

## Context Guard 운영 연결과 ReplyGuard 맥락 보완 — B689/B690 (2026-12-06)

사용자가 개선안에 비해 화면과 답변이 단순 요약에 머문다고 지적했다. 제공한 개선안 원문을 다시 읽고 Context Guard 창에 한정해 개편했다. original 응답에 contextGuard(status,cards,rejected)를 추가했다. 본문 해설과 같은 Gemini 호출에서 제목/원문 사이의 범위·조건·귀속·추정·통계 기준·내부 불일치를 생성한다. 안내용 별도 AI 호출은 없다. 원문 인용과 ID를 검사하고 실패한 카드는 partial 상태로 제외한다. 의미 정확도 인증은 아니며 외부 검증은 실행하지 않는다. 예전 결과/필드 없음은 not_analyzed와 구분한다. 단독 narrative API에는 Context Guard가 노출되지 않는다.

화면은 읽던 표현 → 함께 읽을 대목 → 관계 설명 → 해석 한계를 먼저 보여준다. 문단 이동과 기존 원문 하이라이트는 유지한다. 연결한 원문 버튼은 jumpSource로 이어지고, 제목 카드는 첫 문단에 표시하며 버튼도 본문 시작이라고 명시한다. 관련 대목에서도 동일 카드를 볼 수 있다. 안내 없는 문단에 경고를 만들지 않는다. 현재 문단의 흐름 해설·문장별 확인은 아래 접힌 상태로 두었다. 전체 흐름 해설/다른 화면 디자인은 유지한다.

ReplyGuard: 자기 입장/상대 발언 귀속/동기 추측을 먼저 구분하도록 지침을 보완했다. 정확한 비판·반대·범위 확인 질문에는 비개입, 원문 조건·확실성을 잘못 옮긴 부분만 수정한다. 해설/관점은 인용 근거가 아니다. 문맥 검색은 상위 본문과 Context Guard가 연결한 먼 조건을 우선 전달한다. 제목 연결은 첫 본문에 붙여 검색 후보로만 사용한다. 본문을 1600자로 잘라 뒤의 예외를 잃던 동작을 제거했다. 최대4자료/각6000자/전체36000자로 검사하며 큰 문단은 임의 절단하지 않는다. 연결된 조건이 변경·누락·범위 초과로 빠졌으면 incomplete로 검토를 보류한다. 실패를 안전 판정으로 표시하지 않는다.

실제 호출: B689 original3건(합성 양성/음성 및 보존 GitHub 실제 토론). 첫 후보는 통계 분모를 찾았으나 제목의 무료 예외를 누락했다. 이 실패를 보존하고 Context Guard 지침을 전용 파일로 분리하여 실패 교훈 뒤에 적용, 제목부터 점검하도록 수정했다. B690 재검증은 제목/두 무료 예외 및 통계 분모2카드를 생성했고 새 합성 앱 사례에서도 관찰된 속도 증가와 인과 미확정을 구분했다. 최종 두 작업16.393/12.116초이나 짧은 입력 단회여서 속도 개선 통계가 아니다. 음성/실제 기술 글에는 억지 안내가 없었다(직전 후보 관측). Groq4종 중 첫3종 정상, 정상질문은429후 단1회재검사로 needed=false 확인. 전체 original5건/Groq5요청(429포함), 사용량과 실패 응답을 docs/research/context-guard-b689-2026-12-06 및 b690에 기록했다. 범용 재현율·갈등 감소 효과는 입증하지 않았다.

검증: 백엔드550검사 중539통과/11skip/오류0, bootJar. 프론트 lint/build/check:extension, API28/feed6/ReplyGuard11/문서16경로6DTO/참고클라이언트13 통과. 실제 ContextGuard 컴포넌트에 저장 실응답을 재생해 인용카드·관련문단 이동·안내 없는 문단을 브라우저에서 확인했다. 설치 확장+실제 임의사이트 전체 흐름을 이번 변경으로 재검증하지 않았다. 독립 HTML은 output/context-guard/Context-Guard-20261206.html(합성 검증 자료의 실제 AI 응답)이다. file URL의 브라우저 직접 검증은 도구 정책으로 불가했고 개발 화면에서 컴포넌트를 검증했다.

서버는 tmp/runtime-b690/scrollfact.jar로 반영, 기존 프로필·제공자 설정 유지. 스트리밍/503 재시도/호출 gate 유지. 설치 확장 및 기사 페이지 새로고침 후 새로 분석해야 contextGuard를 받을 수 있다. UI 표기만 바꾸고 과거 결과에 가짜 관계를 채우지 않는다. 남은 한계는 관계 누락/오연결 가능성, 기존 해설의 원문 반복, 본문3개 문맥 검색 범위, 모델/입력별 편차다. 다음 개선은 새 실패 원문을 보존하여 해당 유형을 검증한다.

## 실제 생성 텍스트 스트리밍 — B687/B688 (2026-12-05)

사용자가 전체 완료 후 선표시로는 부족하며 생성 중 글이 이어서 나와야 한다고 요청했다. Gemini 본문 해설 호출을 streamGenerateContent?alt=sse로 연결했다. 기존 호출 gate·503 재시도·토큰 기록·최종 원문 검증을 유지한다. SSE draft는 누적 표시용 문자열이며 JSON/추론 내용은 노출하지 않는다. revision 변경은 새 시도, null은 초안 제거다. 중단·실패·검증 실패·재시도 시 이전 초안을 비우며 늦게 도착한 이전 시도 콜백도 차단한다. 원문 검증이 끝나면 기존 preview로 교체한다. 의견·근거 단계 전체를 토큰 스트리밍한 것은 아니다.

실제 기존 GitHub 토론 입력1건: 첫 생성 텍스트11.727초, 27→216→333→381자로4회 증가, 검증 해설12.166초, 전체62.508초. 생성 완료 후 타자 효과가 아니다. 다만 이 입력은 첫 텍스트 이후 짧은 시간에 청크가 몰렸고 무료 호출 대기는 남아 전체 완료 시간은 줄지 않았다. 모든 입력의 지연 개선을 보장하지 않는다. 실측은 docs/research/generated-stream-b687-2026-12-05/에 보존했다.

백엔드545검사 중534통과/11조건부skip/실패0, bootJar 통과. API27, lint/build/확장 검사 통과. 실제 LoadingProgress에 실수신 청크를 단계별 재생하여 본문이 늘어나는 것을 브라우저에서 확인했다. 설치 확장 종단 재검증은 하지 않았으므로 확장 및 기사 페이지 새로고침이 필요하다. 실행 서버 tmp/runtime-b688/scrollfact.jar에 반영했고 기존 계정·키 설정 보존을 확인한다. 최신 확장/API ZIP 갱신. 외부 AI 통합 호출은1건만 추가했다.

## 분석 SSE 선표시·ReplyGuard 기준 보완 — B684/B685 (2026-12-05)

사용자가 기존 변경 전부를 기능별 커밋·푸시하도록 요청했고 8개 커밋(d3ea762~8d3064a)을 master에 푸시했다. 기존 .git 일부 객체 읽기에서 mmap timeout/stale handle이 발생했다. 정상 원격 복제본에서 객체 팩·인덱스·HEAD를 복원하여 일반 git status/log가 동작한다. 이전 인덱스·refs는 ignored tmp/git-files-before-repair에 보존했다. 작업 파일·키·DB는 지우지 않았다.

새 `/v1/analyses/{id}/events` SSE는 진행 상태와 원문 연결 검사를 마친 본문 해설을 먼저 보낸다. 전체 완료를 기다리지 않고 읽을 수 있으며 구절·이미지/댓글 관점은 독립 실행한다. 기존 공용 호출 한도와503재시도는 유지한다. 미검증 모델 토큰 스트리밍은 아직 하지 않는다. 스트림 장애는 동일 작업의 폴링으로 복구하며 새 생성 요청을 만들지 않는다. 읽는 화면의 기존 로고·분석 결과 디자인은 유지하고 대기 상세만 접어 해설을 우선 배치했다.

실제 보존 GitHub 토론 입력 한 건: 첫 해설8.359초, 완료62.572초. Gemini503 1회와 무료 호출 한도 대기가 있어 **전체 속도 문제는 해결되지 않았다**. 직전 동일 입력14.3초와 직접 비교해 성능이 좋아졌다고 주장할 수 없다. 공용 gate 동시성1에서는 병렬 단계도 실제 호출은 순차다. [실측](../research/stream-and-reply-b684-2026-12-05/review.json). 추가 생성은 이 통합1건과Groq2건만 실행했다.

ReplyGuard는1초 입력 안정 후 검토, 동일 초안·맥락 완료 결과 재사용, 잠깐의 포커스 이탈로 검사 취소 방지, 검사 실패/수정 제안 없음 표시 구분을 반영했다. 체크는 사실 인증이 아니다. 실패는 수동 재시도한다. 제안 기준은 원문 오독·범위/조건 누락·의도 단정·확실성 과장이며 단순 어투·찬반은 개입 사유가 아니다. 제안과 설명은 존댓말, 인용은 원문 그대로 유지한다.

실Groq에서 자기 찬반을 오독으로 잡는 실패를 발견하여 한 문장 직접 자기 입장만 밝힌 경우의 좁은 배제 규칙을 추가했다. HTTP 재검증0.126초, needed=false/basis=explicit_personal_position, 외부 AI0. [재검증](../research/stream-and-reply-b684-2026-12-05/personal-position-recheck.json). 복합 문장 전반의 오탐이 해결됐다는 의미는 아니다. 실제 오독 사례는1.487초, 찬성 입장 유지/존댓말 제안 확인.

백엔드541검사 중530통과/11조건부skip, 오류0/bootJar 통과. API·재개26, ReplyGuard9, feed6, 참고 클라이언트13, 문서16경로/6DTO 통과. 브라우저에서 실제 LoadingProgress와 widget에 저장 응답을 재생해 선표시 배치·상태 문구를 확인했다. 설치 확장 종단은 이번 변경으로 다시 실행하지 않았으며 확장 새로고침이 필요하다. 최종 실행 서버는 tmp/runtime-b686/scrollfact.jar, Groq로더 사용, 기존 local_profiles/hash와 설정 보존 확인. 최신 확장/API 인수인계 ZIP 갱신.


## 제한적 서비스 목표 완료 감사 — B683 (2026-12-05)

API 계약 정립과 기존 디자인을 유지한 original/ReplyGuard 연결, 의미 품질 보완, 실제 설치 흐름 및 장애 조회 복구까지 현재 목표 범위를 확인했다. [항목별 감사](../research/limited-service-audit-b683-2026-12-05.json), [현재 지원 범위](../../frontend/docs/api-handoff/READINESS.md)를 기준으로 한다. 신뢰된 개인 로컬 환경의 제한적 사용 가능 단계이며 공개 다중 사용자 서비스·모든 사이트·무오류 보장이 아니다.

B682에서는 보존된 GitHub 토론을 HTML로 재구성하여 최신 original HTTP 한 건을 실행했다. 14.3초, 본문2/댓글3/해설1, 조건부 괄호 제안과 &&/||·반대 이유·잠재 단점·원문 인용을 보존했다. 외부 링크1개는 미검증으로 유지했다. [실응답/검토](../research/technical-http-b682-2026-12-05/review.json). 뉴스 이외 통합 근거이며 실제 GitHub DOM/독립 정확도 평가가 아니다. 링크만 있는 문단의 해설은 정보가 적어 경미한 한계로 남겼다.

현재 서버 B679, 프론트 B681. 최신 ZIP의 모든 파일이 현재 dist/API문서와 일치하고 CRC/비밀파일 제외를 확인했다. API문서의 오래된 기본reader/미연결 설명을 정정했고 15경로/6DTO/13참고클라이언트 검사를 재실행했다. 기존 계정·키 보존, 이번 턴 신규 통합 작업1회. 새 설계 변경·API모델 순회·반복 품질 튜닝을 자동으로 계속하지 않는다. 사용자가 실제 사용 중 새 문제를 보고하면 원문·응답을 보존해 해당 범위만 개선한다.

후속으로 남긴 제한: Windows 실제실행과 모든 사이트 DOM 검증 미수행, 패널 종료 후 조회 재개 미지원, 접수 응답 유실 별도복구 미지원, 제공자 대기/503 가능, 일부 표현 정확성 한계, Context Guard와 외부검증2단계 운영API 미구현. 이는 READINESS에 공개한 후속 범위이며 구현 완료로 표현하지 않는다.

## 기존 분석 조회 재개 — B681 (2026-12-05)

B680은 실제 오취소 수정과 검사 추가로 진행했다. 이번에는 조회 재시도 소진을 AnalysisReadInterrupted로 구별하고 작업ID를 보존했다. 운영 useUpload는 같은 패널에서 캡처/작업ID/서버/모드/프로필범위/원문탭을 보존하며 기존 버튼을 “기존 분석 이어보기”로 전환한다. 재개는 GET만 사용하고 source/job identity 및 원문 watch를 다시 검증한다. 서버·프로필·탭 변경 시 재개 거부, documentChanged면 대기 항목 삭제.

API21+hook3 검사/lint/build/확장검사 통과. IAB에서 운영 Reader와 저장 실응답·가짜 Chrome 브리지로 GET503 3회→재개 버튼→결과 표시를 확인했다. 생성POST는1회 유지. [검토](../research/resume-ui-b681-2026-12-05.json). 외부 AI0, 실행 서버 B679 그대로. 디자인/CSS 변경 없음. 최신 확장/API ZIP 갱신. 설치 확장 재로드는 아직 하지 않았다.

재개는 현재 열린 패널 메모리에만 보존한다. 패널 닫기/새로고침으로 대기 정보는 사라지고, POST응답 유실로 아직 작업ID를 모르는 경우는 별도 개선 대상이다. 이번 검증은 운영 제공자 장애 실재현이 아닌 응답 재생 검사다. 검토 HTML은 tmp/resume-ui-b681로 옮겼다. 다음은 나머지 지원 범위/다른 플랫폼/실제자료 품질 감사. 목표 진행 중.

## 상태 조회 연결 복구 — B680 (2026-12-05)

직전 B679는 실제 지침 변경·검증·서버 반영을 완료한 진행이었다. 이번에는 운영 프론트 createJobRunner가 GET 한 번 실패하면 finally에서 진행 중 작업을 DELETE하는 문제를 발견했다. 상태/결과 GET에 한해 네트워크 TypeError/요청 TimeoutError/502·503·504를 최대3시도(1초/2초 간격)로 복구한다. POST 자동 재전송 없음. 미완료 작업 DELETE는 signal.abort일 때만 실행한다. 404·429 등은 자동 재시도하지 않는다. API18검사/lint/build/확장검사 통과. [검토](../research/read-recovery-b680-2026-12-05.json). 외부 AI0. 서버는 B679 유지. 최신 ZIP 갱신, 설치 확장 재로드는 아직 하지 않았다.

남은 실제 복구 과제: 제한적 GET 재시도 소진 후 작업 ID를 UI에서 보존하고 같은 작업 조회를 명시적으로 재개할 수 있어야 한다. 현재 새 분석 버튼은 새 생성 작업을 만들 수 있다. 이번 변경을 전체 장애 복구 완료로 보지 않는다. 목표 진행 중.

## ReplyGuard 출처 귀속 보완 — B679 (2026-12-05)

직전 목표 턴은 실제 연결·적용·되돌리기 증거를 확보한 진행이었다. 이번에는 B678에서 발견한 “제가 확인한 바에 따르면/사실과 다릅니다”와 새 효과 주장 추가를 보완했다. 원문 대조와 외부 검증을 구별하고, 최소 수정·사용자 입장 유지·정당한 반대와 자기 보고 비개입을 사례와 함께 지침에 명시했다. 운영 컨트롤러 실Groq 3회에서 출처 귀속/반대 비개입/직접 확인 진술 비개입을 확인했다. 제안은 기사의 추정 표현을 조금 강하게 옮기는 잔여 한계가 있다. [결과·호출량·검토](../research/reply-attribution-b679-2026-12-05/review.json). 전체 백엔드538개 중527통과/11조건부skip, 실패0; bootJar통과.

서버를 tmp/runtime-b679/scrollfact.jar로 반영했다. 진행 작업0과 DB백업, 기존 profile행/status 동일을 확인했고 Groq 로더를 사용했다. 프론트 디자인/계약 변경없음. API 인수인계 ZIP도 갱신했다. 남은 목표 감사: 단일 네이버 실연결 외의 플랫폼별 의미 단위·댓글 연결, 실패/취소 후 사용자가 재개하는 전체 흐름, 외부 근거 포함 원문에서 미검증 의미 유지에 대한 최신 통합 증거를 점검해야 한다. 공개 다중 사용자 인증과 2단계 외부 검증은 명시된 미구현 범위이며 이번 목표 완료로 포장하지 않는다. 목표 진행 중.

## 설치 확장 연결 완료 — B678 (2026-12-05)

기존 디자인을 유지한 original API 연결을 실제 Whale 확장에서 다시 검증했다. 네이버1274787의 본문16개→해설3개, 불러온 댓글3개, 이미지1개가 표시됐다. 일반 title 속성을 통한 댓글 편집기 감지 수정 후 ReplyGuard가 나타났고, Groq 제안→수동 적용→Command+Z 복원에 성공했다. 댓글은 게시하지 않았고 초안은 지웠다. Groq 실제2회 모두200, 1.373/1.479초. [실응답·호출·검토](../research/installed-flow-b678-2026-12-05/review.json).

API 연결 작업은 완료했지만 서비스 품질 목표는 계속 진행 중이다. ReplyGuard가 원문 내용을 외부 검증한 듯 “제가 확인한 바에 따르면/사실과 다릅니다”로 표현하고 기여 효과를 덧붙이는 한계가 남았다. 다음 개선은 출처 귀속과 사용자 입장 보존이며 전체 호출을 반복하는 대신 저장 사례를 사용한다. Windows 및 모든 사이트 검증은 하지 않았다. 실행 서버 B677, 기존 키·계정 유지.

## 별칭 대상 보존 개선 — B677 (2026-12-05)

CommentReadingContract와관점그룹지침에낯선이름·별칭을기사주제로교정하지않고원문표기를보존하는규칙을추가했다. 신원이불명확하면qualification으로드러내며입장자체는보존한다. 한/영오답교육은67개로갱신. 같은실패댓글3개+명시적개미투자자/미지별칭보라별대조2개를운영GeminiPerspectiveReader로한차례검증했다. 2HTTP모두200/6.5초,입력38049출력771. 재매이/개미투자자/보라별을별도그룹으로구분하고불명확한별칭의한계를기록했다. [검토](../research/referent-preservation-b677-2026-12-05/review.json). 단일표적검증이며모든댓글정확도보장이아니다.

전체백엔드검사+bootJar통과,프론트lint/build/check:extension/API14/feed6통과. 현재의견상세에commentInterpretations.qualification도기존caption스타일로표시한다. title=댓글입력창검출보완은직전B676수정과함께빌드됐다. 설치확장재로드후실ReplyGuard검증은다음필수항목이다. 서버는진행작업0을확인하고DB백업후tmp/runtime-b677/scrollfact.jar로교체했다. Groq로더사용/기존status와profile행동일확인. PID는tmp/runtime-b677/launcher.pid와server.log참조. 이전75312는종료됐다. 목표진행중.


## 실제 설치 확장 종단 검증 — B676 (2026-12-05)

Whale의 설치된 ScrollFact를 새로고침하고 실제 네이버1274787 페이지에서 일반 분석을 실행했다. 브리지/재생 없이 현재서버 original 결과가 화면에 표시됐다. 본문16→3해설/댓글3/이미지1,수동2문단하이라이트/관점게이지33.3%씩확인. 생성HTTP6회중200 5회/503 1회,기존재시도로복구하고호출한도대기후약82초완료. [실응답/검토](../research/installed-flow-b676-2026-12-05/review.json).

두 실제 문제를 발견했다. (1) Naver 댓글편집기는 contenteditable,title=댓글인데commentField가title을안읽어ReplyGuard미표시. 일반title속성감지를추가하고10테스트/lint/build/check:extension통과. 사이트하드코딩없음. 설치확장재로드후재검증은아직필요하다. 검토초안삭제/댓글게시없음. (2)원문댓글‘재매이는 한게 없쥬’를‘개미는 한 게 없다고 평가’로해석하여행위자변경. 명확한품질오류이며미수정. 모호한별칭을기사주제로치환하지않도록보완후저장입력으로표적검증해야한다. 전체서비스완료로선언하지않는다.

설정문구도현재통합분석Gemini지원/기존OpenAI reader설정보존/외부사실확인미실행으로바로잡았다. 현재서버75312유지. 마지막브라우저는Naver분석결과열림,댓글입력란빈상태. 이번빌드의ReplyGuard title수정은아직설치확장에재로드하지않았음.


## original API 실제 화면 연결 — B675 (2026-12-05)

사용자가 기존 디자인을 유지하며 직접 API 연결까지 구현하도록 명시했다. 확장 useUpload의 일반 분석은 이제 mode=original을 전송한다. 프로필 mode는 기존 reader/diagnostic 저장 계약을 유지하고 diagnostic은 변경하지 않는다. Gemini original 지원이 필요하며 OpenAI로 자동 하향 전환하지 않는다.

readingUnits를 글의 흐름 해설과 현재 문단의 연결 해설로 사용한다. sourceBlocks는 원문별 확인 포인트/이미지 설명에만 사용하며 해설로 대체하지 않는다. 원문 문단 단위 이동/기존 하이라이트 CSS/원문보기 기본 접힘을 유지했다. ReplyGuard에는 원문·댓글·관점 및 sourceIds로 연결된 해설을 전달한다. 새 operation 진행표시와 구조화된 실패의 사용자 복구 안내, 2초 순차 폴링을 반영했다.

검증: 실제 저장 original 본문+댓글/실제기사/이미지 응답 3종을 런타임 검증기에 통과시키고 잘못된 원문참조·해설누락·기사발언의 가짜 댓글관점을 거부한다. API14/피드6/ReplyGuard9 검사, lint/build/check:extension 통과. IAB에서 운영 Reader+ContentController에 저장 실응답을 재생하여 4원문→2해설, 수동 2문단 하이라이트, 댓글4개25%씩 게이지, 댓글 원문 하이라이트를 확인했다. Chrome 메시징과 HTTP응답은 검토용 브리지/재생이며 설치된 확장의 live AI 종단검증으로 계산하지 않는다. 추가AI0, 서버·계정·키 변경없음. 검토화면은 tmp/original-ui-b675로 보존하고 배포 frontend에서 제거했다.


## 새 목표와 API 계약 정립 — 2026-12-05

사용자는 시험 단계보다 한 단계 높은 **제한적으로 서비스 가능한 수준**을 새 목표로 요청했다. 먼저 API 사용법을 정립해 프론트 개발자에게 넘기고, 그 뒤 품질·안정성 개선을 재개한다. 과거 B665의 연구 종료는 이 새 목표의 완료가 아니다.

API 문서 시작점: `frontend/docs/api-handoff/START-HERE.md`. 현재 구현15경로, 원문통합original과Groq ReplyGuard의서로다른설정, 비동기상태/실패/취소,원문·의견·이미지매핑,타입/복사용클라이언트/합성예시를정리했다. 예시6개JavaDTO필드/원문참조/TypeScript일치,참고클라이언트12테스트/기존API11테스트통과. lint/build/check:extension통과. 외부AI호출0/런타임UI·백엔드변경없음. ZIP은output/frontend-handoff에있다.

다음 개선은 사용자별로컬서버의제한적서비스를우선기준으로삼는다. 현재프로필은서버공유이며인증/결과소유권보호가없으므로공용인터넷서비스준비완료로간주하지않는다. 새목표에서는사용자가직접완료할수있는본문+댓글전체흐름,실패후복구/설정유지,실제자료품질과명시된지원범위를완료기준으로검증해야한다. 추가기능/외부검증API를무한히붙이는것으로대체하지않는다.

## 실행 경로 일관성 — B674 (2026-12-05)

Docker 기본compose에는Groq키전달이없어ReplyGuard가빠지는것을확인했다. 선택compose.reply-guard.yaml을추가하고macOS/Windows시작스크립트가.env.groq존재시에만이를함께사용하도록했다. 기존본문서버/볼륨/loopback설정유지,키파일이미지포함없음. 직접Gradle실행은.env.groq자동로딩이아님도시작문서에명시했다.

[검증](../research/launch-consistency-b674-2026-12-05.json):sh구문/키파일유무분기/실패전파3검사통과,Compose병합config--quiet통과,WindowsCRLF정적검사통과. Windows실행/Docker이미지재빌드미수행이며현재Java서버변경없음. 추가API0. 기존메인프론트reader모드/신규original소비연결은프론트인수항목으로계속명시한다. 목표진행중.

## ReplyGuard 위젯 연결 확인 — B673 (2026-12-05)

B666original실응답의sourceBlocks→ReaderLink.blocks매핑과B672Groq실응답을실제linkedContext/checked/mountReplyGuard에연결한검토화면을IAB에서확인했다. 댓글textarea감지/원문대조/제안표시/수동Tab·Enter적용/Command+Z원문복원통과. 추가AI0. 이는저장실응답재생검사이며현재새프론트original라우팅전체연결을완료한것은아니다. [근거](../research/reply-widget-b673-2026-12-05.json). API인수인계ReplyGuard문서에정확한매핑추가. 임시frontend페이지삭제/검토용페이지tmp보존. 다음은기능별제한적서비스준비도와프론트인수항목최종정리. 목표진행중.

## ReplyGuard 실행 연결 복원 — B672 (2026-12-05)

실POST에서reply_guard_not_configured를확인했다. 기존무시된.env.groq는있지만B669의직접java실행이키파일로딩을생략한회귀였다. `scripts/run-backend-with-groq.py`에--jar/--java를추가하고같은검증JAR를해당실행기로재시작했다. 현JavaPID75312/launcher75311,기존메인profile/status동일. 이후서버교체도반드시Groq로더를사용할것. 키값출력/파일수정없음.

실Groq2회:범위오해1.888초 needed=true,정확한의견차이0.873초 needed=false. 원문/초안인용일치,자신의연장찬성유지. 감사/추가질문은제안에덧붙었으므로수동확인적용유지. [실응답/원인/검토](../research/reply-guard-runtime-b672-2026-12-05/review.json). 지침수정/반복튜닝없음. API문서의실행방법도보완했다. 전체입력창감지→제안적용UI는아직미검증이며목표진행중.

## 브라우저 캡처→이미지 분석 확인 — B671 (2026-12-05)

실제 네이버 기사 사진을 쓰는 별도 검토 화면에서 운영 `serializeUpload` 함수를 브라우저 버튼으로 실행해 다운로드한 HTML을 original HTTP에 보냈다. 사진로딩860px확인→표시사진1개선택/hidden사진제외→서버이미지준비→Gemini이미지설명→원문selector/캡션유지까지12.2초에완료했다. 생성2회모두200. 육안으로KRX전광판/종목표/앞쪽흐린인물설명을대조했다. [캡처/실응답/검토](../research/image-capture-b671-2026-12-05/review.json).

이것은 실제캡처함수와이미지분석의연결검증이며임의실제사이트확장주입·사이드패널전체UI성공선언은아니다. 기존숨김필터를풀거나특정사이트하드코딩하지않았다. 운영코드변경없음. 임시Vite5178서버중지/임시frontend검사파일제거완료. 다음은ReplyGuard실연결과프론트original소비범위/지원제한/복구에대한최종감사를진행할것. 목표진행중.

## 실제 기사 통합 확인 — B670 (2026-12-05)

사용자가 지정했던 네이버1274787 저장HTML을 현재original HTTP경로로1회 분석했다. 본문16개→3흐름,20.3초,생성2회HTTP200. 주요수치/2일기준/조건/계획/발언귀속을 검토했고 원문ID·인용 연결이유효하다. 댓글없는저장본에서의견을만들지않았다. B667operation이requesting동안reading_body→reading_sources로보존되는실제응답을확인했다. [실응답/검토](../research/actual-article-http-b670-2026-12-05/review.json).

이미지는0개였는데저장rawHTML의img1이display:none인반면실제IAB방문에서는src로드/complete=true/860px/display:inline이었다. 숨긴이미지를무작정포함하도록파서를바꾸지않았다. 이번실행을이미지통합성공으로계산하지않고렌더링된확장캡처→서버이미지입력검증을다음항목으로남긴다. 신규프론트/ReplyGuard전체흐름도아직미검증. 모델튜닝/자동반복없음,새목표진행중.

## 실행 서버 반영 — B669 (2026-12-05)

기존 DB의 비공개 복사본을 새 서버로 열어 failure_json nullable 컬럼 자동추가, 암호화 프로필 행 완전 동일, 키/모델 복원을 확인했다. 진행 중 작업0을 확인한 뒤 원본DB를 비공개 백업하고 실행 서버를 B667/B668 검증 JAR로 교체했다. PID74402,고정JAR `tmp/runtime-upgrade-b669/scrollfact.jar`. 기존profile/status 응답이 재시작 전후 동일하다. 이후 빌드로 실행 JAR를 덮어쓰지 말것.

실HTTP 빈본문 요청은 status failed/error 및 failure(code=no_passages,httpStatus=422,action=review_input)를 반환했고 저장값도 일치했다. 검토 작업은 삭제했다. providerHttpStatus는 해당 정보가 없으면 전역non_null설정에 따라 생략되므로 TS도 선택 필드로 바로잡았다. 추가AI호출0. [검증 기록](../research/runtime-upgrade-b669-2026-12-05.json). 기존 B663 실행/PID70593 기록은 과거 상태다. 프론트화면연결/실제사이트이미지/ReplyGuard전체흐름은여전히남아있으며새목표는진행중이다.

## 실패 복구 API 보완 — B668 (2026-12-05)

비동기 작업 실패에 선택 `failure:{code,httpStatus,providerHttpStatus,action}`를 추가했다. 기존 `error` 문구/폴링HTTP200은 유지한다. provider HTTP를 문자열 파싱 없이 보존하고 설정 확인·나중 재시도·수동 재분석·입력 확인·문의 안내를 구분한다. 자동 재호출은 추가하지 않았다. 진단은 새 nullable TEXT `failure_json`에 저장하며 과거 실패 행에는 failure가 없을 수 있다. 내부 오류/시간초과/서버재시작도 고정 코드를 제공한다.

전체537개 중527통과/10선택생략,bootJar성공. 처음에는 테스트용 모의 객체 설정에서 NPE가 나 수정했고 최종 전체 검증은 통과했다. API타입/예시/참고클라이언트13검사통과. [근거](../research/job-failure-b668-2026-12-05.json). 문서·타입·최신ZIP 갱신,추가AI0회. 실행서버/사용자DB는 변경하지 않았다. 다음은 기존 DB 복사본에서 nullable 컬럼 자동추가를 확인한 후 B667/B668을 함께 안전하게 실행서버에 반영하고 실제 흐름 검증을 진행할것. 목표는계속진행중.

## 진행 상태 API 보완 — B667 (2026-12-05)

`WorkProgress.operation` 선택 필드를 추가했다. original의 reading_body/reading_sources/reading_opinions를 내부 requesting·rate_wait·retry_wait·validating·repairing 중에도 유지한다. 기존 stage와 10필드 생성자는 보존하며 기존 모드에는 operation을 임의로 붙이지 않는다. reading_sources는 외부검증이 아니라 원문 구절/이미지 분석이다. API 타입·문서·배포 ZIP도 갱신했다.

전체 백엔드533개 중523통과/10선택생략/실패0,bootJar성공. API15경로/6예시/strict타입검증과클라이언트12검사통과. [검증 기록](../research/progress-operation-b667-2026-12-05.json). 추가AI호출0. 실행서버의JAR를덮어쓰지않도록별도 `/private/tmp/scrollfact-b667-build`에빌드했다. 서버재시작·기존화면변경은아직없다. 다음실행서버반영시실행중작업과계정보존을확인할것. 목표는계속진행중.

## 제한적 서비스 통합 검증 — B666 (2026-12-05)

실행 중인 서버에서 실제 multipart `mode=original` 요청 한 건을 완료했다. B659 합성 본문4/댓글4를 HTML로 올려 22.5초 내 본문2흐름/의견4그룹/원문 및 인용 연결/미검증 상태를 확인했다. Gemini 생성4회 모두HTTP200, 입력72,845/출력3,265토큰. 댓글 해석과 묶기의 공유 호출 예산 때문에 attempt=2가 보이지만 이번 실행은503재시도가 아니다. 동일 snapshot 재전송은 기존 완료ID를 반환했고 추가 생성 없이 삭제204/조회404도 확인했다. 사용자 분석·계정·키는 변경하지 않았다.

[실응답·검토·검증 근거](../research/limited-service-http-b666-2026-12-05/review.json). 합성 사례의 단일 종단 성공이며 실제 여러 사이트/이미지/신규 프론트/ReplyGuard 사용자 흐름 완료를 뜻하지 않는다. 댓글4 그룹명에 약한 인과추정 표현이 있지만 미정 입장·원문은 보존돼 비차단으로 기록했다. 추가 프롬프트 반복 연구는 하지 않았다. 다음은 운영 진행 상태가 본문/자료/댓글 단계를 구별하도록 보완하고 실제 캡처와 실패 복구를 검증한다. 새 서비스 목표는 계속 진행 중이다.

## 이번 품질 연구 마무리 — B665

사용자의 최신 실사용 기준으로 연구·개선 작업을 마무리했다. [완료 근거와 한계](../research/completion-audit-b665-2026-12-05.json)를 기준으로 한다. B664에서 과거 중요 오류 세 건이 재발하지 않았고, 새 B658·B659·B661 자료도 핵심 내용·관점 검토를 통과했다. 표현상 경미한 문제는 수용한다. 최신 서버에는 66사례 교육과 원문 연결 개선이 반영되어 있다.

이는 모든 글의 무오류, 제공자 안정성 보장, Context Guard 운영 기능 완성 선언이 아니다. Context Guard 연구 후보의 한계, 별도 외부 검증 API 미구현, 프론트 original 연결 필요성은 후속 구현 항목으로 명시했다. 추가 지침 튜닝이나 모델 순회 실험은 자동으로 이어가지 않는다. 사용자가 새 문제를 보고하면 보존된 원문·실응답으로 재현하고 필요한 범위만 수정한다.

## 2026-12-05 현재 실행 상태 — B663 기준

- 로컬 8080 서버를 최신 검증 빌드로 재시작했다. 기존 계정·모델·저장된 키 설정 복원을 확인했다. 아래 과거 기록의 ‘서버 미재시작’은 당시 상태다.
- 본문 의미 단위 해설과 댓글 입장·이유·조건은 `mode=original` 통합 계약으로 제공한다. 기존 확장 화면은 아직 `reader`를 사용한다. 프론트 연결 기준은 [API 인수인계](../../frontend/docs/api-handoff/README.md)다.
- 운영 지침은 한국어다. 영어 비교에서 추가 이득이 확인되지 않아 영어판은 연구 후보로 남겼다. 실제 요청에는 현재 **66개** 오답 교육 사례가 포함된다. 입력 토큰 부담이 있으므로 의미 정확도 향상과 동일시하지 않는다.
- 새 자료 B658의 조건·행위자·기호·불확실성 보존, B659의 본문·댓글 해석, B661의 저장 해석 기반 관점 묶기는 실사용 완화 기준으로 사용 가능했다. B659는 연구 요청 예산으로 전체 작업이 중단됐으므로 B661을 합쳐 단일 통합 성공으로 계산하지 않는다.
- 최신 전체 백엔드 검증: **531개 중 521개 통과, 10개 선택 생략**, 실패 0, bootJar 성공. 시험 성공은 모델 의미 정확성 보장이 아니다.
- 원문 분석은 `not_requested`(확인하지 않음) 상태를 유지한다. 별도 2단계 외부 검증 API와 Context Guard 운영 통합은 아직 미구현이다.
- [최근 답변 직접 비교](../../output/quality-review/final-review.html), [모델 관측 통계](../../output/quality-review/model-observations.html). 최신 비교 화면은 서로 다른 실행의 저장 결과를 구분해서 보여준다.

## 2026-12-05 최신 마감·품질 기준 — 이전 무기한 연구 지시보다 우선

사용자가 경과 21시간 55분 40초 시점에 **총 24시간 안에 이번 작업을 정리**하도록 요청했다. 완벽한 문장별 일치 대신 주요 흐름·서로 다른 관점·원문 연결의 유용성을 우선하고, 심각한 의미 오류와 사소한 표현 문제를 구분한다. 아래 과거 기록의 ‘시간 제한 없이’, 모든 세부 누락을 전체 실패로 보는 기준은 최신 지시가 아니다. 마감 때문에 미구현 기능을 완료로 표시하지 않는다.

현재 지침/모델을 고정하고 남은 통합 확인·인수인계에 집중한다. [실사용 검토 기준](../development/ai-answer-guidelines.md)과 [B643 재평가](../research/practical-acceptance-b643-2026-12-05.json)를 따른다. B640 한국어 및 B641 후보 응답은 표현 개선 메모를 남기고 사용 가능으로 분류. B642는 핵심 흐름·원문 연결이 작동하나 신청서 작성 조건의 의미 변경을 별도 중요 오류로 기록. 전체 시스템 품질 성공률이나 독립 평가로 환산하지 않는다. 추가 API 0회, 운영 코드·프롬프트·모델·서버 변경 없음.

## 2026-12-05 프론트엔드 개편

다크 모드에서는 웹과 확장 모두 assets/branding/scrollfact-logo-dark.png를 사용한다. 원본 심벌과 투명도, 크기를 보존하고 글자만 흰색으로 바꿨다. 흰 배경을 덧대지 않는다.

사용자가 이번 프론트 변경을 요청했다. 아래 12월 3일의 프론트 수정 제한은 당시 연구 범위다. 전달받은 Scroll Project.HTML을 바탕으로 웹 기본 화면을 고정 예시로 교체했다. 이전 기본 화면은 legacy.html로 옮겼고 festival 등 실험판은 유지했다.

실제 확장은 reader.html과 content/controller.ts를 사용한다. 분석·모든 관점·설정 북마크, 접기, 원문 선택, 다크 모드, 관점별 비율을 적용했다. 실제 reader 응답에는 통합 해설이 없어 문단별 해설을 모아 표시한다. 별도 AI 호출이나 외부 검증을 추가하지 않았다. 계정·모델·전송 점검 및 기존 Reply Guard 연결은 유지했다. Reply Guard 추가 통합은 후속 범위다.

lint, build, check:extension 및 API 11건·feed 6건·Reply Guard 9건 통과. 브라우저 실행 제한으로 실제 화면과 확장 상호작용은 미확인이다. 다음 확인 대상은 확장 재로드 후 북마크 전환·원문/댓글 선택·다크 모드와 답글 위젯 동시 표시다. 기존 연구 및 미커밋 변경은 보존했다.


## 2026-12-03 두 번째 연구 진행 중 — 최우선 방향

사용자는 작업을 두 단계로 분리하기로 했다. 첫 단계는 원본 글 정리·의견 분석이며 외부 근거 판단을 실행하지 않아 사실 확인 상태는 **확인하지 않음**이다. 별도 사용자 동작에서 외부 근거 판단을 실행해 심층 분석으로 들어간다. 시간 제한 없이 첫 단계의 내용·조건·발언자 보존 및 관점 파악 품질 연구를 계속한다. 무료 모델·키 사용 조건과 프론트 수정 금지는 유지한다.

현재 코드에서 reader/narrative의 외부 fetch를 분리하고 not_requested 상태, 링크 주소 보존, 원문 전용 파서를 추가했다. 실제 Rust HTML은 링크42개를 지우지 않고66개 원문으로 추출된다. 외부 근거가 없는 스키마에는 확인하지 않음/의견만 허용하며 서버 검증을 유지한다. 기존 이미지·댓글 수집은 유지한다. 세부 계약은 [원문 분석의 두 단계](../development/original-content-analysis.md). 2단계 새 API·버튼은 아직 미구현이다. 서버8080 재시작/커밋은 하지 않았다.

R2 연구는 기존 ignored 연구 폴더에서 r2- 접두사로 입력·출력·계획을 구분하며 이전 연구 파일을 덮어쓰지 않는다. 기존 전체 ledger에 이어 기록하므로 회차 집계는 r2- 라벨만 따로 계산한다.

R2-B14까지76작업/88HTTP. 본문 지침 길이·예시·문체·모호성 보존을 대조했지만 날짜 역할, 평가의 단정, 기능 설명 누락이 남아 후보 프롬프트는 미채택이다. 연구 전용 SemanticGroupResearch는 비연속 원문 ID 소유권을 검증하며 예고와 상세계획을 함께 읽는 구조를 실험했다. 누락·중복·다른 단위 참조는 거절하나 의미 정확성을 보장하지 않는다. 운영 원문 스크롤/프론트에는 미적용이다. TUI의 latest 대상 추측과 NASA의 가능성→확정·조사대상 누락은 새 수동 대조 기록에 남겼다. 기존 댓글 줄바꿈 옵션도 기본 false다.

운영 보완: 명시적 analyzeNarrative 메서드에도 외부 sources 차단을 적용해 최초/503 재시도/구조 복구 모두 1단계 원문 해설로 유지한다. 지침의 외부 자료 비교 문장을 제거하고 확인하지 않음을 명시했다. 기존 계정/키/503정책 보존, research-3 미사용. 전체 회귀 216개/208통과/8선택생략/실패0 및 bootJar 성공. 운영 서버8080 재시작/프론트수정/커밋 없음. 다음은 지침을 더 늘리는 대신 모호한 값의 대상과 평가/가능성의 주체·범위를 입력·검토에서 보존하는 방법을 연구한다. 이전 전체 재작성 검토의 과잉 수정 실패도 고려해야 한다. [R2 기록](../research/original-content-study-2026-12-03.md), [본문 수동대조](../research/original-content-narrative-reviews-2026-12-03.json), [R2 집계](../research/original-content-usage-through-b14.json). 연구 계속 진행 중.


추가 R2-B15~B18: 총92작업/104HTTP. 예시와 실제값을 분리한 연구용 templateExampleHints는 TUI의 환경 추측을 해결하지 못해 미채택. 개별 주장 충실도 진단은3.5에서24/28사전 기준 일치, 정상14개 오탐0이나 모호한latest와Caltech 관리대상 변경을 반복 누락했다.3.1은11/14,3.5 관계 분리12/14로 개선근거 없음.2.5 Flash는 공식 무료 제공 확인 후 무료프로젝트에서2회404; 추가호출/모델전환 없음. 독립 연구 평가이며 원문 진위 인증이 아니다. [충실도 대조](../research/original-content-fidelity-reviews-2026-12-03.json), [B18 집계](../research/original-content-usage-through-b18.json). 전체 회귀218개/210통과/8선택생략/실패0,bootJar성공. 다음은 묶음검사/단독검사의 입력 단위와 영어원문→한국어해설 언어 차이를 분리해 관리대상 오독 원인을 확인한다. SummaC·AlignScore 저자 초록을 읽고 설계 가설만 기록했으며 해당 모델 도입이나 한국어 효과는 검증하지 않았다. 연구 계속 진행 중.


### 추가 R2-B19~B25: 조건 보존과 복수 대상 의견 비교

R2 누적121작업/133HTTP. B19 단독 원문-해설 언어 비교는6개 중5개 사전 기준 일치였지만 한국어 원문의 관리대상 변경을 놓쳐 검증기로 미채택. 연구 전용 PositionClusterResearch는 입장ID를 정확히 한 번 배정하고 서버가 해석·원문·이유·조건을 복원한다. 입장 수와 댓글 수를 따로 세며 사람 수로 표시하지 않는다. 운영 analyzePerspectives의 한 댓글 한 그룹 계약을 아직 대체하지 않았다.

B23 v4는 짧은 번역 포럼의 비공개초안 제외를 조건부 찬성에 붙이는 데 두 번 성공했고 새 앱 사례도 와이파이/사진제외/긴급보안 조건을 보존했다. 그러나 B24 같은 포럼의 target 경계가 반복 간 달랐고 B25 실제 긴 토론 전체/단독에서 v2/v4 모두 선택 안내·악용 조건부 신고를 누락하거나 의무 행동으로 바꿨다. v4 운영 기본 채택 보류. 다음 연구는 행동·조건의 원문 목록과 해설 대응을 검사하되 기존 coverage 거짓 통과를 회피하는 방법이다. 의미 완전성은 미해결이며 목표는 계속 진행 중.

[누적 집계](../research/original-content-usage-through-b25.json), [의견 검토](../research/original-content-opinion-reviews-2026-12-03.json), [상세 일지](../research/original-content-study-2026-12-03.md). 두 무료 프로젝트만 사용, research-3 미사용. B24 추출은 API1회 성공 뒤 중복 생성 클래스 때문에 Gradle 실패했으므로 재호출하지 않았다. 이후 임시 init script `/private/tmp/scrollfact-r2-build.gradle`로 산출물을 `/private/tmp/scrollfact-r2-build`에 분리하여 검사했다. 프로젝트 빌드 설정 변경 없음.

전체 회귀7:219개/211통과/8선택생략/실패0/오류0 및 bootJar 성공. XML은 `/private/tmp/scrollfact-r2-build/backend/test-results/test/`. 운영8080재시작·커밋·프론트수정 없음. 계정·키·503정책 보존. 사용자 단계1은 내부 호출 횟수와 무관하게 외부검증 없음/확인하지 않음이며, 단계2 외부근거평가는 별도 사용자 작업이다.

### 추가 R2-B26~B28: 긴 원문의 분담 읽기와 행동 양태

R2 누적129작업/141HTTP. CommentWindowResearch는 원문 전체를 문맥으로 보존하고 빈 줄 경계로 처리 범위만 나눈다. B26 실제 긴 토론에서 조건부 신고는 복원했지만 선택성·행동 합침 오류가 남았다. B27 새 합성 아카이브 댓글은 전체 분석이 기준을 보존했으나 분할이 제안 강화·미검증 설명 누락을 만들었다. 분할 기본 채택 없음.

CommentActionsResearch는 actor/action/modality/condition/exception/sourceQuote 연구 계약이며 해당 댓글의 연속 인용을 검사한다. B28은 선택 댓글을 복원했지만 신고와 선택적 의심 언급을 합쳤고, 'A와 B일 때만 실행'을 required로 분류했다. 필요조건을 조건 충족 시 실행 의무로 바꾸면 안 된다. close vote 번역 오류와 이유→조건 이동도 확인했다. 다음 연구는 prerequisite/trigger 및 허용/의무 구별과 양태가 다른 행동의 결합 방지이며 기존 긴 토론과 다른 도메인에서 검증해야 한다. 행동 목록은 의견·이유·미정·해설 전체를 대체하지 않는다. 운영 기본 도입 없음.

[연구 일지](../research/original-content-study-2026-12-03.md), [집계](../research/original-content-usage-through-b28.json), [의견 검토](../research/original-content-opinion-reviews-2026-12-03.json). 이번8작업/8HTTP, 무료 research-2 사용. research-3 미사용. 전체 회귀8:221개/213통과/8선택생략/실패0/오류0,bootJar성공. 산출물은 임시 빌드 경로 유지. 프론트 변경·8080재시작·커밋 없음. 계정·키·503정책 보존. 단계1 외부 검증 없음/확인하지 않음, 단계2 별도 사용자 작업이라는 계약 유지. 연구 목표는 아직 미완료이며 계속 진행 중.

### 추가 R2-B29~B30: 전제조건·양태·부정 범위

R2 누적137작업/149HTTP. 연구 actionConditions 옵션은 restricted와 conditionRole을 추가하며 이전 계약은 기본 그대로 유지한다. B29 최소 영어/한국어 대조에서 only-after와 if-must/if-may를 구별했고 아카이브의 실행 전제 두 개도 유지했다. 그러나 긴 토론에서 신고와 선택적 의심 언급을 합쳤고 언어 지침도 일부 어겼다.

B30 무료3.1 비교와3.5 반복:4HTTP 모두200이나3.1 긴 토론/아카이브는 none 역할에 비어 있지 않은 condition을 넣어 검증 실패했다. API 장애와 구분한다.3.1은 의무적 공개 프로필 제안 반대를 프로필 생성 금지로 잘못 옮겼고,3.5 반복은 신고+의심 언급을 함께 optional로 바꿨다(앞선 결과는proposed). 짧은 대조 개선만으로 기본 도입하지 않았다. 다음은 양태가 다른 행동의 결합과 '행동 금지/의무화 반대'의 부정 범위를 고정 대조로 검증하고 본문 해설에도 적용되는지 확인한다. 행동 목록은 전체 의견·설명·이유를 대체하지 않는다.

[일지](../research/original-content-study-2026-12-03.md), [집계](../research/original-content-usage-through-b30.json), [의견 대조](../research/original-content-opinion-reviews-2026-12-03.json). 이번8작업/8HTTP, 확인된 두 무료 프로젝트만 사용/research-3미사용. 전체 회귀9:222개/214통과/8선택생략/실패0/오류0,bootJar성공. 임시 빌드 경로 유지. 프론트·8080·계정·키·503정책 변경 없음. 커밋 없음. 단계1 원문 분석/확인하지 않음과 별도 사용자 단계2 외부 근거 판단 계약 유지. 연구 목표는 아직 미완료다.

### 추가 R2-B31~B33: 실제 본문 해설 경로와 조건 보존

R2 누적149작업/164HTTP. 이번12작업/15HTTP. B31 실제 GeminiNarrativeReader에서 기록관6문단을3흐름으로 묶고 주요 대조를 보존했으나 본인확인의 일부 경우/공개게시 구분이 약해졌다. 합성 아카이브는 행동 목록보다6개월·선택성·계정 유지 구별 등 내용 보존이 좋았다. Naver는2HTTP 구조 복구 뒤에도2일 집계 기준을 누락했다.

B32 동일 연구 경로에서 운영 프롬프트와 범위 보존 원칙 두 문단 추가를 비교했다. 기록관은 양쪽 모두 핵심 구분을 보존해 반복 편차가 확인됐다. 아카이브 scope는 '입장을 설명하지 않음'을 '태도에 영향을 주지 않음'으로 확대했다. Naver양쪽은 연속 단위 밖 참조, scope는 종료 경계 역전까지 발생했다. 지침 추가 기본 도입 보류. 본문 의미 보존과 연속 원문/재구성 흐름의 계약 문제를 함께 해결해야 한다. 단순히 연결 검사를 풀어 의미 실패를 숨기면 안 된다.

B33 gemini-3.8-flash를 확인된 무료existing에서 다시 확인했으나 기록관CLIENT_TIMEOUT2회/Naver503두회로 결과 없음. 품질 평가 불가이며 모델 기본값 변경 없음. research-3미사용. [일지](../research/original-content-study-2026-12-03.md), [본문 대조](../research/original-content-narrative-reviews-2026-12-03.json), [집계](../research/original-content-usage-through-b33.json).

전체 회귀10:222개/214통과/8선택생략/실패0/오류0,bootJar성공. 프론트·8080·계정·키·503정책 보존, 커밋 없음. 단계1 직접 메서드도 sources를 보내지 않는 현재 동작에 맞춰 의미 단위 계약 문서를 정정했다. 단계2외부 근거 판단과 분리 유지. 목표는 미완료이며 연구 계속 진행 중.

### 추가 R2-B34~B37: 역할 질문 기반 최소 수정의 제한된 성공

R2 누적164작업/179HTTP. 이번15작업/15HTTP. Q74 숫자 힌트의 역할 보존 실패와Q34/Q36 질문 검사의 근거를 읽고 현재 출력에 재검증했다. ReadingQuestionResearch.probeInput은 passages/questions의id/text만 요청에 남겨 sourceAnswer/expected/다른 버전 원문 누설을 막는다. 중복ID도 거절한다. 질문 자체에 정답이 들어가는지는 별도 검토가 필요하다.

B34합성은 날짜 역할을 구별했으나 실제 원문2일을not_stated로 읽었다. B35부분 날짜/지시어 원칙은 원문2일·해설not_stated를 구별하면서 발표일만 있는 대조본을 종료일로 추정하지 않았다. NarrativeEditResearch의 선택적 questionGaps는 진단된paragraphId/sourceId쌍만 수정하고,빈gap에는 어떤 수정도 허용하지 않는다. 이 모드에는 숫자 문자열 힌트를 섞지 않는다.

B36실제기사에2일…이날까지 연결,합성에10일까지 집계 범위를 복원했다. 다른 문단·제목·ID는 복사됐고 충실한 대조본은 전체동일했다. B37수정본만 독립QA로 읽었을 때2일/10일 및 다른 시점·관계가 유지됐다. 고정 질문과 작업AI의 원문 대조에 근거한 두 사례 성공이며,자동 질문 생성/완전성/다른 분야까지 검증한 것은 아니다. 운영 기본 미연결. 다음은 이 방법을 다른 내용·조건·발언자 누락에도 검증하고 질문 선택의 누설·누락 문제를 해결해야 한다.

[일지](../research/original-content-study-2026-12-03.md), [질문 대조](../research/original-content-question-reviews-2026-12-03.json), [집계](../research/original-content-usage-through-b37.json). 전체 회귀11:224개/216통과/8선택생략/실패0/오류0,bootJar성공. 두 무료 프로젝트만 사용/research-3미사용. 프론트·8080·계정·키·503정책 변경 없음,커밋 없음. 단계1확인하지 않음/단계2별도외부검증 유지. 연구 목표는 미완료다.

### 추가 R2-B38~B40: 질문 검사 자체의 사각지점

R2누적175작업/190HTTP. 이번11작업/11HTTP200, QA구조통과9/실패2. B38발언자교환은 구별했으나 실제해설QA는 Markdown강조 제거 인용으로 구조실패했다. 직책 추가가 아니라 구분자 제거였음을 입력 대조로 정정했다. B39 NASA전체해설QA는 후반의 올바른 가능성 설명만 골라 도입부 확정형 오류를 놓쳤다. 도입부 단독진단은 확정형으로 읽었다. B40모든 관련진술 대조 지침도 이 문제를 해결하지 못했고 날짜 인용 축약 오류가 추가됐다. 후보 운영미채택.

ReadingQuestionResearch는 QUOTE_MISMATCH/UNKNOWN_BLOCK과 정확한 배열 위치를 기록하고 내용은 로그에 넣지 않도록 보완했다. Markdown강조 제거 재현 테스트 추가. 구조검사 완화 없음. 다음은 원문→해설 정보 보존과 해설→소유원문 개별 주장 충실도를 분리하여, 전체QA가 국소 단정을 가리는 문제를 검사한다. 기존B19관리대상 거짓음성과 정상설명 오탐도 반드시 회귀대조에 포함한다. QA도 '요청'을 '해야'로 바꾸므로 답 자체가 의미 인증은 아니다.

전체 회귀12:225개/217통과/8선택생략/실패0/오류0,bootJar성공,diff검사통과. 두 확인된 무료프로젝트만 사용/research-3미사용. 프론트·8080·계정·키·503정책 보존,커밋 없음. [일지](../research/original-content-study-2026-12-03.md), [질문검토](../research/original-content-question-reviews-2026-12-03.json), [집계](../research/original-content-usage-through-b40.json). 1단계 외부검증 없음/확인하지 않음,2단계 별도사용자실행 계약 유지. 목표 미완료,연구 계속 진행 중.


### 추가 R2-B41~B43: 개별 주장 진단과 일괄 검사 실패

R2누적186작업/201HTTP. 이번11작업/11HTTP200,충실도구조통과10/실패1. B41문단별NASA/도입부단독은가능성→확정오류를놓쳤고 한국어관리대상변경도놓쳤다. 새작업실합성4대조는기준일치. B42실제문제문장만단독으로주면기존/반례지침모두검출했지만,반례지침은관리대상실패와정상비교구문오독을만들어미채택.

SourceFidelityResearch.input은 평가정답·메모를제외하고후보id/text/sourceIds와참조원문만전달한다. sentenceInput은BreakIterator로내부검사문장만분리하고공백포함전체문자/원문ID를보존한다. 연구옵션sentenceFidelity이며화면문단·스크롤·운영생성은그대로다. 두검증테스트추가.

B43전체NASA26문장검사는무료3.1이모두consistent,3.5는u1-p1/s1중복/u2-p1/s1누락으로실패했고판단도모두consistent. 기록관13문장은모두consistent로답했다. 단독문장진단효과가일괄검사에일반화되지않아운영미채택. 다음은같은문장의단독/작은묶음/전체묶음과관련없는원문혼입을분리하고반복편차를비교한다. 내용누락은별도방향검사를유지해야한다.

전체회귀13:227개/219통과/8선택생략/실패0/오류0,bootJar성공,diff검사통과. 두확인된무료프로젝트만사용/research-3미사용. 프론트·8080·계정·키·503정책보존,커밋없음. [일지](../research/original-content-study-2026-12-03.md),[충실도검토](../research/original-content-fidelity-reviews-2026-12-03.json),[집계](../research/original-content-usage-through-b43.json). 목표미완료,연구계속진행중. 1단계외부검증없음/확인하지않음,2단계별도사용자작업계약유지.


### 추가 R2-B44~B45: 검토 반복 편차와 생성 모델 비교

R2 누적 196작업/211HTTP. 이번 10작업/10HTTP200, 구조 통과8/실패2. B44 동일 문제문장의 단독/3개 묶음은 각2회에서 통과와 의미변경 판단이 한 번씩 엇갈렸다. 전체26개는 오류를 놓쳤고2차는 후보중복/누락도 발생했다. 단독검사의 안정성은 입증되지 않아 운영 자동검토로 채택하지 않는다. 중복후보의 정확한 배열 위치를 남기고 내용을 오류로그에서 제외하는 테스트를 추가했다.

B45 같은 지침으로 무료3.5/3.1 생성 비교.3.5 NASA는 최근분출/관리기관/시점역할을 보존했지만 긴 문단과 일부 모호한 가능성 범위가 남았다.3.1 NASA는 단위 밖 원문 참조로 구조실패, 열장비/최근분출 누락과 관리주체 모호함. 기록관3.5는 공개게시 구분 누락,3.1은 자발적허용/필요경우 누락 및 요청→의무 강화.3.1 전환 근거 없음. 다음은 생성전 대조·조건 보존을 다루되 기존 ReadingPlan(경계/목적),ReadingUnitResearchPlan(sourceFacts 인용)이 했던 실험·실패를 먼저 확인한다. 원문ID/인용이 있다는 것만으로 의미보존을 인증하지 않는다.

전체 회귀14:228개/220통과/8선택생략/실패0/오류0,bootJar성공,diff검사통과. 두 확인된 무료 프로젝트만 사용/research-3 미사용. 프론트·8080·계정·키·503정책 보존,커밋 없음. [연구 일지](../research/original-content-study-2026-12-03.md),[집계](../research/original-content-usage-through-b45.json). 1단계 외부검증 없음/확인하지 않음,2단계 별도 사용자작업 유지. 목표 미완료, 연구 계속 진행 중.


### 추가 R2-B46~B48: 원문 관계 안내의 생성 효과 미입증

R2 누적203작업/218HTTP. 이번7작업/7HTTP,모두구조통과. ReadingRelationsResearch는재서술계획대신원문의두구절과관계종류를검사한다. 입력은원문id/text만투영하며기대답/이전초안을제외한다. 출력의양쪽인용일치/중복을검사하지만관계의정확성이나완전성은보장하지않는다. relationGuidance는연구생성에만선택추가되며원문과함께검토할미검증안내다.

B46/B47 NASA계획은찬사와시간에치우쳐may/관리대상을놓쳤다. B47기록관은본인확인/공개구분을복원했다. B48 대조군과guided2는핵심조건보존, guided1은계획에있던구분을누락하고검색과정노출을기록노출로변경했다. 실제요청에계획10개·해당구분·sources0확인. 추가호출의이득미입증,운영미채택.

다음은같은NASA/기록관에지침을계속추가하지말고새공개본문·의견사례를수집해사전기준을작성한뒤기본생성품질을대조한다. 고정회귀와새사례를구별하고,새자료에서도재현되는실패를우선개선한다. 이전Q5/Q6/Q15/Q16/ClaimFrame계획실패기록을확인했으며같은시도를성공한새기능으로주장하지않는다.

전체회귀15:230개/222통과/8선택생략/실패0/오류0,bootJar성공,diff검사통과. 두무료프로젝트사용/research-3미사용. 프론트·8080·계정·키·503정책보존,커밋없음. [일지](../research/original-content-study-2026-12-03.md),[집계](../research/original-content-usage-through-b48.json). 1단계외부검증없음/확인하지않음,2단계별도사용자작업유지. 목표미완료,연구계속진행중.


### 추가 R2-B49~B50: 새로운 정책 문서·전체 토론에서 실패 재현

R2 누적208작업/224HTTP. 이번5작업/6HTTP,모두구조통과. 첫준비실행은headings문자열/배열형식오류로API전실패했으며호출집계제외. PEP387정책42블록/7365자와2020토론원글1+댓글33/33025자를새로수집했다. Discourse전체34개를확인하고인용문맥보존. 두문서시점을섞지않으며공개자료수집은서비스의외부사실검증이아니다. 사전기준은quality/r2-b49-review-criteria.json. 원문스냅샷/작성자매핑은ignored연구폴더에있다.

B49 실제GeminiNarrativeReader는핵심정책조건을보존했지만7단위7문단/최장1205자와번역오류. 실제GeminiPerspectiveReader는33댓글누락없으나상반입장을주제그룹에합쳤다. B50가독성지침은7문단그대로이며길이783자로줄이는과정에서가능할때조건/허용양태손실과코드음역이생겨미채택. B50첫해석고정후판단대상별묶음2회도모두컴파일러명시제안·반대(comment29~32)를같은그룹에넣었다.

다음은두입장의합침가능여부와공통대상/입장/이유를명시하는작은대조를검증한다. 새토론의상반제안을고정회귀로보존하고키워드금지목록으로하드코딩하지않는다. 초기해석의comment7부작용없음확정/comment32prescriptive오역도별도문제다. 한댓글한해석한계가남는다. 새사례는이제이미본회귀자료이며다시holdout으로부르지않는다.

전체회귀16:230개/222통과/8선택생략/실패0/오류0,bootJar성공,diff검사통과. 두무료프로젝트사용/research-3미사용. 프론트·8080·계정·키·503정책보존,커밋없음. [일지](../research/original-content-study-2026-12-03.md),[집계](../research/original-content-usage-through-b50.json). 목표미완료,연구계속진행중.1단계확인하지않음/외부검증없음과별도2단계계약유지.


### 추가 R2-B51~B52: 같은 주제와 같은 입장 구별

R2누적212작업/228HTTP. 연구용 PositionPairResearch는 정답 필드를 입력에서 제외하고 모든 쌍의 유일한 판단·연속 원문 인용·합침 시 공통 입장을 검증한다. 운영 경로 미연결. 실제4쌍/합성8쌍 사전 기준에서 기존 해석+댓글 전문 B51은10/12,12/12였고, 첫 실행이 조건 차이를 지우고 원문에 없는 절충안을 만들었다. 원문만 남긴 B52는 decision만 보면 두 번12/12이나 인용 줄바꿈/따옴표 변형으로 모두 구조 실패했다. 서비스 성공률로 세지 않는다.

다음은 서버 원문 구절 ID를 선택하게 하여 AI 인용 재작성 실패와 의미 판단을 분리한다. 초기 해석 제거 효과는 작은 반복으로 확정하지 않는다. 쌍별 판단은 전체 그룹의 다중 입장·이유 보존을 보장하지 않는다. [쌍 검토](../research/original-content-pair-reviews-2026-12-03.json), [집계](../research/original-content-usage-through-b52.json).

전체회귀232개/224통과/8선택생략/실패0/오류0,bootJar성공. 이번4작업/4HTTP200,구조통과2/실패2. 두 확인된 무료프로젝트만 사용/research-3미사용. 프론트·8080·계정·키·503정책 변경 없음,커밋없음. 1단계 외부검증없음/확인하지않음 및 별도 사용자2단계 계약 유지. 목표미완료,연구계속진행중.


### 추가 R2-B53~B57: 원문 참조·인용 화자 보존

R2 누적222작업/238HTTP. 이번10작업/10HTTP 구조 통과지만 의미 오류는 별도로 남았다. 연구 전용 PositionPairReferences는 시작/끝 원문 구절 ID를 서버에서 정확한 연속 문자열로 복원하고, 반대쪽 ID·역순을 거절한다. 선택적 quotedTexts는 원문에 존재하는 HTML 인용만 허용하며 authorId는 플랫폼이 제공한 값을 보존한다. 운영 경로·프론트 미연결.

B53 구절 ID만 사용한 기존12쌍은10/12,12/12였고 새8쌍은8/8. B54 무료3.1은10/12,11/12로 전환 근거 없음. B55 원본 HTML 인용 표시만 복원하면 두 번11/12이며 c23/c25의 안전 예외를 계속 합쳤다. B56 플랫폼 원본 작성자까지 추가한 두 회는12/12, B57 동일 작성자/다른 입장 및 다른 작성자/같은 입장 대조8개는8/8. 이 작은 비교로 전체 관점 품질이나 메타데이터 없는 플랫폼의 개선을 주장하지 않는다.

다음은 이 두 쌍에 프롬프트를 더 맞추지 않고, 원본 인용·작성자 메타데이터를 보존한 전체 토론 경로를 비교한다. 복수 입장 추출·이유·조건·전체 그룹 일관성과 본문 해설 품질은 미해결이다. 기존 GeminiPerspectiveReader는 이미 context.quotations를 전달하므로 연구 쌍 입력 누락을 운영 전체 누락이라고 주장하지 않는다. [쌍 검토](../research/original-content-pair-reviews-2026-12-03.json), [집계](../research/original-content-usage-through-b57.json).

전체회귀235개/227통과/8선택생략/실패0/오류0 및 bootJar 성공. 두 무료프로젝트만 사용/research-3미사용. 프론트·8080·계정·키·503정책 보존, 커밋 없음. 1단계 외부검증 없음/확인하지 않음과 별도 사용자2단계 계약 유지. 목표 미완료, 연구 계속 진행 중.


### 추가 R2-B58~B61: 전체 토론 전송과 복수 입장 누락

R2 누적231작업/250HTTP. 이번9작업/12HTTP. SourceAuthorsResearch는 알려진 원문 ID에만 원래 작성자를 연결한다. 전체33댓글 복수 입장 B58은3HTTP 모두400 INVALID_ARGUMENT. enum664값/스키마23698자였다. 공식 Gemini 문서의 복잡성 제한을 확인하고 연구용 CommentPositionRows로 전송 스키마862자를 만들었다. 입력58174자는 그대로이고 서버의 전 댓글 ID 유일성·완전성·구절 소유권 검사는 유지한다. 원인 가설이며 상세 제공자 오류 본문은 보존하지 않아 정확한400원인을 확정하지 않는다.

B59 대조33댓글/32입장(1HTTP), 작성자 후보1은33댓글/46입장(30초시간초과+200), 후보2는30초시간초과2회로 실패. c6 양태(MUST/SHOULD/MAY/SHOULD NOT) 누락·강화, c25 안전 예외 누락/감사 입장 생성. B60은 전체 원문을 문맥으로 보존하고5댓글만 상세 출력하도록 내부 분담 비교했으며 각각1HTTP/16~18초/12·15입장을 받았다. 안전 예외는 복원됐지만 양태·일부 범위·독립 대상 누락이 남았다. 부분 분석을 서비스 성공으로 반환하는 구현은 아니다.

B61은 연구 전용 attemptMs90000/budgetMs210000으로 무료3.8모델1작업 비교했으나 약4초 내503두 회로 결과 없음. 운영 정책 기본30000/90000은 유지. 다음은 복잡한 규정의 양태와 범위를 원문 구절별로 보존하면서 독립 판단 대상을 구성하는 방법을 검토한다. 과거 행동 목록의 결합/강화 실패를 반복하지 않도록 읽어야 한다. 전체 토론 수동 기준과 실패는 [검토](../research/original-content-whole-discussion-reviews-2026-12-03.json), [집계](../research/original-content-usage-through-b61.json).

전체회귀238개/230통과/8선택생략/실패0/오류0, bootJar 성공. 두 무료프로젝트만 사용/research-3미사용. 연구 후보는 운영 기본 미연결. 프론트·8080·계정·키·503정책 보존,커밋 없음. 1단계 외부검증 없음/확인하지 않음 및 별도 사용자2단계 유지. 목표 미완료.


### 추가 R2-B62~B66: 규칙 참조와 설명 조항 대조

R2 누적240작업/259HTTP. 이번9작업/9HTTP. 기존 줄바꿈 참조 B62는 한 회 인용문만 선택하여 실패, 다른 회는MAY/SHOULD를 보존했으나 안정적 개선 미입증. B63 자세한 설명/Markdown 목록 지시는 규칙 압축과 오역을 해결하지 못했다. CommentPositionClauses 연구 계약은 position을 text/quoteRefs 조항 배열로 받고 원문 참조를 검사한다. B64 두 회도12입장12조항/20입장20조항으로 다시 압축하고 MAY누락·감가상각 오역 등이 남았다. 기본 도입 없음.

B65 새 한국어 자료실 합성3댓글은10입장13조항으로 핵심 규칙을 보존했고 B66 기존 형식 대조/후보 반복도 모두 보존했다. 후보 효과로 세지 않는다. 기준과 input을 분리해 quality/r2-b65-reading-room.json에 보존했다. [조항 검토](../research/original-content-clause-reviews-2026-12-03.json), [집계](../research/original-content-usage-through-b66.json).

인용문만 입장 근거로 선택하는 오류는 QUOTED_ONLY_POSITION과 댓글/입장 인덱스로 기록하도록 보완했다. 새 고정 한국어 메시지를 ReaderValidationFailure에 추가했으나 원문 텍스트는 로그에 넣지 않는다. 기존 검증을 완화하지 않았다.

다음은 기술 댓글 몇 개에 지시를 더 누적하지 않고 본문 해설로 돌아간다. 짧은 원문 단락을 의미 흐름으로 묶되 날짜·조건·발언자·중요내용을 보존하고 원문 반복을 넘는 설명을 만드는지 실제 기사에서 확인한다. 기존 실패 회귀와 새 실제 자료/합성 자료를 구분한다.

전체회귀241개/233통과/8선택생략/실패0/오류0, bootJar 성공. 두 무료프로젝트만 사용/research-3미사용. 프론트·8080·계정·키·503정책 보존,커밋 없음. 1단계 확인하지 않음/별도 사용자2단계 외부검증 계약 유지. 목표 미완료.


## 2026-12-03 백엔드 AI 품질 연구 — 최신 결과

**결론: 상용 품질 미달.** 약 5시간 동안 백엔드 구현과 실제 생성 비교를 수행했다. 짧은 원문들을 의미 단위로 연결하는 경로는 구현했지만 실제 장문에서 날짜·조건·목록 범위가 바뀌거나 서로 다른 의견의 이유가 합쳐지는 문제가 남았다. 구조 검사 통과를 정답으로 보고하지 않는다.

- `mode=narrative` 업로드와 `GeminiReader.analyzeNarrative()`를 명시적으로 사용할 수 있다. 원문 ID/selector를 보존하면서 연속된 해설 단위 및 복수 해설 문단을 반환한다. 범위가 유효한 경우 실패 단위만 한 번 구조 복구한다. 본문 텍스트 전용이며 의견 게이지·5분류·이미지 분석을 대체하지 않는다. 기본 확장은 아직 이 모드를 요청하지 않는다.
- `GeminiReader.analyzePerspectives()`는 댓글을 먼저 읽고 별도 호출에서 묶는 명시적 메서드다. 두 번째 단계는 그룹만 선택하고 첫 단계 원문 참조·이유를 서버가 보존한다. **기본 reader·HTTP·프론트에 자동 연결하지 않았다.** 일부 합성 사례는 개선됐지만 실제 토론의 다른 이유를 같은 그룹에 묶는 오류가 남는다. 한 댓글의 여러 대상·입장을 한 그룹에만 넣는 현재 계약도 한계다.
- 기존 경로에는 외부 근거 sourceRef 복원, 댓글별 누락·중복 검사, 엄격한 JSON, 코드 공백과 발행일·소제목·목록·HTML 인용 메타데이터 보존, 호출 시도별 상태·사용량 기록을 반영했다. 인용 위치가 맞아도 의미상 근거가 맞는 것은 아니다.
- 전체 회귀11: **204검사, 196통과·8선택생략·실패0·오류0**, bootJar 성공. JAR에 새 메서드를 포함하고 연구 전용 ReadingPlan/ReadingUnitAudit/러너는 제외됨을 확인했다. 일반 검사에서는 실제 API를 호출하지 않는다.
- 총 381연구 작업, 주 ledger 485 HTTP 시도 + 별도 4시도 = **489시도**. 실험별 계약·코드·입력이 다르므로 전체 완료 비율을 서비스 SLA로 쓰지 않는다. 확인된 사용량만 집계했다.
- 세 키는 서로 다른 계정·프로젝트다. 무료 등급 `existing`·`research-2`만 사용했다. 둘 다 소진된 경우에만 허용된 `research-3`는 미사용이다. 503은 한도 소진이 아니며 기존 재시도 정책과 자동 모델 변경 금지를 유지했다.
- **실행 중인 8080 서버를 재시작하지 않았다.** 기존 계정·키·DB 설정을 변경하지 않았고 연구 DB는 읽기 전용으로 열었다. 프론트의 기존 미커밋 변경은 이번 연구에서 수정하지 않았다. 커밋·푸시도 하지 않았다.

최종 반복 Q73에서 Naver 16/4/1개 조각은 3/2/1개 의미 단위가 되었지만 모두 '2일까지' 집계 조건이 빠졌다. 숫자 보정 Q74도 날짜 역할을 충분히 복원하지 못해 연구 전용으로 남겼다. Q75 실제 토론은 인용이 정확해도 이유와 판단 대상이 어긋났다. Q76 새 합성 보고서·기술 안내·회의 기록 3건은 사전에 정한 핵심 의미 기준을 보존했다. 단순 사례의 성공으로 복잡한 실제 글의 실패를 덮지 않는다.

읽을 문서: [최종 판단·우선순위](../research/quality-conclusions-2026-12-03.md), [실험 일지](../research/quality-study-2026-12-03.md), [비밀키 없는 집계](../research/quality-usage-2026-12-03.json), [의미 단위 API](../development/semantic-reading-contract.md), [관점 메서드](../development/comment-perspective-contract.md). 원본 요청·응답·ledger는 ignored `tmp/quality-research-2026-12-03/`. 키/DB/전체 응답 폴더는 커밋 금지. 합성 평가 자료와 검토 기준은 `backend/ScrollFact/src/test/resources/quality/`이며 이미 평가한 자료를 새 holdout으로 세지 않는다.

중간 기록의 narrative 추론 수준 14건은 저장된 실제 요청 HIGH와 대조 정정했고, 과거 Q44/Q48 Gradle 중첩 보고서 충돌도 개별 완료 기록으로 복구했다. 최종 실험과 검사는 직렬로 실행했다.

<details>
<summary>연구 중간 인수인계 기록 — 아래 수치는 당시 상태이며 최종 결과는 위를 따른다</summary>

## 2026-12-03 백엔드 해설 품질 연구 진행 중

최신 진행(05:52 KST): 무료 모델만 사용하며 research-3은 아직 미사용이다. 운영 코드에는 외부 근거 sourceRef 복원, 댓글별 필수 배정 후 관점 배열 복원, 엄격한 JSON 해석, pre 공백 및 발행일·소제목·목록·인용 메타데이터 보존, 시도별 상태/사용량 기록을 반영했다. HTML 인용 표시는 작성자의 동의를 뜻하지 않는다. 기존 reader 응답 형식은 유지한다. 명시적인 `mode=narrative`에만 의미 단위 해설을 제공하며 본문 전용이다. 새 프론트 연결이나8080 재시작은 하지 않았다.

전체 회귀9:198개 중190통과/8선택생략/실패0, bootJar 성공. 이후 연구 러너 변경은 운영 코드와 분리되어 있다. 새 narrative는 Naver의 짧은16개 조각을3개 해설 단위로 묶는 등 정보 보존이 개선된 사례가 있지만 Rust 목록 범위 오류, 실제 토론의 조건/인용/이유 오독이 남아 있다. 구조 통과를 판매 가능한 품질로 보지 않는다. Q64 무료3.1 비교도 Naver 연도 오귀속과 토론 오분류가 있어 기본 모델을 변경하지 않았다. Q65 중간 댓글 해석 뒤 같은 호출에서 묶기 역시 다른 입장을 합치는 오류가 남았다. Q66 별도 묶기 호출은 연구 중이며 운영 미적용이다.

실험 상세는 `docs/research/quality-study-2026-12-03.md`, API 계약은 `docs/development/semantic-reading-contract.md`. 요청/응답/ledger는 ignored `tmp/quality-research-2026-12-03/`에 있다. native narrative의 추론 수준 기록 중 provider_default로 잘못 기록된14건은 저장된 실제 요청의HIGH와 대조 정정했다(생성 결과 변경 없음). Q44/Q48의 과거 Gradle중첩 보고서 충돌은 개별 결과와 완료 스냅샷으로 대조 복구했으며 이후 직렬 실행한다. 연구 키/기존계정/DB는 커밋 금지. 프론트의 기존 미커밋 변경은 이번 연구에서 수정하지 않았다.

사용자 요청으로 약5시간 연구(01:34~06:34 KST 목표)를 진행 중이다. 프론트엔드 변경 금지, 무료 제공 모델만 사용. 기존/research-2는 무료 등급이며 세 키 모두 서로 다른 계정·프로젝트로 사용자 확인. research-3은 앞의 두 프로젝트 소진 때만 허용되며 아직 미사용이다. 503을 한도 소진으로 보지 않는다. 키는 커밋하지 않는다.

DOM 원문 단위를 보존하면서 연속 의미 단위를 별도 생성하는 ReadingUnitContract 및 opt-in 연구 러너를 추가했다. Q1~Q6 초기28HTTP(기준선포함)를 비교했으며 모든 후보는 아직 운영 채택 전이다. 그룹 범위 검증과 문장 품질을 구별한다. 수치/조건 누락, 원문에 없는 업데이트 전후 관계, 평가의 확정 전달이 남아 있다. production GeminiReader에는 새 의미 단위를 연결하지 않았다. 상세 docs/research/quality-study-2026-12-03.md, 비밀키 없는 집계/응답은 ignored tmp/quality-research-2026-12-03. 실험 재실행은 ledger 중복 방지 및 --rerun-tasks 필요. 후속 Q7~Q10과 무료 모델·추론 수준 비교도 기록했다. Q8의 내용이 다른 원문 범위로 이동하는 문제 때문에 서버 지정 unit 키별 원문 입력/출력 연구 경로를 추가했다. Q10은 문체가 개선됐지만 날짜 의미 오류가 생겨 미채택. 원문 검토용 숫자 힌트는 실패 판정/사실성 점수가 아니다. 최신 전체검사135 중128통과/7선택생략 및bootJar 성공. Hydrogen 포함 실행은 과금 가능성 자동 승인 거절로 미실행, 이후 제외.

후속 Q11~Q14: 묶음별 개별 작성은 누락/반복에 비해 추가 호출 이득이 부족했다. 문단별 원문 참조를 갖는 Q12는 기준일/금액을 보존했지만 원인 배제 단정을 생성했다. Q13 전면 검토는 이를 고치면서 정상 정보도 삭제했다. Q14는 paragraphId별 patches만 적용해 정상 문단 재작성 회귀를 막았으나 검토의 과잉 지적이 남았다. 71연구작업/88HTTP+production기준선1=89HTTP, research-3 미사용. 연구 러너의 오류UUID 속429 오인 분류를 수정했으며 운영 제한기 결함은 아니다. 전체142검사 중135통과/7선택생략,bootJar성공. Q15는 해설 생성 전에 연속 범위만 계획하는 ReadingPlan을 비교 중이다. 아직 운영 채택/서버 재시작 없음. 기술 글 제목에 실제 ‘업데이트 뒤’가 있어 이를 환각으로 본 과거 평가를 철회했으며 연구문서/검토질문도 정정했다.

추가 연구03:20경: Q15/Q16의 범위 선결정에서도 원문 참조 누락·이웃 범위 내용 혼입이 남아 Q18로 실패 unit만 복구했다. Q19는 범위와 여러 해설 문단을 동시 생성한다. 개발5건과 이전에 모델에 넣지 않은 holdout4건은 구조통과했지만 실제기사에서 기준일/비율 누락, 날짜 관계 오류, 기업명 오출력이 생겨 미채택이다. Q20의 정확한 oldText/newText 구절 수정은 날짜·원인단정을 고치지만 누락을 놓친다. Q21은 수치 힌트별 명시 판단으로 기준일·비율을 복원하고 중복/동의표현은 유지했다. Q22는 원문 단위마다 근거를 붙여 점검하는 후보를 비교 중이다. 상세 연구문서/ignored artifacts 참조.

운영 코드에 반영한 작은 개선: Gemini/OpenAI 입력의 외부출처 title/publisher 보존, 출력 JSON 뒤 추가 토큰 거절, 스키마 properties/required 및 quoteRef 변환 순서 고정. 순서대조12건에서 양쪽 모두 분류가 맞아 순서의 품질개선 효과는 미입증이며 재현성 개선으로 기록한다. 실제 사실분류에서는 지표불일치 과잉판정과 status/reason 모순, 혼합평가의 사실전제 누락을 확인해 실험지침은 아직 미채택. 151검사 중144통과/7선택생략,bootJar성공(regression4). 이후 SourceReview 연구검사2개 추가 통과. 연구137작업/163HTTP+별도기준선1+Interactions3, research-3 미사용(usage-through-q20.json). 서버8080 재시작/프론트변경 없음.

03:40경 추가: 자료비교 판단 원칙은 ReaderContract 운영 프롬프트에 반영했다. overlay 없는 실제 수정 계약 실호출8건 모두 HTTP1회/구조 통과. 지표불일치 등의 분류는 개선됐지만 혼합평가의 사실전제 설명은 여전히 부족하다. ReadingNarrative 및 GeminiNarrativeReader를 추가했고 GeminiReader.analyzeNarrative()로 명시 호출 가능하다. 기존analyze/HTTP응답/프론트에는 연결하지 않았다. 원문ID/selector 유지, 댓글·이미지 분리, JSON/연속범위/참조검사를 수행한다. docs/development/semantic-reading-contract.md 참조. 실제새경로3건 중2건503재시도실패, 외부근거글1건완료. 전체160검사 중153통과/7선택생략,bootJar성공(regression5).

Q23 원문별검토도 날짜오류를 faithful로 놓쳐 검토호출만 늘려 해결되지 않는다. Q24 temperature0/1은 완료본이 각각1/3·2/3으로 작고 양쪽 누락/주체오류가 남아 미채택. 무료타모델 재점검(models5)3건도각2HTTP실패. Q25는 원문의 actor/action/target/qualifiers/attribution을 먼저 구조화한 뒤 작성하는 후보를 준비했다. 새 실제 한국어 GitHub 이슈 nhn/tui.editor#3177 텍스트를 추가했으며 이미지/DOM앵커는 미검증. research-3 미사용. 운영8080 재시작 없음.

04:10경 추가: 새 `mode=narrative`를 명시한 업로드만 의미 단위 해설 경로를 사용한다. 기본 reader/프론트는 그대로다. 생성 시작 시 선택한 Gemini 계정을 캡처하고, 원문 passages/selector 및 readingUnits/sourceIds/paragraphs를 함께 반환한다. scope에 텍스트 전용·미분석 댓글/이미지 수를 명시한다. 원문 경계가 유효한데 해설 참조가 빠진 경우 실패 단위만 1회 수정하며 정상 단위는 유지하고 토큰/503 재시도 예산을 공유한다. 경계를 추측해 복구하지 않는다. docs/development/semantic-reading-contract.md 업데이트 필요.

긴 Kubernetes 글의 제한형 스키마2건이400 INVALID_ARGUMENT로 거절됐다. 반복 ID enum/배열 개수 제약을 제거한 간소 스키마로 동일글1건 생성·구조통과. 서버 ID/순서/누락 검증은 유지한다. Google 문서도 스키마 상태 수 초과400을 설명하므로 유력 원인이지만 원래 제공자 상세 메시지는 저장하지 않았다. 완전한 JSON-only 후보Q32는4중2구조통과/2원문범위실패로 미채택.

HtmlParser는 본문 번호/selector를 바꾸지 않고 소제목 계층과 명시된 발행 메타데이터를 DocumentContext로 보존한다. 새 narrative 요청에만 전달하며 기존 외부 evaluator 직렬화에는 제외한다. 원문3문서 실제파서 오프라인 확인: Naver16, NASA38(연락처/관련항목 포함), Kubernetes44(탐색/수정일 포함). 사이트별 하드코딩 없이 추출하나 보일러플레이트는 아직 남음. 프론트 변경 없음. 전체175검사 중167통과/8선택생략 및bootJar 성공(regression6). 운영8080 재시작 없음. Q33은 정보 보존형 재구성+단위별 한 질문+소제목 맥락을 실제 새 메서드로6문서 비교 중. research-3 미사용.


</details>

## 2026-12-02 모델별 호출 한도 설정 및 대기 표시

사용자 요청으로 설정→Gemini 호출 한도 페이지, 로컬GET/POST gemini-limits API, SQLite gemini_limits 영속화를 구현했다. 저장값은 즉시gate에 적용하며 호출이력/동시실행/429대기/일일차단은 보존한다. 모델별 모든프로필공유. 설정저장실패시기존값유지, 모델/계정변경입력거절. rate_wait를 retry_wait와분리하여 로딩이유를 표시한다. 실제Google프로젝트quota는연결API로확인못해 사용자에게RPM/TPM요청중이다. 운영값4/180000유지, 임의상향하지않았으며 속도개선미측정.

백엔드126검사 중120통과/6선택생략,bootJar성공. 프론트lint/build/check:extension/API11검사통과. Chrome headless에서설정입력검증/저장/재조회확인(mock API). 서버8080재시작,계정보존및한도GET확인. frontend/dist확장새로고침필요. 설명docs/development/gemini-stable-caller.md.

## 2026-12-02 대기시간 후속 실호출6건

동일3기사로 간격 둔3건 및 연속3건, 코드/설정 변경 없이 추가검사. 완료6/6,HTTP8회 중2006/5032,503둘다1회재시도로복구. 간격 둔경우8.10~8.12초/rate대기0. 연속13.17·15.21·36.44초,마지막은rate대기27.21초. 이미지수정후 누적12/12완료,HTTP16중5033회모두복구,평균14.63초/중앙값8.25초/최대46.53초. 긴꼬리는 보수적로컬RPM4 대기가주원인. 실제계정quota확인후한도보정/동시부하검증필요. 서비스SLA미확정. docs/research/gemini-caller-followup-2026-12-02.md 및JSON.

## 2026-12-02 이미지 TPM 회귀 수정 및 재검증

GeminiTokenReservation으로 실제 콘텐츠 inlineData.data를 텍스트 예약에서 제외하고 이미지별8192 로컬 예약(환경변수 조정 가능)을 합산한다. 요청 이미지 원본/inline 전송은 보존하고 전송바이트 상한은 별도다. 실제 usage로 정산. 이것은 공식 토크나이저나 모델별 엄밀한 상한이 아니다. 서버8080 반영/계정 보존.122검사 중116통과/6생략, bootJar 성공. 동일3기사×2회 완료6/6,HTTP8회 중200 7/503 1,503재시도복구1/1. 평균14.40초,최대46.53초(rate 대기 포함). 네이버 부분수정1회. 상세 docs/research/gemini-image-reservation-live-2026-12-02.md. 이전 실패기록은 보존.

## 2026-12-02 새 호출기 실API 성공률 측정

사용자 요청으로3기사×2회 실제 분석. 완료4/6(66.7%), Google 실제전송4회 모두첫시도200,503없음. 전자신문2건은 새 호출기의 이미지 base64 포함 토큰 추정으로 로컬TPM 상한에 걸려 전송 전 실패했다. 미해결 회귀 문제이며 이미지 토큰 추정 개선 필요. 실험중 코드/설정은 바꾸지 않았다. 동적댓글/네이버이미지/외부근거 경로는 검증못함. 상세 docs/research/gemini-stable-caller-live-2026-12-02.md 및 JSON.

## 2026-12-02 Gemini 호출 안정화 적용

사용자가 제공한 안정화 PDF 적용을 요청해 GeminiCaller/CallPolicy/RateGate를 추가했다. K2 분석·참조/외부 근거·시간 검증과 실패 문단 1회 수정은 유지한다. 생성별 최대2회, 최초+수정 최대4회·90초 공유 예산, 시도30초. 502/503/504 및 일시 통신 실패만 재시도하고 서버 대기 지시를 반영한다. 모델별 키 공유 RPM4/TPM180000/간격1500ms/동시1의 보수적 로컬 제한을 환경변수로 조정할 수 있다. 연결 확인 생성도 같은 gate를 사용한다. 자동 모델 변경 없음. 기존 GeminiRetry는 현재 생성 경로에서 사용하지 않는다.

검증: backend:test 및 bootJar 성공. 총119검사 중113통과/환경 의존 선택검사6생략/실패0. 실Google 호출 없음. 로컬8080 서버를 최신JAR로 재시작했고 configured=true 및 local_profiles 전체행 해시 동일을 확인했다. 기존 계정·API 키는 유지됐다.

상세 설정·제한·진단: docs/development/gemini-stable-caller.md. 제한기는 단일 서버 메모리 범위이며 다중 서버 또는 Google 프로젝트 전체 quota를 보장하지 않는다. 실Google 성공률 개선은 미측정이다. 이전의6회·240초 설명은 과거 정책이다.


## 2026-11-27 K2 검증 실패 진단 보강 및 서버 반영

사용자가 invalid_reader_output 공통 문구만 보여 원인을 알 수 없다고 신고. 당시 로그의 실Google 호출은 HTTP200이며 DB 최근3건은 완료2/실패1이었다. 실패 결과/세부 검증 원인은 보관되지 않아 해당 과거 실패 원인을 확정할 수 없다.

ReaderValidationFailure로 고정 사유 코드·응답 구조 위치(JSON pointer)·UUID와 한국어 이유를 전달한다. ReaderContract는 문단 누락/중복/없는ID/인용 불일치/없는외부근거/외부인용불일치/근거필요/관점 오류 등을 분리한다. Gemini 참조 복원은 형식 오류와 존재하지 않는 로컬 참조 및 정확한 배열 위치를 구분한다. Gemini/OpenAI 파싱 오류는 JSON_PARSE와 OUTPUT_SHAPE로 분리. 부분수정 위반은 REPAIR_CONTRACT. 공개 error 문자열에 세부 사유와 UUID가 포함돼 기존 프론트에서 표시된다. 응답 자유텍스트·원문·URL·미신뢰 ID·키는 로그/오류에 넣지 않는다. 위치는 0-based JSON 배열 인덱스이며 문단 번호가 아니다.

AnalysisService가 job/errorId/reason/location을 기록하고 일반실패도 code/status, 내부실패는 예외 클래스만 기록한다. 작업 스레드 MDC analysisId를 GeminiRetry의 응답/재시도 로그에 추가해 job으로 연결한다. 재시도 정책 및 K2 검증 강도는 유지했다. HTTP200 성공을 분석완료로 오인하지 말 것.

검증: backend:test/bootJar 성공,98검사 중95통과/3선택생략. 민감 원문·잘못된 참조/URL·줄바꿈 로그 주입이 진단에 노출되지 않는 검사 추가. 기존 K2/외부근거/시간수정/재시도 검사 유지. 실Google 재호출 없음. 사용자 서버8080을 최신JAR로 재시작했고 configured true/profile error 없음/프로필 전체행 해시 동일 확인. 기존 실패 작업은 상세정보로 소급 변환하지 않으며 재분석부터 진단 적용.


## 2026-11-27 사용자 테스트용 K2 서버 재시작

사용자 요청으로 기존 native Java8080 서버를 정상 종료하고 최신 bootJar(K2)를 동일 backend/ScrollFact 작업 디렉터리에서 실행했다. Docker로 전환하지 않았다. 서버 주소 http://127.0.0.1:8080, 시작 로그 backend/ScrollFact/logs/k2-startup.log. 기존 scrollfact.db와 macOS 키 저장소를 그대로 사용했다. 재시작 전후 local_profiles 전체 행의 해시가 동일하며, profile error 없음/hasKey true 및 reader configured true, 기존 gemini-3.5-flash-lite 모델 복원 확인. 실행 도구 종료 후에도 상태 API 정상. 실제 Google 생성 요청은 보내지 않았다. 사용자는 기존 확장에서 재분석하면 된다. 과거 결과는 자동 재생성되지 않는다.


## 2026-11-27 K2 실사용 후보 적용 및 사용자 대기시간 측정

이전 F 복원/채택 보류 상태 이후 사용자가 원문 변형을 고쳐 실제로 쓸 후보까지 찾고404/503 포함 정상 반환율90% 이상을 목표로 하도록 요청했다. I의 단일 원문 전송을 유지하고 K2를 현재 작업 트리에 적용했다. 지역 quoteRef(all/s1/…)를 blockId와 함께 복원하며, 시간 표현을 추출·보존·검사한다. 명시적 날짜 범위의 동등 표현은 허용하고 의미 구체화/범위 끝점 변경은 거절한다. 실패한 문단만 한 번 수정하고 정상 문단과 관점은 그대로 병합·재검증한다. Google 생성/대기240초·최대6회는503 재시도와 수정 요청을 모두 합산한다. 사용량도 수정 응답까지 합산한다. OpenAI/public quote 계약은 유지. 운영 서버는 재시작하지 않았으므로 새 빌드로 재시작해야 적용된다.

실API 약14분35초·54회/38작업. HTTP200 50회·503 4회·404 0회,503 모두 재시도로 복구. 초기J1 시간 검사 실패2건은 보존. 최종K2 전자신문4/4·네이버4/4 완료, 시간 표현 검사·본문 판단·네이버 댓글 정확히 한 번 배정 통과. 평균 요청→최종 상태 대기: 전자신문10.09초, 네이버15.61초, 균등8표본12.85초; p95 18.17초. DOM수집/렌더링 제외,2초 폴링 지연 포함. 최초 입력4770/6306토큰; 동일 보호J2 대비1.43%/2.11% 감소하나 I보다 약1~2% 증가. 네이버는4건 중3건 수정해 총 평균입력11113.5토큰이므로 총비용 절감이라고 주장하지 않는다.8/8은 일반90% SLA 보장이 아니며503 발생 감소의 인과 증거도 아니다. 시간 검사는 일반 의미 검증이 아니다.

검사96개 중93통과/선택3생략/실패0, backend:test 및 bootJar 성공. 격리서버 종료·임시 암호화DB 삭제, 운영 키/DB 보존. 상세 docs/research/gemini-candidate-k2-2026-11-27.txt. 패치/전체 소스/측정치를 합친 파일은 VM공유의 ScrollFact-Gemini-K2-실사용후보-통합.txt. 현재 파일을 확인하고 이전F로 자동 되돌리지 말 것.


## 2026-11-27 F/G/H/I 후속 실API 비교: I 채택 보류, F 복원

사용자 승인20분·60회 범위에서 약13분16초, 분석42건/Google45회(200 42회,503 3회)를 실행했다. 503은 기존 재시도로 복구됐고, HTTP200 한 건은 빈 관점 그룹으로 계약 거절되어 최종41건 완료. 튜닝 후보의 집계는 제품 성공률이 아니다. 원문을 segments로 한 번만 보내는 G, 필드 설명을 추가한 H, 미확인 사실 판단 예시를 시스템 지침에 넣은 I를 F와 각 단계 교차 비교했다. 최종 네이버 F/I 6회씩: 완료각6/6, 본문16문단 판단 누락 없음 F2/6·I6/6, 입력8485→6221(-26.68%), 평균11.80→14.10초. 별도 전자신문 F3/4·I4/4 완료, 입력6514→4661(-28.45%). 하지만 I 해설에서 이달까지→이달 말까지 오류3/4(F 완료본1/3)를 확인해 기본 채택을 보류했다. I 원문 복원·토큰 절감이 의미 정확성까지 보장하지 않는다. 90% 일반 안정성·503 감소는 미입증.

GeminiReader/GeminiQuoteReferences/참조 검사는 연구 시작 시 F로 정확히 복원했다. 사용자 다른 미커밋 변경은 보존했다. I 검사91개 중88통과/3선택생략, 복원F 검사86개 중83통과/3선택생략 및 bootJar 성공. 운영 서버는 재시작하지 않았고 격리18080 테스트 서버만 종료, 임시 암호화DB 복사본 삭제. 세부: docs/research/gemini-candidate-i-2026-11-27.txt. I 패치·세부 로그·통합 파일은 프로젝트 작업 공간 artifacts/scrollfact-candidate-g 및 공유 폴더의 ScrollFact-Gemini-후속연구-통합.txt에 보존. 네이버는 고정 이미지2장, 전자신문은 실제 다운로드1장으로 환경 범위를 구분한다.


## 2026-11-27 Gemini 후보 F 적용 및 계약 회귀 검사

사용자 제공 `/Users/dongwan/Windows 공유/ScrollFact-Gemini-통합지시서.txt`의 후보 F를 기존 GeminiReader에 적용했다. GeminiQuoteReferences가 원문 전체/문장별 참조표를 만들고 출력 ID/quoteRef를 스키마 enum으로 제한한다. 서버가 소속 blockId와 참조 존재를 확인해 정확한 원문을 복원한 다음 기존 ReaderContract.validate를 그대로 실행한다. 사용자 UI/API 응답의 quote 형식과 OpenAI 경로는 유지한다. 외부 available sources가 없으면 needs_verification/opinion만 요청한다. 외부 근거가 있으면 기존 다섯 상태와 evidence.quote/URL 검증을 유지한다.

후보 원문을 그대로 붙이지 않고 별도 Gemini 전용 클래스로 분리했다. 복원/JSON 예외는 기존 invalid_reader_output 경로로 처리하고, quote와 quoteRef 동시 반환도 거절한다. 이미지뿐인 입력은 perspectives maxItems=0으로 빈 enum을 피한다. GeminiRetry/native endpoint/출력 토큰/SSRF/이미지 다운로드/운영 서버·설정은 변경하지 않았다. 503 최대6회/전체240초/시도180초 유지.

검증: SCROLLFACT_ETNEWS_HTML=/tmp/scrollfact-etnews.html SCROLLFACT_NAVER_HTML=/tmp/sf-live-qa/naver-page.html ./gradlew :backend:test :backend:bootJar 성공. 86개 중83통과/3선택생략, 실패0. 새 참조 계약26개 통과. 전자신문 저장본 본문10+이미지1(마지막 정우성 인용 포함), 네이버 저장본 본문17+댓글5+이미지2의 추출→모의 HTTP Gemini 응답→원문 복원 확인. 합성 다른 주제3종/80문단/외부근거 다섯상태/근거·참조·ID 위조/누락·중복 검증 포함. Google 실호출, 새 기사 실시간 다운로드, 이미지 재다운로드, 해설 품질/실서비스 성공률 측정은 하지 않았다. 외부근거 호환성은 합성 자료 기반 계약검사이며 의미적 타당성 검증이 아니다.

중요 제한: 후보는 원문을 입력 blocks와 전체/문장 참조표에 중복 전송하므로 입력량·지연 증가 가능. 45,000자 단일 문단이 참조표 포함120,000자 제한에 걸리는 회귀를 확인했다. 자료를 자르거나 한도를 늘려 성공으로 위장하지 않았다. BreakIterator 문장 경계는 완벽한 한국어 구절/명제 분리가 아니며 혼합 명제별 세밀한 강조가 제한될 수 있다. 후보 F의 기존 실험4/4를 이번 코드의 실API 성공률로 재사용하지 않는다. 상세: docs/development/gemini-candidate-f-validation.md. 사용자 서버는 재시작(또는 Docker 재빌드)해야 적용된다.

## 2026-11-24 macOS 개발 → Windows Docker 테스트 경로

새 컴퓨터는 Git+Docker Desktop(Linux containers)만 설치하고 `start-test.cmd`를 실행한다. macOS는 `./start-test.sh`. 공통 명령 `docker compose up --build -d --wait --wait-timeout 180`. 멀티스테이지 Dockerfile이 Node24로 확장 ZIP, JDK21로 Spring JAR를 빌드하고 비루트 UID10001 런타임에서 실행한다. localhost:8080 설치 안내에서 확장 ZIP 다운로드→브라우저에 수동 로드→로컬 ID/키/모델 저장. 첫 빌드는 의존성 다운로드가 필요하다. 업데이트 후 새 ZIP 교체·확장 새로고침 필요.

Compose는 호스트127.0.0.1에만 공개. 컨테이너 nginx8080→Spring127.0.0.1:8081이라 기존 localhost 설정 제한을 해제하지 않는다. DB는 data, 암호화 마스터 키는 별도 secrets named volume. SCROLLFACT_MASTER_KEY_FILE을 명시한 경우만 AES-GCM/file1 포맷,32바이트 키·0600·비심볼릭링크 검사. 복호화 시 키 유실/변조/권한 오류면 실패하며 재생성하지 않는다. 기본 macOS 키체인/Windows DPAPI 경로 유지. Docker 관리자에게까지 키를 숨기는 구조는 아니며 로컬 테스트 구성이다. API 키·원래 macOS DB를 이미지에 넣지 않는다. down은 보존, down -v는 데이터 삭제.

.gitattributes 기본 LF, 셸/Gradle/Dockerfile/YAML LF, bat/cmd/ps1 CRLF, 바이너리 변환 금지. 임시 Git 인덱스와 core.autocrlf=true 체크아웃으로 실제 바이트 확인. .dockerignore는 필요한 소스만 허용하며 .env/DB/node_modules/산출물 제외.

검증: macOS Docker Desktop arm64에서 실제 이미지 빌드·healthy, 시작 스크립트 재실행, 설치 페이지/확장 ZIP manifest·무결성, nginx 경유 프로필 로그인 및 gzip 진단2문단 성공. 컨테이너 재생성 뒤 프로필 옵션 및 테스트용 가짜 키 복호화 유지, 키파일600/UID10001 확인. 실제 API 호출 없음. frontend lint/build/check:extension, backend60검사 중56통과/4선택생략 및 bootJar. Windows 실기기·x64 컨테이너는 직접 검증하지 않았다. 이번 검증은 기존8080 서버와 별개인18080에서 수행했다. 자세한 사용법 docs/development/docker-testing.md.

## 2026-11-24 댓글을 상단 관점 게이지에 통합

사용자는 단순 댓글 목록이 아니라 댓글을 입장·이유별로 분류한 상단 게이지가 핵심이라고 재확인했고 3분 내 수정 요청. 별도 댓글 목록을 제거하고 상단 관점 그룹 안에서 댓글 전체 원문·분류 이유·다섯 판단·원문 위치를 읽도록 통합했다. 댓글이 있으면 댓글만 분모로 삼고, 한 관점이어도 펼친 게이지를 표시한다. 기사 인용을 댓글 개수에 섞지 않는다. 댓글이 없으면 기존 기사 속 비교 가능한 복수 관점만 표시하는 동작 유지.

AI 지침에서 댓글이 있는데 단일 관점이면 빈 배열을 반환하던 충돌 제거. 모든 댓글을 입장/명시된 이유별로 정확히 한 그룹에 배정하도록 명시하고 불명확/주제 외 의견도 추측 없이 구분한다. 프론트 opinionGroups는 댓글 ID 중복 집계를 막으며 누락된 댓글은 회색 '관점 분류 누락'으로 보존한다. 이 항목은 AI 분류 결과가 아님을 설명한다. 재분석 전 기존 응답에서도 댓글을 조용히 숨기지 않는다.

검증: frontend lint/build/check:extension/API10/feed6, backend test/bootJar 통과. 브라우저 합성 응답으로 여러 관점/단일 관점/분류 누락 및 원문 이동 확인. 그룹 함수로 기사/댓글 혼합과 중복 방지 확인. 시간 제한 내 실제 AI 재호출은 하지 않았으며 의미 분류 품질까지 실검증했다고 주장하지 않는다. 새 지침 적용은 서버 재시작+확장/기사 새로고침 후 재분석.

## 2026-11-24 진행 상태·댓글 수집·본문 이미지 입력

사용자 요청: 로딩 현황을 즉시 보여 주고, 자료 0/0 의미를 고치며, 네이버 댓글과 이미지 누락을 확인. 대상 https://n.news.naver.com/article/215/0001273805?cds=news_media_pc . 댓글 첨부 HTML은 사용자 로컬 파일로만 검사하며 저장소에 포함하지 않았다.

기존 sources는 기사 본문에 연결된 외부 출처 URL 수였으며 댓글/이미지 수가 아니다. 작업 응답에 progress를 추가해 수집된 문단·불러온 댓글·본문 이미지 수, 이미지 준비/실패 수, AI 시도 횟수/최대 시도/재시도 시각/응답 검증 단계를 전달한다. 화면은 분석 버튼 직후 표시하고 750ms 상태 조회, 경과 시간/재시도 대기를 표시한다. 외부 출처 0이면 숫자 대신 링크가 없다는 설명. 웹 검색을 수행했다고 표현하지 않는다.

CommentExtractor는 schema.org/comment 공통 마크업과 명시적 댓글 위젯(.u_cbox 등)을 지원한다. 본문 밖에서도 댓글 본문만 수집하며 닉네임·추천 수·입력 초안·숨김/삭제 안내는 제외한다. 현재 DOM에 불러온 댓글만 대상, 전체 댓글/추가 페이지 자동 로딩/iframe 댓글 수집은 구현하지 않았다. AI input sourceKind로 기사·댓글·이미지를 구분하고 댓글은 별도 comments로 반환한다. 문단 번호는 기사 본문만 유지. 관점 묶음은 실제 기사 발언/댓글에서만 인용, 이미지로 의견을 만들지 않는다. 별도 접힌 댓글 목록에서도 원문·해설·구절 판단·출처/원문 위치를 볼 수 있다.

snapshot에 img.currentSrc(또는 lazy data-src)를 보존. 본문 영역 이미지/캡션을 추출하며 작은 아이콘(렌더링 48px 이하), 버튼/광고 마크업/숨김은 제외한다. 서버는 공개 HTTP(S), 사설망 차단·쿠키/리다이렉트 없음·15초·JPEG/PNG/WebP·이미지당 2MiB 제한으로 실제 바이트를 읽는다. 최대20개, 총 base64 12MB 초과분은 명시적 실패 사유로 남긴다. Gemini inlineData/OpenAI input_image로 전송. 이미지 자체를 읽지 못하면 캡션만 제공했다고 구분한다. 캡션/이미지 결과와 원문 이동은 별도 접힌 영역. raw 이미지 바이트는 결과 DB에 저장하지 않는다. CSS 배경/캔버스/다른 포맷은 지원하지 않으며 서버 접근이 막힌 이미지는 실패 사유를 표시한다.

검증: backend 57개 중54 통과/3 선택적 생략, bootJar 성공. API10/feed6 및 frontend lint/build/check:extension. 실제 격리 Whale에서 ETNews 본문10+이미지1, 네이버 본문21+불러온댓글5+이미지2 모두 원문 매칭/수동 이동/동일 하이라이트 확인(총39회, 미연결0). 현재 네이버 본문은 이전 검사 이후 내용이 갱신되었다. 이미지2개 공개 다운로드 성공, 실제 Gemini 멀티모달 요청은503 반복(관측한1~5회), 최종 분석 성공은 확인하지 못했다. 성공을 주장하지 말 것. 제공자 payload/진행 API는 HTTP 스텁 테스트, 화면·카운트다운/원문 이동/320px은 명시적 합성 응답으로 검증했다. 설치 확장 전체와 실제 AI 최종 출력 품질은 이 검사와 구분한다.

실행: 서버 재시작 → 확장 새로고침 → 기사 새로고침, 필요한 댓글을 페이지에 불러온 뒤 재분석. 과거 분석 결과는 재처리하지 않는다. browser 회귀: frontend/tests/dom-anchor-browser.mjs, reader-materials-browser.mjs. API 추가 계약은 frontend/docs/backend-api.md. 이미지 입력 참고: https://ai.google.dev/gemini-api/docs/image-understanding , https://developers.openai.com/api/docs/guides/images-vision .

## 2026-11-24 원문 DOM 보존·직접 텍스트 본문·최종 리더 배치

네이버 URL https://n.news.naver.com/article/215/0001273805?cds=news_media_pc 는 article에 p 없이 텍스트/연속 br로 본문을 구성한다. 기존 contentSize가 p/li만 세어 article을 놓치고 body 메뉴까지 출처로 수집해 40개 상한 오류 발생. 공통 DOM 순회로 inline 텍스트와 block 경계/빈 줄을 나누며, 본문으로 선택한 구간의 링크만 수집한다. 사이트 도메인/ID 분기 없음. 실제 본문 출처가 40개를 넘으면 여전히 명시적 실패하며 근거를 조용히 자르지 않는다.

전자신문 실제 실행 DOM에서는 광고 div가 p 안에 삽입됐다. outerHTML을 서버 HTML 파서가 재파싱하면서 p가 조기 종료돼 마지막 인용 대신 광고 문단이 추출되고 selector도 어긋났다. 업로드는 <!--scrollfact-dom-v1--> + XMLSerializer로 브라우저 DOM을 보존하고 서버는 이 버전만 Jsoup XML 파서로 읽는다. 일반 HTML 입력은 기존 HTML 파서 유지. 본문 순회는 중첩 block 앞뒤 텍스트를 버리지 않으며, 단일 br/공백 정규화를 프론트와 통일했다. 동일 부모 내 구간 인덱스가 달라지면 원문이 정확히 한 번 일치할 때만 재연결한다. 유사 문장으로 추측해 연결하지 않는다. 숨김·폼 입력·스크립트 텍스트 제거 유지.

사용자 최종 UI 지시: 타이틀은 기존 ‘현재 문단’ 디자인 유지. 기사 맥락 해설을 맨 위, ‘이 문단을 살펴보면’의 다섯 분류/구절/이유/출처를 다음, 선택 원문은 맨 아래 ‘원문 읽기’로 기본 접힘. 문단을 바꾸면 접힘 상태로 시작. 문단 이동은 작은 기존 버튼. 문단 강조는 옅은 파란 사각 배경+왼쪽 세로선 유지, 범위 overlay도 동일한 흰 바탕 합성색으로 조정.

react-markdown + remark-gfm으로 해설/이유의 굵게·문단·목록·표를 표시한다. raw HTML/이미지 및 javascript 링크 실행 없음. 해설 속 색 표시는 checks.quote와 실제 렌더링 텍스트가 정확히 일치할 때만 적용하며 바꿔 쓴 문장의 분류를 추측하지 않는다. summary/reason에 Markdown 사용·핵심어 강조·서사 유지·빈 줄·3개 이상 사례 목록화 지침 추가. 이 지침의 새 AI 실호출은 이번 턴에 실행하지 않았으며 이전 실제 AI 결과 재생과 명시적인 합성 Markdown fixture로 화면 검증했다.

Gemini 명시적 503은 최대 6회, 전체 생성 요청/대기 예산 4분, 지수 백오프 1/2/4/8/16초+지터. 남은 시간에 맞춰 HTTP timeout을 줄인다. 취소/다른 상태/통신 실패는 임의 반복하지 않는다. 최종503에는 ‘다른 모델 선택’으로 AI 설정 직행. 자동 전환 없음, 사용자 선택 시 저장된 키 재사용. Google 가용성 문제 자체를 해결했다고 주장하지 않는다.

검증: backend 51개 중48 통과/3 선택적 생략 및 bootJar. frontend lint/build/check:extension/API8개 통과. 실제 Whale에서 전자신문 10개(마지막 이사장 포함), 네이버 17개(소제목 포함) 모두 원문 매칭/수동 이동, 출처0, 연결 실패0 확인. 테스트는 로그인 없는 격리 브라우저에서 로컬 controller를 import해 실제 사이트 스타일/광고 DOM에서 실행하며 설치 확장의 메시지 전달은 별도 검증이 아니다. 최종 배치·접힘·기존 제목·Markdown/320px·503 모델 선택 흐름은 브라우저 회귀로 검증. scripts는 frontend/tests/dom-anchor-browser.mjs, reader-quality-browser.mjs, reader-markdown-browser.mjs. 적용은 서버 재시작 + 확장 새로고침 + 기사 새로고침 후 재분석. 오래된 결과의 문단/해설은 자동 변환하지 않는다.

## 2026-11-24 AI에 의한 문단 삭제 제거 및 실서비스 경로 검증

사용자가 반복 누락과 지연을 지적. 문단 분리는 HTML 기반이며 별도 AI 분리 호출이 없었다. 누락 가능 경로는 AI auxiliary 분류를 결과에서 삭제하는 단계였다. 이를 제거해 추출한 모든 문단/순서를 결과에 보존한다. 신규 출력 kind는 body/opinion만 허용. 레거시 auxiliary도 전체 원문 보존으로 변환하며 ‘AI 해설 없음’을 표시한다. 이전 인용부호/종결어 예외만으로 보호하던 preserveAttributedSpeech는 preserveParagraphs로 대체. 기사 속 일반 문장도 보호한다. 기자 이메일만 있는 연락처 줄은 HTML 추출에서 결정적으로 제외; 일반 문장 속 이메일은 유지. 이미지 확대/텍스트 없는 링크는 출처 수집에서 제외.

실제 동일 키/모델 최소 일반2회+JSON스키마1회 HTTP200(0.9~1.4초). 새 빌드 격리 서버에 전자신문 원본 업로드→AI→결과 API 성공: 본문10/제외0/마지막 이사장 인용 포함, 전체10.37초, 입력2259/출력2911. 동일 기사 요청은 첫503(1299ms) 후 동일 설정 재시도200(7271ms). 해요체 및 앞서 생략됐던 사례 기능, 마지막 인용 보존을 실제 결과에서 확인했다. 모든 기사 품질/가용성 보장은 아니다. 기존 사용자8080 서버는 변경하지 않았으며 재시작해야 적용된다.

47개 backend 검사 중45개 통과/2개 선택적 검사생략, bootJar 성공. API에서도 auxiliary로 강제 오분류해 모든 문단이 보존되는 회귀 추가. 프론트 변경 없음. 매 Gemini 시도 HTTP/소요시간/로컬 상관 ID 기록; 최종503의 high demand/overload/capacity는 enum으로 기록. 자유 제공자 본문·키 로깅 없음. 조사와 실제 측정/제약은 docs/development/reader-reliability-2026-11-24.md. 과부하/라우팅의 Google 내부 원인을 확정하거나 503 완전 해결이라고 주장하지 않는다.

## 2026-11-24 프로토타입 UI 일관성·인용 문단 보존·해설 문체

사용자가 UI 임의 변경을 지적했다. docs/references/ScrollFact-festival-2026-11-23.html의 옅은 파란 문단 배경/왼쪽 세로선과 분리된 카드 구성을 기준으로 맞췄다. 빈 줄 범위도 줄마다 다른 강조가 아닌 문단 사각 영역으로 표시한다. 범위 오버레이는 문서 body 밖에 두고 pointer-events:none, 스크롤/리사이즈 위치 갱신 및 제거 처리. 업로드/HTML 내보내기에서 확장 소유 요소를 제거한다. 기사 제목은 15px/줄간격1.45, 상단12px와 제목 주변4~5px 여백으로 축소. 문단 이동은 오른쪽 정렬 28px 버튼/작은 번호로 축소. 접힌 의견 카드는 46px, Lucide SVG 화살표·키보드 동작·포커스 스타일을 적용하고 원문/분석 정보/관점 접기 아이콘도 통일했다. 확인하지 않음 문구는 유지하되 노란 표식을 복원했다.

사용자가 정우성 이사장 마지막 인용 문단 누락을 신고. 당시 결과가 현재 DB에 없어 해당 누락 원인은 확정하지 못했다. 실제 재호출에서는 section-10 opinion으로 포함됨. 기사 속 발언을 auxiliary로 제외하지 말라는 지침 추가. 오분류 방어는 정확한 원문에 인용부호+발언 귀속 표현이 있는 auxiliary를 body로 보존하며, 제목에 '원문 보존'을 표시하고 원문을 그대로 제공한다(생성 해설로 위장하지 않음). 모든 형태의 인용 탐지를 보장하지 않는다. 회귀 검사 추가, OpenAI/Gemini 공통 적용.

해설은 처음 읽는 독자 기준 해요체·짧고 명확한 문장·문단 간 실제 관계·귀속 필요한 곳만 명시하도록 프롬프트 강화. 실호출은 503 한 번 후 성공(입력2357/출력2227), 마지막 인용 포함/관점0 확인. 그러나 문체/내용 보존은 여전히 불충분했으므로 schema의 summary 설명에도 충분한 재서술/해요체를 명시. 최종 재검사는 503 세 번으로 실패(UUID8877ef3d-bf0e-4176-98f6-f5e4f324ec6d), 개선 효과 검증 완료 아님.

frontend lint/build/check:extension 및 backend:test/bootJar 통과. Whale의 접힌 높이48px 이하/키보드 Enter 토글/SVG 아이콘/본문10개 표시 및 범위 강조·재렌더링 복원 통과. 캡처 output/ui-consistency-2026-11-24/. 서버 재시작·확장 새로고침·기사 새로고침 후 재분석 필요. 다음 작업은 문체/명제 보존을 실제 호출로 재검증할 것.

## 2026-11-24 빈 줄 문단 추출과 해설 품질 보완

사용자 전자신문 기사 https://www.etnews.com/20261103000313 는 p 하나에 br 두 개로 10개 본문 문단과 기자 정보를 구분한다. 사이트별 분기 없이 연속 br 빈 줄에서 분할, 단일 br은 유지한다. selector에 ::sf-paragraph(0부터) 범위를 붙이고 콘텐츠 스크립트는 DOM Range/CSS Custom Highlight로 원문을 변경하지 않고 문단 이동·강조한다. 서버/확장을 함께 갱신해야 한다. 현재 p/li/blockquote 후보 기반이며 div만으로 된 본문 등 모든 구조를 지원한다고 주장하지 않는다.

의견 영역은 서로 다른 관점 2개 이상일 때 펼치며, 없거나 하나면 접고 분포 게이지를 숨긴다. 프롬프트는 같은 쟁점의 비교 가능한 입장만 허용하고 단순 행사 소개·지원 약속을 의견 분포로 만들지 않는다. 댓글 유무 판별/별도 댓글 수집을 구현한 것은 아니다. needs_verification은 '확인하지 않음'으로 표시하고 중립색으로 변경했다. 외부 대조 미실시를 자료 부족/거짓으로 단정하지 않도록 지침을 수정했다. 기존 5분류와 근거 인용 검증은 유지한다.

해설은 모든 핵심 명제를 보존하는 재서술로 지침 강화. 실제 Gemini 1차 호출 성공(입력1911/출력2475토큰), 본문10+기자auxiliary1, perspectives0 확인. 원문 대조에서 사례 기능 일부 축약 및 '이달까지'→'이달 말까지' 구체화가 남아 추가로 기능 범위/날짜 보존 지침을 보완했다. 최종 지침 실제 재검사는 503이 3회 지속돼 종료했다(UUID4009c2d0-9b5b-4f4e-9d57-0a9134fefd22). 해설 완전성·서비스 안정성 해결로 과장하지 않는다. 추가 웹 검색/팩트체크 자동 수집은 이번 작업에 추가하지 않았다.

검증: 실제 HTML 11구간 및 합성 타 도메인/단일br/상한 테스트, backend:test/bootJar, frontend lint/build/check:extension/API8개 통과. Whale에서 실제 HTML 원문11개 모두 매칭, 다섯 구간 수동 선택/강조 및 DOM 교체 복원 통과. 실제 1차 AI 결과를 주입한 UI에서 10문단/의견 접힘/게이지 없음/미확인 표시/이동 확인. tests/blank-line-browser.mjs 및 reader-quality-browser.mjs는 SCROLLFACT_PLAYWRIGHT_MODULE, SCROLLFACT_BROWSER_PATH, SCROLLFACT_ETNEWS_HTML, SCROLLFACT_PASSAGES, SCROLLFACT_RESULT로 외부 fixture 경로 지정. 실제 자료/키/결과는 커밋하지 않는다.

연구 참고: https://jsoup.org/apidocs/org/jsoup/nodes/Element (text의 공백 정규화), https://developer.mozilla.org/en-US/docs/Web/API/CSS_Custom_Highlight_API (DOM 변경 없는 범위 강조).

## 2026-11-24 Gemini 503 제한 재시도

오류 0080d266-e0a4-48db-9f05-b34b3898c248은 gemini-3.5-flash-lite 생성 요청의 HTTP503/UNAVAILABLE이다. 이전 신규 사용자 모델 접근 제한 404와 구분하며, 로그만으로 Google 전체 장애나 과부하의 세부 원인을 확정할 수 없다.

Gemini 본문 분석에서 명시적인 503 응답만 최대 3회(최초 + 재시도 2회) 요청한다. 대기는 1초/2초 + 0~250ms 지터이며 취소 인터럽트를 전달한다. 통신 예외·다른 HTTP 오류·형식 오류는 재시도하지 않는다. 설정의 연결 검사/목록 조회는 이번 재시도 대상이 아니다. 최종 오류는 PROVIDER_UNAVAILABLE, 총 시도 횟수·UUID를 표시하고 재시도 로그와 같은 UUID로 연결한다. 키·본문·제공자 자유 텍스트는 기록하지 않으며 모델 자동 전환 없음.

검증: 로컬 HTTP 503→200 분석 성공, 지속 503의 3회 종료, 다른 상태/통신 예외 비재시도, 대기 중 취소 테스트와 backend:test/bootJar 통과. Google 실제 서비스 회복 여부는 이번 작업에서 재호출하지 않았다. 적용하려면 실행 중 백엔드를 재시작한다. 확장 재빌드와 키 재입력은 필요 없다.

## 2026-11-24 Gemini 404 원인 확정 및 실제 호출 성공

사용자가 최신 서버를 재시작하고 키/모델을 저장한 뒤 같은 키로 직접 검증했다. gemini-2.5-flash-lite의 GET 모델 조회는 HTTP200/지원 메서드 generateContent를 반환하지만 POST 생성은 HTTP404를 반환했다. Google 실제 오류는 “no longer available to new users”이며 대체 모델 models/gemini-3.5-flash-lite를 명시했다. 공식 2.5 Flash-Lite 문서도 과거 사용 이력 사용자로 접근 제한을 설명한다. https://ai.google.dev/gemini-api/docs/models/gemini-2.5-flash-lite

같은 키로 gemini-3.5-flash-lite 모델 조회 및 짧은 JSON 생성이 HTTP200으로 성공했다. 기존 로컬 configuration API의 저장 키 재사용으로 활성 계정의 모델을 gemini-3.5-flash-lite로 변경했다. 이후 2문단 합성 기사를 실제 upload→AI→검증→결과 API로 분석해 completed 확인(입력677/출력421토큰, 문단2/관점1). 이는 실제 AI 연결 성공이며 분석 정확성 전반이나 모든 기사 동작 보장은 아니다. 키/암호문은 출력·파일 저장하지 않았다.

재발 방지: Gemini 연결 적용 시 짧은 JSON 생성 검사를 선행하고 실패하면 기존 프로필 설정을 유지한다. 목록 조회 성공을 실제 생성 권한으로 간주하지 않는다. UI에 소량의 API 사용량 발생을 명시했다. 신규 사용자 차단 오류는 고정된 분류와 Google 제안 모델 ID만 안전하게 추출해 화면·로그에 표시한다. 자동으로 다른 모델을 호출하지 않는다. 404 회귀/기존 설정 보존 테스트 및 backend:test/bootJar, frontend lint/build/check:extension 통과. 현재 서버 모델 변경은 즉시 적용됐고 재발 방지 코드 변경은 다음 서버 재시작 시 적용된다.

## 2026-11-24 ID 로컬 계정과 OS 보호 API 키 저장

사용자는 ID만으로 로그인하는 계정 틀과 서버 재시작 후 유지되는 키/설정을 요청했다. 설정의 계정 화면에서 ID 생성/로그인/전환/로그아웃을 지원한다. 이는 로컬 프로필이며 인증이나 타인 접근 방지가 아니다. 동일 서버의 모든 탭이 활성 계정을 공유한다. 외부 다중 사용자용 계정 시스템으로 취급하지 않는다.

SQLite local_profiles에 제공자/모델/원문 따라가기/실행 모드/마지막 활성 계정을 저장한다. 키는 macOS 로그인 키체인 보관 마스터키 + AES-256-GCM(프로필·제공자 AAD), Windows DPAPI CurrentUser로 암호화해 DB에 보관한다. 평문 대체 없음. 계정 복원 시 서버에서만 복호화하며 브라우저로 반환하지 않는다. API 모델 목록 조회·모델 변경은 저장 키를 재사용한다. 키 삭제도 구현. 같은 OS 사용자·DB/키체인에서 재시작하면 유지되며 다른 컴퓨터에는 키 재등록이 필요하다. 접수된 분석은 해당 시점 AI 연결을 고정해 계정 전환 영향을 받지 않는다.

검증: 실제 macOS 키체인 테스트 항목 저장/새 인스턴스 복호화/다른 프로필 거부 후 항목 삭제. SQLite 저장 및 새 서비스 복원, 키체인 실패 시 무저장, 프로필 분리 테스트 포함 백엔드 36개 중 35개 통과·기사 fixture 1개 생략 및 bootJar 성공. 프론트 lint/build/check:extension/API 8개 통과. Whale의 계정 로그인/전환/옵션 복원/키 재사용/브라우저 비저장 확인(제공자 API 스텁). Windows DPAPI 실기기 검증과 실제 Gemini 생성 성공은 미검증. 사용자 서버는 자동 재시작하지 않았다.

추가 진단: 오류 UUID 2337884c-689a-47bb-88df-41b5a43459b5의 실제 로그는 Gemini model=gemini-2.5-flash-lite, HTTP404/NOT_FOUND다. 이전 gravity 설정 오류와 구분한다. 상세 공급자 본문은 기록하지 않아 모델 접근/제공 여부의 정확한 하위 원인은 아직 미확정. 키 영구 저장이 404를 해결했다고 주장하지 않는다.

## 2026-11-24 설정 내 모델 목록과 오류 기록

사용자가 Gemini 실패 원인 및 설정 내 키/모델 선택을 요청했다. 당시 실행 중 서버의 status는 모델 `gravity`였으며, 사용자는 화면의 Antigravity 표시명을 제시했다. 공식 자료에서 이를 generateContent 모델 ID로 확인하지 못했다. 기존 구현이 HTTP 상태/응답을 폐기해 당시 실패의 정확한 HTTP 원인은 복원 불가다. 표시명으로 ID를 추측하지 않는다.

설정 → AI 연결에서 제공자/API 키 입력 → 목록 조회 → 모델 드롭다운 선택 → 적용을 구현했다. `/v1/reader/models`, `/configuration` JSON POST는 로컬 접속만 허용한다. 서버는 고정된 제공자 주소에서 목록을 조회하고 모델 ID를 재검증한 뒤 실행 중 설정을 교체한다. Gemini는 generateContent 지원 모델, OpenAI는 반환된 모델 목록이며 구조화 출력/과금 한도까지 보장하지 않는다. 키는 서버 메모리만 유지, 클라이언트 저장소/DB/파일 저장 없음, 적용 뒤 입력칸 초기화. 서버 재시작 시 환경변수로 복귀하므로 재설정 필요.

Gemini HTTP 오류는 상태/모델/Google 상태 enum/UUID, 통신 오류는 종류/UUID를 기록한다. 자유 형식 제공자 본문·키·본문은 로그 제외. `logs/scrollfact.log`(서버 작업 디렉터리 기준), 최대 5MB 회전/7일, git 제외. 화면 오류 번호로 추적한다. 신규 백엔드 검사와 프론트 lint/build/check:extension 통과, Whale에서 모델 목록·선택·적용·키 초기화·저장소 미보관 확인(스텁 API). 실제 제공자 목록 조회·생성 성공은 미검증. 기존 사용자 서버는 자동 종료하지 않았으므로 재시작과 확장 새로고침이 필요하다.

## 2026-11-24 Gemini 제공자 추가

사용자 요청으로 Google Gemini API를 추가했다. 서버 `SCROLLFACT_AI_PROVIDER=openai|gemini`로 선택하며 기본값은 openai다. Gemini는 `GEMINI_API_KEY`, `SCROLLFACT_GEMINI_MODEL`이 필요하다. `scripts/start-gemini-server.sh` / `.ps1`이 키·모델 입력과 제공자 선택을 처리한다. 브라우저는 키를 저장하지 않으며 연결 확인 시 실제 제공자와 모델을 표시한다. 실행 문서는 `docs/development/openai-reader.md`에 통합했다.

공통 ReaderContract로 프롬프트·스키마·인용 검증을 공유한다. Gemini generateContent JSON Schema를 사용하며 미완성/차단/한도 오류는 결과 대신 오류를 반환한다. 제공자 실패 시 자동 전환하지 않는다. 실제 Gemini 호출과 Windows 스크립트 실행은 미검증이며 로컬 HTTP 계약과 제공자 선택 회귀 검사를 추가했다. 무료 이용은 모델·계정 한도에 따르며 무제한 무료를 보장하지 않는다.

설정 UI는 TDS ListRow와 Apple의 계층형 설정 패턴을 참고해 목록 → AI 연결/읽기 동작/고급 설정 세부 페이지로 재구성했다. 행 크기·색·간격을 통일하고 고정 헤더/뒤로 가기·닫기, 펼치는 API 안내, 서버 주소 적용/검증을 제공한다. 프론트 lint/build/check:extension/API 8개 통과. 백엔드는 생성된 중복 class 파일로 한 차례 로딩 실패 후 clean 재빌드하여 30개 중 29개 통과·1개 생략, bootJar 성공. 실제 Whale의 빌드 화면에서 설정 이동·값 유지·주소 오류·Escape 닫기·320px 폭을 검증했다(상태 API 스텁, AI 실호출 아님). 캡처는 `output/settings-gemini-2026-11-24/`, 재검사 스크립트는 `frontend/tests/reader-settings.mjs`.

## 2026-11-24 OpenAI 리더 연결과 시작·설정 UI

사용자가 OpenAI API를 선택했다. `mode: reader`와 Responses API 구조화 출력으로 본문/발언/부가정보 분류, 문단 해설, 5분류, 실제 인용 기반 관점 묶음을 연결했다. 원문 ID·인용·출처를 검증하고 원래 DOM 선택자를 유지한다. 부가정보는 패널에서 제외하되 DOM 문단 병합/분할은 아직 하지 않는다. 외부 검색과 별도 댓글 수집, 원문 문장별 5색 표시 및 해설 내부 밑줄은 후속이다. 과거 점수 API와 diagnostic 전송 점검은 보존한다.

기본 패널은 48px 고정 로고 헤더·설정, 중앙 안내/분석 버튼, ScrollFact란? 소개로 변경했다. 결과는 전체 의견과 현재 문단으로 표시한다. 의견 게이지는 반환된 발언 수이며 여론조사가 아니다. 설정은 서버 연결 상태, 원문 따라가기, 서버 주소/실행 모드이며 키는 서버 환경변수에만 둔다. 연결 확인은 설정 존재만 확인하며 API 키 유효성은 실제 분석 시 확인한다.

실행: `bash scripts/start-openai-server.sh` 또는 Windows `scripts/start-openai-server.ps1`. 자세한 내용은 `docs/development/openai-reader.md`. 실제 개발 환경에 키·모델이 없어 **실제 OpenAI 호출 및 분석 품질은 미검증**이다. 로컬 가짜 OpenAI HTTP 계약과 서버 통합 검사는 통과했다. 백엔드 28개 중 27개 통과·선택적 기사 fixture 검사 1개 생략, bootJar 성공. 프론트 lint/build/check:extension/API 8개 통과. 실제 Whale 설치 확장에서 시작·소개·설정·전송 점검·10번 문단 이동·DOM 교체 후 강조 복원을 확인했다. Windows 실행 스크립트는 Windows에서 미검증. 화면 캡처는 `output/reader-ai-2026-11-24/`에 있다.

## 2026-11-24 실제 Whale 확장 검증과 재렌더링 강조 복원

사용자가 문제 문단 번호를 11→10으로 정정했다. 첨부 HTML은 패널이며 12개 문단 수신/8번 표시 상태다. 실제 Whale 임시 프로필에 dist 확장을 설치하고 같은 공개 기사로 접속해 10번(결선 커넥트데이 문단)까지 패널 버튼으로 이동했다. 통상 선택은 정상이며 사용자의 지속 현상은 아직 동일 재현되지 않았다. 다만 선택한 문단을 동일 텍스트의 새 DOM 요소로 교체하면 하이라이트가 사라지는 프론트 버그를 별도로 재현했다. 선택 고정 상태에서 새 요소에도 activate를 적용하도록 수정, 설치된 확장으로 원문 대조 및 교체 후 복원 통과. 린트/빌드/확장 검사 통과. `frontend/tests/reader-native.mjs`로 재실행 가능, `docs/development/extension-upload.md` 참고. 사용자 환경 원인 확정/전체 해결로 단정하지 않는다.


## 2026-11-24 범용 추출 및 직접 선택 하이라이트 보완

사용자가 사이트별 하드코딩을 지적했다. 앞선 뉴스핌 도메인/#news-contents 전용 분기를 제거했다. 본문 후보는 표준 articleBody/article/main 구조로 찾는다. 관련 기사 후보는 3개 이상 반복되는 단일 제목 링크·서로 다른 목적지·높은 링크 텍스트 비율·별도 날짜 표시를 함께 요구하며 일반 인용/목록 및 표준 bibliography 역할은 보존한다. 단정하기 어려운 목록을 무조건 제거하지 않는다. 뉴스핌의 AI 요약·안내는 현재 본문 후보에 남아 내려받은 원문 기준 12개 블록(1,403자)이 반환된다. 이는 확정된 의미 문단 분리가 아니며 다음 AI 처리 단계에서 본문/부가정보 구분이 필요하다. 원문 DOM/선택자는 보존한다.

직접 문단 선택 시 스크롤 이벤트에만 의존하던 강조를 즉시 적용하도록 수정했다. 선택 상태는 원문 영역의 wheel/touch/pointer/스크롤 키 입력까지 유지하고 이후 자동 추적을 재개한다. 짧은 13개 문단의 11번을 페이지 하단에서 반복 선택하는 브라우저 회귀 검사와 수동 스크롤 복귀를 통과했다. 프론트 lint/build/check:extension, 백엔드 23개 테스트 및 bootJar 통과. 사용자의 11번 실제 원문 DOM은 첨부되지 않았으며(첨부는 패널 HTML), 동일 조건 합성 화면으로 검증했다. 적용 시 서버 재시작 + 확장 새로고침 + 원문 탭 새로고침이 필요하다.


## 2026-11-24 짧은 기사 문단 상한 오류 수정

뉴스핌 기사 `/news/view/20261102000423`에서 페이지 전체의 메뉴·관련 목록까지 수집해 상한 오류가 발생했다. 내려받은 HTML 기준 후보 384개, 실제 `#news-contents` 본문은 8문단·1,278자였다. 서버 HtmlParser는 뉴스핌 본문 영역, 일반 articleBody/article/main 영역 순으로 추출 범위를 정하고 출처 링크도 같은 범위로 제한한다. DOM을 변경하지 않아 원문 선택자를 보존한다. 본문 자체의 200문단·20만 자 상한은 유지한다. 실제 기사와 합성 회귀 사례를 포함한 백엔드 테스트 20개 및 bootJar 통과. 모든 사이트의 본문 식별을 보장하지 않으며 댓글의 별도 추출은 후속 작업이다. 서버 재시작 후 적용되고 확장 재빌드는 필요 없다.


## 2026-11-24 실제 확장 1단계 — 최신 구현 범위

사용자는 ① 확장 형태 정리·서버로 페이지 전송 ② 서버 AI 처리·반환 ③ 프론트 결과 연결 순서로 개발하기로 했다. 이번 범위는 ①이다. `frontend/reader.html`, `src/reader/`를 기본 확장 진입점으로 만들고 기존 diagnostic API로 실제 HTML 업로드·문단 추출·원문 추적을 연결했다. 전체 의견과 현재 문단의 두 영역을 유지하되 미구현 해설·게이지는 분석 대기로 표시한다. 본문/댓글 구분 및 AI 5분류 계약은 후속 작업이다. 설치·제약·검증은 `docs/development/extension-upload.md` 참고.

린트·빌드·확장 검사·API 7개 테스트 통과. 실제 로컬 서버와 브라우저에서 업로드·문단 이동·한글 보존·폼/스크립트 제외·원문 변경 시 초기화를 확인했다. 브라우저 테스트에서는 Chrome 메시지만 브리지로 대체했고 설치된 확장 직접 검증은 하지 않았다. 사용자 요청 브랜치는 `Development`, PR 제목은 `Framing basic service`다. 이전 포스터 파일은 이번 코드 커밋 대상이 아니다.


## 2026-11-23 한컴오피스 열기 오류 후속

사용자는 기존 PPTX가 한컴오피스에서 열리지 않는다고 보고했다. 최신 에셋 폴더의 `06-ScrollFact-poster.pptx`는 최신 기능 사진·6번 문안을 적용하고 LibreOffice로 다시 저장한 파일이다. `06-ScrollFact-poster.ppt`도 대체용으로 포함했다. 원본 오류 원인은 미확정. PPTX 패키지 검사와 LibreOffice 재열기·렌더링 확인, 한컴 직접 검증은 하지 못했다. 검사 시 한글이 보이지 않던 현상은 로컬 LibreOffice 폰트 경로 설정으로 해소되었다. 최신 전달 폴더는 `/Volumes/VM_Shared/ScrollFact-poster-assets-latest/` (현재 마운트명 변경)이며 사용자 편집 원본은 보존한다.

## 최신 포스터 에셋 — 이전 에셋 기록보다 우선

사용자 요청으로 구버전 에셋 폴더와 전달 ZIP을 정리했다. 현재 유일한 최신판은 `output/ScrollFact-poster-assets-latest/` 및 같은 이름 ZIP이다. 기능 PNG 2장(4320×3000), 배경 JPG/SVG, 공식 로고, 6번 문안과 사진 번호 대응표, 재촬영용 HTML을 포함한다. 첫 사진은 같은 3문단의 실제 원문·해설과 펼친 문장 분석·근거 출처를 각각 캡처한 구성이다. 내부 UI 재배치 없이 연속된 화면 영역을 촬영했다. 아래 과거 에셋 경로는 삭제된 이력이며 사용하지 않는다.

## 2026-11-23 공식 양식 확인 및 로컬 PPT 제출본

- 사용자 요청으로 최종 제출 형식을 로컬 PPTX로 전환했다. 현재 최종 파일: `output/poster-2026-11-23/final/ScrollFact-poster-500x600mm.pptx`. 편집 가능한 텍스트와 이미지가 있는 1장 포스터다.
- 공식 HWPX 파란 안내를 XML의 글자색과 함께 확인했다. ③ 세부 소개·④ 문제 정의·⑤ 해결 아이디어 각각 공백 포함 150자 이내, ⑦ 기대효과·다음 계획 200자 이내. ②와 ⑥에는 별도 수치 제한 없음. 출력 500×600mm, 파란 안내문 삭제. 프로젝트에 해당하지 않는 항목을 삭제한 경우에만 그 배정량을 다른 항목으로 옮길 수 있다. 이번에는 재배분하지 않았다.
- 실제 PPTX에 포함된 본문을 검사: ③ 147자, ④ 129자, ⑤ 148자, ⑦ 198자. 기대효과는 검증된 성과로 단정하지 않으며 분석 오류·의견 수집 편향 보완, 사용자 평가와 향후 댓글 작성 지원을 포함했다.
- 프로젝트 사본 `output/poster-2026-11-23/reference/official-template.hwpx`, 최신 공유 마운트 `/Volumes/VM_Shared-1/`. 사용자 원본은 보존했다. PPT 크기·구조·글자·재가져오기 검사 통과, PNG 렌더 시각 검토 완료. PowerPoint 앱에서의 직접 검토는 하지 않았다.
- 앞서 만든 Spaces 포스터는 규격 확인 전 초안이다. 사용자가 로컬 PPT를 명시한 뒤에는 해당 초안을 최종본으로 전달하지 않는다.


## 2026-11-23 다섯 분류 표시 적용

- 최신 검토 HTML에 다섯 분류 범례와 펼쳐 읽는 판단 기준을 추가했다. 일치는 본문 무표시·상세 초록, 불일치는 붉은 이중선, 근거가 엇갈림은 주황 물결선, 확인 자료 부족은 노란 점선, 의견·제안은 보라 실선이다. 노란 배경은 직접 선택한 구절에만 표시한다.
- 사용자에게 애매하다고 지적된 ‘자료 간 충돌’은 이번 시안에서 ‘근거가 엇갈림’으로 이름을 바꾸고 동일 대상·시점·조건의 지지/반대 근거가 모두 있을 때로 한정했다. 이 분류 자체가 최종 확정됐다는 뜻은 아니다. 해당 기사에는 이 상태에 맞는 자료가 없어 새로 배정하지 않았다.
- 스크롤의 자동 분석 전환은 문단 단위다. 이전/다음 문단 버튼을 추가했고 브라우저에서 1→2→3문단 이동, 해당 해설 갱신, 콘솔 오류 없음을 확인했다. 사용자가 보던 탭을 실제로 새로고침했다. 최신 캡처: `output/ui-redesign-2026-11-23/five-states.jpg`.


## 2026-11-23 판단 기준 재검토 및 문단 스크롤

- 사용자는 수동으로 고른 세 핵심 구절의 주관성을 지적했다. `핵심만 표시`의 문장 ID 목록은 확정 기준이 아니며 폐기 대상이다. 다섯 분류 전체의 기준과 시각 표시를 함께 설계하고, 기사 전 구절에 일관되게 적용해 검토해야 한다. 자료 없음 자체를 이유로 날짜·부원 수 등을 분석에서 제외하거나 사실로 처리하지 않는다.
- 최신 검토 HTML(`output/ui-redesign-2026-11-23/index.html`)에서 스크롤 리스너가 문장·절을 자동 선택하던 로직을 제거했다. 스크롤은 현재 문단만 갱신한다. 구절을 직접 눌러 확인하는 동작은 유지한다. 강제 스크롤 스냅을 추가한 것은 아니다.


## 2026-11-23 추가 UI 개편안 — 미확정

- 추가 참고 파일은 `docs/references/festival-user-copy-2026-11-23.html`에 원본 내용 보존. 사용자가 참고하라고 전달한 파일로, 이를 근거로 최신 5단계·전체 의견 게이지를 3분류로 교체하지 않았다. 기사 지면과 오른쪽 확장 패널의 시각 분리를 참고했다.
- 새 검토본: `output/ui-redesign-2026-11-23/index.html`. 기사 카드를 지면 형태로, 패널을 오른쪽 가장자리의 독립 영역으로 정리했다. 위 전체 의견·아래 현재 문단 구조를 유지한다.
- 강조 표시 우선순위는 AI가 제안한 검토안이지 사용자 확정 규칙이 아니다. 원래 5단계 결과는 유지하고 본문의 4번(확인 자료 없음) 중 s8(홍보물만 게시), s2(작은 동아리 무관심이라는 의도 추정), s6(선거 동기 추정)을 핵심 밑줄 대상으로 수동 선정했다. 판단 자동화 구현이 아니다. 날짜·부원 수·연간 발표 빈도는 기본 강조에서 빠지되 클릭 시 분석 및 선택 강조를 확인할 수 있다.
- `핵심만 표시 / 전체 표시` 전환을 추가했다. 해설의 노란 밑줄은 원본대로 보존한다. 표시되지 않은 문장을 사실로 인증하지 않는다.
- 넓은 화면에서 패널·게이지 펼치기, 강조 범위 전환, 3문단 선택 및 해설 연결을 확인했다. 콘솔 오류 없음. 기존 데이터·원본 React 스크립트 보존, 추가한 코드는 표시 범위 제어뿐이다.


## 2026-11-23 최신 정정 — 사용자 HTML이 설계 기준

- 사용자가 전달한 최신 HTML은 다른 AI와 논의하여 결정한 결과물이다. 과거 저장소·대화와 다르면 새로운 결정으로 받아들인다. UI를 단순화한다며 기능을 제거하거나 두 탭으로 대체하지 않는다.
- 위 의견 섹션은 글 전체를 대상으로 하며 의견 분포 게이지와 관점별 발언을 유지한다. 아래 본문 섹션은 현재 읽는 문단만 분석한다. 두 섹션은 동시에 존재한다.
- 각 문단의 해설은 해당 문단을 설명하되, 해설을 순서대로 읽으면 글 전체의 기승전결이 이해되어야 한다. 저자의 내용을 자연스럽게 전달하고, 재확인이 필요한 표현은 해설에서도 노란 밑줄을 유지한다.
- 5단계 분석은 본문 문장·댓글·해설에 걸친 체계다. 자료가 없어 추가로 확인할 내용의 노란 표시를 유지한다. 문단 선택 배경과 구절 분석 표시의 의미를 구분한다. 다른 단계 정의는 임의 변경하지 않는다.
- 이전 `output/ui-review-2026-11-23/`의 탭형 시안은 사용자에게 거절된 방향이다. 최신 UI 개선본은 `output/ui-polish-2026-11-23/index.html`. 원본 JS는 공식 로고 마크업 외 동일함을 코드 비교로 검증했다. CSS로 간격·타이포·테두리·문단 배경을 정리하고 아래 패널의 해설을 먼저 배치했다. 원본 문안·분석·게이지 데이터는 그대로다.
- 브라우저에서 전체 의견 펼치기, 본문 구절 선택, 문단 해설 및 노란 밑줄, 문장 분석 펼치기를 확인했다. 콘솔 오류 없음. 독립 HTML 산출물 작업으로 frontend 소스는 수정하지 않았다. 포스터와 한글 파일은 UI 피드백 반영 후 제작한다.
- 사용자가 이번에 다시 제공한 교사 피드백은 당시 사용자 기록이다. 교사 발언과 `=>` 안의 사용자 아이디어를 구분한다. 고서연T는 왜곡 가능성 판정보다 “재차 확인이 더 필요하다”는 표현과 사실·다양한 관점·재확인 필요 구분을 제안했다. 김상우T는 밑줄 및 눌러 확인하기, 김가영T는 전체 평가보다 세부 문단과 근거 접근성, 한지영T는 재확인 표시와 직접 탐색, 김연우T는 관련 자료로 탐색 확장, 이진주T는 사실과 관점 구분, 서다원T는 가치판단과 공감·이해를 강조했다. 이는 과거 의견의 요약이며 최신 HTML의 5단계를 삭제하거나 당시 3구분으로 자동 변경하는 지시가 아니다.


## 2026-11-23 UI 검토용 시안

- 사용자 요청에 따라 설명 문서보다 먼저 눈으로 검토할 독립 HTML 시안을 만들었다: `output/ui-review-2026-11-23/index.html`. 로고가 내장되어 파일 하나로 열 수 있다. 최신 참고 HTML의 기사·의견을 사용해 두 탭, 문단 선택, 출처 펼치기, 의견 원문 펼치기, 패널 열기·닫기를 구성했다.
- 기존 HTML이나 frontend 구현을 대체한 확정본이 아니다. 사용자 시각 피드백 후 수정하고, 그 다음 포스터 HTML·고해상도 이미지와 한글 문서를 제작한다. 포스터를 PDF 중심으로 만들지 말라는 사용자 결정이 우선한다.
- 이 시안의 맥락 설명은 준비된 내용이며 AI 연결이나 임의 사이트 확장 구현을 추가한 것은 아니다.

## 2026-11-23 최신 보완 — 아래 11월 19일 기록보다 우선

- 사용자가 직접 수정한 최신 포스터 문안을 확인했다. 프로젝트 사본은 `output/poster-2026-11-23/reference/user-edited-poster.hwpx`, 포스터 본문 추출본은 같은 폴더의 `user-edited-copy.txt`이다. 사용자가 다듬은 표현을 이전 AI 초안보다 우선한다. HWPX에는 제출용 팀 연락처가 포함되어 있으므로 공개 포스터나 GitHub에 원본을 자동 게시하지 않는다.
- 최신 제목은 ‘같은 글, 다른 생각. 스크롤하며 서로의 이유를 읽다.’이며, 서비스 소개에는 ‘브라우저 확장 프로그램 서비스’를 명시했다. 문제 정의는 서로 다른 가치·우려를 확인하기 전에 찬반만으로 상대를 단정하는 상황이다.
- 사용자 문서에서 ⑥ 핵심 기능·화면은 비어 있다. 합의한 ‘글 맥락 분석 + 관점 파악’ 두 축으로 구성하고 실제 HTML 화면의 강조 위치와 맞춘다.
- ⑦의 최신 향후 방향은 AI가 댓글 입력 상태를 살펴 더 나은 소통을 제안하는 것이다. 이전 초안의 외부 사이트 연결 계획으로 임의 교체하지 말고, 미래 계획을 현재 구현 기능과 구분한다. ‘여지를 줄 것입니다’ 같은 효과 단정은 편집 시 제안으로 다루며 사용자 문안을 조용히 덮어쓰지 않는다.
- 공유 경로는 `/Volumes/VM_Shared/`. 최신 HTML의 원본 보존 사본은 `docs/references/ScrollFact-festival-2026-11-23.html`이다. 프로젝트에서 작업하고 Windows 문서 편집이 필요할 때 공유 폴더로 결과물을 복사한다.

- 서비스 소개와 핵심 기능은 **글 맥락 분석 + 관점 파악** 두 축으로 구성한다. 글 자체의 주장·근거·사실과 해석·앞뒤 관계를 짚고, 작성자와 여러 사람의 관점·이유를 비교한다.
- 사용자는 홍보 문구에서 데모·예시 설명을 빼라고 요청했다. 서비스의 가치와 동작을 중심으로 설명하되, 미구현 기능을 구현됐다고 꾸미지 않는다.
- 최신 참고 화면은 사용자가 제공한 `ScrollFact-festival.html`이다. 이 파일은 기존 저장소의 festival 화면보다 발전된 별도 HTML이므로 실제 화면을 확인하고 캡처·설명을 맞춘다.
- 다음 재작업: 핵심 기능 사진 두 장과 홍보 구성을 다시 만들 것. 사진 1은 글 맥락 분석, 사진 2는 관점 파악을 보여준다. 사용자가 기존 캡처의 하이라이트 위치가 잘못됐다고 지적했으므로 실제로 설명하려는 구절·패널과 정확히 맞춰 다시 캡처한다. 아직 이 재작업은 완료되지 않았다.
- 공식 사용 로고: `assets/branding/scrollfact-logo.png`. 사용자가 2026-11-23 첨부한 PNG 원본을 그대로 보관했다. 앞으로 화면·포스터·자료에 이 로고를 사용하고 원본 비율과 색을 유지한다. 기존 화면의 로고를 일괄 교체한 상태는 아니다.

갱신: 2026-11-19 (한국시간). 저장소 코드, 프로젝트 문서 및 관련 Codex 채팅의 최근 사용자 요청·완료 보고를 대조해 정리했다. 전체 채팅 덤프나 모든 과거 첨부파일의 복제본은 아니다. 개인 AI 계정 설정·메모리·인증정보는 포함하지 않는다.

## 지금 가장 중요한 방향

최신 사용자 결정은 **사람들의 의견 모아보기와 다른 사이트의 관련 의견·반론을 보여주는 경험이 중심**이라는 것이다. 원래의 자동 팩트체크·신뢰도 점수 중심 설명으로 돌아가지 않는다. 사실과 근거 확인은 이후 보조 탭에서 제공하는 방향이다.

사용자는 의견 수렴을 8명에게 했다고 설명했다. 그 피드백을 정리하면서 사용자 평론, 공통 수집 계층과 캐싱, 여러 색으로 문장 종류를 구분하는 아이디어가 나왔다. 그러나 한꺼번에 넣으면 난잡해지고 가독성이 떨어지므로 **기능을 덧붙이며 단계적으로 발전시키라**고 명확히 요청했다. 5색의 의미나 등급은 확정되지 않았다.

현재 구현 대상으로 승인한 것은 **1단계: 문장을 누르면 관련 의견과 이유를 간결하게 보여주는 데모**다. 마지막 UI 요청은 첨부된 예시처럼 **옆에 확장 프로그램 형태로 뜨게 할 것**이었다.

## 현재 구현: festival

- 진입: `/festival.html`.
- 코드: `frontend/src/festival/main.tsx`, `style.css`.
- 축제 부스가 12개에서 8개로 줄어드는 가상 기사와 예시 의견을 사용한다.
- 오른쪽 위 S/ScrollFact 버튼으로 패널과 밑줄을 켜고 끈다.
- 네 개 밑줄 문장마다 관련 의견 2~3개, 의견별 핵심 주장과 이유를 표시한다.
- ‘원래 의견 보기’는 기사 아래 원문 발언·댓글·평론 예시로 이동한다.
- 패널을 닫고 다시 열어도 선택한 의견을 유지한다. 넓은 화면에서는 오른쪽에 고정하고 좁은 화면에서는 하단에 표시한다.
- 준비된 데이터로 동작하는 **웹 시뮬레이션**이다. 실제 AI 요약·외부 댓글 수집·사용자 평론 저장·임의 웹사이트용 확장 통합은 아직 없다.

원본 참고 HTML은 `docs/references/festival-original.html`에 보관한다. 원본에는 더 많은 기능·색상·평가가 있으나, 그 전체가 현재 승인된 구현 범위는 아니다. `festival`은 가독성을 위해 축소한 단계적 구현이다.

## 앞으로의 단계 (계획과 구현을 혼동하지 말 것)

관련 채팅에서 제안한 순서이며 1단계만 데모 구현되었다. 다음 단계를 자동으로 모두 구현하라는 상시 지시는 아니다.

1. 문장 → 관련 의견과 이유 → 원문 확인. **현재 단계.**
2. 비슷한 의견을 이유 중심으로 묶고, 공통점·차이를 요약하며 실제 의견으로 펼쳐 보기.
3. 외부 사이트의 의견·반론 연결, 출처 구분, 중복 처리. 공통 수집 계층·캐시는 기반 작업.
4. 사실·근거 보조 탭. 첫 화면은 계속 사람들의 의견.
5. 사용자의 평론·질문·수정 요청. 저장·수정·삭제·신고 같은 운영 기능도 필요.
6. 도움이 된 평론 평가와 표시 세분화. 5색은 필요와 의미를 검증한 뒤 결정.

## 왜 방향이 바뀌었나

원래 구상은 페이지 HTML을 서버에 보내 문단별 요약·신뢰도·근거·반대 주장을 스크롤로 읽는 것이었다. 긍정 점수, 음수 감점, 점수 없는 근거 리더 등 여러 실험을 했다. 사용자는 점수 차이의 의미를 설명하기 어렵고 AI가 정답을 단정하는 인상을 줄 수 있다는 멘토 피드백을 전했다. 과거 점수판은 비교용으로 남아 있으며 최신 방향의 확정안이 아니다.

또한 사실을 더 정확히 아는 것만으로 갈등이 줄어드는가에 대한 질문이 반복되었다. 특히 **사실에는 동의하지만 가치관·우선순위가 달라 갈등하는 경우**가 핵심 문제로 제기되었다. 따라서 상대가 중요하게 여기는 가치와 이유, 각 선택이 사람들에게 주는 부담, 공통점과 남은 차이를 읽도록 돕는 방향을 검토했다.

이는 아직 효과가 입증된 결과가 아니다. 실제 발언에서 확인되는 이유만 연결하고, 밝히지 않은 의도·양보 조건을 만들어내지 않는다. ‘반대 댓글 없음’을 ‘모두 동의함’으로 바꾸지 않고, 공감 수를 진실의 등급으로 취급하지 않는다. 건강한 소통을 의견 일치로 정의하지 않는다.

## 기존 화면과 코드 지도

| 영역 | 위치 / 진입점 | 상태 |
| --- | --- | --- |
| 최신 의견 중심 데모 | `frontend/src/festival/`, `/festival.html` | 1단계, 고정 예시 |
| 코칭 요약과 과거 데모 모음 | `frontend/src/coaching/`, `/coaching.html` | 2026-11-01 당시의 기획 질문, 최신 방향보다 이전 자료 |
| 기존 문단별 분석 패널 | `frontend/src/sidepanel/`, `/index.html` | mock/API 분리, 기존 점수 응답 계약 유지 |
| 콘텐츠 스크립트와 원문 이동 | `frontend/src/content/controller.ts`, `index.ts` | 웹 시뮬레이션과 확장 연결 기반 |
| 공통 패널 페이지 이동 | `frontend/src/sidepanel/hooks/useReaderNavigation.ts` | 기존 리더·실험판이 공유 |
| 근거 리더 | `frontend/src/deductions/`, `/deductions.html`, `/deduction-site.html` | 현재 소스는 점수 없는 주장·자료·질문 형태 |
| 과거 감점판 | `frontend/public/coaching/deduction-scoring/` | 비교용 정적 스냅샷, 수정 대상 소스와 구분 |
| 초판 | `frontend/archive/first-edition/`, `/first-edition.html` | 이전 UI 보존 |
| 읽기→쓰기·댓글·각주·리뷰 실험 | `src/journey`, `src/feed`, `src/footnotes`, `src/reviews` (frontend 아래) | 탐색용 예시 데모, 최신 핵심 기능에 자동 통합하지 않음 |
| 연결 점검 | `frontend/src/integration/`, `/integration.html` | 실제 진단 API 확인용 |
| API 클라이언트·계약 | `frontend/src/api/`, `frontend/docs/backend-api.md` | gzip 업로드·폴링·취소·결과 검증 |
| 백엔드 | `backend/ScrollFact/` | Spring Boot, SQLite, 비동기 분석 작업 |

## AI와 백엔드의 정확한 상태

HTML gzip 업로드, 문단 파싱, 공개 출처 수집, 작업 상태·결과 조회, 취소·SQLite 저장은 구현되어 있다. `diagnostic` 모드는 AI 없이 연결을 점검한다.

실제 요약·점수 평가 제공자는 미설정이다. 기본 분석 모드는 제공자가 없으면 `503 evaluator_unconfigured`를 반환한다. `AnalysisEvaluator` 구현 또는 HTTP 어댑터가 필요하다. `SCROLLFACT_EVALUATOR_URL`은 OpenAI/Gemini 원래 API URL을 그대로 넣는 칸이 아니라 **저장소의 계약을 구현한 별도 어댑터 URL**이다.

festival 의견 수집·요약 API는 이 기존 분석 계약과 아직 통합하지 않았다. 최신 제품 방향을 구현할 때 계약·데이터 모델을 검토해야 하며 단순히 키만 넣으면 완성되는 상태가 아니다. 프론트 `VITE_*` 값에는 비밀키를 넣지 않는다.

## 실행과 이어가기

Windows PowerShell 설정과 명령은 루트 `README.md`를 따른다. 먼저 `npm ci` 후 `/festival.html`을 열어 현재 범위를 파악한다. Node.js 24.x를 기준으로 안내하며 백엔드는 JDK 17 이상이 필요하다.

일반 프론트 개발 포트는 5173, 백엔드는 8080이다. 과거 채팅의 8765 정적 서버는 자동 실행되지 않는다. `coaching.html`에 포함된 연결 점검은 8081 전용 설정이므로 일반 `/integration.html`의 8080과 구분한다. 이전 Mac의 절대 경로·실행 중 서버·로컬 DB는 새 컴퓨터에 생기지 않는다.

자료를 읽은 뒤 최신 방향과 미완료 범위를 짧게 요약하고 사용자의 다음 요청에 맞춰 작업한다. 과거 코칭 문서의 비교 시험안이나 AI의 제안을 현재 합의된 일정·검증 결과로 해석하지 않는다.

## 이번 이전 작업의 검증 기록

2026-11-19 Mac, Node.js 24.15.0, JDK 23.0.1에서 확인. Windows 실기 실행을 확인한 것은 아니다.

- 프론트 production 빌드와 확장 산출물 검사 통과.
- API 클라이언트 7개, 댓글 맥락 6개 테스트 통과.
- 백엔드 `:backend:test :backend:bootJar` 통과. Gradle 10 관련 기존 deprecated 경고 있음.
- 린트에서 festival 컴포넌트의 export 누락 1건 발견, 기본 export로 수정 후 린트·빌드·확장 검사를 다시 통과.
- 이번 업로드 준비에서는 브라우저 동작을 새로 검증하지 않았다. 이전 관련 채팅에는 패널 열기·닫기·선택 유지·원문 이동 확인 보고가 있다.

이 문서는 관련 채팅 ‘작업 이어가기’, ‘Summarize past work’, ‘ScrollFact 프론트엔드 분석’의 최근 요청·결과와 현행 파일을 기반으로 작성했다. 모든 채팅 원문·도구 로그·내부 추론을 GitHub에 게시한 것은 아니다.

- 같은 날 추가: 검토 HTML에서 수동 핵심 구절 표시 스크립트와 전환 UI를 제거했다. 이제 모든 자료 없음 구절에 얇은 노란 밑줄이 적용된다. 과거 스크린샷은 이전 상태다. 다섯 분류 전체의 새 시각 체계는 아직 제안 단계다.

## 2026-11-23 포스터 에셋만 전달

사용자는 포스터를 직접 조립하기로 변경했다. 추가 PPT 제작 대신 기능 화면 정확히 2장(글 맥락 분석, 관점 파악)과 배경만 `output/poster-assets-2026-11-23/ScrollFact-poster-assets.zip`으로 제공한다. 기능 화면은 검토 HTML에서 강조 테두리를 넣어 캡처했다. 배경은 원본 추출이 아니라 기존 포스터 색감 재현이며 JPG/SVG를 함께 제공한다.

- 에셋 v2: 사용자가 전체 화면에서 기능이 작고 테두리만으로 설명 표시가 불분명하다고 지적했다. `output/poster-assets-2026-11-23/v2/`에 실제 DOM의 기능 부분을 확대 발췌한 2장과 ZIP 제공. 주황 번호·화살표·의견 구절 강조를 포스터용 설명으로 명시했다. 서비스 구현 변경은 없다.

- 중요 정정: 사용자는 v2의 DOM 발췌·재배치를 UI 임의 변경으로 거절했다. 앞으로 기능 사진은 실제 화면의 연속된 캡처 영역을 자르거나 비례 확대하고 바깥 주석만 추가한다. v3/ScrollFact-real-screen-assets.zip이 이를 반영한 교체 에셋이다. v2는 사용하지 않는다.

- 인쇄용 후속 에셋: 기존 JPG 확대의 흐림을 해결하기 위해 `output/poster-assets-2026-11-23/print/`에서 원본 HTML을 iframe으로 실제 렌더링하고 연속 패널 영역을 클리핑했다(UI 내부 재배치 없음). 두 PNG 4320×3000, 로컬 PPT 6번 이미지 칸 비율 1.44:1. 첫 사진은 실제 기사 분석 패널의 해설/재확인/선택 문단, 두 번째는 전체 의견 게이지/펼친 발언/원문 링크. `ScrollFact-section6-print.zip` 전달.

### 추가 R2-B67~B68: 본문 해설 경로 확인

실제 GeminiNarrativeReader로 기존 기사 분할16/8/17개를 비교해2/2/3단위 생성, 모두 집계 기준일2일 누락과 평가 귀속 문제가 남았다. 새 서울시 안내문21개 원문을 두 번 읽어 핵심 이용조건은 보존했으나 반복에서 예정→확정 및 일부 행사 정보 누락이 나타났다. 이번5작업/5HTTP 모두 구조통과/첫호출11~14초이지만 의미 품질 완료 아님. 누적245작업/264HTTP. 두 무료프로젝트만 사용, research-3미사용. 이번 운영 코드 수정 없음, 사전기준·수동검토 기록 추가. 마지막 전체검사는 B66의241개/233통과/8생략/실패0이며 이번 재실행 아님. 프론트·8080·계정·키·503정책 보존. 단계1 외부검증 없음/확인하지 않음, 단계2 별도 사용자 실행 유지. [수동 검토](../research/original-content-production-reading-reviews-2026-12-03.json), [집계](../research/original-content-usage-through-b68.json). 목표 미완료, 연구 계속.

### 추가 R2-B69~B70: 자동 질문 평가의 미포함 영역

B68 원문 자동 질문은4개, 전체문맥 유지3범위 분담은16개였으나 휴관일 예정·책멍 매주·발언자 기대 등을 여전히 놓쳤다. 질문 답안 자체의 매주 일반화와 답 전제 문제도 확인해 운영 합격 검사로 미채택. 기존 고정 QA 성공을 일반화하지 않았다. 이번4작업/4HTTP,누적249작업/268HTTP. 두 무료프로젝트만 사용/research-3미사용. 운영코드·프론트·8080·계정·키·503정책 변경 없음. 연구 기준·검토 기록만 추가. 마지막 전체 회귀는B66 241개/233통과/8생략/실패0. [자동질문검토](../research/original-content-auto-question-reviews-2026-12-03.json), [집계](../research/original-content-usage-through-b70.json). 1단계 확인하지 않음/별도2단계 유지. 목표 미완료; 생성 자체의 압축을 줄이는 다음 후보를 과거 실패와 대조할 것.

### 추가 R2-B71~B72: 목록 지시만으로는 일관성 부족

서사+목록 지침은 서울시 첫회에 목록과 세부 보존이 좋아졌지만 반복과 기술 문서에서는 줄글로 돌아왔다. 원문 기사에서 예고ID를 뒤 단위에 옮겨 연속소유권 검증 실패도 발생, 검증완화 없이 미채택. 내용의 집계일 누락·평가단정은 별개로 남는다. 이번5작업/6HTTP(5031회후재시도성공),4구조통과/1실패. 누적254작업/274HTTP. 무료2프로젝트만/research-3미사용. 이번 운영코드 변경 없음; 최근전체검사는B66 241개/233통과/8생략/실패0. 프론트·8080·계정·키·503정책 및 단계1/2분리 유지. [검토](../research/original-content-list-narrative-reviews-2026-12-03.json),[집계](../research/original-content-usage-through-b72.json). 다음은 구조적 설명요소 후보를 검토하되 기존조항/관계계획 실패를 반복하지 않는지 확인. 목표 계속 진행 중.

### 추가 R2-B73: 연구용 설명·세부항목 구조

NarrativeDetailsResearch(test-only)와 narrativeDetails 옵션을 추가. 각세부항목의 원문ID를 보존하며 서버가 Markdown목록을 조립, 기존원문검증 유지. 3호출중서울시/PEP는목록생성,기사는coverage실패. 내용의예정/주기/조건누락은남아기본미채택. 전체회귀243개/235통과/8생략/실패0/오류0,bootJar성공. 누적257작업/277HTTP,두무료키만. 프론트·8080·계정·키·503정책·단계1/2분리보존. [검토](../research/original-content-detail-narrative-reviews-2026-12-03.json),[집계](../research/original-content-usage-through-b73.json). 목표미완료. 다음은내용조건과양태압축을다루되과거조항/행동분리실패참고.

### 추가 R2-B74~B75: 전체문맥·좁은출력범위 비교

PEP section31 단독 영어/연구용한국어번역/전체문맥포함3회에서핵심8조건을보존했으나번역오류·의무약화·시점추가·deprecated확정표현이남음. 연구runner에narrativeContextPassages옵션추가(id/text만전달,기존출력범위검증유지),운영미적용. 알려진실패문단선택회귀이며일반화금지. 다음은전체문서를누락없이담당분할한비교필요. 누적260작업/280HTTP,무료2키만. 전체회귀243/235통과/8생략/실패0,bootJar성공. 프론트·8080·계정·키·503·단계1/2분리보존. [검토](../research/original-content-focused-narrative-reviews-2026-12-03.json),[집계](../research/original-content-usage-through-b75.json). 목표미완료.

### 추가 R2-B76~B77: 전체 문서 분담 결과

원래 소제목별로 PEP42원문/7호출, 서울시21원문/4호출을 빠짐없이 처리하고 결과ID도 순서·중복·누락 검사 후 연결했다. 모두 구조 통과지만 조건 누락/예정→완료/매주 범위 확대/문체 불일치가 남아 기본 도입 안 함. 첫 시작~마지막 완료는77.542초/43.249초, 입력33016/19266토큰. 연구 직렬 실행이며 서비스 성능 인증 아님. 누적271작업/291HTTP,무료2프로젝트만. 이번 Java변경 없음, 최근 전체회귀는B75 243개/235통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·단계1/2분리 보존. [검토](../research/original-content-whole-narrative-windows-reviews-2026-12-03.json),[집계](../research/original-content-usage-through-b77.json). 다음은 단순 분담 증가보다 동일 입력·형식의 무료모델 본문 비교 등 다른 원인을 검토. 목표미완료.

### 추가 R2-B78~B80: 무료 모델 본문 비교

3.1은서울시예정/기사2일일부복원했지만새누락·강화·coverage실패남음. PEP30초타임아웃2회후90초허용연구재확인은15초성공(제한상향효과단정금지),예외/테스트유지누락·허용의절차화남음.3.8는503두회로품질자료없음.기본모델전환안함. 누적276작업/298HTTP,무료2키만. 이번코드변경없음,최근전체검사는B75 243/235통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·단계1/2보존. [검토](../research/original-content-model-narrative-reviews-2026-12-03.json),[집계](../research/original-content-usage-through-b80.json). 다음은coverage오류의누락/범위이동진단을구체화하되내용보존은별도평가. 목표미완료.

### 추가 R2-B81: 원문 참조 오류 진단 개선

ReadingNarrative에서 없는본문참조/다른단위참조/중복참조/미연결참조를 각각 NARRATIVE_UNKNOWN_REFERENCE, NARRATIVE_REFERENCE_OUTSIDE_UNIT, NARRATIVE_DUPLICATE_REFERENCE, NARRATIVE_MISSING_REFERENCE로 구별한다. 로그는 배열위치와 고정코드만이며 임의ID·원문·모델텍스트를 포함하지 않는다. ReadingNarrativeRepair 로컬 검증에도 전체 본문ID 집합을 제공해 다른단위참조를 없는ID로 오진하지 않게 했다. 기존거절기준·경계유지. 새테스트2개와 전체245개/237통과/8생략/실패0/오류0,bootJar성공. API추가호출없어276작업/298HTTP 유지. 소스수정만,8080재시작/프론트/계정/키/503변경없음. 단계1/2분리유지. 내용품질완성아님; 이후비교시원문참조실패종류를별도로대조. 목표계속진행중.

### 추가 R2-B82~B83: 최소수정 예시 비교

DeFacto/장문평가 연구 초록을 읽고 합성교정예시4개를 기존 최소수정계약에 비교했다(논문구현재현아님). 대조7수정은없는oldText로실패,후보4수정은기간/행사명/주기보완했지만예정상태오류를놓침. 암묵적제한의정상대조오탐은확정하지않고명시적정상대조B83은edits=[]확인. 운영미적용. 누적280작업/302HTTP,무료2키만. 코드변경없고최근전체검사는B81 245/237통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·단계1/2분리보존. [검토](../research/original-content-feedback-edits-reviews-2026-12-03.json). 목표미완료.

### 추가 R2-B84~B85: 새 합성 사례의 최소수정 검토

공유공방 안내·발언 합성 원문에서 명백한 오류와 미세한 조건 누락을 비교했다. 대조/예시 후보 모두 주요 오류를 복원했고 정확한 해설은 edits=[]였다. 예시 후보는 수정 범위가 작았지만 두 방식 모두 성공해 우월성은 입증되지 않았다. 대조 수정에서 ‘아니고’를 ‘아니므로’로 바꾸는 인과 연결 추가, 수정 사유에서 누락을 배타 조건으로 과장하는 문제도 확인했다. 실제 서울시 글의 예정 표현 누락은 해결되지 않은 상태다. 5작업/6HTTP(503 한 번 후 재시도 성공), 누적285작업/308HTTP. 무료 두 프로젝트만 사용, research-3 미사용. 운영 적용 없음. 최근 전체 회귀는B81 245개/237통과/8생략/실패0/bootJar성공이며 이번 재실행 아님. 단계1 외부검증 없음/확인하지 않음과 별도2단계 유지. [검토](../research/original-content-workshop-edit-reviews-2026-12-03.json). 목표 미완료.

### 추가 R2-B86: 실제 해설의 전체·단위별 최소수정 비교

동일한 서울시 원문과 B73 해설에 같은 B82 예시 지침을 적용했다. 전체 검토1회는4수정으로 예정 상태를 다시 놓쳤고, 기존6단위별 검토는8수정으로 예정·책멍 주기·행사명 복원을 확인했다. 모든21원문을 빠짐없이 배정했다. 단위3과 발언자 기대 문단은 유지했다. 다만 도입부와 뒤 설명의 중복이 늘었고, 이미 올바른 주관기관 문의 표현도 오류로 취급했다. 웹주소 누락은 남았다. 알려진 사례의 회귀이며 새 실제글 일반화 성과 아님.

7작업/7HTTP 모두 구조통과. 전체 검토15.771초 대 단위별 작업시간 합49.248초(연구시간, 서비스SLA 아님), 호출수1→6으로 증가하므로 기본 도입하지 않는다. 누적292작업/315HTTP, 무료 두 프로젝트만, research-3 미사용. 이번 연구runner 테스트 성공; Java변경 없고 최근 전체 회귀는B81 245개/237통과/8생략/실패0/bootJar성공이다. 단계1 원문 충실도와 별도2단계 외부판단 분리, 프론트·8080·계정·키·503정책 보존. [검토](../research/original-content-unit-edit-reviews-2026-12-03.json). 목표 미완료.

### 추가 R2-B87~B88: 전체문맥 유지·수정범위 제한과 평가 정정

연구용 NarrativeRevisionResearch에 reviewUnitIds를 추가했다. 모든 원문과 해설은 제공하되 지정 단위의 paragraphId만 스키마·apply에서 허용하며, 범위 밖 수정과 비정상 범위를 거절한다. 원문 전체 유지·입력 불변·범위 밖 수정 거절 테스트2개 추가. 운영 경로 기본 적용은 없다.

B87 전체문맥+단위범위는 도입 중복을 줄이고 예정 명시와 책멍 주기를 보완했지만 수식어·동의어 과잉수정이 남았다. B88 의미 차이 없는 축약 유지 지침은 도입을 유지했으나 예정 명시는 복원하지 않고 주관기관 문의의 올바른 포괄 표현도 오류로 취급했다. 기본 미채택. 이번12작업/14HTTP,503 두 번 각각 재시도 성공. 누적304작업/329HTTP, 무료 두 프로젝트만, research-3 미사용.

**평가 정정:** 이 서울시 초안은 이미 설치 완료라고 명시하지 않고 전체적으로 향후9월 행사를 설명한다. 이전 ‘예정→확정 오류’ 단정은 과도했다. 명시적 예정 상태 보존/독립 읽기 오해 위험과 명백한 완료 사실 날조를 분리한다. ‘예정’ 단어의 복원만으로 의미 정확도 향상이라고 세지 않는다. 책멍 주기 누락은 별도의 명확한 누락으로 남는다. 이전B82/B86 검토JSON에도 이 정정을 덧붙였다.

전체 회귀247개/239통과/8생략/실패0/오류0,bootJar성공. 프론트·8080·계정·키·503정책 변경 없음. 단계1 확인하지 않음/단계2 사용자 별도 실행 유지. [검토](../research/original-content-context-scope-edit-reviews-2026-12-03.json),[집계](../research/original-content-usage-through-b88.json). 목표 미완료. 다음은 기존 실패에 맞춘 지침 추가보다 명백한 의미 오류와 명시성 선호를 분리한 평가를 새 실제글에 적용할 것.

### 추가 R2-B89~B90: 새 실제 제품 소개 글의 내용·주장 귀속

새 원문은 [Firefox 공식 블로그 기능 소개](https://www.firefox.com/en-US/blog/firefox-146/) (2025-12-09). 출력 전 플랫폼·언어 출시 순서·오프라인 전제·부분 번역·설정 경로·아이콘 작성자·선택 검색·주장 귀속 기준을 고정했다. 연구용으로 본문 p/li26개를 수집하고 소제목을 보존했으며 이미지/링크된 인터뷰/확장 DOM 추출은 이번 검증 범위가 아니다. 원문을 가져오는 행위는 분석 입력 확보이며 단계1 외부검증이 아니다.

실제 GeminiNarrativeReader 두 번 모두5단위/구조통과, 주요 플랫폼과 다운로드 후 오프라인 조건을 보존했다. 두 번째는 이전 출시 시점·연구 배경·인터뷰 안내가 빠졌으며, 두 번 모두 홍보·개인정보 보호 주장을 해설자의 단정처럼 전달하는 문제가 남았다. 새 사례 평가는여기까지이며 이후는알려진 회귀다.

B90은 동일 soft narrative 계약에서 기존지침과 일반적인 발언귀속지침을 비교했다.4/5단위 구조통과, 후보에서 Perplexity 정책을 규정으로 표현하는 개선은 있지만 번역 개인정보 주장과 안전하다는 제목은 여전히 귀속이 불명확하다. 작성자 핸들과 인터뷰 누락도 생겼다. 운영 기본 미채택. 본문 조건 보존과 주장 귀속을 별도로 평가해야 한다.

이번4작업/4HTTP 모두 첫응답성공,누적308작업/333HTTP. 무료두프로젝트만/research-3미사용. Java변경없음;연구runner실행성공,최근전체회귀는B88 247개/239통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503정책·단계1/2분리유지. [첫 평가](../research/original-content-firefox-first-review-2026-12-03.json),[귀속 비교](../research/original-content-firefox-attribution-review-2026-12-03.json). 목표미완료. 다음은단순 지침누적의한계를 고려해 발언귀속을 실제출력에유지시키는방법을검토하되내용누락과반복경고가늘지않는지함께검증할것.

### 추가 R2-B91: 짧은 간접화법 지침 비교

기존 긴 귀속지침과 간결한 간접화법 지침을 Firefox·기존 기사에서 동일 soft narrative 계약으로 비교했다. 짧은 후보는 주장 귀속이 눈에 띄게 늘고 기사 주요 집계기준일2일을 복원했지만 매문장 설명해요 반복, 긴 단일문단, 설정경로 번역, 작성자핸들 누락이 생겼다. 기사에서 종가기준·비교구간종료일 누락도 남았다. 대조 기사출력은예고 source3을뒤단위로옮겨구조거절. 후보를운영기본으로채택하지않는다. 길이만의효과를분리한실험아니며기존사례회귀다.

이번4작업/4HTTP,3구조통과/1거절. 최초계획의지원하지않는호출예산3은API전거절되어2로바꿨으며그거절은API실패에세지않는다. 누적312작업/337HTTP,두무료프로젝트만/research-3미사용. 후보지침을test/resources/quality/prompts/r2-b91-reported-candidate.ko.txt에재현용보존,운영리소스아님. 이번Java변경없음. 연구실행완료,최근전체회귀는B88 247/239통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·단계1/2분리보존. [검토](../research/original-content-reported-speech-reviews-2026-12-03.json). 목표미완료. 다음후보는단위도입에서귀속을세우고내용문단은자연스럽게이어가는방식과정확한표기보존을함께검증할것.

### 추가 R2-B92: 단위 귀속·문단 역할·정확한 표기 보존

B91 후보에 단위 도입 귀속, 설명 역할별 문단 분리, 원래 메뉴 경로와 식별자 보존을 추가했다. Firefox는 설정 경로·핸들을 복원하고 긴 번역 설명을3문단으로 나눴으나 귀속동사반복과 유출되지않는다는 확대표현은 남았다. 기존기사는종가기준이복원됐지만2일이이날로다시누락됐다. PEP는정확한매크로/변경이력링크를보존했으나미문서화가자동비공개아님을누락하고새함수추가가능성을확정절차로바꿨다. 같은배치의B91 PEP대조는해당비공개예외와컴파일경고허용을보존했지만반복말투와조건압축이남았다. 후보기본미채택.

4작업/4HTTP/4구조통과, 의미완성아님. 누적316작업/341HTTP,무료두프로젝트만/research-3미사용. Java변경없음,연구실행성공. 최근전체회귀는B88 247/239통과/8생략/실패0/bootJar성공. 후보를test/resources/quality/prompts/r2-b92-scoped-voice-candidate.ko.txt에보존. 프론트·8080·계정·키·503·단계1/2분리보존. [검토](../research/original-content-scoped-voice-reviews-2026-12-03.json). 목표미완료. 조건누락을말투개선으로상쇄해합격시키지않는다. 다음모델비교시과거모델실패사유를확인해불가능했던경로를무작정반복하지말것.

### 추가 R2-B93~B94: 무료 모델의 호출 실패와 내용 품질 분리

이전기록에서Gemini2.5는404두번이어서재시도하지않고,503/타임아웃이었던3.6과Gemma26을재확인했다. 동일Firefox원문/B92지침으로3.6은첫HTTP200약33.8초에5단위해설을반환,설정경로·핸들·언어순서·오프라인전제·이전릴리스·인터뷰안내를보존했다. 개인정보주장의귀속은여전히완전하지않다.90초연구허용내응답이지만제한상향만의인과효과라고단정하지않는다. Gemma는90초타임아웃후503으로내용평가불가.

이어3.6의기사/PEP를검사했으나각각503두번으로답변없음.이번4작업/7HTTP중답변1건이며이표본을서비스성공률로일반화하지않는다.누적320작업/348HTTP. 무료두프로젝트만/research-3미사용. 기본모델·프롬프트·운영재시도변경없음. Java변경없고최근전체회귀B88 247/239통과/8생략/실패0/bootJar성공. 연구runner완료는전송성공을뜻하지않음.

의견경로도재검토했다. 현재별도opt-in GeminiPerspectiveReader/CommentReadingContract는댓글당target/position한개이며다중대상의견표현에제약이있다. 연구용CommentPositionsResearch/CommentActionsResearch/조항후보는있지만B62~B66조건강화·누락실패를검토한뒤진행해야한다. 본문만의품질을전체목표완료로보지않는다. 프론트·8080·계정·키·단계1/2분리보존. [검토](../research/original-content-model-recheck-2026-12-03.json). 목표미완료.

### 추가 R2-B95~B97: 복수 판단·부정범위·조건 참조

새 합성 회의 토론8댓글에 서로 다른 정책 찬반, 인용된 반대에 대한 반대, 필요조건과 의무 구별, 질문, 인용만/감사, 같은 작성자의 입장 변경을 넣고 기준을 입력 밖에 고정했다. B95 두 회는 대부분 보존했지만 조건부 찬성을 position에 무조건 찬성으로 쓰고, 한 회는 의무라는 뜻이 아님을 별도 의무화 반대로 만들었다. B96 일반 부정범위 지침은 두 회 모두 해당 오류를 보완했으나 조건 설명의 두 번째 원문 문장을 참조하지 않았다.

B97 실제 정책토론 전체문맥/5댓글 회귀는 구조통과했지만MAY범위·SHOULD강도가 여전히 축약되며 조건에 해당하는 원문 참조도 불완전하다. 합성 성공을 실제 토론 해결로 간주하지 않는다. 다음 구현은연구용qualificationQuoteRefs로조건참조를분리요구하고같은댓글소유권·빈값일치를검증한뒤참조집합에보존하는것이다. 합치기전에기존positionQuoteRefs를검증하여인용문만선택한입장이조건참조를붙여검증을우회하지않도록할것. 참조존재가내용정확성을인증하지는않는다.

이번5작업/5HTTP/모두구조통과,누적325작업/353HTTP. 무료두프로젝트만/research-3미사용. 합성fixture와후보지침test/resources에보존,운영기본변경없음. Java변경없고최근전체회귀B88 247/239통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·단계1/2분리유지. [검토](../research/original-content-mixed-target-reviews-2026-12-03.json). 목표미완료.


### 추가 R2-B98: 조건 설명의 참조를 명시적으로 보존

연구용 CommentQualificationReferences와 runner 옵션을 추가했다. qualificationQuoteRefs를 필수 배열로 받고 조건 설명의 빈값 여부·같은 댓글 소유권·중복을 검사한다. 기존 입장 참조를 먼저 검증한 뒤 조건 참조를 합쳐, 인용문만으로 된 입장이 조건 참조를 붙여 통과하지 못하게 했다. 운영 기본 경로는 변경하지 않았다.

합성 회의 두 회 모두 comment3의 비의무 조건 문장 s2를 명시적으로 반환하여 s1/s2 연결이 보존됐다. 다만 한 회는 수집 중단 조건을 별도 입장으로 중복했다. 실제 정책 토론은 comment6의 MUST/SHOULD/MAY/SHOULD NOT 구별을 포괄 문장으로 축약했고 comment25의 매크로 사용 불가 시 런타임 경고 강력 권장을 누락했다. 참조 존재와 의미 완전성은 다른 검사다. 의미 품질 해결로 채택하지 않는다.

이번3작업/3HTTP 모두 첫 응답 구조통과. 누적328작업/356HTTP, 무료 두 프로젝트만 사용, research-3 미사용. 새 회귀4개 포함 전체251개/243통과/8생략/실패0/오류0, bootJar 성공. 프론트·8080·계정·키·503 정책 유지. 단계1 확인하지 않음과 별도 실행 단계2 외부 판단 계약을 유지했다. 목표 미완료. 다음에는 조건 참조를 늘리는 것보다 동일 판단 대상 안의 대안별 조건·허용/권장/필수 차이가 실제 설명에 보존되는지를 별도로 검증해야 한다.

[검토](../research/original-content-qualification-reference-review-2026-12-03.json), [집계](../research/original-content-usage-through-b98.json).


### 추가 R2-B99~B100: 경우별 강도 보존 후보와 새 합성 사례

같은 대상의 경우별 적용 대상·행동·강도를 position 안에 쓰고 예외와 기본 방침을 모두 보존하도록 지침을 추가했다. B99 기존 회의에서는 대안과 입장 보류 조건의 중복이 줄었다. 실제 정책 토론에서는 MUST/SHOULD/MAY 경우와 매크로 불가 시 런타임 경고 권장/위험 시 예외가 복원됐지만, best effort 대상이 런타임 경고에서 컴파일러 경고로 바뀌었다. SHOULD NOT의 권장 강도도 명확히 남지 않았다. 다른 댓글의 명시적 동의 일부도 누락됐다.

B100은 생성 전에 기준을 고정한 새 합성 장비 대여 토론3댓글이다. 교육 필수·권장·불필요, 고장 물건 공통 제한, 신청 대안과 문자만으로 예약 확정이 아님, 보증금 판단 보류는 보존됐다. 그러나 온라인 신청 선호를 의무로 강화하고 한 방침의 예외를 여러 target으로 분리했다. 단순 내용을 더 많이 담는다고 올바른 의견 집계가 되지는 않는다. 이번 후보는 기본 미채택. 후속 작업은 조항의 상세 보존과 독립 의견의 집계를 분리해야 하며, 이전 positionClauses 실험의 실패를 확인한 뒤 계약을 바꿀 것.

이번3작업/3HTTP 구조통과. 누적331작업/359HTTP, 무료 두 프로젝트만 사용/research-3 미사용. 후보 지침과 새 입력·평가 기준을 test/resources에 보존했다. Java 변경 없음, 연구 runner 완료. 최근 전체 회귀 B98 251개/243통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·1단계/2단계 분리 유지. 목표 미완료.

[검토](../research/original-content-case-strength-review-2026-12-03.json), [집계](../research/original-content-usage-through-b100.json).


### 추가 R2-B101: 상세 입장 보존과 관점 묶음의 실패 분리

B62~B66 기록을 재검토했다. 조항 배열도 대부분 단일 설명으로 압축됐고 합성 한국어 성공은 기존 형식에서도 재현돼 형식 효과가 입증되지 않았다. 이번에는 이미 생성된 해석을 고정하고 기존 묶음 지침과 기본 방침/예외를 완결된 관점으로 묶는 후보를 비교했다.

장비 사례는 두 방식 모두9대상으로 나뉘어 신청의 기본 방침과 예외를 다시 합치지 못했다. 실제 정책 토론 후보는 런타임 경고 선택 주장, 생략 비동의, 위험 시 예외를 같은 그룹에 넣었고 원래 선택 입장에 없는 활성 유지보수 조건을 그룹명에 더했다. 초기 컴파일러/런타임 오해도 전파됐다. 원문/해석 불변 보존만으로 그룹 제목과 배정의 의미 정확성이 보장되지 않는다. 후보기본미채택. 이전 pair 실험과 대조해 같은 대상·양립 가능성·같은 이유의 구분을 점검해야 한다.

연구용 PositionClusterResearch는 대상 안의 overlappingCommentIds, groupCommentMembershipCount, commentGroupsDisjoint를 추가했다. 같은 댓글의 여러 조항이 한 그룹이면1회, 여러 그룹이면 중복 소속을 표시한다. 서로 다른 댓글을 서로 다른 사람으로 추정하지 않으며 비율을 만들지 않는다. 이 검사는 중복 소속만 감지하며 의미상 잘못 묶인 의견을 인증하지 않는다. 실호출은 이 변경 전 컴파일된 코드로 완료됐고 새 메타데이터는 로컬 회귀에서 검증했다.

이번3작업/3HTTP 모두 구조통과. 누적334작업/362HTTP, 무료두프로젝트만/research-3미사용. 전체252개/244통과/8생략/실패0/오류0,bootJar성공. 프론트·8080·계정·키·503 정책과1단계/2단계분리 유지. 목표 미완료.

[검토](../research/original-content-complete-view-cluster-review-2026-12-03.json), [집계](../research/original-content-usage-through-b101.json).


### 추가 R2-B102: 전체 묶음과 쌍 비교의 불일치 진단

B51~B57의 쌍 실험을 재검토했다. 과거에는 같은 실제 조건부 쌍도 반복에 따라 잘못 합쳤으므로 쌍 검사를 자동 정답 판정기로 취급하지 않는다. B101에서 잘못 합쳐진3입장으로3쌍을 만들고 기존 해석 포함/원문만 각각 비교했다. 두 호출 모두3/3 분리로 사전 기준과 일치했다. 새 합성5쌍은 같은 이유·동등 조건은 병합, 다른 이유·예약 확정 조건·필요조건과 의무 차이는 분리하여5/5 일치했다. 다만 원문만 응답은 작성자 식별자를 브렛 캔버스/메탄으로 잘못 옮겼다. 결정과 설명 문장의 품질을 별도로 본다. 이번 성공만으로 안정적 자동 검증이 증명되지 않는다.

연구용 PositionGroupPairAudit를 추가했다. 그룹 내 모든 쌍에 대해 separate/uncertain/not_checked를 보고하며, a-b와 b-c가 merge여도 검사하지 않은 a-c를 승인하지 않는다. 원래 묶음·해설을 수정하거나 자동 분리하지 않는다. 이 진단은 향후 수선 경로의 입력이며 원문 누락·그룹명 내용까지 검증하지 않는다. 두 로컬 회귀로 비추이적 승인 방지, 역순 쌍 처리, 불확실/분리 표시, 원본 불변을 확인했다.

이번3작업/3HTTP,누적337작업/365HTTP. 무료두프로젝트만/research-3미사용. 전체254개/246통과/8생략/실패0/오류0,bootJar성공. 프론트·8080·계정·키·503·1단계/2단계분리 유지. 운영 기본 미연결. 목표 미완료. 다음은 충돌을 감지하는 데서 끝내지 않고 원래 내용을 보존한 묶음 수선이 실제로 가능한지 검증하되, 쌍 판단을 무조건 강제한 임의 분리로 대체하지 말 것.

[검토](../research/original-content-group-pair-audit-review-2026-12-03.json),[집계](../research/original-content-usage-through-b102.json).


### 추가 R2-B103~B104: 검토 의견을 이용한 묶음 수정

B101의 원문·초기 해석·묶음을 고정해 재검토만 시킨 대조와 B102 쌍 비교를 함께 제공한 후보를 비교했다. 대조는 잘못된 런타임 경고 병합과 활성 유지보수 조건을 유지했다. 후보는 세 입장을 같은 대상 아래 각각 분리하고 제목의 활성 유지보수를 공개/PyPI로 바꿨다. 다만 초기 해석의 컴파일러 경고 오해는 그대로 전파됐고 공개와 PyPI의 범위를 하나로 묶는 것도 별도 검토가 필요하다. 한 회씩 결과로 인과적 개선률을 주장하지 않는다.

B104는 새 합성3댓글에 의도적으로 잘못된 pairReview를 넣었다. 같은 퇴근 후 이용 이유를 분리하고 상권 매출 이유와 합치라는 두 잘못된 검토 모두 따르지 않았으며 원래 올바른2그룹을 유지했다. 입력과 사전 기준을 test/resources에 보존했다. 단순 합성 성공을 모든 잘못된 검토에 대한 내성으로 일반화하지 않는다.

이번3작업/3HTTP 구조통과. 누적340작업/368HTTP, 무료두프로젝트만/research-3미사용. Java변경없음,연구runner완료. 최근전체회귀B102 254개/246통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·단계1/2분리 유지. 운영 기본 미연결,목표 미완료. 다음은 이 제한된 수선을 연구 경로에서 재현 가능하게 연결하고 수정 전후 배정·참조 보존을 검사하되, 초기 해석 오류와 그룹 제목 오류도 별도로 평가해야 한다.

[검토](../research/original-content-cluster-repair-review-2026-12-03.json),[집계](../research/original-content-usage-through-b104.json).


### 추가 R2-B105: 묶음 수정 이력의 재현 가능한 검증

연구용 PositionClusterRevision을 runner에 연결했다. previousGrouping이 있는 입력은 수정 전·후 모두 기존 완전배정 검증을 통과해야 한다. 서버가 입력 positions를 그대로 복원하고 대상/제목/동료 입장 변경과 합쳐짐/분리됨을 별도 파일에 기록한다. 순서만 바뀐 것은 수정으로 세지 않으며 semanticVerified=false를 명시한다. 누락·없는 ID 거절, 조건·참조 불변, 순서/제목 변경 구별을3회귀로 검사했다.

B105 실호출2건에서 정책의 문제3쌍 분리가 다시 재현됐고 모든 입력 입장 필드가 그대로 보존됐다. 잘못된 검토를 주입한 합성도2그룹 유지, 제목1개만 바뀌었다. 정책의 초기 컴파일러/런타임 해석 오류는 남았으며 c25p2 그룹 제목은 원문의 매크로 사용 불가→런타임 경고 권장→위험 시 문서 대체 관계를 매크로 대신 문서라는 말로 압축했다. 배정 수정 성공이 제목 의미 정확성까지 인증하지 않는다.

이번2작업/2HTTP 구조통과. 누적342작업/370HTTP,무료두프로젝트만/research-3미사용. 전체257개/249통과/8생략/실패0/오류0,bootJar성공 후 실호출완료. 프론트·8080·계정·키·503·1단계/2단계분리 유지. 운영 자동 수정 루프에 연결하지 않았고 목표 미완료. 다음에는 묶음 제목이 모든 구성원의 공통 입장을 정확히 대표하는지와 원문 조건의 적용 대상 오류를 검증할 것.

[검토](../research/original-content-cluster-revision-trace-review-2026-12-03.json),[집계](../research/original-content-usage-through-b105.json).


### 추가 R2-B106~B107: 그룹 제목의 구성원별 원문 충실도

SourceFidelityResearch를 재사용해 B105의 문제 제목을 각 구성원 원문과 따로 대응시켰다. 평가 전3개 오류 기대와 올바른 표현2개/반대 표현1개 대조를 고정했다. B106 배치 두 회는4/6,6/6으로 달랐다. 첫 회는 comment25만 근거인 제목을 comment23 발언으로 정당화하고 매크로/런타임 경고 대체 관계 오류도 승인했다. 작성자 이름 오인도 있었다. 구조 통과가 의미 검증의 안정성을 보장하지 않는다.

B107은 오판된2개 제목 각각의 원문 하나만 전송했다. 둘 다 meaning_changed로 기대와 일치했고 두 번째는 매크로 불가→런타임 권장→런타임 위험 시 문서 대체 관계를 정확히 짚었다. 첫 번째 설명은 조건 누락에 집중하여 모든 대상 오류까지 짚지는 않았다. 각1회라 입력 분리 효과를 확정하지 않는다. 연구 원문 충실도 검사는 외부 사실검증이 아니며 확인됨으로 바꾸지 않는다.

이번4작업/4HTTP 구조통과. 누적346작업/374HTTP,무료두프로젝트만/research-3미사용. Java변경없음,연구runner완료. 최근전체회귀B105 257개/249통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·1단계/2단계분리유지. 운영기본미적용,목표미완료. 다음은 제목을 검증하는 호출만 누적하기보다 구성원별 원문의 공통 범위를 보존하는 생성·수정과 연결해 평가할 것.

[검토](../research/original-content-label-fidelity-review-2026-12-03.json),[집계](../research/original-content-usage-through-b107.json).


### 추가 R2-B108~B109: 제목 수정의 한계와 원문 해석 재생성

B108은 B106 첫 회의 label1 검토와 B107 원문별 검토2개를 수동 조합하여 제목 수정 입력에 넣었다. 자동 검토선택 파이프라인 검증이라고 하지 않는다. 두 회 모두 c23p1/c25p1을 분리했으나 c25p1의 컴파일러 대상 오해는 유지했다. 한 회만 공개/PyPI 두 입장을 분리했다. 제목과 배정만 바꿔서는 고정된 초기 해석 오류가 해결되지 않는다.

B109은 원문34개를 순서·내용 변경 없이 유지하고 comment25만 상세 해석 대상으로 두었다. 다른 대상 ID는 context로 바꾸며 작성자/인용 메타데이터도 대응시켰다. 대명사와 생략 대상은 가장 가까운 명사 대신 인용 질문과 응답의 관계로 해석하라는 일반 지침을 추가했다. 결과는 런타임 경고 대상, 엄격 의무 아님, 매크로 불가 시 런타임 강한 선호, 위험 시 문서/주석 허용과 이유를 한 입장에 보존했다. 최선이어야 한다는 한국어는 어색하다. 출력 범위와 지침이 함께 바뀌어 범위 축소만의 효과라고 단정하지 않는다. 반복과 일반화 미검증.

이번3작업/3HTTP 구조통과. 누적349작업/377HTTP,무료두프로젝트만/research-3미사용. Java변경없음,연구runner완료. 최근전체회귀B105 257개/249통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·단계1/2분리 유지. 운영기본미적용,목표미완료. 다음은 동일 전체문맥/단일대상에 지침 추가 전후를 비교하고, 수정된 해석으로 묶음을 다시 만들 때 의미와 제목까지 보존되는지 확인할 것.

[검토](../research/original-content-label-repair-upstream-review-2026-12-03.json),[집계](../research/original-content-usage-through-b109.json).


### 추가 R2-B110~B112: 지침 대조와 수정된 해석의 후속 묶음

B110은 전체문맥/단일대상을 유지하고 B99 지침과 대명사 지침 추가를 비교했다. 기본 지침은 comment25의 런타임 경고·권장·예외를 보존했지만 추가 지침은 경고 발생을 건너뛰기로 뒤집고3입장으로 쪼갰다. B109 성공만으로 지침 효과를 주장할 수 없다. 한 회씩 비교로 범위 축소의 안정성도 미입증이다.

B111은 B109의 수정된 comment25 해석만 교체하고 다른 해석은 고정해 묶음을 새로 생성했다. c22p1/c23p1/c25p1을 합쳐 컴파일러 경고 충분성과 런타임 선택/최선을 한 제목에 넣었다. 각 구성원이 모든 내용을 말한 것이 아니므로 서로의 주장을 합친 문장을 공통 입장으로 간주한 오류다. 초기 해석 개선만으로 후속 묶음 품질이 해결되지 않는다.

B112는 원문34개를 유지하고 comment6만 B99로 분석했다. MUST/SHOULD/MAY, 비공개 문서화 예외, 공개 우선, 공개 패키지 한정과 대기업 요청의 실무적 예외가 보존됐다. 그러나 SHOULD NOT을 한국어로 단순 제외라고 하여 비권장 강도가 명확하지 않다. 조항 수 증가나 약어 보존 자체를 완성으로 보지 않는다.

이번4작업/5HTTP 구조통과. 누적353작업/382HTTP,무료두프로젝트만/research-3미사용. Java변경없음,연구runner완료. 최근전체회귀B105 257개/249통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·단계1/2분리 유지. 운영기본미적용,목표미완료. 후속은 구성원 주장의 합집합이 아닌 각 구성원이 실제로 밝힌 공통 범위를 제목에 유지하는 생성 계약을 검토하되, 모든 차이를 지운 무의미한 공통 제목으로 대체하지 말 것.

[검토](../research/original-content-scoped-reading-regroup-review-2026-12-03.json),[집계](../research/original-content-usage-through-b112.json).


### 추가 R2-B113~B114: 공통 입장 제목과 대상 과분리

서로 다른 댓글을 묶을 때 제목의 각 주장·이유·조건이 각 구성원에게 성립해야 하고, 서로의 주장을 합친 제목이나 모호한 공통어로 차이를 지우지 말라는 지침을 추가했다. B113 실제 정책 두 회는 이전 합집합 제목 오류를 피했지만 런타임 경고 요구 수준을 여러 별도 target으로 나눴다. 같은 정책 안에서 다른 입장을 비교하는 구조가 약해졌다. c25의 기본/예외는 제목에서 여전히 축약됐다. 야간 개방 회귀는 같은 퇴근 후 이용 이유2댓글을 묶고 상권 매출 이유는 분리했다.

B114 새 합성 자료 기록 방식4댓글은 생성 전 기준을 고정했다. 개인 종이필기 허용/사진 금지의 동등한2댓글, 사진 허용/외부공유 금지, 모든 전자기기 금지를 한 대상3그룹으로 보존했다. 원문 그대로 만든 수동 해석을 입력한 묶음 전용 검사로 추출까지 검증한 것은 아니다.

이번4작업/4HTTP 구조통과. 누적357작업/386HTTP,무료두프로젝트만/research-3미사용. Java변경없음,연구runner완료. 최근전체회귀B105 257개/249통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·1단계/2단계분리 유지. 운영기본미적용,목표미완료. 다음은 같은 판단 대상을 맞추는 단계와 그 안의 다른 관점을 묶는 단계를 구별하는 계약을 검토할 것. 차이를 없애는 병합이나 비교 자체를 없애는 과분리 모두 통과로 세지 않는다.

[검토](../research/original-content-common-label-review-2026-12-03.json),[집계](../research/original-content-usage-through-b114.json).


### 추가 R2-B115: 판단 대상 정리와 관점 분류 분리

연구용 PositionTargetResearch와 runner position-targets 계약을 추가했다. 판단 대상 label/positionIds만 받고 기존 완전배정 검증기로 모든 입장 ID의 유일성·보존을 확인한다. 해석·조건·참조를 원래 입력에서 복원하며 stanceGroupingComplete=false를 명시한다. targetId는 이 출력 안에서만 사용하는 순서 ID이며 요청 간 안정 ID가 아니다. 같은 대상 배정은 같은 관점이라는 뜻이 아니다.2회귀로 상반된 입장 보존과 누락/중복/없는 ID 거절을 확인했다.

실제 정책 토론은7대상, 경고 관련5입장을 하나의 비교 대상으로 모았다. 합성 회의는 기록 여부·실명 공개·참가 조건·기록 방식·외부 공유의5대상으로 나누면서 조건부/보류/변경된 기록 입장은 같은 대상에 남겼다. 이전 실제 토론12입장/12대상 과분리를 피했으나 각1회이며 후속 관점 분류까지 성공한 것은 아니다. 기존 초기 해석 오류와 일부 어색한 대상명도 남는다.

이번2작업/2HTTP 구조통과. 누적359작업/388HTTP,무료두프로젝트만/research-3미사용. 전체259개/251통과/8생략/실패0/오류0,bootJar성공 후 실호출완료. 프론트·8080·계정·키·503·단계1/2분리 유지. 운영기본미연결,목표미완료. 다음은 이 대상 배정을 고정하고 대상 안에서만 관점 그룹을 만들도록 서버 검증을 연결하여, 다시 대상이 갈라지거나 다른 대상이 섞이지 않게 할 것.

[검토](../research/original-content-target-alignment-review-2026-12-03.json),[집계](../research/original-content-usage-through-b115.json).


### 추가 R2-B116: 고정된 대상 안의 관점 그룹 계약

FixedTargetGroupsResearch와 runner fixed-target-groups 경로를 연구용으로 추가했다. targetPlan의 입장 필드가 원본 positions와 같은지, 모든 대상이 정확히 한 번 반환되는지, 각 입장이 원래 대상 안에만 배정되는지 검사한다. 대상 이름/순서는 서버가 복원하고 모델은 그룹 제목과 소속만 정한다.3회귀로 내용·순서·이름 보존, 대상 이동/누락/중복/미등록 ID 거절과 입력 계획의 해석 변경 거절을 확인했다.

실호출 두 사례에서 대상 배정은 유지됐다. 회의 사례는 기록 찬성·미정·익명 조건부·동의절차 전 보류를 구분하고, 실명 공개 찬반·질문·기록 방식·공유 동의 조건을 보존했다. 같은 작성자의 과거/현재 댓글은 댓글2개이며 사람2명이라는 뜻이 아니다. 실제 정책은7대상을 유지하고 공개/PyPI를 구별했지만 c22p1/c25p1을 합쳐 best effort와 즉시제거/1회릴리스 제안을 공통 제목으로 만들었다. 양쪽 모두 밝힌 조건이 아니므로 의미 오류다. 긴 문장형 제목도 남는다.

이번2작업/2HTTP 구조통과. 누적361작업/390HTTP,무료두프로젝트만/research-3미사용. 전체262개/254통과/8생략/실패0/오류0,bootJar성공 후 실호출완료. 프론트·8080·계정·키·503·단계1/2분리 유지. 운영기본미연결,목표미완료. 다음은 이미 구현한 충돌 진단·수정 과정을 이 고정 대상 경로와 함께 검증하여 대상 유지와 의미상 분리를 동시에 충족해야 한다. 구조 통과를 의미 완성으로 세지 않는다.

[검토](../research/original-content-fixed-target-groups-review-2026-12-03.json),[집계](../research/original-content-usage-through-b116.json).


### 추가 R2-B117~B118: 고정 대상 경로의 검토·수정 연결

B116 각 그룹 안의 모든 입장 쌍을 현재 해석·원문·인용·작성자 메타데이터로 구성했다. 사례별1쌍이며 B117은 둘 다 merge했다. 정책의 commonPosition에는 뒤 댓글에만 명시된 위험 시 문서/주석 허용을 넣었다. 같은 작성자이고 큰 입장이 유사한지와 세부 조건이 양쪽 발언에 공통인지 구별해야 한다. 합치기 결정 하나만으로 제목의 모든 조건을 인증하지 않는다. 회의의 실명 반대 유지 제목은 두 발언에 맞았다.

FixedTargetGroupsResearch.revision을 추가하여 수정 전후 모두 같은 targetPlan으로 검증한 뒤 기존 수정 이력 형식에 연결했다. 대상 ID를 유지하며 runner는 fixed-revision.json을 기록한다. 원래 배정이 잘못된 경우도 거절하는 회귀를 추가했다. B118은 새 B117 검토를 선별 없이 전달해 실행했다. 두 사례 모두 배정/제목 변경0개였으며 정책의 과도한 공통 제목은 그대로 남았다. 구조가 실행된 것과 의미 개선을 구분한다. 자기 검토 동의만으로는 이 오류를 고치지 못했다.

이번4작업/4HTTP 구조통과. 누적365작업/394HTTP,무료두프로젝트만/research-3미사용. 전체263개/255통과/8생략/실패0/오류0,bootJar성공 후 실호출완료. 프론트·8080·계정·키·503·단계1/2분리 유지. 운영기본미연결,목표미완료. 다음은 기존 그룹 제목에 끌려 재승인하는 경로 대신, 구성원 원문만을 바탕으로 제목을 새로 만드는 방식을 비교할 것. 공통 핵심과 원문별 세부 조건을 혼동하지 않도록 평가해야 한다.

[검토](../research/original-content-fixed-review-repair-review-2026-12-03.json),[집계](../research/original-content-usage-through-b118.json).


### 추가 R2-B119: 기존 해석을 제외한 원문 기반 그룹 생성

연구용 SourceOnlyGroupInput과 runner 옵션을 추가했다. 생성 요청에서 기존 position/이유/조건 해석·그룹 제목·검토 의견을 제외하고 원문 전체·인용·작성자·고정 대상과 각 입장의 실제 선택 구절만 전달한다. 원래 해석은 저장 시 기존 고정 대상 검증기가 복원한다. 기존 해석 유출 방지, 원문 정확한 보존, 잘못된 구절 ID 거절을 회귀로 검사했다. 실제 정책 요청의34개 원문과 최소 필드를 확인했다.

정책 결과는 질문 c22p2를 c22p1/c25p1 주장과 합치고 다른 발언의 안전 이유/예외를 공통 제목에 넣었다. c6 제목도 MAY 경우 누락/SHOULD 강화가 생겼다. 회의는 주요 찬성/미정/조건/보류와 실명 찬반 구분 및 일부 이유·비의무 설명을 유지했다. 기존 해석을 없애는 것만으로 의미 품질이 좋아지지 않았다. 이번 투영은 입장 참조와 이유 참조를 한 sourceQuotes에 합쳤으므로 다음은 이 역할·입장 범위 구분을 유지하는지 검토하되 실패의 원인이라고 확정하지 않는다.

이번2작업/2HTTP 구조통과. 누적367작업/396HTTP,무료두프로젝트만/research-3미사용. 전체264개/256통과/8생략/실패0/오류0,bootJar성공 후 실호출완료. 프론트·8080·계정·키·503·단계1/2분리 유지. 운영기본미적용,목표미완료.

[검토](../research/original-content-source-only-group-review-2026-12-03.json),[집계](../research/original-content-usage-through-b119.json).


### 추가 R2-B120: 입장·이유 구절 역할과 빈 관점 거절

SourceOnlyGroupInput에 선택적 sourceQuoteRoles를 추가했다. positionQuotes/reasonQuotes를 분리하고 동일 구절의 양쪽 역할과 이유 없음은 보존한다. 기존 B119 투영은 비교용으로 유지했다. 실제 요청에서 c22p2의 s4 질문과 s2 이유가 별도로 전달됨을 확인했다.

정책 응답은7대상 모두 대상명을 그룹 제목으로 그대로 복사하고 안의 모든 입장을 합쳤다. 회의는 기존 주요 구분을 유지했다. 원문 역할 분리만으로 품질이 좋아졌다고 볼 수 없다. 정책 응답이 기존 구조 검증을 통과한 것을 확인한 뒤 연구용 고정 대상 검증기에 NON_INFORMATIVE_GROUP을 추가했다. 앞뒤 공백을 제외한 그룹 제목이 고정 대상명과 같으면 실제 관점이 없는 것으로 거절한다. 정확한 반복만 검사하며 모든 모호한 제목이나 의미 오류를 잡는 것은 아니다. 기존 실호출 ledger는 당시 구조통과 기록을 유지하고 새 규칙 위반은 별도로 기록했다.

이번2작업/2HTTP,당시 구조통과2개지만 정책은 새 빈 관점 규칙 위반. 누적369작업/398HTTP,무료두프로젝트만/research-3미사용. 전체266개/258통과/8생략/실패0/오류0,bootJar성공. 프론트·8080·계정·키·503·단계1/2분리 유지. 운영기본미적용,목표미완료. 다음은 이 명확한 실패를 제한된 재생성으로 복구할 수 있는지와 복구 후 의미 오류를 별도로 검증할 것.

[검토](../research/original-content-source-role-group-review-2026-12-03.json),[집계](../research/original-content-usage-through-b120.json).


### 추가 R2-B121~B122: 빈 관점 재생성과 temperature 대조

B121은 같은 정책 입력에 기존 지침 재시도와 B120의 실제 NON_INFORMATIVE_GROUP 오류 목록을 추가한 재생성을 비교했다. 대조는 다시 대상명 반복으로 /targets/target-1/groups에서 거절됐다. 오류 안내는 빈 제목을 피했지만 c22p1/c23p1을 런타임 선택+컴파일러 충분의 공통 제목으로 합쳤다. 이번은 저장된 오류로 구성한 연구 호출이며 자동 수선 루프를 구현한 것은 아니다.

B122는 두 조건에 temperature=0을 명시했다. 대조는 질문을 별도로 보존했으나 c22p1/c25p1의 안전 이유·문서 예외를 공통 제목에 넣었다. 오류 안내 쪽은 질문 c22p2도 주장에 합쳤다. 낮은 temperature가 결정성이나 의미 정확성을 보장한다고 하지 않으며 각 조건1회 결과다. 설정 기본값 변경 근거가 없다.

이번4작업/4HTTP,로컬 빈 관점 거절1개/구조통과3개이며 후자의 의미 오류도 남았다. 누적373작업/402HTTP,무료두프로젝트만/research-3미사용. Java변경없음,연구runner완료. 최근전체회귀B120 266개/258통과/8생략/실패0/bootJar성공. 프론트·8080·계정·키·503·단계1/2분리 유지. 운영기본미적용,목표미완료. 다음은 원문 재분류 시 앞 단계의 질문/입장 kind까지 버린 영향을 살펴보고, 그 역할을 보존하되 초기 분류의 정확성을 무조건 인증하지 않는 계약을 검토할 것.

[검토](../research/original-content-empty-group-retry-review-2026-12-03.json),[집계](../research/original-content-usage-through-b122.json).


### 추가 R2-B123: 질문 역할 보존과 제품 방향 검토

연구용 원문 투영에 preserveQuestionRole을 추가해 기존 kind를 보존하고, 고정 대상 그룹에서 질문과 비질문을 혼합하면 MIXED_QUESTION_GROUP으로 거절한다. 실제 정책·회의 각1회 모두 질문은 분리했지만 정책의 런타임/컴파일러 조건이 다른4입장을 하나의 제목으로 합친 오류는 남았다. 초기 kind 자체의 정확성은 인증하지 않는다. 운영 적용하지 않았다. 2작업/2HTTP,누적375작업/404HTTP.

사용자가 새 개선안의 Context Guard와 현재 구현의 타당성을 비교해 달라고 요청했다. 현재 해설은 연속 원문을 빠짐없이 재구성하고 단위 밖 인용을 금지하지만, Context Guard는 떨어진 원문의 조건·예외·발언자·수치 기준을 연결하는 별도 관계가 필요하다. 기존 해설·의견 분석 연구를 버리지 않고 이 관계 후보를 연구하기로 했다. 제품 효과·갈등 감소는 미검증이며 운영 기능을 변경하거나 전체 개선안을 구현하도록 확정한 것은 아니다.

[질문 역할 검토](../research/original-content-question-role-review-2026-12-03.json), [연구 계약](../development/context-guard-research.md).


### 추가 R2-B124~B126: Context Guard 원문 관계 후보와 인용 계약

B124는 기존 reading-relations 연구 계약으로 범위/예외·인용 주체·설문 분모 합성3건과 무관/불명확 음성2건, 실제 PEP1건을 호출했다. 합성 양성은 의도한 연결을 찾고 음성은 빈 목록을 반환했다. 각1회·단순 제작 사례이므로 범용성 증거로 보지 않는다. PEP는 줄바꿈을 지운 인용으로 REPAIR_CONTRACT 거절됐고 예외 인용도 극단적 상황이라는 제한을 잘랐다.

B125는 ReadingRelationReferences와 relationReferences 옵션을 추가했다. 줄 구간 ID로 서버가 정확한 원문을 복원하고, 없는/다른 문단/역순 참조·중복 원문 ID·추가 필드를 거절한다. 평가 정답은 전송하지 않는다. 범위 양성/무관 음성은 유지했지만 PEP는 없는 section-4/2 끝 ID로 CONTEXT_REFERENCE 거절됐다. 인용 검증을 느슨하게 하지 않았다.

B126은 선택적 relationWholePassages로 sourceId만 반환하게 하고 서버가 문단 전체를 복원한다.3건 모두 구조통과했으나 PEP2회 중1회는 빈 결과,1회는21→29/23→31/35→31/28→25 관계만 찾았다. provisional 제외19/SC의 제한적 예외24/최소와 선호 기간32 연결이 빠져 의미 품질은 여전히 미달이다. 설문 사례는 분모와 미응답자 미조사 설명까지 보존했다. 원문 연결 무결성과 필요한 관계 탐색 품질을 분리해야 한다.

이번12작업/12HTTP,인용 계약 거절2개/구조통과10개. 누적387작업/416HTTP,무료두프로젝트만/research-3미사용. 전체271개/263통과/8생략/실패0/오류0,bootJar성공. 운영/프론트/8080/키/계정/503 변경없음. 외부 사실검증 없음. 후보 연구만 추가했으며 안내 문장·사용자 효과 검증·운영 통합은 미구현,목표미완료. 다음은 문서 전체 자유 추출의 누락을 줄이기 위해 원문별 후보 검토를 비교하되 불필요한 연결을 늘리지 않는지 음성자료도 함께 평가할 것.

[검토](../research/original-content-context-links-review-2026-12-03.json),[집계](../research/original-content-usage-through-b126.json),[연구 계약](../development/context-guard-research.md).


### 추가 R2-B127~B129: 문단별 검토와 관계 후보 수집 대조

ReadingAnchorRelationsResearch와 context-anchors 연구 계약을 추가했다. 모든 입력 문단별로 빈 목록 포함 판단을1회씩 반환하게 하고 누락/중복/없는ID/자기연결/같은대상중복을 거절한다. 원문은 서버가 정확히 복원한다. 전 문단 판단 형식이 의미 검토의 완전성을 보장하지 않는다. 요청에서 실제 PEP42개/Firefox26개 원문만 전달되고 평가 기준은 제외된 것을 확인했다.

B127 PEP 자유 추출은3연결(21→29,32→24,4→19), 문단별 검토2회는각1연결/0연결이었다. 별도 기관의 규정 음성은0, 새 합성 강좌 사례는 현재 겨울 강좌의 입원 예외만 연결(p1↔p4)하고 다른 강좌·미응답 질문·전년도 정책을 제외했다. 문단별 형식만으로 실제 문서 누락이 개선되지 않았다.

B128은 사용자 안내 선별 대신 관계 후보 수집만 하도록 분리했다. PEP33연결로 최소/선호 기간·soft/hard 구분 등이 나타났으나 목록 확장·반복 설명도 많고 attribution 분류 오류가 있었다. 제외/예외 관계가19→4/24→21 역방향으로만 발견돼 일반규칙을 읽을 때 올바르게 안내할 수 있다는 증거도 아니다. 음성0/강좌 예외 연결은 유지했다.

B129는 같은 Firefox 원문에서 기존 자유추출3연결과 후보수집0연결이었다. 기존도 모델 다운로드 후 오프라인 사용 조건(section10)을 놓쳤다. PEP 후보 증가가 다른 문서에 재현되지 않아 운영에 적용하지 않는다. 다음은 전체 원문 맥락을 유지하면서 검토 anchor ID만 소수씩 나눈 호출을 비교하고 누락/과잉연결을 함께 평가한다. 안내 선별 단계는 아직 미구현이다.

이번10작업/10HTTP 모두 인용·구조 검증 통과지만 의미 품질 미달. 누적397작업/426HTTP,무료두프로젝트만/research-3미사용. 전체274개/266통과/8생략/실패0/오류0,bootJar성공. 프론트·운영서버·계정·키·503·단계분리 유지,목표미완료.

[검토](../research/original-content-anchor-context-review-2026-12-03.json),[집계](../research/original-content-usage-through-b129.json).


### 추가 R2-B130~B131: 전체 문맥 유지 분할과 직접 질문 진단

context-anchors에 선택적 anchorSourceIds를 추가했다. 검토할 anchor만 제한하고 related는 전체 원문에서 선택할 수 있다. 누락/중복/없는/빈 선택을 거절하며 요청은 원문과 선택ID만 전달한다. 테스트는 묶음 밖 대상 연결과 전체 원문 보존을 확인한다.

B130 Firefox26개를6/6/6/6/2로 나눠5회 호출했다. 각 실제 요청의 원문이 원본26개와 정확히 같고 선택집합이 전체26개를 중복없이 덮는 것을 검증했다.5회 모두 연결0,별도 무관 규칙 음성도0이었다. 호출만 늘었고 누락은 개선되지 않아 운영 후보로 채택하지 않는다.

B131은 같은 전체원문에 알려진 누락을 직접 묻는3개 질문을2회 호출했다. 두 호출 모두 다운로드 후 오프라인(section10),필요한부분만 번역(section11),번역의 로컬처리를 Perplexity로 확장할 수 없음(section6+22 또는6+20)을 보존했다. 사람이 표적을 지정한 진단이므로 자동탐색 성공률로 보지 않는다. 이 사례는 조건 자체를 읽지 못하기보다 질문/관계 선별 단계가 약하다는 근거다. 다음은 정답을 암시하지 않은 원문 기반 질문 생성→독립 답변→원문 관계 재구성 후보를 비교하며,FAQ를 그대로 사용자 안내로 노출하지 않는다.

이번8작업/9HTTP 구조통과. B130 세 번째 묶음은503 한 번 후 기존 재시도로200을 받았다. 누적405작업/435HTTP,무료두프로젝트만/research-3미사용. 전체275개/267통과/8생략/실패0/오류0,bootJar성공. 프론트·운영서버·계정·키·503·외부검증 분리 유지. 운영미적용,목표미완료.

[검토](../research/original-content-batched-context-review-2026-12-03.json),[집계](../research/original-content-usage-through-b131.json).


### 추가 R2-B132~B134: 질문 자동 생성과 독립 답변·조건 보존

기존 qa-plan/qa-probe 연구 계약을 재사용했다. B132 Firefox는4질문 중 오프라인 모델 다운로드 조건을 스스로 찾았지만 부분처리/Perplexity와 로컬처리 구분은 질문하지 않았다. 강좌3질문 중 명시적 예외 답은 맞고 연도별 비교 답은 예외를 누락했다. B133은 이전 답/인용/평가기준을 제외하고 원문+질문ID/문장만 전달한 실제요청을 확인했다. Firefox 조건은 유지했고 강좌 비교에서는 예외 누락이 반복됐다. 같은 모델 계열의 별도호출이며 독립모델검증은 아니다.

B134는 답변마다 적용되는 예외를 보존하라는 일반 지침을 추가했다. 강좌 비교에 예외가 들어왔으나 원문의 '개강 전 취소'를 '개강 전 입원 확인서를 제출한 경우에만'으로 써 시간 조건이 붙는 행동을 바꿨다. 예외 회복을 완전한 개선으로 평가하지 않는다. 새 회의실 예약 비교 사례는 기본/개선 지침 모두2025 전부45분과2026 기본30분/사전승인 접근성회의60분을 보존하고 별도교육실90분을 제외했다. 개선안 우위의 증거는 없다.

질문 자동 생성은 누락 탐색 후보이나 완전한 의미 검증/사용자 안내가 아니다. 다음은 조건이 포함됐는지만이 아니라 누구의 어떤 행동·기간·대상에 붙는지 원문과 대조하는 연구가 필요하다. 조건·발언자 보존과 원문 해설/의견분석 목표 유지.

이번7작업/7HTTP 구조통과. 누적412작업/442HTTP,무료두프로젝트만/research-3미사용. Java변경없음,최근전체회귀275개/267통과/8생략/실패0/오류0,bootJar성공. 운영·프론트·키·계정·503·단계분리 유지,운영미적용,목표미완료.

[검토](../research/original-content-generated-question-review-2026-12-03.json),[집계](../research/original-content-usage-through-b134.json).


### 추가 R2-B135~B136: 조건이 붙는 행동 대조와 생성 후보

B135는 접수/증빙 기한,필요/충분조건,권고/금지,계획/완료,발언자,분모의 올바른/잘못된 바꿔쓰기6쌍과 직전 실제오류/수정문1쌍을 구성했다. 중립ID로 섞고 정답표·차원 주석을 요청에서 제외했다. 기존 의미검토는13/14로 실제 '개강 전 취소→서류제출' 변경을 통과시켰고, 조건이 붙는 행동을 따로 비교하는 지침은2회14/14로 잡았다. 올바른7문장도 거절하지 않았다. 대부분 명확한 통제 사례이므로 범용 정확도 수치로 주장하지 않는다.

B136은 행동·주체·기한 보존 원칙을 생성 지침에도 추가했다. 기존 강좌 비교2회 모두 입원 확인서 요건과 개강 전 취소를 보존했다. 새 시연 일정 비교는 기존/개선 모두2026 신청서4/3·검토팀 승인여부통보4/7·승인받은팀자료4/10과2025두서류4/3·별도승인없음을 보존했다. 새 사례에서 개선안 우위는 없다.

연구 후보로 유지하며 전체 원문 해설/의견 조건 보존으로 옮겨 검증해야 한다. 질의응답 일부 개선을 원문 전체 품질 개선으로 대체하지 않는다. 다음은 긴 해설의 누락·강화·문장 연결·읽기 쉬움을 함께 비교할 것.

이번7작업/7HTTP 구조통과. 누적419작업/449HTTP,무료두프로젝트만/research-3미사용. Java변경없음,최근전체회귀275개/267통과/8생략/실패0/오류0,bootJar성공. 프론트·운영·키·계정·503·단계분리 유지. 운영미적용,목표미완료.

[검토](../research/original-content-condition-binding-review-2026-12-03.json),[집계](../research/original-content-usage-through-b136.json).


### 추가 R2-B137~B138: 조건 보존 지침의 긴 해설 전이

현재 main reading-narrative 지침을 복사한 대조와 일반적인 행동/조건 보존 문단만 추가한 후보를 서울시/PEP 실제원문에 적용했다. main파일은 변경하지 않았다. 서울시 대조는 B137/B138 모두503 두번으로 실패해 품질 비교가 불완전하다. 후보는한달서비스/인증일2주,노쇼잔여좌석,일정·자치구·키트수·발언자의희망을 보존했지만 매주 책멍과 공연을 한 표현에 묶어 적용범위가 모호하며 일부 행사공간 확장과명시URL이 해설에서 빠졌다. 미래형 생략만으로 완료날조라 평가하지 않는다.

PEP 대조는 미문서화≠자동비공개를 누락하고 일부may/when-feasible을 강화했다. 후보첫회는 이를 일부회복하나 새함수MAY를추가한다로,대체재ifpossible누락,공존경고조건생략,일반적제거규칙을only로강화했으며 버전예시도누락했다. 후보반복은 이조건과버전예시를대부분회복했지만 합의후PEP작성may를필수처럼쓰고피드백재고를명확히보존하지않았다. 여러절차를아주긴한문단에넣어읽기흐름도미흡하다. 가장좋은출력만보고운영에승격하지않는다.

다음은 실제긴해설의 원문연결문단을 조건·가능성·범위·주체 기준으로 검토하고,정상문장통제도두어 문제문단만제한수정하는방식을검증한다. 전체출력을무조건폐기하는정책이나외부진위판정과혼합하지않는다.

이번6작업/9HTTP,해설구조통과4개/provider실패2개. 누적425작업/458HTTP,무료두프로젝트만/research-3미사용. Java변경없음,최근전체회귀275개/267통과/8생략/실패0/오류0,bootJar성공. 운영·프론트·계정·키·503·단계분리 유지,운영미적용,목표미완료.

[검토](../research/original-content-binding-narrative-review-2026-12-03.json),[집계](../research/original-content-usage-through-b138.json).


### 추가 R2-B139~B141: 긴 해설 검토 판정의 불안정성과 완전성 구분

B139는 B137 PEP 후보의18문단 전체를 원래sourceIds에 묶어2회검토했다. 두번모두전부consistent로 판정해 may→절차적추가/대체재가능조건/일반적규칙→only 우려를놓쳤다. B140은 같은u6p2만단독및기존손실없는문장분할로검토했으나전체및5문장모두consistent였다.

B141은같은실제문장·가능성을명시한올바른문장·반드시추가한다는명백한오류를대조했다. 같은검토지침이이번에는actual=meaning_changed/faithful=consistent/mandatory=meaning_changed를반환했다. 입력구성과확률변동을독립적으로통제한실험이아니므로원인단정은금지한다. sourceRelations/candidateRelations를추가하는비교는503두번으로실패했다. 실제절차서술의강화는독자해석여지가있어명백한반드시변경과같은수준의확정오류로모두취급하지않는다. needs_review를유지한다.

중요한계약구분: SourceFidelityResearch지침은원문의일부만다룬것자체는오류로보지않는다. consistent는완전성·외부검증·서비스품질통과가아니다. 앞선commentary의'정상'이라는표현을전체내용완전성인증으로쓰지않는다. 의미변경과중요조건누락은별도축으로평가해야한다. 검토판정이불안정하여이번에는자동수정을적용하지않았다. 다음은별도누락검토와판정안정성을검증하고,수정시에는원문대조및비대상문단불변을확인할것.

이번6작업/8HTTP,의미검토구조통과5개/provider실패1개. 누적431작업/466HTTP,무료두프로젝트만/research-3미사용. Java변경없음,최근전체회귀275개/267통과/8생략/실패0/오류0,bootJar성공. 운영·프론트·키·계정·503·단계분리 유지,목표미완료.

[검토](../research/original-content-long-review-calibration-2026-12-03.json),[집계](../research/original-content-usage-through-b141.json).


### 추가 R2-B142~B145: 독립 누락 검토 계약과 실제 해설 실패

SourceCoverageResearch는 의미 일치 검토와 별도로 원문 정보의 represented/missing/unclear 상태 및 원문·해설의 정확한 연속 인용을 검사하는 연구 전용 계약이다. 지정 sourceId별 최소 항목과 candidate 완전 배정을 검사하지만, 모든 명제 검토 또는 의미 정확성을 보장하지 않는다. SourceFidelity의 consistent는 완전성 인증으로 사용하지 않는다.

B142/B143 및 B144 짧은 통제 입력의 3.5 Flash Lite 5작업은 각각503 두번으로 실패했다. B144의3.1 Flash Lite는 응답했으나 section-13 검토를 누락해 계약 실패했다. 원시 응답은 짧은 환불 조건 누락을 찾았지만 실제 PEP 해설의 if-possible와 여러 릴리스 공존 조건 누락은 represented로 통과시켰고 일부 인용도 생략 기호로 변경했다. 실패 응답을 사용자 결과로 표시하지 않는다.

B145는 같은 선택 원문·해설과 정상/누락 통제에 기존 지침과 독립 조건별 항목 지침을 각각3.1로 비교했다. 두 응답 모두 줄바꿈을 바꾼 인용으로 계약 실패했다. 의미적으로도 대체재 제안의 if-possible 조건 누락을 놓쳤다. 세분화 지침은 항목 일부를 늘렸지만 공존 조건을 인용에서 빼고 일반적 특수 상황 표현을 충분하다고 판정했다. 짧은 통제 성공을 긴 원문 품질로 일반화하지 않는다. 검증을 완화하거나 운영에 승격하지 않았다.

다음은 해설의 표현에 끌려 검토 항목이 선택되는 문제를 줄이기 위해 원문만 보고 확인 질문을 먼저 구성한 후 해설의 답변 가능성과 대조하는 후보를 검증한다. 이전 질문 생성에서도 누락과 조건 연결 오류가 있었으므로 개선을 전제하지 않는다. Context Guard에서도 정확한 인용·관계 개수만으로 조건 발견을 인증하지 않는 원칙을 유지한다.

이번8작업/13HTTP, 누적439작업/479HTTP. 무료두프로젝트만 사용, research-3 미사용. 전체 회귀41:278개/270통과/8선택생략/실패0/오류0 및 bootJar 성공. 운영 서버·프론트·키·계정·503정책 변경과 커밋 없음. 1단계 외부검증 없음/not_requested 및 별도2단계 유지. 연구 목표 미완료.

[누락 검토](../research/original-content-coverage-review-2026-12-03.json), [누적 집계](../research/original-content-usage-through-b145.json).


### 추가 R2-B146~B149: 독립 질문·답변 대조와 원문 ID 복원

해설을 보지 않은 B146 질문 계획의 PEP 원시 응답은 공존 조건과 문서 요건을 질문했으나 인용 줄바꿈 변경으로 실패했다. 다음 진단에는 질문 ID/문장만 사용하고 생성 정답/인용은 전달하지 않았다. 일정 사례의3질문은 구조통과했지만2026 신청기한/승인통보기한을 명시적으로 묻지 않아 전체내용검사로 보지 않는다.

B147 원문 답변은 인용 불일치로 실패했지만 원시 답변에 공존 조건/가능하면 대체재가 남았다. 해설 답변은 구조통과했으나 모든 질문을 answered로 표시하면서 특수한 경우/무조건 대체재라는 불완전한 내용을 반환했다. answered는 원문과 동등한 정보량이 아니다. 정상 일정 해설은3질문에 답했으나 질문되지 않은 내용을 인증하지 않는다. 실제 요청에서 해설본문과 질문id/text만 전달됐음을 확인했다.

ReadingQuestionReferences 연구 계약을 추가했다. 선택 원문 ID로 서버가 원문 전체 인용을 복원하며 알 수 없는/중복 ID·추가 인용 필드·답변의 근거없음을 거절한다. 문구를 느슨하게 맞추거나 AI가 바꾼 인용을 승인하지 않는다. B148 원문답변과 새 질문계획 모두 구조통과했다. 그러나 새5질문에서 대체재의 가능조건 질문이 빠져 질문발견의 불안정성은 남았다. 원문ID연결은 관련성/답변의미 인증이 아니다.

B149는 같은 질문의 독립 원문답변과 해설답변을 대조해 공존 조건과 if-possible 누락을 찾아냈고 정상 신규/기존사용 지침은 represented로 유지했다. 다만 원문답변도 AI가 생성한 중간결과여서 원문을 대체할 수 없고, 일반적 하드경고 조건은 별도로 지적하지 않았다. 최초 결과는 missing에 부분적으로 남은 해설 인용을 포함해 기존 계약에 거절됐다. 의미상 누락을 설명하는 정확한 부분인용이 유용하므로 missing도 관련 실제문구를 허용하도록 변경했다. 없는 문구는 여전히 거절하며 저장된 실제 응답을 재호출/판정변경 없이 재검증하는 테스트를 추가했다. 기존 ledger 실패기록은 고치지 않는다.

이번8작업/8HTTP, 누적447작업/487HTTP. 모두3.1 Flash Lite 연구 호출이며 운영모델 변경 없음. 무료두프로젝트만, research-3 미사용. 전체 회귀44:283개/275통과/8선택생략/실패0/오류0 및 bootJar 성공. 운영서버·프론트·계정·키·503정책·단계1 not_requested 유지, 커밋 없음. 알려진 사례의 진단 개선일 뿐 운영승격/자동수정은 보류한다. 다음은 전체원문 질문누락과 중간답변의 조건변경을 새사례에서 함께 검증한다. 목표 미완료.

[독립 질문 대조](../research/original-content-independent-qa-review-2026-12-03.json),[누적 집계](../research/original-content-usage-through-b149.json).


### 추가 R2-B150~B153: 새 공식 문서와 미검토 질문 보완

새 실제 자료 Python copy 공식 문서(https://docs.python.org/3/library/copy.html)를 웹 확인 후 HTML로 보존하고 본문32개 단위(서명/목록 포함)를 추출했다. 메타 Source code 및 See also 탐색은 제외했다. B150 전체해설은6단위로 구조통과했고 주요 기능/조건은 대체로 보존했으나 스택프레임 및 일부 예시 항목이 빠졌다. 다른 단위에서 동일타입replace를 설명하므로 앞쪽 요약만 보고 전체 누락이라 판단하지 않는다. 초기6질문은 타입보존차이·memo세부·copyreg·버전시점을 명시적으로 묻지 않았다.

B151 원문/해설 독립답변은 모두 구조통과하고6질문에 answered였으나 스택프레임 누락이 해설답변에도 남았다. B152는 이전 질문에서 참조하지 않은 ID 목록을 자동 산출해 전체원문과 이전질문id/text만 함께 보냈다. 실제요청에서32원문과 정답없는 이전질문을 확인했다. 추가4질문은 타입차이와memo인자순서 등을 회복했지만 같은 원문문단의 memo opaque 규칙과 버전·copyreg는 여전히 명시적으로 묻지 않았다. ID 전체검토와 명제 전체검토는 다르다.

B152 답변대조는 빠진 스택프레임을 찾았지만 원문의 유사유형 표현을 해설의 '등의 타입'이 보존함에도 누락이라 판정했다. 구체 항목 누락과 일반 범위의 바꿔쓰기를 구분해야 한다. B153 일반적 바꿔쓰기 허용 지침을 추가했으나 같은 오탐을 반복했다. 기존PEP에서는 공존/가능하면대체재 누락을 유지하며 정상사용지침을 인정했다. 실제 오류 탐지 가능성과 불필요한 경고가 공존하므로 운영승격/자동수정은 보류한다.

다음은 검토결과의 차이를 원래 원문 구절로 재확인한 뒤 제한수정하며, 정상 바꿔쓰기와 조건누락을 동시에 평가한다. 질문 누락과 중간답변 왜곡도 계속 분리 평가한다. Context Guard 원문 내부 연결 역시 정확한참조만으로 의미를 인증하지 않는다.

이번8작업/8HTTP 모두구조통과,누적455작업/495HTTP. 구조성공률은 의미정확도가 아니다. 무료두프로젝트의3.1만/research-3미사용. Java변경없음,최근전체회귀44:283개/275통과/8생략/실패0/오류0,bootJar성공. 운영모델·서버·프론트·계정·키·503정책 및 단계1 not_requested 유지. 목표미완료.

[새 문서 검토](../research/original-content-new-document-qa-review-2026-12-03.json),[누적 집계](../research/original-content-usage-through-b153.json).


### 추가 R2-B154~B157: 제한 수정 실호출과 재수정 실패

B154 copy 해설은 스택프레임을 복원했고 다른9문단은 그대로였으나 등의 포괄표현도 불필요하게 풀어썼다. PEP는 두조건을 올바르게 복원하려 했지만 두번째 원문인용 줄바꿈 변경으로 계약실패, 적용하지 않았다. NarrativeEditReferences 연구 전송을 추가해 sourceId로 서버가 전체원문을 복원하고 기존 허용문단/출처쌍·정확하고유일한oldText·겹침 검증을 유지한다. 없는ID/추가임의인용/알수없는문단은 거절한다.

B155 정상copy통제(스택프레임만미리복원,등유지)는 예전지적이있어도0수정이었다. PEP는 공존조건과가능하다면대체재 두조건을 복원하며 다른16문단·제목·sourceIds를보존했다. B156 같은PEP에서2조건복원이재현됐다. 하지만 이미수정된PEP에예전지적을다시주자범위밖메주→메이저오타수정을시도해서버가거절했다. 이오타판단자체가틀린것은아니며요청범위를벗어난실패다.

질문진단이있는연구수정스키마의문단/출처enum을진단ID로제한하고빈진단은maxItems=0으로했다. 출처union만으로모든허용쌍을보장하지않아실행검증은유지한다. B157재호출은범위안의이미고친문장을다시나누고문서의무표현을명시하는1수정을했다. if-possible은유지했으나무수정기준실패. 운영승격/자동수정도입없음. 알려진2조건복원과전체해설완성도를구분하며may새함수등미해결내용이남아있다.

다음은진단과해설버전을연결해수정후과거지적이재사용되지않도록한다. 이것이새진단의오탐을숨기거나의미검토를대체해서는안된다. 기존정상대조와실제누락대조모두유지한다.

이번7작업/7HTTP,누적462작업/502HTTP. 무료두프로젝트3.1만,research-3미사용. 전체회귀46:285개/277통과/8선택생략/실패0/오류0,bootJar성공. 운영서버·프론트·모델·키·계정·503정책및단계1 not_requested유지,커밋없음. 목표미완료.

[제한수정검토](../research/original-content-selective-repair-review-2026-12-03.json),[집계](../research/original-content-usage-through-b157.json).


### 추가 R2 로컬 검증: 검토 버전 연결과 과거 지적 재사용 차단

NarrativeReviewSnapshot 연구 계약을 추가했다. 진단 생성 시 bind를 명시적으로 호출해 원문 passages와 document/sources/context/preparedUnits/draft/reviewUnitIds/questionGaps를 정규화한 SHA-256 및버전1을보존한다. 객체필드순서는무관하지만본문·배열순서는보존한다. 이는인증이나의미정확성인증이아니다. 수정schema/input생성전과결과apply전에verify한다. opted-in reviewSnapshotRequired가있으면메타데이터누락도거절한다. 기존미바인딩역사실험은비교가능하게보존한다.

5개회귀검사로원문/해설/진단/문맥변경,누락stamp,알수없는버전,객체순서변경,입력불변을확인했다. 저장된실제B155수정응답은진단당시해설에적용되고,수정된해설에예전stamp를유지하면요청생성과재적용이모두REVIEW_SNAPSHOT_STALE로거절된다. 모델에stamp를보내지않으며적용후자동재바인딩하지않는다. 호출자가새진단을실제로수행했는지는digest자체가증명할수없으므로새검토없이stamp만갈아끼우면안된다.

이번추가API호출0. 누적462작업/502HTTP유지. 전체회귀48:290개/282통과/8선택생략/실패0/오류0,bootJar성공. 이는과거지적의재사용문제만다루며현재진단의오탐·누락또는전체품질개선인증이아니다. 운영/프론트미적용,서버재시작·커밋·키·계정·503변경없음. 단계1 외부검증없음/not_requested와별도단계2유지. 다음원문→해설대조에이바인딩을사용하며새로운오탐은별도검증할것. 목표미완료.

[검토버전검증](../research/original-content-review-snapshot-2026-12-03.json).


### 추가 R2-B158~B164: 한국어 안내문에서 질문 대조→버전 연결 수정

기존 서울시 원문 21개 단위와 실제 B137 해설을 새 질문 대조 흐름에 적용했다. 프로젝트 전체에서 미사용한 원문은 아니다. 초기 4질문과 보완 4질문은 이용 기간·노쇼 조건·운영 확대 등을 다뤘으나 문의처 질문이 중복되고 강연별 날짜·주제·URL은 직접 검토하지 않았다.

독립 답변에서 새로운 누락이 발생했다. 해설 본문에는 회원가입 없음/권수 제한 없음이 있지만 해설 답변에는 빠졌고, 원문 답변은 단순 문의 안내를 문의해야 한다로 강화했다. 답변 비교는 이 차이를 해설 결함으로 지적했다. 따라서 중간 답변의 차이를 곧바로 원문 해설 오류로 취급하면 안 된다.

비표현 판정과 원문 답변의 출처 ID·해설 답변의 문단 ID 교집합으로 8개 진단/출처 쌍을 자동 구성했다. 사람이 오탐을 제거하지 않고 실제 원문과 현재 해설을 함께 주었고, 원문·해설·진단 상태를 reviewSnapshot에 연결했다. B162 수정 모델은 오탐을 일부 제외하고 지역 특성·행사 공간 확대·책멍 주기 명확화 3수정을 제안했으나, 첫 oldText에 현재 해설에 없는 접두어를 넣어 전체 적용이 거절됐다. 연구 검증에 EDIT_OLD_TEXT_MISSING/AMBIGUOUS와 /edits/index/oldText 위치를 추가했다. 원문·해설 내용은 오류 메시지에 넣지 않는다.

B163의 일반적 oldText 복사 보완 지침은 503 후 시간 초과로 결과를 받지 못했다. 같은 버전 입력을 두 번째 무료 프로젝트에서 재확인한 B164는 3수정이 통과했다. 지역 특성/도서관 밖 공간 확대를 보완하고, 매주를 책멍에 붙여 공연·영화 주기와 혼동되지 않도록 했다. 기존 표현의 범위가 모호했던 것이므로 명백한 허위 정정으로 주장하지 않는다. 회원가입·권수 제한·문의 표현은 그대로였다. 6문단 중2문단만 바뀌고4문단·모든제목/sourceIds·숫자토큰은 보존됐다. 길고 빽빽한 문단 및 질문하지 않은 내용의 완전성은 여전히 미검증이다.

이번 8작업/9HTTP, 누적470작업/511HTTP. 무료 두 프로젝트의3.1만 사용했고 research-3는 미사용이다. 전체 회귀49:291개/283통과/8선택생략/실패0/오류0 및 bootJar 성공. 운영 서버·프론트·모델·계정·키·503 정책·단계1 not_requested는 유지했고 커밋하지 않았다. 연구 후보만 개선했으며 운영 적용 및 전체 품질 달성은 보류한다. 다음은 중간 답변이 원래 해설의 정보를 잃는 경우를 계속 분리하고, 의견 분석에서도 같은 주체·조건 보존 기준을 검증해야 한다.

[한국어 대조·수정](../research/original-content-korean-qa-repair-2026-12-03.json), [누적 집계](../research/original-content-usage-through-b164.json).


### 추가 R2-B165~B168 및 수정 범위 제한

실제 Python 토론에서 일반적인 조건 비교 지침을 강화해도 선택적 런타임 경고, 컴파일러 경고 불가 시 생략 반대, 안전하지 않으면 문서화 허용을 같은 그룹으로 묶었다. 동등한 익명성 전제를 바꿔 말한 통제 사례는 함께 묶였으므로 무조건 분리하는 방법은 쓰지 않는다. 구성원별 원문과 그룹 제목 대조는 일부 잘못된 예외 귀속을 발견했지만 컴파일러 경고 불가라는 전제 누락을 놓쳤다. B168 전체 재분류는 여전히 예외를 다른 작성자에게 붙였다. 두 번의 릴리스를 2년으로 바꾼 오류는 B165 conditional 이전 그룹부터 존재했고 B168에서 동일하게 유지됐다(후속 직접 대조로 발생 시점 정정). 운영 미채택이다.

연구 FixedTargetGroupsResearch에 reviewTargetIds 선택 계약을 추가했다. 모델은 지정된 쟁점만 반환하고 서버가 나머지 이전 그룹을 그대로 복사한다. 요청 스키마는 대상 ID와 수를 제한하며, 적용 시 검토 범위 밖 대상·누락·중복·다른 대상의 입장 이동을 거절한다. 빈 검토 목록은 변경 없이 복사한다. SourceOnlyGroupInput과 연구 실행기에 연결했고 이전 전체 분류 계약은 보존했다. 이는 검토 대상 안의 의미 오류를 해결하거나 검토 결과의 원문 버전 일치를 인증하지 않는다. 해당 수정 후 새로운 실호출은 아직 하지 않았다.

B168까지 476작업/519HTTP. 이번 로컬 변경 추가 API 호출0. 전체 회귀51:293개/285통과/8선택생략/실패0/오류0 및 bootJar 성공. 운영 서버·프론트·모델·계정·키·503 정책과 단계1 not_requested 유지. 다음 실험은 동일 원문에서 target-7만 재분류하고, 변경된 모든 그룹 제목을 구성원별 원문에 다시 대조한다. Context Guard에도 같은 조건 귀속 문제가 있으므로 원문 연결 성공을 의미 정확성으로 취급하지 않는다. 목표 미완료.

[구성원별 제목 대조](../research/original-content-group-attribution-review-2026-12-03.json), [B168 집계](../research/original-content-usage-through-b168.json).


### 추가 R2-B169~B170: 수정 범위 보존 성공, 조건 귀속은 실패

B169 지정 target-7만 출력하는 후보는 CLIENT_TIMEOUT 후 NETWORK_ERROR로 2HTTP 모두 결과를 받지 못했다. 같은 입력·지침을 두 번째 무료 프로젝트에서 실행한 B170은 1HTTP로 구조통과했다. 서버가 복사한 다른 6개 대상의 제목·입장 소속은 이전 결과와 정확히 같았다. 하지만 target-7은 다시 선택적 경고/컴파일러 불가 시 생략 반대/안전상 문서화 예외를 하나로 합쳐 세 작성자가 예외에 동의하는 것처럼 나타냈다. 원문별 진단과 일반 조건 지침만으로 해결되지 않았으며 운영 미채택이다.

기록 정정: 두 번의 릴리스→2년 오류는 B168 수정이 도입한 것이 아니라 B165 conditional부터 존재했다. 원문과 직전/직후 제목을 직접 대조하여 수정했다. 범위 밖 내용을 보존한다고 기존 오류가 수정되는 것은 아니므로 별도 검토가 필요하다. 다음은 같은 원문 조건에서 각 작성자가 요구·허용하는 행동의 대조를 명시적으로 평가하되, 언급하지 않은 예외를 동의로 처리하지 않고 동등한 바꿔쓰기 통제도 유지한다.

누적478작업/522HTTP. 추가 코드변경 없음; 직전 전체회귀293개/285통과/8생략 및 bootJar 성공을 유지하며 이번 연구실행의 구조통과를 의미 정확성으로 주장하지 않는다. 두 무료 프로젝트만 사용/research-3 미사용. 운영서버·프론트·계정·키·503정책·1단계 not_requested 유지. 목표 미완료.


### 추가 R2-B171~B172: 원문 쌍 비교와 작성자 메타데이터 대조

전체 그룹 제목을 전달하지 않고 실제 정책 발언3쌍과 익명성/비의무 바꿔쓰기1쌍을 비교했다. target/stance/reason/qualification은 모두 빈 문자열로 실제 요청에서 확인했고 원문 spans와 인용 구분만 유지했다. reason에 같은 상황에서 양측이 요구·허용하는 행동을 명시하도록 했다. B171은1HTTP로 구조통과하여 정책1/3은 separate, 정책2와 바꿔쓰기는 merge였으나 정책2의 공통입장이 즉시제거와 안전상 문서화 예외를 합쳤다. 정책1 이유도 안전할 때라는 조건을 누락했다.

B172는 authorId만 제거하고 모델·프로젝트·지침·원문을 유지했다. 원문 인용부의 이름까지 지운 완전한 익명 대조는 아니다. 2HTTP 뒤 구조통과했고 정책3쌍 separate/바꿔쓰기 merge였다. 그러나 정책2 이유가 앞에서는 안전할 때라고 옮기고 뒤에서는 무조건적인 삭제를 허용한다고 모순되게 설명했다. 바꿔쓰기 공통입장도 작성자의 찬성 조건을 일반적인 기록 실행 규칙으로 넓힐 위험이 있다. 분리/통합 라벨이 기대와 맞아도 해설 충실도가 확보된 것은 아니다. 단회 차이를 작성자 효과의 증거로 보지 않으며 자동그룹검증기로 채택하지 않는다.

다음은 조건부 허용과 무조건 허용, 찬성 전제와 실행 의무를 최소차이 사례에서 분리 평가하고 기존 실제 원문과 함께 검증한다. 누적480작업/525HTTP, 무료existing만 이번 사용/research-3미사용. 이번 코드는 변경하지 않았고 새 실호출만 수행했다. 운영/프론트/503/계정/키와1단계 not_requested 보존. 목표 미완료.

[조건별 쌍 비교](../research/original-content-condition-pairs-2026-12-03.json), [누적 집계](../research/original-content-usage-through-b172.json).


### 추가 R2-B173: 최소 조건 차이와 실제 발언의 설명 품질

조건부/무조건 허용, may/must, 찬성 전제/실행 의무, 동등 바꿔쓰기, 안전 예외, 조건 미언급의 6쌍을 사전 기준과 함께 구성했다. 기본 지침은 분리/통합 판정이 기준에 맞아도 찬성 전제를 기록 허용으로 바꾸고 only-if를 빠뜨렸다. 조건이 수식하는 행동을 이유와 공통입장에서도 보존하라는 보완 지침은 찬성 대상을 개선했지만, 합성 commonPosition에서는 여전히 only-if를 when으로 약화했다. 예외를 언급하지 않았다는 것을 예외가 없다고 표현하는 문제도 남았다.

동일 보완 지침을 기존 실제 토론에 적용한 결과 정책3쌍 separate/동등표현 merge였고, 안전할 때 제거를 무조건 제거로 부르던 오류는 이번 출력에 없었다. 익명성 바꿔쓰기는 찬성/only-if/비의무를 함께 보존했다. 다만 정책2 이유는 런타임 강력 권장의 컴파일러 불가 전제를 생략했고, 안전하지 않을 경우 허용을 그 경우에만 허용으로 강화할 위험이 남았다. 단회·기존사례 개선이고 합성 비교는 프로젝트도 달라 인과효과/범용성으로 주장하지 않는다. 운영 미채택.

이번3작업/3HTTP 모두 구조통과. 누적483작업/528HTTP. 새 코드변경 없이 연구 입력·지침·결과 기록만 추가했다. 다음은 조건과 그 조건이 수식하는 실제 행동/양태를 개별 대응으로 평가한다. 두 무료 프로젝트만 사용/research-3미사용. 운영서버·프론트·모델·503·계정·키·1단계 not_requested 유지, 목표 미완료.

[최소 조건 대조](../research/original-content-minimal-condition-review-2026-12-03.json), [집계](../research/original-content-usage-through-b173.json).


### 추가 R2-B174~B175: 조건 충실도 검토의 공유 오류

12개 원문-해설 후보를 섞어 사전 판정표와 분리했다. 정상 바꿔쓰기5개와 의미변경7개이며 이전 실험의 실제 생성 오류 두 종류를 포함한다. 원문만 근거로 판단하는 기본 검토는10/12 사전기준 일치(정상 오탐0)였지만, 찬성 전제→기록 허용과 실제 정책의 컴파일러 불가 전제 누락/if→only-if를 놓쳤다. 생성과 검토가 같은 의미 오류를 공유할 수 있다.

조건이 수식하는 술어·개인태도/실행·if/only-if를 대조하라는 일반 보완 지침은 같은 입력에서11/12 일치했다. 찬성→허용은 잡았지만 실제 정책 후보는 여전히 consistent였고, 이유에서 원문을 안전하지 않은 경우에만 대체 허용이라고 잘못 다시 썼다. 정상5개 오탐0이나 작은 재사용 사례/단회 진단으로 정확도 향상이나 범용성을 확정할 수 없다. 원문 해석 자체가 해설에 끌리는 문제를 남긴 채 자동승인으로 사용하지 않는다.

다음은 해설을 보지 않고 원문의 조건-행동 관계를 먼저 읽는 대조와 다른 분야의 조건 반전 사례로 이 실패를 확인한다. 이전 독립 QA 역시 중간답변 오류가 있었으므로 원문에 다시 대조해야 하며 정답 중간표현을 수동 주입해 성능을 주장하지 않는다.

이번2작업/4HTTP, 누적485작업/532HTTP. 모두확인된 무료research-2, research-3미사용. 코드변경 없이 연구용입력·지침·평가만추가. 운영서버·프론트·계정·키·503·1단계 not_requested 유지. 목표미완료.

[조건 충실도 검토](../research/original-content-condition-fidelity-2026-12-03.json),[누적집계](../research/original-content-usage-through-b175.json).


### 추가 R2-B176: 독립 원문 해석은 일부 조건 복원, 해설 답변의 정상화 오류

해설을 보지 않은 원문 QA는 강한 권장의 컴파일러 불가 전제와 안전상 대체 허용을 구별하고, 다른 경우 전체를 금지한다는 명시는 없다고 답했다. 다만 deprecation을 감가상각으로 잘못 번역했다. 해설만 본 QA는 권장 전제 누락을 not_stated로 찾아냈으나, 경우에만이라는 제한을 답변에서 지우고 다른 경우를 금지하지 않았다고 잘못 답했다. 독립 질문 방식도 중간 답변이 검사하려는 오류를 정상화해 버리므로 원문/해설 자체를 대체할 수 없다.

새 짧은 행사 정책4질문은 시범기간 권장, 비가올때 비배타적허용, 관리자승인 전제, 면제에 관한 작성자찬성/비의무를 보존했다. 새 분야의 합성 단회사례이며 실제긴문서 범용성 근거는 아니다. 실제 요청3개는 passages/questions만 전달한 것을 확인했다. 다음은 압축된 답변 대신 원문 절의 제한 표현을 그대로 대조하는 방법을 검증한다. 운영승격 없음.

누적488작업/535HTTP. 이번3작업 모두qa_validated이나 의미평가와 구분한다. 코드변경 없이 연구입력·검토기록만추가. 두무료프로젝트만 사용/research-3미사용. 운영서버·프론트·모델·503·계정·키·1단계not_requested 유지. 목표미완료.

[독립 조건 QA](../research/original-content-independent-condition-qa-2026-12-03.json),[집계](../research/original-content-usage-through-b176.json).


### 추가 R2-B177: 양쪽 정확한 인용 검증도 의미 오류를 해결하지 못함

SourceFidelityResearch에 quotedEvidence 선택 계약과 실행기 연결을 추가했다. evidence 항목은 sourceId/sourceQuote/candidateQuote이며, 비어 있지 않은 실제 연속 문구인지, 해당 후보 소유 원문인지 검사한다. 인용 누락/변경/다른 원문 참조는 정확한 위치 코드로 거절하고 개인 텍스트를 오류에 출력하지 않는다. 기존 모드는 유지한다. 검증은 인용 정확성만 보장하며 선택 구절의 충분성·판정 의미는 보장하지 않는다.

B177 동일12후보 검토는1HTTP 구조통과,사전기준10/12일치로 c2/c9를 다시 놓쳤다. c2는 찬성과실행허용을 정확하게인용하면서도consistent였다. c9는 강력권장 문장에서 앞의 컴파일러불가조건을 제외한 끝부분만인용했고, if/경우에만을 각각정확히인용하면서도조건변경을인식하지못했다. 앞선11/12보다 낮아졌으나단회비교로효과크기를주장하지않는다. 정확한인용을품질해결로선전하지않고추적가능성계약으로만보존한다. 운영승격없음.

전체회귀52:294개/286통과/8선택생략/실패0/오류0및bootJar성공. 누적489작업/536HTTP. 무료research-2만이번사용/research-3미사용. 운영서버·프론트·모델·503·계정·키·1단계not_requested유지. 다음은 발췌범위의조건누락을방지하는원문전체문장대조와해석단계실패를분리해평가한다. 목표미완료.

[직접인용 검토](../research/original-content-condition-fidelity-2026-12-03.json),[집계](../research/original-content-usage-through-b177.json).


### 추가 R2-B178~B179: 전체문구 지시와 새 분야·단독 대조

B178은 이전12후보와새분야8후보에 전체source/candidate문구를인용하도록지시했다. 새8개는사전판정모두일치·정상오탐0·전체인용이었으나, 이전12개는c2/c9를다시놓쳤다. c9인용은전체본문중best-effort문장을누락했다(컴파일러불가조건은포함). 기존검사는substring일치만검사하므로구조통과와전체인용지시준수를별도로기록했다. 단회합성성공을범용성으로주장하지않는다.

동일모델·무료프로젝트·지침에서c2/c9를각각단독검토한B179은c2의찬성→실행허용을정확히잡았다. c9는2HTTP후원문줄바꿈을공백으로바꾼인용때문에검증실패했다. 원시판정도consistent로실제의미오류를놓쳤으나검증된결과로집계하지않는다. 전체문구복사는전송형식오류를추가했고해석오류를해결하지못했다. 서버원문복원은이형식오류만줄일수있으며의미개선을뜻하지않는다. 다음은원문복원을사용해인용실패를분리하고언어/조건술어요인을대조한다.

이번4작업/5HTTP,누적493작업/541HTTP. 코드변경없음;연구입력·지침·기록만추가. 두무료프로젝트만사용/research-3미사용. 운영서버·프론트·모델·503·계정·키·1단계not_requested유지. 목표미완료.

[전체인용과새분야대조](../research/original-content-whole-evidence-review-2026-12-03.json),[집계](../research/original-content-usage-through-b179.json).


### 추가 R2-B180: 근거 서버복원과 한국어/영어 대조

FidelityEvidenceReferences 연구계약은 sourceId만선택받아원문과해설전체를서버가복원한다. 연결된원문외ID·중복ID·인용문추가를거절하고줄바꿈까지보존한다. 입력불변·실제12후보복원·잘못된참조거절테스트추가. 첫실행에서기존evidenceReferences옵션과충돌해API전NPE가났고,fidelityEvidenceReferences전용옵션으로분리했다. 수정후전체회귀54는295개/287통과/8생략/실패0/오류0및bootJar성공. 초기실행실패를API실패로세지않는다.

같은영어원문과조건오류를담은한국어/영어해설을같은무료프로젝트·모델·지침으로비교했다. 한국어1HTTP/영어2HTTP모두구조통과했고원문/해설전체복원은정확했다. 그러나양쪽모두consistent로판정하여컴파일러불가전제누락과if→only-if강화를놓쳤다. 같은언어로검토하는것만으로해결되지않았으며,서버복원성공은의미검증성공이아니다. 단회쌍으로언어능력을일반화하지않는다. 운영미채택.

누적495작업/544HTTP. 무료research-2만이번사용/research-3미사용. 운영서버·프론트·계정·키·503·모델·1단계not_requested유지. 다음은원문에서명시한조건과문맥상추론을구분하는오류유형으로평가기준을확장하고,반복검토만으로해결하지못한판정을자동승인하지않는다. 목표미완료.

[서버복원·언어대조](../research/original-content-evidence-reference-review-2026-12-03.json),[집계](../research/original-content-usage-through-b180.json).


### 추가 R2-B181~B182: 오류요인 분리 성공은 일반 검토 성공이 아님

같은 선택 원문에 원문그대로/정상번역/권장전제누락/only-if추가/두오류결합/조건반전의6후보를만들고사전기준은요청에서분리했다. B181은6/6판정및이유가사전기준과맞았다. 원문그대로와정상번역은정상으로두고각오류요인을구별했다. 하지만동일원문의유사후보들이암묵적대조힌트가될수있어범용개선으로보지않는다.

동일모델·무료프로젝트·지침으로원래혼합12개를검토한B182는11/12일치였고실제c9를여전히consistent로판정했다. 찬성→허용c2는이번에는잡았다. 알려진오류를분리해제시하면발견할수있다는능력과실제출력을안정적으로검토하는능력은다르다. 사람이정답후보를만들어넣은진단을제품성능으로주장하지않으며운영미채택이다.

누적497작업/546HTTP. 이번코드변경없음,두연구작업만추가. 확인된무료existing만사용/research-3미사용. 운영서버·프론트·계정·키·503·모델·1단계not_requested유지. 다음은명시된조건과문맥추론을나누고자동대조후보를원문에검증할수있는지평가한다. 목표미완료.

[조건요인분리](../research/original-content-condition-factor-review-2026-12-03.json),[집계](../research/original-content-usage-through-b182.json).


### 추가 R2-B183: 상황 대조 지침의 한계와 다음 개입 변경

원문과해설이허용/배제/미정으로두는상황의차이를설명하도록일반검토지침을보완했다. 기존12후보10/12·다른분야8후보8/8로앞선패턴을반복했고c2/c9를다시consistent로판정했다. 두실패이유는구체적차이상황을검토하지않고논리가같다고서술했다. 원문근거복원은정확하지만의미평가실패는남았다. 정당한차이상황을찾지못했다는이유만으로동일의미를인증할수없다.

프롬프트에문장을계속붙이는개입은이사례에서효과근거가없으므로중단한다(연구목표중단아님). 다음은기존행동/조건연구계약을재검토해원문의주체·실행/찬성술어·조건·양태를독립적으로구조화하고오류발생단계를관찰한다. 이전구조화도실패사례가있으므로새계약만으로해결을전제하지않으며정상대조와실제원문전체를유지한다. 운영미채택.

이번2작업/2HTTP,누적499작업/548HTTP. 코드변경없음,두무료프로젝트사용/research-3미사용. 운영서버·프론트·모델·503·계정·키·1단계not_requested유지. 목표미완료.

[상황대조검토](../research/original-content-condition-witness-review-2026-12-03.json),[집계](../research/original-content-usage-through-b183.json).


### 추가 R2-B184: 독립 행동/조건 추출의 부분 구별과 새 오류

기존CommentActionsResearch의actionConditions계약을재사용해원문/해설을서로보지않고추출했다. 원문은1HTTP구조통과하여찬성prerequisite,컴파일러불가시경고선호trigger,안전하지않을때문서화허용trigger를분리했다. 그러나의무화를주장하지않음을의무화반대로강화하고best-effort대상을deprecation전체로넓히는오류가생겼다.

해설은2HTTP후검증실패했다. 원시출력에는기록허용과선호조건없음이구별되지만문서화항목의modality=restricted/conditionRole=trigger가필요조건계약과충돌했다. 실행행위자를입장작성자로배정하는오류도있다. 값을수동으로고쳐성공으로세지않으며진단자료로만보존한다. 구조화는총괄검토에서숨겨진차이를관찰하게했지만새오류를만들어운영승격하지않았다.

다음은검증오류를개인텍스트없이필드별로노출하고,태도주체/실행행위자와비주장/반대를구분하는계약을평가한다. 전체의견을행동목록으로대체하지않는다. 이번2작업/3HTTP,누적501작업/551HTTP. 코드변경없음,두무료프로젝트사용/research-3미사용. 운영서버·프론트·모델·503·계정·키·1단계not_requested유지. 목표미완료.

[독립행동추출](../research/original-content-independent-actions-2026-12-03.json),[집계](../research/original-content-usage-through-b184.json).


### 추가 R2 로컬 검증: 행동 조건 실패의 필드별 진단

CommentActionsResearch의기존거절규칙은유지하며고정reason과입력댓글순번/행동순번/필드위치를반환하도록수정했다. ACTION_MODALITY/ACTION_CONDITION_ROLE/ACTION_UNEXPECTED_CONDITION/ACTION_MISSING_CONDITION/ACTION_RESTRICTION_PREREQUISITE와QUOTE_MISMATCH를구별한다. 순번은입력댓글순서기준이고JSON객체의키를사용하지않아임의ID·개인문구가진단에노출되지않는다.

저장된실제B184실패응답을변경없이재생하는회귀는ACTION_RESTRICTION_PREREQUISITE,/commentActions/1/1/conditionRole을확인했다. 원문문구는오류메시지에없고입력출력변경없음. 값을자동수정하거나검증을완화하지않았다. 실행성공은분석의미개선이아니다.

전체회귀55:296개/288통과/8선택생략/실패0/오류0및bootJar성공. 추가API호출0,누적501작업/551HTTP유지. 연구전용변경이며운영서버·프론트·계정·키·503·1단계not_requested유지. 다음은태도주체와실행행위자를분리하고비주장과반대를구별하는출력표현을검증한다. 목표미완료.

[독립행동추출·실패진단](../research/original-content-independent-actions-2026-12-03.json).


### 추가 R2-B185: 태도주체와실행주체 분리 계약의 제한

연구CommentActions에actionStances선택옵션을추가해stanceHolder/stance(support,oppose,not_advocating,unspecified)/conditionAppliesTo(stance,execution,none,unclear)를분리했다. actionConditions와함께만사용하며조건없음/적용대상없음일치및stance조건의태도존재를검사한다. 기본계약유지. 테스트는형식/소유텍스트검사이지의미보증이아니다.

B185원문은1HTTP후ACTION_CONDITION_SCOPE,/commentActions/1/1/conditionAppliesTo로거절됐다. 원시결과는조건없는데execution범위를반환하고비주장을반대로바꿨다. 해설과새통제는각1HTTP구조통과했다. 실행actor를작성자로추측하지않고새통제의담당자를보존한점은개선이나,해설의일반if를prerequisite로/only-if를trigger로바꾸었다. 통제의비주장은not_advocating으로표시하면서action을공개의무화가아닌공개로줄이고modality=not_required로실행규칙처럼만든위험이남았다. 필드추가만으로해결하지못했으므로운영미채택이다.

다음은명제내양태와화자의그명제에대한태도를혼합하지않는표현을검증해야한다. required+oppose를실행required로잘못읽지않도록해야하며비주장과반대를계속구별한다. 전체회귀56:297개/289통과/8생략/실패0/오류0및bootJar성공. 이번3작업/3HTTP,누적504작업/554HTTP. 두무료프로젝트만사용/research-3미사용. 운영서버·프론트·모델·503·계정·키·1단계not_requested유지. 목표미완료.

[태도/실행 분리](../research/original-content-action-stance-review-2026-12-03.json),[집계](../research/original-content-usage-through-b185.json).


### 추가 R2-B186: 명제양태와 화자태도의 중첩 표현

PropositionStanceResearch 연구계약을추가했다. statements에speaker/attitude와proposition(actor,action,modality)을분리하고conditions의appliesTo/role로태도전제와실행조건을구별한다. 입력은passages의id/text만정제하며정답메모를제외한다. 원문ID·정확인용·중첩필드·enum검사와실행기연결을추가했고기존계약은보존했다. 빈목록도허용하며의미완전성이나정확성을인증하지않는다.

B186원문에서는찬성의only_if와required명제에대한not_asserting을구별했다. 기술원문의권장은컴파일러불가if,문서화허용은안전하지않을때if로남았다. 해설에서는실행허용if·권장조건없음·문서화only_if가각각드러나앞선총괄검토에서숨겨진차이를관찰할수있었다. 통제도not_asserting/oppose와담당자실행을구별했다. 다만원문의best-effort대상을deprecation전체로넓혔고현재입력이선택구절재배열이어서대명사선행문맥누락도있다. 원문댓글전체와새사례로확인하기전운영승격하지않는다.

전체회귀57:298개/290통과/8생략/실패0/오류0및bootJar성공. 이번3작업/4HTTP,누적507작업/558HTTP. 두무료프로젝트만사용/research-3미사용. 운영서버·프론트·모델·503·계정·키·1단계not_requested유지. 다음은원문전체의발언/인용구분과선행대상을검증하고중첩표현의차이가실제해설수정에도보존되는지평가한다. 목표미완료.

[명제/태도중첩](../research/original-content-proposition-stance-review-2026-12-03.json),[집계](../research/original-content-usage-through-b186.json).


### 추가 R2-B187: 전체 댓글·작성자/인용 메타데이터 대조

PropositionStanceResearch 입력에선택적인author/quotedTexts를추가했다. sourceAuthors의현재원문작성자만전달하고context.quotations의동일원문실제연속문구만허용한다. 원문외메타데이터/해석은제외하며없으면기존형식유지. 관련3댓글전체를원래순서로주고메타데이터유무를같은모델·프로젝트·지침에서비교했다. 전체스레드는아니다.

두작업각1HTTP구조통과. 전체문맥에서best-effort대상은런타임경고로좁혀졌으나기본결과는질문과한번의릴리스경고선택지를누락했다. 메타데이터결과는첫질문을복원했지만안전시즉시제거/한번의릴리스선택지가빠지고명시되지않은Python developers를실행자로추정했다. 특히경고생략반대를attitude=opposes + proposition(modality=forbidden,action=skipping)로중복부정해생략금지에반대하는의미가됐다. 중첩형식자체도극성을보장하지않으며운영미채택이다. 다음은태도와명제의부정이중복되는경우와명시대안누락을함께검증한다.

전체회귀58:299개/291통과/8생략/실패0/오류0및bootJar성공. 누적509작업/560HTTP. 무료existing만이번사용/research-3미사용. 운영서버·프론트·계정·키·503·모델·1단계not_requested유지. 목표미완료.

[전체댓글명제대조](../research/original-content-full-comment-propositions-2026-12-03.json),[집계](../research/original-content-usage-through-b187.json).


### 추가 R2-B188: 짧은 부정 대조 통과와 실제 토론 실패

종료 로그 BUILD SUCCESSFUL과 원장으로 3작업/4HTTP, 모두 proposition_stances_validated를 확인했다. 재호출 없음. 후보는 짧은5대조에서 금지/의무를action과modality에 중복하지 않고 비주장·반대를 구별했다. 그러나 실제3댓글에서는 경고생략반대를 opposes(forbidden(skip))로 다시 뒤집었다. 한릴리스경고 선택지를 복원했으나 안전조건을 그 선택지에서 누락했다. 컴파일러경고의충분성을단순허용으로약화했고,시점질문/이력과경고실행의안전상반대이유도빠졌다. 명제목록은전체해설이나의견이유를대체하지못한다.

후보운영미채택. 다음평가는중간enum통과가아니라원문만사용한완성해설과중간표현을참고한완성해설을비교하고조건·선택지·발언자·반대이유·시점의누락과새왜곡을모두검토한다. Context Guard도이표현을그대로안내근거로쓰지않는다. 원문인용의정확성과의미정확성은별개다. 이번검토는코드변경/추가API호출없음,기존전체회귀58(299개/291통과/8생략)은이전코드검증이며의미성공률이아니다. 운영서버·프론트·계정·키·모델·503·1단계not_requested보존. 목표미완료.

[부정·선택지 검토](../research/original-content-polarity-alternatives-2026-12-03.json),[집계](../research/original-content-usage-through-b188.json).


### 추가 R2-B189~B190: 최종 해설 직접 비교와 조건의 잘못된 결합

실제3댓글을토론본문으로내보내동일모델/프로젝트/프롬프트에서원문만해설과B188중간명제참고해설을비교했다. 처음본문계약이comment-ID를제외하여API전로컬실패했고discussion-ID로모든참조를함께변환했다. 원문순서/내용보존,운영댓글경로시험은아니다. B189원문2HTTP제공자실패,참고1HTTP구조통과;종료확인후B190원문1HTTP통과.

원문만해설은3.3/3.7이력은보존했으나2릴리스질문을모호하게줄이고안전시즉시삭제/1릴리스선택지를누락했다. 참고해설은그선택지와2릴리스를보존했으나3.3/3.7이력을누락했다. 양쪽모두매크로불가→실행경고강한권장과실행경고위험→문서화허용을합쳐매크로불가가위험을일으키는것처럼썼다. 참고해설은중간표현의부정역전은따르지않았으나전체충실도통과는아니다. 각1샘플/원문재시도시점차이로인과효과주장불가. 후보운영미채택.

다음은최종해설의조건과이유를별도근거에유지하는일반지침을새비기술자료와함께검증한다. 정답을프롬프트에넣거나ID포함을내용보존으로취급하지않는다. 이번코드변경없음/새전체회귀없음. 기존299개회귀는의미성공을증명하지않는다. 운영서버/프론트/계정/키/모델/503/not_requested보존,목표미완료.

[완성해설대조](../research/original-content-final-narrative-comparison-2026-12-03.json),[집계](../research/original-content-usage-through-b190.json).


### 추가 R2-B191: 조건을 따로 설명하는 지침의 부분 개선

최종해설지침에조건/이유를임의로합치지않고필요하면문장을나누라는일반원칙을추가해기존토론과새합성접수토론을검증했다. 기존토론2HTTP,새기본1HTTP/후보1HTTP,3작업모두구조통과. 기존토론에서매크로불가조건과안전예외의거짓인과결합은이번에사라졌으나안전시즉시제거/1릴리스선택지는누락했고best-effort단서를단순동의처럼썼다.

새비기술후보는충분한인력하의두운영선택지와개인정보예외를기본보다잘보존했다. 하지만양쪽모두원문에없는온라인우선을만들었고온라인불가조건을방문필요라는모호한말로바꿨다. 후보가원문충실도를충족하지못해운영미채택. 합성구조가기존실패와유사하고각1샘플이므로범용효과/성공률주장불가. 다음은해설의암묵적우선순위와누락된대안을원문에역으로대조하는과정을검토하되기존QA/충실도검사의거짓통과기록을재사용한다.

코드수정/전체회귀추가없음. 누적518작업/572HTTP. 운영서버/프론트/계정/키/모델/503/not_requested보존. 목표미완료. [조건분리지침대조](../research/original-content-separate-conditions-2026-12-03.json),[집계](../research/original-content-usage-through-b191.json).


### 추가 R2-B192~B193: 최종 해설 검토 실패와 입력 메타데이터 누락

B192기존충실도검토기에실제완성해설2개와정상부분해설2개를주었다. 모두consistent로반환해온라인우선발명과매크로불가/안전거짓결합을놓쳤다. B193기존sentenceFidelity로17문장분리해같은전체참조원문을제공해도두목표문장은consistent였다. 추가로best-effort화자를brettcannon으로잘못판단해methane으로쓴정상문장을meaning_changed로오탐했다. 각1HTTP/구조통과,총2작업/2HTTP.

검토입력은id/text만정제하고플랫폼작성자/인용메타데이터가빠져있다. 이배치에그정보를넣지않았으며인용이름과현재답변이한원문에섞여있으므로메타데이터부재를별도실험변수로기록했다. 다음은현재PropositionStance입력의범위검사원칙을참고하여충실도검토/문장분리에도작성자·정확한인용구간을보존하되정답/다른원문메타데이터는제외한다. 그후동일오류와화자판단을재대조한다. 자동검토통과를의미인증으로쓰거나오탐에따라자동수정하지않는다.

코드변경/전체회귀추가없음. 누적520작업/574HTTP. 운영서버·프론트·계정·키·모델·503·not_requested보존. 목표미완료. [최종해설검토](../research/original-content-final-explanation-review-2026-12-03.json),[집계](../research/original-content-usage-through-b193.json).


### 추가 R2-B194: 충실도 검토 입력의 작성자·인용 보존 수정

SourceFidelityResearch.input에선택적sourceAuthors와context.quotations전달을추가했다. 후보가소유한원문ID만포함하고인용은해당원문실제연속문구를검증한다. 기타context필드/정답메모/무관작성자는제외한다. sentenceInput도다음input재투영까지메타데이터를보존한다. 원본불변/정제멱등성/문장분리재투영/잘못된인용거절테스트추가. 전체회귀59:300개/292통과/8생략/실패0/오류0,bootJar성공.

같은17문장재검토1HTTP/구조통과. 원문작성자3명매핑과인용3개가연결됐으며이전best-effort화자오탐은이번에사라졌다. 그러나온라인우선발명과매크로불가/안전조건결합은여전히consistent로통과했다. 특히검토이유에도원문에없는온라인우선원칙을써서오류를인증했다. 입력정보누락수정과의미검증성공을구분한다. 단일반복이므로화자개선의안정성을주장하지않는다. 다음검증은해설이만든우선순위·인과관계를원문에서직접뒷받침하는구절과대조하되기존전체QA/문장검사의거짓통과를평가에유지한다.

누적521작업/575HTTP. 연구코드만변경,운영서버·프론트·계정·키·모델·503·not_requested보존. 목표미완료. [검토및메타데이터대조](../research/original-content-final-explanation-review-2026-12-03.json),[집계](../research/original-content-usage-through-b194.json).


### 추가 R2-B195~B197: 독립질문 차이로 실제 우선순위 오류 제한수정

기존qa-probe를새접수토론원문/완성해설에각각독립적용했다. 동일5질문은오류관찰후사람이선정한진단질문이며자동발견성공이아니다. 원문Q1은온라인불가시방문권장,해설Q1은온라인우선/별도조건없음을답해기존충실도검토가놓친차이를드러냈다. B195원문2HTTP성공/해설2HTTP제공자실패,종료후B196해설1HTTP성공.

B197기존narrative-edits에원문Q1답변·정확한원문인용과해당문단만제공해1HTTP제한수정했다. 온라인우선하되방문필요시권장을온라인불가시방문우선권장으로바꿨고다른모든문자·문단·제목·원문ID가그대로임을프로그램대조했다. 국소조건복원은수동원문대조로확인했다. 다만개인정보우려뒤의따라서가남아원문에없는인과관계를암시할수있으므로완성해설전체성공으로취급하지않는다. 기존QA거짓통과/질문누락문제도해결된것이아니다.

이번4작업/6HTTP,누적525작업/581HTTP. 코드수정/새전체회귀없음. 운영서버·프론트·계정·키·모델·503·not_requested보존. 목표미완료. [독립질문과제한수정](../research/original-content-priority-question-review-2026-12-03.json),[집계](../research/original-content-usage-through-b197.json).


### 추가 R2-B198~B199: 자동질문 요청 503과 입력 격리 보강

기존원문전용질문지침을새접수토론에적용했으나두작업각2HTTP503 UNAVAILABLE로종료됐다. 생성질문없음,품질판정불가. 이번입력은passages만담아정답누출없음을확인했다. 다만qa-plan실행경로가원본caseData전체를전달하는위험을발견해선택적sourceOnlyQuestionPlan을추가했다. ReadingQuestionResearch.sourceOnlyPlanInput은기존PropositionStance의정제된원문투영을재사용하여id/text/범위내작성자/정확인용만전달한다. previousQuestions/reviewSourceIds가있으면초기질문모드로묵살하지않고거절한다. 기존후속질문경로는유지한다.

정답/초안/무관메타데이터제외,원본불변,작성자·인용보존,후속모드거절테스트추가. 전체회귀60:301개/293통과/8생략/실패0/오류0및bootJar성공. 새옵션으로실호출은아직안했다. 다음실험에서sourceOnlyQuestionPlan=true로질문을생성하고질문안의정답암시·조건누락을먼저검토한다. 누적527작업/585HTTP. 운영서버·프론트·계정·키·모델·503·not_requested보존. 목표미완료. [자동질문입력검토](../research/original-content-generated-priority-review-2026-12-03.json),[집계](../research/original-content-usage-through-b199.json).


### 추가 R2-B200~B201: 두 무료 프로젝트 503 및 독립QA 메타데이터 보존

sourceOnlyQuestionPlan=true의동일원문질문생성을existing와research-2에서각1작업대조했으나둘다2HTTP503 UNAVAILABLE로종료됐다. 질문출력없음,입력격리옵션의실제질문품질판정불가. research-3전환없음. 두프로젝트실패만으로전체서비스장애라고단정하지않는다.

호출대신독립qa-probe입력을점검해id/text만전달하며작성자/인용을누락하던부분을보완했다. 기존원문투영을재사용해원문별author/정확quotedTexts를전달하되질문은id/text만유지해sourceAnswer·초안·평가정답을제외한다. 비한국어인용·작성자보존/무관정보제외/원본불변/잘못된인용거절테스트추가. 전체회귀61:302개/294통과/8생략/실패0/오류0및bootJar성공. 새QA전달의실호출효과는미검증이다.

누적529작업/589HTTP. 연구코드만변경. 운영서버·프론트·계정·키·모델·503·not_requested보존. 다음은제공자호출이가능해지면자동질문을먼저검토하고정답없는독립읽기에연결한다. 목표미완료. [자동질문검토](../research/original-content-generated-priority-review-2026-12-03.json),[집계](../research/original-content-usage-through-b201.json).


### 추가 R2-B202~B204: 다른 경량모델 자동질문 성공과 질문에 가려진 오류

확인된무료existing에서gemini-3.5-flash-lite연구호출은성공했다. B202기존지침4질문은민서의조건부접수우선순위를누락했다. B203독립내용포괄/조건을질문에서미리알려주지말라는일반지침을더해8질문으로늘었으나Q7에온라인불가조건을직접넣었다. 2026질문/운영요일단서등은복원했지만원문이력2024/2025를별도평가하지않는다. 각각1HTTP. 운영모델변경없음.

B204자동질문id/text만그대로오류해설과B197수정해설에각각독립제공했다. 각1HTTP/8질문모두answered. Q7오류해설은방문필요시방문권장,수정해설은방문우선권장으로답했다. 오류해설의온라인우선주장은답변에서사라졌다. 모든질문에답했다고의미충실도가확인되는것이아니다. 표현차이를자동비교해검출한실험도아니다. 원문→해설누락검사와해설→원문추가지원검사가둘다필요하며기존전체충실도검사의거짓통과를해결해야한다.

이번4작업/4HTTP,누적533작업/593HTTP. 단일모델표본으로안정성우월을주장하지않는다. 코드수정/새전체회귀없음. 운영서버·프론트·계정·키·모델·503·not_requested보존. 목표미완료. [자동질문대조](../research/original-content-generated-priority-review-2026-12-03.json),[집계](../research/original-content-usage-through-b204.json).


### 추가 R2-B205~B206: 검토 모델·묶음 변경으로도 의미 인증 불가

Gemini3.5경량연구모델에작성자/인용메타데이터있는동일입력·지침을적용했다. B205전체해설은정상대조2개와오류2개모두consistent. 문장별17개에서는온라인우선오류a17/s7만정확한이유로검출했고매크로/안전결합a42/s8은놓쳤다. B206각문장독립요청에서는우선순위오류도다시consistent로통과시켰다. 원문조건을해설에도있는것처럼검토이유를썼다. 기술문장도여전히consistent. 총4작업6HTTP,모두구조통과.

모델교체/독립문장요청의단일성공은재현되지않아운영검토단계로채택하지않는다. 전체충실도를이검토기의통과로인증하지않는다. 같은두오류에지침·묶음을계속조정하는것은중단하고원래완성해설생성에서서로다른전체문서의내용·조건·의견이유보존을평가하는작업으로돌아간다. 실패사례는회귀자료로유지한다.

누적537작업/599HTTP. 코드변경/새전체회귀없음. 운영서버·프론트·계정·키·모델·503·not_requested보존,목표미완료. [검토모델대조](../research/original-content-review-model-comparison-2026-12-03.json),[집계](../research/original-content-usage-through-b206.json).


### 추가 R2-B207~B208: 새 장문 안내의 실제 해설 재평가

NPS공개시간대예약안내를새자료로수집했다. HTML해시와추출스크립트/스냅샷보관,FAQ질문과텍스트표행포함167블록. 이미지전용비교표/미디어/페이지UI/푸터제외하여전체멀티모달페이지시험은아니다. 자료안내는스냅샷해설평가이며현재여행조언아님. B207현재production-narrative경로NPS는503+30초CLIENT_TIMEOUT2HTTP실패,Firefox는503뒤200으로2HTTP통과했다. Firefox5단위는주요배포/다운로드조건/기능별범위/설정경로를보존했으나발행자주장귀속과at-once한정표현등은별도검토가남는다.

B208연구호출제한만90초로올린동일NPS요청1HTTP성공,실제22.46초라제한상향덕에성공했다고볼수없다. 167원문을7해설단위로만들며전체ID는구조통과했지만공개월/이용월잘못대응,Glacier Basin을Glacier Gorge로변경,캠프장별Bear Lake접근차이와실물허가증수령전제/운영시간·40%추가공개·자전거패스범위등누락을확인했다. 완성해설요건미달.

다음은새장문전체에서FAQ/소제목/표행관계를보존하는의미단위계획과단위별해설을비교하되기존계획·분할실험실패기록을먼저확인한다. 특정공원이름이나일정을하드코딩하지않는다. 이번3작업/5HTTP,누적540작업/604HTTP. 코드수정/새전체회귀없음. 운영서버·프론트·계정·키·모델·503·not_requested보존. 목표미완료. [전체문서재평가](../research/original-content-full-document-rebaseline-2026-12-03.json),[집계](../research/original-content-usage-through-b208.json).


### 추가 R2-B209: 전체 문맥을 보존한 분할 해설의 한계

기존 모델이 만든 7개 경계를 사용하여 전체 167개 원문을 나누고, 각 요청에 전체 글을 참고 문맥으로 제공했다. 7작업/8HTTP 종료. 6구간 구조 통과, 6번째 구간은 로컬 마지막 nps-131 뒤 참고용 nps-149/167까지 출력하여 UNIT_COVERAGE로 거절됐다. 합치기 검증도 incompleteParts:[6]으로 종료했으며 완성 문서로 취급하지 않았다. 이 연구 경로에는 운영 부분수정이 없어 운영 성공률과 직접 비교하지 않는다.

분할 출력은 공개월/이용월 대응, 체류시간과 입장시간 구분, 캠프장별 접근범위, 실물허가증 수령, 자전거 패스 범위 등을 더 보존했다. 반면 고유명사 오역(Visitor Center→비자 센터 등), may not be accepted를 금지로 강화, 도보 FAQ의 애매함을 상반된 확정 규칙으로 해소하는 문제가 남았다. 6번째 구간의 내용 평가는 거절된 원시 응답에 대한 진단이며 성공 해설이 아니다. 추출에 Embed/Close Copy UI가 남은 사실도 발견하여 provenance를 정정했고 재현용 입력은 보존했다.

운영 채택하지 않는다. Context Guard에도 원문 연결 정확성만으로 충분하지 않으며 조건·불확실성·대상의 동일성을 보존해야 한다. 코드변경/추가 전체 회귀 없음. 이전 전체 회귀61은 302개/294통과/8생략이며 의미 정확성 증거가 아니다. 누적547작업/612HTTP. 운영 서버·프론트·계정·키·모델·503·not_requested 보존. 목표 미완료.

[분할 해설 검토](../research/original-content-full-context-partition-review-2026-12-03.json), [집계](../research/original-content-usage-through-b209.json).


### 추가 R2-B210: 로컬 원문 ID 제한 연구 스키마

ListBoundaryNarrativeResearch에 localReferenceSchema를 추가하고 연구 실행기의 localNarrativeReferences 옵션으로 연결했다. endSourceId와 해설 sourceIds를 로컬 본문 ID로 제한하며 기존 목록 경계 정책을 유지한다. 운영의 단순 문자열 스키마는 변경하지 않았다. 댓글 제외/기존 스키마 불변/강제 목록 경계 보존/범위 밖 응답 거절 검증 추가. 전체 회귀62:303개/295통과/8생략/실패0/오류0, bootJar 성공.

B209의 실패 구간만 동일 입력으로 재시험했다. 결과는 로컬 nps92–131의 11단위로 구조 통과했으나 단일 표본이다. 체크아웃 당일 종일 재입장을 정오 이후로 제한하고, 승마 2시간 전부터의 입장 가능 시점을 2시간 전까지로 표현했다. 캠핑 예약자 사진 신분증 등도 누락했다. 범위 제한의 구조 효과와 의미 정확성을 구분하며 운영 채택하지 않는다. 자세한 호출 집계는 usage-through-b210과 local-reference-schema-review에 저장했다. 운영 서버/프론트/계정/키/모델/503/not_requested 유지, 목표 미완료.


### 추가 R2-B211: 시간·조건 표현 보존 일반지침 대조

B210 연구 설정에 시작/마감 시점·기간 전체·불확실성 구분, 고유명사 원어 보존, 모호할 때 짧은 원문 병기를 지시했다. 알려진 NPS 구간과 별도 Firefox 전체 글 각1HTTP, 모두 구조 통과. NPS 퇴실일 종일 재입장은 복원했으나 승마 2시간 전까지 표현과 partial screenshot may를 확정 불인정으로 강화하는 오류가 남았다. photo ID의 사진 조건도 누락. Firefox는 언어·다운로드·오프라인 범위·필요 부분 처리·설정 경로·선택적 검색을 보존했으나 Mozilla를 모바일로 바꿨고 이전 출시 시점도 누락했다.

일반지침만으로 의미 충실도 개선을 입증하지 못해 운영 미채택. 알려진 오류를 본 뒤 만든 지침이며 단회 결과를 일반화하지 않는다. 이번 코드변경/전체회귀 추가 없음; 이전 회귀62는303개/295통과/8생략이며 의미 성공을 증명하지 않는다. 누적550작업/615HTTP. 운영 서버/프론트/모델/계정/키/503/not_requested 보존. 목표 미완료. 다음 검토에서는 중요한 조건을 정확한 원문과 함께 제공하는 방식의 해설 충실도와 읽기 부담을 함께 다룬다.

[조건 표현 검토](../research/original-content-temporal-wording-review-2026-12-03.json).


### 추가 R2-B212: 원문 언어 해설로 번역 오류 분리 진단

동일 원문/모델/로컬 ID 스키마에서 출력 언어만 영어로 변경했다. NPS1HTTP 성공, Firefox503 후2HTTP 성공. 영어 NPS는 퇴실 시각과 종일 재입장을 구분하고 고유명사와 사진 신분증을 보존했으나 시범운영2016–2023과 여름/겨울 의견수렴 시점, 물리적·언어적 충돌 등 누락이 남았다. 승마 up to 2 hours prior는 원문 표현을 보존한 것이며 의미 이해가 독립 검증된 것은 아니다. Firefox는 Mozilla와 이전 출시 시점을 복원하고 주요 조건을 유지했으나 개인정보 주장의 발행자 귀속은 부족했다.

원문 이해와 번역이 모두 품질 변수라는 진단이며 영어 해설로 제품 목표를 대체하지 않는다. 이후 한국어 재서술은 중간 영어만이 아니라 전체 원문에 다시 대조해야 한다. 단회 순차 비교로 언어의 인과효과나 성공률을 주장하지 않는다. 운영 변경 없음, 추가 전체 회귀 없음. 누적552작업/618HTTP. 계정/키/모델/503/1단계not_requested 보존. 목표 미완료.

[언어 분리 진단](../research/original-content-language-isolation-review-2026-12-03.json).


### 추가 R2-B213: 영어 초안과 원문을 함께 제공한 한국어 재서술

B212 영어 초안을 미신뢰 참고자료로 명시해 원문과 함께 한국어 해설을 생성했다. NPS/Firefox 각1HTTP 구조 통과. NPS는 승마 입장 시작을 2시간 전부터로 복원하고 종일 재입장을 유지했으며, 영어 초안에서 빠진 시범운영 연도·계절별 의견수렴·물리적 언어적 충돌을 원문에서 되살렸다. 하지만 일부 캡처 may not accepted를 불가로 강화하고 캠핑 예약자 사진 신분증의 사진을 누락했다. Firefox는 Mozilla/이전 출시 시점과 주요 기능 조건을 보존했으나 privately를 안전하게, 기기 밖으로 나가지 않음을 유출되지 않음으로 강화했다. 양쪽 모두 합니다체로 바뀌었고 긴 단일 해설 문단도 남았다.

두 단계가 알려진 시간 표현에 도움을 준 단일 사례이며 전체 충실도/범용성을 입증하지 않는다. 추가 생성 비용이 있으며 운영 미채택. 다음 평가는 이미 고친 시간 문구만 반복하지 않고 주장 강도·귀속·읽기 부담을 함께 검토한다. 이번 코드변경/추가 전체회귀 없음. 누적554작업/620HTTP. 운영서버/프론트/모델/계정/키/503/not_requested 보존, 목표 미완료.

[원문 대조 한국어 재서술](../research/original-content-source-assisted-korean-review-2026-12-03.json).


### 추가 R2-B214: 새 장문에서 Context Guard 관계 선별 재검증

NPS 전체 스냅샷에서 확인된 UI Embed/Close Copy 두 블록만 제거하고 나머지165개 ID/본문을 보존했다. 기존 whole-passage 관계 지침/계약으로 원문만 제공, 평가용 표적은 요청에 넣지 않았다. 관계4개는 일반/Bear Lake 필요 시간과 시간 외 입장 가능의 반복 연결뿐이었다. 캠핑/백패킹/승마의 예약 대체, 이른 입장 조건, 캠핑장별 Bear Lake 접근, Longs Peak 제외 관계는 모두 선택되지 않았다. 정확 인용은 서버 복원으로 검증됐으나 유용한 관계 포괄성을 증명하지 않는다. 도보 예외를 만들지 않았다는 사실도 올바른 이해의 증거는 아니다.

운영 미채택. 다음은 기존 per-anchor 후보를 동일 전체 글에 적용해 일반 선별과 비교하되 과거 anchor 실패 기록을 유지한다. 누락된 특정 쌍만 주입하여 자동 발견 성공으로 취급하지 않는다. 이번 코드변경/전체회귀 추가 없음. 누적555작업/621HTTP. 운영서버/프론트/모델/계정/키/503/not_requested 보존, 목표 미완료.

[장문 맥락 연결 검토](../research/original-content-long-context-links-review-2026-12-03.json).


### 추가 R2-B215: 전체 구절 검토도 의미 누락 해결 못함

B214와 같은165개 전체 원문에 기존 context-anchors 계약을 적용했다. 1HTTP 성공, 모든165 ID를 정확히 반환했지만 related는 전부 빈 배열이었다. 구조 검증 통과는 실제 조건 검토 성공이 아니며, nps112→113 이른 입장 조건과112→114 캠핑장별 접근범위 등 중요한 관계를 놓쳤다. B214의4개 반복 시간 관계와 B215의0개 관계를 단회 비교한 것이며 어느 방식의 일반적 우월성도 주장하지 않는다.

운영 미채택. 다음은 실제 원문 쌍과 무관 대조를 이용해 관계 찾기와 사용자 알림 여부 판단을 분리해 진단한다. 비어 있으면 무조건 실패하게 하거나 관계 개수를 늘리는 것을 목표로 하지 않는다. 이번 코드변경/추가 전체회귀 없음. 누적556작업/622HTTP. 운영서버/프론트/모델/계정/키/503/not_requested 보존. 목표 미완료.

[장문 구절별 연결 대조](../research/original-content-long-context-links-review-2026-12-03.json).


### 추가 R2-B216: 선택된 실제 원문 쌍의 관계 인식 진단

전체 글에서 누락된 관계를 사람이 선택하여 기존 지침으로 비교했다. 캠핑 예약112와 이른 입장113은 condition으로 올바르게 연결했고, 캠핑장 목록112와 Longs Peak 비용 제외128도 condition으로 반환했다. 후자는 서로 다른 명시적 대상이며 모순으로 판정하지 않았으나 안내문 의미 검증은 아직 없다. 무관 대조112/99는 빈 관계였다. 캠핑 접근범위112/114는503 두 번으로 실패하여 의미 평가에서 제외했다. 총4작업/5HTTP.

관계 자체를 일부 인식할 수 있다는 진단이며 사람이 표적을 지정했으므로 자동 발견 성공률이 아니다. 전체 글 탐색·선별이 병목일 가능성을 지지하지만 인과 확정은 아니다. 모든 원문 쌍의 무차별 호출로 확대하지 않고, 원문 범위를 유지하는 후보 검색과 안내 여부 판단을 분리하여 검토한다. 코드변경/추가 전체회귀 없음. 누적560작업/627HTTP. 운영서버/프론트/모델/계정/키/503/not_requested 보존, 목표 미완료.

[원문 쌍 진단](../research/original-content-pair-context-diagnosis-2026-12-03.json).


### 추가 R2-B217: 원문 후보 검색 로컬 기준선

scripts/research/context_candidates.py에 표준 라이브러리 기반 어휘 순위 검색과 인접2개 문단 후보를 구현했다. 영문 단어/한국어 문자2-gram을 사용하며 연구 전용이다. 원문은 변경하지 않고 모든 anchor를 보존하며 kind는 research_candidates_not_relations, verificationStatus는 not_requested다. 검색점수는 신뢰도나 의미 관계가 아니다. 원문 보존/자기참조·중복 제외/한국어 조사/무관 문구/잘못된 입력 검증3개 Python 검사 통과. 운영 백엔드·프론트 변경 없음.

165개 NPS 원문의 방향 있는 후보는1809개(가능한 전체27060쌍), 방향을 합친 고유 후보1179개다. 기존 사람이 정한 중요 쌍6개 중 정방향3개, 양방향 합집합4개가 후보에 포함됐다. 일반 차량규칙→백패킹/승마 대체는 양방향에서도 누락됐다. 전체 정답이 없어 이 비율을 전체 재현율로 주장하지 않는다. 가까운 조건/공유명사는 찾지만 다른 표현의 먼 예외는 취약하다. 후보를 관계로 확정하거나 후보별 무차별 API 호출로 연결하지 않았다.

추가 API0, 누적560작업/627HTTP 그대로. 새 연구 스크립트 검사만 실행했고 백엔드 전체회귀를 재실행했다고 주장하지 않는다. 다음은 검색누락을 포함한 평가에서 구조 정보와 후보 다양성을 검토하되 알려진 쌍을 하드코딩하지 않는다. 운영서버/계정/키/모델/503 보존, 목표 미완료.

[후보 검색 검토](../research/original-content-lexical-candidates-review-2026-12-03.json).


### 추가 R2-B218: 주변 검색어 확장 후보의 퇴행

후보 검색 스크립트에 선택적 query_radius를 추가했다. 기본값0은 기존 검색을 유지하며 확장시 검색에 사용한 querySourceIds를 기록한다. 원문/원문ID를 바꾸거나 이웃 문단을 의미 근거로 확정하지 않는다. 문맥없는 Yes 답변의 후보 확대·검색출처 명시·원본불변·기본값 동일·음수 거절 검증을 추가해 Python4검사 통과.

NPS에 query_radius1을 적용하면 방향후보1627개/고유쌍1174개. 기존 중요 진단6쌍의 양방향 포함은4개에서3개로 줄었다. 캠핑장 포함112/Longs Peak 제외128이 빠졌고 일반규칙93/백패킹122·승마131도 여전히 누락됐다. 무조건적인 이웃 문단 검색어 확대는 기본으로 채택하지 않는다. 주변 문단이 동일 의미범위라고 가정할 수 없으며 다음은 실제 질문/답변·소제목 구조를 확인해야 한다.

추가 API0, 누적560작업/627HTTP 유지. 운영 백엔드/프론트 변경 없음, 전체 백엔드회귀 재실행 없음. 계정/키/모델/503/not_requested 보존. 목표 미완료.

[검색 문맥 확장 대조](../research/original-content-query-window-review-2026-12-03.json).


### 추가 R2-B219: 명시적 질문·답변 UI 구조 복원

저장 HTML에서 질문 button의 aria-controls와 답변 영역 ID 연결을 확인했다. scripts/research/context_regions.py는 사이트별 클래스/이름 하드코딩 없이 해당 명시적 연결을 기존 원문 ID에 투영한다. 중복 DOM ID/다중 타깃/여러 영역의 동일 구절은 추측하지 않고 제외한다. script/style/template 텍스트를 제외하고 원문은 변경하지 않는다. 지역 구조 테스트3개와 기존후보검색4개, 총7개 통과.

NPS에서29개 제어영역과94개 답변 원문 조각을 연결했다. 캠핑111→112–120, 백패킹121→122–125, Longs Peak126→127–129, 승마130→131 구조를 확인했다. 관련 없는 상단 제어3개는 원문 질문 미매핑으로 제외했다. 정규화 문자열 포함관계는 정밀 DOM anchor가 아니며 HTMLParser의 브라우저 복구 차이/인라인 공백/다른 FAQ 방식 한계를 기록했다. UI 영역 연결이 의미 관계나 사실 검증을 인증하지 않는다.

다음은 이 구조를 선택적 검색 입력으로만 활용해 원문을 합치지 않고 대조한다. API0, 누적560작업/627HTTP 유지. 운영 백엔드/프론트/서버/계정/키/모델/503/not_requested 보존. 전체 백엔드회귀 재실행 없음, 목표 미완료.

[명시적 영역 검토](../research/original-content-explicit-region-review-2026-12-03.json).


### 재개 및 기존 연구 목표 복원 요청

사용자는 목표 삭제가 실수였다고 명시하고 연구 재개 및 목표 복원을 요청했다. 앱의 현재 goal objective는 잘못 등록된 `됐어`이며 실제 연구 완료를 의미하지 않는다. 관리 도구는 활성 목표 문구 변경을 지원하지 않고 create_goal은 미완료 목표가 있으면 실패하므로 완료 상태를 거짓으로 지정하지 않는다.

복원할 원래 목표: 시간 제한 없이 ScrollFact의 1단계 원문 내용 분석(원본 글 정리·의견 분석) 품질을 연구·개선한다. 1단계는 외부 검증을 수행하지 않고 확인하지 않음/not_requested 상태를 보존하며, 사용자가 별도로 실행하는 2단계 심층 외부 근거 판단과 계약을 분리한다. 내용·조건·발언자 보존과 판단 대상별 의견 분석을 고정 평가 및 새 사례로 반복 검증하고 구현·기록한다. 기존503 재시도·계정·키를 보존하고 무료 프로젝트를 우선 사용한다. Context Guard는 원문 내부 맥락 연결 후보로 연구하며, 갈등 감소나 의미 정확성을 구조 검증만으로 인증하지 않는다.

### 추가 R2-B220 및 검색 평가 정정

중단 직전 추가한 explicit-region 검색 옵션은 구조 후보를 유지하고 질문 표현을 검색에 보충한다. Python8검사 통과. 방향후보2135개/고유1353쌍, 특정 진단6쌍은4쌍 포함으로 기본 어휘검색과 같다. 이 숫자만으로 구조 방식 우월성을 주장하지 않는다.

topK4/8/16/32 비교에서도 특정 ID 쌍 검사가 제한적이라는 문제를 발견했다. 구조검색에는 백패킹122/일반예약시간129·139, 승마131/일반예약시간129 같은 대체 맥락 후보가 있었다. 따라서93/122·93/131 누락을 조건 전체가 검색에서 빠졌다고 표현한 것은 과도하다. 관련 평가 파일에 주의를 추가했다. 대체 후보도 범위가 다른 예시를 포함하므로 실제 의미 관계는 아직 검증되지 않았으며 사후 발견을 사전 정답 재현율로 계산하지 않는다.

추가 API0, 누적560작업/627HTTP 유지. 운영 변경 없음, 목표 미완료. 다음은 후보 관계의 적용 대상·시점·조건이 맞는지 검증하면서 기존 전체 원문 해설·의견 분석 품질 목표를 유지한다.


### 추가 R2-B221: 구조 매핑의 부분 문자열 오탐 수정

연구용 context_regions의 기존 value in body 매핑은 No가 Nobody,12가120,예약이예약자 내부와 일치할 수 있었다. 단어/숫자 경계를 확인하도록 보완하고 실제 짧은 답변 및 인라인 강조 안의 완전한 문구는 보존했다. 원문 ID/text 타입 검사와 중복 문자열 선형 집계도 추가했다. Python10검사 통과. 저장된 실제 HTML 재처리 결과 기존29개 그룹과 모든 원문은 그대로였다.

이 수정은 구조 입력의 오탐 가능성을 줄이는 것으로 AI 관계 정확성 개선 실험이 아니다. 정규화 텍스트 매칭은 실제 DOM 노드 동일성/브라우저 HTML 복구를 인증하지 않으며 동일한 완전 문장이 여러 곳에 반복되는 한계는 남는다. 연구 전용, 운영 변경 없음. API0, 누적560작업/627HTTP 유지. 기존 원문 해설·의견 분석 및 Context Guard 연구 목표 미완료.

[매핑 검토](../research/original-content-region-matching-review-2026-12-03.json).


### 추가 R2-B222 및 모델별 자동 계측

ReadingRelationsResearch 입력에 controlledRegions 투영을 추가했다. 실제 원문에 속한 controlSourceId/sourceIds만 허용하고 자기참조·중복·겹침·없는ID는 거절한다. DOM ID/평가정답/기존초안 등은 전달하지 않으며 기존 전체문단 참조 경로도 구조를 보존한다. 테스트2개 추가, 전체회귀63:305개/297통과/8생략/실패0/오류0 및 bootJar 성공.

사용자가 모델별 성능·토큰 사용량을 향후 PPT용으로 자동 수집해 달라고 요청했다. ResearchMetrics가 연구 실행기 시작과 각 작업 종료 시 누적 원장에서 metrics/research-metrics.json, models.csv, tasks.csv, attempts.csv를 자동 갱신한다. 요청모델별 작업/형식통과와 실제시도모델별 HTTP/토큰을 분리하고 누락 사용량은null/빈칸으로 보존한다. task usage를 per-attempt 토큰에 중복 합산하지 않는다. 과거 시도기록 누락, 503수, 작업/시도 지연시간 중앙값·95백분위, 다중호출 작업 수를 기록한다. 다중호출은 재시도뿐 아니라 정상 다단계도 포함하므로 재시도율로 부르지 않는다. 새 작업에 contract/입력·지침해시/원문개수·UTF16문자수도 추가한다. 비밀키·계정정보·원문·응답전문은 내보내지 않는다. 의미품질은not_scored이며 자동으로 품질점수를 만들지 않는다.

계측 테스트3개 추가(결측과0/시도·작업 중복합산/모델귀속/기밀필드제외/CSV escaping·원자적 재기록), 전체회귀64:308개/300통과/8생략/실패0/오류0,bootJar성공. 이후 B222 실제1HTTP 성공 뒤 자동 갱신과 CSV/JSON행수 일치 확인. 전체 기존원장942작업/7모델/798개 보존된 시도기록; 이는 R2 부분집계와 다르고, 실험 조건이 다른 누적 관측 통계다. 운영 서비스 전체 요청 계측은 이번 범위가 아니다.

B222 구조포함 관계 결과6개. 이른 입장113→캠핑112 관계는 나타났지만 안내 관점의112→113과 반대이며 다른 결과는 반복 시간/질문 연결 위주다. 캠핑 접근범위·예약 대체 관계를 안정적으로 찾았다고 볼 수 없어 운영 미채택. R2누적561작업/628HTTP. 운영서버/프론트/모델/계정/키/503/not_requested 보존, 목표미완료.

[자동 계측 안내](../development/research-metrics.md), [관계 검토](../research/original-content-long-context-links-review-2026-12-03.json).


### 추가 R2-B223: 동일 조건 모델 대조와 FAQ 연결의 한계

전체165원문/29영역/지침/사고수준/계약/무료프로젝트/시간상한을 맞춰3.1경량과3.5경량을 각각1작업 비교했다. 기록된 입력·지침해시 및 설정 일치를 확인했다. 3.1은503 두 번으로 실패하여 의미품질은 평가불가다. 3.5는1HTTP구조통과,7관계 중5개는 이미 같은 UI 영역에 있는 FAQ 질문→답변이고2개는 시간규칙 반복이다. 직접 질문답변 연결은 일반규칙의 숨은 예외 탐색 성공과 구별한다. B222와 출력도 달라 단회 안정성을 주장하지 않는다.

모델 품질 우열을 정할 수 없다. 자동 metrics파일은 최신 결과로 갱신됐고 동일조건 두 작업만 따로 matched-b223.csv로 내보냈다. 다음 평가는 FAQ 탐색 링크와 실제 조건·범위 관계를 구분하며 질문 자체를 의미 주장으로 취급하지 않는다. API3회 추가, R2누적563작업/631HTTP. 이번 코드변경/추가 전체회귀 없음. 운영서버/프론트/모델/계정/키/503/not_requested 보존, 목표미완료.

[동일 조건 대조](../research/original-content-matched-model-context-review-2026-12-03.json).


### 추가 R2-B224: 주장·조건 연결 지침과 자동 집계 확인

FAQ 질문→답변 탐색 링크를 제외하고 실제 주장에 대한 조건·예외를 찾도록 같은 지침을 NPS165블록과 Firefox26블록에 적용했다. 각1HTTP로 구조 검증은 통과했지만 두 결과 모두 빈 배열이었다. 잘못된 연결이 없는 것과 유용한 관계를 찾아낸 것은 다르며 의미품질 성공으로 보지 않는다. 지침 강화만으로 검색 문제가 해결되지 않아 운영에 채택하지 않았다. R2누적565작업/633HTTP.

자동 집계는 두 작업 종료 후 갱신되었고 전체 기존 원장946작업/7모델/803개 보존 시도 기록을 확인했다. 누락된 과거 호출은 별도 결측으로 유지한다. 연구 계측 구현과 회귀64 결과는 그대로이며 이번 코드 변경은 없다. 운영 서버·계정·키·503 재시도·프론트 보존, 전체 품질 연구 목표는 미완료다.


### 추가 R2-B225: 긴 지침과 간결한 편집 지침의 완성 해설 비교

직전 목표 턴은 자동 계측 구현·B224 종료 검토라는 진전이었다. 이번에는 기존 토론3댓글과 Firefox26원문에 동일모델/무료existing/설정으로 긴 지침과 간결한 지침을 적용했다. 준비 단계에서 preparedUnits 부재와 대체계약 sourceAuthors 미지원으로 각각 API 전 종료했고, 작성자 정보를 보존하는 기존 narrative 계약에 동일 단일 범위를 명시했다. 문단 묶기 성능 시험이 아니다. 지침의 가변 경계 설명과 고정 출력 스키마의 형식 불일치도 남아 있어 깨끗한 지침 효과로 주장하지 않는다.

4작업/6HTTP 모두 구조 통과. 토론은 두 결과 모두 버전 이력·안전한 즉시 제거/한릴리스 경고 대안을 복원했지만 긴 지침은 best-effort 반론을 공감으로 흐렸고 간결 지침은 사용자명을 임의 한글화하고 기술 예시를 생략했다. Firefox는 양쪽 모두 at-once 한정어와 원문 주장 귀속을 약화했고 간결 지침은 citations를 인용구로 바꿨다. 어느 쪽도 전체 의미 보존 통과로 인정하지 않으며 운영 변경 없음. 세부 검토는 original-content-concise-editing-review-2026-12-03.json, 비교 작업 메타데이터는 ignored metrics/matched-b225.csv에 보관했다. 자동 토큰/시간 집계 갱신 확인. R2누적569작업/639HTTP.

다음은 지침 길이를 다시 바꾸는 대신 검토에서 드러난 용어·한정어·귀속 오류를 실제 최종 문장에 연결하여 국소 수정하고 다른 정보가 보존되는지 확인한다. 자동 검토기의 거짓 통과를 의미 인증으로 쓰지 않는다. 기존 서버·계정·키·503·프론트·1단계not_requested 유지, 코드 변경/새 전체 회귀 없음. 목표 미완료.


### 추가 R2-B226: 진단이 주어졌을 때의 국소 수정과 잘못된 진단 대조

B225 실제 출력의 공감/단서, at-once 누락, citations 오역을 담당 AI가 원문 대조하여 questionGaps로 지정했다. 독립 사람 평가가 아니며 assistant_manual로 기록했다. 기존 narrative-edits 경로에서 3작업/4HTTP 모두 구조 통과했다. 토론은 공감을 단서 제시로, Firefox는 한 번에 조건과 출처 표기를 복원했다. 다른 문단/제목/참조는 프로그램으로 동일함을 확인했다. 원문 인용은 진짜지만 sourceAnswer를 인터넷 필수라고 틀리게 준 대조에서는 빈 edits로 초안을 보존했다.

진단 이후 수정 가능성을 확인한 단회 연구이며 자동 오류 발견이나 완성 해설 품질 통과가 아니다. 나머지 B225 결함은 남는다. 누적572작업/643HTTP, 자동 계측 갱신. 코드변경/새 전체회귀 없음. 서버/계정/키/503/프론트/not_requested 보존. 다음은 같은 초안에 정답 진단 없이 수정기를 적용하고 이미 고친 초안을 함께 주어 발견과 과잉수정을 분리해 본다. 목표 미완료.


### 추가 R2-B227 및 숫자 누락 힌트의 부분 일치 수정

직전 B226은 실제 국소 수정/거짓 진단 거절의 증거를 얻은 진전이었다. 이번에는 questionGaps를 제거하고 같은 두 초안의 수정 전후를 동일 지침으로 비교했다. 일반 숫자 문자열 힌트는 기존 경로대로 남는다. 4작업/6HTTP 모두 구조 통과. 토론 원본의 공감 표현은 진단 없이 발견했지만 해요체를 밝혔다로 바꾸었다. Firefox 원본의 at-once/citations 오류는 빈 edits로 놓쳤다. 수정된 두 초안도 빈 edits여서 대상 표현을 다시 훼손하지는 않았다. 단회 대조이며 다른 결함은 남으므로 자동 품질 인증/운영 채택 없음. R2누적576작업/649HTTP, 자동 계측 갱신.

ReadingUnitAudit의 단순 contains는 3.3을13.3,2일을12일,82.3%를182.3%에서 보존된 것으로 처리했다. 앞뒤 숫자·소수/버전 경계를 검사하도록 연구 코드를 보완했다. 소수/버전 부분 일치와 한국어 어미·문장구두점·기존 서식 대조 테스트 추가. 힌트는 여전히 숫자 동치/의미 검증이 아니며 한글 수사 등은 검토가 필요하다. 전체회귀65:310개/302통과/8생략/실패0/오류0 및 bootJar 성공. 결과는 regression65-counts.json과 /tmp/sf-r2-regression65.log에 보관했다.

서버 재시작/운영 모델/계정/키/503/프론트 변경 없음. 1단계 원문분석과 외부검증 분리 유지. 다음은 자동 검토를 무조건 거치는 호출 추가 대신, 원문 한정어·용어·귀속의 누락을 드러내는 입력 표현과 실제 완성 해설을 함께 검증한다. 완성 목표 미달이며 계속 연구한다.


### 2026-12-04: 실제 요청의 작성자·인용 맥락 전달 보완

직전 턴은 B227 대조와 숫자 힌트 수정의 진전이었다. 실제 DocumentContext에 sourceAuthors가 없어 연구에서 넣던 원문별 작성자 정보가 운영 해설 경로에 전달되지 못함을 확인했다. 기존 생성자/JSON 호환을 유지하며 불변 작성자 맵과 forSourceIds 필터를 추가했다. SourceAuthorContext는 가까운 글/댓글의 명시적 itemprop/rel author 및 data-comment-author만 읽고 중첩답글/인용/숨김/aside·nav 작성자는 제외한다. 없음/복수 이름은 추정하지 않는다. 공동저자/전역meta·JSON-LD/비표준 플랫폼 닉네임은 미지원이다.

HtmlParser에서 인용과 작성자 정보를 함께 보존한다. Gemini 본문 해설은 작성자만 있는 context도 전달하며 본문 ID로 제한한다. 일반 Gemini도 ID 필터를 적용했다. OpenAI는 기존 인용·목록 맥락 자체가 빠져 있던 부분을 발견해 동일한 대상 ID context 전달을 추가했다. 지침은 원문 작성자를 인용 화자나 찬반과 동일시하지 않고 이름을 임의 번역하지 않도록 했다. 제공자 호출은 하지 않았으며 유료 모델 사용 없음. 입력 전달 수정과 모델 의미 품질 개선은 구분한다.

중첩 댓글·작성자 없는 답글·인용 내부 이름·숨김·복수저자·추천 영역 제외, 파서 원문 불변, 작성자만 있는 Gemini 요청, 구형 JSON 호환, OpenAI 실제 로컬 HTTP 요청의 작성자/인용 및 무관 ID 제거를 검증했다. 최종 전체회귀68:314개/306통과/8생략/실패0/오류0 및 bootJar 성공. 앞선66/67 뒤 추천 영역 제외를 보완해 최종68로 검증했다. 추가 외부 API0, R2누적576작업/649HTTP 유지. 서버 재시작·커밋·프론트·계정·키·503정책 변경 없음. 1단계not_requested와 별도 외부검증 유지. 목표는 미완료이며 다음은 실제 추출된 작성자 메타데이터를 이용한 발언 귀속/조건 보존 실호출 대조다.


### 2026-12-04 R2-B228: 작성자 메타데이터 실제 해설 경로 대조

저장된 토론 자료는 전체 브라우저 HTML이 아닌 공개 Discourse API 응답의 cooked HTML/username이다. 원래 post23/24/26 작성자를 저장된 API 응답과 대조하고 동일 본문3개를 production-narrative로 분석했다. 이 실험은 전체스레드/댓글파이프라인/실제DOM추출 검증이 아니라 선택 토론의 본문 해설 경로 시험이다. 요청JSON에서 원문/인용3개/지침/생성설정이 같고 sourceAuthors만 다름, 외부sources빈배열을 확인했다.

작성자포함1HTTP/제외2HTTP 모두 구조 통과. 포함 결과는 컴파일러 경고 충분성과 생략 반대를 brettcannon에게, best-effort 단서를 methane에게 귀속했고 안전한 제거/한릴리스 대안도 보존했다. 제외 결과는 brettcannon 발언을 methane으로 잘못 옮기고 선택사항·안전제거·한릴리스 대안을 누락했다. 포함 결과도 임의 음역, deprecation의 폐기 표현, 특정동작/API 구별 예시 누락이 남았다. 단일쌍의 구체적 개선 증거이며 일반 정확도/완성 품질 통과로 주장하지 않는다.

API3추가, R2누적578작업/652HTTP. 자동 토큰/시간 집계 갱신. 새코드변경/전체회귀 없음, 최신 코드 회귀는68(306통과/8생략/실패0,bootJar성공). 서버/키/계정/모델/503/프론트/not_requested 보존. 다음은 실제 원문 작성자 추출 범위의 플랫폼 편차와 다른 토론의 인용·조건 보존을 검증한다. 목표 미완료. [검토](../research/original-content-author-path-review-2026-12-04.json).


### 2026-12-04: 작성자 속성 토큰과 내장 객체 소유 범위 수정

직전 B228은 실제 요청 메타데이터 대조로 진전이었다. 이번에는 SourceAuthorContext의 합성 구조 회귀에서 두 오탐을 재현했다. 기존 정규식은 review-author/not-author를 author로 인식했고 대문자 rel AUTHOR는 놓쳤다. 또한 Article 안의 별도 Book itemscope 저자를 기사 작성자로 연결했으며 실제 기사 작성자와 함께 있으면 잘못된 복수저자로 판단했다. 수정 전 새 두 테스트가 정확히 이 이유로 실패한 로그는 /tmp/sf-author-boundaries-red.log다.

author를 공백 경계의 정확한 토큰으로 판별하고 rel만 대소문자 무관하게 처리한다. 후보 author와 글/댓글 범위 사이에 별도 itemscope/itemtype 소유 객체가 있으면 제외한다. author 자체의 Person itemscope는 허용한다. 사이트명/고유 닉네임 하드코딩 없음. 비표준 중첩 프로필은 보수적으로 놓칠 수 있으며 전체 플랫폼 커버리지를 주장하지 않는다.

전체회귀69:316개/308통과/8생략/실패0/오류0 및 bootJar 성공. API 추가0, R2누적578작업/652HTTP 유지. 운영서버 재시작/계정/키/모델/503/프론트 변경 없음. 본문 내용·조건/의견 분석 전체 품질 목표는 여전히 미완료. 다음은 미시험 토론 자료에서 작성자와 인용에 따른 이유·조건 보존을 확인한다.


### 2026-12-04 R2-B229: 다른 토론의 조건 보존과 반환 정보 손실 수정

저장된 React lint GitHub 이슈+댓글2개를 실제 opt-in 의견 메서드와 본문 해설 경로에 적용했다. 본문 해설용은 댓글을 discussion-ID로 바꿔 전체 읽기를 시험한 것이며 HTTP/UI 연결 검증은 아니다. 원본 이슈 작성자 정보는 없어 추정하지 않았다. 2작업/4HTTP 구조 통과, R2누적580작업/656HTTP. 의견 읽기는 cmorten의 다른 패키지도 유효한 대안이라는 단서를 보존했으나 최종 PerspectiveCompletion이 qualification을 버려 최종 결과에는 빠지는 것을 확인했다. 원문 해설도 opt-in 방식/향후 불필요해질 전망/구체 대안 도구/다른패키지 수용 등을 누락했다. 전체 품질 통과 아님.

ReaderModels에 CommentInterpretation(blockId,target,position,reason,qualification)을 추가하고 opt-in PerspectiveCompletion이 불변 배열로 반환하게 했다. 기존4인자 생성자와 관점 entry형식 유지, 별도 배열을 투표수로 집계하지 않는다. 서버가 검증한 첫읽기 값을 그대로 복사하며 이유와 조건을 섞지 않는다. 연구 실행기는 이 배열도 파일로 저장한다. 기존 GeminiReader.analyze/HTTP/UI 연결은 하지 않았다. 로컬 가짜제공자 테스트에서 조건/빈이유 보존·기존이유불변·배열불변을 확인했다.

전체회귀70:317개/309통과/8생략/실패0/오류0 및 bootJar 성공. 실제 B229 호출은 반환 필드 수정 전 결과이며 수정 후 데이터보존은 로컬 회귀 증거다. 새 생성 호출로 품질 개선을 주장하지 않는다. 운영서버 재시작/프론트/계정/키/503/모델 변경 없음. 1단계not_requested/외부검증 분리 유지. 목표 미완료. 다음은 원문 단서가 최종 표현에서도 유지되는 계약과 복수 대상 의견을 평가한다.


### 2026-12-04 R2-B230: 기존 복수 입장 경로의 다른 토론 재검증

이전에 만든 qualificationReferences/quoteRoles/작성자 입력/positionRows 경로를 그대로 재사용했다. 새 계약이나 프롬프트를 중복 작성하지 않았다. React 댓글2개는1HTTP 구조통과, 각댓글2입장으로 외부대안수용/패키지통합선호 및 두규칙의버전조건을 보존했다. 통합선호의 qualification에서 외부대안수용을 전제라고 표현하여 단순 병존관점을 선행조건처럼 읽게 할 여지는 남는다. 입장4개를 사람4명이나4표로 세지 않는다. 묶기·분포 UI까지 검증한 것은 아니다.

Python 선택3댓글 대조는2HTTP 제공자 실패로 출력없음, 의미평가불가. 성공한한자료만으로 복수입장계약 전체효과를 주장하지 않고 기존 읽기경로로 승격하지 않는다. R2누적582작업/659HTTP, 자동집계갱신. 코드변경/새전체회귀 없음, 최신회귀70(309통과/8생략/실패0,bootJar성공). 서버·계정·키·모델·503·프론트·not_requested 보존. 다음은 병존하는 허용/선호와 실제 필요조건을 구별하고, 최종 관점배정에서도 이를 잃지 않는지 확인한다. 목표미완료.


### 2026-12-04: 의미 평가의 산출물·호출 기록 연결

직전 B230은 새자료에서 복수입장 보존과 실패한 대조를 분리한 진전이었다. 반복 실험의 품질 판단이 문서별 자유문장으로 흩어져 있어 scripts/research/semantic_reviews.py를 추가했다. 수동 평가의 입력 해시를 자동 caseSha256과 비교하고, 출력 작업명·해시·실존 원문ID/JSON위치를 검사한다. 모든 rubric항목을 정확히한번 평가하며 미평가를통과로세지않고 실패호출은의미평가대상에서제외한다. 다른작업출력/변경된산출물/누락기준을거절한다.

B228 실제두결과를동일5기준으로 담당AI가대조한평가를 docs/research/semantic-review-b228-2026-12-04.json에기록했다. 작성자포함4보존1누락,제외2보존3누락이나 selected_requirements 범위이고독립사람평가가아니다. 일반정확도나모델순위로주장하지않는다. 작업별토큰과항목별평가CSV를분리해토큰중복합산을피하고원본metrics의not_scored도덮어쓰지않는다. 해시/위치검사는평가내용진위인증이아니다. 새평가를작성한뒤명시적으로내보내는도구이며새호출의의미점수를자동생성하지않는다.

Python연구검사14개통과,실제B228내보내기성공. 백엔드코드변경/추가API호출없음,최신백엔드회귀70유지. R2누적582작업/659HTTP. 다음은이기록방식으로새품질실험의누락·왜곡과사용량을함께축적한다. 서버/계정/키/모델/503/프론트/not_requested보존,목표미완료.


### 2026-12-04 R2-B231: 새 한국어 안내문 입력 사전 점검과 추출 계측

직전 턴은 의미 평가를 호출 산출물/사용량과 연결한 진전이었다. 새 공개 전자도서관 안내 HTML을 b231-corpus에 보존하고 manifest를 통해 실제 HtmlParser.parseOriginal로 추출했다. 안내 내용은 있으나 76문단에 메뉴·계정·QUICK MENU가 섞였다. 의미 컨테이너가 없는 문서에서 body로 폴백하는 문제이며 사이트별 예외나 수동 청소 입력으로 덮지 않았다. 생성 전 회원조건/연장예외/예약범위/오류상황/예시귀속 등 평가 기준을 docs/research/original-content-guide-preflight-2026-12-04.json에 사전 기록했다. 이미지 해석이나 전체 범용성 검증은 아니다. 추가 생성 호출0, R2누적582작업/659HTTP 유지.

PageExtractionResearchTest에 선택적 manifest 및 HTML 해시/추출시간/문자수/상태를 추가했다. 추출 성공과 의미 품질을 구분하며 not_scored를 유지한다. 실제 재실행146ms/76문단/1834UTF16문자 관측, 단회 로컬 성능이며 모델 비교 수치가 아니다. 전체회귀71:317개/309통과/8생략/실패0/오류0 및 bootJar 성공, regression71-counts.json 보관 후 별도 추출 테스트 성공. 운영 파서 변경은 아직 없고 새 추출 후보의 회귀 설계가 다음 작업이다. 서버/프론트/계정/키/모델/503/not_requested 보존. 전체 목표 미완료.


### 2026-12-04: B231 메뉴 혼입의 일부 수정

직전 턴은 실제 안내문에서 입력 오염을 재현하고 호출 계측과 분리한 진전이었다. NavigationChrome을 추가하여 명시적인 navigation/menu/menubar/tablist/banner/contentinfo 역할과, menu 토큰의 클래스 범위 안에서 모든 항목이 링크 또는 단순 location 이동인 목록만 제외한다. 임의 JS는 실행하지 않는다. 일반 링크 참고문헌, 설명이 붙은 링크 목록, 식단 menu의 비링크 항목, 임의 핸들러, 부분 class이름은 유지한다. 짧은 여러 section은 길이로 탈락시키지 않으며 원문 DOM을 바꾸지 않는다.

실제 보관 HTML 재추출은76→48문단, 메뉴28개 제외, 기존 안내30개 텍스트·selector 모두 동일함을 확인했다. 원본은 b231-corpus/before-case.json으로 보존했고 사전 점검의 baselineFile도 연결했다. 탭·계정·도구 등18개 기타 요소와 제목 맥락 혼입은 남으므로 전체 추출 해결이나 모델 품질 개선으로 주장하지 않는다. 사이트별 분기 없음. 전체회귀72:320개/312통과/8생략/실패0/오류0,bootJar성공 후 실제추출테스트성공. 추가API0,R2누적582작업/659HTTP. 운영서버 재시작/프론트/계정/키/503/not_requested 보존. 다음은 남은 UI와 제목 맥락을 보존 가능한 구조 기준으로 분리하고 실제 해설 평가로 이어간다. 목표 미완료.


### 2026-12-04: 제목 맥락의 section·인용 범위 누출 수정

직전 턴은 메뉴28개를 실제로 제외하고 안내30개를 보존한 진전이었다. 이번에는 하나의 공유 TreeMap이 section/blockquote 내부 제목을 다음 독립 영역으로 퍼뜨리는 결함을 합성 원문으로 재현했다. 수정 전 NarrativeContextTest의 새 범위 테스트가 실패했고 /tmp/sf-heading-scope-red.log에 남았다. section/article/blockquote 진입 시 외부 제목을 상속한 사본을 사용하여 내부 제목 변경은 외부로 전파하지 않는다. 단순 div는 제목과 본문이 서로 다른 레이아웃 wrapper에 있을 수 있어 기존 연결을 보존했다.

전체회귀73:322개/314통과/8생략/실패0/오류0,bootJar성공. 이후 실제 B231 안내문 재추출에서48개 본문 텍스트·ID·selector 전체 동일함을 확인했다. section 밖8개 UI에 붙던 국외전자책 제목은 제거되었으나 외부에 이미 있던 메뉴 제목 내서재를 상속하므로 실제 UI 오염이 모두 해결된 것은 아니다. 안내30개 맥락은 유지된다. docs/research/original-content-heading-scope-2026-12-04.json에 전후 해시와 변경8개를 기록했다. 이전 파일은 before-heading-scope-case.json으로 보존했다.

추가API0,R2누적582작업/659HTTP 유지. 모델 해설 품질 개선의 실호출 증거로 세지 않는다. 서버/프론트/계정/키/503/not_requested 변경 없음. 전체 목표 미완료. 남은 UI 혼입은 별도 과제로 기록한 채, 실제 해설 평가와 입력 정제의 효과를 구분해 검증해야 한다.


### 2026-12-04 R2-B232: 새 안내문의 실제 해설 평가

직전 제목 범위 수정은 실제 진전이었다. 이번에는 잔존 UI가 있는 실제 운영 파서 출력을 수동 정제하지 않고 production-narrative로 호출했다. 확인된 무료 existing키/gemini-3.5-flash-lite,1HTTP200/21.899초 작업,입력3794/후보출력1853/추론6177토큰. 자동계측 갱신. 10해설단위 생성,사전 선정8요구사항(회원·연장·소장형예약·문의항목·예시귀속·국외책·관심분야수·전월기준)은 보존했으나 전체 품질 통과는 아니다.

잔존 메뉴를 독립 해설2개로 만들었고, 오류 처리의 순서 목록에 원문에 명시되지 않은 해결되지 않으면 문의한다는 선행조건을 추가했다. 기기·OS·해외네트워크의 구체 예시도 빠졌다. selected_requirements 평가8/8은 이 결함들을 포함한 종합점수가 아니므로100%정확도로 제시하지 않는다. 담당AI 수동대조이며 독립사람평가 아님. docs/research/semantic-review-b232-2026-12-04.json과 original-content-guide-quality-2026-12-04.json에 분리기록,semantic-metrics-b232 내보내기 성공.

R2누적583작업/660HTTP. 이번 코드는 변경하지 않았고 최신전체회귀73(314통과/8생략/실패0,bootJar성공) 유지. 서버/프론트/계정/키/503/not_requested 보존. 다음은 단순 순서를 필요조건으로 강화하지 않는 후보를 여러 자료로 대조하고 남은 UI 혼입은 별도로 처리한다. 목표 미완료.


### 2026-12-04 R2-B233: 순서/조건 지침 후보 대조와 미채택

직전 B232는 실제 해설에서 새 조건 추가를 확인한 진전이었다. 이번에는 운영 지침을 변경하지 않고 기존 고정묶음 narrative 연구 경로로 실제 안내 오류문단·Firefox 조건2문단·합성순서/필수조건 대조를 구성했다. 고정 스키마에 맞게 출력 안내를 정리한 동일 기준 지침에 관계구분1문단만 추가, 요청JSON에서 입력/생성설정 동일함을3쌍 모두 확인했다. 실전체문서 production-narrative와 직접 효과 비교는 아니다.

6작업/7HTTP,5구조통과·1제공자실패. 안내기준은503두번 실패하여 의미비교불가. 후보도 문제가 해결되지 않아 문의한다는 원문에 없는 조건을 넣었고, 특정 책 오류의 도서정보 조건과 항상 필요한 상세오류정보 조건을 모호하게 합쳤다. Firefox 및 합성은두지침모두선택조건보존,후보우위증거없음. 운영지침미채택. 다음은 평탄화된 번호·하위문의필드의 적용범위 표현을 기존 구조보존연구와 비교한다. docs/research/original-content-relations-plan-2026-12-04.json에사전기준,relations-review에결과/사용량/대조조건을기록했다.

처음실행은Gradle UP-TO-DATE로호출이없었음을로그와산출물로확인했다. 이후 --rerun-tasks로실제실행,동시중복실행없음. 연구실행문서에캐시생략주의를추가했다. R2누적589작업/667HTTP,자동계측갱신. 운영코드변경/전체회귀추가없고최신73유지(314통과/8생략/실패0,bootJar성공). 서버/프론트/계정/키/503/not_requested보존. 목표미완료.


### 2026-12-04 R2-B234: 원문 줄 구조 보조 입력 대조

직전 지침대조는실제실패후보를미채택한진전이었다. 이번에는기존narrative연구계약을재사용하고actual안내오류부분의br8줄을HTMLParser로추출했다. b태그텍스트를유지하고공백정규화후기존passage와정확히같음을assert했다. 문단ID/selector/text는변경하지않고context.sourceLines만추가한연구입력을만들었다. 합성문의필드대조도같이시험했다. 과거B08/B63의줄구분이조건누락을일관되게해결하지못한기록도확인했다.

4작업/6HTTP모두구조통과. 실제안내는flat/lines모두실패지속을문의조건으로추가했다. lines는특정책의도서정보와항상필요한오류정보를더분명히분리했으나기기/OS예시를생략했다. 합성은두방식모두선택조건보존,후보우위없음. 입력·지침·생성설정의대조를실제요청JSON으로확인했다. 원문줄메타데이터는연구전용이며운영계약에채택하지않았다. docs/research/original-content-lines-plan-2026-12-04.json과lines-review에사전기준/관측/토큰을기록.

R2누적593작업/673HTTP. 코드변경/새전체회귀없고최신73유지. 서버/프론트/계정/키/503/not_requested보존. 다음은기존검토·국소수정경로가실제추가조건오류를독립적으로발견하는지정상대조와함께검증한다. 목표미완료.


### 2026-12-04 R2-B235: 실제 추가조건 오류의 독립 국소검토 실패

직전 B234는 줄 구조 대조의 한계를 실호출로 확인한 진전이었다. 기존 B227의 지침과 narrative-edits 계약을 그대로 재사용하여 B234실제오류초안,담당AI가추가조건구절만지운대조,정상합성조건초안을시험했다. questionGaps로오류위치/정답을주지않았고기존literalReviewHints는유지했다.

3작업/6HTTP중2구조통과,1제공자실패. 실제오류초안에빈edits를반환해문의의실패지속조건추가와예시누락을놓쳤다. 조건만지운대조는제공자실패로의미평가불가. 정상합성은빈edits로필수조건보존. 두성공결과에서전체draft가입력과같음을프로그램으로확인했다. 운영검토단계채택없음. 지연/실패가늘어나는추가호출을품질보장처럼연결하지않는다. condition-edit-plan/review 문서에사전기준과결과를기록했다.

R2누적596작업/679HTTP,자동계측갱신. 코드/전체회귀추가없고최신73유지. 서버/계정/키/503/프론트/not_requested보존. 다음은기존독립관계검토실패이력을대조한뒤,해설에서새로생긴조건의원문근거를직접검토하는경로를실제와정상대조로검증한다. 목표미완료.


### 2026-12-04 R2-B236: 원문근거 참조 검토도 실제 추가조건을 놓침

직전 B235는 국소검토기가실제오류를놓친증거를얻은진전이었다. 기존B180 source-fidelity/fidelityEvidenceReferences를그대로사용해실제오류문단c1·조건만제거한c2·정상합성c3·일부러조건을뒤집은c4를검토했다. 오류위치는담당AI가선택했으므로자동후보검출시험이아니다.

2모델/4HTTP. 3.5는구조통과했지만c1을consistent로놓쳤다. c2/c3일치와c4역전은예상대로였다. c2이유에서c1과동일하다고하여후보별독립판단지침도완벽히준수하지않았다. 3.1은제공자실패로평가불가. 3/4를일반정확도로주장하지않고자동품질게이트에채택하지않는다. sourceId와복원된인용은위치연결만보장하고의미일치를인증하지않는다는한계가실자료로재확인됐다. condition-evidence-plan/review에기록.

R2누적598작업/683HTTP. 자동사용량갱신,코드변경/전체회귀추가없음,최신73유지. 서버/계정/키/503/프론트/not_requested보존. 같은오류에지침·검토를반복추가하는경로는여기서멈추고대표실자료의전체해설/의견결과에서누락·귀속·불필요재진술을다시우선순위화한다. 전체목표는유지하며미완료.


### 2026-12-04: 의견 해석 결과의 명시적 HTTP 연결

직전 B236은 근거참조검토의실제오류누락을확인한진전이었다. 실제서비스경로점검에서analyzePerspectives가내부메서드에만있어연구의qualification보존결과를업로드API로받을수없음을확인했다. UploadReader에명시적perspectives모드를추가하고ActiveReader가큐등록시선택한Gemini를캡처한다. AnalysisService는본문+댓글텍스트를맥락으로전달하고외부근거/이미지는수집하지않는다. 결과는원문본문·댓글·context·관점·commentInterpretations·토큰·not_requested를반환한다. 빈댓글은AI호출없이no_comments/빈배열/0토큰,영역감지여부별도보존.

기존reader/narrative/프론트는변경하지않고자동승격하지않는다. 단일댓글복수입장/의미해석품질의알려진한계는그대로이며opt-in비교경로다. 새통합테스트2개에서실제gzip업로드·비동기처리·결과조회·단서/빈이유/작성자보존·모드간snapshot충돌·외부/이미지호출없음·빈댓글AI호출없음을가짜Gemini로검증했다. 실제제공자/브라우저완성품질검증이아니다.

전체회귀74:324개/316통과/8생략/실패0/오류0및bootJar성공. API추가0,R2누적598작업/683HTTP유지. 서버재시작/계정/키/503/프론트변경없음. comment-perspective-contract.md에HTTP요청·결과·한계기록. 다음은대표실자료의해설과의견을같은스냅샷기준으로평가하고최종반환까지조건보존을추적한다. 목표미완료.


### 2026-12-04 R2-B237: 실제 의견 반환 연결 검증과 첫읽기 누락

직전 턴은명시적의견HTTP경로를연결한진전이었다. 이번에는B229의동일실제토론입력으로production-perspectives를다시호출했다.2HTTP/46.264초구조통과. 첫읽기target/position/reason/qualification을최종commentInterpretations와프로그램으로전부대조해동일함을확인했다. 댓글2개가정확히한번씩2그룹에배정됐고본문은배정되지않음. React19+와함수컴포넌트두규칙제안은보존.

그러나comment1의외부대안수용은첫읽기부터누락되어qualification이빈문자열이었다. B229에서는같은내용이단서로남았으므로변동도있다. 단순반환데이터손실은해결됐지만단일댓글입장압축의의미손실은남는다. 원문전체comments를API로함께반환하나이것을AI해석완성으로치지않는다. 과거B230복수입장연구를중복구현하지말고최종반환까지검증하는것이후속이다.

R2누적599작업/685HTTP. 자동계측갱신. 코드/새전체회귀없고최신74(316통과/8생략/실패0,bootJar성공)유지. 서버/계정/키/503/프론트/not_requested보존. 실제제공자메서드호출과가짜AI HTTP통합검사는서로다른증거이며전체실호출HTTP체인검증으로확대하지않음. perspectives-return-plan/review에기록. 목표미완료.


### 2026-12-04 R2-B238: 복수입장 최종묶기 보존과 과분할

직전B237은최종반환필드보존과첫읽기입장누락을분리한진전이었다. 이번에는기존B230실제토론의4입장을기존PositionClusterResearch/B101지침으로묶었다.1HTTP/15.030초구조통과. 모든입장의본문/이유/단서/참조가입력과정확히동일하고4개모두한번씩포함됨을프로그램으로확인했다.

그러나4대상각1그룹으로나뉘어같은댓글의외부대안수용과통합선호가떨어졌다. 대상별댓글수합은4지만고유댓글은2이며대상내disjoint와대상간중복은다르다. 사람수나표수로세지않는다. B230의전제표현한계도남고일부제안그룹제목은제안양태를생략했다. 누락방지의구조적가능성과실사용구성품질은구분하여운영기본경로에승격하지않았다. multiple-return-plan/review에대조및사용량기록.

R2누적600작업/686HTTP. 자동계측갱신,코드/전체회귀추가없고최신74유지. 서버/계정/키/503/프론트/not_requested보존. 다음은기존고정대상·의견쌍연구와대조하여과분할없이완결된관점을보여주는반환을검증한다. 목표미완료.


### 2026-12-04 R2-B239: 대상정리 개선, 후속관점묶기 제공자실패

직전B238은입장보존과4대상과분할을확인한진전이었다. 기존B115 PositionTargetResearch와B116 FixedTargetGroupsResearch·지침을변경없이재사용했다. 대상정리는1HTTP성공으로4→3대상,같은댓글의외부대안수용과통합선호를같은비교대상으로모았고두규칙제안은별도유지했다.4입장본문/조건/이유/참조가원본과정확히동일함을검사했다.

이계획을targetPlan으로넘긴후속관점묶기는2HTTP제공자실패로결과없다. 대상정리성공을관점분류완료나게이지품질로확대하지않는다. 알려진첫읽기의전제표현한계도남는다. target-alignment-plan/review문서에사전기준·실제관측·실패·사용량기록.

R2누적602작업/689HTTP. 코드변경/새전체회귀없고최신74유지. 서버/계정/키/503/프론트/not_requested보존. 다음은미완료고정대상묶기를검증하고병존관점·집계중복·제안양태를확인한다. 목표미완료이며API실패만으로막힘상태로보지않는다.


### 2026-12-04 R2-B240: 고정대상 묶기 완료와 전체 중복 집계

직전B239는대상정리개선과후속503실패를분리한진전이었다. 종료확인후동일미완료입력만새작업B240으로호출,1HTTP/15.525초구조통과.3대상고정·4입장필드전체불변. 첫대상에서동일댓글의대안수용과통합선호를2그룹으로보존하여commentGroupsDisjoint=false다. 다른댓글의두규칙제안은각대상에서필요/버전조건보존. 제목장황함과초기전제표현오류는남고단순배타적찬반게이지로는부적합하다. fixed-return-review에기록.

전체집계가없어대상별댓글수를더할위험을줄이도록연구 PositionClusterResearch.summary를추가했다. 두묶기계약성공후group-counts.json에입장/전체고유댓글/대상/그룹/소속횟수/중복댓글ID를자동저장한다. 사람수아님을명시. 동일댓글의대상내·대상간중복을함께검증하는회귀와중복입장거절·빈결과검사를추가했다. 이번실호출은수정전이므로B240의추가파일자동출력검증으로확대하지않고새코드는회귀검증으로구별한다.

전체회귀75:325개/317통과/8생략/실패0/오류0,bootJar성공. 첫Gradle자동승인검토가시간초과되어프로세스미시작확인후허용된1회재시도로완료. R2누적603작업/690HTTP. 서버/계정/키/503/프론트/not_requested보존. 다음은서로배타적이지않은관점의표현을원문중심으로검증하고,반환계약의원문참조해결까지점검한다. 목표미완료.


### 2026-12-04 R2: 복수 입장 원문 연결 기록과 오프라인 검증

B230 실제 요청의 blocks/segments와 B240 고정대상 묶기 결과를 대조했다. 두 댓글의 네 입장에 있는 입장/이유 참조가 모두 해당 댓글 원문으로 복원된다. 현재 분할기로 옛 참조를 다시 만들지 않았다. 로컬 r2-b240-source-link-audit.json에 복원 구절·전체 댓글을 남겼다. 추가 API 호출 없음, R2 누적603작업/690HTTP 유지. 기존 조건의 전제화 등 의미 오류는 해결된 것으로 보지 않는다.

연구 comment-positions 성공 시 -position-source-links.json 자동 저장을 추가했다. 호출에 사용한 GeminiQuoteReferences에서 소유자 포함 키, 정확한 구절, 댓글 전문, 선택자, 입장 인덱스를 복원한다. 해석 결과/운영 API는 변경하지 않는다. 로컬 전문 포함 자료는 PPT 집계 CSV에 넣지 않으며 semanticQuality=not_scored다. 동일 s1의 댓글별 분리, 복수 참조, 빈 이유, 외부/없는 참조 거절, 직렬화 왕복, 입력 불변 회귀를 추가했다. 초기 테스트 컴파일에서 Java 버전 미지원 getFirst를 get(0)으로 고친 후 전체 회귀76:326개/318통과/8생략/실패0/오류0, bootJar 성공.

서버/계정/키/503/프론트/not_requested 보존. 다음은 복원 원문과 해석을 함께 검토하여 첫 읽기에서 병존 입장·조건이 빠지는 문제를 줄인다. 목표 미완료.


### 2026-12-04 R2-B241: 명제·태도 중간표현의 실원문 재검증

직전 원문 연결 기록/오프라인 검증은 진전이었다. 이번에는 B188 기존 계약·지침을 변경 없이 B230 React/Python 전체 입력에 적용했다. 무료existing·3.5-lite,2작업3HTTP, R2누적605작업/693HTTP. React는HTTP200이나인용backtick/공백변경으로QUOTE_MISMATCH거절. 거절 응답 진단에서도 외부대안수용을누락하고통합선호만남겼다. Python은503후200/구조통과. 안전조건/두선택지/컴파일러불가/문서대안조건과경고생략반대극성은보존했으나best-effort중첩불명료,실행위험이유·시점질문누락,두결과영어출력으로한국어지침불이행. 중간표현은전체해설/의견이유를대체못하며운영미채택. proposition-transfer-plan/review에사전기준·사용량·실제한계기록. HTTP성공과구조실패를분리집계했다.

코드변경/전체회귀추가없고최신76유지. 서버/계정/키/503/프론트/not_requested보존. 다음은기존coverage연구의누락탐지한계를재검토하여원문연결된복수입장의보존을개선한다. 목표미완료.


### 2026-12-04 R2-B242: 구절 대조표의 동일원문 비교

직전B241실제중간표현실패는진전이었다. 기존coverage의허위represented반례(B07~09/B145)를먼저확인했다. B99읽기지침·React전체원문·3.5-lite·무료existing·줄경계참조를고정하여기본/compactCoverage2작업2HTTP구조통과. 두팔모두positionRows/qualificationReferences미사용. 기본은대안수용·통합선호둘다보존하나선호를해야함으로강화하고배경대안목록을명시이유로귀속. coverage는이두오류없고버전/SFC/두규칙내용보존,다만두규칙을한입장으로묶고다른사용자선호추측부연누락. 구절별represented연결내용을직접대조했다.

선택5기준담당AI수동평가:기본3보존/2변경,coverage5보존. 전체정확도나모델순위아님. semantic-review-b242와별도semantic-metrics-b242 CSV에실제해시/토큰연결검증완료. 새source-links자동파일도실호출2건에서생성확인(4입장9참조/3입장4참조);참조개수는품질아님. coverage-transfer-plan/review에비용·한계기록. R2누적607작업/695HTTP.

운영미채택,코드변경/전체회귀추가없음,최신76유지. 서버/계정/키/503/프론트/not_requested보존. 다음은이후보를수정없이Python실제정책토론으로전이하여이유·조건·양태·발언자보존을검증한다. 목표미완료.


### 2026-12-04 R2-B243: 정책 토론에서 coverage의 관계 보존 한계

직전B242는같은실제원문에서양태/이유귀속개선증거를얻은진전이었다. 지침변경없이Python실제3댓글(B230)에서같은기본/coverage비교를실행했다. 무료existing·3.5-lite,2작업3HTTP(기본200,coverage503→200),둘다구조통과. 기본은3.3/3.7이력과3.10/최소두릴리스질문수량을누락,coverage는복원했다. 두방식모두안전하지않을때문서대안허용을경우에한함으로강화했다. coverage는best-effort의명시적호환성이유를별도explanation으로분리해해당입장reason이비었다. 내용증가가관계정확성/게이지읽기완성을뜻하지않는다.

사전선택8기준수동검토는양쪽6보존/2변경이나실패항목다름. semantic-review-b243 및semantic-metrics-b243 CSV에해시·사용량연결검증완료. policy-coverage-plan/review에기록. 기본입력2733/출력905/추론3856,coverage성공시3033/2578/5220;503사용량미보고를0으로계산하지않음. R2누적609작업/698HTTP.

운영미채택,코드변경/전체회귀추가없고최신76유지. 서버/계정/키/503/프론트/not_requested보존. 다음은후속관점묶기에서explanation을독립투표로세지않고주장-이유관계를유지하는기존계약을대조한다. 키워드후처리로원문조건을추정하지않는다. 목표미완료.


### 2026-12-04 R2-B244: 설명·질문의 관점 묶기와 역할 집계

직전B243는내용보존증가와관계/조건오류잔존을확인한진전이었다. B243coverage의10항목을수정없이기존B101묶기에전달했다. 무료existing3.5-lite1HTTP/17.249초구조통과.10항목필드전체불변,8대상10그룹/고유3댓글. 질문2는질문제목유지,설명2도별도대상으로남음. best-effort와호환성이유를다시연결하지못해운영미채택. 그룹명에서매크로불가시강한권장도상세보다축소됨. policy-grouping-plan/review기록.

연구 PositionClusterResearch.summary에entryKindCounts,isVoteCount=false,kindClassificationBasis=model_interpretation_not_verified추가. 기존합계보존,없는kind는unclassified. 질문/설명을누락시키거나사람수/투표수로추정하지않음. 5역할/동일댓글중복/입력불변회귀추가. 전체회귀77:327개/319통과/8생략/실패0/오류0,bootJar성공. B244는수정전실행이므로새필드실호출검증아님. R2누적610작업/699HTTP.

서버/계정/키/503/프론트/not_requested보존. 다음은초기읽기에서명시된이유와설명관계를보존하는기존relation계약의실패/성공을대조하고완성읽기와연결한다. 목표미완료.


### 2026-12-04 R2-B245: 명시적 이유 관계 계약과 원문 연결

직전B244는후속묶기의과분할/이유연결실패확인과역할집계보완의진전이었다. 기존ReadingRelationsResearch의enum에는reason이없어명시이유연구와형식이맞지않음을확인했다. 연구공유KINDS에reason추가,anchor스키마도같은목록참조. left주장/right명시이유의지침을기존범위참조지침에추가했으며실제인과확인이아님을명시했다. 같은댓글내두범위정확복원/미지원검증판정종류거절테스트추가. 전체회귀78:328개/320통과/8생략/실패0/오류0,bootJar성공후실호출.

무료existing3.5-lite2작업2HTTP구조통과. Python전체3댓글에서best-effort비의무→임의코드/호환성/segfault위험reason1개정확원문연결. 합성양성선호→낮근무이유1개,무관병렬문장무연결. Python기타조건/인용관계누락으로전체관계품질완료아님. 아직최종해설이나입장읽기에전달하지않아최종답변개선주장불가. reason-relations-plan/review기록,사용량자동저장. R2누적612작업/701HTTP.

운영서버/계정/키/503/프론트/not_requested보존. 다음은기존narrative전용relationGuidance경로를확인해comment-positions에도원문관계안내를선택전달하고완성답변대조한다. 원문과미검증AI관계를구별하며최종의미검증을대체하지않는다. 목표미완료.


### 2026-12-04 R2-B246: 원문 이유 안내를 완성 입장 읽기에 전달

직전B245는명시이유관계추출에성공한진전이었다. 기존relationGuidance검증/전달경로를comment-positions연구에도허용했다. 원문인용검증은공유,운영경로미변경. 전체회귀79:328개/320통과/8생략/실패0/오류0,bootJar성공후실호출.

무료existing3.5-lite동일Python입력·coverage고정기본/안내2작업3HTTP둘다구조통과. 저장요청에서원문blocks동일,기본relationGuidance없음/후보1개확인. 둘다best-effort입장의reason에호환성/segfault이유를연결했으므로안내효과단정불가. 후보는기본이놓친최소두릴리스질문까지보존했으나강한권장/문서대안합친항목의qualification을안전하지않은경우에한함으로좁혔다. 기본도선택적경고전체의안전조건범위가모호함. relation-guidance-plan/review기록. R2누적614작업/704HTTP.

운영서버/계정/키/503/프론트/not_requested보존. 다음은같은기준의반복비교로후보안정성을확인하되조건강도오류를실패로유지하고운영승격하지않는다. 목표미완료.


### 2026-12-04 R2-B247: 이유 안내 반복 결과와 요청 순서 변동 발견

직전B246은최종입장에이유안내전달/한계검증의진전이었다. 설정동일후보→기본순서로2작업반복,둘다구조통과. 후보는이유연결유지하나최소두릴리스질문재누락/안전하지않은경우에한함강화반복. 기본은이유/질문보존및문서대안조건비배타성유지. 단회결과변동을모델품질개선으로주장하지않으며후보기본채택안함.

B246/B247실제요청대조에서payload JSON을파싱한값과systemInstruction은동일하나contents의객체키직렬화순서와coverage schema required순서가달랐다. 동일바이트요청반복아님을reason-repeat-review에명시. 다음은연구요청객체키/required순서를고정하고문단등일반배열은그대로유지하여재현성확인. 운영호출변경범위와구분한다.

R2누적616작업/706HTTP. 코드변경/전체회귀추가없음,최신79유지. 서버/계정/키/503/프론트/not_requested보존. 목표미완료.


### 2026-12-04 연구 요청 순서 고정 및 저장 요청 재현 검증

직전B247은후보불안정성과요청직렬화변동을확인한진전이었다. ResearchRequestOrder를추가해직접연구요청의객체키/스키마required목록을정렬한다. contents의JSON데이터도동일처리하며일반배열/enum/문단순서/텍스트공백보존. 원장requestOrderingVersion=research-stable-v1기록. 운영production경로는실제별도요청이므로버전표시안함.

키순서가다른입력의동일바이트/멱등성/원문보존/배열차이유지2회귀추가. 전체회귀80:330개/322통과/8생략/실패0/오류0,bootJar성공. 실제컴파일된helper로저장B246/B247기본/후보요청두쌍오프라인처리하여각각동일바이트확인. 원본파일덮어쓰기없음. 추가API호출0,R2누적616작업/706HTTP유지. request-order-review기록.

운영서버/계정/키/503/프론트/not_requested보존. 정렬이품질개선이나결정적답변을보장하지않음. 다음은고정된요청으로조건/이유보존의변동을측정하고지속실패후보를기본으로승격하지않는다. 목표미완료.


### 2026-12-04 R2-B248: 동일바이트 요청의 원문 보존 변동

직전요청정렬수정은원문보존/실제저장요청동일화검증의진전이었다. 고정정렬기본coverage를Python실제3댓글에2회실행,무료existing3.5-lite2HTTP둘다구조통과. 실제요청바이트/SHA256동일확인. 두응답모두best-effort명시이유연결하나1회는버전이력/추가대기질문축소,2회는이력보존/추가대기질문누락및문서대안only-if강화. 동일바이트에서도의미보존불안정확인. 후보운영승격없음,이세부후보반복은중단하고전체본문해설실사용검증으로복귀한다. stable-repeat-plan/review기록.

연구metrics의허용목록에requestOrderingVersion추가해CSV에서전후직렬화를구별한다. 기존자료는null,새자료는research-stable-v1;비밀정보제외회귀유지. 전체회귀81:330개/322통과/8생략/실패0/오류0,bootJar성공. 저장원장으로metrics재생성(API추가0). R2누적618작업/708HTTP. 서버/계정/키/503/프론트/not_requested보존. 목표미완료.


### 2026-12-04 R2-B249: 사용자 원래 기사로 운영 해설 경로 복귀

직전B248은동일바이트에서도의미보존불안정이남음을확인한진전이었다. 실제GeminiNarrativeReader경로에사용자Naver1274787저장16원문전체를전달했다. 무료existing3.5-lite3HTTP(503→200→구조수정200),43.545초최종구조통과.16원문순서/연결모두보존,3의미단위로묶었으나단위마다긴한문단이다. 주요금액/종목/정책기간/직접취득조건/발언자보존,총집계의2일까지누락,밸류업배경추정을단정화하고든든하게추가강조. 선택9기준7보존2변경이며전체정확도아님. semantic-review/semantic-metrics-b249와narrative-return-plan/review기록.

진행이벤트에서최초생성후구조수정이있음을확인했다. 현재연구운영경로는최종결과/초기요청만저장하므로이내용오류가최초생성인지수정중발생인지판별불가. 다음은지침을더붙이기전에운영해설의선택적연구관측으로초안/수정요청/최종결과를비교할수있게하여원인을분리한다. 개인키/서명등원시응답노출금지.

코드변경/새전체회귀없음,최신81유지. R2누적619작업/711HTTP. 서버/계정/키/503/프론트/not_requested보존. 전체웹추출/DOM/외부사실확인성공으로확대하지않음. 목표미완료.


### 2026-12-04 R2-B250: 운영 해설 초안/수정 관측과 오류 단계 분리

직전B249는운영해설의기준일누락/추정단정화및구조수정존재를확인한진전이었다. GeminiNarrativeReader에기본no-op observer추가,연구에서만initial/repair request/output·첫검증실패위치·final-units저장. API키/원시응답/추론/서명미저장. 관측노드변조가실제요청/답변을바꾸지않고503+구조수정usage/정상단위보존을기존회귀에추가검증. 추론/서명을가짜서버응답에넣어제외확인. 전체회귀83:330개/322통과/8생략/실패0/오류0,bootJar성공(82도동일통과후개인정보제외검증보강).

사용자저장Naver원문16개무료existing3.5-lite2HTTP/23.027초통과. 초안section-3전망을뒤단위3에연결해단위1NARRATIVE_MISSING_REFERENCE발생,수정은단위1/3만교정. 단위2제목/문단불변검사. 총집계2일까지누락/단위2평가단정화는초안부터존재하고최종에도남음. 내용오류가구조수정때처음생겼다고볼수없음. 단위내2/2/3문단으로나뉘었으나품질완료아님. narrative-observation-plan/review기록.

R2누적620작업/713HTTP. 서버재시작/계정/키/503/프론트/not_requested변경없음. 다음은기존시간/수치/양태보존검토를확인해초기해설의집계일/평가귀속누락을수정한다. 구조검증완화나특정기사키워드주입없음. 목표미완료.


### 2026-12-04 R2-B251: 기존 숫자 검토 재사용과 수정의 새 누락

직전B250은내용오류가초안부터있음을관측한진전이었다. 기존ReadingUnitAudit/LiteralReviewResearch/prompt-q21을수정없이B250최종해설과집계일만수동복원한대조본에적용했다. 전체원문/해설유지,무료existing3.5-lite2작업2HTTP구조통과. 누락본2일missing탐지/한구절교체하나기존올해를삭제하여누적집계기간보존실패. 복원본수정없음. 둘다반올림80조/정확금액과다른단위기간을불필요삽입하지않았으나covered_elsewhere분류정확성한계존재. 누락본6문단/모든제목·참조불변검사. literal-return-plan/review기록.

코드변경/새전체회귀없음,최신83유지. R2누적622작업/715HTTP. 운영자동수정미채택. 다음은수정전후시간표현의추가/손실을기존temporal추출기로연구관측해새누락을드러내고,차이만으로의미오류판정하거나자동원복하지않는다. 서버/계정/키/503/프론트/not_requested보존. 목표미완료.


### 2026-12-04 수정 전후 시간 표현 자동 관측

B251 새 누락을 추적하기 위해 연구용 NarrativeTemporalDiffResearch와 러너 네 수정 경로의 temporal-edit-diff 저장을 추가했다. 기존 temporal 추출기로 문단별 삭제/추가·sourceIds 기록, 다른 문단의 동일 표현으로 손실을 숨기지 않음. 의미 오류 판정/자동 원복/운영 해설 변경 아님. 저장 B251 실제 초안과 수정 결과를 컴파일된 helper로 사후 비교: 누락본 7문단 중 1문단 올해 삭제/2일 추가, 복원 대조본 변화0. 첫 재현은 main classpath 누락으로 실패 후 경로 보완하여 성공. narrative-temporal-edit-observation-2026-12-04.md 참조.

전체 회귀84:332개/324통과/8생략/실패0/오류0,bootJar 성공. API 추가0,R2 누적622작업/715HTTP 유지. 서버/계정/키/503/프론트/not_requested 보존. 다음은 기간·평가 귀속 수정 품질을 새 손실까지 포함해 비교한다. 목표 미완료.


### 2026-12-04 R2-B252: 보존 지침 강화 후보 실패

직전 시간 차이 관측은 실제 새 누락을 드러낸 진전이었다. q21에 일반적 대상/기간/조건/부정/귀속 보존 및 날짜 역할 검사 지침 추가, 기사 고유 정답 주입 없이 B251 누락/복원본과 기존 합성 기술 대조본 비교. 무료 existing 3.5-lite 3작업4HTTP: 누락본1HTTP10.616초 구조통과하나 올해삭제/2일추가 그대로, 복원본1HTTP7.761초 수정0, 기술대조본503두번4.247초 품질평가불가. 성공본 제목/sourceIds 불변, 누락본1/7문단변경,복원본불변 확인. 후보 운영 미채택. literal-preservation-comparison-2026-12-04.md 및 r2-b252-comparison.json 기록.

지침 강조만으로 새 누락 해결 안 됨. 다음은 원문·수정 전후·실제 차이 신호를 함께 주어 관계 보존을 검토하는 방식 비교, 시간 문자열 일치만으로 의미 오류 단정하지 않음. R2누적625작업719HTTP. 이번 코드변경 없음,최신 전체회귀84 유지. 서버/계정/키/503/프론트/not_requested 보존. 목표 미완료.


### 2026-12-04 R2-B253: 수정 전후 신호의 제한적 복구 효과

직전B252는 일반 지침 강화만으로 수정 손실이 해결되지 않음을 확인한 진전이었다. NarrativeEditResearch.input에 optional beforeEditDraft 추가, 이전 초안 원문 연결 검증/계산된 temporalEditChanges 전달/입력 불변/정렬 불일치 거부. 전체회귀85:333개325통과8생략실패0오류0,bootJar성공.

B252 잘못된 현재 초안을 공통 입력으로 원문+현재초안 기본 vs 이전초안+변경관측 후보 비교. 무료 existing3.5-lite2HTTP:기본16.121초수정0,후보10.456초수정3. 후보 올해 들어 이날까지 복원 성공,두조건모두 section-10 평가 귀속 단정화 유지. 후보 지난/괄호설명/앞서 추가로불필요한변경과연결어색함남음. 제목/sourceIds불변,후보3/7문단변경. 선택2기준기본0후보1보존,일반정확도아님. 단일기사/확률변동/복합입력변경 한계 명시,운영채택없음. edit-history-comparison및semantic-review-b253/semantic-metrics-b253기록.

R2누적627작업721HTTP. 서버/계정/키/503/프론트/not_requested보존. 다음은기존원문관계검토경로를확인해평가·추정·조건귀속도보존하도록개선한다. 목표미완료.


### 2026-12-04 R2-B254: 원문별 전수 판정의 의미 오류 미탐지

직전B253은수정이력으로기간복원가능하나평가단정화잔존확인한진전. 기존SourceReviewReferences/q23무수정재사용, B253수정기사전체와정확한합성기술대조본비교. 무료existing3.5-lite2HTTP:기사18.300초/기술17.767초둘다구조통과. 기사16·기술6원문모두faithful/edits0,전체draft입력동일확인. 기사section-10평가받는다→했어요단정화를faithful로오판,기술원인후보/미정/우회방법보존. source-review-return및semantic-review-b254/semantic-metrics-b254기록.

전수행/참조유효성은의미검증증거아님. 후보운영승격없음. 다음은기존ClaimFrame/관계추출경로확인후원문/해설의발언귀속·확실성구절을각각추출해비교하는방식검토,알수없는주체추론금지. 코드변경없음/최신전체회귀85유지. R2누적629작업723HTTP. 서버/계정/키/503/프론트/not_requested보존. 목표미완료.


### 2026-12-04 R2-B255: 관계 차이 추출 후에도 충실 판정하는 문제

직전B254는원문별전수검토미탐지확인한진전. ClaimFrame/SourceFidelity기존경로확인후 source-fidelity relationReview+quotedEvidence 재사용. 기사7문단/합성기술3문단전체검토,개별오류위치주입없음. 첫 maxOutput20000설정이허용16000초과로호출전실패,terminal/원장행없음확인후수정재실행.

무료existing3.5-lite2HTTP:기사19.189초인용검증실패,기술8.506초통과3consistent. 기사 section-10 원문relation평가받는다/해설relation역할을했다차이를추출했는데도consistent판정. 오프라인전수인용대조는원문2/해설3불일치확인(quote-audit.json). 실패응답진단을validated품질통계에포함안함. 기술후보/미확정/미정/우회방법보존은수동확인부합. relation-fidelity-return문서기록.

관계추출만으로판정엄격성보장안됨. 다음은포괄적consistent와별도로서술방식/귀속차이를반환하는검토를설계하고자연스러운동등표현대조검증,인용은기존FidelityEvidenceReferences확인. 운영채택없음. R2누적631작업725HTTP,코드변경없음/최신전체회귀85. 서버/계정/키/503/프론트/not_requested보존. 목표미완료.


### 2026-12-04 R2-B256: 별도 확실성 비교 구현 및 출력 한도

직전B255는관계차이를추출해도consistent로통과시키는문제확인한진전. 연구FidelityCommitmentResearch추가/runner commitmentReview선택옵션,각원문주장·서술방식·변화관측을전체판정과분리. 소유sourceId/전체참조검토/입력불변/모순판정그대로관측2회귀. 전체86:335개327통과8생략실패0오류0,bootJar성공. 기존FidelityEvidenceReferences재사용으로인용복사제거.

무료existing3.5-lite2HTTP. 기사34.982초MAX_TOKENS미완성(입력2265가시출력4685추론11300총18250),부분응답품질판정안함. 기술18.955초통과3해설6원문preserved/consistent,정확한합성대조와부합. commitment-comparison문서기록. 다음은같은기사전체유지하고중복관계목록제거해출력부담줄인구성비교. R2누적633작업727HTTP. 운영채택없음/서버계정키503프론트not_requested보존. 목표미완료.


### 2026-12-04 R2-B257: 출력 완성 회복, 의미 미탐지 지속

직전B256은별도확실성관측구현과출력한도확인의진전. 동일기사16원문7해설/기술6원문3해설유지하고중복관계목록제거. 무료existing3.5-lite2HTTP둘다STOP/fidelity_validated:기사27.409초/기술8.227초. 기사입력2101가시2792추론8277(이전2265/4685/11300MAX_TOKENS),기술779/529/3041. 단회비교이며일반절감률아님.

기사section-10평가받는다고함 vs역할했다고함기술해놓고preserved/consistent여전. 기술정확대조오탐없음. 출력안정성관측과의미검토실패분리,compact-commitment-comparison및semantic-review/semantic-metrics-b257기록(검토결과선택기준이며생성정확도와합산금지). 같은사후판정지침강화반복중단. 다음은생성전원문의평가/추정보존정보전달을기존계획/프레임경로에서점검,타기사대조포함. 코드변경없음/최신전체86. R2누적635작업729HTTP,운영승격없음/서버계정키503프론트not_requested보존. 목표미완료.


### 2026-12-04 R2-B258: 생성 전 프레임 보조의 혼합 효과

직전B257은사후판정미탐지지속/출력중복제거확인한진전. 기존q27프레임과원문기사16/TUI7일치검사후재사용. ClaimFrameResearch.guidance필요필드만복사·미검증표시·원문인용검증,runner semantic-groups optionalclaimFrameGuidance추가. sourceQuote중복/불필요평가주석제외/입력불변회귀. 전체87:336개328통과8생략실패0오류0,bootJar성공.

기사/TUI base/guided4작업5HTTP모두구조통과. 기사기본15.232초/후보22.691초(503→200),TUI12.349/7.408초. 기사후보평가귀속보존개선하나2일누락지속,연고점다음날을연고점날로변경. 기사선택4기준각2보존이나다른오류,우열단정금지. TUI후보^버전/양식예시구분개선,재현순서통합;선택3기준기본1후보3보존. 기사후보3긴문단/기본7,기술후보3/기본6. 운영경로아닌연구semantic-groups. 프레임재사용비용별도필요. frame-guided-generation/semantic-review-b258-article,tui및CSV기록.

R2누적639작업734HTTP. 운영채택없음. 다음은프레임의보존정보정확성확인후필수한정정보생성연결비교,타플랫폼대조유지. 서버계정키503프론트not_requested보존. 목표미완료.


### 2026-12-04 R2-B259: 원문 구절 관계의 필수정보 누락 확인

직전B258은생성전프레임의혼합효과확인한진전. 단계추적상q27프레임에2일/연고점다음날관계누락,시장평가추정존재. 전체원문도생성에전달됐으므로단독원인단정안함. stage-audit파일해시/경로기록. 기존reading-relations로동일문단내원문구절연결추출. 무료existing3.5-lite2HTTP:기사16.269초8관계인용검증통과하나section-4종료일/section-11사건시간관계미추출,평가/직접취득조건/정책기간포착. TUI11.828초응답후백틱제거된right.quote2곳불일치로실패,quote-audit기록.

source-qualifier-relations문서. 선택적관계목록은필수정보커버리지보장못함. 기존anchor는동일문단관계거부여서그대로대체안됨. 다음은원문별결정슬롯과동일문단한정구절참조지원검토,기호재작성줄이는참조전달비교. 코드변경없음/최신전체87. R2누적641작업736HTTP. 운영승격없음/서버계정키503프론트not_requested보존. 목표미완료.


### 2026-12-04 R2-B260: 원문별 슬롯과 동일 문단 참조 검증

직전B259는선택적관계의필수누락/기호복사실패확인한진전. SourceRelationCoverageResearch/runner optional추가,모든원문reason+relations필수,left소유권검사,동일원문관계허용,기존줄참조복원재사용. 전체88:337개329통과8생략실패0오류0,bootJar성공.

무료existing3.5-lite2HTTP둘다검증통과:기사22.016초16슬롯12관계,기술9.678초7슬롯5관계. 기사section-4단일스팬이라빈관계라고모델설명(실제프로그램은같은범위허용),section-11시간범위이유언급하나연고점다음날누락,section-10시간관계/평가이유언급만,직접취득조건포착. TUI입력/재조회/InitialValue조건포착,버전/양식예시없음판정. 인용복사오류없음이의미정확성아님. source-reviews사후추출에원문별이유보존,source-relation-coverage문서기록.

다음은문단/스크롤변경없이연구용구절참조를줄보다작은무손실단위로제공해참조해상도비교,원문공백기호/소유권검증유지. R2누적643작업738HTTP. 운영채택없음/서버계정키503프론트not_requested보존. 목표미완료.


### 2026-12-04 R2-B261: 무손실 어절 참조 구현

직전B260은범위슬롯과줄참조한계확인한진전. ReadingRelationReferences optionalwords추가/SourceRelationCoverage와runner relationWordSpans전달. Unicode공백경계오프셋으로원문문자그대로복원,/w로줄참조구분. 문단/스크롤/운영UI불변. 전체89:339개331통과8생략실패0오류0,bootJar성공.

B260입력/프롬프트/모델동일,참조해상도만변경. 기사16원문273참조,무료existing3.5-lite2HTTP. 기사8.132초검증실패:section-14rightsourceId에section-14/w14입력. 저장요청으로전수대조한reference-audit는unknown_source1곳. 실패응답기간설명은늘었으나실제선택은불완전/연고점다음날여전히미추출,성공주장안함. TUI12.003초5관계통과,버전범위/재조회조건/InitialValue등부분구절복원·기호유지. word-reference-relations문서.

다음sourceId알려진문단enum제한으로참조종류혼동방지,구절소유권/순서검사·의미검토유지. R2누적645작업740HTTP. 운영채택없음/서버계정키503프론트not_requested보존. 목표미완료.


### 2026-12-04 R2-B262: 원문 ID 제약과 시간 관계 포착

직전B261은어절참조구현/ID종류혼동확인한진전. SourceRelationCoverage스키마leftsourceId현재원문단일enum/right전체원문enum제한,사이트하드코딩없음. 전체90:340개332통과8생략실패0오류0,bootJar성공. 실제요청제약확인.

B261입력프롬프트모델동일2HTTP둘다통과:기사21.573초17관계/TUI11.143초4관계. 기사집계기간+2일출처/연고점다음날부터종료일까지/직접취득조건포착,평가받는다귀속여전히누락. 선택4기준3보존이며전체정확도아님,semantic-review/metrics-b262. TUI버전범위관계는B261과달리미추출,변동존재. source-id-enum-comparison기록.

다음기존relationGuidance로생성연결해실제해설의기간/사건순서보존및새오류대조. 추출성공만으로품질성공주장금지. R2누적647작업742HTTP. 운영채택없음/서버계정키503프론트not_requested보존. 목표미완료.


### 2026-12-04 R2-B263: 관계 보조의 생성 품질 회귀

직전B262는ID제약과시간관계포착의진전. 기존relationGuidance재사용하여기사/TUI각base/guided4작업5HTTP구조통과. 기사15.293/19.010초(후보2HTTP),TUI8.480/5.753초. 기사후보연고점다음날보존하나2일누락지속/종목별금액·82.3%누락/평가단정화. 선택6기준기본4후보2보존. 기본3긴문단후보7문단이지만정보누락상쇄못함. TUI각선택3기준1보존:기본양식예시실제화/후보정상데이터재현조건누락/둘다^버전손실. semantic-review/metrics-b263-article,tui및relation-guided-generation기록.

추출성공을생성품질성공으로확대금지. 프레임/관계운영승격없음. 동일경량모델보조구조추가실험정리,다음기존무료모델목록·비교결과점검후동일원문/동일조건모델비교로전환. 유료전환없음/수동원문대조유지. R2누적651작업747HTTP. 코드변경없음최신90/서버계정키503프론트not_requested보존. 목표미완료.

### 2026-12-04 R2-B264: 무료 모델 비교와 발표용 수집 점검

공식 가격표 https://aistudio.google.com/docs/pricing 에서 3.1 Flash-Lite와 3.6 Flash의 Standard 무료 입력·출력을 재확인했다. 확인된 무료 existing 프로젝트로 기사/TUI 두 원문을 3.5 Flash-Lite·3.1 Flash-Lite·3.6 Flash에 동일 지침/semantic-groups/HIGH/출력 한도 16000/최대 2회로 보냈다. relationGuidance는 모두 껐다. HIGH가 모델 간 동일 연산량을 뜻하지는 않는다.

6작업 10HTTP. 3.5는 기사 15.433초, TUI 7.483초에 구조 검증 통과. 3.1은 두 글 모두 503 두 번으로 실패(7.904/11.884초). 3.6은 기사 90초 클라이언트 시간 초과 후 503(총130.050초), TUI 503 두 번(5.063초). 실패 모델의 의미 품질은 미평가이며, 이번 표본으로 품질 순위를 정할 수 없다. 3.5의 보고된 토큰 합계는 입력 3786, 출력 1460, 추론 7323. 실패 호출의 미보고 사용량은 0으로 취급하지 않는다.

같은 이전 선택 기준으로 수동 대조: 기사 6기준 중5 보존이지만 집계 날짜/비교 기간 종료일 누락 지속. TUI 3기준 중1 보존: 정상 저장 데이터 재현 조건은 남았지만 ^버전 범위 제거, Version latest를 최신 브라우저 환경으로 해석했다. 전체 정확도나 서비스 적합성 점수가 아니다. semantic-review-b264-article/tui와 free-model-comparison-b264-2026-12-04.json에 기록했다.

연구 실행 때마다 ResearchMetrics가 모델/작업/HTTP 시도 CSV·JSON을 자동 갱신하는 것을 확인했다. 이번에는 CSV에 errorType/providerStatus/providerHttp/maximumHttpCalls도 추가했다. 원문·지침·요청 해시, 토큰, 처리 시간, HTTP 결과와 의미 품질 평가를 분리한다. 비밀키와 계정 식별자는 내보내지 않는다. metrics/models.csv는 조건이 섞인 누적 통계이며 순위표가 아니다. metrics/matched-b264.csv는 이번 동일 조건 작업 목록이다. 이 자동 수집은 연구 러너 범위이며 운영 서버 전체의 새 텔레메트리를 추가한 것은 아니다.

전체 회귀91: 340개 중332통과/8생략/실패0/오류0, bootJar 성공. 완료 계획 재실행으로 API 추가 호출 없이 CSV 재생성 확인. R2누적657작업757HTTP. 서버·계정·키·503 재시도·운영 모델·프론트·1단계 확인하지 않음 유지. 목표 미완료. 다음은 이용 가능한 모델의 출력 변동과 조건 보존을 분리해서 연구하며, 불응답 모델에 반복 호출만 늘리지 않는다.

### 2026-12-04: 실제 해설 경로의 날짜·버전 누락 진단

직전 B264는 무료 모델 접근성 비교와 수집 보완으로 진전했다. 이번에는 GeminiNarrativeReader의 구조 검증이 정보 누락을 검증하지 않는다는 점을 코드로 확인했다. NarrativeLiteralAudit를 추가하고 실제 해설 완료 후 observer에 literal-review를 전달한다. 각 원문 ID와 연결된 해설 문단들만 모아 시간 표현과 버전 형태 표기를 대조한다. 다른 원문에 연결된 문단에 같은 숫자가 있어도 누락을 숨기지 않는다. 여러 해설 문단으로 나눈 설명과 Markdown/공백 차이는 허용한다.

이 결과는 missing_literal_candidates_not_semantic_verdict로 명시한다. 문구 동등성은 의미 동등성이 아니므로 자동 거부·자동 수정·UI 경고로 승격하지 않았다. 기본 observer는 기존처럼 no-op이고, 연구 productionNarrative 실행에는 진단 파일이 자동 저장된다. 시간 표기는 기존 좁은 추출기를 재사용한다. 날짜 범위의 동의 표현도 후보로 잡힐 수 있고, 숫자가 같은 사건순서 변경·평가 단정화·조건 관계는 검출하지 못한다. 버전 형태의 소수도 후보가 될 수 있어 kind를 version_like로 기록한다.

B264 실제 기사/TUI 원문과 생성 응답을 비밀정보 없는 회귀 fixture로 보존했다. 기사 section-4의 2일 누락, 기술 글 ^18.2.0/^3.2.2 범위 손실을 API 호출 없이 검출하는 테스트를 추가했다. 숫자를 유지한 다음날→당일 오류는 이 검사에서 검출되지 않는 한계도 테스트로 남겼다. 기존 observer 이벤트 테스트는 새 이벤트를 반영했다.

전체 회귀92: 344개 중336통과/8생략/실패0/오류0, bootJar 성공. API 추가 호출 없음, R2누적657작업757HTTP 유지. 진단 추가가 답변 품질 개선의 완료를 뜻하지 않는다. 다음은 이 진단을 조건 보존 수정 후보의 입력으로 활용하되, 수정 전후 새 누락과 원문 의미를 대조해 효과를 검증해야 한다. 계정·키·서버 재시작·모델 전환·503 재시도·외부 검증 단계·프론트 변경 없음. 목표 미완료.

### 2026-12-04 R2-B265: 누락 진단을 이용한 수정의 대조 실험

직전 작업은 실제 해설 경로 진단과 재현 테스트 추가로 진전했다. NarrativeEditResearch에 optional literalAuditReview를 연결했다. 전달값을 신뢰하는 대신 현재 원문과 초안에서 서버가 진단을 계산한다. 기존 숫자 힌트는 두 조건 모두 유지한다. 연구 입력만 변경했고 운영 자동 수정으로 승격하지 않았다. 전체 회귀93:345개 중337통과/8생략/실패0/오류0, bootJar 성공.

B264 기사/TUI 응답의 문단 텍스트는 그대로 두고, 비연속 원문 그룹을 기존 수정 계약에 넣기 위해 하나의 편집 범위로 평탄화했다. 같은 원문·초안·지침·모델에서 진단 유무를 비교했다. 무료 existing 3.5 Flash-Lite HIGH, 4작업5HTTP 모두 수정 계약 통과. 기사 기본21.375초(2HTTP)/진단10.571초(1HTTP), TUI기본7.201초/진단10.045초. 재시도 차이가 있어 속도 우위로 해석하지 않는다.

기사 양쪽 모두 2일/올해 들어 이날까지와 종가 기준/비교 기간 종료를 복원했다. 기존 올해·다음날·평가 귀속·금액·비율·직접취득 조건은 유지했다. 기본4수정(약어/밸류업 풀이 보충 포함), 진단2수정. TUI 양쪽 모두 ^18.2.0/^3.2.2를 복원했지만 Version latest를 최신 브라우저 환경으로 해석한 기존 오류는 그대로 남았다. 선택 기준 기사각6/6,TUI각2/3 보존이며 전체 정확도 아님. 수정 수가 적다는 사실만으로 품질 향상을 주장하지 않는다.

실제 요청 확인상 기사 진단에는 제목성 원문의 1월/2월까지와 다음 달도 포함됐다. 다른 원문에 연결된 해설에 이미 해당 정보가 있는 경우가 있어 단순 누락 확정으로 사용할 수 없다. 자동 차단하지 않은 이유가 재확인됐다. 숫자/표기 복원은 가능하나 의미·필드 관계 오류는 별도 과제다. 이번 표본에서는 추가 진단의 의미 품질 우위가 입증되지 않았다. literal-guided-edit-comparison-b265-2026-12-04.json, semantic-review/metrics-b265-article,tui에 원문/결과 해시와 판정을 기록했다.

R2누적661작업762HTTP, 토큰·시도·실패 자동 집계 갱신. 다음은 표기 누락과 달리 입력 필드의 의미를 다른 대상으로 옮기는 오류를 검토한다. 동일한 원문·초안을 여러 번 고쳐 성공한 것만 채택하지 말고 기존 대조 결과와 실패도 보존한다. 계정·키·503 재시도·운영 모델·서버·프론트·1단계 확인하지 않음 유지. 목표 미완료.

### 2026-12-04 R2-B266: 항목-값 대응 지침의 효과 미확인

직전 B265는 표기 복원과 의미 오류 잔존을 분리한 진전이다. 기존 NarrativeRevisionResearch 요청이 원문 전체/초안을 실제 전달하는지 확인했다. 같은 수정 계약에서 항목명과 값의 대응을 유지하고 모호한 대상을 추정하지 말라는 일반 지침을 추가해 비교했다. TUI의 B265 수정 결과를 사용해 버전 기호는 이미 복원된 상태로 시작했다. 실제 Browser는 예시만 있고 Version latest는 별도 항목인데, 초안은 최신 브라우저로 해석하는 오류가 남아 있다.

실제 문서 1개와 Browser: Safari 18을 명시한 합성 대조 1개에 기본/후보 지침을 각각 적용했다. 무료 existing 3.5 Flash-Lite HIGH, 4작업4HTTP 모두 구조 통과. 실제 기본4.800초/후보3.965초 모두 edits 빈 배열로 오류를 놓쳤다. 대조 기본4.251초 수정 없음; 후보11.075초는 무엇의 버전인지 명시하지 않았다는 문구만 삭제하고 Safari 18 및 Version latest 구분을 유지했다. 의미상 잘못된 대상을 교정한다는 가설은 이번 표본에서 지지되지 않았다. 원문 항목 줄과 새 지침이 실제 요청에 포함된 것도 확인했다.

field-binding-edit-comparison-b266-2026-12-04.json과 semantic-review/metrics-b266-actual,explicit-browser에 기록했다. 실제와 합성 대조의 품질 점수를 섞지 않는다. 지침 강화만으로 해결했다고 주장하거나 운영 프롬프트에 승격하지 않는다. 다음은 초안에 영향을 받기 전 원문만으로 항목 의미를 읽을 때도 같은 오류가 나는지 분리 검증할 필요가 있다. 코드 변경 없음, 최신 전체 회귀93 유지. R2누적665작업766HTTP, 자동 사용량 수집 갱신. 서버·계정·키·503·프론트·1단계/2단계 구분 유지, 목표 미완료.

### 2026-12-04 R2-B267/B268: 원문만 읽어도 발생하는 항목 의미 오류

직전 B266는 수정 지침 강화가 오류를 놓치는 근거를 확인한 진전이다. B267은 기존 초안 없이 원문 7조각만 제공했다. 실제 TUI/명시적 Safari 18 합성 대조 각1회, 무료 existing 3.5-lite HIGH, 2HTTP 구조 통과(7.535/7.630초). 둘 다 별도 Version latest를 최신 브라우저로 귀속했다. 오류는 초안 수정 단계에만 국한되지 않는다. 생성과 수정은 과업·프롬프트가 달라 초안 영향에 대한 인과 실험으로 과장하지 않는다.

B268은 같은 원문/설정에 항목명별 Markdown 목록으로 쓰라는 표현 지침만 추가했다. 2HTTP 구조 통과. 실제 글은 OS, 예시만 남은 Browser, Version latest를 올바르게 분리했지만 실제 목록 형식은 따르지 않았다. 대조는 여전히 최신 버전 Safari 18로 합쳤고, 재현 순서를 세 가지 방법이라고 표현하는 새 오류도 추가했다. 따라서 항목 표현 지침도 안정적인 해결책으로 확인되지 않았다. 버전 범위와 정상 저장 데이터 조건은 네 응답 모두 유지했다. selected requirement 평가는 실제/합성 대조를 분리했고, 소표본 전체 정확도로 쓰지 않는다.

source-only-field-comparison-b267-b268-2026-12-04.json, semantic-review/metrics-b267-b268-actual,explicit-browser에 기록. 운영 프롬프트/모델/UI 변경 없음. 코드 변경 없어 최신 전체 회귀93 유지. R2누적669작업770HTTP, 토큰 자동 수집 갱신. 다음에는 이 한 문서의 문구 조정을 반복하기보다 원문 관계(항목-값, 절차-대안, 조건-대상)를 포함하는 별도 평가 자료에서 일반화 여부를 확인해야 한다. 목표 미완료, 계정·키·503·단계 구분 보존.

### 2026-12-04 R2-B269: 다른 관계 유형으로 합성 진단 확장

직전 B267/B268는 초안 없는 최초 생성에서도 의미 오류가 생기는 근거를 확인한 진전이다. relationship-transfer-b269.json에 신청 안내, 기록 복구 절차, 주민 의견 글의 합성 원문과 9개 선택 기준을 호출 전에 저장했다. 모델 요청에는 원문만 전달하고 판정 기준/기존 초안은 제외했음을 저장 요청으로 확인했다. 실제 서비스 정확도 자료와 구분한다.

B267 기본/B268 항목 목록 후보를 각3건에 적용했다. 무료 existing 3.5-lite HIGH, 6작업6HTTP 모두 구조 통과. 신청 기본6.713초/후보8.984초, 절차5.709/5.588초, 의견6.806/5.901초. 신청 기한과 이용일·접수와 승인 구분, 서버 기록 유무에 따른 복구 대안·백업 보존 조건은 양쪽에서 보존됐다. 의견 기본은 시작했으면 한다는 희망을 시작해야 한다는 의무로 강화했고 후보는 희망을 유지했다. 신청 후보는 예시가 실제 의무 서류는 아님을 보존했으나 예시 이름(재직증명서/학생증)을 생략했다.

선택 기준 기본8/9·후보9/9는 전체 답변 정확도나 개선 입증이 아니다. 예시 이름 누락은 사후 추가 관찰로 별도 표기했다. 원문이 짧고 관계가 명시적인 합성 진단이어서 실제 문서보다 쉬울 수 있다. 기존 실제 기술 글 실패가 해결된 것으로 대체하지 않는다. relationship-transfer-b269-2026-12-04.json과 semantic-review/metrics-b269-application,procedure,discussion에 저장했다.

R2누적675작업776HTTP. 코드 변경 없이 평가 fixture/기록만 추가, 최신 전체 회귀93 유지. 후보 운영 채택 없음. 다음은 실제 다른 원문의 요청·희망·의무 강도 보존과 조건 관계를 검증할 필요가 있다. 계정·키·503 재시도·프론트·서버·1단계/2단계 구분 보존, 목표 미완료.

### 2026-12-04 R2-B270: 실제 문서의 내용 보존과 연결 오류 분리

직전 B269는 합성 관계 진단과 의무 강도 변경을 확인한 진전이다. 기존 수집 실제 GitHub 이슈286277(6원문), NASA Europa Clipper 2024발표문(19원문)을 B267/B268 지침으로 각각 생성했다. 처음 보는 holdout으로 주장하지 않는다. 8개 내용 기준을 relationship-real-b270-criteria.json에 사전 저장했다. 무료 existing3.5-lite HIGH, 4작업4HTTP.

GitHub 기본은9.596초 응답 후 section-5를 두 단위에 배정해 semanticOwnership 검증 실패. 해당 원문은 기대 동작 본문과 Actual Behavior 제목이 함께 있어 참조 중복의 맥락을 별도 기록했다. 검증을 임의로 완화하거나 원문ID를 삭제하지 않았다. 후보9.243초 구조 통과, 기대 동작 대안·실제 유실·파일 우회·환경 조건은 보존했지만 기대 동작 본문(section-5)을 설명하는 문단이 section-3/4만 참조했다. 소속ID 존재와 단위 전체 커버리지가 문단별 근거 정확성을 보장하지 않는 실제 사례다. 후보 목록도 줄바꿈 없이 표시돼 가독성 한계가 있다.

NASA 기본17.146초/후보17.206초 둘 다 구조 통과. 생명 지원 조건이라는 목표·조건부 거주 가능성·유기물 존재 가능성·2030/2031 계획의 선택 기준은 보존했다. 그러나 기본은 salty ocean을 짜낸 바다로 번역하고 EDT를 동부 표준시로 표현했다. 후보는 Caltech가 JPL을 관리한다는 관계를 Caltech가 이 임무를 관리한다로 옮겼다. 이들은 사전 선택 기준 밖의 추가 관찰로 기록했고 선택 기준 통과를 전체 정확도로 확대하지 않았다.

real-relationship-comparison-b270-2026-12-04.json, semantic-review/metrics-b270-github,nasa 저장. 구조 실패 응답도 보존하고 성공 분모 밖 오류를 숨기지 않는다. R2누적679작업780HTTP. 코드 변경 없어 최신 전체 회귀93 유지. 후보 운영 채택 없음. 다음에는 원문ID 포함 여부가 아니라 문단의 주장과 실제 근거 구절 간 연결을 다루는 Context Guard 경로를 점검해야 한다. 계정·키·503·운영 모델·서버·프론트·단계 구분 보존, 목표 미완료.

### 2026-12-04 R2-B271/B272: 비교 성공과 단독 검토 실패

직전 B270는 실제 의미·연결 오류를 확인한 진전이다. Context Guard는 원문끼리 연결하는 별도 후보이며 생성 해설 검토는 SourceFidelityResearch 경로임을 재확인했다. 기존 relationReview+quotedEvidence+fidelityEvidenceReferences를 재사용해 B270 GitHub/NASA 오류 해설과 최소 수정 대조본을 함께 검토했다. GitHub는 sourceIds에5만 추가, NASA는 Caltech가 관리하는 대상을 JPL로만 바꿨다. 평가 주석은 모델에 주지 않았다.

B271 무료 existing3.5-lite HIGH, 2작업3HTTP 모두 fidelity 구조 통과. GitHub 오류본 needs_review/대조 consistent, NASA 오류본 meaning_changed/대조 consistent로 구별했다. 이 성공만으로 자동 검증을 채택하지 않고 같은 지침에서 오류본 하나만 제공한 B272를 실행했다. 2작업4HTTP 중 GitHub는 consistent로 오류를 놓쳤고 NASA는 공급자 실패로 미평가다. 저장 요청 확인상 단독 GitHub에는 section-3/4만 제공됐으며 정답 근거 section-5는 없었다. 따라서 실제 단독 검토가 쌍 비교처럼 작동한다고 볼 수 없다.

source-link-review-b271-b272-2026-12-04.json, semantic-review/metrics-b271-b272에 기록했다. 이번 점수는 생성 답변 품질이 아니라 검토기의 오류 판별에 대한 제한적 평가다. 단독 조건의 대조본 판정은 unassessed, 공급자 실패는 의미 점수를 붙이지 않았다. Context Guard 연구 계약에도 이 구분과 자동 승인 금지의 근거를 보강했다. 코드 변경 없음/최신 전체 회귀93 유지, R2누적683작업787HTTP.

다음은 consistent 판정 하나에 의존하는 검토를 더 반복하기보다, 원문 근거가 없는 생성 주장과 충분하지 않은 연결을 독립적으로 드러내는 설계를 검토해야 한다. 기존 검토를 의미 인증으로 승격하지 않는다. 서버·계정·키·503·운영 모델·프론트·1단계/2단계 보존. 목표 미완료.

### 2026-12-04 R2-B273/B274: 문장 검토 분할의 실제 요청 검증

직전 B271/B272는 쌍 비교와 단독 검토의 차이를 확인한 진전이다. 기존 sentenceFidelity 기능으로 GitHub 오류본/정상 연결 대조본을 각각 독립 요청했다. B273 오류본은 consistent 오판, 대조는 공급자 실패. 실제 요청을 검사하니 Java BreakIterator가 한국어 문장 뒤 인라인 목록 기호가 있는 전체 해설을 한 구간으로 유지했다. 따라서 이 실행을 문장 분할 검토의 효과 평가로 주장할 수 없다.

연구용 SourceFidelityResearch.sentenceInput을 보완했다. 기존 경계에 한글 뒤 마침표/물음표/느낌표+공백 경계를 더하되, 백틱이 있는 텍스트에는 보완 규칙을 적용하지 않는다. 소수점·원문 공백·모든 문자·sourceIds는 보존한다. 원문이나 화면 문단/스크롤은 바꾸지 않는다. 실제 패턴 재현 테스트 포함 전체 회귀94:346개 중338통과/8생략/실패0/오류0, bootJar 성공.

B274 동일 입력/지침으로 재실행한 두 저장 요청은 실제 두 구간이며 재결합 해시와 원문 소유권이 일치한다. 그러나 두 작업 모두 공급자 오류로 실패해 의미 검토 품질은 미평가다. 두 구간이 곧 원자적 주장 분해인 것도 아니며 두 번째 구간에는 절차와 기대 동작이 함께 남는다. 추가 호출로 성공한 결과만 얻으려 반복하지 않았다. sentence-review-b273-b274-2026-12-04.json에 각 HTTP 실패와 구조 검증을 기록했다.

R2누적687작업794HTTP. 다음은 분할 적용 여부를 확인한 상태에서 근거 없는 기대 동작을 실제로 구별하는지 검증해야 하며, 단순 문장 수 증가를 품질 개선으로 취급하지 않는다. 운영 자동 승인/수정 없음. 서버·계정·키·503·프론트·단계 구분 유지. 목표 미완료.

### 2026-12-04 R2-B275: 실제 오류 주장 한 문장의 독립 검토

직전 B273/B274는 문장 검토 분할의 구현 문제와 실호출 미평가를 구분한 진전이다. 이번에는 기존 해설에서 원래 기대되는 동작은… 문장을 정확한 부분문자열로 수동 선택했다. sourceIds3/4만 연결한 오류본과5를 더한 대조본을 각각 독립 요청했다. 원문 자체는 변경하지 않았고 선택 구간의 시작/끝 오프셋도 기록했다. 이것은 자동 주장 추출 기능이 아니라 검토 범위에 대한 진단이다.

무료 existing3.5-lite HIGH, 2작업4HTTP. 오류본은503 뒤200으로6.050초, 검토 결과는 needs_review였다. Expected Behavior 제목만 있고 정상 접수/오류 안내라는 구체적 내용은 원문3/4에 없다는 이유를 정확히 설명했다. 대조본은503두 번으로9.085초 실패하여 오탐 여부는 미평가다. 긴 문단을 consistent로 오판했던 B272/B273와 다른 관찰이지만, 한 응답과 수동으로 고른 구간만으로 자동 검토 개선이나 안정성을 주장하지 않는다.

claim-scope-review-b275-2026-12-04.json, semantic-review/metrics-b275 저장. 판정은 생성 품질이 아닌 검토기 진단이며 실패도 사용량에 포함했다. 코드 변경 없음/최신 전체 회귀94 유지. R2누적689작업798HTTP. 다음은 해설의 모든 구간을 빠뜨리지 않으면서 검토 가능한 주장 범위로 나누는 방법과 정상 연결의 오탐을 확인해야 한다. 운영 자동 승인/수정 없음, 서버·계정·키·503·프론트·단계 구분 유지. 목표 미완료.

### 2026-12-04 R2-B276/B277: 해설 전체 무손실 구간 분할 구현

직전 B275는 수동으로 고른 주장에 대한 근거 누락 탐지를 확인한 진전이다. 연구 전용 ReviewPartitionResearch와 review-partition 러너 계약을 추가했다. AI에는 해설의 공백 경계 조각 ID/텍스트만 주고 각 구간 끝 ID를 선택하게 한다. 서버가 처음부터 마지막까지 암묵적으로 이어 자르므로 모든 문자와 sourceIds를 보존한다. 누락 끝, 역순/중복/없는 경계, 빠진 후보는 거절한다. 검토기용 투영과 원문 해설의 UTF-16 오프셋 매핑을 저장한다. 기존 원문·UI 문단 이동은 변경하지 않는다.

무손실/이모지/CRLF/소유권/잘못된 경계 테스트 포함 전체 회귀95:349개 중341통과/8생략/실패0/오류0, bootJar 성공. B276 실제 긴 해설을 자동6구간으로 분리(8.225초1HTTP), 기대 동작이 마지막 구간으로 분리되고 재결합 문자열 동일 확인. 이는 의미 판정이 아니다.

B277 모든6구간을 함께 검토한 오류본/정상 연결 대조본을 각각 독립 호출했다. 오류본8.767초2HTTP, 대조2.227초1HTTP 모두 구조 통과. 두 경우 모든 구간 consistent. 정상 절차 오탐은 없었지만 오류본 마지막 구간을 Expected Behavior 제목의 자연스러운 확장이라며 통과시켰다. B275 수동 단일 문장 성공을 일반화할 수 없으며, 분할만으로 근거 검증이 해결되지 않는다. 최종 검토 시간만이 아니라 분할 비용도 함께 계산해야 한다.

partition-review-b276-b277-2026-12-04.json 및 semantic-review/metrics-b277, Context Guard 연구 계약 갱신. R2누적692작업802HTTP. 운영 자동 승인/수정 미채택. 다음은 근거에서 실제 확인할 수 있는 내용과 그럴듯한 보충 설명을 검토기가 구분하도록 하는 과제이며, 동일 단어·ID·구간 검사만으로 인증하지 않는다. 서버·계정·키·503·프론트·단계 구분 보존. 목표 미완료.


### 2026-12-04 R2-B278: 원문 근거 유무 계약과 계측 확인

연구 전용 SourceSupportResearch 및 source-support 계약을 추가했다. supported/contradicted/not_stated/unclear를 구분하고 후보마다 소유한 원문 ID만 허용한다. 미기재와 거짓을 구분하며 supported/contradicted에는 근거를 요구한다. 구조 검증은 의미 보증이 아님을 테스트에 명시했다. 전체 회귀96:352개 중344통과/8생략/실패0/오류0, bootJar 성공.

B277의 자동 여섯 구간 오류본/대조본 그대로, 지침과 스키마를 함께 변경해 무료 existing 3.5-lite HIGH로 호출했다. 오류본5.967초1HTTP, 대조12.106초2HTTP 모두 구조 통과. 양쪽 모든 구간 supported로, 오류본 마지막 구간의 근거 누락을 여전히 놓쳤다. 제목 아래 내용이 실제로 존재하지 않는데 존재한다고 판단했다. 상태 구분만으로 해결되지 않았으며 운영 자동 승인에 적용하지 않는다. source-support-b278-2026-12-04.json에 출력 해시와 결과를 기록했다. 다음은 잘못 승인한 구절에 대해 실제 인용 가능한 증거를 요구하는 방식과 독립 평가 자료를 검토하되, 기존 정확 인용 검증의 의미 판정 한계를 함께 고려해야 한다.

R2누적694작업805HTTP. 연구 시작/각 작업 종료 때 모델·작업·시도 CSV와 JSON이 자동 갱신됨을 이번 실호출에서도 확인했다. 토큰 미보고는 0이 아니며, 전체 누적 모델 비교는 실험 조건이 달라 성능 순위가 아니다. PPT용 집계 설명은 docs/development/research-metrics.md. 계정·키·서버·503 재시도·UI·1/2단계 구분 유지. 목표 미완료.


### 2026-12-04 R2-B279/B280: 동일 입력 모델 비교

직전 B278는 근거 상태 계약만으로 오류를 잡지 못한다는 증거를 남긴 진전이다. B279는 B278와 완전히 같은 요청 본문으로 무료 existing Gemini3.1-flash-lite HIGH를 비교했다. 오류본18.429초2HTTP는 마지막 구간 not_stated, 정상 대조9.373초1HTTP는 supported. 두 경우 정상 재현 단계5개도 supported로 판정했다. B278 3.5-lite가 놓친 근거 누락을 이 표본에서 구분했다. 시각이 다른 소표본이며 모델 일반 우열이 아니다.

B280은 이전 실제 NASA 오류(관리 대상 JPL→임무)와 최소 수정 대조를 각각 독립 요청했다. B278의 동일 지침/계약, 3.5/3.1 요청 본문 동일 확인. 4작업4HTTP 구조 통과. 오류본3.5는8.221초/3.1은11.099초, 정상 대조3.5는4.702초/3.1은9.926초. 네 응답 모두 supported로 두 모델 모두 대상 변경 오류를 놓쳤다. 정상 대조만 보고 품질 개선으로 주장하지 않는다. 이 자료는 새 holdout이 아니며 이전 실제 생성 오류를 재사용한 검토기 평가다.

source-support-model-comparison-b278-b280-2026-12-04.json 및 BOM CSV에 동일 입력 확인, 선택 기준 결과, 입력/출력/추론 토큰과 미보고 건수, 시간, 호출 수를 함께 저장했다. 전체 의미 정확도 점수로 쓰지 않는다. R2누적700작업812HTTP. 코드 변경 없음, 전체 회귀96 유지. 모델 교체/운영 승인 미채택. 다음에는 검토자의 포괄적인 승인에 의존하지 않고 원문에서 관리·발언·조건의 대상 관계를 먼저 복원한 뒤 생성 내용과 대조하는 접근을 기존 관계 프레임 실험과 비교해야 한다. 서버·계정·키·503 재시도·프론트·1/2단계 보존, 목표 미완료.


### 2026-12-04 R2-B281/B282: 원문·해설 독립 관계 추출과 재검토

직전 B279/B280은 동일 입력 모델 비교로 단순 모델 교체의 한계를 확인한 진전이다. 기존 q27 source-bound-frames 계약/지침을 재사용했다. B281은 NASA 원문16/17, 오류 해설, 최소 수정 해설을 서로 보여주지 않고 독립 요청했다. 무료 existing3.1-lite HIGH, 3작업5HTTP 구조 통과(28.338/46.179/5.305초). 원문은 JPL의 qualifier로 Caltech 관리 관계를 남겼고 오류 해설은 Caltech→임무 관리를 별도 프레임으로 추출했다. 다만 정상 해설의 생략된 개발 대상을 우주선으로 추측하는 한계가 있어 프레임을 정답으로 취급할 수 없다.

B282는 그 프레임을 수동 교정 없이 미검증 보조자료로 전달하고 기존 원문/후보를 유지해 같은3.1-lite로 재검토했다. 오류4.909초/대조42.443초, 2HTTP 구조 통과. 둘 다 supported로 실제 관리 대상 오류를 계속 놓쳤다. 추출+검토 순차 합은 오류79.426초, 대조76.086초이며 source 추출28.338초는 두 대조가 공유했다. 추가 비용에 비해 선택 오류 탐지가 개선되지 않아 운영 미채택. 형식 통과를 내용 품질 개선으로 주장하지 않는다.

independent-frames-b281-criteria.json, independent-frames-b281-2026-12-04.json, independent-frame-review-b282-2026-12-04.json에 기준/출력 해시/한계/시간/사용량 저장. R2누적705작업819HTTP, 자동 계측 갱신. 코드 변경 없어 전체 회귀96 유지. 다음에는 전체 문단에 대한 포괄적 승인보다 독립적으로 추출한 개별 관계마다 원문에서 뒷받침되는지를 질문하는 방식의 차이를 검토한다. 단일 오류에 맞춘 수동 정답 제공과 구분할 것. 서버·계정·키·503·프론트·1/2단계 보존, 목표 미완료.


### 2026-12-04 R2-B283/B284: 자동 프레임 전체의 개별 검토와 고정 입력 반복

직전 B281/B282는 독립 프레임을 보조로 붙여도 문단 전체 승인 오류가 지속됨을 확인한 진전이다. B283은 B281 해설 프레임 전체(오류5/대조4)를 각각 candidate로 투영했다. 오류만 수동 선택하지 않았고 프레임 값도 수정하지 않았다. 원문16/17은 유지, 별도 원문 프레임 추출 결과는 제공하지 않았다. source-support 계약/3.1-lite HIGH로2HTTP. 오류21.642초에서 Caltech 관리 대상 오류 frame1만 not_stated, 나머지4관계 supported. 대조5.540초에서4관계 supported. 프레임 추측/누락은 별도 한계이며 원래 해설 전체의 의미 인증이 아니다.

B284는 같은 입력의 오류/대조 각2회 사전 지정 반복. 실제 저장 요청 본문 모두 B283과 동일. 오류1회19.090초1HTTP는 같은 오류만 탐지, 오류2회는503두 번으로14.786초 실패해 미평가. 대조85.712초/12.346초 각1HTTP는 모두 supported. 합쳐 오류3작업 중 응답2건에서 탐지,1건 공급자 실패; 대조3응답은 승인. 작은 고정 프레임 반복이며 전체 파이프라인이나 다른 플랫폼 정확도가 아니다.

frame-wise-review-b283-criteria.json 및 b283-b284 결과 JSON/BOM CSV에 프레임 매핑/해시/시간/토큰/실패를 기록했다. 원문 프레임 추출은 이 방식에서 불필요하지만 해설 프레임 추출 비용은 별도로 포함해야 한다. 잠정 연구 후보로 보존하되 느린 응답·추출 누락·타 사례 검증 때문에 운영 자동 승인은 미채택. 다음은 기술 글의 항목-값/조건 관계 등 다른 실제 생성 오류에 동일 자동 추출→관계별 검토를 적용하여 일반화와 오탐을 검증한다. R2누적711작업826HTTP. 코드 변경 없음/전체 회귀96 유지. 서버·계정·키·503·프론트·1/2단계 보존, 목표 미완료.


### 2026-12-04 R2-B285/B286: 기술 글 항목-값 오류로 일반화 점검

직전 B283/B284는 고정 자동 프레임의 관리 대상 오류 탐지와 시간/공급자 실패를 확인한 진전이다. B285는 기존 실제 TUI 이슈의 B267 생성 해설 첫 문단 전체를 사용했다. 최신 브라우저 단정 부분만 OS 기재/Browser 예시/Version latest 구분으로 바꾼 수동 최소 수정 대조를 별도로 표시했다. 같은 q27 프레임 지침/3.1-lite HIGH로2HTTP, 오류7.024초3프레임/대조4.127초4프레임. 오류 주장은 실제로 추출됐으며 누락되지 않았다.

B286은 자동 프레임7개 전부, 같은 B283 지침/계약/모델로2HTTP. 오류27.631초는 모든3프레임 supported: 원문 Version latest를 브라우저 최신임으로 해석해 핵심 오류를 놓쳤다. 대조18.030초는 Browser frame3만 not_stated. 원래 대조는 예시만 남았다는 정상 설명인데, 추출 action=브라우저 정보를 기재함/qualifier=예시만 남아 있음이 모호해졌고 검토가 실제 브라우저 기재 없음으로 경고했다. 이 결과를 해설 오류로 곧바로 전파하면 과잉 경고다. 정상 버그/버전 범위/개별 Version 기재는 보존. NASA 성공은 항목/예시 관계에 일반화되지 않았고 운영 미채택.

technical-frame-transfer-b285-b286-2026-12-04.json 및 CSV에 출력 해시/시간/토큰/단계별 한계 기록. 순차 추출+검토 오류34.655초/대조22.157초. 기존 실제 오류 재사용이며 새 holdout 아님. 다음은 원문의 목록/항목 경계와 값의 소속을 보존하는 구조 보조를 검토하되 사이트/특정 필드 하드코딩과 자동 프레임의 의미 변형을 피해야 한다. R2누적715작업830HTTP. 코드 변경 없음/전체 회귀96 유지. 서버·계정·키·503·프론트·1/2단계 보존, 목표 미완료.


### 2026-12-04 R2-B287: 무손실 물리 줄 구조 보조

직전 B285/B286는 기술 글로 전이 시 미탐지/과잉 경고를 확인한 진전이다. 연구 전용 SourceLineLayoutResearch를 추가했다. 소유한 원문만 정제한 뒤 각 물리 줄의 raw 문자열(개행 포함), UTF-16 시작/끝, 목록/제목 기호·코드 울타리 보조 표식을 제공한다. 항목 이름이나 사이트를 하드코딩하지 않으며 항목 의미·계층을 추정하지 않는다. 완전한 Markdown AST가 아님. 기존 원문/후보는 그대로 유지한다. 선택 sourceLineLayout=false는 기존 정제 입력과 동일하다. Unicode/CRLF/공백/코드 울타리/소유권/무변경 테스트 포함 전체 회귀97:356개 중348통과/8생략/실패0/오류0, bootJar 성공.

B287은 B286 입력/지침/모델/설정 그대로 물리 줄 보조만 추가. 실제 요청 비교와 원문 재결합으로 확인했다. 무료 existing3.1-lite HIGH, 오류17.147초1HTTP/대조16.178초2HTTP 구조 통과. 대조 Browser 예시 관계는 supported로 바뀌었으나 오류본의 최신 브라우저 단정은 계속 supported. 단일 호출에서 과잉 경고 변화만 있고 핵심 불명확성은 해결 안 됨. Version latest가 브라우저 버전일 가능성 자체를 부정하는 것이 아니라, 원문에 명시되지 않은 소속을 확정 서술하는 문제를 보수적으로 검사한 것이다. 외부 사실/거짓 판정과 구분한다.

source-line-layout-b287-criteria.json 및 결과JSON에 테스트/요청 동등성/해시/시간/토큰 저장. R2누적717작업833HTTP. 운영 프롬프트/모델/승인 미변경. 다음은 불명확한 원문 항목을 해설 생성 단계에서 임의로 합치지 않고 항목명과 값을 보존하도록 하는 접근을, 이미 시도한 목록 표현 지침(B268)의 한계와 함께 비교해야 한다. 서버·계정·키·503·프론트·1/2단계 유지, 목표 미완료.


### 2026-12-04 R2-B288: 원문 목록 ID 복원과 해설의 분리 한계

직전 B287은 물리 줄 전달만으로 단정 오류가 해결되지 않음을 확인한 진전이다. 기존 NarrativeDetailsResearch는 세부항목도 AI가 생성했다. 새 연구 전용 NarrativeLineDetailsResearch는 코드 밖 목록 줄 catalog와 lineRefs를 제공하고 서버가 선택 항목을 원문에서 복원한다. 새로운 값 생성 없이 원문 ID를 보존하며 외부 단위/없는 ID/중복 선택은 거절한다. 선택 누락·의미 소속·prose 충실성은 보장하지 않는다. semantic-groups에만 선택 옵션으로 연결했고 기본 운영 구현은 변경하지 않았다. 전체 회귀98:359개 중351통과/8생략/실패0/오류0, bootJar 성공.

B267 실제 TUI/명시적 브라우저 대조와 같은 원문/기본 지침/3.5-lite HIGH에 catalog+스키마+복원 지침을 더했다.2HTTP, 실제11.186초/대조13.516초 구조 통과. OS/Browser/Version 원문 항목은 정확히 복원됐지만, 실제 prose는 예시 chrome/safari를 실제 최신 브라우저 사용으로 구체화했고 명시적 대조도 Safari18+latest를 합쳤다. 선택 항목을 prose에서 재진술하지 말라는 지침도 위반해 버그/기대동작 설명이 반복됐고 사용 버전이라는 라벨만 있는 항목까지 붙었다. 버전 범위·재조회/정상 데이터 조건은 보존. 원문 복원 성공과 해설 품질은 별도이며 후보 운영 미채택.

narrative-line-details-b288-criteria.json 및 결과JSON에 해시/시간/사용량/문제 기록. R2누적719작업835HTTP. 다음에는 항목 복사 기능을 더 늘리기보다 미확정 양식 정보의 설명 범위와 원문 기반 서사 생성 계약을 재검토할 것. 동일 저품질 재진술을 후속 검토로 해결한다는 가정도 현재 근거로 부족하다. 서버·계정·키·503·프론트·1/2단계 보존, 목표 미완료.


### 2026-12-04 R2-B289: 간결한 해설 지침의 모델별 진단

직전 B288은 정확한 원문 항목 복원 옆에서도 해설이 잘못 재진술하는 한계를 확인한 진전이다. 이번에는 긴 누적 지침과 보조 기능을 빼고 목적/내용보존/원문참조 핵심649자 지침으로 TUI 실제 글과 NASA 전체를 생성했다. 동일 문서에서3.5-lite/3.1-lite HIGH의 저장 요청 본문은 동일. 무료 existing4작업4HTTP 구조 통과. TUI3.5=5.684초/3.1=11.899초, NASA3.5=18.378초/3.1=14.274초.

TUI는 두 모델 모두 버전 범위·정상 데이터 조건·재현 순서와 요청은 보존하나 최신 브라우저 사용 단정을 유지.3.5는 말투 미준수,3.1도 설명해요 같은 메타 문장 반복. NASA는 양쪽 Caltech→JPL/조사목표/2030·2031 구분 유지.3.5는 조건부 거주가능성과 유기물/에너지 가능성도 보존했지만 EDT 번역 오류와 코일 형태 페어링이라는 새 정보를 추가하고 여러 실제 세부를 생략.3.1은 조건부 함의/유기물·에너지 가능성/시간·일정·프로그램관리 역할 등을 누락했다. 둘 다 NASA에서 해요체 미준수. 간결한 지침이나 모델 교체로 품질이 해결됐다는 근거 없음.

선택 기준 TUI각3/4, NASA3.5=5/5·3.1=3/5는 전체 정확도가 아니다. 특히 NASA3.5 선택기준 밖 명백한 추가/번역 오류가 있어 통과율로 우수성을 주장하지 않는다. semantic-review/metrics-b289-tui,nasa에 해시 바인딩된 담당AI 수동 평가를 저장하고 concise-generation-b289 JSON/CSV에 추가 오류·시간·토큰을 기록했다. 과거 긴 지침과의 시점 차이를 명시했고 새로운 holdout으로 부르지 않는다.

R2누적723작업839HTTP. 코드 변경 없어 전체 회귀98 유지. 운영 변경 없음. 다음은 모든 내용을 한 번에 요약하는 요청과 달리, 실제 원문에서 반드시 답할 독자 질문과 조건의 대응을 먼저 확정하는 접근의 기존 연구 기록을 재검토할 것. 동일 실패 유형에 지침만 계속 추가하지 않는다. 서버·계정·키·503·프론트·1/2단계 보존, 목표 미완료.


### 2026-12-04 R2-B290/B291: 질문 선택 사각지점과 원문별 점검 기록

직전 B289는 간결한 지침도 내용 누락/단정/번역 오류를 해결하지 못함을 확인한 진전이다. B290은 기존 B201 qa-plan/whole-passages/source-only 계약과 B148 지침을 그대로 실제 TUI/NASA에 전이했다. 저장 요청은 passages만 포함해 초안/정답 누설 없음. 무료 existing3.1-lite HIGH,2HTTP:24.205/8.959초. TUI3질문은 환경/정상데이터 조건을 빠뜨림. NASA6질문은 생명지원 조건부 함의/유기물·에너지 가능성을 놓치고 Caltech/JPL이 임무를 관리한다고 답했다.

연구전용 QuestionPlanCoverageResearch와 questionPlanCoverage 옵션을 추가. 모든 원문에 questionIds/reason을 요구하고, 질문이 실제 참조한 원문과 양방향으로 일치하는지 검사한다. 질문을 만들지 않은 원문도 빈 목록과 이유로 남길 수 있다. 모든 연결이 존재해도 내용 완전성을 인증하지 않는다. 알 수 없는/중복질문·빠진원문·다른원문에서 빌린근거·숨긴참조 테스트 포함 전체 회귀99:362개 중354통과/8생략/실패0/오류0,bootJar 성공.

B291 같은원문/모델/기본지침에coverage를 추가해2HTTP, TUI12.402초/NASA12.918초. TUI7질문으로 환경은 복원됐으나 예시 Chrome/Safari를 실제값처럼 포함했고 정상데이터조건 여전히 누락. NASA6질문, 원문7/8을q4에 연결했다고 적지만 답에는 조건부 함의/유기물·에너지 증거 누락. 관리대상도 불명확. 특히 인용4/6/9/13을 구체적 사실 질문 대상이 아니라며 모두 제외했다. 의견·이유를 이해하는 제품 목적에 반하는 사실 중심 선택편향을 점검 기록으로 확인했다.

source-question-transfer-b290 및 question-plan-coverage-b290-b291 결과JSON/CSV에 해시/사용량/시간/실제한계 저장. R2누적727작업843HTTP. 운영 미채택. 다음은 질문을 사실 확인용으로 축소하지 않고 발언자·이유·평가·조건을 독립적인 내용으로 다루는 선택 기준을 실제 의견 원문에서도 검증해야 한다. 연결 수를 의미 보존률로 보고하지 말 것. 서버·계정·키·503·프론트·1/2단계 보존, 목표 미완료.


### 2026-12-04 R2-B292: 의견 포함 질문 지침의 다른 문서 회귀

직전 B290/B291은 사실 중심 질문 선택과 근거 연결만으로 누락을 숨길 수 있음을 확인한 진전이다. 같은 coverage/source-only 계약에 의견·평가·우려·이유·조건·발언자도 질문 대상으로 유지하라는 일반 지침을 추가했다. 기존NASA와 실제Python3댓글에서기본/후보4작업4HTTP. 무료existing3.1-lite HIGH. NASA15.267/14.575초,토론9.387/10.398초. 입력/생성설정동일,지침만다름. 토론context.sourceAuthors를기존top-level계약으로복사해 작성자3명과인용3구절이양조건요청에같이전달됨을확인했다.

NASA기본11→후보17질문. 후보는네발언자요지/소감과조건부거주가능함의를복원했지만Caltech(JPL)기관혼동/관리대상불명확/세부시점누락은남음. 실제토론은양쪽3질문/영어출력으로한국어지침위반. 기본3.3/3.7이력은보존하나3.10/최소두릴리스질문·즉시삭제/한릴리스대안누락. 후보는best-effort/컴파일러경고충분·호환성이유를다루지만문서만안내를if safe라고바꾸어원문unsafe조건을뒤집고버전이력도누락했다. q3과q1조건도일관되지않음. 의견포함목표는맞지만조건을한질문에합치며새오류가생겨운영미채택.

opinion-question-selection-b292-criteria/result JSON 및CSV에출력해시/조건별동등성/메타데이터확인/시간/토큰기록. R2누적731작업847HTTP. 코드변경없음/전체회귀99유지. 다음연구는질문수나원문연결을늘리는것보다서로다른발언의조건과주장을합치는단계에서의의미변형을줄여야한다. 기존발언별명제/조건추출실험의회귀와함께비교하고,같은자료에반복맞추는일을일반화로주장하지말것. 서버·계정·키·503·프론트·1/2단계보존,목표미완료.


### 2026-12-04 R2-B293: 발언별 독립 질문의 부분 복원과 맥락 비용

직전 B292는 의견포함질문이실제토론에서조건을뒤집는회귀를확인한진전이다. 동일3댓글을각각독립입력으로만들고원문텍스트/작성자/해당인용을보존했다. 같은B292후보지침/3.1-lite HIGH/coverage계약,무료existing3작업3HTTP. 요청에서각원문문자열동일/다른원문부재/작성자인용보존확인.10.501/47.068/12.639초,순차합70.208초.

첫발언3질문은3.3/3.7이력·3.10/최소두릴리스질문·안전시즉시삭제또는한릴리스경고선택지복원. 두번째2질문은인용methane과brettcannon의충분/생략반대조건구분. 마지막3질문은best-effort·임의코드/다중스레드호환성위험·unsafe시문서/주석대안허용을보존했지만매크로불가시런타임경고강한권장과특정행동삭제예시를누락. 모두한국어였지만단회입력범위변경이어서언어안정성을입증하지않음.

원문별분리가선택복원을도왔다는진단이나전체맥락손실과호출비용증가/남은누락으로운영미채택. 각호출q1재사용을합칠때label/questionId또는sourceId/questionId로구분필요. isolated-speaker-questions-b293-criteria/result JSON 및CSV에해시/시간/토큰/한계기록. R2누적734작업850HTTP. 코드변경없음/전체회귀99유지. 다음은모든대화맥락을유지하되분석초점을한발언으로제한하는방식과비교할것. 정답누설을피하도록모든발언을동일하게순회하고,원문기반질문이완성해설/관점분석이라는주장을하지않는다. 서버·계정·키·503·프론트·1/2단계보존,목표미완료.


### 2026-12-04 R2-B294: 전체 맥락을 유지한 발언별 초점 분석

연구 전용 ReadingQuestionResearch에 focusSourceIds 입력과 질문별 초점 원문 참조 검증을 추가했다. 전체 원문 3개/작성자/인용은 유지했다. 원문 문자열과 초점 ID가 실제 저장 요청에 보존됨을 확인했다. 무료 existing, 3.1-lite HIGH, 3작업/3HTTP 모두 HTTP200이나 구조 통과는 2개다. 11.057/8.023/9.956초, 순차 합29.036초. 마지막 발언의 매크로 불가 시 강한 권장 조건은 복원됐지만 첫 발언은 버전 이력과 안전 시 삭제 선택지를 다시 누락하고 다른 발언을 혼합했다. 두 번째는 초점 밖 질문을 만들어 검증 거절됐다. 초점 ID가 붙었다고 의미 범위가 정확한 것은 아니다. 기존 토론 재사용·단회 실험이므로 일반화/성능 우위를 주장하지 않으며 운영 미채택.

거절 이유가 REPAIR_CONTRACT /answers로 포괄적으로 남는 문제를 연구 코드에서 QUESTION_OUTSIDE_FOCUS /questions/{index}로 구체화했다. 입력 초점 오류는 QUESTION_FOCUS_INPUT으로 분리한다. 질문 텍스트를 오류 메시지에 넣지 않는 테스트 포함 전체 회귀101:366개 중358통과/8생략/실패0/오류0, bootJar 성공. 과거 실호출 로그는 수정하지 않았다. 결과는 contextual-focus-b294-2026-12-04.json/.csv에 저장. R2누적737작업853HTTP. 서버·계정·키·503 재시도·프론트·1/2단계 보존, 목표 미완료.

### 연구 사용량 자동 수집과 PPT 비교 자료

QualityResearchRunnerTest가 시작 시와 각 작업 종료 finally에서 ResearchMetrics.write를 실행한다. tmp/quality-research-2026-12-03/metrics/의 models.csv, tasks.csv, attempts.csv, research-metrics.json을 자동 갱신한다. 모델/설정/입력·프롬프트 해시, 입력·출력·생각 토큰, 호출·작업 지연시간, HTTP 상태/503, 오류 이유/위치, 형식 검증 여부를 수집한다. 미보고 토큰은 0으로 간주하지 않으며 실패 시도도 포함한다. 별도 상주 수집기가 아니라 이 연구 실행 경로에서 자동 수집하는 기능이다. 수동 또는 다른 도구에서 실행한 호출까지 포괄한다고 주장하지 않는다.

PPT에서는 HTTP 성공률, 구조 검증 통과율, 수동 의미 품질을 분리한다. 전체 누적에는 서로 다른 실험·원문·설정이 섞여 있으므로 모델 순위로 쓰지 않는다. 같은 입력/프롬프트/설정 조건의 비교와 표본 수를 함께 제시한다. API 키·원시 비공개 응답은 발표 자료에 넣지 않는다.


### 2026-12-04 R2-B295/B296: 대상/참고 입력 분리와 점검표 제거 진단

직전 목표 턴은 B294 비교 결과/정확한 범위 오류 진단/자동 사용량 기록을 저장한 진전이었다. 이번에는 연구 전용 sourceOnlyPlanInput에 separateFocusContext를 추가해 정제 원문을 targetPassages와 contextPassages로 나눈다. 원문·작성자·인용은 삭제하지 않으며 초점 없는 분리 요청은 거절한다. 기본 입력 방식은 유지. 전체 회귀102:367개 중359통과/8생략/실패0/오류0, bootJar 성공. 운영 입력/서버/계정/키/503/프론트/1·2단계 변경 없음.

B295는 B294와 같은 세 발언/무료 existing3.1-lite HIGH에 입력 분리와 일반 지침을 적용했다. 3HTTP200, 10.961/10.167/8.251초. 첫 두 발언에서 참고 대화 독립 질문을 생성해 QUESTION_OUTSIDE_FOCUS /questions/2와 /questions/1로 거절. 마지막만 구조 통과했으나 영어 출력/매크로 불가 시 강한 권장 누락. 첫 발언의 원래 조건은 복원됐지만 범위 위반과 함께 나온 것이므로 성공으로 세지 않는다.

B296는 B295 입력을 그대로 두고 모든 원문 coverage 출력·검증·지침만 제거했다. 3HTTP200, 8.860/5.351/5.021초. 첫 발언은 영어/참고 질문 포함으로 거절. 두 번째는 한국어로 컴파일러 충분/불가 시 런타임 생략 반대를 보존했다. 마지막은 구조 통과했지만 runtime warning best effort를 compiler warning best effort로 바꾸어 핵심 대상이 변했다. 매크로/unsafe 조건이 있어도 이 오류는 남는다. 점검표 제거가 품질 해결책이라는 근거가 없고 두 후보 모두 운영 미채택.

저장 요청에서 모든 원문 문자열 동일/대상1·참고2/작성자·인용 보존 확인. 결과·실패 최종출력·해시·시간·토큰은 separated-focus-b295-b296-2026-12-04.json/.csv에 기록. 동일 토론 반복/각 조건 단회이며 일반 정확도·속도 우위로 주장하지 않는다. R2누적743작업859HTTP. 다음에는 지침/배치 변경만 반복하지 말고 ‘어떤 경고에 대한 조건인가’처럼 지시 대상 해석이 생성에서 어떻게 바뀌는지, 기존 발언·행동 추출 후보와 실제 원문을 대조할 것. 원문 인용과 연결의 정확성만으로 해설 의미를 인증하지 말 것. 목표 미완료.


### 2026-12-04 R2-B297/B298/B299: 실제 경고 대상 변경 오류의 모델 간 미탐지

직전 B295/B296는 입력 분리/점검표 제거가 생성 품질을 해결하지 못함을 확인한 진전이다. B296 마지막 발언 q1 실제 답변 전체를 그대로 사용하고 첫 컴파일러 경고만 런타임 경고로 바꾼 수동 최소 수정 대조를 만들었다. 기존 q27 source-bound-frames 계약으로3.1-lite HIGH2HTTP,6.117/7.389초. 각3프레임 모두 추출했으며 핵심 잘못된 컴파일러 대상이 자동 수정되거나 누락되지 않았다.

B298은 자동 프레임 전체를 실제 discussion-25 원문에 연결해 기존 B283 source-support 지침으로3.1-lite 검토.2HTTP6.355/5.953초,오류/대조 모두3프레임 supported. 오류 검토 이유에서도 원문이 컴파일러를 best effort라고 한다며 잘못 해석. B299는 같은 입력/지침/설정의3.5-lite 비교2HTTP,양쪽 모두 supported로 동일 미탐지. 저장 요청 본문은 모델별 완전히 동일함을 확인했다.3.5는 best effort 구절을 직접 인용하면서도 앞의 런타임 경고 생략 반대에 대한 응답이라는 관계를 놓쳤다. 부분 구절 인용/ID 연결로 정확성 인증 불가.

6호출 모두 HTTP200/구조 통과지만 오류 탐지 실패. 일반 모델 순위/품질 성공으로 보고하지 않는다. 실제 오류1건과 수동 대조/각단회이며 운영 미채택. warning-target-review-b297-b299-2026-12-04.json/.csv에 해시/시간/토큰/실제출력 기록. 첫 로컬 fixture 생성 시 배열을 객체로 읽어 실행 준비가 실패했고, 미생성 plan으로 시작된 Gradle도 API 호출 전 종료된 것을 확인 후 수정했다. 이를 provider 실패로 세지 않는다.

R2누적749작업865HTTP. 운영 코드 변경 없어 전체회귀102유지. 다음에는 후보 답을 보여주지 않는 원문 독립 해석과 비교하여 후보 주장 자체가 원문 해석을 끌어가는지 점검할 것. 이미 시도한 QA/관계 추출 후보의 실제 결과와 비교하며 원문 독립 추출도 정답으로 간주하지 않는다. 서버·계정·키·503·프론트·1/2단계 보존,목표 미완료.


### 2026-12-04 R2-B300/B301: 후보 없는 독립 해석과 실제 해설의 누락 이동

직전 B297~299는 실제 대상 변경을 두 모델의 검토가 놓치는 증거를 남긴 진전이다. B300은 후보 답을 전혀 넣지 않고 원문 마지막 발언만/전체3발언을 기존 q27 source-bound-frames 계약으로3.1·3.5-lite HIGH에 전달했다. 같은 범위의 모델별 요청 본문 동일 확인.4HTTP,단일3.1=6.674초/3.5=14.240초,전체3.1=9.398초/3.5=13.571초. 단일은 best effort 대상을 경고/경고 처리 방식으로 모호하게 남겼고3.5는 최선책으로 오역했다. 전체대화는 양쪽 runtime 대상을 정확히 명시. 다만3.5는 매크로 불가 시 강한 권장/최소 두 릴리스 등을 누락했고3.1은 작성자 unknown이 남았다. 텍스트에 없는 작성자 메타데이터를 이번 기존 추출 계약에 추가하지 않았음을 명시. 후보 노출 외에도 검토와 추출 과제 차이가 있어 앵커링 인과효과로 단정하지 않는다.

B301은 상대적으로 충실한 full31 프레임 전부를 수동 선택해 기존 claimFrameGuidance 옵션에 전달하고 보조 없음/있음 최종 해설을 비교했다. 같은3.1-lite/원문/지침,추가 프레임 외 payload 동일.2HTTP11.596/10.950초. 기본은 두 릴리스/발언자/runtime best effort/매크로 우선/unsafe 대안을 보존하지만 안전 시 즉시 또는 한 릴리스 경고 선택을 누락하고 deprecation을 지원 중단으로 표현. 보조는 안전 시 삭제 대안을 복원하지만 한 릴리스 중 경고를 명시하지 않고 최소 두 릴리스를 누락. 마지막 methane 입장을 정책으로 해석됩니다로 일반화하고 주체도 흐려졌다. 양쪽 해요체 일관성 미준수. 프레임 비용까지 포함하면 보조 순차20.348초이며 단일 해설10.950초만으로 속도 비교하지 않는다.

모두 HTTP/구조 통과지만 의미 완전성은 미충족. blind-source-and-generation-b300-b301-2026-12-04.json/.csv에 해시/출력/조건동등성/시간/토큰/수동 한계 저장. 기존 토론 재사용·각단회이고 full31 선택도 수동이므로 자동 일반화 성과가 아니다. R2누적755작업871HTTP. 코드변경없음/전체회귀102유지. 다음은 원문 독립 추출과 최종 해설 사이에 조건이 사라지는 지점을 명시적으로 측정하고, 원문 기반 누락 검토가 잘못된 조건을 만들지 않는지 기존 QA/수정 후보 결과와 대조해야 한다. 특히 deprecation의 의미 축소/양태/발언자 누락을 선택 기준 밖으로 방치하지 않는다. 서버·계정·키·503·프론트·1/2단계보존,목표 미완료.


### 2026-12-04 R2-B302/B303: 순방향 검토와 역방향 누락 점검의 차이

직전 B300/B301은 독립 분석에서 보존된 조건이 최종 해설에서 다시 사라짐을 확인한 진전이다. B302는 B301 기본/보조 실제 해설 전체를 문단 단위 candidate로, 실제 소유 원문·작성자·인용을 기존 B271 relationReview/quotedEvidence/fidelityEvidenceReferences 계약에 넣었다. 무료 existing3.1-lite HIGH2HTTP11.475/13.806초. 기본2문단/보조3문단 모두 consistent. 안전시 삭제 선택/최소두릴리스 누락과 마지막 발언자 일반화를 놓쳤다. 원문 관계도 해설과 비슷한 내용만 뽑아 누락이 관계 비교에서 사라짐.

B303은 B300 full31 독립 프레임12개 전부를 후보 항목으로, 실제 해설의 소유 문단만 passages로 연결한 역방향 포함 검사다. 기존 source-support 계약에 해설 포함 검사라는 일반 설명을 추가했다. 원문은 검토에 다시 주지 않으며 supported는 사실이 아닌 해설 포함을 뜻한다.2HTTP14.112/14.715초. 기본은 discussion22/frame5만 not_stated로 정확히 안전시 즉시/한릴리스 대안 누락을 탐지. 보조는 discussion22/frame3의 최소두릴리스 누락을 계속 supported로 승인했다. 또한 discussion23의3프레임은 추출의 unknown을 실제 주장처럼 취급해, 해설의 올바른 Brettcannon 명시를 불일치로 경고했다.

4호출 모두 HTTP/구조 통과이나 의미검사 불완전. 자동수정은 실행하지 않았다. 정확히 탐지한 항목만 사람이 골라 자동화 성과로 과장하지 않는다. narrative-omission-b302-b303-2026-12-04.json/.csv에 해시/시간/토큰/검토원문 저장. 다음은 복합 관계 전체를 주제만 맞는다고 승인하는 문제와 추출의 unknown·공란을 실제 원문 내용처럼 검사하는 문제를 분리해 보완해야 한다. 원문 조건별 포함 검사에서도 원문 독립 추출 자체의 누락 한계가 남는다. R2누적759작업875HTTP. 코드 변경 없음/전체회귀102유지. 서버·계정·키·503·프론트·1/2단계 보존,목표 미완료.


### 2026-12-04 R2-B304/B305: 조건별 역방향 검사에서 기간 누락 탐지

직전 B302/B303은 순방향 검토의 누락 미탐지와 역방향 부분 진전/unknown 과잉경고를 확인한 진전이다. 이번에는 모든 독립 프레임의 action/target/각qualifier를 하나씩 focus로 검사하고 전체 relationshipContext를 유지했다. actor/attribution 자체 검사는 이번 범위에 없으며 해결됐다고 주장하지 않는다. 미검증 프레임의 unknown은 발언자에 대한 원문 주장이 아니라 추출의 불명확성임을 일반 지침에 명시했다.

B304 기본/보조 각각43항목 요청은 HTTP400 INVALID_ARGUMENT로 거절(1.765/1.791초). 상세공급자오류본문은 기록에 없어 정확한 원인 단정 불가. B305는 같은항목/지침/모델을 원문별20/9/14개로 분할했다. 86항목이 정확히 한 번씩 보존되고 참조해설도 동일함을 확인. 무료existing3.1-lite HIGH6HTTP 모두 구조통과. 기본15.791/5.117/6.818초,보조7.432/6.348/6.223초. 순차검토합27.726/20.003초이며 원문프레임생성/해설시간은 별도다.

기본은 discussion22/frame5/action 및qualifiers/0에서 삭제선택과안전조건 누락을 탐지. 보조는 이전에 계속 놓친 frame3/qualifiers/1의 최소두릴리스 누락을 not_stated로 탐지했다. 보조 discussion23/frame2/target은 연결된문단에 methane제안이라는말이없어 not_stated. 문서앞문단을 함께보면맥락이있으므로 이결과를 문서전체오류로자동전파하지않는다. unknown 관련 경고는 해당조건검사에서반복되지않았지만발언자보존은미검증상태다.

fieldwise-coverage-b304-b305-2026-12-04.json/.csv에전체출력/해시/시간/토큰/400실패를함께저장. B304미보고토큰은0으로집계하지않음. 같은토론단회이며프레임누락/관계의합성의미/발언자전체검사한계가남아운영미채택. 다음에는다른원문의조건누락/정상대조에전이해과잉경고와탐지범위를확인하고,검토스키마규모문제를일반적으로다룰방법도검토할것. R2누적767작업883HTTP. 코드변경없음/전체회귀102유지. 서버·계정·키·503·프론트·1/2단계보존,목표미완료.


### 2026-12-04 R2-B306/B307/B308: 과학 기사 전이와 검사 항목 자체의 오류 차단

직전 B304/B305는 조건별 검사에서두릴리스누락을탐지하고규모400/맥락한계를확인한진전이다. B306은 기존NASA원문7/8만 기존q27로독립추출(무료existing3.1-lite HIGH,7.901초1HTTP). 모든프레임의action/target/qualifier20개를B289실제31/35해설에동일검사했다. B307 원문별15/5개4HTTP,31=15.625+9.217초,35=8.118+9.007초. 원문·후보항목·프롬프트는같고실제해설만다르다.31의유기물에너지원가능성/조건부거주가능함의누락을탐지하고35의해당조건은승인했다.35의달크기비교누락도탐지. 다만31에서는결정과확인이라는표현차이를미포함으로과잉경고했다.

독립프레임이원문worlds를행성으로좁혀실제35해설의올바른세계표현에도경고가발생했다. B308은 같은20항목을원문7/8에다시대조(6.804/8.894초2HTTP).행성항목만not_stated,나머지supported였다. 원문대조에서거절된항목은해설수정요구로보내지않고obligation_unresolved로남기는오프라인결합진단을저장했다. 그항목을삭제하고완전성통과로집계하지않는다. 원문에서더많은세계조건을다시정확히추출해야하는미해결사항이다. 원문대조가supported여도해설측동의어과잉경고는남으므로자동수정은안했다.

science-field-coverage-b306-b308-2026-12-04.json/.csv에해시/전체출력/결합상태/시간/토큰저장. 같은NASA자료재사용,선택원문2개,각1회이며전체해설/새holdout성능아님. 단계별시간은추출·원문검토·해설검토를포함해제시할것. R2누적774작업890HTTP. 코드변경없음/전체회귀102유지. 다음에는정확히추출되지않은항목을원문으로복원하는과정과동의어경고의구분을실제자료로검증하되,검토결과를그대로정답이나자동수정명령으로다루지말것. 서버·계정·키·503·프론트·1/2단계보존,목표미완료.


### 2026-12-04 R2-B309/B310/B311: 미해결 항목 상태 보존과 복원 재검증

직전 B306~308은 검사 항목 자체 오류를 원문검토로차단할수있으나 미해결항목을삭제하면완전성을과장하게됨을확인한진전이다. scripts/research/coverage_states.py를추가했다. 원문검토와해설검토의후보ID/내용이정확히같아야하고각검토의근거소유권/상태/누락/중복을검증한다. 원문측미승인은obligation_unresolved,해설측미승인은possible_gap_needs_review,양쪽승인도included_model_judgment일뿐semanticCompletenessCertified는항상false다. 입력파일해시를기록하고기존출력덮어쓰기금지.16개Python연구테스트통과(16상태조합/입력무변경/근거도용/후보변경/빠진검토등포함). 실제B308/B307네조합에적용해행성항목을미해결로보존했다. 이도구는전달받은모델판정을결합하는진단이며과거검토의진위를독립증명하지않는다.

B309/B310은동일원문7/8+기존프레임전체+B308검토전체로재추출했다.3.1은8.722초1HTTP에서행성오류그대로유지.3.5는15.397초2HTTP(503후200)에서상상보다더많은거주가능세계로복원. 저장요청본문은동일. 다른관계표현도수정돼단어하나의인과효과로주장하지않음. 두결과모두선택주요정보는유지하나원문표현전체의완전성을입증하지않는다.

B311은복원된원문8의5필드를원문부터다시검토(6.314초),실제31/35해설에다시적용(9.966/7.397초),3HTTP. 원문5개모두supported,35해설5개모두supported로행성과잉경고해소. 그러나31해설의확인목적을확인된다면이라는전제와혼동해이전탐지했던조건누락을이번엔승인했다. 더많은세계/태양계포함범위누락은계속탐지. 수정후기존승인재사용없이새입력/검토로상태결합. 자동수정/운영미채택.

obligation-recovery-b309-b311-2026-12-04.json/.csv에요청동등성/해시/시간/토큰/503/회귀저장. R2누적779작업896HTTP. Java운영코드변경없어전체회귀102유지,Python연구테스트16통과. 다음은동일낱말의존재가아니라그조건이결론의전제인지/행동의목적인지를구분하는검사방식을다른실제조건문에서도확인할것. 서버·계정·키·503·프론트·1/2단계보존,목표미완료.


### 2026-12-04 R2-B312/B313: 목표·전제 역할 구분과 조건 반전 대조

직전 B309~311은미해결상태결합구현과모델별복원차이/전제미탐지회귀를확인한진전이다. B312는기존B304검토지침에목표·결과·전제/예외의역할을구분하고실제해설에조건과결론의연결이있는지판단하라는일반지침만추가했다. NASA실제31/35 및토론실제기본/보조4조건. 이전B311/B305와contents/generationConfig동일확인. 무료existing3.1-lite HIGH4HTTP9.321/4.037/6.899/7.626초. NASA31빠진전제는not_stated로다시탐지,NASA35실제전제는승인. 토론각14필드는모두supported로매크로/unsafe조건과관련된과잉경고없음. 과거시점과비교여서지침단독인과효과/안정성확정불가.

B313은같은실제토론기본해설에그것이안전하지않다면→그것이안전하다면한곳만수동반전하고정상대조도동시에검사했다.2HTTP6.529/8.026초. 정상14필드승인,반전은frame4/qualifiers/0만contradicted로탐지. 다른13항목은supported. action/target의개별승인만모아관계전체를승인하면안되며조건오류를미해결/검토대상으로유지해야한다. 인위적변이임을명시하고실제오류율로집계하지않는다.

conditional-role-b312-b313-2026-12-04.json/.csv에동등성/해시/시간/토큰/전체판정저장.6HTTP모두구조통과. 원문프레임의완전성/발언자/다른조건유형은여전히미검증이며운영미채택/자동수정없음. R2누적785작업902HTTP. 코드변경없어전체회귀102와Python16테스트상태유지. 다음에는반복검증과다른조건유형/실제문서전이를확인하고,선택필드성공을전체원문정리·관점분석의완료로바꾸지말것. 서버·계정·키·503·프론트·1/2단계보존,목표미완료.


### 2026-12-04 R2-B314/B315: 반복 미승인 유지와 기술 글 조건 추출의 사각지대

직전 B312/B313은목적/전제지침에서누락과반전을탐지한진전이다. B314는NASA31전제누락과토론반전의동일저장요청을추가1회반복했다. 요청본문완전동일확인.7.404/11.817초각1HTTP,NASA전제not_stated유지,반전은contradicted에서not_stated로바뀌었으나미승인유지. 이것으로일반안정성을입증하지않는다.

동시에실제TUI원문2/3/4를기존q27로독립추출(6.630초1HTTP). section3에서정상적인데이터를넣었다는조건이빠지고response.contents데이터사용만남았다. 데이터렌더링이라는대상도보조해석으로추가됐다. B315는section3전체8필드를실제B28931해설과정상데이터→비정상데이터한곳만수동반전한대조에동일검사했다.10.207/10.646초각1HTTP. 정상은href대상과데이터렌더링대상2필드를not_stated로경고,반전은데이터렌더링1필드만경고했다. 핵심정상/비정상반전은검사항목에없어서못잡았다. 다른항목경고가있다고핵심오류탐지로집계하지않는다.

condition-repeat-transfer-b314-b315-2026-12-04.json/.csv에요청동등성/해시/시간/토큰/전체판정기록.5HTTP모두구조통과,R2누적790작업907HTTP. 운영미채택. 다음은검토지침추가보다원문에서구체조건이검사항목으로옮겨지는단계의누락을보완해야한다. 원문구절을보존한구조와기존문장/단어참조후보를재검토하고,추출되지않은조건을후속검사가복구할수있다고가정하지말것. 단순원문복사로사용자해설품질을대체하지않는다. 코드변경없음/전체회귀102및Python16상태유지. 서버·계정·키·503·프론트·1/2단계보존,목표미완료.


### 2026-12-04 R2-B316/B317: 원문 구절 직접 보존의 진전과 복합 조건 한계

직전 B314/B315는독립프레임에서정상데이터조건이빠져후속검사가반전을놓침을확인한진전이다. B316은AI재서술프레임대신실제원문section3의물리줄과온전한코드블록을focusText로두고전체sourceContext를함께전달했다. 모든원문조각을합치면원문과완전히같음을확인했다. 무료existing3.1-lite HIGH2HTTP4.851/4.829초. 정상해설3구절승인,정상→비정상수동변이는구절2에서contradicted로탐지. 코드블록도같은내용때문에경고해초점구절과맥락의중복경고가능성은남음.

반복가능한연구유틸리티 scripts/research/source_spans.py와테스트를추가했다. CRLF/Unicode/codepoint오프셋/공백/빈본문/긴·짧은fence/불일치·미종결fence를보존한다. 물리줄분리는의미문단이아니며frontend스크롤단위를바꾸지않는다.20개Python연구테스트통과. 출력span의원문일치는검토판정정확성이나완전성인증이아님.

B317은같은지침을실제NASA31/35와토론discussion22보조해설에적용했다.3HTTP6.961/3.475/4.151초. NASA31조건부함의누락탐지/35실제조건승인. 토론4구절은모두supported로최소두릴리스누락을또놓쳤다. 원문구절을그대로줘도복합문장안의구체조건을주제수준에서뭉뚱그려승인하는문제가남는다. 원문보존이추출누락은줄일수있어도판정정확성을자동해결하지않음.

source-span-coverage-b316-b317-2026-12-04.json/.csv에전체출력/해시/시간/토큰/한계기록. R2누적795작업912HTTP. 운영미채택/자동수정없음. 다음은원문을손실없이유지하면서한구절의각조건이별도로검사되는지보완하되,AI가조건을선택하면서다시누락하는실패를피해야한다. 사용자해설을원문복사로대체하지않는다. Java전체회귀102유지,Python20테스트통과. 서버·계정·키·503·프론트·1/2단계보존,목표미완료.


### 2026-12-04 R2-B318/B319: 겹친 원문 구간에서도 수치 조건 미탐지

직전 B316/B317은원문구절보존으로정상데이터반전을잡았으나복합조건누락은못잡은진전이다. source_spans.py에windows(width=12,overlap=4)를추가했다. AI선택없이공백토큰으로겹치게나누며코드블록은유지한다. 모든codepoint가적어도한구간에포함되고구간은원문의정확한부분문자열이다.22개Python테스트통과(Unicode/공백/빈문자열/겹침·비겹침/잘못된범위/코드보존포함). 내부검토용이며UI문단단위미변경.

B318은discussion22전체에서10개비공백구간을만들어실제B301guided와B293질문답합본을3.1-lite로비교(6.301/6.269초).10항목모두supported. 누락해설의window9가and wait at least two more releases?까지짧아졌는데도유지기간질문이있다는이유로승인. B319동일요청본문3.5-lite비교(11.778/5.437초),역시모두supported. 누락해설에없는두번이상릴리스가반영됐다고설명해승인했다. 보존대조는기존실제질문답합본이며최종서비스서사품질대조라고부르지않는다.

source-window-b318-b319-2026-12-04.json/.csv에해시/요청동등성/시간/토큰/실제미탐지기록. R2누적799작업916HTTP. 단위축소나모델간승인일치가수치검증을보장하지않음. 다음은기존NarrativeLiteralAudit의시간·버전중심검사와GeminiTemporalContract를읽고,문자로적힌수량/한정조건을원문과해설에서독립대조할수있는지검토할것. 단어숫자대조도지칭대상/단위/가능성전체의미를대체하지않는다. 운영미채택/자동수정없음. Java전체회귀102유지,Python22테스트통과. 서버·계정·키·503·프론트·1/2단계보존,목표미완료.


### 2026-12-04 R2-B320: 문자 수량의 결정적 누락 신호

직전 B318/B319는짧은원문을줘도두모델이최소두릴리스누락을놓침을확인한진전이다. 기존NarrativeLiteralAudit는시간표현과버전문자열만대조하며GeminiTemporalContract도한국어시점중심임을확인했다. 운영기본동작을바꾸지않고 scripts/research/quantity_literals.py를추가했다. 영어zero~ten/한국어고유수사/숫자와명시적지원단위(release,day,week,month,year,hour,minute,second,person및한국어표기)를값·단위·하한/상한/정확값으로대조한다. 원문literal과codepoint위치보존. 최소/이상및at least등대응을허용하고두개의상충한정어는unresolved로남긴다. 지원하지않는twenty-one/twenty one을one으로축소하지않는다.

audit는해설문단이실제로연결한원문끼리만대조하여다른원문의같은숫자를빌리지않는다. 연결되지않은원문은unlinkedSourceIds로남긴다. 후보변경/중복/소유권이상은거절하고semanticCompletenessCertified는false다. CLI는원문case/완성해설/새출력경로를받아입력해시를남기며기존출력을덮어쓰지않는다. 29개Python연구테스트통과(번역수량·단위·한정어·오프셋·상충범위·복합어·다른원문수량차용금지·의미검증한계포함).

실제B301기본은one release누락,보조는at least two more releases누락을탐지했다. 실제B293질문답합본은최소두번의릴리스/한번의릴리스를유지해수량경고없음. spelled-quantity-audit-b320-2026-12-04.json에실제입력해시/원문위치/결과/한계저장. API추가호출0회,R2호출누적799작업916HTTP유지. B320은오프라인진단이다.

이검사는한정된표현만지원하며범위/관용구/상대증분more·더/복합수사전반/지칭대상/조건을해결하지않는다. 같은문단안의다른대상수량을구분못할수있고경고없음은완전성성공이아니다. 시간/버전운영검사를교체하지않았으며자동수정안함. 다음은이결정적신호를원문기반수정에제공했을때해당수량을복원하면서다른조건·발언자를훼손하지않는지실제결과로검증할것. Java전체회귀102유지,Python29통과. 서버·계정·키·503·프론트·1/2단계보존,목표미완료.


### 2026-12-04 R2-B321: 수량 힌트 기반 최소 수정과 의미 보존의 차이

B320의 자동 수량 힌트를 실제 B301 기본/보조 초안에 붙여 기존 narrative-edits 계약으로 교정했다. 원문·초안 전체와 자동 생성한 원문 위치/수량만 제공했으며 사람이 정답 문장을 제공하지 않았다. 각 초안별로 두 모델의 요청 본문 해시가 동일함을 확인했다. 기존 무료 existing 프로젝트, 3.1/3.5-lite HIGH, 각 1작업이다. 운영 통합은 바꾸지 않았고 힌트는 연구 프롬프트에 첨부했다.

4작업 모두 구조 통과, 실제 HTTP 5회(3.5 기본 초안에서 503 후 성공). 3.1 기본은 16.925초, 안전한 경우 즉시 삭제 또는 런타임 경고를 한 릴리스 거치는 선택지를 보완했다. 3.5 기본은 15.877초·2HTTP, 수정 0건으로 누락 유지. 3.1 보조는 10.607초, 최소 2개 릴리스 동안 경고를 유지하는 질문을 보완했지만 원문의 추가 대기(more) 관계는 명확히 남지 않았다. 3.5 보조는 8.216초, 수정 0건으로 최소 두 릴리스 누락 유지. 두 모델 모두 보조 초안의 한 릴리스와 런타임 경고의 연결 및 discussion-25 Methane 귀속 불명확성을 고치지 않았다. 기존 제목·선택하지 않은 문자열은 그대로 유지됐다.

수량 검사에서는 3.1 두 결과의 경고가 사라졌다. 그러나 이는 의미 검증 통과가 아니다. docs/research/quantity-repair-b321-2026-12-04/ 에 원문/출력 해시, 실제 출력, HTTP별 토큰·시간, 4개 선택 기준의 수동 판정 및 CSV 저장. semantic_reviews.py로 입력 해시·출력 위치·기준 누락을 검증했다. 평가는 assistant_manual이고 전체 품질 인증이 아니다. 무힌트 대조군은 없어 개선을 힌트 단독 효과로 단정할 수 없다. 503 토큰 미보고는 null/미집계로 남겼다.

R2 누적 803작업·921HTTP. Python 연구 테스트 29개 통과, Java 운영 코드 변경 없음/이전 전체 회귀102 유지. 기존 서버·계정·키·503·프론트·1/2단계 분리 보존. 다음에는 이 수량 힌트 자체를 더 늘리기보다 원문의 수량이 속한 관계(추가 대기/경고 유지/발언자)를 명시적으로 응답하게 하고, 수정 0건 또는 경고 소멸을 성공으로 오인하지 않는 검토 절차를 검증해야 한다. 이미 많은 반복 실험에서 전체 의미 보존은 미해결이므로 모델 우열·상용 품질을 선언하지 말 것. 목표 미완료.


### 2026-12-04 R2-B322: 관계 교정 지침의 무효와 추가량 검사 보완

직전 B321에서 숫자 경고 소멸과 의미 보존이 다름을 확인한 진전이 있었다. B322는 B321 보조 초안·원문·자동 수량 힌트를 그대로 쓰고, 누가/질문·제안·확정/행동 조건/총량·추가량 관계를 검토하라는 범용 지침만 덧붙였다. 모델별 요청 본문 해시 동일. existing 무료 3.1/3.5-lite HIGH 각1HTTP, 9.193/13.124초. 두 출력 모두 원래 draft와 완전히 같고 edits 0건. 최소 두 추가 릴리스, 한 릴리스 경고 연결, Methane 제안 귀속은 여전히 불완전하다. 구조 통과를 품질 성공으로 집계하지 않았다. 긴 관계 지침만으로 교정이 개선된다는 가설은 이번 표본에서 지지되지 않는다.

scripts/research/quantity_literals.py에 quantityRole을 추가했다. 수량 앞의 영어 more 또는 단위 바로 뒤의 한국어 을/를 더를 additional로 구분하고 나머지는 unspecified다. 추론된 총량을 보장하지 않는다. 문장부호·줄바꿈을 넘거나 더불어 같은 다른 단어를 더로 소비하지 않도록 경계를 둔다. 값·단위·한정어·역할을 함께 대조한다. B321 보조 3.1 결과를 오프라인 재검사하면 이전에는 사라졌던 at least two more releases 경고가 다시 남는다. 즉 2개 릴리스 동안만으로 추가량을 충족시키지 않는다. 한국어/영어 대응·잘못된 결합·offset 검증 포함 Python 연구 테스트 30개 통과. 상대량 일반 해석, 행동/대상/조건 의미 검증은 여전히 별도이며 운영 Java 검사는 변경하지 않음.

docs/research/quantity-relation-b322-2026-12-04/ 에 모델별 토큰·시간·HTTP, 원문/출력 해시, 기존 4개 기준 수동 평가 CSV, 실제 출력과 오프라인 재검사 저장. assistant_manual 선택 기준 평가로 전체 품질 인증 아님. R2 누적805작업923HTTP. 기존 Java 전체 회귀102 유지(이번 Java 변경 없음). 서버·계정·키·503·프론트·1/2단계 보존, 목표 미완료. 다음은 지침 추가 반복보다 힌트별 검토 결과와 원문/해설 근거 위치를 명시적으로 응답하는 계약을 검토하고, 빈 edits가 미해결 신호를 지우지 않게 해야 한다. 실제 수정 유무와 자동 확인 가능 항목, 사람이 확인해야 할 항목을 분리할 것.


### 2026-12-04 R2-B323: 교정 전후 미해결 진단 보존

직전 B322는 관계 지침 추가에도 두 모델이 빈 edits를 반환했음을 확인했고 추가량 검사를 보완했다. 이번에는 scripts/research/repair_audit.py를 추가해 원문 case, 교정 전/후 completion을 함께 대조한다. 단위 ID·제목·원문 소유권·문단 개수/연결이 같아야 하며 text 변경만 비교한다. 실제 바뀐 문단 텍스트, 남은/새로 생긴 수량 힌트, literal_restored_needs_semantic_review 상태를 기록한다. 수정 없음이나 경고 소멸은 semanticCompletenessCertified를 true로 바꾸지 않는다. CLI는 세 입력의 해시를 남기고 기존 출력을 덮어쓰지 않는다. 현재 연구용 수량 범위만 검사하며 임의 의미 오류를 판정하는 운영 게이트가 아니다.

B321 4건과 B322 2건 실제 출력에 오프라인 적용: B321 기본3.1은 텍스트 변경 및 수량 복원이나 의미 검토 필요, B321 보조3.1은 텍스트가 바뀌어도 추가량 누락 1건 유지, 나머지4건은 텍스트 변경 없이 누락1건 유지. docs/research/repair-transition-b323-2026-12-04.json/.csv에 입력 해시·실제 변경·진단 저장. API 추가 호출0회, R2 누적805작업923HTTP 유지. 테스트는 수정 없음/추가량 손실/복원 후 의미 검토/신규 누락/소유권·제목·문단 변경 거절/파일 해시·덮어쓰기 방지를 포함해 Python 총36개 통과.

Java 운영 코드와 기존 서버·계정·키·503·프론트·1/2단계는 변경하지 않았다. 전체 회귀102는 이전 Java 증거로 유지하며 이번 새 운영 검증이라고 주장하지 않는다. 목표 미완료. 다음은 실제 API 응답에 힌트별 검토 결과·원문/초안 근거를 강제하는 계약을 살펴보고, 이 전후 검사 결과와 결합해 재교정/미해결 상태가 드러나는지 검증할 것. 임의로 사용자 결과 전체를 숨기거나 무한 재시도하도록 운영에 적용하지 말 것.


### 2026-12-04 R2-B324: 힌트별 교정 근거 계약과 포괄어 오판 확인

직전 B323은 교정 전후의 미해결 수량 신호를 보존하는 오프라인 검사기를 추가했다. 이번에는 테스트 소스 NarrativeHintReviewResearch를 추가하고 기존 narrative-edits에 reviewHints 선택 계약을 연결했다. 원문 소유권과 정확한 sourceQuote를 검증한 힌트 ID마다 preserved/repaired/unresolved, draftQuote, reason을 요구한다. preserved는 원래 초안, repaired는 교정 후 초안에서 인용이 실제로 존재해야 하며 repaired는 해당 원문/문단의 실제 edit도 있어야 한다. unresolved는 빈 인용을 허용한다. 누락/추가 검토 항목·허위 인용·수정 없는 repaired·변조된 소유권을 거절한다. reviewHints는 기존 검토 스냅샷 해시에 포함했다. 기존 힌트 없는 계약은 유지한다. 정확한 인용이 있어도 의미 등가성을 보장하지 않는다는 한계 테스트 포함.

전체 백엔드 회귀103: 373테스트,365통과,8스킵,실패/오류0,bootJar 성공. docs/research/backend-regression-103-2026-12-04.json 및 /tmp/sf-reg103.log에 기록. Python 연구36개 통과. 변경은 연구 test 코드이며 운영 서버/동작 변경 없음.

B301 보조 초안의 실제 자동 수량 힌트1개로 B324 실호출. existing 무료3.1/3.5-lite HIGH, 각1HTTP,12.001/16.000초. 요청본문 해시 동일. 3.1은 repaired라며 최소2개릴리스동안경고유지 질문으로 수정했으나 추가량 more는 여전히 불명확하다. 3.5는 preserved라며 유지기간이라는 포괄어에 최소두릴리스 질문이 포함된다고 이유를 적고 edits0. 인용은 실제로 있지만 구체적 선택 조건을 보존하지 않았다. 두 결과 모두 B323 전후 검사에서 미해결 수량 힌트1개 유지. 따라서 계약의 진전은 미수정 이유를 검토 가능하게 만든 것이며 의미 품질 해결이 아니다.

docs/research/hint-receipts-b324-2026-12-04/ 에 실제 힌트별근거·수정결과·전후진단·토큰·시간·4개기준수동평가CSV 저장. assistant_manual 선택평가로 전체품질/모델순위 인증 아님. R2 누적807작업925HTTP. 기존 계정·키·503·프론트·1단계확인하지않음/2단계외부근거 분리 보존. 목표 미완료. 다음은 이미 명시한 관계 지침만 늘리기보다, 실제 선택/기다림/자격에 영향을 주는 조건을 포괄어로 대체하면 보존이 아니라는 기준을 다른 실제자료에도 검증할 것. 반복 같은사례에서만 점수를 올리지 말고 모델의 근거와 결정적 검사 불일치를 명시적으로 남길 것. 자동 무한재시도/전체결과숨김은 적용하지 말 것.


### 2026-12-04 R2-B325: 실제 공공 안내문 이용 기간의 정상/누락 대조

직전 B324는 모델이 구체적인 최소 대기 조건을 포괄어로도 보존했다고 오판하는 이유를 근거 기록으로 드러낸 진전이다. 이번에는 다른 플랫폼의 기존 실제 서울시 전자책 안내문과 B87 해설을 사용했다. 정상 대조본은 원래 해설 그대로, 누락 대조본은 section-5에 연결된 문단의 '위치 인증일부터 2주 동안' 한 곳만 '위치 인증일부터 일정 기간'으로 사람이 바꿨다. 모델이 실제로 저지른 오류로 집계하지 않는다. 전체 원문/해설은 유지하고 reviewUnitIds는 reading-unit-2, 힌트는 section-5 해당 문단의 정확한 원문 구절이다. B324 프롬프트에 실제 이용·자격·대기 선택을 좌우하는 구체조건은 포괄어로 대체할 수 없다는 범용 기준을 추가했다.

existing 무료3.1/3.5-lite HIGH로 정상/누락 각1작업. 같은 대조별 모델간 요청본문해시 동일. 3.1 정상4.861초1HTTP는 preserved·수정0, 누락3.509초1HTTP는 repaired·수정1이며 두 결과 모두 원래 정상 draft 전체와 정확히 같다. 인증 시작점/2주 기간/회원가입 없음/앱·코드 절차/열람권수제한 없음이 평가 문단에 남았다. 다른 문단의 기존 오류까지 해결한 것이 아니다. 3.5 정상7.671초2HTTP,누락4.471초2HTTP 모두503→503 실패. 실패2작업을 품질점수0 또는 성공표본으로 처리하지 않았다. 전체4작업·6HTTP(200두번/503네번).

docs/research/access-condition-b325-2026-12-04/ 에 정상/수동변이 정의, 전체 작업·HTTP·토큰·시간, 성공2건의 근거·평가문단·해시 및 선택기준CSV 저장. 모델 비교 우열/일반 신뢰도 주장을 할 수 없다. 지침/계약 효과의 독립 대조도 아니다. R2 누적811작업931HTTP. 이번 코드변경 없음, 이전 Java회귀103(365통과8스킵)/Python36 유지. 서버·키·계정·503·프론트·1/2단계 분리 보존. 목표 미완료. 다음에는 기간 복원 성공만 반복하지 말고 이 기준이 제안/질문/예외관계를 다루는 실제 토론에도 전이되는지 확인하며, 긴 조건을 단순 재인용하는 것과 읽을 가치 있는 해설 품질을 구분해야 한다.


### 2026-12-04 R2-B326: 과학 조건부 결론 복원과 문자 검사 과잉판정 경계

직전 B325는 실제 공공 안내문의 정상/수동누락 대조에서3.1이 기간을 정확히 복원한 진전이다. 이번에는 같은 B325 프롬프트를 실제NASA B289의31/35초안 및 기존 실제토론 B301보조초안에 적용했다. 교정 모델은 모두 existing 무료3.1-lite HIGH이며 NASA draft31/draft35는 입력 초안의 생성모델을 뜻한다. NASA는 해당 실제 해설단위에 속한 section7/8/10/15를 원문대로 전달하고 ID를 단일단위로 매핑했다. 검토 힌트section8은 사람이 지정한 실제 원문이며 자동 조건발견 성능으로 집계하지 않는다.

3작업·3HTTP모두구조통과,16.121/14.752/12.633초. NASA 누락초안은 거주가능성이 확인된다면 태양계와그너머에 예상보다많은 거주가능세계가 존재함을 시사할수있다는 전제·범위·가능성을 복원했다. 기존 조건이 있던35초안은 의미하게됩니다→의미할수도있습니다로 양태를 조정했다. 따라서 정상초안 무수정 성공이라고 부르지 않는다. 다른 기존 누락/불친절한 문체까지 해결하지 않았다. 첫 근거설명은 원문을수정했다고 잘못 표현하므로 실제수정텍스트를 기준으로 평가했다.

토론초안은 런타임경고시최소2개릴리스를기다려야하는지라는 질문으로 수정됐다. 수량·질문과 시작관계는 복원됐으나 명시적 더가 없어 자동quantityRole경고는 남는다. 여기서는 3.10즉시삭제와대비된 런타임경고시라는 문맥이 추가대기를 함축할수있다. 따라서 명시적 더없음만으로 의미손실을 단정하지 않고 최소추가대기기준을unassessed로 남겼다. 문자경고는 검토단서이며 자동불합격 판정이 아니다. 한릴리스경고연결과Methane귀속의 기존불명확성은 여전하다.

docs/research/conditional-transfer-b326-2026-12-04/ 에 실제입력/출력·해시·근거·진단·모델토큰/시간 및 과학/토론별선택기준CSV 저장. R2누적814작업934HTTP. 코드변경없음,Java회귀103/Python36유지. 운영서버·키·계정·503·프론트·1/2단계분리보존,목표미완료. 다음에는 명시적단어복원에과적합하지말고 실제원문·해설의관계가같은지를 평가해야한다. 기존사례교정진전과 원문전체내용발견/새로운글품질보장은 구분할것. 독립평가와 새로운자료에서의조건발견·서사품질은아직검증필요.


### 2026-12-04 R2-B327: 새 문서 최초 생성에서 의미 누락 재확인

직전 B326은 특정 조건 교정의 진전이지만 원문전체 최초생성 품질을 보장하지 못했다. 새 공식 Rust1.85 발표문 https://blog.rust-lang.org/2025/02/20/Rust-1.85.0/ 을 웹 확인 후 원본HTML로 보존했다. 기존 연구파일에서1.85사례가 없음을 확인했다. HTMLParser로div.post의본문·제목·목록항목자체텍스트·온전한코드블록을103블록/10246문자로 추출했다. 연구용선택자이며 실제확장DOM연결검증은아님. 추출스크립트/HTML해시/태그목록은tmp의r2-b327-*로보존. 사례별교정힌트 없이 기존B301 기본semantic-groups프롬프트로 처음 생성했다. 원문에서선정한7개평가기준은출력열람전에저장했고모델입력에주지않았다.

초기연구계획에서maxOutputTokens24000을설정했다가runner16000상한으로API전송전에실패했다. 로컬준비오류를별도preflight기록하고16000으로수정,provider실패로집계하지않음. 실제existing무료3.1-liteHIGH1HTTP12.148초,103원문ID를5단위/5해설문단으로모두배정해구조통과했다. 문단당원문수5/22/16/15/45. 그러나7개선택조건평가에서opt-in만보존,캡처적용조건/자동변환의추천아님한계/캡처에서빌림과단순캡처의차이/진단추천속성범위/튜플최소길이/미래deprecated해제시점은누락또는변형됐다. 이것은전체정확도통계가아니라한문서선택조건수동평가다. 목록의기술명만열거하는부분이많고해요체/합니다체혼용도남아읽을가치있는해설품질미달.

docs/research/new-document-b327-2026-12-04/ 에원문/출력해시·추출범위·7개기준평가CSV·토큰/시간·준비실패구분저장. R2누적815작업935HTTP. 운영코드변경없음/Java회귀103/Python36이전검증유지. 서버·계정·키·503·프론트·1/2단계보존,목표미완료. 다음우선순위는아는오류의국소교정반복이아니라전체문서생성에서한해설문단에수십개원문을연결하고세부내용을버리는현상보완이다. 단순ID누락검사나고정문단개수강제로품질성공이라부르지말것. 원문구조를보존한단위별생성/원문기반내용점검의비용·품질을이새문서와이전플랫폼자료에비교해야한다.


### 2026-12-04 R2-B328: 원문 제목 구조 보존의 전체 생성 비교

직전B327은새Rust1.85문서103블록을5문단으로압축해핵심조건누락을확인한진전이다. B328은동일원문passages완전일치를확인하고h2/h3/h4제목에서분리하되연속제목은다음내용에붙여10단위(원문수5/34/4/7/8/4/2/35/2/2)를미리지정했다. 원문구조에따른단위이며고정문단개수강제가아니다. narrative계약과단위지정에맞춘최소지침변경으로existing무료3.1-liteHIGH1HTTP11.507초,10단위16해설문단구조통과. 원문추출/실제확장UI를바꾸지않은연구비교다.

동일7개사전선택기준에서보존1→4: 선택적전환유지,진단추천의구현범위/튜플1~12/미래폐기권고해제시점개선. 캡처규칙적용조건은여전히생략,자동변환이추천이아님한계는명확하지않으며,비동기closure의캡처에서빌림차이를환경캡처가능여부로바꾸는의미오류반복. 기술명나열/합니다체도남아완성해설아님. 하나의해설문단에많은원문을배정하는문제도일부남는다. JSON단위키의lexicographic순서는논리단위순서가아니므로단위순서가필요하면preparedUnits/ranges를따를것.

docs/research/heading-generation-b328-2026-12-04/ 에원문동등성·103블록구조·7기준수동비교·토큰/시간저장. 4/7은선택조건결과이며전체정확도아니다. 각변형1회,스키마/지침형식도바뀌어제목분리단독인과효과인증불가. R2누적816작업936HTTP. 코드변경없음/Java회귀103/Python36이전검증유지. 서버·키·계정·503·프론트·1/2단계보존,목표미완료. 다음에는제목구조의장점을유지하면서조건이많은단위를독립생성할때원문내용보존이더나아지는지확인하고,해설의기술명열거를사용자의질문/이유중심으로풀어도허위설명을만들지않는지검증할것. 알려진일곱조건만프롬프트에넣어점수를올리지말것.


### 2026-12-04 R2-B329: 제목별 독립 생성의 품질·비용과 전체 조립 검증

직전B328은원문제목별구조보존으로선택조건1→4개를보존했지만의미오류가남았다. B329는같은10개제목묶음을각각narrative호출로생성했다. 기존B328프롬프트/무료existing3.1-liteHIGH유지,각묶음앞뒤원문1블록은context로만제공했다. 사전평가정답미제공.10작업10HTTP모두구조통과,전체103원문을10단위30문단으로조립했다.

scripts/research/assemble_narrative.py추가:모든작업이narrative validated인지,case해시와원문텍스트/단위범위가원본과같은지,각원문의문단참조완전성과배정순서를검사한다. 실패/미완료묶음은전체조립거절.모델thought파트를제외한응답만읽고단위ID를manifest순서로매핑하며입력/응답해시저장,기존출력덮어쓰기금지. 구조검증이며의미인증아니다.6개테스트추가(완전조립/실패·미완료/변경원문·해시/중복·순서·부분목록/잘못된근거/단위내누락),Python총42통과. 운영코드변경없음.

동일7조건보존은4→5:자동변환추천아님한계와async캡처빌림차이가개선됐다. use<..>조건은여전히누락. home_dir미래해제는원문의이후릴리스를다음릴리스로좁혀말해보존판정하지않았다. 또한7기준밖의새오류:section15/17/18의extern unsafe요구/기본경고/static mut참조금지를전부unsafe사용필수화로뭉뚱그렸다. 따라서5/7만으로전체품질개선이라고단정불가. 설명은일부더읽을가치가있지만섹션도입반복과말투혼용이남는다.

단일제목구조호출(B328)대비B329:task시간합11.507→64.289초,연구실행wall11.507→208.321초(후자는runner의작업사이대기포함;실서비스지연으로표현금지).입력토큰5367→10814,출력2300→4241,thinking1973→19271.전호출사용량보고됨. docs/research/section-generation-b329-2026-12-04/ 에전체작업/시도·비용CSV·7기준과새오류·조립해시저장. R2누적826작업946HTTP. 기존Java회귀103유지/Python42새검증. 서버·계정·키·503·프론트·1/2단계보존,목표미완료. 전체묶음독립호출을운영기본값으로채택하지않음. 다음은긴목록에서서로다른규칙을뭉뚱그리는오류를줄이면서도모든단위를재생성하지않는방법을검증하고,이미검증한정상부분은보존할것. 읽을가치있는설명과조건보존을동시에충족해야함.


### 2026-12-04 R2-B330: 긴 목록 선택 재생성과 규칙 혼합 잔여 오류

직전B329는전체제목별독립호출에서일부품질향상대비비용증가와새규칙혼합오류를확인했다. 이번에는B329의unit2동일원문묶음만선택해,서로다른대상·서술어·조건·기본값·현재/미래를별도문장/불릿으로보존하라는범용지침을추가했다. 개별정답미제공. existing무료3.1-liteHIGH1HTTP9.666초구조통과. 적용문단을사람이선정했으며자동진단성공으로집계하지않는다.

새출력은경고기본활성화와static mut참조오류를이전보다구분했지만use<..>적용조건/속성이름/unsafe함수내범위/deny-by-default/미래generator목적/예약문자열구체형태등이빠지거나흐려졌다. 언어목록13항목전체를사전에평가범위로선정하여검토했으며6보존7손실/변형. 이전7항목루브릭과직접비율비교금지. 목록외에도doctests를모든테스트로확대해서표현한오류가있고해요체미준수/긴나열문단도지속된다. 지침문장추가만으로완성도보장불가.

B328전체해설의unit2만새출력으로교체한연구후보r2-b330-hybrid.json을만들었다.원문범위/참조완전성을확인하고다른9단위는객체동등성을검사해그대로보존했다.추가AI호출은없으며운영결과로채택하지않았다. docs/research/rule-separation-b330-2026-12-04/ 에13항목근거평가CSV·토큰/시간·하이브리드원본/교체해시·한계저장. R2누적827작업947HTTP. 코드변경없음,Java회귀103/Python42이전검증유지. 서버·키·계정·503·프론트·1/2단계보존,목표미완료. 다음은긴목록의서로다른규칙이한서술어로합쳐지지않도록출력구조에항목소유권을보존하는방식을검토하되원문복사로사용자해설가치를대체하지말고,자동생성의전체품질을계속평가할것.


### 2026-12-04 R2-B331: 목록 항목별 내부 슬롯의 내용 보존과 서사 부작용

직전B330은목록지침추가만으로조건누락을해결하지못했다. B331은언어목록13항목과제목(section10~23)을원문대로두고항목별내부narrative슬롯13개를한호출에서생성했다.이슬롯은사용자스크롤단위를뜻하지않는다.부모도입원문은context로만제공,항목별정답미제공. existing무료3.1-liteHIGH1HTTP10.413초구조통과.

13언어목록핵심기준에서12보존/1변형:use<..>조건/속성3이름/unsafe함수내기본경고/static mut기본deny/정확한린트이름/매크로표현식/예약구문이이전보다복원됐다. generator blocks의영문은남았으나생성자블록으로번역해constructor와혼동시킬수있다. 이외에9번째항목이뒤에4항목이남았는데마지막언어변경이라고말하는서사오류,입력에없는RPIT확장추가,기계적연결문장/해요체미준수등이남는다. 원문개별항목번역에가까워독자중심해설완성이라고부를수없다. 12/13은전체품질점수가아니다.

B328전체해설중unit2의언어목록문단하나만13개설명으로교체한연구후보r2-b331-hybrid.json생성.다른9단위와unit2나머지5문단은객체동등성검사로보존.근거집합도원래문단과동일.단위수/제목/스크롤단위를바꾸지않았고실제UI구현변경없음. docs/research/item-ownership-b331-2026-12-04/ 에13기준/새서사오류/해시/토큰/시간저장.입력범위/출력세분화/지침이동시에바뀌어항목슬롯단독인과효과인증불가.

R2누적828작업948HTTP. 코드변경없음,Java회귀103/Python42이전검증유지.서버·키·계정·503·프론트·1/2단계보존,목표미완료. 다음은항목소유권의장점을유지하면서억지연결/허위마무리/부정확한용어번역을줄이고,다른실제목록에서도조건보존이유지되는지검증할것. 전체원문을하나씩번역하는것만으로사용자목표를달성했다고간주하지말것.


### 2026-12-04 R2-B332: 항목별 해설 문체 개선과 다른 정책 목록 적용

직전B331은항목별슬롯으로핵심정보보존을개선했지만억지전환/허위마무리/용어오역을확인했다. B332는B331프롬프트에서앞뒤연결요구를원문에명시된이유·관계로제한하고,항목첫문장부터실제내용을설명하며원문표기보존/불확실번역시원어사용/해요체를명시했다. 개별정답은주지않았다. Rust동일13항목과기존실제Kubernetes1.31역사안내문API정책부분(section3~8,5내부슬롯)에적용했다. 모두existing무료3.1-liteHIGH,8.187/9.521초각1HTTP구조통과.

Rust는허위마무리·전환문장·RPIT임의확장이사라지고generator가제너레이터로개선됐다.13핵심규칙중12보존,static mut는deny-by-default를유지하면서더이상허용하지않는다는단정도써1개unassessed로남겼다. 해요체는여전히미준수였으며실제저장request.systemInstruction에해요체가4회들어감을확인했다. 지침전달누락이아니다.

Kubernetes는동일major내GA제거금지/alpha사전공지없는제거가능/이전옵션문서등선택조건을구분했고해요체도준수했다.다만beta지원시작점을deprecated이후에서폐기결정시점부터로바꿔조건7개중6보존1변형으로기록했다.실제현행정책을검증한것이아니라주어진역사원문내용보존평가다. 전체적으로정보정리는나아졌지만원문재서술이상이되는해설가치는추가검증필요.

docs/research/item-transfer-b332-2026-12-04/ 에두문서별기준/문체평가CSV·프롬프트해시·토큰/시간저장. R2누적830작업950HTTP. 코드변경없음/Java회귀103/Python42이전검증유지. 운영서버·키·계정·503·프론트·1/2단계보존,목표미완료. 다음은항목보존구조와불필요한메타설명제한을재사용가능한후보로정리하되,시간기준사건의변형/기본값을절대규칙으로바꾸는문제를정확히대조하고문체는별도검증할것. 같은프롬프트라도문서별차이가있으므로전체성공률이나운영준비완료로확대하지말것.


### 2026-12-04 R2-B333: 간결한 항목 해설 후보와 문체 개선

직전B332는항목보존과전이진전에도문체불이행/기준사건변형을확인했다. 이번에는누적지침1644자를757자로정리한 docs/research/prompts/owned-item-narrative-v1.ko.txt 를추가했다. 근거소유권/상태·사건·기본값구분/원문명칭/인위적전환금지/해요체종결예시를한번씩명시했다. 개별원문정답미제공. B332와각문서의request.contents/generationConfig완전일치를확인했고systemInstruction만바뀌었다. 길이뿐아니라내용/문체예시도바뀌어짧음단독효과라고부르지않는다.

existing무료3.1-liteHIGH Rust8.114초/Kubernetes5.494초각1HTTP구조통과. 두출력모두해요체로일관되고허위순서안내가없다. Rust13선택핵심규칙과용어는보존됐고Kubernetes에서는결정시점이라는추가사건을없애3릴리스지원의상태기준을복원했다. 다만deprecated를지원중단으로번역하면서계속작동/지원유지라고설명해상태를오해하게할위험이남는다. 선택조건관계보존과정확한용어/서비스가치는별도다.

docs/research/compact-item-prompt-b333-2026-12-04/ 에동일입력·생성설정검증/프롬프트해시/두문서기준CSV·추가용어위험·토큰/시간저장. 프롬프트파일은연구후보이고운영적용하지않았다. R2누적832작업952HTTP. 실행코드변경없음/Java회귀103/Python42이전검증유지.서버·키·계정·503·프론트·1/2단계보존,목표미완료. 다음에는이간결한후보를독립원문부분에검증하고전문상태명이실제동작과충돌하는번역을막아야한다. 모든문장을원어복사나기계적종결치환으로처리하지말고원문동작/조건설명을보존할것.


### 2026-12-04 R2-B334: 상태 표현 보완과 새로운 누락·수식 범위 오류

B333의 간결한 항목 소유권 지침(v1)에 상태명 번역이 실제 동작보다 강해지지 않도록 하는 범용 문장을 추가한 v2를 연구했다. 기존 Kubernetes 정책 부분 1회와 기능 제거 안내 원문 section17~32를 v1/v2 각각 1회 비교했다. 무료 existing 프로젝트의 3.1-lite HIGH, 총 3작업 3HTTP 모두 구조 통과. 제거 안내 비교는 contents와 generationConfig가 같고 systemInstruction만 다르다. 각 후보 1회이며 운영 채택·전체 정확도 인증은 아니다.

v2는 제거 안내에서 deprecation을 ‘중단 예정’으로 구분한 부분이 있었지만, 정책 부분에서는 여전히 ‘지원 중단(deprecation)’을 사용했다. 또한 클라우드 외부 연동의 제공 주체 구분을 누락했고, RBD 플러그인만의 v1.28 상태를 CSI 마이그레이션 지원에도 적용하는 것으로 읽힐 수 있게 문장을 묶었다. 따라서 특정 용어 개선만으로 전반적인 의미 보존이 나아졌다고 판단하지 않는다. v1/v2 지침은 docs/research/prompts/에 연구 후보로 보존했다.

docs/research/lifecycle-transfer-b334-2026-12-04/experiment.json 및 criteria.csv에 입력/출력 식별, 선택 기준 수동 검토, 호출 시간·토큰을 기록했다. 자동 연구 계측은 계속 갱신된다. Java 회귀103(373개 중365통과8skip), Python42 기존 검증 유지. 이번에는 운영 코드 변경이 없어 회귀를 반복하지 않았다. 서버·계정·키·503 재시도·프론트·1/2단계 분리를 유지한다. 목표 미완료. 다음 연구는 특정 번역 표현을 계속 덧붙이는 것보다 조건·대상·시점의 연결 보존과 읽기 유용성을 함께 검증해야 한다.


### 2026-12-04 R2-B335: 현재 운영 해설 경로의 전체 문서 기준선

직전 B334의 상태명 보완은 새 누락·수식 범위 오류를 만들었다. 연구 지침과 운영 구현의 차이를 확인하기 위해 기존 Rust 1.85 원문 103블록을 현재 GeminiNarrativeReader로 실제 호출했다. 운영 서버를 호출하거나 재시작하지 않고 연구 실행기의 production-narrative 계약으로 실행했다. 무료 existing/3.1-lite HIGH, 1HTTP200, 작업21.687초, 입력5386·출력2608·추론2639토큰. 세션18210 종료코드0을 확인했다. 7단위12해설문단 구조 통과. 원문 추출·브라우저 통합 성공을 뜻하지 않는다.

기존 사전 선택7기준을 같은 기준으로 수동 대조:5보존, use<..> 적용 조건1손실, async캡처 빌림 불가를 어려운 경우로 완화한1항목 유보. 전체 정확도나 모델 순위로 표시하지 않는다. 추가로 unsafe 함수3개 이름 누락, default-features=false 대상 및 nested include! 경로 변경 미설명, HOME 환경 변수 조건 추상화, 합니다체가 확인됐다. ID 연결 통과가 내용 보존을 뜻하지 않는 문제가 현재 운영 경로에도 남아 있다.

docs/research/production-baseline-b335-2026-12-04/ 에원문·실제응답 근거와 평가CSV, 시간·토큰, 입력/요청/결과 해시를 저장했다. production-narrative task.promptSha256는 빈 overlay 파일 해시이므로 실제 지침 식별자로 쓰지 말 것. 별도 effectiveSystemInstructionSha256 및 실제 requestSha256를 보고서에 기록했다. R2누적836작업956HTTP. 이번에는 운영 코드를 변경하지 않았고 Java회귀103/Python42 이전 검증을 유지한다. 서버·키·계정·503·프론트·1/2단계 보존, 목표 미완료. 다음은 목록 항목 소유권 후보를 전체 문서와 일반 글에서 검증하되 조건 보존·읽기 유용성·새 오류를 함께 평가한다.


### 2026-12-04 R2-B336: 전체 문서 목록 슬롯과 선택 결합 후보

B335 운영 기준선에서 빠진 목록 조건을 보존하기 위해 동일 Rust 원문103블록을 제목 구조 내 HTML li별 내부 슬롯으로 나누었다. 73슬롯이며 UI 스크롤 단위와 별개다. 모든 원문 텍스트 동일 확인, 생성 경계와 메타데이터를 r2-b336-slots.json에 저장. 슬롯별 정답을 주지 않았다. 무료 existing/3.1-lite HIGH 첫 constrained 요청은1HTTP400 INVALID_ARGUMENT으로 실패했다. 34,023바이트 스키마가 원인일 가능성은 있으나 상세 오류가 없어 확정하지 않는다. 세션77956 종료 확인.

동일 contents에서 API 스키마를 빼고 JSON 형태 안내를 추가한 json-only 비교는1HTTP200,35.082초,입력6026·출력7080·추론4812토큰,73슬롯 구조 통과. 서버의 소유권·완전성 검증은 그대로다. 두 요소가 함께 달라 단일인과 비교가 아니다. 세션68639 종료 확인. 실패 요청 토큰은 미보고이며0으로 계산하지 않는다.

use<..> 조건/unsafe 함수 이름3개/default-features=false/nested include! 상대경로는 보존됐지만, cargo fix 결과가 추천이 아니라는 한계가 빠졌고 async의 빌림 불가를 더 효과적으로 완화했다. home_dir의 Windows HOME 조건/호환성 이유도 빠졌다. 해요체를 지켰지만 API별 같은 문장을 반복해 번역목록에 가까워 읽기 유용성은 미달이다. 전체73슬롯 방식을 운영 채택하지 않는다.

오프라인 hybrid는 B335의 원문 li2개 이상을 참조하며 내부 슬롯이 정확히 분할하는4개 해설문단만 교체했다. 기존7개 화면 단위·제목·원문ID 및 나머지8문단 객체가 그대로인지 검사했다. r2-b336-hybrid.json에 조립 근거를 저장. 전체생성비용을 실제 절감한 호출이 아니며, 반복 설명·말투 혼용이 남아 운영 후보로 미승격. docs/research/full-item-slots-b336-2026-12-04/ 에평가·시간·토큰·해시저장. R2누적838작업958HTTP. 운영코드 변경없음/Java회귀103/Python42 기존검증 유지. 서버·계정·키·503·프론트·1/2단계 유지, 목표 미완료. 다음은 이미 보존된 일반 해설을 재생성하지 않고 목록만 최소 범위로 생성·자연스럽게 묶는 방법을 검증하되 원문처럼 짧은 문장을 재생산하는 것을 최종 성공으로 삼지 말 것.


### 2026-12-04 R2-B337: 새 일반 보도 원문의 서사·조건 보존 비교

NASA Parker Solar Probe 2024-12-27 보도를 새로 검색·다운로드했다. entry-content의 p/h2/h3 25블록 중 끝의 작성자/언론연락처2개를 메타데이터로 제외하고 반복 인용·발언자 표시를 포함한23블록을 보존했다. 사진/영상 내용을 추정하지 않았고 연구용 selector이므로 브라우저 추출 검증이 아니다. r2-b337-prepare.py/extraction.json에 경위 보존. 생성 전에8개 기준을 정하고 모델에 제공하지 않았다.

existing무료3.1-liteHIGH로 운영 production-narrative와 간결한 semantic-groups 후보 비교. 첫 후보는 연구 안내의 endSourceId가 실제sourceIds계약과 달랐으며 인물명/직함section5/6누락으로UNIT_COVERAGE실패. 이를 삭제하지 않고 r2-b337-compact로 보존했다. 안내를 바로잡고 ID 소속 안내를 추가한 corrected는 구조통과(semantic_groups_validated는 의미인증아님). 총3작업3HTTP200,세션15720/96784 종료확인.

운영은5단위5해설문단11.417초,입력3140·출력1118·추론2927토큰. 수정후보7단위7문단14.032초,입력2044·출력1594·추론3588토큰. 둘 다 해요체와 흐름은 비교적 자연스럽지만 방열판 예상1800F/저밀도조건·자료전송가능위치 조건 누락. 후보는3개월궤도와주임무잔여기간을 복원했으나 Szabo의 추가자료기대를 이미 얻은 이해처럼 바꾸고 스위치백의 광구기원을 생략했다. 특정7~8기준만으로 전체품질 점수나 모델우열을 말하지 않는다.

docs/research/prose-transfer-b337-2026-12-04/ 에실제원문/출력연결·선택8기준·호출토큰·해시·실패포함기록 저장. 운영과 후보의계약/직렬화/지침이달라프롬프트길이단독효과인증불가. R2누적841작업961HTTP. 운영승격없음/운영코드변경없음/Java회귀103/Python42이전검증유지. 서버·키·계정·503·프론트·1/2단계 유지,목표미완료. 다음은 읽기 흐름이 양호한 운영 해설에서 누락된 조건만 보완하는 선택수정을 일반 글에서도 검증하고,정상 문단과발언시제를보존할것.


### 2026-12-04 R2-B338/B339: 일반 글 선택 교정과 수정 대상 식별자

B337의 NASA 일반 보도 운영 해설을 전체원문과 함께 검토했다. B338은 사람이 진단한 정답/위치를 주지 않고 기존 기계적 숫자 힌트만 사용했다. 두 모델의 요청 바이트 동일 확인. existing무료3.1-lite는17.077초1HTTP200으로1800F예상온도와zigzag표현2곳 수정. 단위·제목·원문ID보존/3문단완전동일.3.5-lite는503후200(2HTTP)에서3교정을 제안했으나 oldText의 ‘견딜 수 있도록’을 ‘견디도록’으로 바꿔EDIT_OLD_TEXT_MISSING으로 전체 적용 거절. 원문 첫 별탐사임무를 여러임무중하나로 옮긴 모호함도 이 모델은 발견했지만 두 모델 모두3개월궤도/주임무기간/전송위치 조건은 놓쳤다. 숫자힌트3.8의version_like분류는거리임에도기계적으로붙은것이므로의미판정으로취급금지. 세션5814종료확인. docs/research/selective-prose-review-b338-2026-12-04/기록.

연구전용 NarrativeEditTargets와실행기옵션editTargetReferences 추가. 서버가 초안에편집대상ID·소유문단·정확한텍스트를제공하고 모델은oldText대신targetId선택. 서버가문자열복원후 기존원문인용·소유권·유일성·중첩검증을그대로수행. fuzzy대입없음,중복동일문장모호성도여전히거절. editSourceReferences와동시사용불가. 운영경로에연결하지않았다.

새테스트4개:정확한복원/소수점/공백·미수정텍스트보존,없는대상·타문단·중복·oldText추가거절,잘못된원문·반복문장거절,빈수정동등성. 회귀104는BreakIterator가숫자로시작하는다음문장을앞문장과합쳐새테스트1실패. 공백이따르는종결구두점/줄바꿈기반편집조각으로수정하고전체재검증:회귀105총377개369통과8skip0실패/오류,bootJar성공. 이는의미문장분석아니며약어/인용에서불완전경계가능. 기존Python42검증유지.

B339같은초안에3.5-liteHIGH실호출1HTTP20017.532초,입력5564·출력241·추론4516. targetId로1개문장선택후1800F예상온도보완에적용성공. exact오프라인재적용과실제patched객체전체동등검사. 다른4문단및대상문장외문자열·제목·원문ID완전동일. 낮은밀도/궤도/전송위치조건누락은남아의미완전성인증아님. 한표본으로교정프로토콜의품질/속도우위단정금지.세션64197종료확인. docs/research/edit-target-references-b339-2026-12-04/에검증·해시·토큰저장. R2누적844작업965HTTP. 서버·키·계정·503·프론트·1/2단계유지,목표미완료. 다음은교정전송문제와별개로비숫자조건/이유누락을자동발견하는능력을강화하고정상글과과잉교정도함께검증할것.


### 2026-12-04 R2-B340~B342: 고정 원문 검토 목록과 교정 단계의 잘못된 보존 판단

B340은 B153의 기존 일반 coverage 지침을 바꾸지 않고 B337 운영 해설5개와 원문동일 대조군1개를 검토했다. 모델은 모든 항목을 represented로 내고 여러 원문ID를 아예 제외해 SOURCE_COVERAGE_CONTRACT 실패. 이것은 단순히 조건을 못 찾는 것뿐 아니라 이미 표현된 일부를 골라 검토할 수 있다는 문제다. 세션20965 종료확인.

B341은 서버가 원문을 손실 없는40개 텍스트조각으로 나누고 원문동일대조군1개를 추가했다. 날짜약어 등을 보수적으로 남긴 연구용 경계/코드포인트offset과23개원문↔5개해설 매핑을 보존했다. source-support 계약을 역방향(원문 조각이 해설에 표현됐는지)으로 사용하여41개키를 고정. 실호출은 전부 응답하며 구조 통과했다.3개월주기/남은주임무기간/1800F예상온도 누락을 찾았지만 전송가능위치조건은 supported로 오판. 황금시대/기념비적 같은 수사도not_stated로 찾았는데 문자 그대로 부재인것과 복원해야할오류는 구분해야 한다. 원문동일대조군은supported; 자연스러운바꿔쓰기오탐률입증아님. 세션22332종료확인.

B342는9개not_stated결과를 사람이 골라내지 않고reviewHints로 변환하여targetId교정으로전달했다. edits빈배열과전체preserved를 반환. ‘최적궤도’로반복주기·주임무유지기간이보존됐다고,설계2600F로예상1800F까지설명됐다고 잘못판단했다. candidate-4의draftQuote는다른문단에서가져와HINT_REVIEW_CONTRACT실패; 이구조실패와별도로의미판단도잘못됐다. 수정결과적용없음. 세션92936종료확인.

세작업모두 existing무료3.1-liteHIGH/각1HTTP200. 총3작업3HTTP추가,R2누적847작업968HTTP. docs/research/coverage-to-repair-b340-b342-2026-12-04/ 에탐지/교정평가·모든고정목록판정·토큰·해시저장. 역방향검토의sourceCount6은해설입력개수이며원문23블록과혼동금지. 운영코드변경없음/Java회귀105377개369통과8skip/Python42기존검증유지. 서버·키·계정·503·프론트·1/2단계유지,목표미완료. 다음에는‘내용이없음’탐지,독자이해에필요한정보선별,정확한복원을구분하고 포괄요약을구체조건보존근거로인정하는교정단계오류를검증할것. 검토단계를늘리기만해서완성도가오른다고주장하지말것.


### 2026-12-04 R2-B343/B344: 조건 대조본과 원문 삭제 없는 추가 전용 보완

B343은 ‘같은 주제≠같은 조건’과 구체조건 반사실 점검을 지침에 넣고 실제초안/사람이조건3개를보완한대조본을 비교. 대조본은전체정답아니며 section8주기·거리·주임무기간 및section10예상온도·저밀도만보완했다. 모델에는대조군표시/평가정답미제공. 두실호출모두hintReviews가수정전/없는문장을수정후근거로인용해HINT_REVIEW_CONTRACT실패. 실제초안의예상온도교체문은기존실온유지정보도삭제했다. 대조본에서는3조건을preserved로알아봤지만수사확장등다른변경제안. 세션62071종료확인, docs/research/condition-counterfactual-b343-2026-12-04/기록.

연구전용 NarrativeEditTargets에입력appendOnlyEdits추가:모델은addition만반환하고서버가정확한기존문장뒤에붙임. newText교체payload/빈추가문거절,기존타깃·원문근거검증유지. 잘못된기존문장의모순교정은이경로로하지않는다. 새테스트1개가정확한기존문자/공백보존및교체payload/빈문자열거절을검증. 전체회귀106:378개370통과8skip0실패/오류,bootJar성공. 세션11328종료확인. Python42이전검증유지.

B344는동일실제초안/부분보완대조본에추가전용보완을실호출. reviewHints를context.reviewCandidates참고자료로전달하고 모델의hintReviews복사인증은요청하지않는다. 검토완료/의미인증을자동부여하지않으며미보완후보는미해결이다. 두작업각1HTTP200구조통과,8.604초/12.533초. 실제초안은1800F예상온도와태양에너지입자발견보완,기존실온유지문장보존. 궤도주기/주임무기간/저밀도/전송위치는여전히미보완. 대조본에서는보완된3조건을건드리지않았지만APL역할위치/태양풍정의/코로나체류내용추가;태양풍문장은기원연구반복과현재진행표현주의. 원문·제목·참조·미수정부분의모든문자가그대로인지오프라인삽입재현과전체객체동등검증. 추가자체의사실성·시제·중복이안전하다는보장은아님. 세션92312종료확인. docs/research/addition-only-b344-2026-12-04/기록.

두배치합4작업4HTTP추가,R2누적851작업972HTTP. 서버·키·계정·503·프론트·1/2단계유지/운영미적용/목표미완료. 다음은추가전용보완의원문보존장점을유지하면서발견된중요조건을누락없이선택하고수사확장·중복·시제강화를줄이는방법을다른실제자료와정상바꿔쓰기대조군에서도검증할것.


### 2026-12-04 R2-B345: 동일 요청의 모델별 추가 보완 비교

B344의실제초안/부분보완대조본·지침·설정은그대로두고existing무료3.5-liteHIGH로비교했다. 모델endpoint외요청body바이트는3.1실험과각각완전동일. 실제초안은1HTTP20019.763초,입력5753·출력1028·추론5304토큰.3.1의8.604초/출력282·추론2962와비교해더많은조건을복원하지만시간·토큰도증가.3개월주기·거리조건과1800F·저밀도복원. 남은주임무기간을‘1차임무기간내내’로옮긴범위모호성,another vantage point→관측시점의명료성문제는남음.

대조본은2HTTP503으로실패(7.289초),원장을유지하고별도동일요청반복을한번더실행해1HTTP20018.009초성공. 세션45639/9877종료확인. 보완된3조건을변경/중복추가하지않았으나APL과거설계·제작과현재운영을‘설계,제작및운영하고있어요’로묶어시제변경위험,workedoninstrument를장비개발참여로좁힌해석이확인됨. 원문문장보존을해도추가문오류는가능. 원본실행이복원한입자발견은대조본실행에서다시빠져출력변동성도있음. 전송위치조건은미해결.

docs/research/matched-model-repair-b345-2026-12-04/ 에실패포함5행모델비교CSV·수동검토·해시·정확한삽입재현검증저장. 하나의기사와부분보완변형1개이므로독립문서2개/모델순위/통계적성공률로표시금지. 실패토큰은null로유지. 기준생성11.417+탐지24.676+3.5보완19.763=55.856초는개별관측시간합이며실서비스종단간측정아님. 이번추가3작업4HTTP,R2누적854작업976HTTP. 코드변경없음/Java회귀106378개370통과8skip/Python42이전검증유지. 서버·키·계정·503·프론트·1/2단계유지,운영미적용/목표미완료. 다음은동일입력모델비교를과대일반화하지말고추가문의시제·범위·발언자귀속검증과다른실제자료의정상바꿔쓰기대조군을강화할것.


### B346 추가문 원문 충실도 검증 (2026-12-04)
- B344/B345 실제 추가문 15개 + 정상 바꿔쓰기 3개 + 인위적 오류 3개를 동일 요청 본문으로 Gemini 3.1/3.5 Flash Lite에 비교. 모두 1 HTTP 성공, 각각 15.371초/7.285초.
- 두 모델 모두 정상 대조군 3개 승인·명확한 오류 3개 거부했으나 실제 추가문 15개는 모두 승인. ‘대부분의 중요 과정→가장 중요한 과정’, ‘장비 관련 작업→장비 개발’도 놓침. 자동 품질 승인 게이트 미채택.
- 보고서: docs/research/addition-support-b346-2026-12-04/experiment.json, model-comparison.csv. 토큰/실패/재시도 원장 자동 수집 유지. 구조 성공률을 답변 정확도로 제시하지 말 것.
- 운영 서버·키·503 재시도·프론트 변경 없음. 이번은 연구 자료만 추가, 최신 코드 회귀 검증은 reg106(378개/370통과/8건너뜀). 원문 분석 품질 목표 계속 진행 중.


### B347 의미 축 검토 및 소규모 대조 (2026-12-04)
- 수량·시제·기간·역할·조건을 직접 대조하는 일반 지침을 추가해 B346 전체 21개 재검토: 판정 변화 없음.
- 같은 지침으로 후보 1/10/13/21 네 개만 검토하니 대부분→가장 변경은 not_stated 검출, 정상 대응문은 supported. 장비 관련 작업→개발 단정은 여전히 놓침.
- 단일 호출이며 사용 원문도 줄어든 실험이므로 후보 수 감소 효과나 재현성 확정 불가. 다음은 독립 자료 및 반복 검증 필요. 운영 자동 승인 게이트 미채택.
- docs/research/semantic-axis-review-b347-2026-12-04/experiment.json 및 calls.csv에 실제 호출·토큰·판정 저장. 기존 서비스 코드 변경 없음.


### B348 소규모 검증 재현성과 다른 자료 적용 (2026-12-04)
- B347 소규모 후보 4개를 동일 요청 본문으로 2회 추가 실행. 총 3회에서 수량→최상급 변경 3/3 검출, 역할 구체화는 1/3만 검출. 정상 대응문 6/6 승인. not_stated/contradicted 구분도 흔들림.
- 고정 B347 지침으로 Rust 공식 글 section-64의 사람이 만든 대조문 4개 검사: 사전 기대 4/4 일치. 단일 문단·명시적 조건 오류이므로 실제 생성문 품질 정확도로 일반화 불가.
- docs/research/support-repeat-transfer-b348-2026-12-04/experiment.json 및 calls.csv. 운영 승인 게이트 미채택. 다음은 주장별 원문 표현 추출과 역할·조건 함의 검사 분리 검토. 서비스 코드/서버/키 변경 없음.


### B349 후보·원문 구절 직접 대조 (2026-12-04)
- B347 지침에 후보구절/원문구절의 정확한 인용 쌍을 요구. 소규모4·전체21 각각 실호출. 총25쌍 모두 원문·후보에 존재하는 연속 문자열임을 오프라인 확인. 인용 정확성은 의미 함의 증명이 아님.
- 소규모에서 수량 변경 및 역할 구체화 검출, 정상2개 승인. 전체에서는 수량 변경만 추가 검출, 역할 구체화는 정확한 인용을 보고도 승인. 수량 오류를 contradicted로 과하게 판정하는 문제 지속.
- 후보마다 한 쌍만 반환하므로 복합 문장의 주장 전체를 검토했다는 보장 없음. 다음은 명시적 주장별 대조 및 범위 누락 검토. 자동 운영 승인 게이트 미채택.
- 보고서 docs/research/quoted-support-b349-2026-12-04/experiment.json, calls.csv. 감사 스크립트 tmp/quality-research-2026-12-03/r2-b349-audit.py. 운영 코드·서버·키 변경 없음.


### B350 복합 주장 분해·인용 대조 실패 (2026-12-04)
- 기존 source-fidelity의 relationReview+quotedEvidence로 B349와 같은 소규모4/전체21 검사. 두 호출 모두 QUOTE_MISMATCH로 거부. 원문·후보에 없는 ... 삽입으로 정확한 인용 실패. 실패 출력은 의미 진단에만 사용, 승인·부분 적용하지 않음.
- 소규모에서 역할 단정을 별도 주장으로 분리하고도 consistent 승인. 전체에서는 모든 후보를 1개 관계로만 반환해 수식어 주장을 누락. 수량 오류까지 승인. 구조 스키마·분해 지시만으로 의미 검토 보장 안 됨.
- docs/research/claim-relations-b350-2026-12-04/experiment.json, calls.csv. 호출 성공과 분석 승인 실패를 분리 기록. 다음은 주장 목록 보존을 별도 단계로 검증하고 근거 참조 방식을 검토. 운영 코드·서버·키 변경 없음.


### B351 판정을 분리한 주장 목록 검사 (2026-12-04)
- 원문4문단/해설6문장을 별도로 source-bound-frames 추출. 상대 텍스트·판정 없음. 두 호출 구조 통과.
- 원문 역할은 attribution 안에만 남고, 해설 역할·직함은 identity target에 묶임. 설계·제작·운영 시제도 분리 안 됨. 원문 section-8 궤도 거리/열 안전 조건은 frames에서 누락.
- 프로그램의 전체 문단 앵커 복원은 출처 소유권만 보장하며 의미 보존·주장 완전성 보장 아님. 생성된 중간 목록을 원문 대신 검증 근거로 쓰지 않을 것. 운영 미적용.
- docs/research/independent-inventory-b351-2026-12-04/experiment.json, calls.csv. 다음은 원문을 유지한 국소 대조 검사 검토. 운영 코드·서버·키 변경 없음.


### B352 생성 단계 의미 범위 보존 지침 비교 (2026-12-04)
- B345와 같은3.5 모델·원본/대조 초안·추가 전용 계약에 역할/시제/기간/수량/가능성 범위 보존 지침 추가. 원본4추가문 구조 통과, 남은 기간·예상1800F·대부분 표현 개선. 중요 누락 전체가 해결된 것은 아님.
- 대조 초안은 REPAIR_CONTRACT 실패: section7 인용 불일치. 추가3개 모두 말하며/언급하며로 끝나는 불완전 문장. worked on instrument→장비 연구, vantage point→관측 지점으로 의미 구체화 재발. 부분 적용 안 함.
- 지침 운영 미채택. docs/research/conservative-additions-b352-2026-12-04/experiment.json 및 calls.csv. 다음은 완결된 추가문 계약과 구체적인 실패 진단에 따른 국소 보정 검토. 운영 코드·서버·키 변경 없음.


### B353 추가문 오류 진단 개선·실패 출력 보정 (2026-12-04)
- 연구용 NarrativeEditResearch에서 출처 없음/문단 소유권 위반/빈 인용/인용 불일치를 구조 위치와 함께 분리 기록. QUOTE_MISMATCH /edits/N/sourceQuote. 원문·출력 텍스트를 오류 메시지에 노출하지 않음. 관련 회귀 테스트 추가.
- 전체 백엔드 reg107: 379개 중371통과8건너뜀, 실패/오류0, bootJar 성공. docs/research/backend-regression-107-2026-12-04.json.
- B352 실패 출력에 기계 인용 진단과 명시된 사람의 문장조각 피드백 제공. 2회HTTP, 9.926초, 구조검증 통과. 추가문2개는 완결되었으나 장비 관련작업→장비 연구, vantage point→관측 지점 의미 구체화 잔존. 생성물 운영 미채택, 진단 코드만 유지.
- docs/research/diagnosed-addition-repair-b353-2026-12-04/experiment.json, calls.csv. 운영 서버·키·503재시도·프론트 변경 없음. 의미 품질 목표 계속 진행 중.


### B354 한국어 사용자 기사 운영 경로 재점검 (2026-12-04)
- 저장된 naver215/0001274787 원문16개에서 preparedUnits 제거, 실제 GeminiNarrativeReader로3.1/3.5 비교. 사이트추출/외부검증 실험 아님. 평가8축 사전 저장.
- 3.1은13.175초1HTTP이나 UNIT_COVERAGE /readingUnits/2/endSourceId 실패(end9,16,15 재배열). 성공 집계 금지. 3.5는23.836초1HTTP,3묶음4문단 반환.
- 3.5 기타법인 범위·수치·정책조건·계획은 대체로 보존, 원문 결과로보인다/평가받는다를 때문에/역할을했다로 강화. 현재까지 기간종료점 생략,79.747조를80조원대로 표현한 문제도 있음. 연구원 귀속 유지하나 본다의 추정성 약화.
- 다음 우선순위는 원문 추정·평가·전망의 확실성 보존. docs/research/korean-production-baseline-b354-2026-12-04/experiment.json, calls.csv. 운영 코드·서버 변경 없음.


### B355 실제 해설 지침의 추정·평가 보존 보강 (2026-12-04)
- main/resources/prompts/reading-narrative.ko.txt에 추정원인/평가/인물전망 보존 및 확정값을 일괄추정화하지 않는 기준 추가. 워크트리에 유지, 운영서버 재시작 없음. 이전/후보 프롬프트 tmp r2-b355-prompt-before/candidate.txt 보존.
- reg108 전체379개:371통과8건너뜀, 실패오류0, bootJar성공. 같은 한국어 기사 실제경로에서3.1=27.003초2HTTP,3.5=10.058초1HTTP 구조통과. 원인추정·평가 표현 개선, 확정수치/시행조치 불필요한 추정화 없음.
- 중대잔여:3.1은 첫출력부터 원문없는2024년1월2일부터/12월2일까지 생성, 구조수정후에도잘못된연도·시작일 잔존. 3.5집계종료2일/이날까지 생략,연구원본다의강도약화. 단일호출로효과/회귀인과확정불가. 전체품질완료아님.
- docs/research/epistemic-preservation-b355-2026-12-04/experiment.json,calls.csv 및 backend-regression-108-2026-12-04.json. 다음은 날짜기준점/기간종료보존:관련없는과거연도로올해를추론하지않기,제목도동일검증.


### B356 상대 날짜·기간 보존 지침 및 대조 실험 (2026-12-04)
- 실제 reading-narrative.ko.txt에 사건별날짜연결/근거없는연도·시작일금지/누적·비교기간종료보존/제목동일기준 추가. reg109:379개중371통과8건너뜀,실패오류0,bootJar성공. 워크트리유지,서버재시작없음.
- 원본3.1/3.5 모두근거없는연도생성없고2일까지누적·6월23일부터종료일비교보존. 추정·평가유지. 단일실험효과확정불가.
- 실험용발행일2026-12-02추가대조군(실제발행일아님)3.1은6월23일을연고점다음날이아닌연고점당일로변경,비교종료일생략·원인추정약화. 숫자보존≠사건관계보존.
- docs/research/relative-date-preservation-b356-2026-12-04/experiment.json,calls.csv. 실제요청context기록. 다음은날짜와사건관계대조검증.계정·키·503재시도변경없음.


### B357 날짜-사건 대조 및 국소 보정 실호출 (2026-12-04)
- B356 실제 날짜오류문장+사람수정문+합성대조6개, 고정B347지침으로31/35검사.31기대8/8,35기대5/8:정상축약2개를not_stated로오판,모순1개도not_stated. 실제오류/수정문쌍은양모델정확. 전체성능수치아님.
- 31의실제오류진단만원문·초안과함께전달해최소편집. 사람정답문미제공.5.236초1HTTP,검증통과.연고점당일→다음날로복원. 전체draft오프라인재생비교로해당1문장외완전보존확인. 비교종료이날까지누락은잔존.
- docs/research/date-event-repair-b357-2026-12-04/experiment.json,calls.csv. 자동검증게이트운영미채택. 운영코드추가변경·서버재시작없음.


### B358 집계 기간과 전체 문맥의 간섭 (2026-12-04)
- B357수정후실제문단/사람이종료점만추가한대조/전체해설/발표일-조사기간합성대조로검사.31·35모두문단단독에서는종료일없음검출,전체해설에서는다른누적집계의2일까지를비교기간에결합해명시됐다고허위설명.
- 실제전체해설에6월23일부터이달2일까지연결표현없음확인. 문맥상추론가능성은있으나명시내용보존검증과다름. 숫자유무만아닌수치·사건별기간소유관계필요.
- docs/research/cutoff-context-b358-2026-12-04/experiment.json,calls.csv. 자동게이트미채택. 운영코드변경없음.


### B359 상대 날짜 표면 누락 단서 보강 (2026-12-04)
- NarrativeLiteralAudit에서 다음날/이전날/전날/당일/이날/그날/같은날/익일 및부터·까지·이후·이전을 source연결해설범위로비교. relative_day_surface 단서만추가. 공백/굵게/인라인코드정규화.
- GeminiNarrativeReader의 literal-review observer 진단만변경. 차단·자동수정·UI표시·추가호출없음. 동의어바꿔쓰기오탐과동일표면관계역전미검출도테스트명시. 같은해설문단에다른원문내용이합쳐지면소유관계는여전히모호.
- reg110 전체382개중374통과8건너뜀,실패오류0,bootJar성공. API호출0. docs/research/relative-day-hints-b359-2026-12-04/experiment.json 및 backend-regression-110-2026-12-04.json.서버재시작없음.


### B360 상대 날짜 단서 유무의 실제 보정 대조 (2026-12-04)
- B357보정후종료점만빠진초안에서모델진단제거,같은prompt/model/reviewUnit2에literalAuditReview false/true 비교. 두경로모두이날까지복원·다음날관계유지·한문장만교체. 전체draft재생비교로다른내용완전보존확인.
- 단서없는경로도성공했으므로새단서의추가성능효과입증아님. 단서는2일/2일까지같은표현차이도포함하고검토대상외unit단서도있으나모델은범위밖수정없음. 사람이선택한unit2국소실험이며전문자동보정증거아님.
- docs/research/relative-hint-repair-b360-2026-12-04/experiment.json,calls.csv. API호출·실패·토큰원장자동유지.운영코드/서버추가변경없음.


### B361 전체 검토와 자동 단위 순회 비교 (2026-12-04)
- 같은글의종료점누락초안/종료점보정초안에모든unit검토요청:둘다edits빈배열. 누락놓침.
- 누락초안의기존3unit을프로그램으로모두순회(사람이의심unit선정안함),각요청에전체원문/초안유지. 편집수0/1/0,unit2에서종료점·대조복원. 합친draft가해당1문장교체와완전일치확인.
- 원인추정약화는여전히미보정. 깨끗한전체글단위순회대조는아직없음. 자동품질완료아님/운영미적용. docs/research/whole-versus-unit-review-b361-2026-12-04/experiment.json,calls.csv. 조립결과tmp/r2-b361-assembled-draft.json(quality-research디렉터리안).


### B362 추정 보정 지침과 보정 초안의 안정성 (2026-12-04)
- B338검토지침에추정·평가강도보존을추가한연구prompt. 원인추정누락unit2와사람이해당추정만복원한대조초안3unit순회.
- 누락초안은평가해요→평가받아요만변경,원인추정은여전히미복원. 대조unit1/3수정없음,unit2는존재하지않는오타커자를지어내쉼표수정제안. 실제원문·초안모두커지자임확인. QUOTE_MISMATCH /edits/0/sourceQuote로차단.
- 연구지침미채택,부분조립/검증완화안함. docs/research/uncertainty-repair-controls-b362-2026-12-04/experiment.json,calls.csv. 운영코드/서버변경없음. 목표의미품질미완료.


### B363 다른 플랫폼 형식의 합성 대조 (2026-12-04)
- 한국어게시글/기술이슈/안내문각4원문으로독립합성대조작성,평가6축씩사전기록(모델미제공). 실제자료/실서비스성능통계아님. 현재실제GeminiNarrativeReader3.1경로실행.
- 게시글의인용반대의견/작성자입장/원인미확인/조건부시험유지,기술이슈의부하차이/미확정원인/운영·시험구분/재시도조건유지,안내의기간·연령예외·자격/추첨/미확정지원대체로보존.
- 잔여:기술해설의그래서가명시되지않은인과를연결. 안내에게만→에게는으로면제배타범위약화. 원문1인칭·운영자말투는의도된원문목소리와AI발화구분필요(자동오류단정안함).
- docs/research/platform-narrative-controls-b363-2026-12-04/experiment.json,calls.csv에합성원문·출력·평가보존. 짧고명확한대조성공을실제장문·댓글분석완료로일반화금지. 운영코드/서버변경없음.


### B364 동일 플랫폼 합성 자료의31/35 비교 (2026-12-04)
- B363세자료를같은실제생성지침으로3.5실행. 두모델요청JSON파싱값동일(바이트순서는다름). 각각3task구조통과,정확도100%뜻아님.
- 3.5게시글의글쓴이귀속과안내면제에게만보존이명료. 반면기술이슈내일→내일에한해로기간제한추가,이에따라인과·임의로한정추가. 3.1도그래서인과추가. 모델별일관된우월성주장금지.
- docs/research/matched-platform-models-b364-2026-12-04/experiment.json,calls.csv,model-comparison.csv. 입력/답변/추론토큰분리,미관측값수포함.3개합성자료별1작업(재시도포함)표본임명시해PPT에사용가능. 모델기본값/운영코드/서버변경없음.


### B365 연결어·배타 범위 추가 지침 실험 후 되돌림 (2026-12-04)
- 실제생성지침에인과연결어/만·한해/임의로범위보존단락추가후두모델×기술이슈·안내4작업검사. 3.5내일에한해제한은사라졌으나3.1운영rollback없음→운영조치없음확대,요청→금지명령변경,합니다말투발생.31면제에게만누락지속.
- 일관된개선증거부족으로B365새단락만정확히되돌림. B355추정/B356날짜지침및B359진단보강유지. 후보/이전snapshot tmp/r2-b365-prompt*.txt 보존. 운영서버재시작없음.
- 후보reg111및되돌린최종reg112 모두382개중374통과8건너뜀,실패오류0,bootJar성공. 최종패키지도되돌린지침으로재빌드완료.
- docs/research/connective-scope-candidate-b365-2026-12-04/experiment.json,calls.csv. 단일표본의변화를인과효과/전체성능으로일반화금지.


### B366 부정 범위·요청과 금지 검토 (2026-12-04)

- B365의 실제 생성 오류 두 문단과 정상 대조 네 개, 추가 범위·확실성 오류 두 개를 같은 합성 기술 이슈 원문에 대조했다. 호출 전 기대 판정을 고정했고 B347 검토 지침을 그대로 사용했다. 실제 플랫폼 품질 평가와 구분한다.
- 3.1/3.5 모두 실제 오류 두 개를 supported로 잘못 승인했다. “운영 환경을 되돌리지 않았다”를 “운영 환경 대상 조치 없음”으로 넓힌 내용과, 다른 제안 대신 기록을 요청한 것을 “캐시를 끄지 말라는 지시”로 바꾼 내용을 놓쳤다. 정상 대조는 각각 4/4 승인했다.
- 오류 미보고와 오류 부재의 차이는 3.1만 검출했다. 가능성을 반드시 발생으로 바꾼 문장은 두 모델 모두 문제를 찾았으나, 원문에 없는 단정(not_stated)을 원문과 모순(contradicted)으로 분류했다. 정확한 상태 일치는 3.1 5/8, 3.5 4/8이며 전체 답변 정확도가 아니다.
- 두 호출 모두 HTTP 200. 작업 시간은 3.1 7.018초, 3.5 89.649초. 입력 토큰은 각 1366, 출력은 541/525, 생각 토큰은 1541/미보고. 미보고는 0이 아니다. docs/research/scope-review-b366-2026-12-04/에 결과·호출·모델 비교 CSV를 저장했다. 연구 실행기의 누적 metrics도 자동 갱신됨을 확인했다.
- 운영 변경 없음. 최신 전체 회귀112 유지(382개 중 374통과·8건너뜀, 실패0, bootJar 성공). 서버·계정·키·503 재시도·UI 유지. 검토 모델 자동 승인 채택 안 함. 다음 과제는 전체 문단의 유창함에 가려진 개별 주장 범위를 빠짐없이 검토하되 정상 바꿔쓰기를 훼손하지 않는 방법이다. 목표 미완료.


### B367 반례 기반 검토의 제한 (2026-12-04)

- B347 기존 검토와 “원문이 참이어도 후보가 틀릴 수 있는가” 지침 추가본을 동일 16항목으로 두 모델에서 비교했다. 기존 실제 생성 오류 2개와 정상 대조, 새 합성 시설 안내·이용자 의견 대조를 포함했다. 무료 existing 계정으로 4 HTTP 호출 모두 200, 운영 적용 없음.
- 실제 문단 수준 의미 확대 오류는 네 조건 모두 0/2 검출. 새 지침도 문제 표현을 그대로 검토하지 않고, “아무 조치 없음”을 “되돌리지 않음”으로 바꿔 읽으며 승인했다. 지침 추가를 운영에 채택하지 않는다.
- 새 대조 new-candidate-1의 “예약과 관련” 범위와 장비 점검의 관계가 불명확하여 사후에 네 조건 모두 동일하게 주요 집계에서 제외했다. 호출 전 기대값과 원본 16항목 판정은 보존한다. 나머지 상태 일치: 기존3.1 11/15, 기존3.5 12/15, 후보3.1 12/15, 후보3.5 12/15. 정상 대조는 각8/8 승인. 전체 품질 정확도나 유의한 개선이 아니다.
- docs/research/counterexample-review-b367-2026-12-04/에 판단·제외 이유·시간·사용량 CSV 저장. 각 작업 시간 19.403/9.837/12.311/16.982초, 누적 metrics 자동 갱신 확인. 검토기의 해설이 그럴듯하다고 원문 연결을 인증하지 않는다. 다음은 후보의 정확한 구절을 보존하는 비교 단위로 의미 범위를 검토할 필요가 있다. 코드 변경 없음/전체 회귀112 유지. 서버·계정·키·503·UI·단계 구분 유지, 목표 미완료.


### B368 원문 보존 문장별 검토 (2026-12-04)

- 연구 실행기의 sentenceFidelity 옵션을 기존 source-fidelity 외 source-support에서도 허용했다. 기존 Java sentenceInput을 재사용하며 운영 문단/스크롤 단위는 변경하지 않았다. B367의 동일16항목을 자동21문장으로 분리해 B347지침과 두 모델로 검토했다.
- 모든16항목이 원문과 글자 단위로 정확히 복원되고 참조 소유가 유지됨을 확인했다. 양쪽 모두21문장을 빠짐없이 판정했다. 하지만 실제 생성 오류 두 항목은 모두 통과: 두 모델 모두0/2검출, 정상 대조8/8승인. 단독 문장으로 분리된 요청→금지 명령도 통과하므로 단순 분리 문제만은 아니다.
- candidate-1/s2는 여전히 두 주장이 접속되어 있다. candidate-3/s1은 단독인데도 오판한다. 검토 모델이 정확한 표면형을 보아도 함의를 과하게 받아들이는 문제가 남는다. 운영 자동 승인 기능 채택 없음.
- docs/research/exact-sentence-review-b368-2026-12-04/에 결과·복원검사·토큰·시간 CSV 저장. 각1HTTP200,12.707/6.937초.3.5추론토큰 미보고는0이 아님. 전체 회귀113:382검사,374통과,8건너뜀,실패·오류0,bootJar성공. 운영 서버/키/계정/503/UI/단계 구분 유지. 목표 미완료.


### B369 생성 예시 비교 및 구조 수정 누락 발견 (2026-12-04)

- 실제 생성 지침에 입력과 무관한 접수/승인,예상/실적,요청/심리 상태 대조 예시3개를 추가하여 B363합성 기술 이슈와 B354실제 저장 기사를 두 모델로 비교했다. 동시 baseline이 없어 단일 응답 차이를 인과효과로 해석하지 않는다.
- 기술3.1은 “운영 환경을 되돌리지 않았다”를 “진행하지 않는다”로 바꾸고 캐시 조치 미제안 이유까지 중복 처리 우려로 확대했다.3.5는 주요 조건을 보존했으나 일관된 개선 증거는 아니다.
- 기사3.1은 마지막 경계15/전체16 및 원문 이동으로 UNIT_COVERAGE실패(1호출). 기사3.5는2호출로 구조통과했지만 초기 응답에 있던82.3%가 repair에서 사라졌다. 수정 대상은3개 단위 모두였다. 참조ID가 남아도 내용은 누락될 수 있음을 실출력으로 확인했다.
- 새 예시 단락만 정확히 되돌리고 전체 회귀114 완료:382검사,374통과,8건너뜀,실패오류0,bootJar성공. 운영서버 재시작 없음. 이전 날짜/추정 개선 유지. 총5HTTP200,4작업 중3구조완료는 품질 성공률이 아니다.
- docs/research/contrastive-writing-b369-2026-12-04/에 호출·시간·토큰과 실패/한계 기록. 다음은 구조 수정이 이미 맞는 내용을 다시 쓰며 잃는 경로를 줄이는 것. 잘못된 초기 내용까지 무조건 보존하면 안 되므로, 수정 대상과 보존 가능한 구절의 소유/근거를 구분할 필요가 있다. 서버·계정·키·503·프론트·단계 분리 보존. 목표 미완료.


### B370/B371 구조 수정의 문단 보존 구현 (2026-12-04)

- ReadingNarrativeRepair의 전체 단위 교체를 부분 교체로 변경했다. Target에 editableParagraphIndexes와 uncoveredSourceIds를 제공하고, 응답은 unitId/edits(paragraphIndex,paragraphs)/additions다. 정상 구조 문단과 제목·경계는 서버가 보존한다. 누락은 추가 해설로 채우고, 잘못 연결된 문단만 교체한다. 의미 정확도 보증은 아니다.
- 서버는 수정 대상 누락·중복·금지 번호와 단위 침범·최종 원문 누락을 거부한다. B371에서는 스키마도 대상별 번호 enum/수정 없음 maxItems0로 제한했다. GeminiNarrativeReader의 내부 응답 계약만 변경했으며 프론트 결과 형식은 동일하다. additions는 단위 끝에 추가되므로 배치·반복은 향후 개선점이다.
- B370에서3.1은 수정 금지 문단을 교체하려 해 REPAIR_CONTRACT로 실패했다.3.5는 성공해 보호 문단1개를 정확히 유지했다. 지침만으로는 부족하여 대상별 스키마 제한을 추가했다.
- 최종 B371은 두 모델 모두 구조 수정 완료(각34.820/34.461초,2/3HTTP). 실제 초안/최종을 대조해 보호 문단과 제목이 그대로 유지됨을 검사했다. 두 결과 모두82.3%가 있으나 해당 교체 문단의 수치 보존은 보장하지 않는다. 과거 B369초안의 오프라인범위라면9개 중7개 보존 가능하지만 이번 초안과 동일 비교로 혼동하지 않는다.
- 의미 잔여:3.1종가 기준 누락,3.5정책·실적 영향의 추정 범위 결합과 전망 본다 약화,일부 반복. 구조통과를 품질완료로 쓰지 않는다. docs/research/paragraph-repair-b370-2026-12-04/ 및 constrained-paragraph-repair-b371-2026-12-04/에 실패 포함 기록·보존 검사·토큰CSV 저장.
- 전체 회귀116:385검사,377통과,8건너뜀,실패오류0,bootJar성공. 최초 테스트는 Java버전 불일치 getFirst 사용을 get(0)으로 수정한 뒤 통과했다. 운영서버 재시작하지 않음(코드/패키지에만 반영),계정·키·503·프론트·1/2단계 구분 유지. 목표 미완료. 다음은 교체 대상 내부에서 이미 원문이 뒷받침하는 수치·조건이 사라지는 것을 줄이고, 추가 문단의 중복/순서를 검증하는 것이다.


### B372 고정 초안의 실제 부분 수정 재현 (2026-12-04)

- GeminiNarrativeReader에 package-local repairDraft를 추가해 운영 수정 경로를 같은 저장 초안에서 시작할 수 있게 했다. 공개 API는 추가하지 않았다. 연구 작업 replayNarrativeDraft로 B3693.5 최초 초안과 B354원문을 두 모델에 동일하게 넣었다. 최초 생성은 생략한다.
- 두 모델 모두 보호 문단7개와 제목3개를 텍스트 그대로 유지했고, 수정한 문단에도82.3%가 남았다.3.1수정16.875초/1HTTP,3.5수정21.405초/2HTTP. 전체 분석 시간이나 비용으로 제시하지 않는다. 이전 전체 재작성 결과와 같은 초안이지만 지침예시도 달라 순수 인과비교는 아니다.
- 연구 원장/CSV에 generationScope(initial_and_optional_repair 또는 repair_only_saved_draft)와 replayDraftSha256를 추가했다. 기존 없는 값은null유지,실패 토큰 미보고도0으로 채우지 않는다. 보호 텍스트 해시·보존 대조·호출표는 docs/research/fixed-draft-repair-b372-2026-12-04/.
- 보호된 초기 문단의 추정 범위 약화는 그대로 남는다.3.5의 새 문장 “기간이 하반기(82.3%)였다는 점은 … 역할을 했던 것으로 평가”는 문법·지시 대상이 어색하다. 구조 보존이 의미·가독성 인증이 아님을 기록했다. 추가 요약이 뒤 단위와 반복되는 문제도 남는다.
- 전체 회귀118:385검사,377통과,8건너뜀,실패오류0,bootJar성공. 코드/패키지에 반영,실행서버 재시작 없음. 계정·키·503·프론트·외부검증2단계 구분 유지. 목표 미완료. 다음은 고정 초안 기준으로 의미상 오류와 문장 연결을 평가하되, 이미 맞는 내용을 다시 잃지 않는 국소 편집을 비교해야 한다.


### B373 의미·가독성 통합 국소 교정 (2026-12-04)

- B3723.5최종 초안 전체와, 주어·서술어/82.3관계 및 원문8추정 표현 두 부분만 사람이 고친 대조본을 두 모델에 비교했다. 모든3단위를 검토시켰고 문제 위치는 제공하지 않았다. 원문내용과 한국어 가독성을 같이 교정하는 짧은 일반지침,기존 targetId 국소편집 경로 사용.
- 실제3.1은 다른 표현 중복2곳만 고쳤고 알려진 두 문제를 놓쳤다. 실제3.5는 원문8의 단정을 결과로 보여요로 고쳤지만 어색한82.3문장은 놓쳤다. 원문8의 자사주 매입이라는 구체성은 여전히 명시하지 않아 완전한 보존 인증이 아니다.
- 대조3.1은 별도 순위 설명을 다듬고 두 교정 부분은 유지했다. 대조3.5는 정상 평가 문장을 다른 피동형으로 바꿨다. 불필요한 문체 수정이지 의미 훼손으로 과장하지 않는다.4작업 모두 구조검증 통과/각1HTTP,원문인용·편집 범위 유효. 선택한 editTargets로 독립 재적용하여 그 밖 문자열이 모두 그대로임을 확인했다.
- 시간15.242/13.949/13.155/16.921초. docs/research/local-copyedit-b373-2026-12-04/에 선택문제 해결 여부·부수 수정·사용량 기록. 일반 정확도나 모델 순위로 환산하지 않는다. 운영 자동교정 미채택,코드변경 없음/전체회귀118유지. 다음은 가독성 진단과 원문 의미 진단을 분리해 고정 초안에서 검토하고, 수정 개수 대신 실제 문제 해결과 손실을 평가해야 한다. 계정·키·서버·503·프론트·1/2단계 구분 유지. 목표 미완료.


### B374 가독성 전용 교정과 원문 비문 구분 (2026-12-04)

- B373동일 실제/대조본을 가독성 전용지침으로 두 모델 비교.3.1은 두조건 모두 해설 문장을 sourceQuote에 넣어 QUOTE_MISMATCH거부됐다.제안 일부가 그럴듯해도 적용 성공으로 세지 않는다.실제 제안에서는 정책 영향을 영향이 컸어요로 강화하는 의미 문제도 있었다.
- 3.5실제는2개 수정 중 문제 문장 구조를 다듬었다.82.3은 여전히 괄호에 남고 문장이 충분히 좋다고 단정하지 않는다. “무생물 주어는 평가받다와 호응하지 않는다”는 모델 이유는 과도한 일반화이며 교정 근거 자체도 검토가 필요하다.대조본의 이미 자연스러운 평가 문장도 비슷한피동형으로 바꾸는 불필요수정이 있었다.
- 중요 출처 재확인:문제의 하반기(82.3%)였다는 점은…평가받는다 구조는 저장 원문section10자체에 있다.해설이 그대로 물려받은 가독성 문제이지AI가 새로 지어낸 비문이라는 증거가 아니다.B372/B373보고서에도 출처설명 보완.원문충실성과읽기편함은별도평가해야한다.
- docs/research/readability-only-b374-2026-12-04/에 실패포함기록·모델표저장.적용된3.5출력은선택외문자열보존재검증.운영코드/지침변경없음,전체회귀118유지.다음은기존원문참조복원과targetId편집을함께사용해해설을원문인용으로잘못넣는오류를줄이는것.참조정확도가의미인증은아님.서버·계정·키·503·프론트·단계구분유지,목표미완료.


### B375 원문/대상 이중 참조 편집 연결 (2026-12-04)

- 연구 NarrativeEditReferences의 인용 제외 스키마를 NarrativeEditTargets와 조합했다. 두 플래그 동시 사용을 허용하며 sourceId로 원문 문단 전체 복원→targetId로 기존 해설 문장 복원→기존 편집/소유권검증 순서다. 모델이 sourceQuote/oldText를 끼워 넣으면 거부한다. 읽기 서비스 자동교정에는 연결하지 않았다.
- 원문·대상 복원,입력불변,조작된인용거부,잘못된대상·소유권거부 테스트 추가. 소유권 테스트는 전체문서가 유효하도록 구성하고 NARRATIVE_REFERENCE_OUTSIDE_UNIT 사유를 검증해 다른 오류로 잘못 통과하지 않게 했다. 전체회귀120:387검사,379통과,8건너뜀,실패오류0,bootJar성공.
- B374동일실제/대조4호출조건을 이중참조로 비교.모두구조통과,3.1인용복사실패사라짐.인용을생성하지않는구조적효과이며의미검증향상으로해석금지.원문소유및선택외텍스트보존을독립재적용으로확인했다.
- 실제3.1은 “29조…순매수한삼성전자”로행위주체모호함을더드러내고,어색한점은…역할구조도남긴다.3.5는순매수액귀속과문장구조를좀더명료하게하지만정상대조도불필요하게고친다.3.1대조의변동성→지수하락방어/이덕분에도범위를바꿀우려가있다.교정문자동채택안함.
- docs/research/dual-edit-references-b375-2026-12-04/에실패비교·원문복원해시·모델토큰CSV기록.서버·계정·키·503·프론트·단계구분유지,목표미완료.다음은참조일치와별개로교정전후의행위주체/수치대상변화를검출하고실제도움이되는교정만선별하는문제다.


### B376 실제 교정문 전체의 근거 재검토와 검토 오탐 (2026-12-04)

- B375실제교정15문장 전부와 원문그대로3대조를 B347근거검토로 두모델 비교했다.출처·원문ID만 제공하고원래모델/평가라벨은보내지않았다.
- 두모델모두 candidate1의 순매수한삼성전자 표현을 승인.문맥상 생략된 주어/목적어 해석이 가능하므로 담당AI가 우려한 모호함을 확정적 의미오류/검토미검출률로 계산하지 않는다.읽기 명료성 우려로 남기며 독립평가와 구분한다.
- candidate12 변동성완화→하락방어는3.1not_stated,3.5supported로갈림.범위해석차이이며자체로성능순위증거아님.반면candidate9에3.1이 “억원을 원으로 바꿨다”고 한 사유는 명백한오탐:양쪽52조3,548억원/29조7,718억원문자열·단위가완전히같음을코드로대조했다.이검사가전체의미정확도를인증하는것은아님.
- 원문그대로3대조는둘다3/3승인.15교정전체독립정답이없으므로전체정확도계산하지않는다.docs/research/post-edit-support-b376-2026-12-04/에모델판정·오탐증거·토큰시간저장.운영자동승인/거부미채택.코드변경없음/전체회귀120유지.서버·키·계정·503·프론트·단계분리유지.목표미완료.다음은문자·단위로검증가능한차이와해석에의존하는명료성을분리해,검토기판정의확신을과장하지않는품질선별기준이필요하다.

### 2026-12-04 Reply Guard 디자인 시안

[독립 HTML](../prototypes/reply-guard.html)은 답글 입력창 위에서 표현을 짚고 세 가지 대안을 비교해 바로 적용하거나 원문으로 되돌리는 시안이다. 찬반 예시와 일부 표현 규칙만 사용한다. 실제 AI 분석, 외부 댓글 등록, 운영 확장 연결은 포함하지 않는다. 기존 연구와 운영 화면은 그대로 유지한다. 스크립트 동작은 모의 환경에서 확인했으며 실제 브라우저 배치와 한글 입력은 확인이 필요하다.


### B377–B378 범용 문서와 누락 전용 보완 (2026-12-04)

B377 기술 이슈는 두 모델 구조 통과, NASA는 두 모델 실패했다. 3.1은 종료 경계 역전, 3.5는 누락 section-4를 빈 보완으로 남겼다. ReadingNarrativeRepair에서 수정 가능한 기존 문단이 없고 원문이 누락된 대상은 additions minItems=1을 요구한다. 회귀121:387개/379통과/8생략/실패·오류0, bootJar 성공.

B378 동일 NASA 초안 보완은 두 모델 구조 통과하고 기존 보호 문단·제목을 보존했다. 하지만 3.1은 가능성을 확인된 사실로 강화하고 장비 문단을 중복했다. 두 모델 모두 보호된 기존 문단의 목성/유로파 대상 오류를 유지했다. 구조 유효성과 의미 정확도를 혼동하지 않는다. 경계 역전·의미 보존·중복 해설은 미해결이다. docs/research/cross-platform-generation-b377-2026-12-04 및 missing-only-repair-b378-2026-12-04에 사용량과 검토 기록 저장. 연구 metrics 자동 갱신 확인. 서버 재시작·계정/키 변경·프론트 변경 없음. 503 정책, 단계1 확인하지 않음/단계2 외부 근거 분리 유지. 목표 미완료.


### B379 보완 응답의 정확한 문단 중복 제거 (2026-12-04)

B378 3.1의 장비 해설 중복은 수정 응답이 뒤에 이미 보존될 문단을 다시 반환한 결과였다. ReadingNarrativeRepair는 같은 단위의 보호 문단을 먼저 수집하고, 새로 생성된 문단의 텍스트와 순서 있는 원문 참조가 모두 정확히 같은 경우만 삽입을 생략한다. 보호 원본은 수정·이동하지 않으며 같은 텍스트/다른 근거 또는 같은 근거/다른 텍스트는 유지한다. 잘못된 형식은 검증 실패를 숨기지 않는다.

실제 B377 초안+B378 두 모델 응답을 비밀정보 없는 research-regressions/nasa-repair-echo.json으로 저장하여 Java 경로에서 재생 검증했다. API 추가 호출0. 전체 회귀123:390개/382통과/8생략/실패·오류0,bootJar성공. 의미 오류(가능성 단정, 목성/유로파 대상 혼동)는 미해결이며 보존 검사가 의미를 인증하지 않는다. 보고서 docs/research/exact-repair-echo-b379-2026-12-04.json. 서버 재시작·계정·키·503정책·프론트 변경 없음. 목표 미완료.


### B380 실제 대상·가능성 오류와 정상 대조 (2026-12-04)

B378 NASA 해설의 실제 오류 발췌2개와 합성 역할 역전1개, 정상 대조3개를 B347 원문 지지 검토로 평가했다. 두 모델 모두 오류3개를 승인하지 않고 정상3개를 유지했으나 전체 정확도 주장은 하지 않는다. 두 모델은 가능성→확정을 contradicted로 분류해 not_stated 구별이 미흡했고, 3.5 candidate-6 reason은 관리 주체를 다시 뒤집으며 정상 표현을 부정했다. 3.1은 원문 밖 목성 물성 단정을 이유에 추가했다. 라벨 성공만으로 검토 설명과 자동 교정을 신뢰하지 않는다.

3.1 첫 요청90.014초 timeout 후 재시도 완료. docs/research/entity-modality-review-b380-2026-12-04에 원문/판정 조건·호출·토큰·지연·검토 결함 기록, 누적 metrics 갱신. 운영 코드 변경 없음, 전체 회귀123 유지. 서버·계정·키·503·프론트·단계 구분 유지. 목표 미완료.


### B381 전체 해설의 최소 의미 교정과 숫자 힌트 분리 (2026-12-04)

B378 NASA3.1 결과에서 B379 정확 중복만 제거한 전체 초안과 두 알려진 오류를 고친 대조군을 두 모델로 교정했다. 모두 구조 통과. 실제 초안 두 모델은 가능성 단정을 복원했으나 목성/유로파 대상 혼동은 놓쳤다. B380 짧은 후보 검토의 탐지가 전체 교정으로 이어지지 않음. 대조군 두 모델은 미리 고친 두 문장은 유지했으며, 남아 있던 worlds 범위·발언 수식 관계 등을 별도로 수정했다. 대조군은 전체 무결점 문서가 아니므로 모든 추가 수정을 오탐으로 세지 않는다.

실제3.1은 자동 literalReviewHints의06 힌트에 반응해6분을06분으로 바꾸었다. literalAuditReview=false는 별도 귀속 감사만 끄며 기존 문자열 힌트는 남는다는 사실을 확인했다. 연구 NarrativeEditResearch에 includeLiteralReviewHints=false를 추가하여 독립적으로 제외할 수 있게 했다. 기본값은 true로 과거 조건 유지. 독립 옵션·입력 불변 테스트 포함 전체 회귀124:391개/383통과/8생략/실패·오류0,bootJar성공. 모든 교정의 선택되지 않은 텍스트는 요청 target과 응답을 재적용하여 일치 확인. docs/research/minimal-semantic-edit-b381-2026-12-04에 결과·호출·토큰 기록.

다음 비교 plan-r2-b382.json과 두 case는 준비됐으나 아직 호출하지 않았다. B381와 같은 프롬프트/초안에 includeLiteralReviewHints=false만 바꾼 비교이며 힌트가 의미 오류 누락의 원인이라고 아직 단정하지 않는다. 운영 자동교정·서버 재시작·키·503·프론트 변경 없음. 목표 미완료.


### B382 숫자 문자열 힌트 제외 비교 (2026-12-04)

B381와 동일한 NASA 초안/대조·프롬프트에서 includeLiteralReviewHints=false만 바꾸고 네 실호출을 수행했다. 전송 요청의 두 종류 힌트 부재와29개 수정 대상 유지 확인. 실제 초안 두 모델은 가능성 단정과 목성/유로파 대상을 모두 수정했고, 대조군은 미리 고친 두 문장을 유지했다. 네 작업 모두6분→06분 불필요 형식 교정 없음. 각 조건1회라 인과/전체 정확도 주장 없음. 3.5 대조군이 빈 edits를 반환했으나 남은 worlds 등 오류가 있어 문서 전체 검토 완성도는 부족하다.

선택되지 않은 문자열/구조는 요청 target과 반환 newText 재적용으로 일치 검증. docs/research/no-literal-hint-edit-b382-2026-12-04에 결과·시간·토큰 기록, 누적 metrics 갱신. 코드 변경 없어 전체 회귀124 유지. 다음 plan-r2-b383.json 및 actual/control case/review-plan 준비, 아직 미호출: 기존 B365 합성 기술 이슈에서 운영 rollback없음→조치없음, 대안 요청→금지 변환을 같은 지침으로 교정하는지 확인한다. 새 holdout이 아님. 운영 자동교정·서버·키·503·프론트·단계 구분 유지. 목표 미완료.


### B383 기술 문서의 행동 범위 교정 실패 (2026-12-04)

B365 합성 기술 이슈 초안/두 오류를 고친 대조군을 B381 의미 교정 지침과 힌트 제외 상태로 두 모델에 전달했다. 실제3.1은 빈 edits, 실제3.5는4개 주변 수정만 반환하여 운영 rollback 없음→운영 조치 없음 확대 및 대안 요청→금지 변환을 모두 놓쳤다. 대조3.1은 무수정, 대조3.5는5개 문장을 바꾸며 정상 rollback 문장도 원문 순서에 가깝게 재작성했으나 핵심 의미는 유지했다. 모든 주변 수정을 오탐으로 보지는 않되 최소 교정의 과잉 변경·핵심 오류 미탐을 구분한다.

네 작업 구조 통과/각1HTTP, 비선택 문자열 재적용 일치 확인. docs/research/action-scope-edit-b383-2026-12-04에 호출·토큰·검토 저장, 누적 metrics 갱신. NASA 성공을 기술 이슈에 일반화할 수 없어 범용 자동교정 미채택. correction-regression-suite-2026-12-04.json에 NASA와 기술 사례·대조 입력 해시·의미 평가 기준을 함께 기록했다(문자열 자동 점수가 아님). 다음은 명제의 행동 범위·부정 범위·요청/금지 양태 대응이 필요하며 단순 재작성은 충분하지 않다. 코드 변경 없어 회귀124 유지. 서버·키·503·프론트·단계 구분 유지, 목표 미완료.


### B384 행동·범위 비교 검토 (2026-12-04)

source-support 연구 계약에 scopeComparison 선택 옵션을 추가했다. 후보별 원문/해설 연속 인용과 각 행동·범위를 명시하며 소유·정확 인용을 검증하지만 의미를 인증하지 않는다. 같은10개 후보(기술4+NASA6)를 기존/새 형식,두 모델로 비교했다. 기존 두 모델은 조치 범위 확대와 금지 전환을 모두 승인했다. 기존3.5는 정상 candidate-6에 없는 확인된 상태라는 표현을 이유로 거부하고 잘못된 대상 candidate-5는 승인했다. 새 형식 두 모델은 원문 인용에 ...를 삽입해 계약 실패. 거부된 결과의 진단에서3.5만 금지 전환을 발견했고, 조치 범위 확대는 둘 다 승인했다. 성공한 서비스 결과로 세지 않는다.

인용 오류를 후보/필드 위치와 SOURCE_SUPPORT_QUOTE_MISMATCH로 기록하도록 보완했고 원장에 있는 당시 SOURCE_SUPPORT_SHAPE는 소급 변경하지 않았다. 회귀126:392개/384통과/8생략/실패·오류0,bootJar성공. docs/research/action-scope-comparison-b384-2026-12-04에 검토·호출·토큰 저장. 프롬프트와스키마 함께 달라 형식만의 효과라 주장하지 않는다. 다음은 범위 확대 승인 및 후보간 혼동을 분리 진단해야 한다. 운영 자동교정·서버·키·503·프론트·단계 구분 유지, 목표 미완료.


### B385 후보 개별 검토 및 평가 모호성 점검 (2026-12-04)

B384 후보1(조치 범위),3(금지 전환),6(NASA 정상 가능성)을 각각 단독 요청으로 두 모델에 검토했다. 여섯 요청은 모두 구조 통과. 기술 두 후보는 두 모델 모두 supported로 승인하며 유추·우회 안내를 이유로 들었다. 정상 NASA 후보는 둘 다 supported로 돌아왔으나 한 번의 시점 비교로 간섭 원인을 단정하지 않는다.

평가 기준 자체도 점검했다. 조치 없음의 조치가 문맥상 rollback만 가리킬 가능성이 있으므로 이를 독립 검증된 명백 오류율로 세지 않는다. 기존 보수적 사전 기준은 보존하고 correction-regression-suite에 해석 여지 주석을 추가했다. 원문과 AI 추론을 구분해야 한다는 제품 요구는 유지. docs/research/isolated-support-b385-2026-12-04에 결과·토큰·시간 저장, 실제 요청에 후보1개만 있음 확인. 다음 plan-r2-b386.json/explicit-case/review-plan 준비됐으나 미호출: 명시적으로 모든 조치/되돌리기, 명시적 금지없음/금지의 대조로 모호성을 줄인다. 쉬운 합성 문장 성공을 실사용 품질로 보지 않는다. 코드 변경 없어 회귀126 유지. 서버·키·503·프론트·단계 구분 유지, 목표 미완료.


### B386 명시 범위 대조 및 B387 현재 생성 재검증 (2026-12-04)

B386 두 모델은 명시적으로 모든 조치/rollback,금지없음/명시적 금지의6개 사전 판정과 일치했다. 강한 단서가 있는 합성 대조이므로 일반 품질 증거가 아니다. docs/research/explicit-scope-controls-b386-2026-12-04에 기록.

B387 현재 선택형 production-narrative 경로로 기존 합성 기술글/안내문을 두 모델로 재생성했다. 기술 두 모델 핵심 수치·부하 차이·원인 미확정 보존.3.1은 무작정이라는 평가 추가 및 rollback 상태의 시점 표현이 덜 명확했다.3.5는 해당조건을 보존했다. 안내3.1은 endSourceId3,2,4 역전으로 UNIT_COVERAGE 실패,3.5는 연령 예외/추첨 조건/비용면제/미정 지원을 보존했다. 과거 실험 프롬프트의 실패를 현재 코드에 그대로 귀속하지 않는다. docs/research/current-generation-b387-2026-12-04에 호출·토큰·내용 검토 저장.

### 알려진 원문 종료 경계 역전의 제한 재생성 (2026-12-04)

GeminiNarrativeReader는 알려진 원문 ID로 된 종료 경계가 역전될 때만 기존2회 생성 한도 안에서 전체 재생성을1회 요청한다. 원문을 서버가 재정렬하거나 ID만 고치지 않는다. 원문 전체/미신뢰 초안/검증 위치를 보내 연속 범위로 다시 설명하도록 요청하며 동일 budget과503 재시도를 유지한다. 두 번째 결과도 실패하면 실제 검증 이유·위치를 반환한다. 범위가 유효한 문단 연결 오류는 기존 부분 보완 유지. boundary-repair-request/output/validation 관측 단계 추가.

Mock 경계 역전→재생성503→정상 결과 및 반복 역전2회 후실패,사용량합계·원문앵커·외부자료미전송을 검증했다. 전체 회귀127:393개/385통과/8생략/실패·오류0,bootJar성공. docs/research/boundary-regeneration-2026-12-04.json에 범위/한계 기록. 고정 실패초안으로 실모델 복구는 아직 미검증이며 재생성의 의미 품질도 별도 과제다. 운영 서버 재시작·계정·키·프론트 변경 없음. 목표 미완료.


### B388 저장된 경계 역전 초안의 실제 복구 (2026-12-04)

repairDraft가 알려진 종료 경계 역전도 공통 판정으로 처리하게 했고, 저장 초안 재검증은 실제 남은 생성1회만 사용한다. runner는 boundary-repair-request를 요청 해시로 기록한다. 반복 역전 replay1회후실패 테스트 포함 회귀128:393개/385통과/8생략/실패·오류0,bootJar성공.

B387 안내3.1 및B377 NASA3.1 실패초안을 두 모델로 재생성한 네 실호출 모두1회에 전체 원문 순서/참조 검증 통과. 실제 요청 원문텍스트·실패초안 동일성,외부sources빈배열 확인. 시간·토큰은 repair_only_saved_draft로 최초 생성비용 제외. docs/research/boundary-recovery-b388-2026-12-04에 검증 기록.

의미 품질은 미완료:안내3.1은 제출자에게만→제출자에게는 및면제해드려요로 제한·서술주체 명확성 저하. NASA3.1은 유기물/에너지원 증거까지 갈릴레오 자료로 합쳐 귀속하고 열장비 목적·레신 기대·APL역할·URL 등을 줄였다. NASA3.5는 첫 문장에서 생명체를 지탱할조건을 갖춘 것으로 가능성을 단정하고 Caltech 관리대상을 JPL이 아닌 임무로 표현했다. 주요수치보존과 의미완성도는 별도다. 이전잘못된해설의재생성영향은 가설이며 아직 비교안함. 운영서버재시작·키·503·프론트·단계구분 유지. 목표미완료.


### B389 이전 초안 텍스트 제외 후보 비교 및 미채택 (2026-12-04)

경계 복구 요청에서 이전 초안의 텍스트·제목을 빼고 실패 종료ID/오류만 보내는 후보를 비교했다. B388과 같은 두 실패초안×두 모델 네 실호출 모두 원문 순서/참조 복구 통과. 실제 요청 원문텍스트 동일성 및 초안제거 확인. 입력토큰 안내2806→2508,NASA4997→3763으로 감소했다(호출당 관측값).

의미 품질은 일관되게 개선되지 않았다. 두 안내문은 대상에게만→대상에게는으로 배타조건 명시성이 낮아졌고, NASA3.1은 증거귀속 일부를 개선했으나 Caltech가 임무를 관리한다고 바꿨다. NASA3.5는 가능성과기관관계를 보존했으나 Australia를 오스트리아로 바꿨다. 열장비 목적 등 누락도 남았다. 단일 비교로 이전초안의 인과효과를 단정하지 않는다.

후보 미채택: GeminiNarrativeReader는 r2-b389-baseline-reader.java.txt와 바이트일치 상태로 복원, 테스트도 원래 계약으로 복원했다. 제한재생성 기능 자체는 유지. 후보코드 r2-b389-candidate-reader.java.txt 및 docs/research/source-only-regeneration-b389-2026-12-04 보존. 후보회귀129 및 복원후회귀130 모두393개/385통과/8생략/실패·오류0,bootJar성공. 다음은 원문 개체/기관관계 및 배타조건 보존을 집중 검증해야 한다. 운영서버·키·503·프론트·단계구분 유지. 목표미완료.


### R2-B390~B391: 3.6 호출 재확인과 실제 원문 생성 (2026-12-04)

B390에서 과거503이던3.6이 응답해 B391에서 현재 production-narrative 경로로 NASA영문·한국어기사 저장원문 각1건을 검증했다. 확인된 무료existing만사용. 운영8080·모델설정·키·503정책 변경없음.

B390:3.6은 선택4문장에서 지명/관리대상 오류를 찾았으나 관계 오류의 contradicted 판정은 사전 not_stated보다 강했다.3.5는 관리대상 오류를 승인,3.8은503두회. 단독검토결과로 생성품질 우위를 주장하지 않는다.

B391:2/2구조통과,4HTTP 중3응답·1클라이언트시간초과. NASA총140.674초(첫90초시간초과),한국어55.030초(초기참조누락후부분복구). NASA는 호주/Caltech→JPL/장비목적/주요수치를 지켰지만 Galileo해양증거와 유기물·에너지원 가능성 증거를 합쳐 귀속·양태를 바꾸고, 인용의 이유일부 및 APL주도성을 줄였다. ‘이 moments’ 문체결함도남았다. 한국어는 사전선택6요구사항을 보존했으나 전체품질인증이나 사용자효용입증은 아니다. 기본모델전환 보류. 추가코드변경없어 전체회귀130(393/385통과/8생략,bootJar성공)이 최근기준이다.

[ B390 기록](../research/entity-model-recheck-b390-2026-12-04/experiment.json), [B391 원문대조·호출기록](../research/current-generation-b391-2026-12-04/experiment.json). 자동metrics에는 실패·토큰결측 포함누적. 다음은 과거실험중복을 확인하고 별도근거의 주체·가능성을 문장결합에서 보존하는 국소 생성설계를 비교한다. 연구목표는 미완료이며 계속 진행 중.


### R2-B392: 근거별 독립 문장 지침의 한계

기존B330연구지침을기준으로별도근거의주체·시점·확실성은독립문장에남기는범용추가규칙을비교했다. NASA전체19원문/고정5단위와새합성도서관4원문/1단위각기준·후보,총4작업/8HTTP. 각쌍실제전송contents/generationConfig동일확인. existing무료3.5-lite만사용. 운영production-narrative와다른고정단위연구경로이므로B391과직접우열비교금지.
NASA후보는갈릴레오해양증거와과학자들의유기물가능성을구분하고기관역할도더잘보존했으나달크기/내부대조·장비탐사대상·최근한정·인용이유일부·URL을누락했다. 해설5→13문단. 도서관은양쪽선택5기준보존하나후보가4원문을4해설문단으로거의반복하여독자효용개선입증못함. 기준도불필요한구성설명/이름오류등완성도낮음. 후보미채택.

[사전계획·실제요청동일성·대조·토큰](../research/evidence-scope-generation-b392-2026-12-04/experiment.json). 코드·운영서버·프론트·모델·키·503정책변경없음;회귀130유지. 다음은기존질문계획실험을검토해문장근거소유와문단재구성을분리하면서누락과원문반복을함께줄이는설계를비교한다. 목표미완료.


### R2-B393~B394: Context Guard 선택 구절 요청 계약 수정

첨부Context Guard제안을다시읽고 docs/development/context-guard-research.md 에원문해설·관점파악·원문맥락연결의사용자가치/평가구분과실제미구현범위를추가했다. 입력이본문만이라는오래된설명도선택적controlledRegions지원에맞췄다.

기존어휘+인접검색(topK8/radius2)을사용해NPS의사람이선정한기존실패anchor112를전체165원문/검색11원문으로비교했다. B3932HTTP200이나모든원문anchor를출력해CONTEXT_ANCHOR_COVERAGE실패:선택입력과모든문단출력지침이충돌했다. 거절응답을성공으로바꾸지않음.

ReadingAnchorRelationsResearch에입력기반schema(expected enum/개수,related는전체입력ID)와선택우선지침추가,연구실행기에연결. 추가검증은선택밖문맥보존·기본전체범위·입력불변·잘못된선택거절이다. 전체회귀131:394개/386통과/8생략/실패0/오류0,bootJar성공. 운영서버8080·프론트·계정·키·503·1/2단계변경없음.

B3942HTTP200/구조통과. 전체는112→113(condition)/114(scope)정상방향으로사전두관계발견,9.686초/입력9961/출력46/추론1754토큰. 검색은113과별도LongsPeak128(scope)을선택해114누락,10.398초/입력1789/출력48/추론2297. 별도대상대조를현재대상의예외로표시할위험이있다. 검색축소미채택,선택요청계약은연구경로유지. 사람이표적을선정한단회이므로전체문서정확도아님.

[실패기록](../research/context-retrieval-b393-2026-12-04/experiment.json), [수정후비교](../research/context-anchor-selection-b394-2026-12-04/experiment.json). 다음은전체문맥유지+선택anchor를새양성/음성표적에서사전기준으로검증하고,API호출을모든문단별로확대하기전지연·토큰·누락도비교한다. 원문해설및의견품질목표는계속유지하며목표미완료.


### R2-B395: 새 합성안내에서 묶음/단독·모델 대조

새도서관안내9구절에대해p1대출기간,p2반납함위치,p3회의실취소를사전선정. p1→p4범위,p3→p7늦은취소누적조건,p2음성으로평가했다. 무료existing/5작업5HTTP모두성공·구조통과. 모든실제요청원문9구절동일,3.5/3.1묶음요청JSON동일확인.

3.5묶음과단독3건모두필수2연결과음성동일. 묶음8.828초,input1122/output52/thought2381. 단독합16.494초,input3348/output62/thought3989(작업사이16초대기제외,병렬측정아님). 3.1묶음4.804초,input1122/output62/thought1750;필수2연결과음성을맞췄지만p1→p8별도분관대출규정을scope로추가. 비교라면설명가능하므로명백오류로자동채점하지않되현재대상예외로표시할위험을기록.

[사전계획·대조·모델지표](../research/context-batch-controls-b395-2026-12-04/experiment.json). 합성단회이며운영통합/모델교체없음. 코드변경없어회귀131유지. 다음은새실제자료에서선택묶음의누락/불필요연결을검증하고,같은대상제약과다른대상대조를안내에서구별하는계약을검토한다. 해설·의견품질및ContextGuard모두연구목표유지,미완료.


### R2-B396: 새 실제 GitHub 안내의 조건 연결 누락

공식 https://docs.github.com/en/repositories/archiving-a-github-repository/archiving-repositories 를웹도구로확인하고HTML을연구폴더에저장했다. lead/article-contents의p/li/h2/h3총24블록을순서대로추출,원문SHA256·취득시각·추출스크립트보존. 스크린샷/내비/푸터제외,링크라벨유지,링크외부페이지미조회. 현행운영파서시험이나사용자저장소동작이아니다.

archive-6협업변경제한에대해archive-7보관해제후변경조건을사전필수로정했다. archive-8검색가능/13Settings대체경로는자체완결된음성. 3.5묶음3구절·단독6구절한개(전체문맥24유지)·3.1동일묶음3구절을비교해3HTTP200/모두구조통과. 3.5는묶음·단독모두관계0으로필수조건누락. 3.1은6→7condition만반환하고음성두개연결없음.

시간/입력·출력·추론토큰:3.5묶음8.198초/1442·36·1991,3.5단독4.632초/1433·15·1393,3.1묶음5.363초/1442·47·1880. 묶음모델요청JSON동일/모든요청원문동일확인. 알려진필수조건단회대조이며일반정확도·독자효용인증은아니다. B395합성성공과달리3.5실제자료누락이남아단독요청확대미채택.

[원문출처·사전기준·내용대조·계측](../research/context-real-document-b396-2026-12-04/experiment.json). 기존NPS/합성/이번실제문서를향후대조군으로보존. 연구코드변경없어회귀131유지. 운영서버·키·모델·503·프론트변경없음. 다음은관계의존재/적용대상/독자안내필요성을분리하는후보를비교한다. 목표미완료.


### R2-B397: 맥락 관계의 적용 대상 연구 옵션

context-anchors 연구에선택옵션contextApplicability추가(기본false). related에same_subject/comparison/unclear를요구하고분류를미검증해석으로저장한다. ReadingAnchorRelationsResearch.schema오버로드와restoreApplicability는라벨제거복사본을기존restore로검증한후정확한인용에라벨을다시붙인다. 잘못된라벨/자기연결/누락거절,빈연결허용,기존계약과분리,입력불변검증추가. 전체회귀132:396/388통과/8생략/실패0/오류0,bootJar성공.

3작업실호출은기존원문·선택anchor·모델/사고수준동일,지침/스키마추가변경. 도서관3.1은p1→p4,p3→p7same_subject,p2빈연결,p1→p8contrast/comparison으로다른분관규정구별. NPS3.5는112→113/114same_subject발견,128없음. GitHub3.5는관계0으로기존필수조건누락그대로. 단회이며인과효과/전체성공주장안함.

[사전기준·실제요청동일성·대조·토큰](../research/context-applicability-b397-2026-12-04/experiment.json). 연구옵션유지하되운영미적용. 계정·키·503·프론트·모델설정변경없음. 다음은적용대상분류의새사례와미검출을확인하고해설의조건보존·의견분석연구에다시연결한다. 목표미완료.


### R2-B398: 전체 해설은 조건을 보존하나 관계 선별은 별도 문제

B396공식GitHub안내24원문을현재production-narrative로3.5/3.1동일초기요청JSON·무료existing에서생성했다. 2HTTP200/구조통과. 사전8기준(상태/legacy요금/SecretProtection자격/권고양태/협업권한/검색·조직대안/보관단계/해제단계)을담당AI대조에서보존. 24원문3단위,3.5해설6문단/13.218초,3.1해설8문단/15.778초. 전체의미완벽이나독자효용인증은아님.

반복권고두번출력,3.1말투혼용·복구/언제든표현,3.5비밀스캔용어·버튼라벨내마침표등편집완성도여지남음. 평문추출에서라벨과마침표의서식구별도잃어특정원인단정안함. 같은3.5가맥락연결에서는누락한보관해제조건을전체해설에는보존하여,문서미이해만이아닌관계선별과정도조사해야한다. 계약/시점차이가있어인과확정아님.

[사전기준·문장대조·토큰](../research/archive-narrative-b398-2026-12-04/experiment.json). 코드변경없어회귀132유지. 운영서버·모델·프론트·키·503정책보존. 다음은이미존재하는관계후보수집지침과안내선별지침을같은실제문서에서비교해누락단계를분리한다. 원문해설·의견분석품질목표유지,미완료.


### R2-B399: 후보 수집 지침도 상태전환 관계 누락 해결 못함

기존B128후보수집지침을B397의3자료/모델/선택anchor/applicability계약에적용했다. 실제contents/generationConfig동일확인. 3작업4HTTP(3응답1회503),2구조통과/1실패. GitHub3.5는계속관계0이므로안내선별문구만이누락원인이라는가설은지지못함. NPS는113/114유지,117예약확인서제시same_subject추가(실제캠핑예약자조건),128다른캠핑장comparison.

도서관3.1은p1→p4를scope/same_subject와contrast/comparison두번반환해중복검증거절. 자동삭제안함. 거절응답에는p5이용자의견을attribution,p9이용료/복사비를취소안내qualification으로연결한의심항목도있다. p4여러대상조건이한문단에공존하는단일라벨한계는별도검토필요하나계약위반을정상처리하지않는다.

[사전기준·요청대조·거절진단·지표](../research/context-candidate-selection-b399-2026-12-04/experiment.json). 후보미채택/운영변경없음/회귀132유지. 특정상태전환관계를강제로찾게하는지침추가는중단하고실제댓글의발언자·대상·이유보존으로돌아가관점파악품질검증을이어간다. 원문조건존재와독자안내필요성은별개이며사전필요연결도설계평가기준이지유일한정답이라고주장하지않는다. 목표전체유지,미완료.


### R2-B400: 실제 관점 경로에서 대안 수용·선호 보존 재검증

B229실제GitHub3911본문+2댓글저장원문을현재production-perspectives의3.5/3.6으로비교. 무료existing,4HTTP모두200,2작업구조통과. 두모델첫reading요청JSON동일,실제thinkingConfig없음(provider_default). 두번째clustering은모델별해석입력이달라전체요청동일이라하지않음.

3.5는comment1외부대안허용과패키지통합선호/이유를이번에는보존(B237누락과반복편차).3.6도허용을qualification,선호를position에보존하나원문의다른사용자선호일수도있다는괄호단서는명시적으로남기지않음. 둘다comment2의React19+/함수컴포넌트/두규칙제안보존,명시이유빈문자열유지(본문이유전가안함).

첫해석4필드(target/position/reason/qualification)가최종commentInterpretations와정확히동일함검사;2댓글한번씩배정/본문미배정/공개sourceAuthors문맥보존확인. 다만그룹label과대표quote만으로는외부대안수용이보이지않는다. 전체최종응답에해석배열은있으므로서버필드유실과혼동하지않는다. UI는이번에변경/검증안함.

3.5는5.144초/2HTTP,3.6은80.257초/2HTTP. 이사례에서모델전환근거없음. [사전기준·반환동일성·의미대조·토큰](../research/current-perspectives-b400-2026-12-04/experiment.json). 코드변경없어회귀132유지. 운영서버·모델·키·503정책보존. 다음은새실제댓글에서대안수용/선호및서로다른대상·조건의보존을검증하고기존복수입장연구와비교. 목표미완료.


### R2-B401: 새 실제 토론과 자동 사용량 기록

GitHub issue3753 본문+8댓글로 현재 의견 경로를 비교했다. 두 모델/4HTTP 모두 구조 성공이나 comment-8의 조건·대안 누락, 반박 댓글을 제안 그룹에 넣는 문제가 남는다. 3.5 11.583초/입력5268·출력1219토큰, 3.1 7.520초/5139·1100토큰. 추론 토큰 미제공은0이 아니다. [검토와 호출별 CSV](../research/current-perspectives-b401-2026-12-04/experiment.json). 의미 품질 완료 아님.

사용자 요청에 따라 연구 실행기의 ResearchMetrics.write는 시작과 각 작업 finally에서 models.csv/tasks.csv/attempts.csv 및 research-metrics.json을 자동 갱신한다. 위치는 tmp/quality-research-2026-12-03/metrics/. 원문·프롬프트 해시, 모델, 호출/재시도, 응답시간, 입력·출력·추론 토큰, 실패 종류를 보존한다. 자동 의미 점수는 not_scored로 유지하고 수동 검토와 구분한다. 이 자동 수집은 연구 실행 중에 적용되며 별도 상시 백그라운드 자동화나 운영 서버 전체 호출 수집을 뜻하지 않는다. API 키·계정 비밀은 공유 CSV에 포함하지 않는다.


### R2-B402~B403: 복수 입장 추출과 추론 설정 대조

B401의 실제8댓글을 기존 B98 복수입장 계약으로 다시 읽었다. B402 provider-default에서3.5는 AND→OR 조건 오류, opt-in 수용과 마지막 추천설정 입장 누락이 있었다. B403은 요청에서 thinkingConfig만 HIGH로 변경한 것을 JSON 비교로 확인했다.3.5는 semver 조건부 대안을 복원했지만 AND→OR 및 opt-in 누락이 지속됐다.3.1은 더 많은 입장을 담았으나 비추천→사용반대 강도 변경과 배경 설명→명시 이유 연결이 생겼다.4작업/4HTTP 모두 구조 성공이나 의미 품질 미완료.

[복수입장 대조](../research/multi-position-b402-2026-12-04/experiment.json), [HIGH 대조](../research/multi-position-thinking-b403-2026-12-04/experiment.json). 사용량 CSV 자동 갱신. confirmed-free existing만 사용. 새로운 운영 코드 변경·서버 재시작·프론트 수정·커밋 없음. 연구 실행 성공이며 전체 회귀를 새로 실행한 것은 아니다(최근132 유지). 다음은 기존 충실도 검사의 조건 논리/비추천 강도/이유 역할 탐지 가능성을 대조한다. 군집 오류 해결을 주장하지 않는다.


### R2-B404~B405: 실제 의견 오류의 충실도 검사

B403 실제 오류와 정상 대조, 새 장비대여 합성 문장을 포함한10개 후보를 기존 source-fidelity로 검사했다. 정답 기준은 별도 파일에 저장하고 요청에서 제외했다. B404 두 모델 모두8/10 사전 기준 일치, 변경5개 중3개 탐지/정상5개 오탐0. AND→OR 및 opt-in 허용→금지는 탐지했지만 비추천 강도 및 배경→인과 연결은 놓쳤다. 기존B257 주장 강도 계약으로 바꾼 B405도3.1은동일8/10,3.5는503두회로출력없음. API 실패와 의미 실패를 구별한다.

[기본 검사](../research/opinion-fidelity-b404-2026-12-04/experiment.json), [강도 검사](../research/opinion-commitment-b405-2026-12-04/experiment.json). 총4작업/5HTTP,3HTTP200/2HTTP503. 현재 검토는 독립 사람 평가가 아니며 비추천의 문맥적 강도는 논의 여지가 있다. k31은 강도+인과 변화를 함께 포함하므로 다음은 인과 연결을 단독 분리한 대조와 명시 인과 정상 대조로 오탐을 확인한다. 새 운영 코드 변경·서버 재시작·프론트 수정·커밋 없음. confirmed-free existing만 사용. 연구 미완료.


### R2-B406~B407: 인과 추가를 단독 분리해 검증

B405복합오류에서비추천강도변경을제외하고실제토론의병렬사실→명시인과추가만분리했다. 합성명시인과/부정/지시어목적/병렬대조9개에서3.5는8/9,3.1은9/9사전기준일치,정상5개오탐0.3.5는실제a61의인과추가를이유에서인식하면서도맥락유지라며승인했다. 같은a61만단독검사한B407도3.5승인/3.1변경판정이었다. 동일원문/후보/지침/생성설정JSON대조완료. 총4작업4HTTP200이며단회사례를모델우열이나완전한검증으로확대하지않는다.

[인과 대조](../research/causal-fidelity-b406-2026-12-04/experiment.json), [단독 재검토](../research/causal-single-review-b407-2026-12-04/experiment.json). confirmed-free existing만 사용, 사용량 자동 수집. 코드·운영서버·프론트·계정·키·503정책 변경 없음. 다음은 생성 단계의 배경/이유 구분을 기존 이유 참조 계약과 비교한다. 의미 품질 목표 미완료.


### R2-B408: 생성 지침의 이유·배경 구분 후보 보류

기존복수입장지침에배경/연혁을원인으로연결하지말고명시목적은보존하라는일반원칙을추가했다.3.1/HIGH로실제8댓글과새합성공방5댓글을대조/후보각1회,4HTTP모두200구조통과.쌍별입력/생성설정동일확인.합성에서는부임전연혁→비추천이유오류를없앴지만실제에서는오래된방식이라는평가추가와질문→제거요구강화,semver계획누락이발생했다.후보미채택. 합성에서도금지뜻아님→금지해서는안됨강화가남았다.

[비교 및 사용량](../research/reason-generation-b408-2026-12-04/experiment.json). confirmed-free existing만 사용. 합성document메타데이터는요청전정정하고capture검증. 운영코드변경/서버재시작/프론트수정/커밋없음.다음은지침추가반복보다기존source-first관계연구와독립입장/조건/부정범위표현을비교한다.의미품질목표미완료.


### R2-B409~B410: 원문 관계 추출과 소유 참조 스키마 보완

기존 sourceRelationCoverage+wordSpans로실제/합성토론을분석했다. 실제는comment-4 left에section-1참조를넣어거절,합성은구조통과했으나부정어아닙니다를제외한구절을선택했다. 스키마에서left startRef/endRef를해당원문의참조enum으로제한하고runner가분할모드를전달하도록연구코드를보완했다. 전체회귀133:397개/389통과/8선택생략/실패0,bootJar성공.

동일실제B410은10관계구조통과했으나동일인용을contrast로오분류하고마지막댓글의여러조건과대안을누락했다. 후속생성안내에미적용.3작업/3HTTP200이나1구조실패를포함한다. [B409](../research/source-relations-b409-2026-12-04/experiment.json), [B410](../research/owned-relation-refs-b410-2026-12-04/experiment.json). confirmed-free existing만사용.운영서버/프론트/계정/키/503정책/커밋변경없음. 다음은관계추출입력의인용/작성자문맥보존을확인한다.품질목표미완료.


### R2-B411: 관계 추출 입력의 작성자·인용 문맥 보존

ReadingRelationsResearch.input에서기존case의context.sourceAuthors/quotations가빠지는것을확인해원문ID와실제인용을검증한후보존했다. 임의메타데이터/정답/추정인용화자는전달하지않는다.단어범위입력에도유지,입력불변성·재투영·정답누설방지·없는인용거절테스트추가.전체회귀134:398개/390통과/8선택생략/실패0,bootJar성공.

B410대비입력문맥만추가(작성자9명/인용4개),지침/생성설정동일을실제요청에서확인했다.1HTTP200/12관계구조통과.동일인용contrast는사라졌으나comment7추천설정반대와본문제거제안을contrast로잘못묶었으며조건범위절단/내용누락이지속된다.문맥보존보완은연구코드유지,관계표후속생성미채택. [결과](../research/relation-source-context-b411-2026-12-04/experiment.json). confirmed-free existing만사용.운영서버/프론트/계정/키/503정책/커밋변경없음.다음은관계/입장쌍검토의같은방향오분류검출을확인한다.목표미완료.


### R2-B412: 원문 입장쌍과 대립관계의 차이

기존position-pair+references로실제3쌍/합성2쌍을두모델에서비교했다.원문전문·작성자·인용영역만주고이전해석필드는비웠다.3.5는본문/댓글7추천설정제외를병합,실제반박분리,동일조건병합/상이조건분리했다.3.1은같은방향합의미도달을근거로첫쌍을분리했고교육조건차이를정반대라고과장했다.2HTTP200/구조통과이지만병합판정은대립판정과다르다. separate를반대게이지로해석하면안된다.

[대조 및 사용량](../research/source-pair-comparison-b412-2026-12-04/experiment.json). confirmed-free existing만사용.새코드변경/운영서버/프론트/계정/키/503/커밋변경없음.최근전체회귀134유지.다음은공통행동과조건차이동시보존,실제합의와내용상동등성혼동을대조한다.목표미완료.


### R2-B413: 공통 방향과 조건 차이 비교 지침

기존pair지침에병합/대립구분과공통행동·차이동시설명원칙을추가해3.1동일8쌍을비교했다.2HTTP200/구조통과,두지침판정목록동일.후보는p08대립대상을교육이수제한도입으로좁혔으나야간사용허용공통방향을함께전하지않았다.새이유차이p91과실제반대p46은양쪽보존.후보p32는조건부찬성/비의무를선택적허용으로옮겨태도/규범구별문제가남았다.후보운영미채택.

[기록](../research/overlap-comparison-b413-2026-12-04/experiment.json).입력/생성설정쌍별동일검증,confirmed-free existing만사용.코드/운영서버/프론트/계정/키/503/커밋변경없음.전체회귀134유지.다음은기존proposition-stance계약으로태도/규범강도변경을검토한다.목표미완료.


### R2-B414: 태도/규범 중첩 계약의 한계 재확인

기존proposition-stances B188지침을실제토론9원문+새최소대조5문장에적용했다.2HTTP200이나두응답QUOTE_MISMATCH거절.거절최종출력진단에서3.5는개인찬성/허용구별일부성공하나충분조건→필요조건변경,3.1은개인찬성에permitted추가/원문없는운영진추정/실제금지명제에opposes중첩으로극성오류가있었다.실제질문과semver대안도보존불완전.정상결과로세지않고후속생성에전달하지않음.

[기록](../research/attitude-modality-b414-2026-12-04/experiment.json). confirmed-free existing만사용.새코드/운영서버/프론트/계정/키/503/커밋변경없음.전체회귀134유지.다음은중간표현필드성공이아닌실제자연어해설의원문충실도와공통점/조건/이유/질문강도보존으로평가초점을돌린다.목표미완료.


### R2-B415~B416: 토론 자연어 해설과 복구 반복

B415는production-narrative의comment-제외를실행전에확인하지않은설계착오로본문1개만분석했다. 토론전체평가에사용하지않음. [범위기록](../research/narrative-routing-b415-2026-12-04/experiment.json). metrics sourceCount9는case수이며실제전달1과다르다.

B416은텍스트·작성자·인용을유지하고ID만section으로바꾼연구토론문서9원문을사용했다.3.5는흐름구성성공이나opt-in누락/화자합침/연혁→이유추정이지속.3.1은NARRATIVE_MISSING_REFERENCE부분복구후additions에기존설명과유사한문단을붙여반복발생.3HTTP200/2작업구조성공이나내용품질미완료. [대조](../research/discussion-narrative-b416-2026-12-04/experiment.json).다음은저장초안·복구의유사문단반복을진단한다.단순유사도로삭제하지않는다.

confirmed-free existing만사용.코드/운영서버/프론트/계정/키/503/커밋변경없음.전체회귀134유지.목표미완료.


### R2-B417: 부분복구와 문제단위재작성 비교

B416동일저장초안으로production부분복구replay와기존unit-repair연구를3.1에서비교했다.부분복구는이번section6반박만추가해중복없으나보호문단화자혼동유지,unit3규범→구현예정새오류가생겼다.전체문제단위재작성은15+AND비TS제안을복원했지만기존opt-in수용단서를삭제하고질문화자혼동을유지했다.양쪽unit1은정확히불변이나의미완전성증명아님.2작업3HTTP/구조통과. [비교](../research/narrative-repair-scope-b417-2026-12-04/experiment.json).전체재작성운영미채택.

confirmed-free existing만사용.코드/운영서버/프론트/계정/키/503/커밋변경없음.전체회귀134유지.다음은원문에부합하는기존조건보존과진단된누락만수정하는제한편집연구를비교한다.목표미완료.


### R2-B418/B419: 진단된 오류의 제한 수정 비교
동일 B417 초안에 questionGaps를 주고 제한 수정. 복합 질문은 일부 진단을 누락했고 개별 질문은 더 복원했지만 원문에 없는 나이→비추천 인과를 새로 추가했다. 각1회, 구조 통과는 의미 품질 인증이 아니다. 대상 밖 unit1 및 unit2 두 번째 문단은 정확히 보존. 자동 탐지 실험 아님, 운영 미채택. [보고서](../research/diagnosed-narrative-edits-b418-b419-2026-12-04/experiment.json). 기존 무료existing 사용, 운영서버/설정/프론트 변경 없음. 사용자 Groq 모델 비교 가능성 문의로 연결 방식 확인 중.


### Groq 비교 연구 준비 — 오프라인 계약 검증
사용자가 Groq 키로 모델 비교 연구 가능성을 문의했다. GroqResearchContract 및 5개 테스트를 연구 전용으로 추가했다. 동일 텍스트 지침·원문·JSON스키마를 보존해 요청을 변환하고 이미지/도구/미지원 옵션을 조용히 생략하지 않는다. 완료 응답의 최종 JSON만 파싱하며 잘림/거절/중복키/후행문자를 거절한다. 토큰은 제공자 원래 필드로 보존하고 추론토큰 이중합산/미보고0처리를 하지 않는다. 운영 연결·HTTP caller·키 저장·연구 runner 연결은 아직 안 됐고 Groq 실호출도 없다. 기존 Gemini·503·계정·서버8080·프론트 변경 없음. [준비 보고서](../research/groq-research-preparation-2026-12-04.json). 전체 회귀135 403개/395통과/8선택생략/실패0, bootJar 성공. 다음은 로컬 키 입력과 명시적 무료 모델 설정을 갖춘 연구 호출 경로 및 동일 평가자료 비교다. 목표는 미완료.


### Groq 연구 경로 추가 — 실호출 전
GroqResearchCaller와 opt-in GroqResearchRunnerTest 추가. 현재 narrative-edits 계약만 재생하며 저장 요청의 입력/스키마가 원래 case와 같은지 호출 전에 대조한다. 고정 HTTPS endpoint/redirect금지,503·502·504·network최대4회/210초,인증·과금·쿼터·모델오류는중단. 요청마다 비밀없는 메타데이터를 원자적 checkpoint하고 provider-native토큰 CSV를 별도 저장한다. 키는 GROQ_API_KEY 환경변수로만 받으며 영구 저장/UI는 미추가. 비활성 비교 템플릿은 plan-groq-comparison-template.json, freeTierConfirmed=false 유지. 실제키/무료계정/모델사용가능성 아직 미확인,실호출0. 전체회귀137 410개/401통과/9선택생략/실패0 및 bootJar성공. 기존 운영8080·계정·Gemini503·프론트 보존. [보고서](../research/groq-research-preparation-2026-12-04.json). 본문/의견 전체 계약의 Groq 연결과 의미품질 검증은 남아 있다.


### 프론트 개발자 전달용 API 문서 — 2026-12-04
사용자가 현재구현과향후기능을합친사전API문서를요청했다. `frontend/docs/api-handoff/README.md`를새프론트시작점으로추가하고 `current-api.ts`,합성JSON예시4개,`planned-api.md`,검증기록을작성했다. 실제v1reader/narrative/perspectives/설정/오류와미구현v2snapshot·통합분석·외부검증·ContextGuard·복수쟁점설계를분리했다. v2필드/경로는이번제안으로확정운영계약이아니다. 현행snapshotId모드간충돌,preferences.mode제한,비동기error문자열,토큰의미와의견분모등을명시했다. JavaDTO최상위필드대조/예시참조/TypeScript/상대링크검사통과. `output/handoff/ScrollFact-Frontend-API-Handoff-2026-12-04.zip`에자체완결문서묶음을생성하고ZIPCRC·파일내용·내부링크검사통과. API/UI런타임변경·서버재시작·커밋없음. 이전backend-api.md에는점수계약혼용주의링크를추가했다.

직전B420는두모델동일입력비교:3.5는가정/인과는개선했지만화자변경이뒤의다른발언까지확장되어귀속오류;3.1반복은인용줄바꿈변형으로거절. [비교기록](../research/model-repair-comparison-b420-2026-12-04/experiment.json). 목표품질미완료,Groq실호출없음.


### R2-B421: 원문 참조 복원과 수정 범위 비교
동일B419초안에서기존sourceID복원만/수정대상문장ID까지사용한3.1비교. 둘다1HTTP구조통과지만전자는unit2진단전부미수정,후자는unit2를고치면서비TS질문범위를확대하고unit3비추천/가정조건은누락. 인용문자열오류를없애도해설품질문제는남는다. unit1/수정대상밖문단정확보존. 각1회수동진단실험으로자동검토정확도주장불가. 운영미채택,기존계정/503/UI보존. [기록](../research/repair-reference-granularity-b421-2026-12-04/experiment.json). 다음은기존NarrativeHintReviewResearch의진단별처리상태계약·이전평가를확인하고다른원문전이도검증한다.


### R2-B422: 진단별 수정 완료 보고의 거짓 통과
기존B324hintReviews계약을B419수동진단6개에적용했다. 무료3.1HIGH1HTTP/구조통과/6개모두repaired라보고했지만q2는Jimbolino질문을추가한뒤기존zettca잘못된귀속문장도그대로유지했고q5는비추천을추가하면서존재해왔기에인과를새로만들었다. 인용실재·edit존재·repaired라벨은의미수정완료증거가아니다. 나머지경험/AND/should/이전버전조건/semver가정은복원. 운영미채택. [보고서](../research/repair-receipts-b422-2026-12-04/experiment.json). 수정밖unit1·unit2두번째문단동일,계정/503/UI/서버변경없음. 다음은정확한추가문장이기존오류를가리는문제와새인과를독립대조하는평가를다른자료에도적용해야한다. 목표미완료.


### R2-B423: 별도 검토 요청도 실제 수정 오류 누락
B422실제수정문단2개+합성2개를기존source-fidelity로3.5/3.1HIGH각1회검토. 두모델모두실제잔존화자오류/신규인과를consistent로오판하고짧은합성화자오류만검출,정상합성은보존. 실제요청sourceAuthors포함확인. 구조통과·교차모델검토는의미승인근거아님. [기록](../research/post-edit-fidelity-b423-2026-12-04/experiment.json). 다음은동일실제문단의국소/전체대조로길이·주변정확문장영향을분리하되이전분할검토실패를고려한다. 운영변경없음,기존무료키/503/두단계분리보존. 목표미완료.


### R2-B424: 실제 오류의 전체/국소 검토 대조
B423과동일원문·작성자·지침·설정으로실제오류2개를전체문단/국소문장검토했다. 두모델모두양쪽에서화자/인과오류를consistent로오판,합성화자오류만검출. 요청캡처대조로실제변경은후보2개부분문자열뿐임확인. 4작업4HTTP200/구조통과이나의미승인불가. 국소화는사람지정으로자동탐지시험아님. [기록·사용량](../research/local-whole-fidelity-b424-2026-12-04/experiment.json). 길이축소만으로개선근거없으며운영미채택. 다음모델비교에도동일실제오류와정상대조유지. Groq키는사용자입력대기,실호출없음. 기존무료existing/503/계정/프론트/8080보존. 목표미완료.


### Groq B425 비교 준비 — 키 연결 확인 및 충실도 계약 추가
사용자키입력완료. 공식models조회HTTP200으로gpt-oss120b/20b등확인,키비출력/파일권한600. GroqResearchReplay에기존narrative-edits및source-fidelity-refs요청·출력검증연결. 원문/작성자/스키마일치와정답필드제외,인용소유검증;구조통과를의미승인으로쓰지않는테스트추가. 전체회귀138: 413개/404통과/9선택생략/실패0/bootJar성공. 비교계획plan-groq-b425.json은수정2+검토2작업이며freeTierConfirmed=false유지. 무료플랜확인질문응답대기,Groq생성실호출0. [준비](../research/groq-comparison-b425-preparation-2026-12-04.json). 운영API/Gemini503/계정/서버/프론트변경없음,목표미완료.


### Groq B425/B426 실호출 및 공식 문서 기반 호출 보완
무료플랜사용자확인후gpt-oss120b실호출9회:2004/4293/4002/5030. high복합수정23.6초이나화자/조건누락잔존. 전체검토는Gemini동일실제2오류누락,국소는화자오류라벨검출했으나작성자정보없다는잘못된이유. 원문작성자전달검증완료. high분리수정400재현json_validate_failed;strict요건충족,정확한근본원인은미확정. medium분리수정은HTTP200실호출7.6초이나기존정보삭제/문장중복으로미채택. [결과·사용량](../research/groq-comparison-b425-b426-2026-12-04/experiment.json).
공식Groq문서에따라429 Retry-After및한도헤더기록추가,20초대기후200실제확인. 최대4회/210초범위,헤더없거나예산초과시중단. 허용오류코드만기록하고원시응답/추론미저장. 스키마required정렬차이사전검사도수정. 전체회귀141:417개/408통과/9선택생략/실패0/bootJar성공. 운영API/Gemini503/계정/서버8080/프론트변경없음. 다음은동일조건반복과다른자료전이검증;운영모델전환근거아직없음. 목표미완료.


### Groq B427: medium 반복과 Qwen 동일 수정 요청
GPT-OSS120B medium은B426과요청JSON완전동일로반복,8.1초1HTTP200구조통과. 이전중복대신zettca입장을Jimbolino에게붙이는새귀속오류/should예측변경이생겼다. 기존오류수정품질미완료로미채택. Qwen3.8-27b는model필드만변경,2.6초1HTTP400 json_validate_failed로품질평가불가. [비교](../research/groq-model-repeat-b427-2026-12-04/experiment.json). 제한수정실험만으로전체모델품질판정불가,다음은원문부터해설작성과수정계약의영향을분리해야함. 코드변경없어전체회귀141유지. 무료계정/운영8080/프론트/Gemini503보존. 목표미완료.


### Groq B428: 원문부터 초기 해설 생성
GroqResearchReplay에narrative-initial연구계약추가. 운영GeminiNarrativeReader.request로입력·지침·스키마대조,ReadingNarrative.validate로원문범위·누락검증. 외부근거없음/댓글제외그대로,Groq운영API추가아님. 전체회귀142:418개/409통과/9선택생략/실패0/bootJar성공.
B416동일9원문·초기지침을GPT-OSS120B/Qwen3.8-27b medium각1회:둘HTTP200(5.4초/4.6초). OSS는비연속주제재배치로NARRATIVE_MISSING_REFERENCE거절;Qwen은9원문모두구조통과하고질문화자/opt-in/AND/should/가정대안일부보존개선하지만다국어혼합·predates강화·계획제목오류가남아미채택. [결과](../research/groq-initial-narrative-b428-2026-12-04/experiment.json). 다음은한국어/다른도메인전이평가. 기존무료키/503/계정/서버8080/프론트보존,목표미완료.


### Groq B429: Qwen 한국어 원문 전이 호출 실패
기존한국어합성기록관/한국어실제Naver기사에현재운영초기해설지침·스키마사용. 원문변경없음,과거Gemini와지침다름을명시. 각각1HTTP400 json_validate_failed(6.8초/2.9초),최종답변없어의미평가불가. 영어migration은미실행으로실패수에포함안함. [기록](../research/qwen-transfer-b429-2026-12-04/experiment.json). 공식reasoning문서확인:Qwen hidden/parsed지원,명시raw+JSON은400이나현재raw미지정이므로원인확정안함. 다음은반환형식만hidden대조. 코드변경없고전체회귀142유지,운영서버/프론트/Gemini503보존. 목표미완료.


### Groq B430: hidden 대조는 OTPM 제한으로 평가 불가
Qwen원문생성에reasoning_format=hidden만추가한연구옵션/불변검증추가. 동일원문2HTTP429,후속안전진단에서OTPM limit1000/requested1623/requestTooLarge확인. TPM잔여8000과별도출력제한. hidden품질효과는미검증이며기다림/동일재시도중단. 입력잘라내기/결과잘림성공처리없음. 한도진단은허용코드·수치만저장하고원시본문/키/추론미저장. [기록](../research/qwen-hidden-rate-b430-2026-12-04/experiment.json). 전체회귀144:420개/411통과/9선택생략/실패0/bootJar성공. 다음은무료계정출력제한내전체내용보존가능한구성검토,다른모델비교기록과구별. 운영8080/프론트/계정/Gemini503보존. 목표미완료.


### Groq B431: 한국어 초기 해설의 화자·시간관계 오류
B429Qwen과model필드만다른GPT-OSS120B medium한국어합성/실제기사2개실행. 둘HTTP200·구조통과3.9초/6.9초. 합성은민수의본인확인/공개게시구별을지연에게귀속하고검색과정공개우려를기록공개우려로변경. 실제기사는2024정책시작을집계연도로이동,연고점다음날을직전으로반전,2일집계를발표일로단정. 숫자일부보존/속도향상만으로채택불가. [원문대조·사용량](../research/groq-korean-narrative-b431-2026-12-04/experiment.json). 원문ID모두연결되더라도해설내용이단위밖자료를가져올수있음. 코드변경없어전체회귀144유지. 운영/Gemini503/계정/프론트보존,목표미완료.


### B432: 한국어 실제 오류의 교차 제공자 검토
B431실제오류4+수동정상대조4를동일원문/지침/스키마로GPT-OSSmedium/Gemini3.1HIGH각1회검토. 둘HTTP200구조통과. 오류검출OSS1/4(화자),Gemini2/4(화자+시간반전). 연도전이/집계일→발표일은둘다누락. 정상4개오탐0이나선택표본. 작성자오류이유는원문부합,자동승인전체정확도부족으로미채택. [대조·사용량](../research/korean-output-review-b432-2026-12-04/experiment.json). 다음은기존시간역할검증연구와중복여부확인후개선. 코드변경없어회귀144유지,운영8080/프론트/계정/기존503보존. 목표미완료.


### B433: 시간 역할 지침 추가의 회귀
기존시간리터럴검사/수정차이관측은날짜의사건역할판정이아님확인. 과거B252지침강화실패고려후B432실제8후보+새합성2를같은Gemini3.1HIGH에서기존/시간역할지침대조. 입력·생성설정동일확인. 2HTTP200/구조통과,오류검출기존2/5·후보1/5/정상5개오탐0. 후보는시간반전도놓침. 이전화자검출도이번에는양쪽누락해반복변동성. [기록](../research/time-role-review-b433-2026-12-04/experiment.json). 운영미채택/지침길이추가중단. 다음은정확한일부주장만검토해전체승인하는문제를기존분할·관계실험과비교. 코드변경없어회귀144유지,운영/프론트/Gemini503/계정보존. 목표미완료.


### B434: 범용 게시 시각 추출 누락 보완
실제Naver저장HTML의입력라벨+data-date-time은기존표준메타만읽는파서에서누락됨확인. PublicationContext추가:표준메타우선,직전형제명시게시라벨+기계날짜속성fallback,사이트클래스/호스트하드코딩없음. 수정일·댓글·aside·무라벨제외,유효일자검사,충돌시공란. 실제4HTML오프라인재검사에서Naver2026-12-02 21:00:00복원/16원문ID선택자내용불변;Kubernetes기존일시유지,NASA/Rust공란유지. 전체회귀145:424개/415통과/9선택생략/실패0/bootJar성공. [기록](../research/publication-context-b434-2026-12-04/experiment.json).
게시시각만추가한GPT-OSS초기해설은사전context정규화후1HTTP400 json_validate_failed;품질개선미검증. 원문추출보완코드유지하되모델채택없음. 서버8080재시작/프론트/기존계정/Gemini503/커밋변경없음. 다음은복원메타데이터포함요청의실제해설및다른게시일형식범위확인. 목표미완료.


### B435: 게시 시각 유무의 실제 해설 대조
동일Naver16원문/현재운영지침/설정에서게시시각없음·있음Gemini3.1HIGH대조. 둘구조복구포함2HTTP씩최종통과(26.5초/32.9초). 초기요청대조로context외동일확인. 양쪽집계2일/다음날/수치/기간보존,임의연도추가없음. 게시시각품질향상인과는미입증. 무메타역대급→사상최대강화,유메타정책영향추정→단정표현등남아자동승인미채택. [기록](../research/publication-ab-b435-2026-12-04/experiment.json). 추출보완은유지하나이실험으로Groq오류원인확정안함. 코드변경없어회귀145유지. 서버8080/프론트/계정/503보존,목표미완료.


### B436: 전역 누락과 단위 배치 오류 구분
B435 초기·최종 응답을 오프라인 재계산했다. 초기 두 응답 모두 16개 ID가 전역적으로 완비되지만 without은 section2/3을 뒤 단위로 옮겨 첫 연속 범위가 비었고 with는 16 다음 15로 경계를 역전했다. ID 누락 자체가 아니라 주제별 재배치와 연속 범위 계약 충돌이다. 최종 복구는 구조만 통과하며 의미 승인을 뜻하지 않는다. [재현 스크립트·기록](../research/reference-placement-b436-2026-12-04/experiment.json). 추가 API 호출/운영 변경 없음. 다음은 기존 범위 계획 분리 연구를 확인한 뒤, 현재 단일 생성+복구 대비 내용 보존·총 지연·토큰을 함께 비교한다. ID 자동 삽입/경계 정렬로 오류를 숨기지 않는다. 목표 미완료.


### B437: 저장된 문단 계획으로 현재 해설 재생성
Q15의동일Naver16원문6개연속범위를고정하고현재지침의출력형식만기존narrative객체계약에맞춰3.1HIGH1회생성. 1HTTP200/구조통과지만section11연고점다음날인6월23일을6월23일다음날로바꾸어집계시작일하루이동. 일반법인지분이동·최종환원규모누락도남음. Q16과거후속은같은범위에서ID누락실패였으므로계획고정항상성공주장불가. [계획·결과·토큰](../research/fixed-plan-replay-b437-2026-12-04/experiment.json). 계획생성시간제외/형식·경계동시변경/각1회한계. 운영미채택,코드/서버/프론트/계정/503변경없음. 다음은날짜수식관계오류와기존시간역할검토실패를함께다룬다. 목표미완료.


### 사용자 방향 보완: 오해 예방과 무료 호출 절약
저자 가스라이팅 같은 유도에 속아 갈등하는 상황을 줄이는 것이 목표. 구현 해석은 저자 의도 판정이 아니라 근거보다 강한 결론·조건삭제·인용범위변경 등을 원문과 연결해 설명하는 것. 외부허위판정은별도2단계. [설계·호출원칙](../research/context-guard-quality-and-call-policy-2026-12-04.json). 앞으로 저장 결과·정상반례·기존실패비교를 먼저 하고 개선근거 있는 후보만 소규모 호출. 사용자 메시지 시점 진행중B438두건은완료회수,추가호출보류.

### B438: 시간 수식 구절 보존 지침 비교
같은B437입력/모델/고정계획으로기본·후보각1회구조통과. 후보는6월23일의다음날관계를보존했으나일반법인지분이동·직접취득조건누락과도입평가강화남음. 운영미채택. [결과·사용량](../research/temporal-span-generation-b438-2026-12-04/experiment.json). Java변경없음/운영서버·계정·503·프론트보존. 다음작업은실호출아닌Context Guard정상/위험표현대조사례설계. 목표미완료.


### B439: 원문 내 오해 유발 표현의 오프라인 대조 세트
사용자 호출절약 지시에 따라 API0회. 합성6쌍(인과강화/조건삭제/화자전이/분모확대/시간수식/타인가치관단정)+판단불가정상2개,총14개작성. 모델용입력과정답파일분리,ID·완전인용·쌍별동일근거검증통과. [설계](../research/context-guard-offline-b439-2026-12-04/experiment.json). 기존ReadingAnchorRelationsResearch는관계연결계약이며그관계가오해를일으킨다는판정은별개다. 원문내불일치/불일치없음/내부맥락부족은연구용제안이며공개API미변경. 저자의악의·외부진위판정없음. 모델품질미측정/실제문서전이미검증. 다음은저장된실제Context Guard결과를같은구분으로검토해추가호출전후보의개선근거를마련. 운영코드·서버·계정·503·프론트보존. 목표미완료.

### B440: 정상 맥락 안내와 오해 경고 분리
API0회. 저장NPS112→113/114/128와GitHubarchive6→7을실제원문으로대조. 조건·범위·상태전환은유용한추가안내지만저자기만/원문모순근거가아님. [원문·수동안내·잘못된경고대조](../research/context-guidance-separation-b440-2026-12-04/review.json). 자료는과거스냅샷이며현재정책조회아님. docs/development/context-guard-research.md에맥락안내필요성/원문불일치의두축을연구설계로명시. B439는내부불일치대조이며정상추가맥락의가치를없애는설계로쓰지않는다. 운영API/서버/코드/키/503/프론트변경없음. 다음은두축을분리한연구출력과정답유출없는평가경로설계,실호출은개선근거마련전보류. 목표미완료.


### B441: Context Guard 두 축 연구 응답 검증
scripts/research/context_observations.py 추가. contextUse와observation분리,입력원문필드화이트리스트/스냅샷일치/anchor완전성/근거ID검사/전체원문복원/not_requested유지. 자기문단연결은현재미지원으로거절하며향후구절계약필요. 설명의의미·악의추정은구조검증으로차단됐다고주장하지않음. 신규6개+전체연구Python48개테스트통과. B439의14개입력을투영하되정답파일은제외. [계약·검증](../research/context-observation-contract-b441-2026-12-04/experiment.json). API0/운영Java·서버·프론트·503·키변경없음. 다음은후보지침의개선가설및정상/실제사례평가설계,실호출은근거마련전보류. 목표미완료.


### B442: Context Guard 의미평가 집계
scripts/research/context_observation_metrics.py 추가. 라벨일치와근거/설명/미검증진위·의도주장없음/안내적절성수동검토를분리,미검토통과금지. 원문+출력해시로오래된검토거절,원문/정답인용일치검사. 실패·미실행을전체사례수에유지하고오경고/쌍통과별도집계. 신규6개포함Python54개통과. B439실행상태14개모두not_run확인,[기록](../research/context-evaluation-b442-2026-12-04/experiment.json). API0/모델성능점수없음/운영변경없음. 다음은평가를통과할구체후보와작은실험계획을고정하되근거없는호출반복금지. 목표미완료.


### B443: 두 축 선별 파일럿은 첫 HTTP403으로 중단
B439/B440/B441/B442를바탕으로정상실제NPS+합성인과강화2개만각1회계획. 원문/정답분리,고정지침/스키마/최대2회/실패즉시중단. Pythonurllib를통한GroqOSS120Bmedium첫NPS요청HTTP403/120ms,구조화오류코드없음. 모델답변없음/토큰미상/둘째미실행/품질점수없음. [실험·집계](../research/context-observation-pilot-b443-2026-12-04/experiment.json). 원인미확정,키무효·한도소진·모델품질문제로단정금지. 추가호출없이기존성공Java호출경로와전송차이부터점검. 운영코드·계정·키·503·서버·프론트변경없음. 목표미완료.


### B444: Groq 단일요청 초과 재시도 낭비 수정
B443Python과기존Java전송경로를오프라인비교. UA/redirect/timeout/오류관측차이는있으나403원인증거없음;위장UA나반복재시도하지않음. 후속연구는기존검토된Java경로재사용방향. GroqResearchCaller에서명시request too large429는Retry-After가있어도즉시중단하고SINGLE_REQUEST_EXCEEDS_LIMIT기록. 일반429대기와503재시도/원문/출력한도보존. 신규검사와전체회귀146 425개/416통과/9생략/실패0/bootJar성공. [점검](../research/groq-retry-audit-b444-2026-12-04/experiment.json). API0/운영Gemini·계정·키·서버·프론트변경없음. 다음은B443계약을기존호출기에서실행가능하도록연구어댑터를준비하되이미실패한요청자동재호출금지. 목표미완료.


### B445: Context Guard 기존 Java Groq 호출 경로 연결
연구전용ContextObservationResearch추가및GroqResearchReplay에context-observations계약연결. 원문투영·스키마대조·두축/커버리지/근거ID검증/원문복원/not_requested유지. Python스키마와Java리소스JSON일치확인. 신규4개포함전체회귀147 429개/420통과/9생략/실패0/bootJar성공. [기록](../research/context-java-adapter-b445-2026-12-04/experiment.json). API0/B443재실행없음/403원인미확정. 운영서버·프론트·계정·키·Gemini503변경없음. 다음은미실행선별사례의소규모검증여부결정,같은실패반복금지. 목표미완료.


### B446: 미실행 인과강화 사례 Java 경로1회검증
기존GroqResearchRunner로B443미실행합성인과사례만maxHTTP1/OSS120Bmedium실행. HTTP200/2.506초/구조통과,수동원문대조에서도비통제자기선택비교→인과증명단정간격설명적절. 토큰입력800/출력847(추론724포함)/총1647. [결과·수동평가·집계](../research/context-causal-pilot-b446-2026-12-04/experiment.json). B439전체14중1검토통과/13미실행,정상대조미검증으로쌍통과없음. 내부sectionID노출·보고서체는가독성미완성. 운영미채택/추가호출없음. 다른입력Java성공이Python403원인해결증거는아님. 다음은같은지침정상대조1건으로오탐검증,문구수정은오프라인설계우선. 계정·503·운영서버·프론트보존,목표미완료.


### B447: 정상 인과 대조는 자기연결로 구조 실패
B446동일모델/지침/스키마/설정,동일근거에서주장만정상으로변경하여HTTP1회. HTTP200/2.006초/1429토큰(입력816+출력613,추론459는출력포함). no_internal_mismatch라벨과인과미확정설명은있으나related에자기section2포함하여거절. [기록·원시최종답변·집계](../research/context-normal-pilot-b447-2026-12-04/experiment.json). 거절결과라벨을성공률로전용하지않음. 14개중완료1/실패1/미실행12,쌍통과0. 재호출없음/운영미채택. 다음은단일anchor자기참조제외스키마를오프라인검토,복수anchor문제와구별. 기존계정·503·서버·프론트보존. 목표미완료.


### B448: 단일 anchor 자기참조 예방 스키마
Python/Java에단일anchor선택형스키마추가,Groq연구계약context-observations-single-anchor연결. sourceId고정/related다른원문IDenum/assessment1개,근거없으면maxItems0. 복수anchor는해당옵션거절하고기존계약유지. 저장B447자기참조는기존wire통과/후보wire거절,저장B446참조및빈근거정상허용을Ajv4검사로확인. Python56개/전체백엔드회귀148 431개/422통과/9생략/실패0/bootJar성공. [기록](../research/context-self-reference-b448-2026-12-04/experiment.json). API0/공급자실생성안정성미검증/운영미채택. 다음은공식제약지원점검후작은변경효과검증판단. 서버·프론트·키·기존503보존,목표미완료.


### B449: enum 제약 정상대조는 구조통과/안내유용성미흡
Groq공식structured-outputs enum확인,maxItems/minItems명시확인못해assessment길이제약제거(서버검증유지). 근거0개maxItems0분기는공급자미검증. 회귀149:431/422통과/9생략/실패0/bootJar,Python56통과. B447동일입력/메시지/모델/설정에스키마만변경해HTTP1회200/2.118초/1504토큰. 정상라벨·section1만참조로구조통과. 그러나설명은anchor2가section1에맥락제공한다고역방향으로설명하고자기선택/비통제조건안내대신내부ID·additional_context노출. 안내적절성false로의미통과아님. [결과·수동검토](../research/context-enum-pilot-b449-2026-12-04/experiment.json). B447실패보존,선택B446+B449표를전체성공률로보지않음. 운영미채택/추가호출보류,다음은독자안내목적오프라인보완. 계정·503·서버·프론트보존,목표미완료.

### 2026-12-04 Reply Guard 입력창 위 위젯

기존 시안을 보존하고 [새 독립 체험 화면](../prototypes/reply-guard-live.html)과 일반 확장 콘텐츠 스크립트에 같은 위젯을 연결했다. 오른쪽 패널과 독립적으로 댓글 필드 포커스 → 흰 원과 제공 로고 심벌 → 입력 중 회전 → 회색 한 줄 제안 → 펼쳐 대안 전환·직접 편집 → 파란 아래 화살표로 입력창에 적용한다. 게시하지 않는다. X는 초안을 유지하고 접는다. 한글 조합, 550ms 입력 대기, 이전 요청 취소와 적용 전 원문 대조를 포함한다.

브라우저에 이미 준비된 LanguageModel이 있을 때만 기기 내 추론을 시도한다. 기존 서버 AI는 연결하지 않았고 외부로 초안을 보내지 않는다. 미지원·응답 실패 시 규칙 표시와 함께 제한적인 문구를 제시한다. 대상 댓글 맥락 추출과 입력창 인식은 일부 DOM 형태에 한정된다. 복잡한 편집기, 실제 모델 품질 및 브라우저 애니메이션은 미검증이다.

frontend/src/replyGuard가 소스이며 frontend에서 node scripts/build-reply-guard.mjs로 체험 HTML을 재생성한다. node --test tests/reply-guard.test.mjs는 모의 DOM·모델 검사다. lint, build, check:extension, test:feed 통과. 확장 갱신 후 대상 탭도 새로고침한다.


### B450: 독자용 맥락 안내 지침 오프라인 보완
B449의 역방향·분류명 해설·조건 누락을 대상으로 explanation 지침만 수정했다. 현재 구절을 기준으로 관련 원문의 조건을 직접 전달하고, 정상 보충과 불일치 경고를 구분한다. B440 실제 스냅샷 4건과 합성 인과 대조 2건의 수동 안내를 보존했다. [후보·검토·다음 검증 기준](../research/context-reader-guidance-b450-2026-12-04/experiment.json). API 0회, 모델 품질 개선은 아직 미검증이며 운영 미채택. 다음 실험은 지침만 바꾼 정상/위험 최대 2 HTTP로 제한하고 실패 즉시 중단한다. 수동 예시는 모델 입력에서 제외한다. 서버·프론트·계정·503 변경 없음. 목표 미완료.


### B451: 독자 안내 지침 1회 검증, 표현 기준 미통과
B449 정상 대조에서 지침만 B450으로 교체. HTTP 200/2.842초/구조 통과, 입력 1058+출력 687=1745토큰(추론556은 출력 포함). 자기선택·비통제 조건과 정상 인과 제한은 전달했으나 섹션 1/2 노출 및 문장 평가체가 남아 독자용 안내 미통과. [최종 응답·사용량·수동 검토](../research/context-reader-pilot-b451-2026-12-04/experiment.json). 위험 대조는 호출하지 않음. 운영 미채택, 같은 지침 재호출 없음. 다음은 분류 계약과 독자 안내 책임의 통합 구조를 오프라인 검토하며, 원문 전체 서사 보존 연구와 함께 판단. 서버·계정·프론트·503 변경 없음. 목표 미완료.


### B452: 의미 정확도와 독자 안내 평가 분리
운영 해설 지침·ReadingNarrative와 연구 계약을 대조했다. 기능은 이미 분리돼 있으며 안내 전용 추가 호출을 도입할 근거는 부족하다. 연구 집계에 별도 readerGuidancePass와 명시적 수동 기준을 추가, 기존 의미 검토를 독자용 승인으로 전용하지 않는다. B451은 의미 적절/독자 안내 실패, 위험 대조 미실행으로 [재현 가능한 집계](../research/context-reader-evaluation-b452-2026-12-04/metrics.json)를 저장했다. 오래된 안내 미생성 문구를 현 상태로 정정. Python 연구 테스트 59개 통과, API 0회, Java/운영/프론트 변경 없음. 전체 서사 누락·시간/화자 보존과 실제 문서 Context Guard 품질은 계속 미완료.

### 2026-12-04 Reply Guard 실행 취소와 키보드 조작

일반 댓글 필드의 직접 value 대입을 제거했다. 선택 영역 전체를 브라우저 insertText 편집 한 번으로 교체해 기본 실행 취소·다시 실행 기록을 이용한다. 클립보드를 건드리지 않는다. 체험 화면 되돌리기도 브라우저 undo를 사용한다. 편집 명령을 지원하지 않는 입력창에는 강제로 대입하지 않는다.

기존 Alt+↑를 제거했다. F2로 추천 전문을 열며 대기 중에 누르면 결과 도착 후 열린다. 전체 보기에서 ←/→ 대안 전환, ↑/↓와 Page Up/Down 긴 문구 읽기, Enter 적용, E 직접 수정, 수정 중 Ctrl/⌘+Enter 적용, Esc 단계별 복귀를 지원한다. 입력 및 한글 조합 중 기본 편집 키는 보존한다. 적용은 게시하지 않는다.

독립 HTML 재생성, 스크립트 구문 검사, 모의 위젯 테스트 3개, lint, build, check:extension, test:feed 6개 통과. 모의 검사는 단일 편집 명령과 키 처리 경계까지 확인한다. 실제 브라우저의 실행 취소·다시 실행 기록 및 사이트별 편집기 호환성은 미확인이다.


### B453: 원문 ID 완비여도 사라지는 조건 재검토
저장 B438 후보를 원문 질문 5개로 재검토. 거래 유형(일반 법인 간 지분 이동), 직접 취득 조건, 도입의 평가·전망 귀속은 미흡; 날짜 수식과 마지막 연구원 전망은 보존. [원문·기존 해설·질문·수동 편집 기준](../research/narrative-answerability-b453-2026-12-04/review.json)을 저장했다. 모든 검토 원문의 ID가 이미 해설에 연결돼 있으므로 ID 검증만으로 통과할 수 없는 문제다. 숫자 검사 확대는 이 실패의 해결책이 아니어서 운영 검사 변경 없음. 수동 편집 예시는 모델 출력으로 집계하지 않으며 후속 API 입력에도 정답으로 넣지 않는다. API 0회. 다음은 기존 부분 수정 경로의 실제 원문/초안 입력과 의미 복원 평가 연결을 점검. 전체 목표 미완료.


### B454: 실제 누락 초안의 기존 부분 수정 경로 검증
B438 원문/초안과 별도 수동 수정 2건을 회귀 자료로 보존했다. NarrativeEditResearch 입력에 원문/초안은 전달되지만 수동 정답은 포함되지 않음, 적용 후 두 위치 외 전체 문자열·제목·원문 연결과 입력 스냅샷 보존 확인. [검토·검증](../research/narrative-edit-replay-b454-2026-12-04/experiment.json). 전체 회귀150 432개/423통과/9생략/실패0/오류0, bootJar 성공. API 0. 모델 자체 복원 성공이 아니며 의미 수정 경로는 연구용. B344 삽입 전용 후보의 누락/과잉추가 한계도 재확인하여 중복 구현하지 않음. 다음은 기존 경로에 정답을 주지 않는 발견·수정 후보의 효과를 판단하되 운영 자동 추가 호출은 보류. 전체 목표 미완료.

### 2026-12-04 Reply Guard 단축키 정정

위 F2·방향키 중심 조작은 폐기했다. 사용자가 Ctrl/Cmd + ;를 ScrollFact 본창을 여는 용도에 적합하다고 설명했다. Reply Guard는 해당 조합을 가로채지 않는다. 본창 단축키 등록은 이번 범위에 포함하지 않았다.

Reply Guard 전용으로 바로 옆 작은따옴표 키 Ctrl/Cmd + '를 임시 선택했다. 전체 보기를 열고 닫으며 선택한 추천안은 그대로 유지한다. 전체 보기에서 J/K는 이전·다음, Space 또는 Enter는 적용, Tab은 직접 수정, Esc는 이전 단계로 돌아간다. 편집 중 글자와 공백을 가로채지 않는다. 독립 HTML도 갱신했다. 실제 OS·브라우저별 단축키 충돌은 미확인이다.


### B455: 정답 없는 전체 해설 수정 후보 실패
OSS120B medium, B438 전체16원문/6단위초안, 위치·정답·힌트 없이 질문 답변 가능성 지침으로 1HTTP 검증. 200/7.2초/입력3910+출력2801=6711토큰(추론2541은 출력 포함). 첫 oldText가 기타법인→기타법으로 잘못 복사되어 EDIT_OLD_TEXT_MISSING 거절. 일반법인 거래/직접취득/평가귀속 복원 모두 없음; 최종 환원→최종 주주환원 같은 표면 수정 반환. [실제 출력·사용량·검토](../research/narrative-blind-edit-b455-2026-12-04/experiment.json). 운영 미채택/재호출 없음. targetId로 문자열 오류만 없애도 의미 미탐지 해결 아님. 다음은 기존 질문 기반 누락 탐지 연구와 실패를 대조하며 또 다른 일반 교정 지침 반복은 보류. 목표 미완료.


### B456: 질문 검토 실패 단계 분리와 실제 의미 대조
B69/70 질문 누락, B291 질문 답 자체의 조건/관리대상 누락, B342 이미 전달된 누락을 비슷한 정보로 보존 판정한 오류를 구별했다. B342 실제 원문/해설에서 주기·유지기간·예상온도 3개를 각각 수동 복원한 대조본과 원본 총6개를 만들고 정답을 분리했다. [단계별 근거·대조 설계](../research/coverage-stage-audit-b456-2026-12-04/experiment.json). API 0회/모델품질 미측정. 질문은 수동 선정한 알려진 실패 진단으로 자동 질문 선택·독립 평가 아님. 다음 후보는 주제 유사성을 구체적 답 보존으로 오인하는지 먼저 평가하며 질문 수 확대나 검토 단계 추가만으로 해결했다고 주장하지 않는다. 운영 변경 없음, 목표 미완료.


### B457: 해설만 보는 독립 질문 검증 경로
GroqResearchReplay에 기존 qa-probe 계약 연결. 정답/원문을 제외한 6개 독립 해설 입력과 질문을 준비했으며 실호출은 없음. 정답 유출/해설 밖 인용 거절 테스트와 회귀151 433개/424통과/9생략/실패0/오류0, bootJar 성공. [입력·검증·한계](../research/draft-only-probes-b457-2026-12-04/experiment.json). 의미 정확도·자동 질문 선택 성공으로 해석하지 않음. 다음은 온도 대조 한 쌍만 독립 요청으로 검증할 후보이며 실패하면 나머지 호출하지 않음. 운영 변경 없음, 전체 목표 미완료.

### 2026-12-04 Reply Guard 기본 조작을 Tab → Enter로 변경

위 임시 작은따옴표 조합을 제거했다. 댓글창에 현재 초안의 추천이 보일 때 Tab으로 전문을 열고 Enter로 적용한다. 게시하지 않고 댓글창으로 돌아간다. 추천 없음·로딩·한글 조합 중에는 Tab을 가로채지 않는다. 전체 보기에서 J/K로 대안 전환, Tab 한 번 더 눌러 수정, Esc로 복귀한다. 수정 중 Enter는 줄바꿈이다. 독립 HTML과 확장에 동일하게 반영했다. 실제 사이트별 키 처리 호환성은 미확인이다.


### B458: 해설 독립 온도 질문도 의미 실패
qa-probe OSS120B medium, 원문/정답 없이 온도 누락 사례만 1회. HTTP200/1.249초/입력749+출력317=1066토큰(추론233은 출력 포함). 예상 온도 질문에 설계 한계2600°F를 answered로 반환, 인용은 정확하여 구조 통과하지만 의미 실패. [입력·출력·검토](../research/draft-temperature-probe-b458-2026-12-04/experiment.json). 대조본 및 나머지4건 미실행. 독립QA 운영 미채택/재시도 없음. 다음 호출 전에 질문/답의 속성 대응을 명시적으로 검사하는 기존 연구를 점검하고, 단순 QA 단계 추가를 해결책으로 보지 않는다. 전체 원문·의견 품질 목표 미완료.


### B459: 동일 온도 질문 Gemini 제한 비교 성공
B305/308/338/343 속성 검토의 부분 성공/누락·퇴행을 확인한 뒤, B458과 동일 지침·해설·질문·출력한도에 Gemini3.1HIGH 1회. 예상 온도 없음/2600F는 설계 한계라고 구별, 이 선택 사례 수동 통과. HTTP200/4.2초/총1727토큰(입력462+답130+추론1135). [동일성 검증·결과·한계](../research/model-temperature-probe-b459-2026-12-04/experiment.json). 모델·추론설정·토크나이저 차이와 각1회 한계로 전체 우열 주장 불가. 연구 러너만 per-task1 지원(재시도1), 운영503 유지. 회귀152 433개/424통과/9생략/실패0/bootJar성공. 다음 후보는 명시 답이 있는 온도 대조1건, 전체 자동 누락 탐지·복구는 미완료.


### B460: 예상 온도 명시 대조 통과
B459와 모델/지침/생성설정/질문 동일, 해설에 예상1800F 문장만 수동 추가한 대조를 Gemini3.1HIGH 1회. answered1800F와 정확한 해설 인용으로 선택 사례 수동 통과. HTTP200/2.136초/1072토큰(입력491+답115+추론466). [한쌍 결과·입력동일성·한계](../research/temperature-pair-b460-2026-12-04/experiment.json). B459+B460총2799토큰/2회, 둘 다 선택 기준 통과. 자동 질문 선택/자동 복원·독립 평가 아님. 운영 미채택, 추가 모델 호출 없음. 다음은 다른 실제 누락 유형에서 동일 진단이 도움이 되는지 입력을 준비하고 판단. 전체 원문·의견·Context Guard 품질 목표 미완료.

### 2026-12-04 Reply Guard 조작 간소화와 요청별 생성

위 단축키 안내를 대체한다. 추천이 보일 때 Tab으로 펼치면 파란 적용 버튼이 가로로 늘어나 ‘Enter를 눌러 적용’을 표시한다. Enter는 입력창에 반영하고 Esc는 이전 상태로 돌아간다. 별도 두 번째 Tab 편집, J/K 전환, Space 적용과 상단 조작 안내는 제거했다. 일반 Tab 포커스 이동은 유지한다. 전문은 클릭해 수정 가능하며 여기서도 Enter 적용, Shift+Enter 줄바꿈이다.

상단 화살표와 1 / 3으로 버전을 선택한다. 최초 한 건만 요청하고 미방문 버전을 선택할 때 해당 한 건만 요청한다. 같은 작성 세션에서 만든 버전과 수정본은 메모리에 보관하고 초안 변경·닫기·포커스 이탈 시 초기화한다. 기기 내 AI와 규칙 기반 대체를 구분한다. 독립 HTML 재생성 및 구문 검사, 모의 모델 호출 횟수와 위젯 동작 검사 완료. 실제 브라우저 애니메이션과 모델 품질은 미확인이다.


### B461: 실제 기사 조건/목록 질문 대조 준비
B438 전체 해설을 유지하고 일반법인 거래/직접취득 조건 수동 복원만 각각 한 곳 적용한 대조4개를 생성. 원문/정답은 별도 파일. [설계·주의점](../research/article-question-controls-b461-2026-12-04/experiment.json). 목록 질문은 원본도 answered가 가능하므로 상태값을 내용 완비로 승격하지 않고 원문 요구 의미와 실제 답을 대조한다. API0/운영 변경 없음. 다음은 조건 원본 한 건을 같은 Gemini QA로 제한 검증할 후보, 실패하면 추가 호출 생략. 전체 목표 미완료.


### B462: 실제 기사 조건 질문 전이 실패
B461 원본 전체 해설9문단만 제공, Gemini3.1HIGH/기존 동일QA지침 1HTTP. answered+상장사의 자사주 취득 방식이라는 포괄 답변, 정확한 해설 인용. 직접취득 조건을 발명하지는 않았으나 누락을 미기재로 구분하지 못해 선택 진단 미통과. [입력·응답·수동판정](../research/article-condition-probe-b462-2026-12-04/experiment.json). HTTP200/6.144초/1922토큰(입력941+답127+추론854). 추가 대조 호출 중단, 운영 미채택. 온도 성공을 범용QA로 일반화하지 않고 후속은 생성 단계 조건/목록 보존 후보의 기존 결과와 비교. 전체 목표 미완료.


### B463: 생성 조건·목록 보존 후보와 기존 연구 대조
B258/B300-B301 프레임 보조의 국소 개선과 날짜·화자 누락을 재확인. QAFactEval/EACL2023 QA오류위치/FENICE 1차 논문 초록·공식 소개 확인, 평가 방향과 우리 누락 목표를 구별. 운영 지침의 한 문단에 조건-행위 연결/서로 다른 나열 대상 보존만 보강한 후보를 [별도 보존](../research/generation-condition-candidate-b463-2026-12-04/experiment.json). 기사 정답 표현은 넣지 않음. API0/운영 변경 없음/효과 미검증. B438과 직접 비교 시 지침 복수 차이 한계 명시. 다음은 고정 원문/계획에서 후보의 효과를 제한 관측하되 정상 의미·가독성 퇴행도 검사. 전체 목표 미완료.


### B464: 조건·목록 생성 후보 부분 개선/미채택
B463을 고정묶음 객체 형식으로만 변환, B438control과 입력·생성설정 동일 확인. Gemini3.1HIGH 1HTTP200/5.124초/5413토큰(입력4334+답1079,추론필드없음). 직접취득·다음날 날짜관계 보존. 일반법인 거래 누락과 마지막 발언의 매수 가능 주체→역할 지속 전망 변경, 해요체 미준수 남음. [원출력·수동평가](../research/condition-generation-result-b464-2026-12-04/experiment.json). 운영미채택/추가호출중단. 고정계획/단회/기존기사 한계. 다음은 저장 생성 결과의 입력·지침 길이와 압축 특성을 먼저 비교해 지침 누적의 타당성을 점검. 전체 목표 미완료.


### B465: 생성 길이 비교와 후보 개선 해석 정정
동일 원문/계획 B437,B438control/span,B464 네 저장 응답을 재계산. 해설1050~1096자/원문1149자, 문단6/6/9/6이고 일반법인 거래는 모두 누락. B437/B438control도 직접취득을 이미 보존했으므로 B464 지침 효과로 볼 근거 없음. [수치·실제 문단·수동판정](../research/generation-length-audit-b465-2026-12-04/experiment.json). B464 보고서에 후속 정정 추가. API0/운영변경 없음. 길이/문단수 확대나 QA 반복을 근거없는 해결책으로 삼지 않음. 한 기사 반복 튜닝의 한계를 명시하고 전체 원문·의견·맥락 품질 목표 미완료.


### B466: 관점 해석 뒤 묶기 단계에서 의미 반전
B401 두 모델 원문/첫읽기/최종묶기를 재대조. comment3 첫읽기 반대 정확, 제안 그룹 배정 오류. comment6 의문을 제거 요구로 확정. [증거·다음 판단 기준](../research/perspective-stage-audit-b466-2026-12-04/experiment.json). 코드에 질문/제안반박 구별 지침은 이미 있으므로 같은 지침 추가만으로 해결됐다고 주장하지 않음. API0/운영변경 없음. 다음은 첫 해석 고정·묶기만 선택 검증하여 불필요한 읽기 재호출을 피할 수 있는 후보를 검토. 전체 목표 미완료.

### 2026-12-04 Reply Guard 표현 선택과 수정 이유

숫자·화살표를 부드럽게 반론하기, 질문으로 풀기, 내 입장만 간결하게 버튼으로 교체했다. 선택한 방식만 생성하고 문장과 이유를 함께 재사용한다. 기기 내 모델에 답글과 짧은 수정 이유를 한 번에 요청한다. 응답 누락이나 미지원 시 규칙 문구와 규칙 설명을 함께 표시한다. 접힌 출처 배지는 펼치면 이유 옆에 표시한다. 설명은 최초 추천 기준이며 수동 편집 시 재생성하지 않는다.

체험 페이지와 팝업의 상단 로고를 제거했다. 첫 원 중심을 댓글창 왼쪽 경계에 맞추고 화면 밖으로 나가지 않게 제한했다. 로딩은 회전 대신 청색·보라색 빛이 흐르는 별과 작은 반짝임으로 표시하며 동작 줄이기를 지원한다. Tab으로 열면 회색 글씨 강조 없이 적용 버튼에 Enter 키 모양이 나타난다. 독립 HTML을 갱신했다. 모의 모델·조작 검사는 통과했으며 실기기 표시 및 실제 모델의 이유 품질은 미확인이다.


### B467: 오해 방지 목표와 절약형 검증 기준
사용자의 저자 주장에 의한 오해·갈등 방지 목표와 무료 호출 절약을 [품질 기준](../development/context-guard-quality-budget.md)에 기록. 저자 의도 단정 대신 원문 주장·근거·조건 연결, 외부 진위 확인은 별도 2단계로 유지. 기존 comment-cluster 연구 경로와 현재 groupId-only 묶기 계약 차이를 확인하여 동일 실험으로 오인하지 않도록 명시. API0/운영 변경 없음/새 후보 의미 성능 미검증. 후속은 현재 묶기 입력·스키마를 재사용하는 단독 경로 확인 뒤 제한 실험. 전체 목표 미완료.


### B468: 사용자 요청에 따른 모범 답안 12개
[원문·모범/잘못된 답안·기준](../research/exemplar-pack-b468-2026-12-04/README.md), 기계용 examples.json, 별도 heldout.json 4개 작성. 전부 수동 합성 자료이며 모델 성능 근거 아님. 해설6/의견3/Context Guard3(정상 무경고 포함). 의견용 예시3개만 뽑은 후보도 별도 저장; 평가 정답/오답 예시 미포함. API0/운영미적용. 사용자 검토 및 작업별 소수 예시의 실제 의미 개선 검증 필요. 의견 묶기 단독 재생 경로 확인 작업은 계속 필요하며 이번 예시가 대체하지 않음. 전체 목표 미완료.

### 2026-12-04 Reply Guard 원문 대조, Tab 순환, 로딩 변경

위 표현 순화 중심 추천을 교체했다. 일반 확장에서 ScrollFact의 페이지 분석이 완료되면 useUpload가 기존 watchSections 경로로 문단 해설과 관점별 인용·이유를 전달한다. 같은 URL에서 다시 대조되는 원문만 탭 메모리에서 활용한다. 패널을 닫아도 연결은 유지한다. 답글 대상은 같은 댓글 영역에서 하나로 식별되는 경우에만 연결한다. 본문 후보는 어휘 겹침 기준 최대 3개이며 길이를 제한한다. 전체 맥락의 보존이나 발언자 식별을 보증하지 않는다.

기기 내 모델에 초안과 원문 사이의 범위·조건·확실성·의도 차이를 검토하게 한다. 모델 인용은 초안과 해당 원문에서 문자열 일치 여부를 확인하며 해설과 인용을 구분한다. 일치 검사는 의미 판단의 정확성을 보장하지 않는다. 외부 사실 검증이나 초안의 서버 AI 전송은 추가하지 않았다. 기기 내 모델이 없을 때는 한정된 조건·확정 표현 대조와 준비된 예시만 지원한다. 근거 없는 일반 순화 문구는 제거했다. 추천이 없을 때 아이콘을 누르면 연결된 원문을 직접 볼 수 있다.

[독립 체험](../prototypes/reply-guard-live.html)은 준비한 스마트폰 예시로 수업 중 제한과 쉬는 시간 제한을 혼동한 정중한 답글을 보여준다. 첫 Tab은 펼치기, 이후 Tab은 쟁점에 답하기 → 뜻을 확인하기 → 내 입장만 쓰기 순환이다. Enter 적용과 Esc 복귀를 유지한다. 새 선택 때 이전 요청을 취소하고 같은 초안의 완료 결과를 재사용한다. 별 애니메이션을 제거하고 고정 심벌 표면과 선택 버튼 위에 빛이 지나는 효과를 넣었다.

독립 HTML 구문과 예시 세 방식, 모의 Reply Guard 6개, feed 6개, API 11개, lint, build, check:extension 통과. 실제 브라우저 애니메이션·사이트 호환성과 실모델 품질은 미검증이다. 적용하려면 확장 및 기존 탭을 새로고침하고 페이지를 분석한다.


### B469: 모범 답안 의견 묶기 1회 비교—부분 개선/미채택
연구 전용 PerspectiveClusterReplay로 첫 해석 재호출 없이 묶기 실행. 저장 실제 요청 일치·원본불변·누락/타인인용/추가필드 거절 테스트, 회귀153 434개/425통과/9생략/실패0/bootJar성공. B401 원문·첫해석·생성설정 유지 +B468 의견 예시3개. 연구 러너 정규화로 required 순서 변경되어 바이트 동일 비교 아님. Gemini1HTTP200/2.749초 HTTP/전체3.171초/3742토큰(입력3337+출력405,추론필드없음). 제안/반박 분리됐으나 comment3 기존프로젝트 범위추가, comment6 질문→반대 그룹, comment8 조건/대안 표현부족. [결과·한계](../research/exemplar-clustering-b469-2026-12-04/experiment.json). 추가호출중단/운영미채택. 다음은 조건부 대안과 실제 묶기 출력형식 예시 보완의 오프라인 검토. 전체 목표 미완료.


### B470: 오답의 원문 근거와 판단 순서를 포함한 묶기 예시
사용자 요청 반영: [완성형 토론 예시2세트/9댓글/오답6개와 이유](../research/cluster-exemplars-b470-2026-12-04/README.md), judgment-guide.ko.txt에 대상→화자/역할→조건→병합→제목대조→원문연결/의미구별 순서를 작성. 예시는 같은 이유 병합도 포함하며 전부 개별분리하는 편법 아님. 질문을 무조건 중립화하지 않는 기준과 현재 한댓글한그룹 계약 한계를 명시. API0/운영미적용/모델효과미검증. 실제 묶기 검증기로 예시배정/인용복원과 오답근거 원문일치 확인. 회귀154 435개/426통과/9생략/실패0/bootJar성공. 다음 실험은 정규화 순서/첫해석 고정 후 예시 개선을 제한 비교하며 전체 목표 미완료.

### 2026-12-04 Reply Guard 세 점 로딩

직전 심벌 반사 효과를 교체했다. 대기 중에는 기존 로고를 유지하고 처리 중에만 청색·보라색 점 세 개가 서로 다른 곡선으로 움직이다 가로선 하나로 합쳐지고 다시 갈라진다. frontend/src/replyGuard/motion.ts의 SVG와 CSS를 확장과 독립 HTML에서 공유한다. 1.92초 반복이며 결과 표시를 지연하지 않는다. 동작 줄이기에서는 정지한 세 점을 표시한다. 체험 화면의 로딩 반복 보기로 별도 요청 없이 관찰할 수 있다.

[확대 GIF](../prototypes/reply-guard-motion.gif)는 같은 좌표에서 64프레임을 렌더링한 미리보기다. 프레임과 반복 경계를 확인했다. 독립 HTML 구문, Reply Guard 7개, feed 6개, lint, build, check:extension 통과. 실제 브라우저 재생은 미확인이다.


### B471: 오답 해설·완성형 예시도 묶기 오류 지속
B469와 직렬화 contents/생성설정/스키마순서/모델 동일, 예시·판단 지침만 교체해1회. HTTP200/3.551초/총5798토큰(입력5351+출력447), B4693742보다54.9% 증가. comment3 반박분리 유지하나 기존프로젝트 범위발명, comment6 질문을 반대그룹으로 유지, comment8 should항상→검토로 약화. [응답·수동평가·한계](../research/contrastive-clustering-b471-2026-12-04/experiment.json). 운영미채택/추가호출중단. 이 사례의 지침 누적은 보류하며 첫해석의 발화역할/조건·대안 소실과 한댓글한그룹 표현 한계를 오프라인 재점검. 모든 예시학습이 무효라는 결론 아님. 전체 목표 미완료.


### B472: 실제 복합 댓글의 첫 해석 손실과 평가 기준 정정
[실제 원문5구절·두 모델 첫해석 대조](../research/opinion-loss-audit-b472-2026-12-04/experiment.json). 3.1은 이전버전 옵트아웃 조건/향후major대안 누락, 3.5는 현재 권장설정 비추천/major조건 누락. 짧은 제목에 모든 조건을 요구하는 기준은 정정: 제목의 입장왜곡과 상세해석의 내용보존을 분리. 원문전체 인용이 남아 있어도 해설누락은 해결되지 않음. 기존 CommentPositionsResearch/PositionClusterResearch가 이미 존재하고 B22/B59 실패도 있으므로 새 다중배열을 해결책으로 중복 구현하지 않음. API0/운영변경없음. 다음은 기존 다중입장 출력에서 실제 동일내용을 보존했는지 대조한 뒤 첫해석 후보 여부 결정. 전체 목표 미완료.

### 2026-12-04 뉴스 댓글용 가로 로딩

이전 원형 미리보기는 비교용으로 남겼다. 현재 체험 HTML과 확장은 댓글창 왼쪽에 정렬한 낮은 직사각형을 사용한다. 대기 중에는 심벌과 Reply Guard 이름, 처리 중에는 고정 심벌과 96×24 가로 애니메이션을 보여준다. 세 획이 왼쪽부터 물결처럼 짧아지고 이어진 뒤 다시 갈라진다. 로딩 외곽은 140×34px, 한 주기는 2.16초다. 결과가 오면 같은 왼쪽 기준에서 추천 막대가 확장된다.

[뉴스 배치 미리보기](../prototypes/reply-guard-horizontal.gif)는 동일한 좌표로 그린 72프레임 합성 예시다. 체험 화면의 로딩 반복 보기에서도 같은 위젯 스타일을 사용한다. 프레임과 HTML 구문을 확인했으며 실제 뉴스 사이트에서의 브라우저 재생은 미확인이다.


### B473: 기존 다중입장4개 결과도 누락·부정범위 오류
[동일 실제댓글 원문 일치 확인/출력4개 수동대조](../research/multi-position-audit-b473-2026-12-04/experiment.json). B402/B403 3.1/3.5 모두5가지 요구 의미 완비 실패. 특히 B403 3.1 비권고→비사용권고 강화, predates-me 배경→비권고 이유 발명. 다중배열/높은thinking만으로 해결되지 않음. 부정범위·이유비약·조건/양태 수동모범4개를 별도 보존, 모델결과나 개선증거 아님. API0/운영변경없음. 다음은 예시 누적 대신 관련 예시 교체 후보 검토, 첫해석 정확도 우선이며 전체 목표 미완료.


### B474: 원문 해설 모범 예시2개 후보 미통과
B437 fixed 지침+다른 소재 N02목록조건/N03화자평가 예시2개 및 오답설명 추가, 기존16원문/6고정묶음으로1회. Gemini3.1HIGH HTTP200/11.215초/총8286토큰(입력4807+답842+추론2637). 직접취득·다음날 관계 보존하지만 일반법인 거래 누락, M&A거래 축약, 순매도→매도, 매수가능주체→매수전망, 변동성안정→하락방지 변경. [전체원문대조·답안](../research/narrative-exemplars-b474-2026-12-04/experiment.json). 구조통과이나 의미미통과/운영미채택/추가호출중단. 고정묶음/기존기사 단회여서 문단구성능력·범용효과 입증 아님. 다음은 누락과 양태변경을 함께 다루는 최소 예시/평가 설계를 오프라인 점검하고 지침 단순누적은 보류. 전체목표미완료.

### 2026-12-04 Reply Guard 원형 로딩
42px 흰 원과 대기 로고를 복원했다. 분석 중 원 안에서만 기사처럼 놓인 세 줄이 세 점으로 모이고 한 획으로 이어졌다가 다시 펼쳐진다. 주기는 2.16초다. 기존 가로형 미리보기도 비교용으로 보존했다. [뉴스 댓글 모형](../prototypes/reply-guard-news-circle.gif)과 [HTML](../prototypes/reply-guard-live.html)을 갱신했다. lint, build, 확장 검사, 댓글 맥락 및 Reply Guard 테스트 통과. 렌더링한 프레임을 확인했으며 실제 브라우저 동작은 미확인이다.


### B475: 실제 기사 완성형 수동 해설 기준
[원문16구절의 수동 기준 답안](../research/article-reference-b475-2026-12-04/README.md) 작성: 기존6묶음/11해설문단/1257자(원문1149자). 거래대상목록·직접취득·순매수/순매도·가능성/전망·평가귀속 포함. coverage-review.json에 각구절 요구의미와 답안위치 연결, 전체ID/묶음범위 기계검증. 모델생성결과/독립정답/사용자이해도 검증 아님. 같은 기사 프롬프트에는 정답을 넣지 않고 평가기준으로 보존. API0/운영변경없음. 자동 누락판정은 아직 입증되지 않았고 전체목표 미완료.


### B476: 예시 누적·평가정답 혼입 방지 연구 도구
연구 전용 scripts/research/teaching_pack.py 작성. 작업별1~3개 명시선택, 오답포함시 이유필수, 현재/heldout 원문 완전일치 재사용 거절, 메타데이터 허용필드 투영, 동일마커 누적거절. 글자/바이트/해시만 기록하고 토큰은 실측 전 null. 정확한 공백정규화 일치만 탐지하며 의역 유출이나 누락된 보호자료는 보장 못함. [검증·후보](../research/teaching-pack-b476-2026-12-04/experiment.json), Python전체64테스트 통과. N02/N03 후보는 도구검사용이고 B474실패를 다시호출하지 않음. API0/운영변경없음/품질개선미검증. 전체목표미완료.


### B477: 실제 의미변화3종의 독립 대조 입력
[순매도/가능성/비권고 실제오답과 수동교정 6입력](../research/meaning-controls-b477-2026-12-04/experiment.json) 준비. 각 요청 원문+답안1개만, 판정/교정상대/오류설명은 별도expected에 보관. 기사는 원문16구절과 페이지발행시점을 함께 보존해 후보의 날짜를 근거없이 오판하지 않도록 함. 댓글은 전체 원문. 동일쌍 원문동일/답안차이/입력필드 검증. 의미일치 검증과 전체누락검증은 별개이며 교정본은 수동·모델성과 아님. API0/운영변경없음. 기존 의미검토의 오경고 사례와 지침 대조 후 최소1건 후보 판단, 전체목표 미완료.

### 2026-12-04 Reply Guard 근거 요약과 정렬
추천문은 흰 바탕에 두고, 아래 옅은 회청색 영역에 판단 이유를 기본 두 줄까지만 표시한다. 원문 비교를 열면 전체 이유와 인용·관점이 보인다. 긴 추천이나 좁은 화면에서는 스크롤을 허용한다. 원 안의 로고를 가운데로 맞추고 추천창은 화면 여백 안에서 댓글창 양끝에 맞췄다. HTML 재생성, lint·build·확장 검사·댓글 및 Reply Guard 테스트 통과. 실제 브라우저 배치는 미확인이다.


### B478: 순매도 검토 consistent와 평가기준 재검토
기존 B180 의미보존 지침 그대로 실제단독1건, Gemini3.1HIGH HTTP200/4.651초/총2779토큰(입력1634+답102+추론1043). 판정consistent, 사전expected meaning_changed와불일치. 그러나 순매도95조초과→매도95조초과는 반드시 거짓이 아니라 정보약화일 수 있어 명백한모순 탐지양성으로 부적합. 리뷰이유는 순매도도 남았다고 서술해 정확한 차이인식 증거도 부족. [응답·사후재판정](../research/net-review-b478-2026-12-04/experiment.json). B477사전정답은 보존+별도재판정 추가, net쌍 이진오류율에서 제외 권고. 중요정보보존과 논리적일치 평가를 분리하며 무조건 검토기실패/성공으로 세지 않음. 추가호출중단/운영변경없음. 전체목표미완료.


### B479: 의미충실성·내용보존·가독성 평가축 분리
scripts/research/semantic_reviews.py에 rubricAxes 선택적지원 추가. 명시시 모든 기준의 축 필수, 기존기록은 unspecified_legacy로 유지해 추정재분류하지 않음. axes.csv 별도출력, API/토큰은 작업행만 남겨 중복집계 방지. B474 실제답안6개 선택기준을 파일해시/JSON위치와 연결: 순매도정보·일반법인누락/직접취득보존, 가능성변화, 순매도논리판정과실제독자이해도 미판정 분리. [보고서](../research/separate-quality-axes-b479-2026-12-04/semantic-reviews.json). 모든축통과=완성 점수나 모델순위로 만들지 않음. Python전체67테스트통과/API0/운영변경없음. 전체목표미완료.


### B480: 동일해설 후보3.5 제한비교에서 내용보존 개선
B474 3.1과 요청바이트동일/모델만3.5,1HTTP200/14.098초/총10432토큰(입력4807+답868+추론4757,캐시3117은입력부분). 기존8286 대비25.9% 증가. 일반법인·M&A주식거래·순매도·연간기준·살수있음·직접취득 보존. 도입평가단정/든든하게첨가, 변동성안정→지수방어, 올해잔여재원 한정누락은 남음. [원출력/동일기준대조](../research/narrative-model-comparison-b480-2026-12-04/experiment.json). 선택5기준 보존을 전체성공으로 보지않음. 단회/기존기사/고정묶음한계, 운영미전환. 다음은 같은후보 다른실제자료 장르로 전이 확인할지 결정하며 전체목표미완료.

### 2026-12-04 Reply Guard에서 원문과 관점을 먼저 제시
초기 스마트폰 토론의 찬반 두 사례를 복원하고 수업 시간과 쉬는 시간을 혼동하는 사례도 남겼다. 펼치면 상대 또는 본문 인용과 초안의 해석 차이를 먼저 보여준다. 내 입장을 보존하며 근거에 답하기, 범위 묻기, 내 입장만 남기기를 선택한다. 단순한 의견 차이나 말투에는 개입하지 않는 방향이다.
독립 HTML은 준비한 관점과 문장을 확장과 같은 linkedContext로 대조하고 일치하는 예시에 준비된 답글을 쓴다. 서버 추론을 추가하지 않았다. 일반 확장은 기존 분석 연결과 기기 내 모델 지원 여부에 의존한다. 생성 HTML 구문, 모의 환경의 세 사례별 세 선택, Reply Guard 8개, feed 6개, lint, build, 확장 검사를 통과했다. 실제 브라우저 화면과 일반 입력의 추론 품질은 미확인이다.


### B481: 동일 후보 NASA 전이에서 단위 오류
B480과동일prompt/3.5HIGH, 원문23구절+기존5묶음만 전달(초안/힌트제외).1HTTP200/16.473초/총9779토큰(입력4376+답1730+추론3673). 3개월주기/설계2600 vs예상1800/안전신호vs후속데이터는보존하지만 화씨100만→섭씨100만,2600/1800화씨누락,남은주임무→주임무전체,Westlake국장→부국장 오류. [전구절검토](../research/narrative-transfer-b481-2026-12-04/experiment.json). 기존리터럴힌트는380만/43만 올바른표현도원문문자없음으로표시하고온도단위변화를특정못함. quantity_literals는기간/횟수범위로온도지원없음. 추가호출중단/모델전환안함. 다음은일반단위보존 진단후보 검토, 과거연구원문이므로독립새평가아님. 전체목표미완료.

### 2026-12-04 Reply Guard 추천 이유를 바로 표시
추천창에서 원문 비교 펼치기와 별도 인용 목록을 제거했다. Tab을 누르면 원문 맥락과 이번 수정의 이유를 한두 문장으로 바로 읽는다. Tab으로 대안을 바꾸면 설명도 함께 바뀐다. 기기 내 모델 설명은 75자까지 허용하며 화면에서 자르지 않는다. 추천이 없을 때의 별도 원문 확인 기능은 유지한다. 체험 HTML의 세 사례와 아홉 가지 설명을 모의 환경에서 확인했다. lint, build, 확장 검사, Reply Guard 및 댓글 테스트 통과. 실제 브라우저와 실모델 품질은 미확인이다.


### B482: 명시 온도 값·단위 진단 연구 구현
scripts/research/temperature_literals.py: 영한화씨/섭씨·천/만/million 표기와 정확절대온도환산 지원, 변화량문맥은미해결표시. 실제B481에서단위교체1+명시단위누락2 탐지. NASA고정수치규칙/자동교정없음. 설계vs예상역할/범위/반올림/암묵단위는판정못하며 값존재≠품질인증. [진단·한계](../research/temperature-diagnostic-b482-2026-12-04/experiment.json). Python전체73통과(API0), 올바른환산/수량표기/변화량거절/역할교환비인증테스트포함. 연구전용이고운영수치검사교체아님. 다음은전체해설원문연결에진단을적용할때 문맥이유지되는지검토후통합판단. 전체목표미완료.


### B483: 원문연결별 온도진단과 실제답안 대조
temperature_literals.audit 추가: sourceIds가 연결한 문단만 대조, 다른문단같은숫자로누락가림방지/알수없는참조·중복단위거절/미연결별도표시. 실제NASA전체23구절답안 정규화후 section10힌트3개, 온도단위3곳만 수동교정한대조는힌트0. 모델수정성공/전체정확성증거아님,다른번역오류남음. [원답안·대조·진단](../research/linked-temperature-b483-2026-12-04/experiment.json). Python77통과/API0/운영변경없음. 제목·설계/예상역할·개체연결은진단범위밖. 다음은기존부분수정연구경로에제한힌트전달의타당성검토,전체목표미완료.

### 2026-12-04 Reply Guard 검사 종료와 중단 전환
수정 제안이 없으면 원 안의 로딩이 파란 체크로 이어진다. 일반 화면에서 검사 불가·실패는 기본 로고로 돌아간다. 독립 체험에서는 준비된 비교에 제안이 없는 경우에도 체크가 나오며 AI 실행을 의미하지 않는다. 재입력하면 다시 검사한다. 닫을 때 이전 배치를 유지한 채 조작을 막고 접으며, Esc로 대안 요청을 취소하면 늦은 결과를 버린다. 키 반복으로 연속 닫히는 현상도 막았다.
체험 HTML의 ‘로딩과 체크 보기’와 [전환 모형](../prototypes/reply-guard-check.gif)을 추가했다. HTML 구문, 모의 동작 8개, 댓글 6개, lint, build, 확장 검사 통과. GIF는 별도 렌더링이며 실제 브라우저 전환은 미확인이다.

### B484: 오답 이유·판단 근거·과잉 교정 경계 보강
사용자 요청에 따라 교육용 합성 예시 8개를 추가했다. 각 사례에 원문/모범 답/오답/왜 틀렸는지/원문 판단 앵커/정상 표현 경계를 연결했다. 단위와 역할, 허용과 확정, 중요 내용 누락, 인과 첨가, 부정 범위, 질문의 입장 변환, 일반화와 의도 추정, 정상 가치 차이를 다룬다. [예시](../research/decision-exemplars-b484-2026-12-04/examples.json), [판단 지침](../research/decision-exemplars-b484-2026-12-04/judgment-guide.ko.txt). 의미 왜곡·세부 누락·가독성·판정 유보를 구분하며 사용자용 5단계 분류 변경은 아니다. 원문 앵커 일치, 작업별 4팩 구성, 평가 원문 미포함 및 중복 거절 확인; Python77통과. API0/모델 효과 미검증/운영 적용 없음. 온도 부분 수정 실호출은 이번에 하지 않았다. 예시의 개선 효과를 보편적 성공으로 주장하지 않으며 기존 실패와 정상 대조를 함께 유지한다. 전체 연구 목표 미완료.

### B485: 실제 NASA 답안의 온도 부분 수정 1회
기존 NarrativeEditTargets 경로로 B481 원답안과 원문, 단위 진단 후보를 전달했다. 수동 정답/교육 예시는 넣지 않았다. 무료 existing/3.5HIGH, 1HTTP200/10.896초/7815토큰(입력4358+답404+추론3053). 모델은 화씨 단위 세 곳을 복원했고 설계2600/예상1800을 유지했다. 그러나 repaired의 draftQuote에 원답안 표현들을 쉼표로 합쳐 반환해 HINT_REVIEW_CONTRACT로 전체 결과 거절. 실사용 성공 아님. 추가 호출 없음.
원문 인용·문장 ID를 오프라인 대조해 두 수정문만 적용한 연구 산출물에서 그 외 텍스트/제목/원문 참조가 동일함을 확인했다. 온도 힌트는 0이나 can exceed→넘는 단정은 남고, 임무 기간·직책 등 다른 기존 오류도 남아 있다. [실제 응답·실패와 의미 검토](../research/temperature-repair-b485-2026-12-04/experiment.json). 오프라인 적용본은 운영 검증 통과본이 아니다. 다음은 자유 텍스트 근거 영수증을 중복 생성시키기보다 서버 소유 수정 구절에서 근거를 복원하는 연구 계약을 검토한다. 의미 정확성 검사는 별도로 유지해야 한다. 프론트/8080/계정/키/503 정책 변경 없음, 전체 목표 미완료.

### 2026-12-04 Reply Guard 빈 입력창 소개
빈 댓글창에서 원형 아이콘을 누르면 제공된 Reply Guard by ScrollFact 전체 로고와 짧은 기능 설명, Tab·Enter·Esc 안내가 펼쳐진다. 댓글창 포커스를 유지하고 입력하면 검사로 전환한다. 전체 로고, 닫기, Esc로 접을 수 있다. 내용이 있는 경우 기존 추천 또는 원문 확인 동작을 유지한다. 독립 HTML 구문과 로고 포함 여부, 모의 동작 8개, 댓글 6개, lint, build, 확장 검사 통과. 실제 브라우저 배치는 미확인이다.

### B486: 부분 수정 근거를 문장 ID로 복원하는 연구 경로
NarrativeHintReferences 및 runner의 명시적 hintTargetReferences 옵션 추가. 기본값 변경 없음. 힌트별 targetIds를 서버 소유 문장/수정에 연결해 기존 exact draftQuote를 복원한다. repaired는 같은 원문 근거의 실제 수정문, preserved는 미수정 문장, unresolved는 빈 목록을 요구한다. 다른 문단/중복/존재하지 않는 ID, 잘못된 상태, 다른 원문 근거를 거절하며 기존 원문 인용·변경 적용 검증을 계속 수행한다. append-only에는 적용하지 않는다.
B485 실제 모델 수정문은 그대로 두고 근거 영수증만 기존 수정 ID로 오프라인 변환하여 재생했다. 예상된 두 문장 외 내용 불변을 포함한 결과 일치. 새로운 모델 응답 성공은 아니며 can exceed의 단정화 문제도 그대로 남음. 연구 API0; 회귀156 총440/431통과/9생략/실패0/오류0, bootJar성공. [검증 기록](../research/hint-references-b486-2026-12-04/verification.json). 운영8080/프론트/계정/키/503정책 변경 없음. 다음은 이 형식의 실모델 준수 여부와 조건·가능성을 보존하는 수정 품질을 구별해 확인한다. 전체 연구 목표 미완료.

### B487: 文장 ID 근거 계약 실호출은 503으로 평가 불가
B485와 원문/초안/힌트/기본 지침/모델 설정을 유지하고 hintTargetReferences 형식만 활성화했다. 무료 existing/3.5HIGH, 1HTTP503 UNAVAILABLE/4.343초, 답안 및 사용량 미제공. 토큰은 unknown(null)이며0으로 집계하지 않는다. [호출 결과](../research/hint-reference-live-b487-2026-12-04/result.json). 형식 준수·의미 품질 모두 평가 불가; B486 오프라인 재생 성공과 구별한다. 추가 재시도/모델 전환/운영 변경 없음, 기존 운영503정책 유지. 구조 변경의 실모델 효과는 아직 미확인이고 전체 목표 미완료.

### 2026-12-04 Reply Guard Tab 순환 중 높이 유지
수업 중 제한에 찬성하는 예시에서 짧은 세 번째 답글을 거쳐 첫 추천으로 돌아올 때 창이 다시 커지는 문제를 줄였다. 순환 중 이미 표시한 이유와 추천문의 높이를 각각 확보하고 여백 때문에 스크롤이 생기면 해제한다. 저장된 추천도 같은 전환을 사용한다. 세 번째에서 첫 번째로 돌아갈 때의 높이와 좁은 공간 처리를 모의 검사에 추가했다. 독립 HTML 구문, Reply Guard 8개, 댓글 6개, lint, build, 확장 검사 통과. Chrome 실행이 중단되어 실제 프레임은 미확인이다.

### B488: 원문·답안 실제 구절에 묶인 의미 평가
semantic_reviews에 선택적 sourceEvidence/outputEvidence 추가. 양쪽 인용을 모두 요구하고 각 선언 위치의 실제 텍스트에 있는지 확인한다. 다른 위치·존재하지 않는 인용·한쪽만 있는 기록은 거절한다. 기존 기록은 not_provided로 남기며 소급 인증하지 않는다. 정확 인용은 의미 판정의 정답 증거가 아니라 위치 무결성 검사다. Python79통과/API0.
저장된 B481 NASA 답안의 선택7기준을 실제 원문/출력 구절·해시·위치와 함께 재검토했다. 남은임무→전체기간, 화씨→섭씨, 가능성표현 누락, 국장→부국장 및 최초 이미지의 최초 누락을 구별했다. 설계/예상 역할 및 다음 비행 예정/날짜는 해당 기준에서 보존. [검토 기록](../research/anchored-quality-b488-2026-12-04/reviews.json). 가능성 누락을 “항상 넘는다고 명시”했다고 확대하지 않는다. 전체 품질 점수나 외부 사실 확인, 독립 인간 평가가 아니다. 다음 후보는 이 실패 기준과 보존된 기준을 함께 비교해야 한다. 운영·프론트·키·503정책 변경 없음, 전체 목표 미완료.

### 2026-12-04 Reply Guard 포커스 해제
댓글창과 위젯 밖으로 포커스가 이동하면 현재 모양을 유지한 채 약 180ms 동안 아래로 7px 이동하며 축소·페이드아웃한다. 사라지는 동안 조작과 검사를 중단한다. 같은 입력창으로 바로 돌아오면 전환을 되돌리고 필요한 검사만 재개한다. 동작 줄이기 설정에서는 즉시 숨긴다. HTML 갱신 및 구문 확인, 포커스 복귀를 포함한 모의 테스트 8개, 댓글 6개, lint, build, 확장 검사 통과. 실제 브라우저 애니메이션은 미확인이다.

### B489: Groq 실호출에서 문장 ID 부분 수정 검증 통과
GroqResearchReplay에 명시적 narrative-edit-references 계약 추가. B487의 캡처 요청과 현재 입력·스키마가 같은지 전송 전에 확인하고, 결과에 같은 원문/문장/힌트 검증을 적용한다. 회귀157 총441/432통과/9생략/실패0,bootJar성공. 미지원 hidden reasoning 옵션은 네트워크 전 거절되어 제거했으며 HTTP는 최종1회만 실행했다.
확인된 무료 Groq/openai gpt-oss-120b medium:1HTTP200/4.510초,6596토큰(입력5022+completion1574,reasoning1068은completion부분). 문장 ID 및 원문 인용 검증 통과. 온도3곳 복원, 설계/예상 역할 유지, 두 문장 외 텍스트·메타데이터 동일; B485 오프라인 적용본과 결과 전체가 정확히 일치한다. can exceed→넘는 가능성 누락 및 다른 원문 오류는 그대로 남음. [실제 출력/평가/사용량](../research/groq-reference-repair-b489-2026-12-04/experiment.json). B487 Gemini는503이어서 같은 요청에 대한 품질 우열 비교는 불가. 운영 기본 채택/프론트/8080/계정/키/503정책 변경 없음. 다음은 이 연결 경로에서 조건·가능성 수정 후보를 별도로 검증하되 무조건 추가 호출하지 않는다. 전체 목표 미완료.

### B490: 의미 수정 범위를 넓히자 발언자 삭제·미수정 판정 실패
B481 원답안에 기간/온도/직책 검토 위치를 제공하고 일반 의미 보존 지침으로 Groq120b medium 1회 호출. 오류 위치는 앞선 수동 검토로 선택했으므로 자동 탐지 성능 실험이 아니다. 1HTTP200/8.162초/9166토큰(5806입력+3360completion,reasoning2599는completion부분). 온도는 복원했으나 남은기간 및 가능성 표현은 미수정. 모델은 section21직책에 이름이 없다며 Joe Westlake를 삭제하려 했고 부국장 오역은 유지했다. 실제 입력에 section20 이름 및 section22 이름·직책·발언 전체가 존재함을 확인했다. 문맥 누락이 아니라 제공된 문맥을 활용하지 못한 오류이며 좁은 힌트의 영향은 가설이다.
speaker-review가 미수정 문장ID까지 repaired로 제출해 HINT_REFERENCE_CONTRACT 거절. [실응답·검토](../research/semantic-repair-b490-2026-12-04/experiment.json). 재호출/운영 채택 없음. 다른 이름·직책의 합성 N11 원문/정답/오답/판단기준을 추가해 검토 구절이 유일한 근거가 아니며 이름 연결은 명시 근거로 확인하도록 했다. 아직 모델 검증 전 예시다. 수정 후보가 새로운 손실을 만들 수 있으므로 정상 대조와 함께 검사해야 한다. 전체 목표 미완료.

### B491: 수정으로 사라진 원문 다중 토큰 표현 진단
scripts/research/removed_source_phrases.py 추가. 기존 repair_audit의 원문 소유권·단위/문단/제목 불변 검사 후, 수정 전 삭제·교체 구간에서 연결 원문과 정확히 일치하는2토큰 이상 표현이 같은 문단에서 사라졌는지 진단한다. 외부 자료/번역/개체 추론 없음. 정당한 요약도 표시될 수 있으므로 자동 오류 판정/복원/차단으로 사용하지 않는다. 단일토큰·번역명만 있는 경우·문단 안 역할 교환을 놓칠 수 있다.
B490 거절된 모델 편집을 원문인용·대상 문자열을 확인한 뒤 오프라인 적용한 후보에서 Joe Westlake 삭제를 source20/22로 연결해 탐지. 두 원문 출현이지 독립 오류2건이 아니다. B489 실제 검증 통과 단위수정본은 진단0. [진단 및 검증](../research/repair-removal-b491-2026-12-04/verification.json). B490은 여전히 계약 거절 상태이며 오프라인 적용본을 통과로 바꾸지 않는다. Python83통과/API0/운영변경없음. 다음은 부분 수정의 신규 손실을 이 진단과 의미 검토로 함께 확인하며, 누락 진단0을 전체성공으로 처리하지 않는다. 전체 목표 미완료.

### B492: 완결된 발언 구절로 기준 변경, 개선과 신규 손실 동시 확인
B490과 입력/초안/모델/설정/지침/스키마를 유지하고 speaker-review 근거만 직책 단독section21→이름·직책·인용이 함께 있는section22로 바꿨음을 요청 비교로 확인. Groq120b medium 1HTTP200/9.549초/9768토큰(5849입력+3919completion,reasoning2915포함). 이름을 유지하고 직책을 부문장으로 고쳤으며 기존 구조검증 통과. 그러나 남은기간·가능성은 미수정, 철을 녹일 정도라는 설명 삭제, 검토 외 section23 날짜 연도 반복 수정 발생. 한 쌍 비교로 인과 확정하지 않음. [결과](../research/context-anchor-b492-2026-12-04/experiment.json). B491 영어원문 정확표현 삭제 진단은 이번 한국어 설명 삭제를 잡지 못해 진단0; 정상 인증 아님.
연구 NarrativeEditResearch에 선택적 restrictEditsToReviewHints 추가: 켜면 스키마의 원문ID를 힌트 범위로 제한하고 적용 시 문단/원문 쌍을 검사해 범위 밖 편집은 EDIT_OUTSIDE_REVIEW_HINTS로 거절. 기본 동작 유지, 의미 정확성이나 허용 범위 안 손실은 보증하지 않음. 회귀158 총444/435통과/9생략/실패0,bootJar성공. 운영/프론트/8080/키/503정책 변경 없음. 전체 품질 목표 미완료.

### B493: 문장 내부 구간 교체 후보 구현·오프라인 검증
연구 NarrativeEditSpans 및 Groq narrative-span-references 계약 추가. 문장ID별 공백 단위 토큰번호를 제공하고 startToken/endToken(양끝포함)/text 교체 목록으로 서버가 원래 문장을 복원한다. 수정구간 밖 문자열·공백·문장부호 보존. 정수/범위/중복겹침/대상 검증 후 기존 힌트ID·원문인용·소유권·부분수정 검증을 계속 적용한다. append-only와 혼합하지 않음.
B481 실제 초안에서 수동으로 선택한 온도3곳 교체가 B485 교정 대조본과 정확히 같고 철을 녹일 정도라는 설명도 유지됨. 이는 모델의 구간 선택 성공이 아니다. 구간 내 잘못된 표현이나 과도하게 넓은 선택은 여전히 가능하며 의미 판정은 별도다. [검증](../research/span-repair-b493-2026-12-04/verification.json). 회귀159 총449/440통과/9생략/실패0,bootJar성공/API0. 운영/프론트/8080/키/503정책 변경 없음. 다음은 비용을 고려해 제한된 실호출로 모델의 구간 선택과 원문 보존을 확인할지 판단한다. 전체 목표 미완료.

### B494: 구간 수정 요청은413, 입력 표 간소화 후보 준비
B492 원문·초안·힌트에 B493구간계약과 restrictEditsToReviewHints 적용 후 Groq무료1회 호출. HTTP413/rate_limit_exceeded/TPM, 제공자보고 requested8556>limit8000. 답안/사용량 없음, 의미품질 평가불가, 추가호출없음. [결과](../research/span-live-b494-2026-12-04/experiment.json).
공백 토큰 표의 반복 index/text 객체가 입력을 키워 선택적 compactEditTokenTable 추가. 번호를 배열 위치로 표현하여 원문·초안·토큰 전체는 그대로 두고 반복 필드만 제거. 실제 user payload UTF8 26122→22182바이트, 토큰수는 아직 미측정이며 한도통과 보장 아님. 기존 형식 기본 유지. 전체 회귀160 총450/441통과/9생략/실패0,bootJar성공. 문자열 배열/원래 토큰 동일성, 그 외 입력 동일성 검사. 다음 제한 실호출용 plan-groq-b495.json 준비만 했고 호출하지 않았다. 운영/프론트/8080/키/503정책 변경 없음, 전체 목표 미완료.

### 2026-12-04 Reply Guard 메인 통합 인계
새 2172×724 투명 로고를 일반 확장과 독립 HTML에 적용했다. 메인 ScrollFact 로고는 유지했다. [통합 안내](../development/reply-guard-integration.md)에 제품 의도, 연결 파일, Reader 자료 계약, 모델과 예시 구분, 키보드 동작, 빌드·병합·검증 순서를 정리했다. 전달용 output/reply-guard/ReplyGuard-Integration.zip에는 안내, Git 바이너리 패치, HTML, 로고가 들어 있다. 현재 작업본에는 이미 반영되어 있다.
기준 a334565의 frontend와 assets/branding을 별도 복사해 패치 적용·역검사, HTML 재생성 일치, 확장 빌드·검사, lint 및 테스트를 확인했다. 원본 PNG 인라인 포함으로 번들 크기 경고가 있다. 실제 브라우저와 일반 입력 모델 품질은 미확인이다. 서버 답글 생성, 브랜치 병합, 배포는 진행하지 않았다.

### B495: 간소화 구간 교체 실호출 통과, 표현·의미 문제 잔존
Groq120b medium 무료1HTTP200/9.304초/10839토큰(6906입력+3933completion,reasoning3261은completion부분). compact token table 입력으로 이전413해소; 구간 교체/힌트/범위 검증 통과. 실제4개 구간 외 문자열과 모든 메타데이터 정확 보존. 이름·철을 녹일 정도 설명 유지, 검토 외 날짜변경 없음. 직책은 부문장으로 수정. [실제 출력·대조](../research/compact-span-live-b495-2026-12-04/experiment.json).
하지만 남은임무기간/가능성 누락 미수정, 2600도 화씨까지/1800도 화씨까지라는 어색한 어순 발생. 온도 스캐너의2개잔여힌트는 이 후치단위표기를 지원하지 않기 때문으로 단위없음 확정으로 처리하면 안 됨. 의미/문체 품질미달로 운영미채택. 특정기존원문·수동검토위치·단회 한계 및 범위제한동시변경을 기록. 이번 결과를 전체효과나 모델우열로 일반화하지 않음. 운영/프론트/8080/계정/키/503정책 변경없음. 다음은 추가 복구 호출을 반복하기 전 의미·문체 후보를 정리하고 검증한다. 전체 목표 미완료.

### B496: 최초 생성으로 돌아가 다화자 기준 해설 정리
B431 저장된 기록관/기사 초기 생성과B432~438 검토를 다시 읽었다. 기록관은6원문 대부분을 보존했으나 민수의본인확인/공개게시 구별을지연에게옮기고 찾는과정공개→기록공개로바꿨음. 수동 기준해설5단위6해설문단을 작성하고 source/ref 정확인용19개로 목적·발언자·우려대상·조건·예외·선택/의무·미확정을 연결했다. [기준해설](../research/archive-reference-b496-2026-12-04/reference.json), [검토기준](../research/archive-reference-b496-2026-12-04/coverage.json). 같은 원문 평가 프롬프트에 기준답안을 넣지 않는다. AI 생성 성공/사용자 이해도 증거가 아니다. 원문ID6개 연결/19구절일치 확인,API0/운영변경없음.
다음 후보 가설은 같은 의미단위 안에서도 발언자가 바뀌면 해설 문단을 분리하고 이름을 명시하는 것. 문단 분리만으로 귀속이 정확하다고 보지 않고19조건 및 새주장 여부를 확인해야 한다. 별도 미사용 대화로 전이 확인 전 채택 금지. 부분 수정 호출을 계속 반복하기보다 최초 생성의 보존을 우선 개선한다. 전체 목표 미완료.

### B497: 화자별 문단 지침의 최초 생성 개선과 한계
연구 narrative-speaker-paragraphs 계약 추가. 현재 운영 초기 해설 요청에 고정 화자별 문단 지침만 추가하며 본문/스키마/원문 범위 검증 유지. 기본 운영 경로 변경없음. 회귀161 총451/442통과/9생략/실패0,bootJar성공.
B431기록관과동일원문/기본지침/설정/Groq120b medium,1HTTP200/6.435초/5394토큰(3183입력+2211completion,reasoning1502포함). 단위2에서민수/지연 해설을분리하여 기존발언자오귀속과우려대상변경이이번에는없음. B496사전19선택기준18보존/목적1누락. [실제응답/전체19항목검토](../research/speaker-generation-b497-2026-12-04/review.json). 추가로지연을그녀라고하여명시되지않은성별암시,운영팀소속구체화,불일치보고요청주체가불명확한문장 발생. 전체품질통과/운영채택아님. 기준답안은입력미포함,동일기존합성원문단회/역사기준선변동한계. 다음은새다화자자료에서불명확한속성추정없이조건보존하는지확인한다. 프론트/8080/키/503정책보존,목표미완료.

### 2026-12-04 ReplyGuard Groq 연결 — 기존 연구와 병행
사용자가 완성한 ReplyGuard UI를 전달하고 연결 구현을 요청했다. 이 범위에 한해 프론트 변경을 승인한 것으로 진행했다. ZIP 패치는 이미 현재 소스와 연결되어 있어 재적용하지 않았다. 기존 원문·의견 분석 품질 목표는 미완료/유지하며 B497 후속(새 다화자 자료에서 귀속·조건 보존)이 다음 연구다. ReplyGuard 연결을 원문 해설 품질 연구 완료로 간주하지 않는다.

일반 확장에 분석 완료 원문을 조건으로 Groq 전용 어댑터/백그라운드 전송/동적 댓글 입력 탐색을 추가했다. 디자인·로고·원문 연결·IME·적용(게시하지 않음)을 유지한다. 독립 체험판의 기존 로컬 경로는 보존한다. API `POST /v1/reader/reply-guard`, 서버 환경 GROQ_API_KEY 사용, 메인 프로필 키/503정책 그대로. 위젯 소개에 전송 고지 추가. 응답 원문/초안 인용·길이 검증, 실패와 수정없음 구별, 본문 로그 없음. 서버 동시2개/12초 한도, 자동 재시도 없음. 현재8080 서버 재시작/커밋/푸시 없음. 실행은 `python3 scripts/run-backend-with-groq.py`로 기존 ignored .env.groq를 읽되 키 출력 없이 전달한다.

실호출2회 200: 2.336초/1179토큰, 1.665초/1307토큰. 첫 결과는 상대 입장을 사용자 입장으로 바꿔 품질 실패. 화자·실제 답글 규칙과 올바른/잘못된 예시 추가 후 같은 사례에서 사용자 입장 보존. 단회 개선을 일반 품질 통과로 보지 않는다. [원응답·검토](../research/reply-guard-integration-2026-12-04/review.json).

제약: 전체 글 아닌 기존 linkedContext의 관련 본문3개+댓글1개. iframe/닫힌 Shadow DOM 입력창 미지원. 실사이트 브라우저 검증 미완료. 클라이언트 요청 취소가 진행 중 Groq 서버 요청을 중단한다고 보장하지 않는다. 사용자별 Groq 키 UI와 명시적 전송 설정은 후속. [API/통합 상세](../development/reply-guard-integration.md).
최종 검증: 백엔드456개 중446통과/10선택생략/실패0/오류0, bootJar 성공. 프론트 lint/build/check:extension 성공, API11·feed6·ReplyGuard9 테스트 통과. 실호출은 별도2회 수행했다. 실제 사이트에서 댓글 입력창 감지·위젯 배치까지 확인한 결과는 아직 없다. 기존 큰 content bundle 경고는 남아 있다.

### B498~B499: 새 다화자 이슈 토론에서 화자별 해설 후보 전이 검증
B497 후보 지침/모델/Groq120b medium 그대로, 새 합성 문서 편집 도구 백업 토론7원문과 사전20조건을 작성했다. 기준답안은 입력하지 않았다. B498은 HTTP400/json_validate_failed(5.692초)로 해설 없음. 지침·입력·요청해시 그대로 B499 재호출은200(6.951초),6171토큰(3338입력+2833completion,reasoning1782포함). 실패 호출 사용량 미제공이며0으로 합산하지 않는다.
[입력·사전기준·원응답·20항목 검토·수동 기준해설](../research/speaker-transfer-b498-2026-12-04/review.json). 20항목17보존/3부분변형: 조건부 정정을 오해 발생으로 단정, 서버 백업만의 조건을 백업 전체로 넓히는 설명, 조건부 비교 의향을 옵션 추가/기본값 유지 제안으로 구체화. 원문 인용이 정확해도 뒤 해설이 의미를 바꿀 수 있다. 단위2 화자별 문단 지침도 미준수. 7원문→7단위/인용뒤재설명 중복/합니다체 남음. 운영 미채택. 수동 기준은 2~4원문을 같은 쟁점의 화자별3문단으로 묶은5단위로 작성. 전7원문ID순서,20출력인용 일치 검증; 의미평가는 수동이며 정확성 자동보증 아님.
이번2HTTP만 사용. 계정/키/503/프론트/운영프롬프트/8080 변경없음. 원래 품질 목표 미완료. 다음은 조건부 발언을 풀어쓸 때 범위·양태 추가를 억제하는 예시/지침을 정리하고 새 사례에서 의미 단위 묶기와 함께 검증한다. 동일자료 기준답안을 예시로 쓴 후에는 미사용 평가셋으로 취급하지 않는다.

### B500: 조건·범위 대조 예시 후보와 인용 진단
연구 전용 `narrative-conditional-paraphrase` 계약 추가. B497 화자 지침에 고정 판단 규칙과 다른 주제의 오답/정답4쌍(조건부 정정, 조건 적용 범위, 비교 의향, 의무화/선택 및 귀속)을 덧붙인다. 원문 payload/스키마/범위검증 유지, gold누출/지침변경/원문누락 회귀 추가. 운영 프롬프트 변경 없음.
B499와동일한알려진백업토론7원문1호출:200/5.158초/6385토큰(4407입력+1978completion,reasoning1117포함). 기존3본문변형은이번출력에서줄었지만, 수빈의‘문서를 뺄 수 있어야 한다’ 요구를‘제외할 수 있어요’로바꿔직접인용. 제목도비교의향을조건부수용으로일반화. 20사전기준18보존/2부분변형. 인용뒤중복설명/해요체는개선됐으나7원문7단위/화자혼합/긴인용복사 유지. 전체품질통과/운영채택아님.
[후보지침·원응답·검토·사용량](../research/conditional-paraphrase-b500-2026-12-04/review.json). `scripts/research/quoted_paraphrase_audit.py`는 연결 원문에 없는 이중따옴표 구간2개를 찾아낸다. 진단용이며 의미변형 판정이나 자동차단 아님. 코드구간 제외/공백정규화/다른원문만일치 구분4테스트추가,Python87통과. 백엔드457중447통과/10선택생략,bootJar성공. 이번실호출1회. 기존계정/키/503/프론트/8080 유지. 다음은 따옴표 정확성과 간접화법·의미단위 통합을 함께 검증; 기존품질목표미완료.

### B501: 완성형 JSON 해설 예시 — 묶기 개선, 범위 추가 잔존
연구전용 narrative-worked-example은B500후보에다른공방주제4원문→2단위/화자별문단완성형JSON예시와간접화법·제목양태규칙을추가한다. 입력/스키마유지,예시출력구조검증/예시ID가실제입력으로유출시거절테스트추가. 백엔드458중448통과/10생략,bootJar성공.
기존알려진백업토론1호출200/6.548초/7688토큰(5157입력+2531completion,reasoning1777포함). [출력/검토/사용량](../research/worked-retelling-b501-2026-12-04/review.json). 7원문→4단위,간접화법증가,이전요구→기능가능및가짜인용2개없음. 하지만기기안에→기기안에만 제한추가,일부다화자한문단,초기입장과뒤조건별도단위분산,해설배경누락잔존. 20기준18보존/범위추가1/제목위험1(본문조건부정정보존하나제목오해정정은전제위험;확정오류와구분). 연결원문에없는이중인용0은의미통과가아님. 운영미채택.
이번API1회,운영/프론트/8080/계정/키/503정책변경없음. 다음은후보고정후미사용자료전이검증. 알려진글을보고지침을계속늘리지않는다. 기존원문/의견분석품질목표미완료.

### B502: 고정 후보의 새 중고거래 토론 전이 — 행위 방향 반전
B501지침/예시/설정완전히고정,새합성중고거래반품토론6원문·22사전기준을작성후1회호출. Groq120b medium/200/5.318초/7123토큰(5078입력+2045completion,reasoning1418포함). [입력/사전기준/실제출력/22항목검토](../research/marketplace-transfer-b502-2026-12-04/review.json). 6원문→3단위로묶었으나19기준보존/1의미변형/2누락. 가장중대한오류는판매자모래가환불할생각→환불받을생각:행위자/수취자방향반전. 사진공동확인전과여울후속답없음도누락. 직접인용불일치0은간접화법충실성증거아님. 고정후보전이실패로운영미채택.
이번코드변경없음,연구호출테스트성공은품질통과와구별. 기존계정/키/503/프론트/8080/외부검증정책유지. 다음용으로기존source-fidelity검토기대조8개(환불방향/질문vs주장/침묵vs동의/표시없음vs미완료 각정오쌍)를라벨무작위순서로준비,정답별도파일/입력미포함/아직검토기실호출0. 검토기성능을생성품질개선으로오해하지않는다. 원문·의견분석품질목표미완료.

### B503: 기존 원문 충실성 검토기의 정오 대조 평가
B502에서 만든 정답4·오답4를 무작위 ID 순서로, 기존 B432 검토 지침을 바꾸지 않고 평가했다. 정답은 요청에서 분리했다. Groq120b medium 1HTTP200/6.499초/4022토큰(1632입력+2390completion, reasoning1495포함). [원응답·자동 집계·수동 이유 검토](../research/fidelity-controls-b503-2026-12-04/review.json).
결과는 오류3검출/오류1정상통과/정상4통과/오탐0/보류0. 놓친 오류는 모래의 환불할→환불받을 방향 반전이다. 검토 이유에서도 원문이 환불받을 생각이라고 했다며 없는 내용을 주장했다. 따라서 원문ID 증거 복원과 검토기 추가만으로 자동 승인하면 안 된다. 이8개 정확도를 서비스 정확도로 일반화하지 않는다. 누락 탐지는 해당 검토기 계약의 범위 밖이다.
`score_fidelity_controls.py`는 누락·중복·추가 ID를 거부하고 오탐·오류정상통과·보류를 분리한다. 관련3테스트 추가, Python90통과. 이번 운영/프론트/8080/계정/키/503 변경 없음. 연구호출 테스트 통과와 의미품질 통과를 구분한다.
다음 B504 계획은 이미 준비했지만 아직 실행하지 않았다. 같은 지침·후보문장·정답·모델설정에서 환불 후보2개에 판매자/구매자 역할을 밝힌 앞 원문 section-1을 추가한다. 역할 문맥 누락이 원인이라고 확정한 것이 아니며, 추가 문단의 다른 정보와 확률적 변동도 고려해야 한다. 원래 품질 목표는 미완료다.

### B504: 역할 문맥 추가만으로는 환불 방향 오판이 해결되지 않음
B503과 지침·모델·설정·후보8개를 유지하고 환불 후보2개에 판매자/구매자 역할을 명시한 앞 문단만 추가했다. 1HTTP200/6.182초/4268토큰(1738입력+2530completion, reasoning1931포함). [응답·대조·수동 검토](../research/fidelity-context-b504-2026-12-04/review.json). 오류2검출/오류1정상통과/보류1/정상4통과. 환불 방향 오답은 여전히 consistent다. 검토 이유는 원문의 환불할만 되풀이하며 후보의 환불받을과 대조하지 않았다. 소유 원문을 바꾸지 않은 별도 후보도 meaning_changed→needs_review로 변동했다. 문맥의 무효과를 일반화하거나 원인을 확정하지 않는다.
다음 연구용으로 기존 sourceRelations/candidateRelations 스키마를 재사용하는 `source-fidelity-relations-refs` 계약을 GroqReplay에 연결했다. 각 관계의 subject/relation/object/qualifiers 구조와 누락을 검증하며, 구조상 정상이어도 잘못된 verdict는 통과할 수 있음을 테스트에 명시했다. 운영 기능으로 도입하지 않았다. 백엔드459중449통과/10선택생략,bootJar성공.
B505 요청/계획은 준비만 했고 아직 호출하지 않았다. B504 입력 그대로 관계 비교 출력과 일반 지침만 추가한다. 이 변경은 검토 의미 정확성을 보증하지 않는다. 이번 운영/프론트/8080/계정/키/503 정책은 보존. 원래 품질 목표는 미완료다.

### B505: 관계 구조화도 원문/후보 혼입을 막지 못함
B504와 같은 입력에 sourceRelations/candidateRelations 출력과 일반 비교 지침을 추가해1회 평가했다. Groq120b medium 1HTTP200/8.664초/5832토큰(2031입력+3801completion,reasoning1996포함). [원응답·집계·이유 검토](../research/fidelity-relations-b505-2026-12-04/review.json). 오류3검출/오류1정상통과/정상4통과. 환불 방향은 여전히 오판. candidate-2에서는 원문 관계를 환불로, candidate-7에서는 같은 원문을 환불받다로 추출했다. 후보 표현이 원문 해석에 혼입되는 관찰이며 내부 원인 확정은 아니다. candidate-8은 오답 라벨은 맞지만 여울 침묵 대신 가람의 제품상태 동의부정을 비교해 이유도 부정확했다.
B504 대비 관측 총토큰36.6%/시간40.1% 증가, 핵심오류 미해결로 미채택. 비용 비율은 단회 관측이며 지연 일반 추정 아님.
다음용으로 기존 ClaimFrameResearch를 재사용하는 source-only-frames 계약을 연구 경로에 추가했다. ReadingRelationsResearch.input의 허용목록 투영으로 후보/정답을 HTTP 입력에서 제외하고 원문만 추출한다. 유출·원문누락 테스트 추가, 백엔드460중450통과/10선택생략,bootJar성공. 모델 생성 프레임은 미검증 가설이다. B506 계획은 준비했지만 아직 호출하지 않았다. 이번 원문 전용 추출 준비가 실제 품질 개선을 의미하지 않는다. 운영/프론트/8080/계정/키/503/외부검증 정책 변경 없음. 전체 목표 미완료.


### B506: 후보를 보지 않는 원문 전용 관계 추출
원문6개만 전달하고 후보 해설·정답은 제외한 1회 호출이다. Groq120b medium, HTTP200, 11.990초, 6665토큰(입력1821+completion4844, reasoning3722는 completion에 포함). 23개 관계를 반환했다. 판매자의 환불할/구매자의 환불받을 방향과 사진 공동 미확인·여울 후속 답변 부재는 보존했다. 사전22기준 수동 검토는19보존/3부분변형이나, 이는 서비스 정확도가 아니다. 가끔 누락, 제안자를 모래로 추정, 원문에 없는 시스템 주체 생성이 남았다. 발언 경로 추정도 별도 위험으로 기록했다.
연구용 source-fidelity-framed-refs 계약은 모델 생성 관계를 model_generated_unverified 보조자료로만 전달하며 연결된 원문ID만 포함한다. 원문 자체를 항상 함께 제공한다. 누출·연결 범위 검증 추가. 백엔드461중451통과/10선택생략/실패0, bootJar 산출물 확인. 구조 검증 성공은 의미 정확성을 보증하지 않는다.
결과: [검토·원응답·사용량](../research/source-only-frames-b506-2026-12-04/review.json). B507은 동일 정오8개를 미검증 관계와 함께 검토하는 계획만 준비했고 호출하지 않았다. 추출6665토큰/11.990초를 후속 검토 비용에 반드시 합산해야 한다. 운영/프론트/8080/계정/키/503 재시도/외부 검증 정책 변경 없음. ReplyGuard 구현 이후에도 원래 원문·의견 분석 품질 목표를 계속 유지하며, 이번 후보는 운영 미채택이다.


### B507: 원문 관계 보조자료도 행위 방향 오판을 해결하지 못함
B506의 실제 관계 추출 결과를 수동 수정 없이 미검증 보조자료로 제공했다. B504와 후보8개·원문·정답 동일, 원문 우선 지침 및 힌트만 추가. 1HTTP200/6.758초/4497토큰(2625입력+1872completion, reasoning1140포함). 오류3검출/오류1정상통과/정상4통과/오탐0/보류0. 환불할→환불받을 오답은 여전히 consistent다. candidate-8은 정답 라벨이나 다른 화자의 동의 부정을 이유에 섞어 설명도 완전하지 않다.
[원응답·점수·사용량·판단](../research/frame-assisted-review-b507-2026-12-04/review.json). 원문 추출까지 합쳐2HTTP/11162토큰/18.748초(API 관측 지연 합계, 해설 생성 비용 제외). B503 4022토큰/6.499초와 같은 라벨 결과이며 핵심오류 미해결. 단회 합성사례이므로 전체 성능으로 일반화하지 않는다. 이2단계 검토 방식은 운영 미채택한다.
선택 연구 runner 실행 성공 및 출력 구조 검증 확인. 이번 코드는 변경하지 않아 전체 회귀를 반복하지 않았으며 직전461개 결과와 이번 선택 실행을 구분한다. 계정/키/운영서버/503/프론트/1단계 확인하지 않음 정책 유지. 다음은 검토 단계를 더 붙이기보다 생성 단계의 주체·행위·조건 보존으로 돌아가며, 새 여러 주제의 미사용 평가와 정상 의역·누락·서사를 함께 검증한다. 원래 품질 목표 미완료.


### B508: 새 자료 제공 토론에서 생성 품질 검증
B501/B502 narrative-worked-example 지침을 바꾸지 않고 새 합성 하천 관찰 자료 제공 토론9원문/20사전기준을 고정한 뒤1회 호출했다. HTTP200/4.490초/6777토큰(입력5048+completion1729, reasoning1025포함). 9원문→5해설 단위. 20기준19보존/1부분변형: 아직 검토하지 않았다는 원문을 아직 검토 중으로 바꾸었다. 별도로 원문 서술을 은재 발언으로 귀속, 대학에 자료를 받는다는 부자연스러운 조사, 화자 혼합 문단, 질문 의역 작은따옴표, 센서 이상 제목 위험을 기록했다. 정확도 일반화/운영채택 아님.
[원문·사전기준·출력·수동 검토·사용량](../research/data-sharing-transfer-b508-2026-12-04/review.json). 연구 runner 성공/원문 범위 구조 검증 성공과 의미 품질은 구별한다. 진행 상태 보존/서술 귀속/화자별 배열 항목 지침과 다른 주제 오답·정답2쌍을 연구 폴더에 준비했으나 아직 코드·운영에 연결하거나 호출하지 않았다. 알려진 사례 재시험과 새 사례 전이 검증을 분리할 것. 실제 기사·커뮤니티 전반 품질은 아직 미증명이며 원래 목표 미완료. 운영서버/키/계정/503/프론트/외부 검증 구분 유지.


### B509: 진행 상태 보존 지침 후보 — 형식 개선과 의미 후퇴
연구용 narrative-state-preservation 계약을 추가해 B508과 입력·스키마·모델설정 동일, 다른 주제의 상태 보존 오답/정답2쌍 및 화자별 paragraphs 지침만 추가했다. 원문 누락·평가정답 유출·캡처 지침 불일치 검증 유지. 전체 백엔드462중452통과/10선택생략, bootJar 성공.
1HTTP200/4.832초/7123토큰(입력5390+completion1733,reasoning1114포함). 9원문→3단위/7해설문단으로 화자 분리는 개선. 하지만 검토 전→검토 중 오류 잔존, 백업 삭제 시점 확인 필요→확인 후 삭제 절차 창작, 자료 제공 자체 반대 아님 누락. 사전20기준17보존/2부분변형/1누락. 역할·명시적 부연 생략도 별도 기록. [출력·검토·사용량·회귀](../research/state-preservation-b509-2026-12-04/review.json).
운영 미채택. 단회 알려진 사례 비교이며 지침 효과 일반화 불가. 지침 누적을 멈추고 기존 생성·편집 연구를 확인해 원문에 연결된 서술과 의미 단위 편집의 대안을 검토할 것. 새 API 호출 전 중복 실패 확인. 운영/프론트/8080/계정/키/503/1단계 확인하지 않음 유지. 전체 품질 목표 미완료.


### B510: 기존 생성·편집 연구 대조 후 추론량 단독 비교
B489~495 부분수정은 범위 밖 보존 개선과 별개로 의미 오류 미수정, B506~507 원문 관계+검토는 방향 오판 지속, B509 예시 누적은 형식 개선/의미 후퇴였음을 현재 기록에서 확인했다. 중복 편집 파이프라인을 추가하지 않았다.
B508 원문·캡처 지침·스키마 파일을 그대로 재사용하고 Groq120b reasoningEffort만 medium→high. 1HTTP200/17.867초/12928토큰(입력5048+completion7880, reasoning7173포함). 원문9→4단위8문단으로 화자분리는 나아졌지만 검토 전→검토 중 유지, 백업 삭제 시점 확인→삭제 실행 조건으로 변형. 20기준18보존/2부분변형, 별도 귀속·성별 해석·제목 강도 위험 기록. [검토·비용·원응답](../research/high-reasoning-b510-2026-12-04/review.json).
B508 단회 대비 시간3.979배/토큰1.908배. 일반 성능 추정 아니며 high 기본 채택 근거 부족. 코드 변경 없음, 연구 runner 구조 검증 성공과 의미 실패 구별. 다음은 누적 예시를 추가하기 전 생성 기본 지침의 요약/생략 요구 및 스키마 충돌을 점검하고 짧고 일관된 지침 전체 비교를 준비한다. 운영서버/설정/키/계정/503/프론트/단계 구분 그대로. 목표 미완료.


### B511: 기본 지침 감사·간결 후보 연결, 실호출413
기본 reading-narrative 지침과 실제 B508요청을 대조했다. 짧게 요약하라는 직접 모순은 없고 오히려 정보 보존·무제한 길이를 명시했다. 반복 규칙·예시 누적은 확인했지만 오류 원인으로 확정하지 않는다. 연구용 narrative-concise-retelling은 기본 지침에 추가하는 대신 별도1580자 지침으로 교체(B5087433자). 내용 보존·태도·상태·귀속·의미 단위·화자·연속 원문 연결·1단계 미검증 구분 유지. 입력/스키마 동일, 정답유출/원문누락/캡처지침변조 회귀 추가. 백엔드463중453통과/10선택생략,bootJar성공.
실호출1회는 HTTP413/rate_limit_exceeded TPM, 제공자requested9634>limit8000,Retry-After13초,399ms. 응답과 사용량 없음. 요청량을 소비량으로 세지 않고 의미 품질 평가 불가로 기록. 추가 호출 없음. [호출·한계·회귀](../research/concise-generation-b511-2026-12-04/result.json). 지침 단축이 호출 허용을 보장하지 않으며 출력 예산·최근 호출 등 원인은 확정하지 않는다. 다음은 실제 wire 출력 예산/한도 처리 확인 후 재시험을 결정한다. 일부 원문을 버리거나 해설을 짧게 강제해 통과시키지 않는다. 운영/계정/키/프론트/503/외부검증 구분 유지. 원래 품질 목표 미완료.


### B512: 출력 예산 대조는200, 간결 지침 의미 오류 지속
실제 wire에서 B508과 B511 모두 max_completion_tokens16000임을 확인했다. Groq 공식 한도/API 문서는 조직 한도와 출력 상한을 설명하지만 관측413 requested9634 산식을 설명하지 않아 원인 확정하지 않았다. B511 원문·지침·스키마 그대로 출력 상한만6000으로 명시 조정, 무료1HTTP200/8.658초/4410토큰(입력1754+completion2656,reasoning1889포함). stop완료/구조검증통과. 호출시각·제공자 상태도 달라 상한조정의 인과로 단정하지 않는다. 원문을 줄이지 않았고 출력도 잘리지 않았다.
9원문→5단위8문단. 사전20기준19보존/1부분변형(검토 전→검토 중)이며, 원문에 없는 아님에도 불구하고 대조, 서술자를 인물 발언으로 귀속, 해요체 미준수·긴 문장이 추가 위험. [원응답·검토·한도 조건](../research/concise-budget-b512-2026-12-04/review.json). 운영미채택. 코드변경없음/선택연구runner성공, 전체회귀 반복안함. 같은 모델에서 지침·추론 변경에도 상태 오류 반복되어 다음은 기존 무료 대체 모델 연구를 확인 후 고정 입력 모델 비교를 우선한다. 새 실제자료 전이 확인 전 채택 금지. 운영/계정/키/503/프론트/외부검증 구분 보존, 목표미완료.


### B513~B514: GPT-OSS20B 동일 입력 비교, 상태 보존과 원문 복사
현재 Groq 공식 structured-outputs/models/reasoning 문서 및 과거 Qwen B427~430 기록을 확인했다. Qwen은 별도OTPM requestTooLarge 이력이 있어 동일 실패 반복 대신20B를 선택했다. B512 요청의 model만120B→20B, medium/6000/원문/지침/스키마 동일. 최초1HTTP400 json_validate_failed/3.263초/사용량미상. 요청해시 완전동일1회 재시도는200/4.403초/3781토큰(입력1754+completion2027,reasoning1379포함). 총2HTTP 중1성공은 이표본만의관측, 일반 성공률 아님.
[원응답·20기준·한계·사용량](../research/model-20b-b513-2026-12-04/review.json). 이번20개 기준은 모두보존, 검토 전과 백업 삭제 시점 보존. 하지만 서술자를 인물 발언으로 귀속하는 문제3곳, 해요체미준수,9원문→9해설문단 대부분원문복사, 내부보관/전송보류/센서점검의부적절한대단위묶기. 원문복사로보존된결과를유용한해설완성으로취급하지않는다. 운영미채택.
코드변경없음/선택runner통과, 전체회귀반복안함. 다음은20B에기존worked-example을그대로적용하여재구성과보존이함께되는지검토. 알려진자료단회한계와새실자료전이요구유지. 운영/계정/키/503/프론트/단계구분보존. 목표미완료.


### B515:20B 기존 모범해설 지침 비교—본문 상태 보존/재구성 미달
B514와 원문·모델20B·medium·출력상한6000·스키마 동일, 지침을 기존B508 worked-example전체로 교체했다. 평가 원문 모범답안은 주지 않았다. 1HTTP200/4.484초/7387토큰(입력5048+completion2339,reasoning1609포함). 본문20기준보존,검토전/백업삭제시점유지. 그러나 서술자→인물귀속3곳, 연구팀설명을요구로강화한제목, 화자혼합, 제안/조건및센서/후속계획분리, 원문복사성 남음. 해요체만개선으로운영미채택.
[검토·원응답·사용량](../research/model-20b-example-b515-2026-12-04/review.json), [B508~515 호출비교CSV](../research/model-20b-example-b515-2026-12-04/river-comparison-calls.csv). 실패사용량은빈칸(unknown),reasoning은completion부분. 지침/예산/모델차이를기록해단순모델우열·서비스성공률로사용하지않는다. 선택runner통과/코드변경없어전체회귀반복안함.
하천합성사례미세조정은중단하고다음은저장된실제기사에서20B의서사/정보보존/단위묶기를검증한다. 과거기사인지독립새평가인지구분할것. 운영/프론트/계정/키/503/1단계미검증구분유지. 전체목표미완료.


### B516:20B 실제 기사 전이—날짜 역할·인과 강도 오류
사용자가 과거 제시한 Naver기사 저장16원문(B01/B431)을 B51520B/medium/worked-example/6000 그대로1회 분석. 과거 사용자료이며 독립미사용평가아님. 1HTTP200/6.400초/8877토큰(입력5403+completion3474,reasoning2509포함).16원문→7단위. 사전16기준10보존/6부분변형: 당분간범위, 집계연도2024발명/누적범위누락, 통계확인가능한정누락, 일반법인거래누락, 추정인과확정화, 연고점다음날6월23일을고점당일처럼변경/종료일누락.
[원응답·검토·사용량](../research/20b-news-transfer-b516-2026-12-04/review.json). 별도로단위1의2월23일은연결원문1~3밖section14유입,발표대비매수처럼읽히는연결어/제목,해요체미준수. 구조검증통과를내용근거범위통과로보지않음. 합성상태보존이실제기사로전이되지않아운영미채택. B431과지침/예산차이있어모델우열주장불가.
선택runner통과/코드변경없음. 동일지침모델교체반복을멈추고실기사반복오류인날짜역할·단위밖근거유입을기존진단/생성계약과대조한다. 운영/계정/키/503/프론트/1단계미검증정책유지. 원래품질목표미완료.


### B517: 날짜 출력의 원문 범위 진단—API0
기존 NarrativeLiteralAudit는원문날짜누락방향이며같은날짜의사건역할을검증하지못함을코드/테스트에서확인. 연구전용 NarrativeTemporalScopeResearch는해설문단에나온날짜표면을연결원문과대조하고다른문단에만있는후보를반환한다. 기존GeminiTemporalContract추출재사용,Unicode공백정규화,접미사제외핵심표면비교,잘못된참조거절. 운영경로연결없음.
B516실제답안재생에서23일까지/2024년2개후보.23일은section11(6월)과14(2월)모두에있어실제근거인증이아님. 같은날짜의사건반전unit4는새검사로검출못함. 원문누락기존7후보도함께저장. 정상내달/다음달의역도후보로남을수있음을테스트로명시. 자동거절/교정/품질승인에사용하지않는다.
[재생·한계·회귀](../research/temporal-scope-b517-2026-12-04/review.json). 초기2회회귀실패(접미사및복수23일기대값오류)를정정,최종466중456통과/10선택생략,bootJar성공. API0/운영/프론트/계정/키/503변경없음. 다음은기존부분수정에완결된사건원문과함께진단후보를전달할타당성검토. 역할뒤바뀜과추정강도는별도미해결. 목표미완료.


### B518 준비: 날짜 부분수정 입력의 근거 범위 검증
B517 자동 후보2개와 B516 수동 사건순서 후보1개를 구별해 기존 compact span 수정 계약에 연결. 완결된 소유 원문을 사용하고 다른 단위section14를 수정근거로 빌리는 입력 거절 테스트 추가. 기존 NASA 지침 그대로, 평가 정답 수정문 미제공.467중457통과/10생략,bootJar성공/API0. 요청과 plan-groq-b518 준비했지만 실호출하지 않음. [검증·다음 평가 기준](../research/temporal-repair-preparation-b518-2026-12-04/verification.json). 제목·인과·거래항목누락은 수정범위밖이며 전체 자동교정/품질완성으로 주장하지 않는다. 운영/계정/키/503/프론트 유지. 목표미완료.


### B518 실호출: 날짜3곳수정/문장내정보손실
준비된span수정1HTTP200/Groq120b medium/12.431초/8980토큰(입력5604+completion3376,reasoning2655포함). 자동후보2+수동사건후보1 모두 날짜목표수정:23일제거,잘못된2024제거및올해들어이날까지복원,연고점다음날6월23일관계복원. 그러나3개편집모두문장전체토큰선택. 단위1금융/상장사/일일/매수한정삭제,새했다체혼합. 다른단위에남아있는내용과대상문단손실구분. 기존추정인과확정/일반법인누락등미수정.
실제구간복원결과와edited-draft정확일치,선택구간밖문자/제목/참조불변확인. 이는구간안손실을막는검증아님. [수정전후·비용·한계](../research/temporal-repair-live-b518-2026-12-04/review.json). 생성B516+수정합계2HTTP/17857토큰/18.831초(API지연합),단회관측. 운영미채택. 코드변경없음/선택runner통과,전체회귀반복안함. 다음은부분수정시한정근거밖같은단위원문세부정보도보존하는지검토해야함. 임의토큰상한으로최소수정품질을보증하지않음. 운영/계정/키/503/프론트유지,전체목표미완료.


### B519: 기존 삭제 진단 재사용과 수정결과 평가 CLI
B518 실제수정전후에 removed_source_phrases를적용해 section3 상장사의 일일 삭제후보를확인. 새검출기를만들지않고 evaluate_span_repair.py로 draft map/연속원문경계/전체포함을검증한뒤기존repair_audit와문구삭제진단을함께실행하도록연결. 운영및Java실호출runner자동연결은아니며연구CLI. 원문누락·단위/제목변경거절,정상바꿔쓰기도검토후보,동일토큰관계반전비인증3테스트추가. Python93통과/API0.
실제변경문단3/삭제후보1. 단일토큰매수/금융당국조사변형은범위밖. [재생·한계](../research/repair-loss-b519-2026-12-04/review.json). 자동품질승인/차단아님. 다음은수정근거1개이외같은문장의다른원문정보보존을검토입력과정상대조에반영할필요. 운영/계정/키/503/프론트변경없음. 전체목표미완료.


### B520: 다중원문 보존 지침 추가도 부분수정 품질 실패
B518수정전답안/원문/힌트/스키마/모델동일,검토힌트의sourceId가유일근거가아니라는일반보존지침만추가.1HTTP200/21.965초/9384토큰(입력5815+completion3569,reasoning3077포함).23일제거,2024제거는했으나집계범위복원없음/사건순서미수정. 일일/매수삭제및한국거래소 에공백문제. preserved판정은실제다른문장수정과불일치하거나기존오류를정상으로취급. 구조검증과의미판정을구분.
[원응답·수정전후·기존진단](../research/multi-source-repair-b520-2026-12-04/review.json). 문구삭제후보0이나단일토큰2개손실존재;연속2토큰진단한계실증. 생성B516+수정2HTTP/18261토큰/28.365초단회합계. 운영미채택. 추가부분수정지침누적중단,역할/조건검증구조와독립평가설계필요. 코드변경없음/선택runner통과,전체회귀반복안함. 운영/키/계정/503/프론트유지. 전체목표미완료.

### B521: 관계 보존 대조 자료 준비 (API 0)
B520의 무효 수정을 계기로 기존 관계 검토(B503~507 및 B259~260)의 한계도 재확인했다. 새 합성 원문 8개에 정상/변경 후보 각각 하나씩 총 16개를 작성했다. 사건 순서·빈도·환불 방향·진행 상태·인과 양태·조건·발언 귀속·집계 기간을 포함한다. 모델 입력과 정답은 별도 파일이며 기존 score_fidelity_controls.py를 재사용한다. 독립 실사용 평가가 아니고 동일 원문 짝 추론도 가능하다. [자료와 후속 비교 계약](../research/relation-controls-b521-2026-12-04/README.md). Python 93개 통과. API 0회/모델 개선 근거 없음. 운영·계정·키·503·프론트 변경 없음. 원문 정리·의견 분석 전체 목표는 미완료다.

### B522: 새 관계 대조 실호출은 TPD 제한으로 평가 불가
B521 입력만 기존 source-fidelity-refs 계약으로 변환하고 B503 지침을 그대로 사용했다. 120b medium/max6000/최대1HTTP. 429 rate_limit_exceeded TPD, limit200000/used198554/requested2558, Retry-After481초. 실제 생성 토큰 미보고/원응답 없음/품질 미평가. Gradle 선택 runner 통과와 공급자 실패를 구분한다. [호출 기록](../research/relation-controls-b522-2026-12-04/review.json). 즉시 재시도·키/모델 전환 없음. 빈도·기간 생략 대조는 부분 해설을 허용하는 기존 지침과 평가범위가 다를 수 있으므로 직접 모순 대조와 구분해야 한다. 정답 사후 변경 없이 다음 비교에서 별도 집계할 것. 운영/키/503/프론트 보존, 목표 미완료.

### B523: 관계 충실도와 필수 정보 보존을 별도 집계
B522 429의 Retry-After는 첫 확인 시378초 남아 있어 추가 호출하지 않았다. 기존 채점기에 선택적 criterionKind 및 종류별 혼동행렬을 추가했다. 부분/알 수 없는 분류 거부, 과거 자료는 unspecified_legacy 유지. B521 정답 변경 없이 기간/빈도4개와 관계12개를 별도 파일에서 구분한다. [평가 계약·기계적 점검](../research/coverage-axis-b523-2026-12-04/README.md). 항상 consistent를 넣은 점검은 모델 결과가 아니다. Python96통과/API0. 품질 개선 근거 없음. 서버/키/503/프론트 변경 없음. 전체 목표 미완료.

### B524: 실제 기사 기준 해설 후보 작성 (API0)
16개 원문을6단위8해설문단으로 재구성한 작업AI 기준후보를 작성했다. 기타법인전체≠자사주매입/주문가능≠실제매수 구분을 원문에서 도출해 설명하고, 평가·전망 귀속/기간/조건을 대조했다. 초안의 한국거래소 '2일 발표'를 원문에 없는 발표일 단정으로 보고 제거했다. 수량진단은 미연결0/'1일'→'하루' 후보1이며 정상 표현으로 수동검토. [기준후보 및 한계](../research/reference-retelling-b524-2026-12-04/README.md). 독립정답/모델성능 아님, 같은 기사 평가입력에 넣지 않음. section11의 이날 연결 친절함은 추가보완 여지. 운영/키/503/프론트 변경 없음, 전체목표 미완료.

### B525: Retry-After 경과 후 같은 요청도 TPD 재거절
B522 종료 뒤596.659초 경과(요구481초) 후 동일 wire request hash로1회 재시도. HTTP429 TPD,used197169/requested3033/limit200000,newRetryAfter88초. 이전requested2558과 다르나 원인 추측하지 않음. 분당remaining8000이 일일 여유를 뜻하지 않음. [실패 대조](../research/relation-controls-b525-2026-12-04/review.json). 답변/실제토큰 미보고/품질평가 불가. 이 턴 추가호출 중단, 운영·키·모델·503정책 변경 없음. 전체목표 미완료, 연구대조 아직 미실행.

### B526: 새 관계 대조 응답 확보, 필수 누락은 통과시킴
B522동일 요청해시120b medium,1HTTP200/9014ms/6016토큰(입력2156+completion3860,reasoning2485포함). 합성16개에서 직접 관계오류6/6발견,정상8개오탐0,기간/하루제한누락2개모두consistent. 특히candidate16에하루가없는데reason에는하루한도가유지됐다고써원문정보를후보에전이한오독확인. [원응답·축별점수·검토](../research/relation-controls-b526-2026-12-04/review.json). 긴원문의과거실패해결/서비스성공률근거아님. 검토기운영미채택. 채점기join에서모델reason이goldreason을덮던문제는expectedReason보존으로수정/Python97통과. 다음은후보내용단독읽기와원문요건의대조를검토하되추출오류도별도검증. 키/503/서버/프론트유지,전체목표미완료.

### B527: 해설 단독 QA는 누락 구별, 빈 설명으로 계약 실패
120b medium1HTTP200/2244ms/1471토큰(입력737+completion734,reasoning563포함). B526누락후보2개와다른주제정상대조2개만보여주고원문/정답미제공. 기간·빈도누락은not_stated,정상기간·주단위는answered로구별. 다만not_stated의answer가빈문자열이라OUTPUT_SHAPE로실패. 기존schema는빈문자열허용/validator는거절하는불일치여서연구qa-probe schema에minLength1추가. 실제응답을보정하거나성공재분류하지않음. [기록·한계·회귀](../research/candidate-only-b527-2026-12-04/review.json). 질문수동선택/다른대조/작업변경이므로원문제거만의인과효과아님. 운영/키/503/프론트변경없음. 다음수정schema실호출과실제긴해설QA확인필요,전체목표미완료.

### B528: 수정한 QA 스키마의 실호출 검증 통과
B527동일입력/모델/지침에answer minLength1만추가.120b medium1HTTP200/3667ms/1683토큰(입력742+completion941,reasoning737포함). 네항목상태·정상답·인용소유권수동대조일치,누락2개에비어있지않은설명반환,구조검증통과. [기록](../research/candidate-only-b528-2026-12-04/review.json). 짧은합성/수동질문/단회이며자동질문생성·긴기사의완전성은미입증. 다음은기존실제생성해설에중립질문으로답변내용을대조하고정상대조는별도입력으로분리. 운영/서버/키/503/프론트변경없음,전체목표미완료.

### B529: 실제 해설 QA는 TPD 제한, 질문별 인용 범위 보강
B520실제수정해설7단위를그대로읽는8질문을원문/정답없이요청했으나1HTTP429TPD(limit200000/used199208/requested2570/RetryAfter769초). 답변/사용량없음,실제품질평가미실행. [계획·기록](../research/real-draft-probe-b529-2026-12-04/review.json). 연구qa-probe에선택적question.blockIds추가:입력에범위보존,타블록의정확한인용도거절,빈/중복/외부ID거절. 없으면기존동작유지. 이검증은인용범위만보장하고의미누출방지는아님. B529실패요청에는아직blockIds없음. 전체회귀/bootJar성공(regression.json),추가API0/운영변경없음. 전체목표미완료.

### B530: 연구 대기상태를 다음 계획에도 적용
GroqResearchCooldown과runner preflight추가. 같은ledger/모델의완료된429 RetryAfter동안새label도HTTP없이보류,sidecar만기록/ledger와label미소비. 시간경과후재개시sidecar제거. [동작·범위·검증](../research/cooldown-b530-2026-12-04/README.md). 단일runner용/조직공유한도나동시실행해결아님. 전체474중464통과10생략/bootJar성공. 최종코드의더미키통합검사에서HTTP0/ledger바이트동일/요청미생성확인. 실제API0/운영·키·503·프론트변경없음. B529실제해설검사는아직결과없음,목표미완료.

### B531: 실제 해설 QA 내용 확인, 인용 재작성 실패
B529대기후동일해설/질문에blockIds추가,120b medium1HTTP200/5704ms/4064토큰. 집계기간/첫단위빈도누락not_stated,거래범위·인과양태·날짜오류가있는해설의내용을반영해수동원문대조가능. q7인용에없는...을넣어QUOTE_MISMATCH로전체실패. [원응답·수동대조](../research/real-draft-probe-b531-2026-12-04/review.json). 기존ReadingQuestionReferences를GroqResearchReplay의qa-probe-refs로연결,모델은ID만반환하고프로그램이전체문단복원. 범위검증유지/원응답임의수정없음. 전체회귀/bootJar통과(regression.json),참조방식실호출은아직안함. 운영/키/503/프론트변경없음,전체목표미완료.

### B532: 참조형 QA는 TPD 제한, 최근 호출 통계 분리 집계
B531과같은입력/모델/질문에서qa-probe-refs로변경했으나1HTTP429TPD(limit200000/used199687/requested4077/RetryAfter1627초). 답변없음/품질효과미평가/추가호출없음. [실패기록](../research/real-draft-refs-b532-2026-12-04/review.json). B508~B532 ledger실제19HTTP집계:120b15회20010/구조통과8/4294/4131,20b4회2003/구조통과3/4001. 보고사용량합120b62836/20b20045,미보고6회는0으로간주안함. [모델별표·호출별근거](../research/recent-model-cost-b532-2026-12-04/README.md). 입력·지침·작업이달라모델우열/서비스성공률아님. 의미품질별기록과분리. 코드변경없음/운영·키·503·프론트유지,목표미완료.

### B533: 원문 전용 질문 계획을 Groq 연구에 연결
과거B291/B292/B461의질문누락/조건왜곡/answered상태오판한계재확인. 기존sourceOnlyPlanInput+ReadingQuestionReferences를qa-plan-refs계약으로재사용. 해설/기대정답/수동질문이요청에실리면캡처검증거절,정확원문복원테스트. [연결·후속평가조건](../research/source-question-route-b533-2026-12-04/README.md). 전체476중466통과10생략/bootJar성공/API0. 새로운품질개선알고리즘아님/실호출질문품질미평가. 원문답도모델해석이라정답으로자동전달금지. 운영/키/503/프론트유지,목표미완료.

### B534 준비: 자동 질문의 원문 전용 요청 고정, 실행 전
B532대기기한이첫확인시1385초남아API요청하지않음. plan-groq-b534.json 최대1HTTP/120b medium/qa-plan-refs,16원문의id/text만전달. 지침은B290기존원문질문계획그대로/최대출력5000. 기존해설·모범답안·알려진오류제외를파일검사. [준비명세](../research/source-plan-ready-b534-2026-12-04/preflight.json). 아직실행안했으며진행중프로세스없음. 다음자동턴은대기기한확인후우선B532참조QA실호출재개여부를결정하고,질문계획은별도1호출로실행할것. 준비만으로품질개선/완료주장하지않음. 운영변경/API0,전체목표미완료.

### B535: 질문→해설검사 연결 및 질문문구 정답누설 실증
prepare_question_probe.py추가:원문질문참조를해설문단sourceIds에매핑하고해설+질문id/text/blockIds만출력. 원문답/인용제외,전체원문매핑누락·위조인용·중복질문거절,Python102통과. 과거q36기사5질문+B520해설로실제재생. q3가'연고점다음날6월23일'을질문에이미주므로날짜관계독립검사로사용불가함을확인. [구현·실제누설·한계](../research/question-probe-bridge-b535-2026-12-04/README.md). preparedinput은API미전송. B534자동생성질문도문구의전제/정답누설검토전후속QA연결금지. API0/운영변경없음,목표미완료.

### B536 준비: 중립 질문의 정상/오류 예시 3개
기존B534지침에도'질문에정답을미리넣지않는다'가있음을확인. 단순문구반복대신별도장터/공유장비/계측기사례로검사속성과대상식별구분예시를작성. test/resources/narrative-fidelity/neutral-question-examples.ko.txt에나쁜질문·이유·정상질문·원문답을분리. B534와contents/generationConfig동일한B536후보요청만준비,API0/효과미검증. [계획](../research/neutral-question-preparation-b536-2026-12-04/preflight.json). B532대기첫확인1160초남음. 우선미완료참조QA검증을재개하고,기본질문계획과예시후보를무제한연속호출하지말것. 코드로새검증효과를주장하지않음/운영변경없음/목표미완료.

### B537: 공식 모델·무료한도 지원 재확인
Groq모델/structured-output/rate-limit공식페이지조회.120b/20bProduction,Qwen3.8-27bPreview/strict지원/Free표기재,MuseEnterprise. [출처·비교조건](../research/model-options-b537-2026-12-04/README.md). 실제계정한도·가용성은별도,과거QwenOTPM실패있어자동전환안함. strict는의미정확성보증아님. 모델생성API0/코드변경0. 다음은기존대기참조QA우선,후보늘리기로품질검증대체하지않음. 전체목표미완료.

### B538: 반복 무료 한도로 핵심 실검증 차단 상태 기록
B532 TPD대기가B533~B538동안지속. 준비/입력분리/문서확인은끝났고다음필요증거는실호출결과다. B532는failed종료, B534/B536는not_started이며진행중요청으로오인하지말것. [차단·재개계획](../research/quota-block-b538-2026-12-04.json). 공급자재시도하한은2026-12-04T20:58:49.612+09:00이며성공보장은아님. 무료한도외부상태회복전추가호출/유료전환/키교체없음. 재개시먼저기한과ledger상태확인, B532요청을새라벨로최대1회실행해참조QA를마무리. 목표는완료아니며원문정리·의견분석·ContextGuard범위모두유지한다.


## 2026-12-04 B539 — 사용자 요청으로 참조 QA 재시도 성공

B532와 동일 요청을 1회 재시도해 HTTP 200, 5.285초, 3,843토큰. 8개 답변의 구조·범위·인용 복원 검증 통과. 해설의 기간 누락은 감지했지만 잘못된 날짜/단정적 인과를 해설대로 읽은 것이므로 원문 해설 품질 합격으로 해석하지 않는다. 운영 변경 없음. 상세: `docs/research/real-draft-refs-b539-2026-12-04/README.md`. 자동 질문의 정답 노출 검토 및 원문 대비 수정 연결은 미완료.


### B540: 중립 질문 예시 실호출 — 자동 판정 채택 거절
B536 준비 후보를1회실행:120b medium HTTP200/8507ms/5719토큰/10질문 구조통과. 그러나 집계기간·날짜관계·발언자가 질문 전제에 들어가 해당속성 독립검사불가, section15 직접취득·하루전체주문조건 미질문, q3원문답 평가양태 약화. [실제결과·수동검토](../research/neutral-question-result-b540-2026-12-04/README.md). B534 미실행이라 예시의 비교효과는 미입증. 다음은 원문 주장속성과 질문이 실제 묻는 속성을 대조해 누락/누설을 드러낼것. 실패 질문을 그대로 후속QA에 보내지 않음. 운영변경없음/목표미완료.


### B541: 속성 중심 질문 실험 — 원문답 환각 확인
원문16개 동일, 지침교체1회120b medium HTTP200/8973ms/4760토큰/17질문 구조통과. Q16직접취득조건 포함은 개선 단서지만 Q5에없는2023~2024연도추가,Q14날짜정답전제,Q7평가양태단정. 한국어명시를새지침에서빠뜨려영어질문출력도발생. [실제결과·실패지침](../research/attribute-question-result-b541-2026-12-04/README.md). 자동sourceAnswer를정답으로삼는경로불채택/후속QA미실행. 다음에는 지침누적/질문수증가로대체하지말고 원문직접대조와독립독해의역할분리, 생성정답환각방지를검증할것. 운영변경없음/목표미완료.


### B542: 실제 해설 생성으로 복귀, TPD 차단
연구전용narrative-relation-preservation계약+별도리소스로 날짜-사건/기간단위/정의범위/양태 보존 지침 분리. 기존concise검증우회없음. 초기사전검증거절HTTP0,계약분리후HTTP1회429TPD used195646/requested6085/RetryAfter748초. 출력없음/품질미평가. [기록](../research/relation-retelling-b542-2026-12-04/README.md). 다음은한도기한확인후동일요청재개,원문직접대조와교차플랫폼검증. 운영/키/503/프론트유지. 목표미완료.


### B543: 비뉴스 실제 이전 출력 재검토와 수동 기준
B512합성하천자료9원문 대조: 미검토→검토중,서술자범위설명→등장인물발언,게시글부재→은재발언 귀속오류확인. [baseline·수동reference·실패이유](../research/community-reference-b543-2026-12-04/README.md). 4의미단위9문단 수동모범작성/원문매핑오프라인검사. 실제모델개선결과나독립gold아님. 같은사례입력에reference주입금지. B542한도대기673초확인,API추가0/운영변경0. 전체목표미완료.


### B544: 새 해설 계약의 원문 연결 회귀 검증
새 연구계약에 전용 회귀테스트 추가: 원문 누락·외부ID 참조 거절, 평가정답 입력제외, 지침 불일치 거절 확인. 의도적으로 미검토→검토중 의미오류를 넣어도 ID검증만으로는 통과한다는 한계도 명시하여 구조통과를 의미품질로 오인하지 않도록 함. 전체 테스트477중467통과10생략/bootJar성공. [집계](../research/relation-retelling-b542-2026-12-04/regression-b544.json). 추가API0, B542무료한도회복대기/실호출출력없음/운영변경없음. 다음실호출은B542그대로재개하여수동원문대조할것. 목표미완료.


### B545: 반복 일일 한도 차단으로 실검증 중단 상태
B542이후 B543/B544/B545에서 같은 TPD회복대기가 지속. 원문대조기준과연구계약회귀검증까지완료했으며 다음필요증거는실제생성결과다. B545확인시496초남음, 재시도하한2026-12-04 22:56:24 KST. B542는failed종료/출력없음/살아있는요청없음. 후보추가나반복문서작성을실제품질진전으로대체하지않고 목표blocked처리. 완료아님. 재개시plan-groq-b542의내용을유지하고새label로1회만실행,원문직접대조후비뉴스교차검증. 한도회복보장은없으며키/모델전환회피없음. 전체목표범위유지.


## 2026-12-04 사용자 목표 수정 — 품질을 연구하여 개선하는 것이 최우선

사용자가 장시간 반복 실험을 지적하고 목표에서 ‘시간 제한 없이’를 제거하도록 요청했다. 최신 작업 목표는 다음과 같다.

**ScrollFact의 원문 정리·의견 분석 품질을 연구하여 실제로 개선한다.** 내용·조건·발언자를 보존하고 이해하기 쉬운 서사를 만든다. Context Guard의 원문 맥락 연결도 개선한다. 1단계 원문 분석은 ‘확인하지 않음’을 유지하고 외부 근거 검증은 별도 2단계로 분리한다. Gemini와 Groq를 비용과 가용성에 맞춰 함께 사용하되 적은 호출로 개선 근거를 얻는다. 기존 계정·키·503 재시도는 보존한다.

### 호출 절약과 결과 중심 운영
- 장시간 지속, 실험 횟수, 문서/후보 개수, 구조 검증 통과는 성공 기준이 아니다. 실제 해설/의견 분석의 오류 감소와 읽기 품질 개선이 기준이다.
- Gemini를 제외하지 않는다. 사용자가 Gemini 3개 키와 Groq 병행을 요청했다. 무료 등급 확인된 Gemini 키를 우선 사용하고, research-3은 이전 사용자 승인대로 두 무료 키가 소진된 경우에만 고려한다. 비밀키를 출력·문서화·커밋하지 않는다. 프로젝트/모델별 제한과 재시도 시간을 존중하며 동일 제한에 반복 요청하지 않는다.
- 자동 난사/병렬 생성 금지. 기본 비교는 같은 입력·같은 평가 기준으로 공급자별 1회씩 최대 2회부터 시작한다. 이미 비교 가능한 결과가 있으면 재사용한다. 각 결과를 검토한 뒤에만 다음 호출을 결정한다. 이 수치는 사용자 지정 총 예산이 아니라 보수적 실행 원칙이다.
- 매 호출 전에 가설, 변경 요인, 합격 기준, 결과에 따른 다음 조치를 적는다. 모호한 ‘더 나아질 것 같다’만으로 재호출하지 않는다.
- 모범답안·검사 질문 연구가 실제 생성 개선을 대체하지 않도록 한다. 자동 sourceAnswer는 정답으로 간주하지 않는다. 원문 직접 대조와 검증된 수동 기준을 사용한다.
- 동일 기사에 대한 반복 튜닝을 줄이고 실제 기사/비뉴스 자료에서 대표 오류와 서사 품질을 함께 비교한다. 효과가 확인된 변경만 운영 후보로 올린다.
- 운영 변경 없는 미세 실험을 이어가기보다, 한 묶음의 결과로 채택/수정/폐기를 명확히 결정한다. 사용량·응답시간·구조 성공과 의미 품질은 분리 기록한다.

이번 목표 정리에서는 생성 API 호출 0회. 기존 goal 도구는 미완료 목표의 문구 수정 및 재활성화를 지원하지 않아 시스템 goal 문구/blocked 상태는 변경하지 못했다. 완료되지 않은 목표를 완료 처리해 교체하지 않는다. 이 문서의 사용자 수정 지시가 최신 실제 작업 방향이다.


### B546–B547: 목표 수정 후 절약형 공급자 병행
Gemini research-2/3.5flash-lite1회503/2763ms/사용량미보고. Groq B542동일요청대기후1회200/4291ms/4010토큰이나section7~9누락으로구조거절. 원문없는연도/집계기간변형/직접취득누락/주문→매입변경/해요체미준수확인. [호출·원출력·수동검토](../research/provider-retelling-b546-b547-2026-12-04/README.md). 총2HTTP후추가호출중단,후보불채택. Gemini내용없고계약포장차이있어모델우열주장금지. 다음은기존분할/복구실험검토후생성단위별원문조건보존개선,지침누적재시도금지. 운영변경없음/품질목표미완료.


### 사용자 503 지적: 호출 경로·최근 성공률 조사
[집계 및 원인 한계](../research/gemini-503-audit-2026-12-04/README.md). 모델별 최근20작업:3.5 첫HTTP20016/20·한번이상20017/20·구조통과15/20,3.1각20/20. 서로다른작업/키/기간/예산으로SLA나모델우열아님. B546 1회제한으로재시도없음,실제503수신이며로컬timeout아님. 공식POST경로/헤더/503재시도조건존재확인. 공통호출버그단정불가,동일조건직접호출대조는미실행. 추가API0. 앞선B547구조복구오프라인실제fixture테스트도전체회귀/bootJar성공; 구조복구후잘못된연도보존됨을확인했으며운영변경없음.


### B549: 503 한도 확인 및 사용자 지시로 품질 연구 복귀
동일키/모델/requestSHA 직접호출200·기존경로503 각1회. 순차1쌍으로인과확정금지. 공식billing문서4xx/5xx비과금이나quota포함확인. [근거·응답](../research/gemini-503-audit-2026-12-04/README.md). 사용자가503조사확대중지/품질복귀지시. 다음은저장된direct-generated-text.json의실제해설을원문과평가할것(API재생성불필요). 향후연구도기존GeminiCaller의제한적503재시도허용,무조건1시도기본제한제거;총생성작업수와실패시도분리집계. 운영계정/키/503정책변경없음.


### B550: Gemini 의미보존 후보 확인, 가독성 미완료
B549기사출력재사용:집계기간/정의범위/날짜관계/주문조건/발언자보존,정책과실적양태합침·긴문단·합니다체약점. 같은지침비뉴스1회Gemini3.5/research2 HTTP20016.158초5593토큰/기존호출로직최대2실제1. 미검토·조건·답변부재·화자귀속보존,여러화자한문단·해요체미준수남음. [실제출력·검토](../research/gemini-retelling-review-b550-2026-12-04/README.md). 의미보존유망후보유지/서비스최종채택아님. 다음은초기생성문단·말투만수정해의미회귀확인. 운영변경없음/추가호출남발금지/목표미완료.


### B551: 말투·화자별문단 예시 후보, 503 두회
B550동일설정에서지침끝에짧은별도형식예시추가. 기존GeminiCaller최대2HTTP 실제503→재시도503/전체4429ms/생성없음/사용량미보고. [지침·호출](../research/style-candidate-b551-2026-12-04/README.md). 효과미검증/운영불적용. 503조사확대없음. 다음은기존후보재사용하며내용보존과읽기품질평가,후보추가난사금지. 목표미완료.


### B552: 동일스타일후보 모델교체도503
research2/입력/지침/요청SHA/최대2HTTP유지,모델만3.1flash-lite변경. 실제503두회4199ms/내용없음/미보고사용량. [기록](../research/style-candidate-b551-2026-12-04/README.md). 품질효과와모델우열미평가/운영변경없음. 즉시추가호출없음. B550의실제성공출력은기준으로보존하고B551후보는미검증상태유지. 전체목표미완료.


### B553: 실제 해설 비교 화면 작성(API0)
output/quality-review/index.html에 원문과B549기사/B550비뉴스실제Gemini출력을나란히표시,이전Groq실패출력접기비교추가. 모든해설문자열그대로HTML이스케이프보존검사/출처해시provenance.json. 합성자료/수동검토/의미보증아님/운영미채택표시. B551/B552실패후새호출없음. 브라우저시각검증은미실시(로컬playwright없음),HTML내용검사만수행. 사용자가실제결과를확인할수있는산출물이며품질완료를대체하지않는다. 다음은후보의의미보존을유지하면서화자별문단/해요체를검증하고서비스반영여부결정.


### B554: 해요체·화자별문단 실제개선, 명시입장누락잔존
existing무료프로젝트에서동일B551요청1회20014.403초5820토큰/기존재시도정책실제재시도0. 3단위7문단/해요체,미검토·답변부재·삭제조건·수신자보존. section2위치가린자료금지가아니라는명시문장누락(사본문의행위는유지),최종단위소주제혼합. [검토](../research/style-result-b554-2026-12-04/README.md). 실제출력을output/quality-review/index.html에추가. 최종운영채택보류/범용효과미입증. 다음은새자료에서부정범위·정의·조건보존과같은형식검증후서비스후보결정. 목표미완료.


### B555: 실제Mozilla블로그 교차검증
동일B551지침/기존무료키/3.5:503→200/22.870초/성공보고7569토큰,HTTP2. 다운로드오프라인조건/플랫폼/기능별개인정보범위보존,해요체적용. 그러나11원문한문단,지난릴리스누락,when-or-whether→언제어떻게,작성자평가·기대가해설자목소리로옮겨짐. [출력·검토](../research/firefox-transfer-b555-2026-12-04/README.md). 운영채택보류. 다음기준은동일화자소주제분리·평가귀속·미사용선택보존. 새요청전이미있는귀속/해설지침실험확인해중복튜닝피할것. 목표미완료.


### B556: 평가귀속·소주제예시 후보 준비/실호출실패
기존평가귀속지시존재확인후별도안내서정상/오류예시추가,같은화자의소주제문단분리와선택권·시점보존명시. B555동일설정지침만변경,기존Caller503두회8992ms/출력없음/효과미평가. [지침·실패](../research/author-topic-b556-2026-12-04/README.md). 운영불적용/추가호출0. 다음은새후보추가말고동일후보검증. 목표미완료.


### B557: 소주제·귀속 후보 유망 결과
동일B556요청research2 1회20021.078초7085토큰. 번역한문단→4문단,도입/모모/마무리작성자귀속명시,지난릴리스시점복원,다운로드조건/플랫폼/기능별범위유지. 일부평가귀속/미사용선택명시/설정UI명번역잔존. [전후수치·수동검토](../research/author-topic-b556-2026-12-04/review-b557.json). 후보유지/운영미배포. 다음은같은후보뉴스·의견회귀검증후실제서비스반영결정,후보늘리지말것.


### B558–B561: 짧은 후보 전체 교체 기각, 해설 구성 예시를 백엔드 지침에 반영
B558 종료 확인(503 두 회). B559 짧은 후보는 82.3%/집계 종료일 누락과 원문3 범위 오류로 기각. 상세 운영 지침은 유지하고 화자·소주제별 문단과 좋은/잘못된 해설 예시만 추가. B560 실제 GeminiNarrativeReader 503→200 후 구조 복구 예산 소진, B561 저장 초안 부분 복구 200으로 16원문 연결 통과. 집계·비율·주문 조건 보존, 명시 월/제목의 인과 강도/긴 문단 잔존. [증거·한계](../research/narrative-service-style-2026-12-04/README.md). 실제 결과를 output/quality-review/index.html에 추가. 전체 backend:test/bootJar 성공. 이번 턴 HTTP4/생성3/보고토큰24759. 단일 종단 성공으로 합산 금지. 서버 재시작·배포 없음. 다음은 이 운영 지침 조합의 의견 회귀와 잔존 의미 오류 개선. 전체 목표 미완료.


### B562–B563: 운영 지침 의견 회귀는 출력 없어 미평가
합성 하천 의견9원문으로 운영 GeminiNarrativeReader 실행, 기존/research2 각각503두회(총HTTP4), 생성결과없음/토큰미보고. 추가호출중단. 지침불변이며 의미품질 통과·실패 판정불가. 요청rawSHA 차이는 객체키/required순서 차이로 직접확인. 연구runner에 normalizedRequestSha256 별도기록추가, 실제요청과rawSHA보존. [근거](../research/narrative-service-style-2026-12-04/README.md). 이는 측정개선이지답변품질개선아님. 다음은현운영지침의의견회귀실응답확인;503로지침을수정하지않음. 목표미완료.


### B564: 동일 운영 지침의 Groq 의견 해설은 의미 오류
기존Groq연구어댑터로동일지침/원문/스키마1HTTP, gpt-oss120b medium 출력상한3500. 200/6.970초/6554토큰, 원문연결통과지만미검토→검토중·삭제시점확인→삭제전확인조건 오류. 화자별문단도미준수. [원답변·검토](../research/narrative-service-style-2026-12-04/b564-review.json), output/quality-review/index.html에실제출력추가. Gemini동일조합답변없어직접품질순위불가. 운영모델불변/추가호출없음. 다음은기존관계보존연구에서상태/확인대상오류를실제로고친근거검토,지침반복누적피할것. 목표미완료.


### B565: Gemini3.1은 기존 상태오류 보존하나 역할·시점 새 오류
기존예시/추론증량/부분수정실험검토후지침불변모델만3.1로1회. 200/12.456초/5171토큰/구조통과. 미검토·삭제시점보존했지만자료수신방향→사업주도여부변경,즉시삭제추가. 발언자별문단/명시입장누락도남음. [실제출력·검토](../research/narrative-service-style-2026-12-04/b565-review.json), 비교HTML추가. 의미실패/운영모델불변/추가API없음. 모델교체만해결책아님. 다음은기존관계검토의정상·오류대조근거를활용해역할/시점/조건변형을검토하며새자료전이필요. 목표미완료.


### B566: 실제 해설 정상·오류 검토 준비, Groq TPD 대기
B526 관계대조12개성공/범위누락2미탐확인후B564/B565실제문단8개(4관계오류/4정상)를수정없이대조준비. 정답/제공자정보는요청에서제외. 기존검토지침/source-fidelity-refs1HTTP가429TPD,limit200000/used195716/requested5395/RetryAfter480초. 실제토큰미보고/응답없음,추가호출없음. [자료·사전기준·호출](../research/real-output-review-b566-2026-12-04/README.md). 다음한도회복후동일input/request에새label만주어1회재개,기존Cooldown준수. 정상오탐·실제오류미탐분리검토. 운영불변/전체목표미완료.


### B567: 재시도 하한 전, 실제 대조 채점 연결 검증
00:00:44KST에서00:07:29재시도하한전확인/API0. B566사전expected cases를기존scorer labels형식gold.json으로변환(판정불변),입력/정답해시고정. 항상consistent기계대조정상4/미탐4확인,누락/중복거절,관련Python7테스트통과. 모델품질결과아님. [채점연결](../research/real-output-review-b566-2026-12-04/README.md). 다음실호출은대기하한뒤동일요청새label1회,기존Cooldown존중. 목표미완료.


### B568: 실제 오류 검토기 자동 승인 채택 기각
한도대기뒤B566동일wireSHA1HTTP200/9.024초/6549토큰. 실제문단8개:관계오류4중TP1/FN3,정상4TN4/FP0. 자료수신→사업주도변경만검출,미검토/삭제시점/즉시추가미탐. [원판정·고정정답채점·검토](../research/real-output-review-b566-2026-12-04/b568-review.json). 검토기자동승인도입기각/운영불변/추가호출없음. 비교HTML오류4곳원문대조추가. 다음은원문·후보속성해석분리의기존연구와정상대조를검토,같은오류통과까지지침누적금지. 목표미완료.


### B569–B570: 후보만 읽으면 변형표현 드러남, 원문 짝 미완료
기존qa-probe/수동질문4개/실제후보만입력1HTTP2003.404초2303토큰. 검토중/즉시/삭제전확인조건/원인미확정정확히읽고인용검증통과. 자동오류발견·질문생성성공아님. 동일질문원문만B570은NETWORK_ERROR/답없음;시도828ms와전체969934ms차이원인미확정,제공자추론지연아님. [실제응답·한계](../research/real-output-review-b566-2026-12-04/b569-b570-review.json). 다음r2-b570동일요청새label1회로짝검증재개. 수동gold로누락모델답대체금지. 운영불변/목표미완료.


### B571: 원문 단독QA도 답변 의미오류, 자동정답 사용 기각
B570동일SHA재개1HTTP2002.948초2041토큰. 미검토/원인미확정정확하나원문에없는즉시추가·삭제시점→실행조건변형. 인용은정확하므로인용검증이의미인증아님. B569와짝성공2회4344토큰,두관측지연합6.352초/별도네트워크실패미보고사용량유지. [원판정·인용·대조](../research/real-output-review-b566-2026-12-04/b571-paired-review.json). 자동sourceAnswer정답사용/검토기운영추가기각,비교HTML추가. 모델자유서술을정답으로쓰지않고실제원문구절과판단표현직접연결필요. 기존실패프레임/지침누적재실험피할것. 운영불변/목표미완료.


### B572: Qwen 무추론 동일운영 해설 비교는 형식 오류
동일9원문/운영지침/스키마, Qwen none·출력1000·기존Groq연구Caller 최대2HTTP 실제1회400/json_validate_failed829ms. 최종답변/토큰없어 의미평가불가, 원인미확정/반복호출없음. 연구어댑터만Qwen none지원/다른모델거절검증추가. 전체479개469통과10선택생략/bootJar성공. [결과·한계](../research/qwen-generation-b572-2026-12-05/README.md). 운영교체없음. 503집계안내는공식billingFAQ재확인해quota포함으로정정. 다음은확보된실제출력의원문보존개선우선,호출성공을품질성공으로오인금지. 전체목표미완료.


### B573: 운영 Gemini3.5 의견 해설 의미보존 개선, 추가 읽기 가치 미완료
같은9원문/현재운영지침/실제Reader·Caller 1HTTP20010.625초7088토큰,4단위9문단. 기존미검토/삭제시점/즉시/자료방향오류피함. [실제출력과검토](../research/narrative-service-style-2026-12-04/b573-review.json), 비교HTML#gemini35-community추가/본문이스케이프보존검사. 원문대응재진술·인명과강조문제잔존. literal검사는진단뿐의미보증아님. 다음은정확성유지하면서관계·대조해설의추가가치개선,새자료검증필요. 운영모델·서버변경없음/목표미완료.


### B574–B575: 관계 설명 후보의 제한적 개선, 블로그 전이 미평가
현재운영지침에구별/대조원칙+별도장학예시추가. B574기존사례1HTTP20011.128초7176토큰,9원문→3단위5문단,주요조건·상태유지/질문과응답연결. 독자효용/편차미측정. B575실제블로그503→시간초과2HTTP/결과없음,추가호출없음. [후보·실제답·한계](../research/relational-explanation-b574-2026-12-05/README.md). 후보작업트리유지/운영배포·재시작없음. 연구관측에실제지침해시추가(계획promptSha와구분). 비교HTML추가/내용보존검사. 다음동일후보전이검증필요,503로지침재수정금지. 목표미완료.


### B576–B577: 관계 예시 블로그 비교 후 미채택·복원
B576동일후보research2 1HTTP20015.846초10478토큰. B577같은모델/키/원문에서기존지침1HTTP20015.211초9712토큰. 양쪽작성자평가귀속부족,후보는초기로고·팀반응/이번달/미사용선택명시약화와모모외형문단근거16누락. [실제짝비교](../research/relational-explanation-b574-2026-12-05/paired-review-b576-b577.json). 추가예시운영지침에서제거해B573상태복원/연구아티팩트보존. 비교HTML#firefox-paired-review. 추가호출0,서버재시작·모델교체없음. 다음은작성자평가귀속과문단별실제근거보존우선,지침단순누적금지. 목표미완료.


### B578: 작성자 평가 검사기도 오탐·미탐, 자동승인 도입기각
실제블로그해설발췌+정상대조6개/귀속기준사전고정. 기존source-fidelity-refs+귀속/기능서술구별한문단,Groq120bmedium1HTTP2005.456초3906토큰. TP1/FN2/TN2/FP1;명목TP도귀속이아닌구체성누락이유. 원문reminds us의작성자귀속을오류로판정하는반례. [원자료·판정·한계](../research/attribution-controls-b578-2026-12-05/README.md). 검사기자동승인/수정추가금지,같은문항맞출때까지호출금지. 다음생성단계에서평가주체보존을다루되정상기능서술대조필수. 기존프레임/재작성연구실패를재검토하고새구조가실제개선인지검증할것. 운영코드/모델/서버불변,전체목표미완료.


### B579: 작성자 메타데이터 입력 누락 수정(API0)
SourceAuthorContext가표준meta content이름과복수itemprop name토큰을놓침을새테스트실패로재현후수정. 글/댓글범위·숨김/인용/전역제외·복수이름보류유지,실제Narrative요청본문작성자전달검증. [검증·한계](../research/source-author-metadata-b579-2026-12-05/README.md). 전체480개/실패0/오류0/10선택생략및bootJar성공. Firefox스냅샷에해당메타데이터없어그사례해결주장금지. 입력정보보존개선이며생성귀속품질은미해결. 프론트/서버/모델/계정불변,목표미완료.


### B580: 첫 역할 명확화만으로 귀속 미해결, 후보 복원
같은블로그/3.5/research2/운영Reader에서첫역할문단만교체.1HTTP20018.347초9831토큰. 도입·마무리귀속일부개선이나중간평가단정·whether→how·시점/주체누락잔존. [원요청·출력·판정](../research/narrator-role-b580-2026-12-05/README.md). 후보제거/기존지침복원/B579메타수정유지. 추가미세지침실험반복금지;다음원문근거내용과연결해설의구분구조를기존프레임실패근거와비교검토할것. 구조통과나원문복사를품질완료로대체금지. 목표미완료.


### B581: 기존 구조실험 중복 검토·귀속 모범답안 작성(API0)
B258프레임/283~286관계검토/기존details·discourse구조점검:필드추가만으로누락/귀속보존입증없음,동일구조재발명보류. Firefox26원문→5단위10문단수동기준안과원문별요구작성. [기준안·한계](../research/attributed-reference-b581-2026-12-05/README.md). 자동API응답/독립gold아님/동일글평가에답주입금지. 연속원문참조·문단범위오프라인검사,비교HTML#attributed-reference에별도표시. 기능조건/작성자평가/선택권/실제참조차이를명시. 다음새구조가어느실패를줄이는지근거없는필드추가보다실제답변과목표품질차이를분리관리할것. 운영변경0/API0,목표미완료.


### B582: 다른 글 귀속 예시를 기사로 전이, 채택 보류·복원
B581검색4원문/2문단모범을독립example-ID예시로추가해기존기사16원문생성. 같은글정답유출없으나개발기사/독립holdout아님. 3.5existing운영Reader1HTTP20021.219초11102토큰. 주요수치/기간/조건보존하지만2단위4긴문단,원인경로·확실성구분압축/귀속개선불충분. [실제응답·검토](../research/reference-transfer-b582-2026-12-05/README.md). 추가예시제거·기존지침복원/연구예시보존. 같은기사맞출때까지예시누적금지,내용보존과읽기효용별도검증. 전체목표미완료.


### B583: 중첩 답글·인용 댓글의 발언자 혼합 수정(API0)
CommentOwnershipTest 2개가 수정 전 실패함을 확인했다. CommentExtractor에서 부모 본문에 들어간 독립 답글을 복제 DOM에서 제외하고, blockquote/q 속 댓글 마크업은 별도 참여자로 추출하지 않는다. 인용 내용은 부모의 문맥으로 보존한다. QuotedTextContext는 댓글 소유 루트가 다른 답글의 인용을 부모에 붙이지 않는다. 원본 DOM·선택자는 유지한다. 전체482개 중472통과/10선택생략/실패0, bootJar성공. API생성호출0, 서버재시작없음. 합성 중첩 DOM 회귀검증이며 모든 사이트 댓글 탐지나 모델의 의미 해석 품질 완성을 증명하지 않는다. 다음은 실제 의견 입력의 조건·발언자 보존과 해설 읽기 효용 개선을 계속한다. 목표미완료.


### B584: 파서→댓글 해석→관점 묶기 입력 경계 검증(API0)
GeminiPerspectiveReaderTest에 실제 HtmlParser의 중첩 댓글 추출 결과를 로컬 HTTP 모의 서버로 보내는 통합 검증 추가. 두 단계 모두 부모/답글 원문 분리, 은재/도윤 작성자, 답글에만 붙는 인용 표시, 조건 보존, 최종 원문 참조 복원을 확인했다. 전체483개/473통과/10선택생략/실패0, bootJar성공. 응답은 미리 작성한 모의값이므로 모델 의미 이해·찬반 그룹 정확도 개선 증거가 아니다. 이번 변경은 테스트만이며 B583 운영 수정의 전달 범위를 검증한다. B401/B466의 실제 모델 반박→제안 묶기 오류는 여전히 미해결이고 이번 성공과 혼동하지 않는다. 다음 품질 작업은 그 저장 응답의 첫 읽기와 최종 배정을 대조하여 조건·입장 손실을 줄이는 후보를 검토한다. 기존 지침 반복 추가나 전송 테스트 성공을 품질 완성으로 대체하지 않는다. 전체목표미완료.


### B585: 묶기 단계 HIGH도 관점 차이·질문 보존 실패
B401 3.5의 첫해석/원문/지침 그대로 재사용, 기존무료·실제Caller/재시도경로 1HTTP200/12.166초/4970토큰(입력2967+답144+추론1859). 지침/입력JSON동일 확인, HIGH 외 schema required 순서도 연구정규화로 변경되어 순수추론효과라 단정하지 않음. 제안2/반박3을 조건검토로 묶어 차이숨김, 질문6을제외요구확정. [실제출력·판정](../research/cluster-thinking-b585-2026-12-05/experiment.json). HIGH운영전환미채택/운영코드변경0/추가호출중단. B584 전체483검사와 별도로 이번 opt-in 연구테스트 완료; 모델의 의미성공 아님. 같은 사례에 지침누적·추론반복 대신 한댓글한그룹의 표현요구와 기존 다중입장 실패를 함께 다룰것. 전체목표미완료.


### B586: 동일 묶기 입력 Groq에서 반박·질문 구분 개선, 제목 품질 미통과
GroqResearchReplay에 기존PerspectiveClusterReplay 재사용 어댑터 추가: 원문/첫해석/스키마 일치검사, 결과원문복원, 변조·잘못된배정 거절. 전체484개/474통과/10선택생략/실패0/bootJar성공. 기존무료Groq120bmedium으로 B401 3.5 묶기원요청 재생 1HTTP200/5.206초/5427토큰(입력3317+completion2110,이중1911추론포함). comment2/3 제안·반박 분리,6 질문 별도,4/7 같은이유 병합. 하지만영문제목/deprecation opposition 대상애매/복합8 누락잔존. [출력·검토](../research/groq-cluster-b586-2026-12-05/experiment.json). 운영교체보류/연구어댑터만변경. 독립clustering요청에한국어명시없음을확인(첫reading에는있음); 다음독립단계언어·제목대상명시후다른자료검증필요. 반복실험양보다실제의미개선우선,전체목표미완료.


### B587: 독립 묶기 단계 한국어·판단 대상 명시 및 다른 토론 확인
GeminiPerspectiveReader.CLUSTERING에 한국어/원문제품명 유지·판단대상 명시·질문/허용/선호 양태보존2문장 추가. 실제전송지침 회귀검증, 전체484개/474통과/10선택생략/실패0/bootJar성공. B400 저장issue3911 원문·첫해석·생성설정동일,지침만변경해무료Groq120bmedium1HTTP200/1.938초/2447토큰(입력1799+completion648,추론497포함). 통합선호와React19+변경제안분리/허용→금지확대없음/한국어출력. 다만길고제품명반복제목,전체의미일반화미검증. [결과](../research/cluster-label-b587-2026-12-05/experiment.json). 두줄지침작업트리유지,Groq운영전환·서버재시작없음. 기존2댓글개발자료로독립holdout아님. 다음은Groq첫읽기조건보존을다른실제복합댓글에서검증필요;첫해석재사용성공을전체추론성공으로주장금지. 전체목표미완료.


### B588: Groq 자체 첫해석은 복합 조건·대안 누락 및 이유 추가
연구전용perspective-reading-replay 추가: 원문입력/스키마일치,저장해석·정답미전송,원문참조검증/응답불변. 테스트타입컴파일오류수정후전체485개/475통과/10선택생략/실패0/bootJar성공. B401운영원요청 그대로무료Groq120bmedium1HTTP200/6.033초/5640토큰(입력3042+completion2598,추론2126포함).1/3주관계유지,6비TS범위누락,7opt-in수용누락,8이전버전옵션/현재비권고/major조건누락·미래호환성명시이유발명. 한국어지시전송동일확인에도영어출력. [전체댓글별검토](../research/groq-reading-b588-2026-12-05/experiment.json). Groq전체관점경로운영전환보류,추가재작성호출없음. 묶기부분성공을첫추출성공으로대체금지. 다음은기존복수입장/coverage연구와대조하여복합댓글의원문조건포괄성개선을검토;새필드추가자체를해결로간주하지않는다. 전체목표미완료.


### B589: 실제 HTML 댓글 내부 문단·목록 경계 보존(API0)
CommentExtractor의Element.text가문단/목록/br를한줄로평탄화함을새2테스트실패로재현. 블록/br경계보존·인라인강조공백정규화,댓글ID/selector/개수유지. QuotedTextContext의댓글인용도동일포맷으로복원해여러줄인용정확포함유지. 기존숨김/독립답글제외유지. 기존평탄화기대값4곳갱신및인라인검증추가. 전체488개/478통과/10선택생략/실패0/bootJar성공. [증거·범위](../research/comment-layout-b589-2026-12-05/experiment.json). frontend.normalizeSource공백접기비교코드확인하였으나실브라우저미확인. B588GitHub연구입력은이미줄바꿈포함이므로그누락해결이라주장금지. API0/서버재시작없음/전체목표미완료.


### B590: 실제 XML 댓글 문단·중첩답글 원문 연결까지 수정·브라우저 검증
B589후실제Chrome스냅샷에서tag.isBlock이XML태그경계를인식못해줄바꿈없음을재현. HtmlParser명시블록셋공유로수정. 이어부모comment1만unmatched재현:브라우저sourceText가독립답글을포함함. 서버와동일하게댓글내독립답글제외/인용마크업보존하도록원문대조코드만수정(UI디자인변경없음). frontend/tests/comment-anchor-browser.mjs가실Chrome→실bootJar파서→컨트롤러3댓글매칭·수동선택·실CSS색/크기·DOM교체후부모강조복원·원문답글보존통과. 검사페이지UTF8누락수정후정상한글로재검증. [검증범위](../research/comment-anchor-b590-2026-12-05/experiment.json). backend489개/479통과/10생략/실패0/bootJar성공,frontend lint/build/check:extension/feed6통과. API0/실운영백엔드재시작없음/임시Vite5199종료. 합성DOM통합검증이지모든사이트·모델품질입증아님. 전체목표미완료.


### B591: 기존 복수입장 Groq 비교는 출력형식 실패, 의미효과 미평가
연구어댑터comment-positions-replay 추가하여 기존CommentPositionsResearch 스키마/검증 재사용(새해석구조아님). 원문contents는B588과동일,지침/스키마만복수형으로변경. 무료120bmedium1HTTP400/json_validate_failed14.160초,유효답·usage없음. 토큰0또는내용실패로집계금지. [기록](../research/groq-positions-b591-2026-12-05/experiment.json). 동일재시도/검증완화/운영교체없음. 전체490개/480통과/10선택생략/실패0/bootJar성공. 다음호출전원문조건보존·완성형댓글모범과기존실패를대조,출력통과를위한또다른형식추가금지. 전체목표미완료.


### B592: 복합 댓글 완성형 모범·오답 2개 보완(API0)
B470 묶기 예시와 B473 단문 부정 예시를 먼저 대조했다. 새 합성 소재(연습실 자동 예약/행사 배정)로 한 댓글의 여러 입장·조건·대안을 현행 5필드 해석과 연결 해설에 함께 보존하는 수동 예시를 작성했다. [예시](../research/compound-reading-b592-2026-12-05/examples.json), [요구사항·한계](../research/compound-reading-b592-2026-12-05/review.json). 비권고≠금지, 배경≠이유, AND 조건, IF/OR/미정, 인용과 자신의 반대, 질문 속 명시 반대와 별도 절차 질문, 기한 후 불가≠기한 전 허용을 포함한다. 기존 teaching_pack으로 각각 하나씩만 투영해 오답·왜 틀렸는지 동반 확인; B400/B401 원문과 정확 공백정규화 충돌 없음/같은 원문 의도적 재사용 거절. 전체 holdout 충돌검사나 의미 자동검증은 아님. API0/운영 지침·모델·서버 변경0/효과 미검증. 다음은 예시를 누적하지 말고 하나의 후보만 사전 기준과 독립 소재에서 검증할 것. 목표미완료.


### B593: 복합 댓글 완성형 예시 1개 전이 실패·미채택
B592 CR01만 기존 B588 reading 원요청에 추가. 원문/스키마/생성설정 동일, 무료 Groq120b medium 1HTTP200/7.453초/7036토큰(입력3795+completion3241, 추론2744포함). [실제 출력·댓글별 검토](../research/compound-transfer-b593-2026-12-05/experiment.json). 5의 반론/7의opt-in수용/8의일부옵션·비권고 복원되나 3의 반박대상이 자동비활성화→규칙제거로 변형,6비TS범위/8지원조건·airbnb권고·major전제·대안 누락 및 새 인과이유발명. 영어출력 지속. B588 대비 총토큰24.75% 증가, 역사적 각1응답 비교라 인과효과·일반화 주장금지. 운영 지침 미반영/추가 호출 중단/서버변경0. 연구러너 구조검증 성공과 의미 실패를 분리. 다음은 같은 글 통과까지 예시누적하지 말고 모델·계약 제약과 기존 저장 근거를 검토해 실질적으로 다른 후보의 근거를 정할 것. 목표미완료.


### B594: 실제 요청·출력 제약 감사로 전송 누락/길이 상한 가설 배제(API0)
[B588/B593 요청 감사](../research/opinion-contract-audit-b594-2026-12-05/audit.json): 전송된 모든 블록 segments 이어붙임이 원문과 정확일치, system/user 문자열 어댑터전후 동일, 한국어지시 존재. schema maxLength/maxItems없음,16000상한에 completion2598/3241(추론포함), 최종출력파서는 stop만허용/문자열잘라내기없음. 각댓글해석4필드에한글음절없음. 따라서 이두사례에서 출력상한증가·원문재전송은 근거없어보류. 한댓글한객체가압축을유도한다는것은가설이며 복수문장을담을수있으므로 불가능계약으로단정금지. 기존배열실패B473/B591도고려. 다음독립소재에서단일/복합입장과언어준수를분리평가할것; 같은개발사례예시누적금지. API0/운영변경0,목표미완료.


### B595: 새 한국어 토론에서도 복합 조건 지시대상 전환·이유 발명
미사용 합성 산책로 토론4댓글, B588 운영reading지침 그대로/예시없음. 실제 계약으로 요청생성·검증 후 무료Groq120bmedium1HTTP200/4.367초/3264토큰(입력1620+completion1644,추론1303포함). [원문·사전기준·응답](../research/korean-opinions-b595-2026-12-05/experiment.json). 한국어출력/단순찬성이유유지. 복합4는 수리담당자·수리비중하나라도미확보→두시설중하나라도안됨으로조건대상변경,다음날기한/보관주체·기간질문누락,프라이버시우려발명.3은미확인전언의대상(주민부담결정)생략. 원문언어만고치면해결되는문제가아님;소재·길이도달라순수언어효과비교아님. 운영변경0/추가호출중단. 다음조건대상·조건적용조치·미충족대안의연결보존을필수평가기준으로추가하되,기존프레임실패와비교하고무작정필드추가금지. 목표미완료.


### B596: 동일 한국어 토론 Gemini 비교 및 연구 진행 방식 점검
Gemini 연구러너에 기존 원문읽기 replay 검증 재사용 추가. 전체490검사/실패0/10생략/bootJar통과. B595와같은원문·system,무료3.5existing1HTTP2008.343초1561토큰. [결과](../research/gemini-opinions-b596-2026-12-05/experiment.json). 복합4의다음날/담당자AND비용/겨울/보류/유지OR철거/보관질문보존,Groq조건대상전환·프라이버시발명없음. reason에질문을전체이유처럼표현하는범위문제잔존. 단일합성사례/모델별추론다름/schema required순서정규화차이로일반우열단정금지. 운영교체없음. 사용자가19시간지연원인을질문함:작은지침·단일사례실험반복이서비스통합개선으로이어지지않은진행문제를인정하고,다음작업은기준고정·후보상한·실서비스반영여부를중심으로재정리해야함. 목표미완료.


### B597: 고정 평가·채택 기준 및 서비스 경로 대조(API0)
[고정 평가표](../research/quality-gate-b597-2026-12-05/gate.json)에 뉴스/블로그/커뮤니티해설·실제댓글·한국어복합댓글·ContextGuard의 기존 증거6개 SHA256 고정. 모두출시승인false,개발자료를독립holdout으로위장하지않음. ActiveReader/AnalysisService에서 narrative·perspectives는Gemini운영경로,Groq원문분석은연구용,ContextGuard통합미완료 확인. 기존reader와별도경로차이명시. 다음비교는기준선+후보1개/배치최대6HTTP/첫호출전기준고정/실패후같은배치지침수정금지/핵심의미오류를속도·평균으로상쇄금지. 이는연구진행규칙이며목표축소나완료판정아님. Gemini유지/Groq교체·예시누적보류. 다음구현후보는복합의견이유의대상귀속문제를기존실패와대조해하나만선정. 코드·서버변경0,전체목표미완료.


### B598: 이유 대상 명시 후보 고정 비교 후 종료·미채택
기존다중입장/이유참조B473을검토하고새스키마없이현재5필드에이유대상·질문/조건구별3문장만추가한후보1개를사전고정. B595한국어/B401실제토론2자료,무료3.5existing총2HTTP200(재시도포함상한4). [전체응답·판정](../research/reason-scope-b598-2026-12-05/experiment.json). 한국어4의잘못된이유는비웠지만보관주체·기간질문도삭제. 실제7 opt-in수용/8지원조건·현재비권고·Airbnb권고·major전제누락,조건부미래를확정처럼표현. 단순명시이유는유지했어도전체충실성미달이므로기각. 운영프롬프트변경0/추가호출중단/동일후보수정재시도금지. 다음은같은실패에문구를추가하는방식이아닌다른작동원리를설명할수있을때만후보선정;고정평가표와미사용실제자료검증유지. 목표미완료.


### B599: HTML 중첩 댓글 부모 관계 입력 보존(API0)
B25~27단독/구간집중해석실패를확인하여동일실험반복취소. 실제입력의중첩댓글관계누락발견:CommentParentContext가추출된직접부모만맵으로보존,DocumentContext.commentParents선택필드추가/양끝ID필터/기존생성자호환. HtmlParser→reading/clustering두요청전달검증,3단계중첩·인접/인용비추정·미추출부모건너뛰기금지·과거JSON검증. 초기과거replay불일치는빈맵필드생략으로수정하여과거fixture보존. 전체492개/482통과/10생략/실패0/bootJar성공. [검증](../research/comment-parent-b599-2026-12-05/experiment.json). API문서/타입추가. 운영소스작업트리반영/서버재시작없음/실모델효과미측정. DOM관계는동의·응답대상인증아니며평면reply속성미지원,B598한댓글내조건오류해결주장금지. 목표미완료.


### B600: 부모 관계 정보 유무 비교, 의미 개선 미입증
실제HtmlParser로새합성토론4댓글·중첩부모맵생성. 같은원문/작성자/system/schema/config에서context.commentParents만다른2조건,무료3.5existing각1HTTP200(상한총4). [원문·기준·실제출력](../research/parent-context-b600-2026-12-05/experiment.json). 없는조건은C4대상모호하나주말/평일조건유지. 있는조건도대상앞선제안으로모호하고평일켜기누락,C1/C2행동방향도제안으로축약. 단회여서메타데이터원인회귀라단정금지/개선근거없음. B599는정확한HTML맥락보존수정으로유지하되모델품질해결주장금지. 지침추가·동일자료재호출없음/서버재시작없음. 전체목표미완료.


### B601: 분류 전 독자용 댓글 해설 후보 준비(API0)
기존GroupedReading은본문단위해설이며B25~27집중추출실패와구별. 연구전용CommentExplanationResearch는댓글당5분류필드를자연어해설1개로대체하고서버댓글ID전체보존/잘못된ID·누락·공백·추가루트거절. 원문/맥락입력은현행projection유지,리뷰체인·예시·정답추가없음. Gemini러너comment-explanations계약추가,운영API불변. 전체493개/483통과/10선택생략/실패0/bootJar성공. [사전계획](../research/comment-explanations-b601-2026-12-05/preflight.json). 다음plan-r2-b602는B595한국어/B401실제토론동일기준,후보1개/총최대4HTTP로준비만했으며미실행. 길이증가를품질로간주금지/실패후문구누적금지/채택전미사용실제자료필요. 전체목표미완료.


### B602: 댓글 해설 우선 비교 — 내용 보존 개선 관찰, 운영 채택 미달
B601고정후보/두개발자료,무료3.5existing총2HTTP200. [전체해설·댓글별검토](../research/comment-explanations-b602-2026-12-05/experiment.json). 한국어C3주민부담전언/C4보관주체·기간/수리시한AND비용/겨울/미충족보류/재논의보존. 실제C2경험/C5반론/C6비TS범위/C8비권고·Airbnb·major IF/OR등기존손실다수복원. 하지만C7opt-in수용누락,C4/7deprecated→지원중단과장,C8predatesme→자신이만들기전귀속변형,C2제안→질문변형. 핵심오류잔존으로운영채택금지/서버변경0/추가호출중단. 설명길이증가와효용을구분,알려진자료/역사적비교로일반화금지. 기존분류보다보존개선관찰은후보근거로남기되같은글통과까지지침누적하지않음. 목표미완료.


### B603: 모델 총계의 서로 다른 작업 혼합 방지 자동 집계(API0)
기존B427수정/B431해설과최근댓글해석을모델총점처럼비교할수없음을확인. ResearchMetrics에modelContracts/CSV추가,모델×contract로분리하고기존총계유지. Gemini러너기존자동write에연결되며과거ledger오프라인재산출. [집계·범위](../research/model-contract-metrics-b603-2026-12-05/experiment.json). 같은모델의다른작업성공/실패분리·미보고토큰null·원본불변·의미미채점·CSV검증. 전체494개/484통과/10생략/실패0/bootJar성공. Groq원시completion/추론집계는별도유지(동일토큰항목인것처럼병합금지). 같은contract도원문·지침차이가있어모델우열보증아님. API0/모델전환0/답변품질개선주장없음. 목표미완료.


### B604: 해설 우선 후보의 미사용 실제 토론 전이도 조건 누락
이전 턴은 상태 설명만으로 no progress였으며 이번에는 새 GitHub208746 원문/사전기준을 고정하고 B602 지침 그대로 검증했다. 공개 본문+인간답글2개/봇안내제외, 무료3.5existing 1HTTP200/3.011초/2537토큰. [원판정](../research/comment-transfer-b604-2026-12-05/experiment.json). 짧은답글의 조건부문의순서 보존. 긴답글은 UTC가설을배제하는5분시험예외,수동실행대조조건,과금가설반대근거4/2000분누락. 단락긴밀도/직역/오타도잔존. 원문기술주장은발언자주장이지외부검증결과아님. 새실제자료에서핵심손실확인하여운영채택계속기각/동일자료지침수정재호출없음. 생산파서검증아님/새자료기준선호출없어개선율주장금지. 연구테스트실행성공과의미실패구별. 다음은생성압축에만의존하지않는원문조건연결표시가능성을기존span/frame실패와대조한뒤선정;필드추가재발명금지. 서버/모델/키불변,목표미완료.


### B605: 해설 우선 HIGH 비교 — 예외 일부 복원, 비용 증가·새 변형으로 미채택
직전B604는새자료의실제누락증거를남긴progress. 기존CommentQualificationReferences/CommentCoverageResearch를확인해동일조건참조구조재구현취소. B602한국어/B604공개토론원문·지침·스키마고정,실제요청차이가thinkingConfig.HIGH뿐임을확인. 무료3.5existing총3HTTP(한국어503→200,공개200). [출력·비교](../research/explanation-thinking-b605-2026-12-05/experiment.json). 한국어3533토큰/성공시도7.722초,공개4906토큰/10.021초(기준1240/2537토큰). 공개UTC예외복원됐지만수동대조/과금반대근거누락지속,드문정기일정→비정기일정오역. 한국어영구유지추가/질문을결정전제화도주의. HIGH기본전환기각/운영변경0/같은사례추가튜닝없음. 연구실행성공과의미미달구분,실패시도usage미보고를0으로계산금지. 다음은원문표시만으로해설품질목표를대체하지않고,의미보존과독자설명을동시에만족시키는후보근거필요. 전체목표미완료.


### B606: 중첩 댓글 본문 마크업의 의견 중복 추출 수정(API0)
직전B605는추론설정의비용·의미오류증거를남긴progress. 운영입력감사에서한댓글내comment-content/comment-body/itemprop=text중첩이중복의견을생성하고인용본문도독립댓글로추출가능함을새회귀테스트실패로재현. 같은소유루트의이미추출된상위본문에포함된하위본문만생략하도록CommentExtractor수정. 텍스트중복제거아님:같은말의다른작성자·독립답글유지/작성자·부모맵·인용소유·selector검증. [증거](../research/comment-wrapper-b606-2026-12-05/experiment.json). 전체495개/485통과/10선택생략/실패0/bootJar성공. API0/운영소스수정/서버재시작없음. 합성DOM검증이며실사이트발생빈도나모델조건보존개선증거아님. B604/B605생성의미오류는남아있음. 전체목표미완료.


### B607: 本文 중첩 목록 관계의 AI 입력 보존(API0)
직전B606은운영댓글중복입력수정으로progress. 본문목록의순서·kind는기존보존되나부모목록관계누락확인. SourceList에생략가능parentListId/기존4인자생성자·과거JSON호환추가,HtmlParser는가장가까운추출부모만연결. context부분투영시부모없으면연결제거/조부모대체금지. [검증](../research/list-hierarchy-b607-2026-12-05/experiment.json). 3단계목록·독립목록·원문순서·빈필드생략·실제Narrative요청전달확인. 전체496개/486통과/10선택생략/실패0/bootJar성공. API인수인계문서/타입갱신,프론트동작변경없음. 목록단위DOM관계이며부모의정확한항목·조건·인과인증아님. 생성품질효과미검증/API0/서버재시작없음. 다음생성품질평가에서입력보존수정과모델해석성공을구별할것. 전체목표미완료.


### B608: 중첩목록 동일원문 비교 — 양쪽 핵심조건 보존, 메타효과 미입증
직전B607은운영입력보존수정으로progress. 새합성작업실안내문을실제HtmlParser로추출(10원문/4목록). 부모목록정보만다른실운영NarrativeReader요청2개를검증,실제전송지침·설정·원문동일확인. 무료3.5existing각1HTTP200,10.955초/9.666초,총6737/6175토큰. [원답·판정](../research/list-transfer-b608-2026-12-05/experiment.json). 양쪽3단위로대여/현장/효과구분,교육AND보증금·확인서보증금만면제·직원동행현장예외/외부대여비적용·운영진기대/효과미측정보존. 기존방식도통과하므로parentListId의의미개선인과주장금지. 기준선자유롭게는예약없음보다넓게들릴소지별도표시. 짧은합성안내문선택기준통과이며장문/실제사이트/댓글문제해결아님. 운영지침변경0/추가호출없음. 다음은길이·복합화자차이를분리해연구하되긍정결과를같은자료정답주입으로오염하지말것. 전체목표미완료.


### B609: 동일 실제 토론을 본문 해설 경로로 비교 — 단순 경로 교체 기각
직전B608는원문조건보존긍정사례와메타효과미입증증거를남긴progress. B604원문3개텍스트/작성자완전보존,연구에서만댓글ID→본문ID투영하여현행GeminiNarrativeReader실행. 무료3.5existing 1HTTP,원요청지침수정없음. [실제답변·대조](../research/thread-narrative-b609-2026-12-05/experiment.json). 수동실행대조복원/API상태확인구체성증가하지만UTC5분시험예외·과금가설반대근거관계누락,발언자주장을공식문서사실처럼이어가는귀속위험. 첫본문사용량4/2000은남아도그것이과금원인의반대근거라는댓글관계는없음. 모든ID포괄과의미충실성구분. 댓글해설의본문경로교체미채택/운영변경0/추가호출없음. 다음은설명후보와그설명을제한하는근거의관계보존을다루되기존관계프레임실패와비교후호출선정. 전체목표미완료.


### B610: Context Guard 안내 연구 입력의 작성자·인용 누락 수정(API0)
직전B609는동일원문경로비교의실패원인증거를남긴progress. ContextObservationResearch가작성자·인용을버리는것을새테스트실패로재현. B411기존ReadingRelationsResearch의원문ID필터/정확인용검증/평가힌트제외를재사용해전달하도록수정. [검증](../research/context-input-b610-2026-12-05/experiment.json). 없는원문작성자제외·가짜인용거절·입력불변·재투영동일·정답누설방지확인. 전체497개/487통과/10선택생략/실패0/bootJar확인. 연구코드만수정/운영API통합없음/모델효과미측정/API0. 소제목·목록의안내경로전달은아직미지원이며인용화자신원추정금지. 전체목표미완료.


### B611: Context Guard 화자 대조 실패 — 정상 인용 오탐·실제 귀속변형 미탐
직전B610은입력누락수정으로progress. 새합성도서관토론2대조/B451지침고정/무료Groq120bmedium총2HTTP. [실제응답·판정](../research/context-speakers-b611-2026-12-05/experiment.json). 실제wire작성자·정확인용정보존재검증. 정상:민아인용반대+준호자기찬성을준호의자기모순으로오탐;빈related를기존검증이거절(오류enum도설명노출). 귀속변형:준호가민아를찬성자로말했으나민아원문은반대인사례를다른주체비교/no_mismatch로통과. 후자는구조통과여도의미실패. 운영경고기능통합금지/같은자료통과까지지침패치·재시도없음. 두짧은합성사례라일반오류율이나모델불가능성주장금지. 다음후보필수양성·음성회귀로보존하고실제자료에서도동시통과해야함. API키·서버·운영변경0,전체목표미완료.


### B612: 同일 Context Guard 화자 대조 Gemini 통과, 범용채택은 미승인
직전B611은오탐·미탐증거로progress. Gemini연구러너에기존ContextObservation입력/스키마/검증재사용연결,전체497개/487통과10생략/bootJar확인. B611두대조동일지침·파싱원문,스키마required배열정규화차이만검증. 무료3.5existing두작업실행, [실제답·사용량](../research/context-model-b612-2026-12-05/experiment.json). 정상인용→자기반박을no_mismatch,민아반대→찬성귀속변형을internal_mismatch로구분/올바른원문연결. 정상설명민아의우려가소음으로구체화되지않아독자안내완벽주장금지. 모델별추론·배열순서차이/짧은합성각1회로우열·범용성·배포승인주장금지. 연구연결만수정/운영API변경0/서버재시작없음. 다음은성공후보지침고정한새실제다화자인용및정상대조검증,동일문항맞추기재호출금지. 전체목표미완료.


### B613: 새 실제 인용·제안수정 Context Guard — 오탐없음, 맥락안내 가치 미달
직전B612는Gemini화자대조통과증거로progress. 미사용Prettier3805공개issue본문+첫3댓글전체/작성자/명시인용을API로고정(전체후속토론아님). B612지침그대로무료3.5existing1HTTP200. [원답·사전기준·검토](../research/context-real-b613-2026-12-05/experiment.json). 인용뒤제안범위축소를no_mismatch로처리하고앞선churn우려댓글정확연결. 그러나explanation은현재제안만요약,연결대목의일괄변경부담·선호분산을알려주지않음/화자귀속없음/infix→이중번역부자연. ContextGuard는전체해설이아니므로현재구절의모든세부를반복할의무로평가기준왜곡금지;핵심실패는선택한관련원문이독자에게주는정보를안내하지않는것. 운영채택보류/같은글지침수정재호출없음. 전체목표미완료.


### B614: Context Guard 연결 원문 작성자 서버 복원(API0)
직전B613은새실제자료의관련성/안내가치분리증거로progress. 연구restore가원문작성자를출력에서놓침을새테스트실패로확인. anchor/related에원문ID기준sourceAuthor선택복원,없으면생략/모델이이름필드추가하면거절/입력불변유지. [검증·실제B613오프라인재생](../research/context-authors-b614-2026-12-05/experiment.json):josephfrazier→lydell확인,원생성설명수정없음. 전체498개/488통과/10생략/실패0/bootJar확인. 연구출력만수정/공개API통합없음/인용화자추정아님/API0. B613해설이관련문단정보를전달못하는문제는그대로이며이번복원을의미개선으로집계금지. 전체목표미완료.


### B615–B616: 관련 원문 설명 분리 후보 판정 — 개선 근거 없어 미채택
직전 사용자 응답은 병목 설명만으로 no progress였으며, 이번에는 미판정 완료 응답과 ledger를 검토해 후보 결정을 확정했다. B615 연구 전용 ContextDetailResearch는 관련 원문별 description과 연결 explanation을 분리한다. B616 새 합성 열람실 안내문 기준선/후보 각 1HTTP200, 총2회; 이번 판정 추가 API0. [실제 답변과 판정](../research/context-details-b616-2026-12-05/experiment.json). 양쪽 무료 회원 주말 예약/평일 불필요를 보존하고 모순 오탐 없음. 정원 규칙 전이 없음; 정원 미언급 자체는 앵커 관련 안내의 실패로 보지 않는다. 후보는 두 필드에 예약 조건을 반복하며 baseline 889→candidate 1138토큰(+28.0%). 추가 효용·B613 실제자료 실패 해결 입증 없음, detail과 explanation 말투도 불일치. 운영 미채택/동일사례 재튜닝 없음/서버 변경 없음. sourceAuthor 복원과 생성문 귀속을 구별한다. 연구 범위를 원문 의미 단위 해설의 고정 비교로 복귀하며, 이 후보의 추가 호출과 운영 통합은 중단한다. 전체 품질 목표 미완료.


### B617: 본문 해설 경로·지침 점검(API0)
직전 B616은 완료 응답 판정과 후보 미채택 결정으로 progress. [감사 기록](../research/narrative-path-audit-b617-2026-12-05/audit.json). 현행 지침은 이미 짧은 요약을 금지하고 연속 원문의 의미 단위 묶음·길이 목표 없음·조건 보존을 명시한다. 따라서 압축 금지 문구 추가로 해결하려는 가설은 기각. 실제 운영 request는 maxOutputTokens16000/Gemini3 HIGH. 확장은 reader/diagnostic만 사용하고 narrative는 별도 계약이며, 이는 기존 API 인수인계에 이미 기록된 사항으로 신규 버그 수정이 아니다. narrative 단순 전환 시 댓글·이미지가 빠지므로 무조건 교체하지 않는다. 프론트 담당 범위를 변경하지 않았고 API 호출·운영 변경·추가 테스트 없음. 의미 누락 해결이나 제품 품질 향상으로 집계하지 않는다. 전체 목표 미완료.


### B618: 운영 댓글 코드 블록 공백 소실 수정(API0)
직전 B617은 지침·실행 경로 점검으로 수정 가설을 제외했다. 이번에는 CommentExtractor의 전역 공백 정규화가 pre 코드의 줄바꿈·들여쓰기를 지우는 실제 입력 손실을 새 테스트 실패로 재현하고 수정했다. 일반 문장과 리터럴 조각을 분리하여 pre 내부 공백·탭·br을 유지하고, 공백만 있는 pre는 제외한다. HTML/XML 캡처·단독 코드·기존 댓글 소유/중복/인용 회귀 포함 전체501개/491통과/10선택생략/실패0/bootJar성공. [검증 기록](../research/comment-code-b618-2026-12-05/experiment.json). 운영 소스 수정, 서버 재시작 없음/API0. B609의 입력은 이미 개행이 있어 당시 생성 누락의 원인은 아니며 의미 품질 해결로 집계하지 않는다. 전체 목표 미완료.


### B619: 상태·권고·제거 구분 후보 — 새 합성 사례 개선, 운영 보류
직전 B618은 운영 입력 손실 수정으로 progress. 짧은 지침 교체는 B91/B289/B337/B559의 기존 실패를 확인해 재실험 취소. 반복 발견된 deprecated→지원중단 오류에 대해 상태/권고/사용 가능/제거 시점 구분 원칙을 추가한 단일 연구 후보를 고정했다. 새 Cedar 합성 안내문, 현행 지침 기준선과 후보의 실제 contents/generationConfig 동일 확인. 무료3.5existing 총3HTTP(기준200,후보503→200), 기존 재시도 사용. [판정](../research/lifecycle-b619-2026-12-05/experiment.json). 기준선은 작동·보안수정에도 지원중단이라 표현; 후보는 비권장과 지원·제거를 구별하고 별도 대상/미승인/조건부 비반대/미시험을 보존. 성공 응답 총토큰6044/5915,503usage 미보고. 합성 평가 메타 서두는 후보가 생략했고 가이드 조건·표현 자연스러움 추가 확인 필요. 단독 합성 개선으로 운영 반영하지 않음; 고정 후보의 미사용 실제 자료 전이가 다음 조건. 지침 운영 파일·서버 변경 없음, 목표 미완료.


### B620: 상태 구분 후보 실제 공식 문서 전이 — 용어 개선, 조건 범위 퇴행으로 미채택
직전 B619는 합성 비교 개선 근거로 progress. 미사용 Django4.0 zoneinfo 절 전체8문단을 공식 HTML에서 고정하고 B619 후보 지침을 그대로 비교했다. contents/generationConfig 동일. [원문·판정](../research/lifecycle-transfer-b620-2026-12-05/experiment.json). 기준선 deprecated→중단 오류는 후보에서 비권장으로 개선. 그러나 non-UTC AND API사용, possibly TIME_ZONE라는 조건을 후보가 API사용 OR TIME_ZONE으로 옮겨 점검 범위를 확대. 현재 시간대로 변환한다는 세부 누락·문제없이/쉽게 과장도 관찰. 단일 목표 용어 개선만으로 전체 해설을 승인하지 않음. 운영 지침·서버 불변/동일문서 맞추기 패치 금지. 후보 고정 새자료 검증에서 실패한 증거를 보존하며 목표 미완료.


### B621: 조건·반대근거 참조 해설 3개 작성(API0)
직전 B620은 후보의 실제 자료 전이 실패 증거로 progress. [참조안](../research/condition-exemplars-b621-2026-12-05/examples.json)은 실제 B620 점검 조건 두 문단, 새 합성 출입증 조건/조건부찬성, 새 합성 메일 원인후보/반대근거/귀속변형으로 구성. 각 모범문·오답·왜 틀렸는지·허용되는 표현 변형을 기록했다. CE01~03-source.json은 원문만 포함하고 모범문·판정기준을 제거해 독립 저장. CE01은 전체절이 아닌 두문단발췌임을 제목에 명시. 기존 B592의 상태/복합태도 예시와 달리 필수조건/부가상황 및 원인후보를 제한하는 반대근거 연결에 초점. 모델 호출·운영 지침 변경 없음. 수동 작성이며 독립 검수나 모델 효과 검증 아님; 모델 지침에 넣으면 학습용으로만 취급하고 같은 자료 성공을 개선 증거로 쓰지 않는다. 키워드 포함을 의미 보존 합격으로 간주하지 않는다. 전체 목표 미완료.


### B622: 반대근거 모범 예시 전이 비교 — 양쪽 보존, 추가효용 미입증
직전 B621은 참조안과 원문 입력 분리 작성으로 progress. 현행 지침+CE03 예시1개를 새 한국어 체육관 시범운영 합성글에 적용해 기준선과 비교. 지침 외 contents/generationConfig 동일, 무료3.5existing 각1HTTP200/총2회. [판정](../research/counterevidence-example-b622-2026-12-05/experiment.json). 양쪽 수치·집계조건·비원인후보/반대근거·비율미상·발언정정·AND검토조건/설문·우천공개·조건부비반대/영구비동의/조사미정을 보존. 후보는인물반복강조,양쪽은원문해요체전달수준이커서예시추가독자효용미입증. 원문자체명료함을억지추론으로개선했다고포장하지않음. 총토큰7100/7556,단일호출비용일반화금지. 예시운영추가미채택/서버불변/같은글맞추기패치없음. 전체목표미완료.


### B623: 품질 판정의 요청·응답 결합 및 자동 CSV 분리(API0)
직전 B622는 기준선도 핵심정보 보존함을 확인하고 후보 효용 미입증으로 판정한 progress. 기존 ResearchMetrics는 이미 구조 성공/의미 품질을 구분하고 있었음. 이번에는 ResearchQualityReviews를 추가하여 수동 criterion 판정을 실제 requestSha256/response 파일 SHA256에 묶고 별도 CSV/JSON 자동 출력. 요청·응답 변경/누락이면 not_assessed로 처리, 중복 판정 거절. 기존 구조 통계를 의미 성공률로 바꾸지 않음. 최근6응답10항목을 실제 해시로 연결하여 모두 matched 확인. [발표용 검토표](../research/quality-review-export-b623-2026-12-05/quality-reviews.csv). 전체502개/492통과/10생략/실패0/bootJar성공. Gemini 연구 러너 자동 집계만 연결,Groq 품질 검토 통합 미지원. 수동판정은 assistant 검토이며 독립 전문가 평가 아님. API0/답변품질개선주장없음/목표미완료.


### B624: 같은 원문의 문장 단위 분할 비교 — 17조각→5묶음, 핵심조건 유지
직전 B623은 품질검토 해시결합/자동내보내기 구현으로 progress. B622-base 원문5개를 내용변경없이 문장경계17개로 나누고 동일 현행 지침/비-schema설정으로 비교. [원판정](../research/paragraph-invariance-b624-2026-12-05/experiment.json). 무료3.5existing1HTTP200/약12.5초/총6801토큰. 17개를5의미단위로다시묶고 원인후보/반대근거/수치/조건/확신/화자/미확인 핵심 보존. 기존5원문→2단위와경계차이있어완전불변주장금지. 17조각그대로분석문제는이사례에서재현되지않음. 두출력모두재진술성격강해독자효용해결과구별. 실제사이트파서·장문검증아님/운영수정없음. 수동검토2항목을해시에결합. 전체목표미완료.


### B625: 운영 원문 표의 행·셀 관계 보존(API0)
직전 B624는 동일원문분할의묶음/의미보존검증으로 progress. HtmlParser는 표 텍스트를 추출하지만 셀 관계를 전달하지 않음을 새 테스트 실패로 재현. SourceTable/TableCell 선택필드 추가, 추출 중 table/cell별 원문 ID 소유 수집, 제목/빈셀/병합속성/중첩표 구분 보존. 기존 원문 텍스트/selector 변경 없음. DocumentContext 부분투영은 불완전표를 생략하여 범위밖 정보를 넣지 않음. GeminiNarrativeReader/기존GeminiReader의 context 포함 조건에 tables 반영. [검증](../research/table-context-b625-2026-12-05/verification.json). 전체505개/495통과/10선택생략/실패0/bootJar성공. 프론트 API 문서·타입만 갱신, UI 변경 없음. 합성 HTML/XML 및 실제 요청 검사이며 모델 해석 향상은 미측정. API0/서버재시작없음/전체목표미완료.


### B626: 표 구조 생성 비교 — 평일 조건·주말 미정 복원
직전 B625는 운영입력보존으로 progress. 새합성표 실제HtmlParser추출15원문/1표. production initial-request 지침/설정/본문동일,context.tables와빈기존맥락필드만추가됨확인. 무료3.5existing각1HTTP200/총2회. [판정](../research/table-transfer-b626-2026-12-05/experiment.json). 기준선은작업실교육AND예약의평일범위와주말빈칸누락. 구조전달쪽은이를구별하고빈칸미정정의·rowspan주민소유·외부인열람실불가/작업실별도검토미결정보존. 총토큰6069/7390,추가호출단계없음. 합성1건이라일반성/인과보장주장금지;입력보존의구체적유익사례. 운영지침·서버변경없음/목표미완료.


### B627: 실제 공식 표 전이 — 양쪽 조건·값 유지, 추가 정확도 미입증
직전 B626는 표메타의구체적개선사례로 progress. 미사용Python공식sqlite3.threadsafety항목전체를실제HtmlParser로추출23원문/1표, context.tables만다른actualinitial-request확인. 무료3.5existing총3HTTP(기준503→200,메타200). [판정](../research/table-real-b627-2026-12-05/experiment.json). 양쪽컴파일모드정의·동일연결동시사용제약·공유대상·3행값0/0,1/2,3/1·3.11동적설정보존. 메타쪽은한글뒤영문반복이가독성저하. 추가정확도이득미입증이나핵심의미퇴행은관찰되지않음. B626합성개선과이번실제무차이를함께보존. 알려진문서사전지식통제안됨/각1회/일반화금지. 입력+450토큰/실패usage미보고. 운영지침·서버변경없음/전체목표미완료.


### B628: 운영 원문 del/ins/s 표시 보존(API0)
직전 B627은 실제표의핵심보존/추가효과미입증검증으로 progress. 새테스트로 수정표시가문자열에남지않음을재현하고 context.markup 선택필드 추가. 원문ID·텍스트와 UTF16범위·태그를 전달; 원문삭제없음. 반복문구와sf-paragraph형제표시는추측하지않고생략,블록전체감싸는태그/중첩댓글소유를구별. 기존DocumentContext생성자/JSON호환·부분투영·Gemini요청검사. [검증](../research/source-markup-b628-2026-12-05/verification.json). 전체507개/497통과/10생략/실패0/bootJar성공. API0/모델효과미측정/서버재시작없음. CSS취소선미지원·모든표시보존아님·철회의도/진실인증금지. 프론트계약문서·타입만갱신,UI불변. 전체목표미완료.


### B629: 수정 표시 생성 비교 — 현재조건 구별 개선, 변경이력 누락 잔존
직전 B628은 운영입력의수정태그보존으로 progress. 새합성공지 실제HtmlParser4원문/4표시, production initial-request지침/설정/본문같음과markup+빈맥락필드추가만확인. 무료3.5existing각1HTTP200/총2회. [결과](../research/markup-transfer-b629-2026-12-05/experiment.json). 기준선은금18및목17마감/5000및3000요금동시안내. 표시전달쪽은목17변경·금18취소유지·3000요금·주민무료·다음달신규적용/기존환불미정을구별. 단삭제된마감과이전요금은해설에서빠져변경이력보존미달. 전체목표완료나모든정보보존주장금지. 총토큰6144/5565(단일비교),현재조건개선증거와한계를함께보존. 운영지침·서버변경없음/전체목표미완료.


### B630: 현재 reader 실호출 대조 — 문장별 재진술과 발언/판단 단위 문제 확인
직전 병목 설명은 no progress. 현재 코드/계약 확인 후 B624 동일17조각을 production-reader로 실행했다. [실제 응답·판정](../research/service-path-b630-2026-12-05/experiment.json). 17개 block 각각 제목/해설, 원인후보·반대근거·조건부비반대 등 사전 핵심은 보존. 별도 narrative의5묶음과 달리 현행 계약은 병합금지이며 새로운 발견처럼 주장하지 않는다. 실제 생성에서 보고된 관찰을 주관적의견으로 분류하고, 한 화자의 발언조각이관점3entries로분산되며 단독해설에그수지시어잔존. 기사속발언이므로 실제댓글수집오류나사람수UI오표시를입증한것은아님. 다음작업은문구증설이아닌원문ID/해설묶음/발언단위분리의서비스계약통합;댓글·이미지·확인하지않음보존필수. 운영소스/서버변경없음,목표미완료.


### B631: 원문 해설·구절·댓글·이미지 통합 HTTP 모드 구현(API0)
직전 B630은 현행 경로의 실응답 문제를 확인한 progress. `metadata.mode=original`을 추가하여 narrative 읽기 단위, 기존 원문별 checks/이미지 설명(sourceBlocks), 별도 댓글 해석/관점 결과를 같은 snapshot/응답에 연결했다. 본문 원문 ID/selector와 댓글·이미지실패를 보존, 댓글없을때기사인용게이지제외, 외부자료차단/not_requested. ActiveReader는전체단계를동일계정설정으로접수시점고정. 단계별사용량과총합/진행상태,부분성공위장없이실패전파. [검증](../research/original-integration-b631-2026-12-05/verification.json). 전체511개/실패0/오류0/10선택생략/bootJar성공. 새4테스트는HTTP통합2개와설정고정·실패전파2개. 무료API0/서버재시작없음/프론트는문서·타입만갱신. 현행reader기본유지. 통합은현재본문1+구절1+댓글있으면2생성으로중복비용이있고각경로기존재시도예산유지;지연·품질개선인증아님. 다음은통합실응답대조와중복구절해설/관점생성제거가필요하며,ContextGuard·의미충실도미완료.


### B632: 통합 실호출 실패에서 한국어 전용 시간 검사의 번역 오탐 수정
직전B631은통합HTTP코드/회귀로progress. 동일B604실제토론본문+댓글2개를통합coordinator로최대4HTTP/210초공유예산실행(운영각단계예산과다름). [실호출·검토](../research/original-live-b632-2026-12-05/experiment.json). HTTP503→본문200→source200→source수정200,약34.6초,최종reader_temporal_mismatch로의견단계미도달. 본문날짜/시각/수동대조/사용량보존하나5분cron진단조건누락. 정확한source중간응답은미저장이라개별오류구절은미확인. 코드검사에서한국어TIME정규식원문빈집합과한국어번역날짜를비교하는구조확인;정상영문날짜번역새테스트실패재현후한글음절없는원문은한국어리터럴검사적용제외. 다국어시간정확성검증으로포장하지않고혼합언어한계남김. 시간최종실패는기존code유지하며ReaderValidationFailure고정원인/구조위치/오류번호로기존로그연결. 한국어누락/추가/기간변형차단·부분수정회귀유지. 전체512개/실패0/오류0/10생략/bootJar성공. 수정후실호출0,서버재시작없음,같은사례재호출금지. 통합기본채택보류,본문구체조건누락과중복생성비용미해결/목표미완료.


### B633: 통합 구절 분석의 중복 해설/관점 생성 제거, 실제토론4HTTP성공·의미미달
직전B632는번역시간검사오탐수정으로progress. SourceInspectionContract/analyzeSources를추가해original의sources단계가checks/imageDescription만생성하도록연결. 본문/댓글sourceBlocks.summary는원문서버복원/title=원문,이미지만설명생성. 원문체크/인용/근거검증은유지,본문해설과댓글관점은전용경로에서만생성. 전체515개/505통과/10생략/실패0/bootJar성공. API문서·타입갱신. [실제결과](../research/source-inspection-b633-2026-12-05/experiment.json):B613공개Prettier3805본문+첫3댓글을ID역할대응해원문그대로사용,무료existing4HTTP모두200/23.75초/입력8771+출력추론3143. 본문주요동작·세댓글정확배정·인용반대/자기조건부제안구별. 그러나본문checks누락,코드?를문장분할해반쪽구절판단/코드전후reason혼동,입장이유의50/50우려누락. 성공호출을의미성공으로집계하지않음. 다음은코드/인라인참조경계파손수정후다른자료검증;같은자료지침튜닝재호출없음. 기존reader/프론트기본/서버불변,통합기본채택보류,목표미완료.


### B634: Markdown 코드 내부 참조 분할 수정(API0)
직전B633은통합실행과품질실패의구체적증거로progress. CodeQuoteBoundaries 추가:인라인동일길이백틱/백틱·물결표fence 내부의BreakIterator문장경계·실험댓글줄경계제거,닫히지않은fence종료까지보호. fence앞뒤경계는명시적으로추가해원문전체를한덩어리로합치지않음. 텍스트/DOM원문ID변경없음. 새회귀2개실패재현후수정,추가일반문장/외부설명구분포함전체519개/실패0/오류0/10생략/bootJar성공. [오프라인실자료재생](../research/code-boundaries-b634-2026-12-05/verification.json):B633원문의마크업코드8곳중분할되던5곳→0,4원문모두완전동일. 새참조는새요청에만사용/기존결과재해석없음. API0/서버재시작없음. 일반문장괄호안?·약어/HTML에서사라진코드표시/blockquote fence 등전체지원아님. 모델판단누락·분류정확도개선미측정,목표미완료.


### B635: 새 코드·조건부입장 합성사례 구절검사 — 참조보존, 자기입장오분류잔존
직전B634는실자료참조분할수정으로progress. 연구러너production-sources직접경로추가(초기분기컴파일오류는API호출전수정). 새대기인원표시안내3원문/댓글2개로지침고정검사. [실제답변·판정](../research/source-inspection-transfer-b635-2026-12-05/experiment.json). 5원문복사완전동일/코드?내부분할없음/12중3시험보고와인용사실needs_verification/조건부찬성opinion구별. 그러나자기입장“0명을숨기자는뜻아님”을외부확인필요로분류,동의범위한계를동의하지않는입장으로강화할소지. 원문복사는의미해설성공아님. 새합성1회/기준선없어분할수정인과개선주장금지. 운영지침변경0/같은자료추가호출없음/서버불변. 다음은명시자기입장범위와외부검증대상사실의구분,동의강도보존을새자료로검증. 목표미완료.


### B636: 자기입장 분류 지침 후보 — 분류개선·reason 의미강화로 미채택
직전B635는새사례분류오류증거로progress. 구절분석의내부연구전용지침주입생성자/러너sourceInstructions해시기록추가(HTTP설정노출없음/기본지침불변). 자기입장범위와외부사실구분원칙을추가한단일후보를새전시동의합성본문1+댓글3에기준선과대조. [결과](../research/stance-scope-b636-2026-12-05/experiment.json). 무료existing2HTTP모두200,기준입력944/출력525,후보1124/563. 자기찬성답변·입장미정·질문범위3구절분류개선,외부집계/설명회보고보존. 그러나후보reason에서현재허락범위→허락한적없음으로역사범위확대,조건부비반대→조건부동의강화. 운영후보미채택/같은글재호출없음. 다음은분류와reason재서술을별도검토하여후자의무근거강화예방방식을기존연구와대조,원문복사로해설목표대체금지. 전체519개/509통과/10생략/실패0/bootJar성공,서버불변,목표미완료.


### B637: original의 1단계 구절 상태 안내 고정, 별도 해설 유지(API0)
직전B636은분류개선후보의reason의미강화퇴행을확인해기각한progress. 단계분리계약확인후SourceInspection의wire checks에서reason생성제거,서버가needs_verification/ opinion에일관된상태안내복원. 모델이추가reason/근거없는인증을보내면거절. 본문readingUnits·댓글이유조건/관점생성·원문구절선택·분류는유지하며오분류해결로주장하지않음. [검증](../research/stage-one-guidance-b637-2026-12-05/verification.json):기존B635/B636두결과총33check오프라인재생에서quote/status/evidence/원문복사불변. 전체520개/실패0/오류0/10생략/bootJar성공. API0/새스키마실호출아직미검증/서버불변. 맞춤분류이유설명이줄어드는한계는API문서명시,전체원문해설을고정문구로대체하지않음. 기존reader와2단계근거설명에는미적용. 목표미완료.


### B638: 본문 동일 요청 Groq 비교는 출력 형식 오류로 의미 비교 불가
B609 실제 토론의 현행 initial-request를 Groq120b medium으로 재생, 입력/지침/스키마 일치 사전 검사 통과. 1HTTP400/json_validate_failed/8.715초, strict:true였으나 답변 미수신. [기록](../research/narrative-model-b638-2026-12-05/experiment.json). 공식 strict 문서와 관찰을 구분하며 특정 근본 원인 단정 안 함. 사용자가 누적 오답 교육으로 방향을 바꿔 추가 호출 중단. 품질 판정/모델 교체 없음.

### B639: 사용자 요청으로 누적 오답 교육 63개를 실제 분석에 연결
사용자가 반복 실험 대신 이전 오답과 상세 이유를 입력에 넣도록 지시. 기존 교육 사례36개 + 이후 실패 유형 재구성27개를 `prompts/failure-lessons.ko.json`에 통합. 원문/오답/왜틀림/바른설명/정상경계/provenance/origin 보존. 이전 ‘1~3예시만 선택’ 연구 규칙 대신 이번 사용자 요청에 따라 전체63개를 전달한다. 수백 반복 로그 전체나 모든 독립 오류의 완전 포괄을 검증한 것 아님. 실제 오답 직인용과 교육용 합성을 명시적으로 구분.
FailureLessons를 본문Narrative, 기존Gemini/OpenAI Reader, original source inspection, 댓글reading/clustering 실제 request 생성에 연결. 원문 데이터·응답스키마·503재시도·계정/키 유지. 예시의 JSON/인물/ID는 현재입력에 복사하지 않으며 단계별 계약 우선. ReplyGuard 지연경로 불변. 한국어 전체지침약33982자; 비용 증가를 숨기지 않으며 무료Groq한도에 맞는다는 보장 없음. 추가예시가 실제의미품질을 높였는지 독립검증은 아직 없음.

### B640: 쉬운 영어 지침 재작성·같은 새 원문 비교, 기본 한국어 유지
사용자가 어려운 지침을 명료한 영어로 바꾸고 한국어 출력하도록 시험, 개선 없으면 복원 허용. `reading-narrative.en.txt`를 읽기순서6단계로 재작성, 모든63사례 제목/오류이유/정상경계를 영어로 작성; 한국어source/bad/good와provenance완전동일보존. `appendEnglishTo` 비교경로/한국어원본 유지. 현재 기본 호출은한국어appendTo이며 댓글·구절의 기본계약도 한국어. 운영 서버 재시작 없음.
[실비교](../research/english-guidance-b640-2026-12-05/experiment.json): 새기록관합성7원문/사전12기준, 같은contents/generationConfig확인, 무료existing Gemini3.5 각1HTTP200. 한국어 입력19084/답965/추론2142/총22191/HTTP9.258초; 영어16305/995/5002/22302/16.635초. 양쪽핵심내용보존, 제목비교의향→제안 강도와 재진술성남음. 영어의분명한독자효용개선없어기본전환안함. 번역+명료화동시변경/각1회/합성근접전이이며실제범용품질보증이나예시추가효과비교아님. 같은글맞추기추가호출없음.
[운영지침안내](../development/ai-answer-guidelines.md). 전체522개/512통과/10선택생략/실패0/bootJar성공. 실제HTTPmock전송에전체63개포함,중복없음,영어판원문/답안불변과한국어출력지시검증. 실모델의완전준수/의미품질보증아님. 프론트불변/목표미완료.


### B641: 전체 오답교육 실제 공개안내 전이 비교 — 핵심개선 미입증·비용 증가
직전B639~640은오답교육운영연결/영어대조로progress. 미사용 GOV.UK flexible-working/applying-for-flexible-working 본문을web확인후18원문으로수동전사(탐색/푸터제외,Acas접근성중복괄호정리). 실제파서시험/법률조언아님. 사전12기준/동일contents와generationConfig/지침에63개appendix만추가,무료existing각1HTTP200. [전체출력·판정](../research/failure-lessons-transfer-b641-2026-12-05/experiment.json).
기준선도신청자격/2개월합의연장/계약조건변경/거절전논의/이유통지/회의2회정당사유예외/철회처리재량을보존. 후보추가품질이득관찰못함,이메이나오타와절차긴한문단/강조증가. should→해야는양쪽강도위험이나자연스러운한국어안내가능성고려해명백법률역전으로과장금지. any12month의이동기간명시부족은양쪽동일/연도별리셋발명없음.
입력3454→19219,총토큰9268→23095(약2.49배),HTTP16.808→9.795초는단회변동. 속도/범용성보증없음. 사용자전체예시요청을임의철회하지않고연결유지하되효과검증주장금지. 동일글패치재호출없음. 운영코드/서버/모델변경0,기존전체522개회귀이후코드변경없음. 목표미완료.


### B642: 63개 교육자료+새구절계약 통합 실호출 완료, 해설 의미오류 잔존
직전B641은실자료예시추가효과미입증/비용증거로progress. B641같은18원문을지침튜닝없이production-original 실제coordinator로실행(통합검증,새독립품질평가아님). [원출력·검증](../research/original-lessons-live-b642-2026-12-05/experiment.json). 무료existing2HTTP모두200,body13.136초/source5.562초. 3읽기단위/18원문블록/16checks,원문복사·정확인용·ID포괄·빈근거·의견없음·단계사용량합산프로그램검사통과. B637신형reason제거wire가실모델에서완료됨;고정안내서버복원확인. 입력36638/보고된출력추론포함5789,source thinking 미보고를0사용이라고주장하지않음.
해설 section15의if/whether과거신청여부기재→과거신청이있다면기재로범위축소,section17불참주체직원생략으로고용주주어와혼동위험. 기존실행보다좋아졌다고주장안함/의미품질승인안함/추가호출없음.
처음schema상태범위버그를의심했으나새actualHTTPassert가수정전부터통과. GeminiQuoteReferences의외부자료없음enum두값제한이미존재확인,사용자에게정정. 존재하지않는버그수정없이회귀assert만추가(프로덕션코드불변). 전체522개/512통과/10생략/실패0/bootJar성공. HTTP업로드/파서/브라우저/댓글/이미지는이번실호출검증범위밖. AnalysisService original응답not_requested는코드확인과기존mockHTTP회귀이며이번coordinator출력자체의필드아님. 서버재시작/기본모드전환없음. 목표미완료.


### B644: 최종 본문·댓글 통합 확인 — 본문 사용 가능, 503으로 댓글 미도달
B643은 사용자 실사용 기준을 문서와 기존3답변 재검토에 반영한 progress. 지침/모델을 고정하고 B633의 공개 본문+댓글3개를 production-original로 재검사했다. [기록](../research/original-final-comments-b644-2026-12-05/experiment.json). 최대4HTTP 예산 내 실제3회: 본문200(8.867초), 구절단계503 두 번, 전체12.436초 후 실패. 본문은 버전·설정·괄호제거 관찰과 유지요구를 구별해 실사용 기준 사용 가능. 댓글 단계 미도달이므로 댓글품질 실패나 통합성공으로 집계하지 않는다. 성공응답 입력19006/답123/추론1912, 실패사용량 미보고. Gradle 성공은 실패기록 러너 종료이지 AI작업 성공이 아님. 전체 요청 재호출 없음, 운영 코드/지침/재시도/계정/키/서버 불변. 최신63예시 포함 댓글 실통합은 미완료이며 기존 mock 회귀와 B633의 이전 실응답 증거만 있다.


### B645: 미도달 댓글 단계만 검증 — 관점 구분 성공, 코드 표기 오류 잔존
B644는 본문 사용 가능/503 중단의 증거를 남긴 progress. 전체 요청을 반복하지 않고 같은 본문+댓글 입력으로 실제 GeminiPerspectiveReader만 호출. 초기 계획3회는 러너 허용값 아님으로 API 전 거절되어2회로 축소. [결과](../research/final-comments-b645-2026-12-05/experiment.json). 2HTTP200/6.625초/입력35410/보고출력601, 추론 미보고. 댓글3개 정확배정/원문인용 일치, 가독성지지·코드변동우려반대·논리연산자조건부제안 구별, 인용반대와자기제안 분리, 반반선호는 작성자의 추정으로 보존. 관점 묶음은 사용 가능. 해석 comment-3의 &&→وو 및 infix→이중 오역은 기술표기 중요 오류로 남김; 어색한 주인 표현은 경미 메모. 원응답 수정/같은사례 재호출/운영지침변경 없음. 전체통합작업 성공이나 범용품질 인증으로 전환하지 않음.


### B646: 인수인계의 통합 API 모순 수정(API0)
B645는 실제 댓글 경로 완료/관점 보존과 코드표기 오류의 증거를 남긴 progress. 프론트 API 문서 앞부분의 ‘통합 API 없음’이 뒤의 구현된 original 계약과 충돌함을 코드(UploadReader/AnalysisService/OriginalContentAnalysis)로 확인했다. 기능표·요청예시·멱등성·구현순서를 original 중심으로 맞추고 별도 narrative/perspectives 중복 요청 불필요를 명시. context/원문모드 수/설정저장 제한도 현재 계약에 맞췄다. 실제 검증 결과와 한계를 링크하고 coordinator 부분출력을 HTTP전체응답으로 합성하지 않도록 구분. 원문분석 안내에도 통합 진입점 추가. API0/프로덕션코드·프론트UI·설정·서버변경없음.


### B647: 새 통합 구절 분석의 성공/실패 이미지 혼합 계약 검증(API0)
B646은 통합 API 인수인계 모순 해소로 progress. 기존 NarrativeApiTest가 HTTP original의 실패이미지 included/failure 및 원문 selector를 이미 검사함을 확인. 빠져 있던 성공+실패 이미지 혼합 source-inspection 요청에 실제 로컬 HTTP 캡처 회귀를 추가했다. 성공이미지만 inlineData로 원문ID 다음에 전송, 실패이미지는 접근실패/추정금지 안내만 전달, 두 이미지 설명/ID 및 외부자료 제외 유지. [검증](../research/original-image-contract-b647-2026-12-05/verification.json). 전체 523개/513통과/10생략/실패0/오류0,bootJar up-to-date 성공. 이미지 인식 정확성 실험이나 프로덕션 버그 수정으로 주장하지 않음. API0/운영코드·키·모델·서버·프론트 불변.


### B648: 요구사항별 완료 근거 점검(API0)
B647은 혼합 이미지 전송 회귀와 전체523테스트 확인으로 progress. [완료 근거 점검](../research/completion-audit-b648-2026-12-05.json)에 의미단위·구조보존·댓글관점·단계분리·오답교육/영어비교·ContextGuard·실사용연결을 구분했다. 실제 코드의 markup 전달 및 이전 실응답/회귀 근거를 재확인. 백엔드 개선과 제한적 유용성은 입증되지만 전체목표 완료는 미입증. 사용자 기준에 따라 사소한 표현은 비차단으로 유지하고 B642 조건/주체 및 B645 코드표기 오류를 국소 중요문제로 기록. 기존확장reader/서버미재시작/ContextGuard연구전용을 숨기지 않음. API0/코드·모델변경없음.


### B649: 핵심 이해 중심 지침 후보 1회 대조 — 추가 이득 없어 미채택
B648은 요구사항 근거 점검으로 progress. ‘모든구체정보’ 요구가 재진술을 유발하는지 확인하기 위해 핵심이해/행동조건 우선으로4문장만 완화한 연구후보 준비. 새 공구방 합성8원문, 동일contents/generationConfig/63교육자료 확인, 무료existing각1HTTP200(전체2회). [결과](../research/practical-guidance-b649-2026-12-05/experiment.json). 양쪽 핵심7조건/입장 보존으로 B643기준 사용 가능. 후보는8→5해설문단으로 합쳤지만 수사반복 유지/두화자한문단 결합, 추가가독성 이득 없어 운영미채택. 기준 입력19060/답602/추론2604/HTTP10.324초;후보19129/755/2997/10.411초. 단일합성비교이며범용성·속도우열주장없음. 전체지침단순화가불필요하다는결론아님. 실사용검토기준은완화유지,생성지침원본/모델/서버불변,같은글추가호출없음.


### B650: 실제 답변과 원문 대조 HTML(API0)
B649는 단일후보 추가효과 없음 확인/미채택으로 progress. `output/quality-review/latest-review.html`에 B649기준선 합성글, B642공개안내, B645공개토론 실제답변을 원문대조9카드로 묶었다. 원응답 수정없이 조건/주체/코드표기 오류를 연구자 메모로 구분. 기존index.html 보존, 출처파일SHA256과외부자원/스크립트없음 확인,서버/API없이열기 가능. 서로다른실행을하나의실제HTTP응답으로포장하지않음. 로컬Playwright미설치로브라우저렌더링은미검증; HTML구조/원본해시검증만수행. 프로덕션프론트/UI변경없음.


### B651: HTML 원문 code 표시 보존(API0)
B650은 원응답/오류를 직접대조할HTML 산출로 progress. SourceMarkupContext가del/ins/s만보존하여HTML code구분이사라짐을 새회귀실패로확인. code태그도원문ID/정확문자열/UTF16범위로전달,특정사이트/기호치환없음. 중복문구위치추정금지·기존숨김/댓글소유범위유지. API문서타입에code추가,UI불변. [검증](../research/html-code-markup-b651-2026-12-05/verification.json):전체524개/514통과/10생략/실패0/bootJar성공. B645는이미Markdown코드입력이므로이수정으로그생성오기까지해결했다고주장안함. 모델품질실측0/API0/서버재시작없음.


### B652: HTML 코드 인용 경계 보호 및 댓글 참조 일치(API0)
B651은HTML code메타데이터보존으로progress. 새재현테스트에서code구간의?로인용이잘림확인. GeminiQuoteReferences가같은sourceId/정확문자열/유효UTF16범위의code내부경계제거,원문무변경/주변일반문장분리유지. 댓글 textInput도context유지하여전송참조와서버복원같은범위적용;로컬HTTP2단계요청과복원구절일치회귀추가. [검증](../research/html-code-references-b652-2026-12-05/verification.json):전체526개/516통과/10생략/실패0/bootJar성공. API0/모델문장수정·과거참조재해석없음. 생성코드오기해결/실모델품질개선으로과장금지. 서버불변.


### B653: 모델 관측 통계 HTML/JSON 내보내기(API0)
B652는HTML코드인용경계및댓글참조복원수정으로progress. 기존Gemini/Groq자동원장 기반 오프라인 exporter 추가. 모델10개이름/상세HTTP1584건,선언호출중상세기록누락315건 별도표시. 토큰미보고와0구별/작업수준토큰중복합산금지/Groqcompletion추론중복합산금지/실제시도모델귀속/중복작업거절 회귀3개통과. `output/quality-review/model-observations.html`과JSON/원장해시 생성. 모델조건상이·HTTP성공≠의미정확도·출력토큰제공자차이명시. snapshot은스크립트재실행으로갱신,원장수집은기존자동계속. API0/운영코드변경없음.


### B654: 자기 입장·과거 행동 분류 마지막 비교 — 기존 유지
새 합성 본문1개/댓글5개로 기존 지침과 자기 입장 분류 명료화 후보를 각각1회 비교했다. 두 HTTP 모두 성공, 출력 전체 동일. 조건부 찬성·요청 범위·입장 해명은 opinion, 외부 사건·과거 행동은 needs_verification으로 구분했다. 추가 효과가 없어 운영 지침은 변경하지 않았다. [결과](../research/stance-role-b654-2026-12-05/experiment.json). 같은 사례 추가 호출은 하지 않는다. 사용자 요청에 따라 표현상 경미한 차이는 수용하며, 이번 비교 연구를 여기서 마무리한다. 알려진 조건/행위자/코드 표기 국소 오류, Context Guard 연구 단계, 서버 미재시작 상태는 그대로 공개한다. 최신 전체 백엔드 검증은 B652의526개(516통과/10생략), bootJar 성공이다.


### B655: 코드 오기 검증 경로 확인(API0)
CommentReadingContract와 GeminiPerspectiveReader의 실제 반환 경로를 확인했다. 구조/참조 검증 통과가 해설 의미 보존을 증명하지 않는다. [경로·수정 경계](../research/technical-literal-audit-b655-2026-12-05.json)에 특정 문자 금지·관측 오기 치환·모든 원문 코드 반복 강제를 배제했다. 원문 리터럴 참조 복원은 향후 계약 후보이며 구현했다고 주장하지 않는다. 새 호출·운영 코드 수정 없음. 이전 B654는 새 분류 후보의 효과 없음 확인과 결과 보존으로 progress.


### B656: 실제 저장 응답의 업로드·저장·응답 재생 검증(API0)
B655는 코드오기 검증 경로와 수정 경계 확인으로 progress. B642실응답을 테스트fixture로 보존하고 NarrativeApiTest에 원문18개로 구성한 HTML 업로드→파싱→통합분석(mock제공자)→저장→HTTP결과 재생 회귀를 추가했다. 원문ID/내용, readingUnits/sourceBlocks 완전일치, 미검증 상태, 댓글없음/외부fetch미호출 확인. [검증](../research/original-response-roundtrip-b656-2026-12-05.json). 전체527개/517통과/10생략/실패0,bootJar성공. 실제사이트DOM/브라우저/새AI호출은 아니며 저장답변 의미오류가 해결된 것은 아니다. 서버·운영코드불변.


### B657: 최근 실제 의미 오류3건 교육 보완(API0)
B656은 실제응답 HTTP재생 회귀 추가로 progress. 기존63사례를 확인하고 여부의 조건화/행동주체 생략/연산자 문자 변형에 대한 직접 사례가 없는 것을 확인했다. 실제 B642/B645 원문·오답 부분과 검토자 작성 정답·과잉수정 금지 경계를 KO/EN에 추가, 총66사례. 운영한국어/영어연구후보 구분 유지. [검증](../research/observed-failure-lessons-b657-2026-12-05.json):527개/517통과/10생략/실패0,bootJar성공. 모든사례 요청포함/양언어 원문·답 동일성 회귀 통과. 실모델 품질 향상은 아직 측정하지 않았으므로 B642/B645 오류 해결로 집계하지 않는다. 입력 비용 증가 있음. API0/서버미재시작.


### B658: 보완66사례의 새 전이 자료 실호출 — 핵심 보존
B657은 최근실제오답3건 교육보완으로progress. 예시와 다른 공방예약포털 합성6원문을 actual GeminiNarrativeReader로 최대1HTTP검사. [결과](../research/meaning-transfer-b658-2026-12-05/experiment.json). HTTP200/9.733초,입력19398/답420/추론2353. 실제요청에새3사례포함확인. 여부/조건부날짜·신청자vs담당자·!==vs!=와제안방향·불확실성/예시요청·필요조건vs승인 모두수동확인통과. import tool→수입 도구는국소용어메모;사용자완화기준사용가능. 5읽기단위/6원문. 기준선대조없어교육추가효과인과주장안함/범용성보장안함/같은글재호출없음. 운영한국어유지/서버미재시작.


### B659: 새 본문·댓글 통합 확인 — 해설/입장 보존, 공유 예산으로 묶기 미도달
B658은 새자료핵심5기준확인으로progress. 새합성본문4/댓글4를실제OriginalContentAnalysis로최대4HTTP만검사. 본문200/구절200/댓글읽기503→200,총19.443초. [기록](../research/original-final-b659-2026-12-05/experiment.json). 해설요일·시간·표본한계·인력/삭제담당자조건·7일·4주·미결정과댓글4입장/명시이유/한계/인용분리수동확인. 마지막묶기는연구전체공유4회예산소진으로미실행,전체성공주장안함. 운영단계별예산과구별. 동일작업재시작/추가호출없음/운영코드변경없음.


### B660: 통합 연구 예산의 재시도 여유 분리(API0)
B659는해설/댓글읽기보존과예산중단원인확인으로progress. 연구러너작업당1/2/4제약을명시1..8로변경(전체1..30·전체이하유지). original필요정상호출수와추가여유기록/최소미달은호출전거절. 기존계획자동증액·운영정책변경없음. [검증](../research/research-call-budget-b660-2026-12-05.json):530개/520통과/10생략/실패0,bootJar성공. API0/서버불변.


### B661: 저장 댓글 해석의 마지막 묶기 확인
B660은연구예산계산수정으로progress. B659성공단계재호출없이저장댓글해석을PerspectiveClusterReplay로최대1HTTP묶기. 현재CLUSTERING+66예시사용. [결과](../research/saved-opinion-cluster-b661-2026-12-05/experiment.json):200/2.943초/입력18023/답283/추론미보고. 댓글4개정확1회배정·인용일치·이용기회찬성/소음반대/조건부4주시험동의/부서질문찬반유보구분. 길어진제목은경미메모. 사용자완화기준사용가능. 단일original작업성공으로소급하지않음. `output/quality-review/final-review.html`에B659본문과댓글읽기+B661묶기를출처구분해표시. 브라우저렌더미확인,원출력HTMLescape보존.


### B662: 연구 재생의 HTML 코드 참조 보존(API0)
B661은저장해석묶기성공/관점조건보존확인으로progress. 연구용PerspectiveClusterReplay의textInput이context를버려운영B652와달리HTMLcode내부물음표를잘라냄을새회귀실패로재현. context유지로전송구절과운영참조표일치확인. [검증](../research/replay-code-context-b662-2026-12-05.json):531개/521통과/10생략/실패0,bootJar성공. B661은해당메타데이터없는입력으로재실험불필요. API0/운영·서버불변.


### B663: 최신 검증 빌드로 실제 로컬 서버 교체(API0)
B662는연구재생참조불일치수정으로progress. 실제8080서버가12월2일시작구버전임을확인. 진행중분석없음확인/DB비공개백업후SIGTERM정상종료하고최신검증jar로실행했다. [기록](../research/runtime-upgrade-b663-2026-12-05.json). PID70593,jar`/private/tmp/scrollfact-r2-build/backend/libs/backend-0.0.1.jar`,cwd`backend/ScrollFact`. 프로필ID/제공자/모델/hasKey와configured복원확인,키노출/외부AI호출없음. 기존확장reader유지;새original모드는프론트에서선택해야함. 이전항목서버미재시작상태는이항목으로갱신. 비공개백업·서버로그는무시된tmp/runtime-upgrade-b663에있으며커밋금지.


### B664: 과거 중요 오류 마지막 회귀 — 세 오류 미재발
B663은실제서버최신화/계정복원으로progress. 보완66사례현재코드로B642안내와B645공개토론을각1회검사. [기록](../research/final-semantic-regression-b664-2026-12-05/experiment.json). 안내1HTTP200/10.706초,댓글2HTTP200/5.394초작업. 여부vs조건·직원불참/고용주처리·&&/||표기이번실행정확,찬성/반대/조건부제안/작성자추정범위유지. 총3호출,추가튜닝/동일글재호출없음. 교육에사용한사례회귀이며독립평가/재발불가능보장아님. 새로운B658/B659/B661검토와구별. 최신검토HTML에회귀실응답추가.

## 2026-12-10: 요청된 기사 전용 가상 API 시연

- 사용자 요청으로 Whale에 기존 `frontend/dist` ScrollFact를 다시 로드·활성화. 설정의 서버 주소만 기존8080에서 `http://127.0.0.1:8088`로 전환. 프론트 코드·스타일 변경 없음, 기존 계정·키·DB 변경 없음.
- `scripts/demo-api/server.py` + `article.json`: 네이버056/0012310537 기사만 받는 독립 Python 표준라이브러리 HTTP/SSE 서버. 실제 AI 호출 없음. 업로드 XML에서 원문 문단을 추출하고 정확한 인용을 대조한 준비 요약·문맥6카드를 0.8초 대기/청크/약8.4초 완료로 재생. 준비 응답은 헤더·demo 메타·모델명으로 구별. 실행/복귀는 같은 폴더 README.
- 본문 전용: 댓글·이미지·ReplyGuard·외부 리서치 미제공. 댓글은 결과에서 제외, 제외 수는 demo.excludedCommentCount에 기록. no_comments는 시연 결과 범위에 관한 값이며 실제 사이트 댓글 부재 주장이 아님.
- 실제 Whale 기존 프론트에서35문단/6카드 계약 수신, 로딩6초·요약·SSE→최종GET200, 숙박비 카드·27문단 원문이동·밑줄 시각 확인. 실모델 품질/속도 평가가 아님. 마지막 결과 tmp/demo-api/latest-result.json. 서버는 루프백8088에 별도 실행 중. 복귀 시 설정8080 + 실제 백엔드 시작 필요.
- 후속 검증: 준비 응답 단계별 카드 수1→6/완료8.4초/취소/정확인용/요약350자/토큰0 검사 통과. 기존 dist의 누락 main asset 때문에 첫 check:extension 실패 → 소스 변경 없이 npm run build로 복구, check:extension91 통과. lint 통과. Whale 확장 reload→기사 reload→새 분석 시작 재확인.

## 2026-12-10: 시연 API 네이티브 추출·댓글 관점 확장

- 위 본문 전용 시연 범위를 사용자 요청으로 확장했다. 기존 브라우저 댓글 수집과 현재 Java HtmlParser/CommentExtractor를 그대로 사용한다. Python 독자 본문 파서는 제거. NativeExtract.java/native_extract.py가 기존 runtime jar 의존성과 현재 두 파서 소스를 이용하며 운영 소스는 변경하지 않았다.
- 수집 본문36문단/댓글54개/이미지4개. Codex가 직접 읽고 opinions.json에 댓글별 입장·이유·한계를 작성. 큰 관점6개·실제 세부 관점14개, 댓글54개 전부 정확히1회 배정. 의혹·질문·반론·불분명한 반응을 구별. 새 댓글은 pending으로 남기고 retry에서 갱신한다. 초기 설명의 세부15개는 정의 수이며 실제 결과의 빈 묶음 제외14개로 정정.
- 준비 응답의 기존 isOriginalResult 검증 통과, test:feed11개 통과. 프론트·스타일·운영 백엔드 변경 없음. 현재 Python 서버8088은 별도 실행 중. 이미지 픽셀 추론/외부 검증/ReplyGuard 미실행, 네이티브 이미지 위치·캡션만 보존.
- 실제 Whale에서 준비 문맥 결과와 원문 연결 확인. 의견 탭 선택은 바뀌나 내부 문맥 화면이 남는 상태를 관찰. 기사 새로고침 후 빈 화면에서 UI 응답이 멈춰 관점 최종 표시 검증은 미완료. 응답 자체 검증과 브라우저 시각 검증을 구별한다. 시작 시 기존8080 설정에서 한 차례 분석이 실행되어 취소 후8088로 전환했으므로 이 작업 전체의 실모델 호출0으로 주장하지 않는다. 재생 서버는 실모델을 호출하지 않는다.


## 2026-12-10: 기사 전용 AI Research 직접 웹 조사·재생

- 사용자 요청으로 실제 웹 검색/본문 열람 후 `scripts/demo-api/research.json`에19개 구절별 판단·인용·출처·한계 작성. 경북도의회2024-04-30 회의록, 공유누리 세미나실, 인재개발원 숙박·청사안내, 연합뉴스2026-09-30, 매일신문2026-05-13을 사용. 검색 재전재는 독립 검증으로 세지 않음.
- 기존8088 Python 서버에 POST /v1/analyses/{id}/research SSE 추가. sourceId와 quote의 원문 포함+정확한 준비구절 일치 필수. 미조사 구절422, 작업없음404, 본문진행409. 진행2회/약1.2초/최종기존ResearchResult. 실시간 재검색 아님을 진행문구와demo에 표시. 최종 결과 파일에서 마지막 기사 작업을 복구해 이전 분석ID 유지.
- 공식 안내의호텔9만5천원 vs기사14만원은 조건·시점 미확인으로uncertain. 생활관10실·투자/고용 지원기준만 범위한정supported. 지출원장/개별계약/고용점검표/회신원본 미확보를 기사 오류나 비리 확정으로 바꾸지 않음. 픽셀 추론·ReplyGuard는 여전히 미지원.
- 검증:19개 원문구절 대조/3거절사례, 기존 생산 researchClaim으로 실제로컬SSE3건/출처·진행2회·약1.2초·알수없는구절422, research-api4통과. 서버8088 재시작 완료, 프론트·스타일·운영백엔드 변경 없음. Whale 기존 빈화면 이후 최종리서치팝업 시각검증은 미완료.

## 2026-12-10: 근거가 확인된 구절 5개를 초기 분석에 반영

- 사용자가 미확인색 일변도 시연을 보완하도록 요청. 실제 공식자료와 일치한 5개 구절만 supported: 세미나실 최대120석, 호텔2024년9월 개장, 교육생 숙박협약 존재, 생활관10실/이용대상, 투자400억·고용40명 지원구간. 개별 지출/고용점검/선정문서 의혹은 미확인 유지. 공식 MOU 보도자료(2026-02-02)를 추가 열람해 개관과 협약을 확인.
- article.json 문맥카드6→7, 기존카드에 확인된 관련구절 추가. research.json21개(지원5/나머지미확인), server.apply_verified가 원문 정확매칭 후 증거와 출처를 sourceBlocks.checks에 반영. 카드 수 고정6 제거. 기존재생응답은 partial 검증상태이며 기사전체검증완료 아님.
- 기존 original 계약이 외부근거를 전부 거절해 API 클라이언트만 확장: verificationStatus partial은 본문구절에 HTTPS/비어있지않은 인용·이유 필수. 기존not_requested 계약 유지. evidence의 출처제목/유형 선택필드 검증. useResearch는 검증된 sourceBlocks로 기존 팝업상태를 초기화하며 main은 일부 구절 대조 안내로 변경. 레이아웃·색상·스타일 변경 없음. 이전 프론트변경없음 기록과 달리 이번에는 이 데이터처리3파일 변경.
- 검증 lint/build/check:extension91/API75통과. 실8088결과 기존검증기+원문표시함수에서supported5/미확인15/카드7/댓글54 확인. 근거없는supported/미요청상태/HTTP·credential URL/빈인용 거절 회귀 추가. 서버8088재시작, Whale확장새로고침 수행. 기사reload후 브라우저 제어에서 빈본문이 관찰돼 최종 초록 표시 시각검증은 미완료.

## 2026-12-10: 기사 전용 ReplyGuard 준비 시연

- 사용자가 입력 문장까지 정한 ReplyGuard 시연 요청. `scripts/demo-api/REPLYGUARD-DEMO.txt`에60~90초 대본. 대표: “호텔 선정 근거부터 공개해야 한다. 행사 65건 전부 수의계약이었다니.”에서 뒷문장만 삭제,28건계약범위 근거. 보조: 고용기준을 처음부터 한 번도 못채웠다는 문장만 삭제,과거50여명/42명 도설명 근거. 비교: 호텔이용 인정+비교근거공개요구는no_issue. 삭제후2문장도no_issue.
- `reply-guard.json`5개정확초안,`reply_guard.py`는요청SHA256/원문정확인용/UTF16좌표로삭제패치를조립. `server.py`에JSON/stream경로추가,0.4초초기대기+누적draft후result. 원문누락/임의초안/버전불일치/직접요청은422. 전체실모델대체나임의댓글판정이아닌요청된시연이며준비응답메타유지. 운영백엔드변경없음.
- frontend remote/suggest에Prepared demo 제공자표시만추가해Groq로오표시하지않음. 기존위젯스타일/삭제적용/게시흐름변경없음. source값‘준비된 시연’.
- lint/build/check:extension91/ReplyGuard28통과. 실8088→생산readReplyStream+checkedPatches5건검증:삭제제안2/no_issue3,4~5청크/약1초대,원문/요청ID/좌표일치. 대본의네이버댓글등록은하지않음. 최종설치브라우저취소선시각검증은미실행,확장reload→기사reload→분석후시연필요. 로컬시연서버8088재시작완료.

## 2026-12-10: ReplyGuard 시연 지연 조정

- 사용자 요청(3~5초)에 따라 ReplyGuard만 총약4초로 변경. 최초설명1.8초, 나머지2.2초에누적청크, JSON도4초. 본문·리서치 지연과프론트변경없음. 서버8088재시작반영.

## 2026-12-10: ReplyGuard 입력 멈춤 인식·적용 후 재검토

- 한글 IME의 compositionend가 오지 않아 자동검토가 멈추는 경로 수정. 일반 입력650ms, 조합 중1200ms 동안 초안이 그대로이면 검토한다. 다시 입력하면 진행 요청/결과를 취소한다.
- 삭제 적용 후 캐시를 건너뛰고 수정 초안을 새로 검토한다. ‘수정한 답글 다시 확인 중’ 로딩 후 실제 no_issue 결과에만 체크를 표시한다. 준비 API의 약4초 지연이 재검토에도 적용된다. 스타일 변경 없음.
- ReplyGuard28개 회귀(조합 종료 누락·적용 후 재검토 포함), lint/build/check:extension91 통과. 브라우저의 최종 입력/체크 전환 시각 검증은 별도이며 자동화 테스트와 구별한다.


## 2026-12-12: 대댓글 부모 연결 복구

- 원인: 확장 수집기가 부모 정보를 버리고 snapshot에서 모든 댓글을 평평한 형제로 직렬화하여 기존 CommentParentContext/GeminiPerspectiveReader의 부모 문맥이 비었음. readComments가 실제 DOM 소유 부모의 selector를 보존하고 serializeUpload가 중첩 구조로 전달하도록 수정. 인접 댓글·문구 유사도로 부모를 추측하지 않으며 없는 부모/순환/다른 출처는 연결하지 않음.
- ReaderResult에 선택 context.commentParents 계약 추가, 존재하는 댓글 ID·비순환 검증. 관점 화면에 부모 인용+‘부모 댓글 원문’ 이동 버튼, 대댓글 표시 추가. 기존 원문 selector/url 이동 경로 재사용. 운영 Java AI 프롬프트는 이미 부모 문맥을 사용하며 이번 Java 변경 없음.
- 실제 Whale에서 새 확장으로 기사 재수집: 51개 댓글, 부모 관계3개 확인. 신고 대댓글은 재정자립도/중앙정부 지원 댓글의 답글이며 그 문맥으로 비꼼을 해석. 다른2개는 ‘토착비리’ 표현 반응/호텔 지분 질문의 답변. 준비 opinions.json에 정확한 parentText가 일치할 때만 적용되는 해석 추가; 부모가 없거나 바뀌면 이 해석을 재사용하지 않음. 시연 provenance 유지, 실모델 재호출 아님.
- lint/build/check:extension92 통과, API85/feed11/확장실행10 테스트 통과(부모 보존·누락/순환 거절·부모 인용 UI 회귀 포함). 실제 수집 결과3관계/51개 해석 및 부모 누락 시 오적용 차단 별도 검증. 기존8080 유지, 준비8088 PID63498로 재시작하여 해석 반영.
- 설치 Whale에서 수집/서버 결과 완료까지 확인했으나 탭이 9초 진행 표시에서 응답을 멈춰 최종 관점 화면과 부모 링크 클릭의 시각·동작 검증은 미완료. UI 접근/새로고침도 타임아웃. 빌드/SSR 검증을 실제 클릭 성공으로 주장하지 않음.
