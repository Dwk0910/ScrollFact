#include <Adafruit_NeoPixel.h>
#include <Adafruit_TinyUSB.h>
#include <Adafruit_GC9A01A.h>
#include <SPI.h>
#include <Wire.h>
#include "PulseReader.h"
#include "Ring.h"
#include "Detents.h"
#include <SimpleFOC.h>
#include "hardware/gpio.h"
Adafruit_GC9A01A lcd(&SPI1,12,13,14);
constexpr uint8_t buttons[] = {20, 21, 22};
Adafruit_NeoPixel ring(12, 15, NEO_GRB + NEO_KHZ800);

// Vendor usage page 0xFF00, usage 0x53. Eight input bytes, no report ID.
const uint8_t descriptor[] = {
  0x06,0x00,0xff, 0x09,0x53, 0xa1,0x01, 0x09,0x02,
  0x15,0x00, 0x26,0xff,0x00, 0x75,0x08, 0x95,0x08, 0x81,0x02, 0x09,0x03, 0x91,0x02, 0xc0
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
Angle dialPosition;
bool displayOK,ermOK,feedback=true;
uint16_t position=0;

bool initErm() {
  Wire1.setSDA(6);
  Wire1.setSCL(7);
  Wire1.begin();
  Wire1.setTimeout(2);
  delay(4);
  int status=readReg(0);
  if(status<0 || status>>5!=7 || (status&11) || !writeReg(1,0)) return false;
  delay(3);
  return writeReg(0x0c,0) && writeReg(0x1a,0x36) && writeReg(0x1d,0xa0)
    && writeReg(0x17,120) && writeReg(3,1) && writeReg(4,1) && writeReg(5,0)
    && readReg(0x17)==120 && readReg(0x1d)==0xa0;
}

constexpr int enPin=5;
BLDCDriver3PWM driver(2,3,4);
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

int fault=0;
State state=COUNTDOWN;
dial::Calibration cal;
uint32_t since,switched;
int64_t center=0;

float speed=0;
bool armed=false;
void disableMotor(State next) {
  digitalWrite(enPin,LOW);
  if(fault!=1) driver.disable();
  state=next;
}
void applyField(dial::Vector v) {
  constexpr float d=dial::tau/3;
  driver.setPwm(6+v.volts*cosf(v.phase),6+v.volts*cosf(v.phase-d),6+v.volts*cosf(v.phase+d));
}

// The USB callback only publishes a bounded profile. Calibration is local.
volatile uint32_t receivedAt=0, requested=0;
void receiveProfile(uint8_t id,hid_report_type_t type,const uint8_t *b,uint16_t n) {
  if(id || type!=HID_REPORT_TYPE_OUTPUT || n!=8 || b[0]!=83 || b[1]!=70 ||
     b[2]!=2 || b[3]>3 || b[6]>1 || b[7]) return;
  requested=b[3] | (uint32_t(b[4])<<8) | (uint32_t(b[5])<<16) | (uint32_t(b[6])<<24);
  receivedAt=millis();
}
unsigned stage=0,items=0,steps=24;
bool calibrated=false;
void setup() {
  for(int p=5;p>=2;--p) { pinMode(p,OUTPUT); digitalWrite(p,LOW); }
  for(auto p:buttons) pinMode(p,INPUT_PULLUP);
  Serial.begin(115200);
  pinMode(LED_BUILTIN,OUTPUT);
  hid.setReportCallback(nullptr,receiveProfile);
  hid.begin();
  if(TinyUSBDevice.mounted()) {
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
  displayOK=SPI1.setSCK(10) && SPI1.setTX(11) && SPI1.setRX(NOPIN);
  if(displayOK) {
    lcd.begin(16000000);
    lcd.fillScreen(0x0822);
    lcd.setTextColor(0xffff,0x0822);
    lcd.setTextSize(2);
    lcd.setCursor(60,48); lcd.print("ScrollFact");
  }
  ermOK=initErm();
  if(!reader.begin(16)) state=LOST;
  if(fault) state=ERROR_PWM;
  since=millis();
}


int turn(bool reset) {
  static int64_t anchor=0;
  if(reset || !dialPosition.valid()) { anchor=dialPosition.total*steps; return 0; }
  int64_t x=dialPosition.total*steps;
  int delta=0;
  while(x-anchor>10650) { ++delta; anchor+=16384; }
  while(x-anchor< -10650) { --delta; anchor-=16384; }
  return delta;
}

void draw(uint32_t now) {
  static uint32_t lastScreen=0;
  static char rows[4][20]={},drawn[4][20]={};
  if(now-lastScreen>=40) {
    lastScreen=now;
    const char* states[]={"HANDS OFF","CALIBRATING","DETENT","FREE","RETRY 1+3","NO SIGNAL","PWM FAULT"};
    const char* stages[]={"IDLE","ANALYZING","PARAGRAPH","OPINION"};
    snprintf(rows[0],20,"%-9s%5u",stages[stage],items);
    snprintf(rows[1],20,"%9ld deg ",dialPosition.rotationDeg());
    snprintf(rows[2],20,"%-14s",!dialPosition.valid()?"NO SIGNAL":states[state]);
    if(state==ENGAGED) snprintf(rows[3],20,"%3u   %5.1f DEG",steps,360.0/steps);
    else snprintf(rows[3],20,"%-14s",calibrated?"READY":!ermOK?"ERM ERROR":feedback?"HAPTIC ON":"HAPTIC OFF");
    auto point=ringPoint(dialPosition.total);
    uint32_t color=!dialPosition.valid()?0x010000:stage==3?0x010001:0x000101;
    ring.clear();
    ring.setPixelColor(point.index,color*(16-point.fraction));
    ring.setPixelColor((point.index+1)%12,color*point.fraction);
    ring.show();
  }
  if(!displayOK) return;
  for(int r=0;r<4;r++) for(int i=0;rows[r][i];i++) {
    if(drawn[r][i]==rows[r][i]) continue;
    lcd.setCursor(36+i*12,80+30*r);
    lcd.write(rows[r][i]);
    drawn[r][i]=rows[r][i];
    return;
  }
}

void loop() {
  static uint32_t lastCheck=0,lastSend=0,lastClick=0,lastLog=0,held=0,stamp=0;
  static int64_t prior=0;
  static uint8_t prev=0,oldFlags=255,pending=0;
  static uint16_t sent=0;
  static bool suppress=false,stopPressed=false;
  const State before=state;
  static bool chord=false;
  uint32_t now=millis();
  uint8_t mask=sampleButtons(now);
  bool moving=state==CAL || state==ENGAGED;
  if(moving && now-dialPosition.last>12) disableMotor(LOST);
  dialPosition.timeout(now);
  reader.poll(dialPosition,now);
  if(stamp!=dialPosition.last) {
    float dt=(dialPosition.last-stamp)*0.001f;
    auto diff=dialPosition.total-prior;
    if((state==ENGAGED || state==CAL) && llabs(diff)>320) disableMotor(LOST);
    speed=dt>0.012f?0:speed+(diff*dial::tau/(16384*dt)-speed)*dt/(0.006f+dt);
    stamp=dialPosition.last;
    prior=dialPosition.total;
  }

  if(!digitalRead(21) || (mask&2)) {
    if(!stopPressed && (calibrated || moving || state==COUNTDOWN)) {
      stopPressed=true;
      if(!fault) disableMotor(STOPPED);
      calibrated=false;
    }
    armed=chord=false;
  } else if(digitalRead(21)) stopPressed=false;
  if((mask&2) && !(prev&2) && !stopPressed) feedback=!feedback;
  if(mask==5 || (mask&2)) suppress=true;
  if(!prev && (mask==1 || mask==4)) pending=mask;
  int buttonDelta=0;
  if(!mask) {
    if(!suppress) buttonDelta=pending==1?-1:pending==4?1:0;
    pending=0; suppress=false;
  }
  if(!mask && digitalRead(20) && digitalRead(21) && digitalRead(22)) armed=true;
  if(!fault && !calibrated && state!=CAL && state!=ENGAGED && state!=COUNTDOWN && armed && mask==5 &&
     !digitalRead(20) && !digitalRead(22) && digitalRead(21)) {
    if(!chord) { held=now; chord=true; }
    if(now-held>=1500) { since=now-3000; state=COUNTDOWN; armed=false; }
  } else chord=false;

  if(state==COUNTDOWN && now-since>=5000) {
    if(!dialPosition.valid() || now-dialPosition.last>10) disableMotor(LOST);
    else if(fabsf(speed)>0.4f || mask) disableMotor(RETRY);
    else {
      cal={};
      applyField({0,0});
      delayMicroseconds(100);
      digitalWrite(enPin,HIGH);
      state=CAL;
      since=now;
    }
  }
  if(state==CAL) {
    unsigned t=now-since;
    if(t<900) cal.origin=dialPosition.total;
    if(t<2500) cal.forward=dialPosition.total;
    if(t<4100) applyField(cal.sweep(t));
    else if(!cal.finish(dialPosition.total) || fabsf(speed)>0.4f) disableMotor(RETRY);
    else {
      calibrated=true;
      disableMotor(STOPPED);
      center=dialPosition.total;
      switched=now;
    }
  }

  if(state==LOST || state==ERROR_PWM || state==RETRY) calibrated=false;
  if(calibrated && (!dialPosition.valid() || now-dialPosition.last>12)) {
    calibrated=false; disableMotor(LOST);
  }
  // A stale profile must not become valid again when millis wraps.
  noInterrupts();
  if(uint32_t(millis()-receivedAt)>=1600) requested=0;
  const uint32_t profile=requested;
  interrupts();
  const unsigned newStage=profile&255, newItems=(profile>>8)&65535;
  const bool emphasis=(profile>>24)!=0;
  const bool change=newStage!=stage || newItems!=items;
  stage=newStage; items=newItems;
  bool active=stage>=2 && items>1;
  steps=active?dial::density(stage,items):24;
  if(calibrated && active) {
    if(state!=ENGAGED || change) {
      center=dialPosition.total;
      switched=now;
      applyField({0,0});
      digitalWrite(enPin,HIGH);
      state=ENGAGED;
    }
    applyField(cal.torque(dialPosition.total,center,steps,speed,now-switched,emphasis));
  } else if(state==ENGAGED) disableMotor(STOPPED);
  prev=mask;
  if((state==CAL || state==ENGAGED) && now-lastCheck>=25) {
    lastCheck=now;
    fault=checkPins(true);
    if(fault) { calibrated=false; disableMotor(ERROR_PWM); }
  }
  digitalWrite(LED_BUILTIN,state==ENGAGED || ((state==COUNTDOWN || state==CAL) && now%300<150));

  bool aligning=state==COUNTDOWN || state==CAL || before==CAL || before==COUNTDOWN;
  int delta=turn(change || aligning || before!=state);
  if(!aligning) delta+=buttonDelta;
  position+=delta;
  if(delta && active && feedback && ermOK && now-lastClick>=100) {
    lastClick=now;
    if(readReg(0x0c)==0) ermOK=writeReg(0x0c,1);
  }
  uint8_t flags=(active&&emphasis?32:0) | (state==ENGAGED?8:0) | (calibrated?16:0) | dialPosition.valid() | (ermOK<<1) | (feedback<<2);
  if((sent!=position || flags!=oldFlags || now-lastSend>=250) && hid.ready()) {
    uint8_t report[]={0x53,0x46,2,mask,uint8_t(position),uint8_t(position>>8),flags,uint8_t(steps)};
    if(hid.sendReport(0,report,sizeof(report))) {
      sent=position; oldFlags=flags; lastSend=now;
    }
  }

  draw(now);
  if(Serial && now-lastLog>=1000 && Serial.availableForWrite()>=64) {
    lastLog=now;
    Serial.printf("SF2 s%d en%d ok%d erm%d f%d profile%u n%u count%u\n",state,digitalRead(5),dialPosition.valid(),ermOK,fault,stage,steps,position);
  }
}
