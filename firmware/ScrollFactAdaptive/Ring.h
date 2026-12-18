#pragma once
#include <stdint.h>

// 센서 한 바퀴를 12개 LED 사이에서 보간한다. 링 실장 방향은 센서와 반대다.
struct RingPoint {
  unsigned index, fraction;
};
inline RingPoint ringPoint(int64_t ticks) {
  const unsigned phase = (16384 - (uint32_t(ticks) & 16383)) & 16383;
  const unsigned scaled = phase * 12;
  return {scaled >> 14, (scaled >> 10) & 15};
}
