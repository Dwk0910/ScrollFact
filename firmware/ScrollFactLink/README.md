# ScrollFactLink

RP2040 Pico용 USB 다이얼이다. USB만 사용한다. GP2~5 출력은 LOW로 유지하며 BLDC 보정이나 구동은 하지 않는다. GP16 각도 센서, SPI1 LCD, GP15 LED 링, GP6·7 Wire1의 DRV2605L과 3V ERM을 사용한다. 기존 실험판은 각 폴더에 보존한다.

## 연결

1. frontend에서 npm run build를 실행한 뒤 Chrome 또는 Whale의 확장 관리에서 frontend/dist를 로드하거나 기존 확장을 새로고침한다. 기존 기사 탭도 새로고침한다.
2. ScrollFact 설정에서 **Pico 다이얼 → Pico 연결**을 누르고 장치 선택창에서 Pico를 허용한다.
3. 연결 탭을 열어 두고 기사 탭으로 돌아간다. 설정을 닫고 분석을 완료한 뒤 문맥 분석에서 문단을, 의견 분석에서 각 의견을 이동한다. 현재 선택한 관점 필터를 적용한다.
4. 회전 방향이 반대라면 연결 탭의 반전 옵션을 켠다. USB를 다시 꽂은 뒤에는 다시 연결한다.

한 바퀴는 24칸이다. 1번은 이전, 2번은 진동 전환, 3번은 다음이다. 진동은 로컬 입력에 대한 피드백으로 최대 100ms에 한 번 발생한다. LCD는 각도와 센서·진동 상태를 표시한다. 연결 탭의 이동 합계는 연결 이후의 순입력이며 화면 이동 성공 횟수와 다를 수 있다.

## 빌드 및 전송 형식

Arduino-Pico 6.5.0과 Adafruit TinyUSB, NeoPixel, GC9A01A, GFX를 사용한다. 저장소 루트에서 실행한다.

```sh
arduino-cli compile -b rp2040:rp2040:rpipico:usbstack=tinyusb --export-binaries firmware/ScrollFactLink
```

WebHID VID/PID 239a/cafe, usage page ff00, usage 53(16진수). 보고서 ID 없이 8바이트를 보낸다. 순서대로 SF, 버전 1, 버튼 비트, 16비트 누적 칸 수(리틀 엔디언), 상태 비트(센서·ERM·진동 설정), 회전당 칸 수다. 변화가 없어도 250ms마다 전송한다. 연결 직후 첫 보고서는 기준값으로만 사용한다.
