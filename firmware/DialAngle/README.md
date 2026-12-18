# DialAngle

GM3506 + SimpleFOC Mini의 기존 ORIGINAL 고정 자기장을 사용한다. 부팅 후 400ms 동안 진폭을 0.9V까지 올리고 유지한다. 모터를 고정하고 손을 뗀 상태에서 USB를 연결한 뒤 드라이버의 12V를 켠다. 처음에는 정렬로 축이 움직일 수 있다. 온도·전류 센서가 없어 장시간 발열은 감지할 수 없다. 과열이나 이상 시 12V를 끄고 USB나 배선 변경 전에도 12V부터 끈다.

- 센서 검정 GND, 빨강 3V3, 흰색 GP16(물리 핀 21). [AS5048A PWM 형식](https://doc.platan.ru/pdf/datasheets/ams/AS5048.pdf) 가정. 3.3V 신호만 사용한다.
- LCD의 DEGREES는 처음 유효한 위치부터 누적한 부호 있는 순회전량이다. 한 방향으로 두 바퀴면 720 또는 -720, 원위치로 되돌리면 0이다. 센서 방향은 장착에 따라 달라진다. 신호가 100ms 넘게 없으면 --, NO SIGNAL을 표시하고 복구하면 다시 0을 잡는다.
- 1번 영점, 2번 걸림 끄기, 3번 다시 켜기. 부팅 중 2번을 누르고 있으면 출력이 꺼진 채 시작한다. 2번으로 출력을 끈 상태에서도 각도는 읽는다. USB HID는 기존 버튼 규격 유지. 시리얼 115200에서 OK1은 유효한 PWM 검출, EN1은 드라이버 활성화, F0은 출력 핀 검사 통과다.
- USB만 연결하고 손으로 축을 돌려 숫자를 확인한다. 한 바퀴 돌린 뒤 약 360도 변화하는지 확인하고 1번으로 영점을 다시 잡는다.

기존 Arduino-Pico 6.5.0 및 상위 README의 라이브러리로 저장소 루트에서 실행한다. pulse.pio.h는 pulse.pio를 pioasm으로 변환한 파일이다.

```sh
arduino-cli compile -b rp2040:rp2040:rpipico:usbstack=tinyusb firmware/DialAngle
c++ -std=c++17 firmware/test-angle.cpp -o /tmp/test-angle && /tmp/test-angle
```
