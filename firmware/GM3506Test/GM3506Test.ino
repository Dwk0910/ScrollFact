// Raspberry Pi Pico, Arduino-Pico 6.5.0, TinyUSB, Simple FOC 2.4.0
#include <Adafruit_TinyUSB.h>
#include <Adafruit_GC9A01A.h>
#include <SPI.h>
#include <SimpleFOC.h>
#include "Jog.h"

constexpr int en = 5;
constexpr float limitV = 0.6f;
BLDCDriver3PWM driver(2, 3, 4);
BLDCMotor motor(11);
Adafruit_GC9A01A lcd(&SPI1, 12, 13, 14);
Jog jog;
bool initialized = false;
const uint8_t descriptor[] = {
  0x06,0x00,0xff, 0x09,0x01, 0xa1,0x01, 0x09,0x02,
  0x15,0x00, 0x25,0x07, 0x75,0x08, 0x95,0x01, 0x81,0x02, 0xc0
};
Adafruit_USBD_HID hid(descriptor, sizeof(descriptor), HID_ITF_PROTOCOL_NONE, 4, false);

bool setupMotor() {
  driver.voltage_power_supply = 12;
  if (!driver.init()) return false;
  motor.linkDriver(&driver);
  motor.controller = MotionControlType::velocity_openloop;
  motor.voltage_limit = limitV;
  motor.velocity_limit = 2;
  if (!motor.init()) return false;
  motor.disable();
  return true;
}

void setup() {
  pinMode(en, OUTPUT);
  digitalWrite(en, LOW);
  pinMode(LED_BUILTIN, OUTPUT);
  for (int i = 20; i <= 22; ++i) pinMode(i, INPUT_PULLUP);
  Serial.begin(115200);
  hid.begin();
  if (TinyUSBDevice.mounted()) {
    TinyUSBDevice.detach();
    delay(10);
    TinyUSBDevice.attach();
  }
  initialized = setupMotor();
  SPI1.setSCK(10);
  SPI1.setTX(11);
  SPI1.setRX(NOPIN);
  lcd.begin(16000000);
  lcd.fillScreen(0);
  lcd.setTextColor(0xffff);
  lcd.setTextSize(3);
  lcd.setCursor(66, 52);
  lcd.print("GM3506");
  lcd.setTextSize(2);
  lcd.setCursor(36, 96);
  lcd.print("1 +  2 OFF  3 -");
  lcd.setCursor(48, 132);
  lcd.print(initialized ? "HOLD MAX 1s" : "INIT FAILED");
  lcd.setCursor(60, 166);
  lcd.print("0.6V  11PP");
}

void loop() {
  uint32_t now = millis();
  uint8_t mask = !digitalRead(20) | (!digitalRead(21) << 1) | (!digitalRead(22) << 2);
  uint8_t previous = jog.active;
  if (initialized) jog.update(mask, now);
  if (previous && !jog.active) {
    digitalWrite(en, LOW);
    motor.disable();
  }
  if (jog.active) {
    if (!previous) motor.enable();
    float ramp = min(1.0f, float(now - jog.since) / 200.0f);
    motor.voltage_limit = limitV * ramp;
    motor.move((jog.active == 1 ? 2.0f : -2.0f) * ramp);
    motor.loopFOC();
    if (!previous) digitalWrite(en, HIGH);
  }
  digitalWrite(LED_BUILTIN, jog.active || (initialized && now % 1000 < 60));
  static uint32_t last = 0;
  static uint8_t sent = 255;
  if (hid.ready() && (sent != mask || now - last >= 250) && hid.sendReport(0,&mask,1)) {
    sent = mask;
    last = now;
  }
  // USB 진단은 구동이 끝난 뒤에만 출력한다.
  static uint32_t statusAt = 0;
  if (!jog.active && now - statusAt >= 500 && Serial && Serial.availableForWrite() >= 48) {
    statusAt = now;
    Serial.printf("GM3506 init=%d EN=%d buttons=%u ready=%d\n",
                  initialized, digitalRead(en), unsigned(mask), jog.ready);
  }
}
