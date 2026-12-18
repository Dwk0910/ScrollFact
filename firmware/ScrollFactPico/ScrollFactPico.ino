// Raspberry Pi Pico (RP2040), Arduino-Pico, USB Stack = Adafruit TinyUSB
#include <Adafruit_TinyUSB.h>
#include <Adafruit_GC9A01A.h>
#include <Adafruit_NeoPixel.h>
#include <SPI.h>
#include <Wire.h>
#include <SimpleFOC.h>

#if !defined(ARDUINO_RASPBERRY_PI_PICO) || !defined(USE_TINYUSB)
#error "Select Raspberry Pi Pico and Adafruit TinyUSB"
#endif

constexpr uint8_t buttons[] = {20, 21, 22};
constexpr uint8_t enablePin = 5;
constexpr uint8_t drvAddress = 0x5A;
Adafruit_GC9A01A lcd(&SPI1, 12, 13, 14); // DC, CS, RST
Adafruit_NeoPixel ring(12, 15, NEO_GRB + NEO_KHZ800);

// Vendor usage page 0xFF00, usage 1. One input byte, no report ID.
const uint8_t descriptor[] = {
  0x06,0x00,0xff, 0x09,0x01, 0xa1,0x01, 0x09,0x02,
  0x15,0x00, 0x25,0x07, 0x75,0x08, 0x95,0x01, 0x81,0x02, 0xc0
};
Adafruit_USBD_HID hid(descriptor, sizeof(descriptor), HID_ITF_PROTOCOL_NONE, 4, false);

// 모터 사양을 확인한 뒤에만 두 값을 설정. 기본값은 구동 금지.
constexpr int polePairs = 0;
constexpr float testVoltage = 0.0f;
constexpr bool motorConfigured = polePairs > 0 && testVoltage > 0 && testVoltage <= 1.0f;
BLDCDriver3PWM driver(2, 3, 4); // EN은 초기화 중에도 직접 LOW 유지
BLDCMotor motor(polePairs);
bool motorReady = false;
bool running = false;
uint32_t started = 0;

void initMotor() {
  if (!motorConfigured) return;
  driver.voltage_power_supply = 12;
  if (!driver.init()) return;
  motor.linkDriver(&driver);
  motor.controller = MotionControlType::velocity_openloop;
  motor.voltage_limit = testVoltage;
  motor.velocity_limit = 2;
  if (!motor.init()) return;
  motor.disable();
  motorReady = true;
}

// 부팅 후 모두 놓은 상태를 거쳐야 함. 1+3을 누르는 동안 최대 300ms 한 번.
void serviceMotor(uint8_t mask, uint32_t now) {
  static bool armed = false;
  if (!motorReady) return;
  bool held = digitalRead(20) == LOW && digitalRead(22) == LOW && digitalRead(21) == HIGH;
  if (!mask && digitalRead(20) && digitalRead(21) && digitalRead(22)) armed = true;
  if (running && (!held || mask != 5 || now - started >= 300)) {
    digitalWrite(enablePin, LOW);
    motor.disable();
    running = false;
  }
  if (armed && held && mask == 5) {
    armed = false;
    motor.enable();
    motor.move(2.0f);
    motor.loopFOC();
    digitalWrite(enablePin, HIGH);
    started = now;
    running = true;
  }
  if (running) { motor.move(2.0f); motor.loopFOC(); }
}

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

void showButtons(uint8_t mask) {
  const uint16_t colors[] = {0x059f, 0x07d0, 0xfaa0};
  const uint32_t leds[] = {0x000610, 0x000e05, 0x100500};
  for (int i = 0; i < 3; ++i) {
    bool down = bitRead(mask, i);
    int x = 60 + 60*i;
    lcd.fillCircle(x, 120, 23, down ? colors[i] : 0x1925);
    lcd.setTextColor(down ? 0 : 0xffff);
    lcd.setTextSize(3);
    lcd.setCursor(x-8, 110);
    lcd.print(i+1);
    for (int j = 0; j < 4; ++j) ring.setPixelColor(4*i+j, down ? leds[i] : 0);
  }
  ring.show();
}

void setup() {
  pinMode(enablePin, OUTPUT);
  digitalWrite(enablePin, LOW);
  for (int pin = 2; pin <= 4; ++pin) {
    pinMode(pin, OUTPUT);
    digitalWrite(pin, LOW);
  }
  for (auto pin : buttons) pinMode(pin, INPUT_PULLUP);
  hid.begin();
  if (TinyUSBDevice.mounted()) {
    TinyUSBDevice.detach();
    delay(10);
    TinyUSBDevice.attach();
  }
  ring.begin();
  ring.clear();
  ring.show();
  Wire1.setSDA(6);
  Wire1.setSCL(7);
  Wire1.begin();
  // 주소 응답만 검사. LRA 정격과 클램프 전압 미확인 상태에서 재생하지 않음.
  Wire1.beginTransmission(drvAddress);
  bool ack = Wire1.endTransmission() == 0;
  SPI1.setSCK(10);
  SPI1.setTX(11);
  SPI1.setRX(NOPIN);
  lcd.begin(16000000);
  lcd.fillScreen(0);
  lcd.setTextColor(0xffff);
  lcd.setTextSize(2);
  lcd.setCursor(60, 50);
  lcd.print("ScrollFact");
  initMotor();
  lcd.setTextSize(1);
  lcd.setCursor(75, 168);
  lcd.print(ack ? "DRV 0x5A ACK" : "DRV 0x5A NO ACK");
  lcd.setCursor(75, 184);
  lcd.print(motorReady ? "BLDC TEST 1+3" : "BLDC OFF");
}

void loop() {
  static uint8_t shown = 255, sent = 255;
  static uint32_t lastSent = 0;
  uint32_t now = millis();
  uint8_t mask = sampleButtons(now);
  serviceMotor(mask, now);
  if (hid.ready() && (mask != sent || now - lastSent >= 250)) {
    if (hid.sendReport(0, &mask, 1)) {
      sent = mask;
      lastSent = now;
    }
  }
  if (!running && shown != mask) {
    showButtons(mask);
    shown = mask;
  }
}
