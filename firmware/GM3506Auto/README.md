# GM3506 자동 왕복 및 자기 걸림 시험

이 빌드는 USB 연결이나 리셋 때마다 자동으로 한 번 실행한다. 버튼, HID, LED 링, LRA는 사용하지 않는다. USB 시리얼은 115200이다.

모터 본체를 단단히 고정하고, 회전부에 달린 부하와 걸릴 수 있는 물건을 치운다. 12V를 끈 상태에서 USB를 연결한다. LCD의 WAIT 15초 안에 전류 제한이 가능한 12V 전원을 드라이버에만 켠다. 정지하려면 드라이버 12V를 차단한다. USB를 빼거나 재부팅하기 전에 12V부터 끈다.

| 시작 후 | 화면 | 동작 |
|---|---|---|
| 0~15초 | WAIT | EN LOW |
| 15~16초 | FWD | 목표 +2rad/s |
| 16~18초 | PAUSE | 출력 해제 |
| 18~19초 | REV | 목표 -2rad/s |
| 19~21초 | REST | 출력 해제 |
| 21~29초 | DETENT | 고정 자기장, 내장 LED 빠른 점멸 |
| 29초 이후 | DONE | EN LOW 유지 |

자동 회전 중에는 손을 떼고, DETENT 단계에서 초기 정렬이 끝나면 고정된 노브를 천천히 돌려 본다. 떨림이나 과열이 있으면 12V를 끈다. 전원 인가 상태에서 배선을 바꾸지 않는다.

[iPower GM3506 사양](https://iflight-rc.eu/en-gr/products/ipower-gm3506-gimbal-motor)의 11극쌍 가정. 개루프 회전 전압 한도 0.6V. 200ms에 걸쳐 출력을 올린다. 걸림은 A상 6.4V, B·C상 5.8V의 평균 전압을 명령해 고정 자기장을 만든다. 이론상 한 바퀴에 11개 안정 위치이며 각도나 토크를 측정하지 않는다. 실제 전류 제한 기능이 없고, 전원 유무도 감지하지 않는다. DONE 로그의 ms 값은 제어 단계별 실행 시간이다.

상위 README의 빌드 환경에서 저장소 루트 기준으로 실행한다.

```sh
arduino-cli compile -b rp2040:rp2040:rpipico:usbstack=tinyusb firmware/GM3506Auto
c++ -std=c++17 firmware/test-sequence.cpp -o /tmp/test-sequence && /tmp/test-sequence
```
