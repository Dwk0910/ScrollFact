#include <Adafruit_NeoPixel.h>
#include <Adafruit_TinyUSB.h>
#include <Adafruit_GC9A01A.h>
#include <SPI.h>
#include <SimpleFOC.h>
#include "hardware/gpio.h"
#include "Feel.h"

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
feel::Control control;
const char* names[]={"ORIGINAL","SWING","PULSE","MIX"};
const uint32_t colors[]={0x00060c,0x000b04,0x0e0500,0x09000b};
uint32_t checks=0;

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
    lcd.setCursor(54,48); lcd.print("GM3506 TEST");
    lcd.setCursor(43,174); lcd.print("1 <  STOP  > 3");
  }
}

void displayMode(uint32_t now) {
  static int last=-1;
  int seconds=control.running ? 8-(now-control.start)/1000 : 0;
  int key=control.mode*10+seconds+fault*100;
  if (last==key) return;
  if (last/10!=key/10 || last<0) {
    ring.clear();
    ring.fill(colors[control.mode],0,3*(control.mode+1));
    ring.show();
    if (spiOK) {
      lcd.setCursor(32,93);
      lcd.printf("%u / %-8s",control.mode+1,names[control.mode]);
    }
  }
  if (spiOK) {
    lcd.setCursor(42,132);
    if (fault) lcd.printf("PWM ERROR %d  ",fault);
    else if (control.running) lcd.printf("ACTIVE    %ds ",seconds);
    else lcd.print("HOLD 1+3  2s ");
  }
  last=key;
}
void loop() {
  static uint32_t lastCheck=0,lastLog=0,lastHid=0;
  static uint8_t sent=255;
  const uint32_t now=millis();
  const uint8_t raw=(~gpio_get_all()>>20)&7;
  const uint8_t mask=sampleButtons(now);
  bool was=control.running;
  if (!fault) control.update(mask,raw,now);
  if (control.running) {
    auto f=feel::field(control,now);
    constexpr float d=feel::tau/3;
    driver.setPwm(6+f.voltage*cosf(f.angle),6+f.voltage*cosf(f.angle-d),6+f.voltage*cosf(f.angle+d));
    if (!was) {
      delayMicroseconds(100);
      digitalWrite(enPin,HIGH);
      checks=0;
      lastCheck=now-20;
    }
    if (now-lastCheck>=20) {
      lastCheck=now;
      fault=checkPins(true);
      ++checks;
      if (fault) control.stop();
    }
  }
  if ((was || fault) && !control.running) {
    digitalWrite(enPin,LOW);
    if (fault!=1) driver.disable();
  }
  digitalWrite(LED_BUILTIN,control.running || now%1000<70);
  displayMode(now);
  if (hid.ready() && (mask!=sent || now-lastHid>=250) && hid.sendReport(0,&mask,1)) {
    sent=mask;
    lastHid=now;
  }
  if (!control.running && Serial && now-lastLog>=500 && Serial.availableForWrite()>=60) {
    lastLog=now;
    Serial.printf("FEEL mode=%u SPI=%d EN=%d fault=%d checks=%u B=%u\n",control.mode+1,
      spiOK,digitalRead(enPin),fault,unsigned(checks),unsigned(mask));
  }
}
