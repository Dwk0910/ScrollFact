#include <Adafruit_NeoPixel.h>
#include <Adafruit_TinyUSB.h>
#include <Adafruit_GC9A01A.h>
#include <SPI.h>
#include <Wire.h>
#include "PulseReader.h"
Adafruit_GC9A01A lcd(&SPI1,12,13,14);
constexpr uint8_t buttons[] = {20, 21, 22};
Adafruit_NeoPixel ring(12, 15, NEO_GRB + NEO_KHZ800);

// Vendor usage page 0xFF00, usage 0x53. Eight input bytes, no report ID.
const uint8_t descriptor[] = {
  0x06,0x00,0xff, 0x09,0x53, 0xa1,0x01, 0x09,0x02,
  0x15,0x00, 0x26,0xff,0x00, 0x75,0x08, 0x95,0x08, 0x81,0x02, 0xc0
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
PulseReader reader;
Angle angle;
bool displayOK,ermOK,feedback=true;
uint16_t position=0;

bool initErm() {
  Wire1.setSDA(6);
  Wire1.setSCL(7);
  Wire1.begin();
  delay(4);
  int status=readReg(0);
  if(status<0 || status>>5!=7 || (status&11) || !writeReg(1,0)) return false;
  delay(3);
  return writeReg(0x0c,0) && writeReg(0x1a,0x36) && writeReg(0x1d,0xa0)
    && writeReg(0x17,120) && writeReg(3,1) && writeReg(4,1) && writeReg(5,0)
    && readReg(0x17)==120 && readReg(0x1d)==0xa0;
}

void setup() {
  for(int p=5;p>=2;--p) { pinMode(p,OUTPUT); digitalWrite(p,LOW); }
  for(auto p:buttons) pinMode(p,INPUT_PULLUP);
  Serial.begin(115200);
  hid.begin();
  if(TinyUSBDevice.mounted()) {
    TinyUSBDevice.detach();
    delay(10);
    TinyUSBDevice.attach();
  }
  ring.begin();
  displayOK=SPI1.setSCK(10) && SPI1.setTX(11) && SPI1.setRX(NOPIN);
  if(displayOK) {
    lcd.begin(16000000);
    lcd.fillScreen(0x0822);
    lcd.setTextColor(0xffff,0x0822);
    lcd.setTextSize(2);
    lcd.setCursor(60,48); lcd.print("ScrollFact");
  }
  ermOK=initErm();
  reader.begin(16);
}

int turn() {
  static bool tracking=false;
  static int64_t center=0;
  // 24 steps per turn, hysteresis on both sides of each boundary.
  int64_t x=angle.total*24;
  if(!angle.valid()) { tracking=false; return 0; }
  if(!tracking) { tracking=true; center=x; }
  int steps=0;
  while(x-center>10650) { ++steps; center+=16384; }
  while(x-center< -10650) { --steps; center-=16384; }
  return steps;
}

void loop() {
  static uint32_t lastSend=0,lastClick=0,lastScreen=0,lastLog=0;
  static uint8_t prev=0,oldFlags=255;
  static uint16_t sent=0;
  uint32_t now=millis();
  angle.timeout(now);
  reader.poll(angle,now);
  int delta=turn();
  uint8_t mask=sampleButtons(now);
  uint8_t pressed=mask&~prev;
  prev=mask;
  if(pressed==2) feedback=!feedback;
  if(pressed==1) --delta;
  if(pressed==4) ++delta;
  position+=delta;
  if(delta && feedback && ermOK && now-lastClick>=100) {
    lastClick=now;
    if(readReg(0x0c)==0) ermOK=writeReg(0x0c,1);
  }
  uint8_t flags=angle.valid() | (ermOK<<1) | (feedback<<2);
  if((sent!=position || flags!=oldFlags || now-lastSend>=250) && hid.ready()) {
    uint8_t report[]={0x53,0x46,1,mask,uint8_t(position),uint8_t(position>>8),flags,24};
    if(hid.sendReport(0,report,sizeof(report))) {
      sent=position; oldFlags=flags; lastSend=now;
    }
  }
  if(now-lastScreen>=80) {
    lastScreen=now;
    ring.clear();
    ring.setPixelColor((position%24)/2,angle.valid()?0x000a08:0x0a0000);
    ring.show();
    if(displayOK) {
      lcd.setCursor(36,96); lcd.printf("%9ld deg  ",angle.rotationDeg());
      lcd.setCursor(48,134); lcd.print(angle.valid()?" DIAL READY ":" NO SIGNAL  ");
      lcd.setCursor(60,166); lcd.print(!ermOK?" ERM ERROR":feedback?" HAPTIC ON":"HAPTIC OFF");
    }
  }
  if(Serial && now-lastLog>=1000) {
    lastLog=now;
    Serial.printf("SF1 sensor=%d erm=%d hid=%d count=%u deg=%ld\n",angle.valid(),ermOK,hid.ready(),position,angle.rotationDeg());
  }
}
