#pragma once
#include <stdint.h>

// 부팅·정지 후 모든 버튼을 250ms 놓아야 다음 시험 허용.
struct Jog {
  uint32_t since = 0;
  uint8_t candidate = 0, active = 0;
  bool released = false, ready = false;

  void update(uint8_t raw, uint32_t now) {
    if (active) {
      if (raw == active && now - since < 1000) return;
      active = 0;
      ready = released = false;
      candidate = 0;
    }
    if (!raw) {
      if (!released) since = now;
      released = true;
      candidate = 0;
      ready = now - since >= 250;
      return;
    }
    released = false;
    if (!ready || (raw != 1 && raw != 4) || (candidate && raw != candidate)) {
      ready = false;
      candidate = 0;
      return;
    }
    if (!candidate) {
      candidate = raw;
      since = now;
    }
    if (now - since >= 80) {
      active = raw;
      ready = false;
      since = now;
    }
  }
};
