# GM3506 V2 신호 진단

USB 연결·리셋마다 한 번 자동 실행한다. USB만으로 먼저 진단한다. 모터 시험은 본체를 고정하고 회전부를 비운 뒤, 12V가 분리된 상태에서 USB를 다시 꽂고 WAIT 중에 드라이버의 전류 제한 12V 전원을 켠다. 멈추려면 12V부터 끈다. 버튼과 HID는 사용하지 않는다.

- WAIT 15초 → ALIGN 1초 → FWD 3초 → PAUSE 1초(위치 유지) → REV 3초 → REST 2초(출력 해제) → DETENT 8초 → DONE.
- [iPower GM3506](https://iflight-rc.eu/en-gr/products/ipower-gm3506-gimbal-motor) 11극쌍 기준 목표는 90도 왕복이다. 3상 정현파 진폭 1.2V, 고정 자기장 0.9V. 센서 없는 개루프로 전류 제어나 각도 측정은 하지 않는다. DETENT의 이론상 안정 위치는 약 32.7도 간격이며 무한 반복되는 클릭 효과는 없다.
- FAULT 1은 PWM 초기화 실패, 2~4는 해당 GPIO의 HIGH/LOW 관측 실패, 5는 EN 불일치. 오류 시 출력 해제. USB 시리얼 115200의 checks는 정렬·정방향·유지·역방향·걸림 단계별 검사 횟수다. 20ms마다 약 180µs 동안 Pico 입력 패드를 읽는다. 배선 반대편이나 모터의 전압과 전류는 알 수 없다.
- 무반응이면 전원을 모두 끄고 [Mini v1 핀 표기](https://docs.simplefoc.com/mini_v1_connect_hardware) 기준으로 GP2/3/4/5와 IN1/2/3/EN, 공통 GND를 대조한다. v1.0과 v1.1은 헤더 순서가 다르다.

상위 README의 빌드 환경에서 저장소 루트 기준으로 실행한다.

```sh
arduino-cli compile -b rp2040:rp2040:rpipico:usbstack=tinyusb firmware/GM3506Check
c++ -std=c++17 firmware/test-profile.cpp -o /tmp/test-profile && /tmp/test-profile
```
