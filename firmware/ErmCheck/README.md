# 3V 코인형 ERM 단독 시험

기존 배선에서 12V는 분리하고 USB만 연결한다. GP2~5는 LOW로 유지한다. DRV2605L VIN은 Pico 3V3, 공통 GND, SDA GP6, SCL GP7, 모터는 OUT+/OUT-에 연결한다. 전원을 모두 끈 뒤 배선을 바꾼다.

부팅 시 0x5A 상태 및 장치 ID를 검사하고 3V ERM용 개루프에서 Buzz 47번을 한 번 요청한다. 전압 제한 레지스터는 120으로 설정한다. 1번은 Strong Click, 2번은 Buzz, 3번은 Double Click이다. 각 버튼은 놓았다 다시 누른다.

- 초록색 PLAYED는 내장 시퀀서가 시작과 종료를 보고했다는 뜻이다. 실제 진동은 손으로 확인한다.
- 빨간색 NO ACK는 주소 무응답, BUS LOW는 통신선 LOW, CHECK ID는 예상과 다른 칩, GO ERROR는 설정이나 재생 확인 실패다.
- USB 시리얼 115200의 pull은 GP6/7에 내부 풀다운을 걸었을 때의 입력값이다. bus는 I2C 유휴 상태다. alt는 첫 번째 다른 주소, reg는 상태 레지스터의 십진수 값이다. pull만으로 전원 유무를 단정할 수 없다.

[TI DRV2605L 데이터시트](https://www.ti.com/lit/ds/symlink/drv2605l.pdf) 8.6 및 11장 참조. 상위 README의 개발 환경을 사용한다.

```sh
arduino-cli compile -b rp2040:rp2040:rpipico:usbstack=tinyusb firmware/ErmCheck
```
