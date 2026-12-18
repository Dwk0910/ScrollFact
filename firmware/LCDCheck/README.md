# GC9A01 단독 시험

12V를 분리하고 USB로만 시험한다. GP5 EN과 GP2~4는 LOW. 내장 LED를 켰다 끄며 흰색·빨강·초록·파랑 바탕에 GC9A01과 색 이름을 반복 표시한다. GP10 SCK, GP11 MOSI, GP12 DC, GP13 CS, GP14 RST를 소프트웨어 SPI로 사용한다. 별도 BL은 제어하지 않는다.

115200 USB 시리얼 pinFault는 초기화 직전 Pico의 각 출력 핀을 LOW와 HIGH로 바꿔 입력 패드에서 읽은 불일치 비트다. 0이어도 LCD 전원·배선·백라이트·표시 여부는 알 수 없다.

저장소 루트에서 상위 README와 동일한 환경으로 빌드한다.

```sh
arduino-cli compile -b rp2040:rp2040:rpipico:usbstack=tinyusb firmware/LCDCheck
```
