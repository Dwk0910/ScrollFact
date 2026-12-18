// Raspberry Pi Pico, GC9A01. 별도 BL 핀은 배선 확인 전까지 구동하지 않는다.
#include <Adafruit_TinyUSB.h>
#include <Adafruit_GC9A01A.h>
#include <hardware/gpio.h>

// 소프트웨어 SPI 순서: CS, DC, MOSI, SCK, RESET
Adafruit_GC9A01A lcd(13,12,11,10,14);
uint32_t faults=0;
void setup() {
  pinMode(5,OUTPUT);
  digitalWrite(5,LOW);
  for (int i=2;i<=4;i++) { pinMode(i,OUTPUT); digitalWrite(i,LOW); }
  pinMode(LED_BUILTIN,OUTPUT);
  Serial.begin(115200);
  delay(300);
  // 초기화 전 Pico 입력 패드에서 신호 핀 각각의 LOW/HIGH 확인.
  for (int pin=14;pin>=10;--pin) {
    pinMode(pin,OUTPUT);
    for (int value=0;value<=1;value++) {
      digitalWrite(pin,value);
      delay(2);
      if (gpio_get(pin)!=bool(value)) faults |= 1u<<pin;
    }
  }
  digitalWrite(10,LOW);
  lcd.begin();
}
void loop() {
  static unsigned i=0;
  const uint16_t colors[]={0xffff,0xf800,0x07e0,0x001f};
  const char* names[]={"WHITE","RED","GREEN","BLUE"};
  digitalWrite(LED_BUILTIN,i%2==0);
  lcd.fillScreen(colors[i]);
  lcd.setTextColor(0);
  lcd.setTextSize(3);
  lcd.setCursor(66,80);
  lcd.print("GC9A01");
  lcd.setCursor(75,125);
  lcd.print(names[i]);
  for (int n=0;n<3;n++) {
    if (Serial && Serial.availableForWrite()>=48)
      Serial.printf("LCD %s pinFault=0x%x EN=%d\n",names[i],unsigned(faults),digitalRead(5));
    delay(500);
  }
  i=(i+1)%4;
}
