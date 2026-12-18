# GM3506 모터 단독 시험

기존 ScrollFactPico와 별개인 시험용 빌드. [iPower GM3506](https://iflight-rc.eu/en-gr/products/ipower-gm3506-gimbal-motor)의 22극을 기준으로 11극쌍을 사용한다. 실제 모터의 세부 버전은 미확인이다. [개루프 전압 제어](https://docs.simplefoc.com/velocity_openloop)이며 실측 전류와 위치 피드백은 없다.

1. 12V를 분리하고 모터 본체를 고정한다. 회전부에 부하를 달지 않고 손과 케이블을 치운다. GP2~4는 IN1~3, GP5는 EN, GND는 공통이다. 12V 양극은 드라이버에만 연결한다.
2. USB로 Pico를 켠다. 내장 LED가 초당 한 번 짧게 켜지면 펌웨어 초기화 성공이다. LCD는 고정 안내 화면이다. 이 상태에서 1번 또는 3번을 누르면 LED가 최대 1초 켜진다. LED는 제어 명령만 표시한다.
3. 버튼을 모두 놓고 전류 제한이 가능한 12V 전원을 드라이버에 연결한다. 1번(GP20)을 짧게 누르고 놓는다. 회전이 멎은 뒤 3번(GP22)을 시험한다. 두 방향은 상 배선에 따라 바뀐다. 2번(GP21) 또는 동시 입력은 출력 해제다. 관성으로 더 움직일 수 있다.
4. 방향 버튼 80ms 유지 후 200ms 동안 목표 ±2rad/s, 전압 한도 0.6V까지 올린다. 최대 1초 후 EN을 내린다. 다음 시험 전 모든 버튼을 250ms 이상 놓는다. 초기 정렬에서 튈 수 있다. 떨기만 하거나 발열하면 12V부터 분리한다. USB 분리나 재부팅 전에도 12V부터 끈다.
5. USB 시리얼 115200에서 정지 시 init=1 EN=0 buttons=0 ready=1 확인. HID 입력 비트는 기존과 동일하나 모터 시험판은 원시 버튼 값을 보낸다. 링과 햅틱은 사용하지 않는다.

빌드 환경은 상위 README와 같다. 저장소 루트에서 실행한다.

```sh
arduino-cli compile -b rp2040:rp2040:rpipico:usbstack=tinyusb firmware/GM3506Test
c++ -std=c++17 firmware/test-jog.cpp -o /tmp/test-jog && /tmp/test-jog
```
