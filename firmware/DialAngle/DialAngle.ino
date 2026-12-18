#include <Adafruit_NeoPixel.h>
#include <Adafruit_TinyUSB.h>
#include <Adafruit_GC9A01A.h>
#include <SPI.h>
#include <SimpleFOC.h>
#include "hardware/gpio.h"
#include "PulseReader.h"

constexpr int enPin=5;
BLDCDriver3PWM driver(2,3,4);
Adafruit_GC9A01A lcd(&SPI1,12,13,14);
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

constexpr uint8_t buttons[] = {20, 21, 22};
Adafruit_NeoPixel ring(12, 15, NEO_GRB + NEO_KHZ800);

// Vendor usage page 0xFF00, usage 1. One input byte, no report ID.
const uint8_t descriptor[] = {
  0x06,0x00,0xff, 0x09,0x01, 0xa1,0x01, 0x09,0x02,
  0x15,0x00, 0x25,0x07, 0x75,0x08, 0x95,0x01, 0x81,0x02, 0xc0
};
Adafruit_USBD_HID hid(descriptor, sizeof(descriptor), HID_ITF_PROTOCOL_NONE, 4, false);


uint8_t sampleButtons(uint32_t now) {
  static uint32_t changed[3] = {};
  static uint8_t raw = 0, stable = 0;
  for (uint8_t i = 0; i < 3; ++i) {
    bool pressed = digitalRead(buttons[i]) == LOW;
    if (pressed != bitRead(raw, i)) {
      bitWrite(raw, i, pressed);
      changed[i] = now;
    }
    if (now - changed[i] >= 20) bitWrite(stable, i, pressed);
  }
  return stable;
}

int fault=0;
bool spiOK=false;
PulseReader reader;
Angle dialPosition;
bool running=false,readerOK=false;
uint32_t started=0;
bool rampDone=false;
void stopMotor() {
  digitalWrite(enPin,LOW);
  if (fault!=1) driver.disable();
  running=false;
}
void startMotor() {
  if (fault || running || !digitalRead(21)) return;
  driver.setPwm(6,6,6);
  delayMicroseconds(100);
  digitalWrite(enPin,HIGH);
  running=true;
  started=millis();
  rampDone=false;
}

void setup() {
  pinMode(enPin,OUTPUT);
  digitalWrite(enPin,LOW);
  pinMode(LED_BUILTIN,OUTPUT);
  for (auto p:buttons) pinMode(p,INPUT_PULLUP);
  Serial.begin(115200);
  hid.begin();
  if (TinyUSBDevice.mounted()) {
    TinyUSBDevice.detach();
    delay(10);
    TinyUSBDevice.attach();
  }
  driver.voltage_power_supply=12;
  driver.pwm_frequency=24000;
  if (!driver.init()) fault=1;
  else {
    driver.setPwm(6,6,6);
    delay(2);
    fault=checkPins(false);
    driver.disable();
  }
  ring.begin();
  ring.clear();
  ring.show();
  spiOK=SPI1.setSCK(10) && SPI1.setTX(11) && SPI1.setRX(NOPIN);
  if (spiOK) {
    lcd.begin(16000000);
    lcd.fillScreen(0x0822);
    lcd.setTextColor(0xffff,0x0822);
    lcd.setTextSize(2);
    lcd.setCursor(72,42); lcd.print("ROTATION");
    lcd.setCursor(78,145); lcd.print("DEGREES");
  }
  readerOK=reader.begin(16);
  startMotor();
}

void draw() {
  static long previous=0;
  static int old=-1;
  long deg=dialPosition.rotationDeg();
  int state=(dialPosition.valid()?1:0)+(running?2:0)+fault*4;
  if(old==state && previous==deg) return;
  if(old!=state) {
    ring.clear();
    ring.fill(fault?0x0a0000:running?0x00060c:0x030303,0,3);
    ring.show();
  }
  if(spiOK) {
    char line[20]="--";
    if(dialPosition.valid()) snprintf(line,sizeof(line),"%ld",deg);
    int size=min(5,204/int(strlen(line)*6));
    lcd.fillRect(18,87,204,44,0x0822);
    lcd.setTextSize(size);
    lcd.setCursor(120-3*size*int(strlen(line)),109-4*size);
    lcd.print(line);
    lcd.setTextSize(2);
    lcd.setCursor(48,178);
    lcd.printf("%-12s",fault?"PWM FAULT":!dialPosition.valid()?"NO SIGNAL":running?"DETENT ON":"DETENT OFF");
  }
  old=state;
  previous=deg;
}
void loop() {
  static uint32_t lastCheck=0,lastHid=0,lastDraw=0,lastLog=0;
  static uint8_t sent=255,prev=0;
  uint32_t now=millis();
  uint8_t mask=sampleButtons(now);
  dialPosition.timeout(now);
  reader.poll(dialPosition,now);
  if (!digitalRead(21) || (mask&2)) {
    if (running) stopMotor();
  } else if (mask==4 && prev==0) startMotor();
  if (mask==1 && prev==0) dialPosition.total=0;
  prev=mask;
  now=millis();
  if (running) {
    if(!rampDone) {
      float u=strength(now-started);
      driver.setPwm(6+u,6-u/2,6-u/2);
      rampDone=now-started>=400;
    }
    if (now-lastCheck>=20) {
      lastCheck=now;
      fault=checkPins(true);
      if(fault) stopMotor();
    }
  }
  digitalWrite(LED_BUILTIN,running);
  if(hid.ready() && (sent!=mask || now-lastHid>=250) && hid.sendReport(0,&mask,1)) {
    sent=mask;
    lastHid=now;
  }
  if (now-lastDraw>=70) { lastDraw=now; draw(); }
  if (now-lastLog>=400 && Serial && Serial.availableForWrite()>=60) {
    lastLog=now;
    Serial.printf("DIAL EN%d F%d PIO%d OK%d raw%d deg%ld\n",digitalRead(enPin),fault,readerOK,dialPosition.valid(),dialPosition.previous,dialPosition.rotationDeg());
  }
}
