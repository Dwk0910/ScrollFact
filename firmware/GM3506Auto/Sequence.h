#pragma once
#include <stdint.h>
struct Sequence {
  enum Phase { WAIT, FORWARD, PAUSE, REVERSE, REST, DETENT, DONE };
  Phase phase = WAIT;
  uint32_t since = 0;
  int direction() const { return phase == FORWARD ? 1 : phase == REVERSE ? -1 : 0; }
  void update(uint32_t now) {
    constexpr uint32_t times[] = {15000, 1000, 2000, 1000, 2000, 8000};
    if (phase == DONE || now - since < times[phase]) return;
    phase = static_cast<Phase>(phase + 1);
    since = now;
  }
};
