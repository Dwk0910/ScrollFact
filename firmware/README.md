# ScrollFact Pico 입력 테스트

대상은 Raspberry Pi Pico 기본형(RP2040, 플래시 2MB)이다. 다른 RP2040 보드는 핀 배치와 플래시 구성을 먼저 확인한다.

1. 처음에는 12V 어댑터를 분리한다. BOOTSEL을 누른 채 데이터 USB로 PC에 연결하고 RPI-RP2 드라이브가 나타나면 버튼을 놓는다.
2. 기존 펌웨어가 교체된다. ScrollFactPico-RP2040.uf2를 드라이브에 복사하면 자동 재시작한다.
3. GP20·21·22 버튼 반대편을 GND에 연결한다. 각 버튼을 누르면 LCD 번호와 링의 LED 4개가 함께 켜진다. LCD의 ACK는 주소 응답만 뜻한다.
4. 이 폴더에서 아래 명령을 실행하고 Chrome 또는 Edge로 [입력 확인](http://127.0.0.1:8765/hid-test.html)을 연다. Pico 연결을 누르고 해당 보드를 선택한다. 종료는 Ctrl+C.

```sh
python3 -m http.server 8765 --bind 127.0.0.1
```

USB HID 사용 페이지 0xFF00, 용도 1, 보고서 ID 없음. 1바이트의 하위 비트 0·1·2가 각각 GP20·21·22이며 누르면 1이다. 20ms 안정화 후 변경 시 전송하고 250ms마다 상태를 다시 보낸다. 예를 들어 1번과 3번은 0b101이다. 반복 보고를 새 클릭으로 세지 않는다. ScrollFact 확장 기능 연결은 별도 작업이다.

## 배선과 구동 범위

- SPI1 SCK GP10, TX GP11, DC GP12, CS GP13, RST GP14. RX 미사용. GC9A01A 전원은 3V3.
- GP15에서 WS2812B 12개 DI로 연결한다. VBUS 5V 링에는 3.3V 신호를 5V로 변환하는 74AHCT125 등을 권장한다. LED 색상 출력을 낮췄지만 USB 총전류를 측정하거나 제한하는 기능은 없다.
- Wire1 SDA GP6, SCL GP7. DRV2605L VIN은 3V3. LRA 모델과 정격·최대 구동 전압 확인 전까지 진동 재생은 구현하지 않았다.
- 모두 공통 GND. 12V 양극은 SimpleFOC Mini 전원 단자에만 연결한다. GP2·3·4가 IN1·2·3이고 GP5가 EN이다. 리셋 중에도 EN이 LOW로 유지되는지 확인한다.
- 기본 UF2는 EN을 LOW로 유지한다. BLDC 극쌍 수, 상저항, 허용 전류를 확인하고 전류 제한 전원을 준비한 뒤에만 소스의 polePairs와 testVoltage를 설정해 다시 빌드한다. 코드 상한 1V가 모터의 안전 전압을 보장하지 않는다. 전류 피드백이 없다. 설정 후 버튼을 모두 놓았다가 1+3을 함께 누르면 목표 2rad/s로 최대 300ms 개루프 시험한다. 버튼을 놓으면 중단된다. 실제 회전각, 속도, 손으로 돌린 방향은 측정하지 않는다.

## 다시 빌드하기

Arduino IDE 추가 보드 관리자 URL에 https://github.com/earlephilhower/arduino-pico/releases/download/global/package_rp2040_index.json 을 등록한다. Earle Philhower Arduino-Pico 6.5.0을 설치하고 Raspberry Pi Pico와 USB Stack → Adafruit TinyUSB를 선택한다. 라이브러리 관리자에서 Adafruit BusIO 1.17.4, Adafruit GFX Library 2.0.1, Adafruit GC9A01A 1.2.0, Adafruit NeoPixel 1.16.0, Simple FOC 2.4.0을 설치한다. ScrollFactPico/ScrollFactPico.ino를 연다.

같은 환경에서 CLI로 빌드할 수도 있다.

```sh
arduino-cli compile --fqbn rp2040:rp2040:rpipico:usbstack=tinyusb --export-binaries ScrollFactPico
```

[Arduino-Pico I2C](https://arduino-pico.readthedocs.io/en/latest/wire.html) · [SimpleFOC 개루프](https://docs.simplefoc.com/velocity_openloop) · [NeoPixel 배선](https://learn.adafruit.com/adafruit-neopixel-uberguide/best-practices) · [DRV2605L](https://www.ti.com/product/DRV2605L)
