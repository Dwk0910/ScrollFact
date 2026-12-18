#include "Coast.h"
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

coast::Map resistance;
coast::Spin spin;
uint32_t gaps=0,stableSince=0;
bool paused=false;
uint32_t assistSince=0;
bool slowAssist=false;
int64_t launchPos=0;
long coastDeg=0;
uint32_t actualMs=0;
bool powered=false;
bool mapped=false;
State state=STOPPED;
dial::Calibration cal;
uint32_t since,switched;
int64_t center=0;
unsigned mode=coast::INFINITY_WHEEL;
float speed=0;
bool armed=false;
void disableMotor(State next) {
  digitalWrite(enPin,LOW);
  if(fault!=1) driver.disable();
  powered=false;
  spin.reset(next==ERROR_PWM?"PWM FAULT":next==STOPPED?"STOP":"SIGNAL GAP"); slowAssist=false;
  state=next;
}
void applyField(dial::Vector v) {
  constexpr float d=dial::tau/3;
  driver.setPwm(6+v.volts*cosf(v.phase),6+v.volts*cosf(v.phase-d),6+v.volts*cosf(v.phase+d));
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
    lcd.setCursor(72,38); lcd.print("SPIN V3");
  }
  if(!reader.begin(16)) state=LOST;
  if(fault) state=ERROR_PWM;
  if(!digitalRead(21)) disableMotor(STOPPED);
  since=millis();
}

// 갱신할 문자를 한 번에 하나씩 전송해 모터 제어가 화면 갱신을 기다리지 않게 한다.
void screen(uint32_t now) {
  static char target[4][16]={},drawn[4][16]={};
  static uint32_t refresh=0;
  static int key=-1;
  const int k=state*8+mode;
  if(key!=k || now-refresh>=60) {
    const char* names[]={"HANDS OFF","ALIGN","ACTIVE","HOLD 1+3","RETRY 1+3","NO SIGNAL","PWM FAULT"};
    const char* modes[]={"RAW","COG","GLD","FLY"};
    const char* sub[]={"FREE    ","COGGING ","FRICTION","INERTIA "};
    const char* status=names[state];
    if(state==CAL && now-since>=4100) status=now-since<11100?"MAP FWD":"MAP REV";
    if(state==ENGAGED && mode>=coast::COG && !mapped) status="NO MAP";
    if(state==ENGAGED && mode==coast::INFINITY_WHEEL && mapped)
      status=spin.phase==coast::Spin::COAST?"COAST":spin.phase==coast::Spin::TRACK?"FLICK":spin.slow!=0?"GLIDE":spin.reason;
    if(state==ENGAGED && paused) status="WAIT STILL";
    if(state==LOST && dialPosition.valid()) status="RETRY 1+3";
    if(mode>=4) {
      snprintf(target[0],16,"%s",modes[mode-4]);
      snprintf(target[1],16,"%s",sub[mode-4]);
    } else {
    snprintf(target[0],16,"%3d",dial::counts[mode]);
    snprintf(target[1],16,"%4.1f DEG",360.0/dial::counts[mode]);
    }
    if(state==ENGAGED && mode==7 && spin.launches) {
      if(spin.phase==coast::Spin::COAST || (now/1800)%2==0)
        snprintf(target[2],16,"LAST %4u ms",unsigned(actualMs));
      else snprintf(target[2],16,"%8ld deg",coastDeg);
    }
    else if(dialPosition.valid()) snprintf(target[2],16,"%8ld deg",dialPosition.rotationDeg());
    else snprintf(target[2],16,"      -- deg");
    snprintf(target[3],16,"%-12s",status);
    if(key!=k) {
      const uint32_t c[]={0x00060c,0x000b04,0x0e0500,0x09000b,0x050505,0x090800,0x000909,0x0c0005};
      ring.clear();
      ring.fill(state==ENGAGED?c[mode]:state>=RETRY?0x0b0000:0x040404,0,mode<4?3*(mode+1):12);
      ring.show();
      key=k;
    }
    refresh=now;
  }
  if(!spiOK) return;
  const int y[]={66,116,145,178};
  for(int row=0;row<4;row++) {
    int size=row==0?5:2;
    int n=strlen(target[row]);
    for(int i=0;i<n;i++) if(drawn[row][i]!=target[row][i]) {
      lcd.setTextSize(size);
      lcd.setCursor(120+(2*i-n)*3*size,y[row]);
      lcd.write(target[row][i]);
      drawn[row][i]=target[row][i];
      return;
    }
  }
}

void loop() {
  static uint32_t lastCheck=0,lastHid=0,lastLog=0,held=0,stamp=0;
  static int64_t prior=0;
  static uint8_t sent=255,prev=0;
  static bool chord=false;
  static uint32_t lastUs=0, activeUs=0, prevLoop=0;
  uint32_t us=micros();
  if(powered && state==ENGAGED && mode==7 && spin.phase==coast::Spin::COAST) {
    activeUs+=us-prevLoop;
    actualMs=activeUs/1000;
  }
  prevLoop=us;
  uint32_t now=millis();
  uint8_t mask=sampleButtons(now);
  bool fresh=false;
  uint32_t dt=0;
  float instant=0;
  uint32_t gap=now-dialPosition.last;
  if((state==CAL || state==ENGAGED) && gap>12 && !paused) {
    ++gaps;
    disableMotor(state==CAL?RETRY:ENGAGED);
    paused=true;
    stableSince=now;
  }
  if((state==CAL || state==ENGAGED) && gap>100) disableMotor(LOST);
  dialPosition.timeout(now);
  reader.poll(dialPosition,now);
  if(stamp!=dialPosition.last) {
    dt=dialPosition.last-stamp;
    auto diff=dialPosition.total-prior;
    // 1ms 단위 반올림에 의한 속도 오차를 줄인다.
    uint32_t sampleUs=us-lastUs;
    lastUs=us;
    instant=(dt>12 || !sampleUs)?0:diff*dial::tau*1000000/(16384.0f*sampleUs);
    fresh=dt<=12;
    speed=fresh?speed+(instant-speed)*sampleUs/(6000.0f+sampleUs):0;
    stamp=dialPosition.last;
    prior=dialPosition.total;
  }
  if(paused && state==ENGAGED) {
    if(gap>6 || fabsf(speed)>0.6f || !dialPosition.valid()) stableSince=now;
    if(now-stableSince>160) {
      paused=false;
      switched=now;
      center=dialPosition.total;
    }
  }
  if(!fault && (!digitalRead(21) || (mask&2))) {
    disableMotor(STOPPED);
    armed=chord=false;
  }
  if(!mask && digitalRead(20) && digitalRead(21) && digitalRead(22)) armed=true;
  if(!fault && state!=CAL && state!=ENGAGED && state!=COUNTDOWN && armed && mask==5 &&
     !digitalRead(20) && !digitalRead(22) && digitalRead(21)) {
    if(!chord) { held=now; chord=true; }
    if(now-held>=1500) { mode=coast::INFINITY_WHEEL; since=now-3000; state=COUNTDOWN; armed=false; }
  } else chord=false;

  if(state==COUNTDOWN && now-since>=5000) {
    if(!dialPosition.valid() || now-dialPosition.last>10) disableMotor(LOST);
    else if(fabsf(speed)>0.4f || mask) disableMotor(RETRY);
    else {
      paused=false;
      cal={};
      mapped=false;
      memset(resistance.sum,0,sizeof(resistance.sum));
      memset(resistance.samples,0,sizeof(resistance.samples));
      resistance.coverage=0;
      resistance.drag=0;
      applyField({0,0});
      delayMicroseconds(100);
      digitalWrite(enPin,HIGH);
      powered=true;
      state=CAL;
      since=now;
    }
  }
  if(state==CAL) {
    unsigned t=now-since;
    if(t<900) cal.origin=dialPosition.total;
    if(t<2500) cal.forward=dialPosition.total;
    if(t<4100) applyField(cal.sweep(t));
    else {
      const uint32_t u=t-4100;
      if(!cal.sign && (!cal.finish(dialPosition.total) || fabsf(speed)>0.4f)) {
        disableMotor(RETRY);
      } else if(u<coast::Map::end) {
        if(fresh && !resistance.record(u,dialPosition.total,cal)) disableMotor(RETRY);
        else applyField({coast::Map::phase(u),0.9f});
      } else {
        disableMotor(ENGAGED);
        if(llabs(dialPosition.total-cal.zero)>140 || fabsf(speed)>0.5f) disableMotor(RETRY);
        else {
          mapped=resistance.finish(cal.sign);
          center=dialPosition.total;
          switched=now;
          fresh=false;
        }
      }
    }
  }
  if(state==ENGAGED) {
    if(mask!=prev && !prev && (mask==1 || mask==4) && fabsf(speed)<1.0f) {
      mode=(mode+(mask==1?7:1))%8;
      center=dialPosition.total;
      switched=now;
      spin.reset(); slowAssist=false;
      fresh=false;
    }
    dial::Vector v={0,0};
    bool drive=false;
    if(paused || now-dialPosition.last>5) {
      if(paused || mode!=coast::INFINITY_WHEEL) spin.reset();
      slowAssist=false;
    } else if(mode<4) {
      drive=true;
      v=cal.torque(dialPosition.total,center,mode,speed,now-switched);
    } else {
      float q=0;
      if(mode==coast::INFINITY_WHEEL && mapped) {
        if(fresh) {
          auto n=spin.launches;
          bool coasting=spin.phase==coast::Spin::COAST;
          spin.update(speed,instant,now,dt);
          if(n!=spin.launches) {
            launchPos=dialPosition.total;
            coastDeg=0;
            activeUs=actualMs=0;
          } else if(coasting) coastDeg=lround((dialPosition.total-launchPos)*360.0/16384);
        }
        q=spin.torque(resistance,dialPosition.total,speed);
      } else if(mode>=coast::COG && mapped) {
        float absW=fabsf(speed);
        if(absW<0.25f) slowAssist=false;
        if(!slowAssist && absW>0.8f) { slowAssist=true; assistSince=now; }
        if(slowAssist && absW>0.6f && absW<6 && now-assistSince<1200) {
          q=resistance.lookup(dialPosition.total);
          if(mode==coast::GLIDE) q+=copysignf(0.054f*absW+resistance.drag*0.65f,speed);
          q=coast::clamp(q,0.38f);
        }
      }
      drive=fabsf(q)>0.002f;
      v={coast::electrical(dialPosition.total,cal)+dial::tau/4,cal.sign*q};
    }
    if(drive) {
      applyField(v);
      if(!powered) {
        delayMicroseconds(50);
        digitalWrite(enPin,HIGH);
        powered=true;
        lastCheck=now;
      }
    } else if(powered) {
      digitalWrite(enPin,LOW);
      driver.disable();
      powered=false;
    }
  }
  prev=mask;
  if(powered && now-lastCheck>=25) {
    lastCheck=now;
    fault=checkPins(true);
    if(fault) disableMotor(ERROR_PWM);
  }
  digitalWrite(LED_BUILTIN,(state==ENGAGED && powered) || ((state==COUNTDOWN || state==CAL) && now%300<150));
  if(hid.ready() && (sent!=mask || now-lastHid>=250) && hid.sendReport(0,&mask,1)) {
    sent=mask;
    lastHid=now;
  }
  screen(now);
  static unsigned line=0;
  if(now-lastLog>=200 && Serial && Serial.availableForWrite()>=60) {
    lastLog=now;
    if(++line%2==0) {
      Serial.printf("V3 %s %ums %lddeg %d/%d dt%u\n",spin.reason,unsigned(actualMs),coastDeg,
        int(spin.endSpeed*10),int(spin.endTarget*10),unsigned(spin.elapsed));
    } else Serial.printf("S%d E%d M%u C%d V%d T%d K%u A%u L%u G%u J%u P%u\n",int(state),powered,mode,
      resistance.coverage,int(speed*10),int(spin.target*10),unsigned(spin.launches),
      unsigned(spin.driveMs),unsigned(spin.lastRun),unsigned(gaps),dialPosition.jumps,dialPosition.bad);
  }
}
