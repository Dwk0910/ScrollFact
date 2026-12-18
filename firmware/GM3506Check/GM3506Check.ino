#include <Adafruit_TinyUSB.h>
#include <Adafruit_GC9A01A.h>
#include <SPI.h>
#include <SimpleFOC.h>
#include "hardware/gpio.h"
#include "Profile.h"

constexpr int enPin=5;
BLDCDriver3PWM driver(2,3,4);
Adafruit_GC9A01A lcd(&SPI1,12,13,14);
const char* labels[]={"WAIT","ALIGN","FWD","PAUSE","REV","REST","DETENT","DONE"};
uint32_t startMs, checkedAt, samples[8]={};
int shown=-1, fault=0;
bool enabled=false, finished=false;

// GP2~4 입력 패드에서 HIGH와 LOW를 모두 관측. GP5는 허용된 상태인지 확인.
int checkPins(bool expectEnable) {
  uint32_t high=0, low=0;
  const uint32_t start=micros();
  do {
    const uint32_t pins=gpio_get_all();
    if (bool(pins & (1u<<enPin)) != expectEnable) return 5;
    high |= pins;
    low |= ~pins;
  } while (micros()-start < 180);
  for (int pin=2; pin<=4; ++pin)
    if (!(high & low & (1u<<pin))) return pin;
  return 0;
}

void stopOutput() {
  digitalWrite(enPin,LOW);
  enabled=false;
  driver.disable();
}

void setup() {
  pinMode(enPin,OUTPUT);
  digitalWrite(enPin,LOW);
  pinMode(LED_BUILTIN,OUTPUT);
  Serial.begin(115200);
  driver.voltage_power_supply=12;
  driver.pwm_frequency=24000;
  if (!driver.init()) fault=1;
  else {
    driver.setPwm(6,6,6);
    delay(2);
    fault=checkPins(false);
    stopOutput();
  }
  SPI1.setSCK(10);
  SPI1.setTX(11);
  SPI1.setRX(NOPIN);
  lcd.begin(16000000);
  lcd.fillScreen(0);
  lcd.setTextSize(2);
  lcd.setTextColor(0xffff,0);
  lcd.setCursor(54,60);
  lcd.print("GM3506 V2");
  startMs=millis();
}

void loop() {
  const uint32_t now=millis();
  auto out=profile::at(now-startMs);
  if (fault || finished || out.step==profile::DONE) {
    finished=true;
    out=profile::at(33000);
  }
  bool drive=out.step!=profile::WAIT && out.step!=profile::REST && !finished;
  if (!drive && enabled) stopOutput();
  if (drive) {
    const float a=out.angle, v=out.magnitude;
    constexpr float delta=2*profile::pi/3;
    driver.setPwm(profile::phase(a,v),profile::phase(a-delta,v),profile::phase(a+delta,v));
    if (!enabled) {
      delayMicroseconds(100);
      digitalWrite(enPin,HIGH);
      enabled=true;
      checkedAt=now-20;
    }
    if (now-checkedAt>=20) {
      checkedAt=now;
      fault=checkPins(true);
      if (fault) { stopOutput(); return; }
      ++samples[out.step];
    }
  }
  digitalWrite(LED_BUILTIN,drive && (out.step!=profile::DETENT || now%200<100));
  static uint32_t last=0;
  if (shown==out.step && (now-last<500)) return;
  last=now;
  shown=out.step;
  lcd.setCursor(48,110);
  lcd.printf("%-8s %2u ",fault?"FAULT":labels[shown],fault?unsigned(fault):
             (finished?0u:unsigned((profile::ends[shown]-(now-startMs)+999)/1000)));
  lcd.setCursor(48,150);
  lcd.print(drive?"EN ON      ":"EN OFF     ");
  if (!drive && Serial && Serial.availableForWrite()>=60)
    Serial.printf("V2 %s EN=%d err=%d checks=%u/%u/%u/%u/%u\n",labels[shown],digitalRead(enPin),fault,
      unsigned(samples[1]),unsigned(samples[2]),unsigned(samples[3]),unsigned(samples[4]),unsigned(samples[6]));
}
