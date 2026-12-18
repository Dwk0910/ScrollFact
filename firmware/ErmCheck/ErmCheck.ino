#include <Adafruit_TinyUSB.h>
#include <Wire.h>
#include <SPI.h>
#include <Adafruit_GC9A01A.h>
#include <Adafruit_NeoPixel.h>
Adafruit_GC9A01A lcd(&SPI1,12,13,14);
Adafruit_NeoPixel ring(12,15,NEO_GRB+NEO_KHZ800);
bool displayOK=false;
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
int buzz=-1, drv=-1;
void testErm(int effect) {
  buzz=0;
  if (drv<0 || (drv>>5)!=7 || (drv&0x0b)) return;
  if (!writeReg(1,0)) return;
  delay(3);
  bool ok=writeReg(0x0c,0) && writeReg(0x1a,0x36) && writeReg(0x1d,0xa0)
    && writeReg(0x17,120) && writeReg(3,1) && writeReg(4,effect) && writeReg(5,0)
    && readReg(0x17)==120 && readReg(0x1d)==0xa0 && writeReg(0x0c,1);
  if (ok) {
    delay(5);
    int go=readReg(0x0c);
    bool started=go==1;
    for (int n=0;n<100 && go==1;n++) { delay(5); go=readReg(0x0c); }
    drv=readReg(0);
    ok=started && go==0 && drv>=0 && (drv>>5)==7 && !(drv&0xb);
  }
  bool stopped=writeReg(0x0c,0);
  bool standby=writeReg(1,0x40);
  buzz=ok && stopped && standby;
}
int pulls,levels,ack,other;
int effect=0, attempts=0;
const char* statusText() {
  if(levels!=11) return "BUS LOW";
  if(!ack) return "NO ACK";
  if(drv<0) return "READ ERR";
  if((drv>>5)!=7) return "CHECK ID";
  if(drv&0x0b) return "DRV FAULT";
  return buzz<0?"READY":buzz?"PLAYED":"GO ERROR";
}

void showStatus() {
  bool ok=drv>=0 && (drv>>5)==7 && !(drv&0xb) && buzz!=0;
  ring.fill(ok?0x000600:0x080000);
  ring.show();
  if(!displayOK) return;
  lcd.setCursor(60,51); lcd.print("DRV2605L");
  lcd.setCursor(48,92); lcd.printf("%-12s",statusText());
  lcd.setCursor(43,127); lcd.printf("0x5A  FX %2d ",effect);
  lcd.setCursor(48,160); lcd.printf("SDA/SCL %02d",levels);
}
void probe() {
  levels=digitalRead(6)*10+digitalRead(7);
  ack=0; drv=-1; other=0;
  if(levels!=11) return;
  Wire1.beginTransmission(0x5a);
  ack=Wire1.endTransmission()==0;
  drv=readReg(0);
  if(drv>=0) ack=1;
  if(!ack) {
    for(int i=8;i<120;i++) {
      Wire1.beginTransmission(i);
      if(!Wire1.endTransmission()) { other=i; break; }
    }
  }
}
void play(int id) {
  effect=id;
  ++attempts;
  probe();
  digitalWrite(LED_BUILTIN,HIGH);
  if(ack) testErm(id);
  else buzz=-1;
  digitalWrite(LED_BUILTIN,LOW);
  showStatus();
}
void setup() {
  for(int pin=5;pin>=2;pin--) { pinMode(pin,OUTPUT); digitalWrite(pin,LOW); }
  for(int pin=20;pin<=22;pin++) pinMode(pin,INPUT_PULLUP);
  pinMode(LED_BUILTIN,OUTPUT);
  Serial.begin(115200);
  ring.begin();
  ring.clear();
  ring.show();
  displayOK=SPI1.setSCK(10) && SPI1.setTX(11) && SPI1.setRX(NOPIN);
  if(displayOK) {
    lcd.begin(8000000);
    lcd.fillScreen(0x0822);
    lcd.setTextSize(2);
    lcd.setTextColor(0xffff,0x0822);
  }
  // 내부 풀다운을 잠시 걸어 외부 풀업 유무를 간접 확인한다.
  pinMode(6,INPUT_PULLDOWN);
  pinMode(7,INPUT_PULLDOWN);
  delay(3);
  pulls=digitalRead(6)*10+digitalRead(7);
  Wire1.setSDA(6);
  Wire1.setSCL(7);
  Wire1.begin();
  Wire1.setClock(50000);
  Wire1.setTimeout(20);
  delay(100);
  play(47);
}
void loop() {
  static unsigned last=0,changed=0,scan=0;
  static int prev=0;
  static bool ready=false;
  unsigned now=millis();
  int mask=!digitalRead(20)+2*!digitalRead(21)+4*!digitalRead(22);
  if(mask!=prev) {prev=mask;changed=now;}
  if(now-changed>=30) {
    if(!mask) ready=true;
    else if(ready) {
      ready=false;
      if(mask==1 || mask==2 || mask==4) play(mask==1?1:mask==2?47:10);
    }
  }
  if(!ack && now-scan>=2000) {scan=now;probe();showStatus();}
  if(Serial && now-last>=700 && Serial.availableForWrite()>=60) {
    last=now;
    Serial.printf("ERM %s pull%02d bus%02d ack%d alt%02X reg%d fx%d n%d\n",
        statusText(),pulls,levels,ack,other,drv,effect,attempts);
  }
}
