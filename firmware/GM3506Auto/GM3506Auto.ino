// Raspberry Pi Pico, Arduino-Pico 6.5.0, TinyUSB, Simple FOC 2.4.0
#include <Adafruit_TinyUSB.h>
#include <Adafruit_GC9A01A.h>
#include <SPI.h>
#include <SimpleFOC.h>
#include "Sequence.h"

constexpr int en = 5;
constexpr float limitV = 0.6f;
BLDCDriver3PWM driver(2, 3, 4);
BLDCMotor motor(11);
Adafruit_GC9A01A lcd(&SPI1, 12, 13, 14);
Sequence seq;
bool initialized = false;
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
  Serial.begin(115200);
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
  lcd.setCursor(48, 96);
  lcd.print("AUTO + - HOLD");
  lcd.setCursor(60, 166);
  lcd.print("12V  11PP ");
  seq.since = millis();
}

void loop() {
  const uint32_t now = millis();
  const auto before = seq.phase;
  const uint32_t previousStart = seq.since;
  if (initialized) seq.update(now);
  const int direction = seq.direction();
  const bool hold = seq.phase == Sequence::DETENT;
  static uint32_t durations[3] = {};
  static uint32_t last = 0;
  static const char* names[] = {"WAIT", "FWD", "PAUSE", "REV", "REST", "DETENT", "DONE"};
  if (before != seq.phase) {
    digitalWrite(en, LOW);
    motor.disable();
    if (before == Sequence::FORWARD) durations[0] = now - previousStart;
    if (before == Sequence::REVERSE) durations[1] = now - previousStart;
    if (before == Sequence::DETENT) durations[2] = now - previousStart;
    lcd.setCursor(48, 130);
    lcd.setTextColor(0xffff,0);
    lcd.printf("%-10s",names[seq.phase]);
    if (direction || hold) motor.enable();
    seq.since = millis();
    last = seq.since;
  }
  const uint32_t elapsed = millis() - seq.since;
  if (direction || hold) {
    const float ramp = min(1.0f, float(elapsed)/200.0f);
    if (hold) {
      // 고정된 전기각. 12V 기준 평균 상전압 차이는 최대 0.6V.
      const float u = 0.4f * ramp;
      driver.setPwm(6 + u, 6 - u/2, 6 - u/2);
    } else {
      motor.voltage_limit = limitV * ramp;
      motor.move(direction * 2.0f * ramp);
      motor.loopFOC();
    }
    if (before != seq.phase) digitalWrite(en, HIGH);
    digitalWrite(LED_BUILTIN, !hold || elapsed % 200 < 100);
    return;
  }
  digitalWrite(LED_BUILTIN, initialized && seq.phase != Sequence::DONE && elapsed % 500 < 80);
  if (millis() - last < 250) return;
  last = millis();
  const char* state = initialized ? names[seq.phase] : "ERROR";
  unsigned seconds = initialized && seq.phase != Sequence::DONE ?
    ((seq.phase == Sequence::WAIT ? 15000u : 2000u) - min(elapsed,seq.phase == Sequence::WAIT ? 15000u : 2000u) + 999) / 1000 : 0;
  lcd.setCursor(48, 130);
  lcd.setTextColor(0xffff,0);
  lcd.printf("%-6s %2us ",state,seconds);
  if (Serial && Serial.availableForWrite() >= 56)
    Serial.printf("GM3506 %s %us EN=%d ms=%lu/%lu/%lu\n",state,seconds,digitalRead(en),
                  (unsigned long)durations[0],(unsigned long)durations[1],(unsigned long)durations[2]);
}
