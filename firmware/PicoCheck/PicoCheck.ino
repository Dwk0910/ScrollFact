#include <Wire.h>
#include <Adafruit_NeoPixel.h>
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

int fault=0, drv=-1;
bool spiOK=false, active=false, enabled=false;
uint32_t startMs, checkedAt, checks=0, scanStart;
uint8_t seen=0;
const char *result="IDLE";
int shown=-1;

// DRV2605L, ERM open-loop, 0x17=120 (약 2.55V). 내장 효과 47 한 번만 재생.
bool writeReg(uint8_t reg,uint8_t value) {
  Wire1.beginTransmission(0x5a);
  Wire1.write(reg);
  Wire1.write(value);
  return Wire1.endTransmission()==0;
}
int readReg(uint8_t reg) {
  Wire1.beginTransmission(0x5a);
  Wire1.write(reg);
  if (Wire1.endTransmission(false) || Wire1.requestFrom(0x5a,1)!=1) return -1;
  return Wire1.read();
}
int buzz=-1;
void testErm() {
  buzz=0;
  if (drv<0 || (drv>>5)!=7 || (drv&0x0b)) return;
  if (!writeReg(1,0)) return;
  delay(3);
  bool ok=writeReg(0x0c,0) && writeReg(0x1a,0x36) && writeReg(0x1d,0xa0)
    && writeReg(0x17,120) && writeReg(3,1) && writeReg(4,47) && writeReg(5,0)
    && readReg(0x17)==120 && readReg(0x1d)==0xa0 && writeReg(0x0c,1);
  if (ok) {
    delay(5);
    int go=readReg(0x0c);
    bool started=go==1;
    for (int n=0;n<50 && go==1;n++) { delay(5); go=readReg(0x0c); }
    drv=readReg(0);
    ok=started && go==0 && drv>=0 && (drv>>5)==7 && !(drv&0xb);
  }
  bool stopped=writeReg(0x0c,0);
  bool standby=writeReg(1,0x40);
  buzz=ok && stopped && standby;
}
int ack=0, other=0, levels=0;
void scan() {
  delay(30);
  levels=gpio_get(6)*10+gpio_get(7);
  other=0;
  Wire1.beginTransmission(0x5a);
  ack=Wire1.endTransmission()==0;
  drv=readReg(0);
  if (drv<0 && levels==11) {
    for (int address=8;address<120;address++) {
      Wire1.beginTransmission(address);
      if (!Wire1.endTransmission()) {
        if (address==0x5a) ack=1;
        else if (!other) other=address;
      }
    }
    delay(20);
    drv=readReg(0);
  }
  testErm();
  scanStart=millis();
  shown=-1;
}
const char* haptic() {
  if (drv<0) return levels!=11?"BUS LOW":ack?"READ ?":"NO ACK";
  if ((drv>>5)!=7) return "ID ?";
  return (drv&0x0b)?"FAULT":buzz?"BUZZ OK":"BUZZ ?";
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
  Wire1.setSDA(6);
  Wire1.setSCL(7);
  Wire1.begin();
  Wire1.setTimeout(25);
  Wire1.setClock(50000);
  spiOK=SPI1.setSCK(10) && SPI1.setTX(11) && SPI1.setRX(NOPIN);
  if (spiOK) lcd.begin(8000000);
  scan();
}

void finish(const char* reason) {
  digitalWrite(enPin,LOW);
  driver.disable();
  active=enabled=false;
  result=reason;
  shown=-1;
}
void runMotor(uint32_t now) {
  if (!digitalRead(21)) { finish("STOP"); return; }
  auto out=profile::at(now-startMs+15000);
  if (out.step==profile::DONE) { finish("DONE"); return; }
  if (out.step==profile::REST) {
    if (enabled) { digitalWrite(enPin,LOW); driver.disable(); enabled=false; }
    return;
  }
  const float a=out.angle,v=out.magnitude,d=2*profile::pi/3;
  driver.setPwm(profile::phase(a,v),profile::phase(a-d,v),profile::phase(a+d,v));
  if (!enabled) {
    delayMicroseconds(100);
    digitalWrite(enPin,HIGH);
    enabled=true;
    checkedAt=now-20;
  }
  if (now-checkedAt>=20) {
    checkedAt=now;
    fault=checkPins(true);
    if (fault) { finish("FAULT"); return; }
    ++checks;
  }
}

void displayState(int state,uint8_t mask) {
  const uint16_t colors[]={0xffff,0xf800,0x07e0,0x001f};
  if (state<4) {
    if (spiOK) lcd.fillScreen(colors[state]);
    uint32_t rgb[]={0x030303,0x080000,0x000800,0x000008};
    ring.fill(rgb[state]);
  } else {
    ring.clear();
    for (int i=0;i<3;i++) if (mask&(1<<i)) ring.fill(0x000907,i*4,4);
    if (active) ring.fill(0x090300);
    if (spiOK) {
      if (shown<5) lcd.fillScreen(0x0822);
      lcd.setTextSize(2);
      lcd.setTextColor(0xffff,0x0822);
      lcd.setCursor(54,46); lcd.print("PICO CHECK");
      lcd.setCursor(32,83); lcd.printf("DRV %-7s",haptic());
      lcd.setCursor(32,111); lcd.printf("BTN %d  %d  %d",mask&1,(mask>>1)&1,(mask>>2)&1);
      lcd.setCursor(32,139); lcd.printf("PWM %d %-7s",fault,active?labels[state-10]:result);
      lcd.setCursor(54,170); lcd.printf("SEEN %d%d%d",seen&1,(seen>>1)&1,(seen>>2)&1);
    }
  }
  ring.show();
  shown=state;
}
void loop() {
  static uint8_t sent=255, drawn=255, lastMask=255;
  static uint32_t lastHid=0,lastLog=0,chord=0;
  static bool armed=false, holding=false;
  const uint32_t now=millis();
  const uint8_t mask=sampleButtons(now);
  seen|=mask;
  bool wasActive=active;
  if (active) runMotor(now);
  if (!active && !mask && digitalRead(20) && digitalRead(21) && digitalRead(22)) armed=true;
  if (!active && armed && mask==5 && !digitalRead(20) && digitalRead(21) && !digitalRead(22)) {
    if (!holding) { chord=now; holding=true; }
    if (now-chord>=2000) {
      armed=holding=false;
      if (!fault) {
        active=true;
        startMs=now;
        checks=0;
        runMotor(now);
      }
    }
  } else holding=false;
  if (!wasActive && !active && mask==2 && lastMask!=2 && now-scanStart>1000) { scan(); lastMask=mask; return; }
  lastMask=mask;
  if (hid.ready() && (sent!=mask || now-lastHid>=250) && hid.sendReport(0,&mask,1)) {
    sent=mask;
    lastHid=now;
  }
  int state=active?10+int(profile::at(now-startMs+15000).step):
    (now-scanStart<4800?int((now-scanStart)/1200):5);
  digitalWrite(LED_BUILTIN,active || now%1000<100);
  if (shown!=state || (drawn!=mask && !active)) {
    displayState(state,mask);
    drawn=mask;
  }
  if (!active && now-lastLog>=750 && Serial && Serial.availableForWrite()>=60) {
    lastLog=now;
    Serial.printf("I2C SDA/SCL=%02d ACK5A=%d other=0x%02X\n",levels,ack,other);
    Serial.printf("SPI%d DRV%d ERM%d B%d S%d PWM%d EN%d %s N%u\n",spiOK,drv,buzz,mask,seen,fault,digitalRead(enPin),result,unsigned(checks));
  }
}
