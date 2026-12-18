# GM3506 촉감 비교

FeelCompare.uf2는 촉감 전용, PicoCheck.uf2는 기존 왕복 및 통합 점검 복원용이다. USB와 12V를 분리한 뒤 BOOTSEL을 누르고 USB만 연결하면 RPI-RP2에 원하는 UF2 하나를 복사할 수 있다.

본체를 고정하고 회전부를 비운다. Pico가 켜지고 대기하면 드라이버에만 전류 제한이 가능한 12V를 연결한다. 1+3을 2초간 누르고 두 버튼을 놓으면 왕복 없이 8초간 걸림이 작동한다. 초기 정렬 후 노브를 천천히 돌린다. 1번을 눌렀다 놓으면 이전, 3번은 다음, 2번은 정지다. 전환해도 타이머는 연장되지 않는다. 종료 후 같은 모드에서 재시작할 수 있다. 이상 발열이나 과한 진동이 있으면 12V부터 끈다.

|모드|링|설정|
|---|---|---|
|1 ORIGINAL|파랑 3개|기존 0.9V 고정 자기장|
|2 SWING|초록 6개|18Hz 전기각 ±0.20rad|
|3 PULSE|주황 9개|45Hz 진폭 70~100%|
|4 MIX|보라 12개|27Hz 전기각 ±0.16rad 및 54Hz 진폭 74~100%|

변조는 시간 기준으로 정지 중에도 느껴질 수 있다. 센서 없이 실제 위치를 측정하지 않는다. 부팅 시 1번으로 초기화한다. USB HID 버튼 출력은 유지하며 별도 ERM은 사용하지 않는다.

저장소 루트에서 상위 README의 개발 환경으로 실행한다.

```sh
arduino-cli compile -b rp2040:rp2040:rpipico:usbstack=tinyusb firmware/FeelCompare
c++ -std=c++17 firmware/test-feel.cpp -o /tmp/test-feel && /tmp/test-feel
```
