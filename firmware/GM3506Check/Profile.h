#pragma once
#include <stdint.h>
#include <math.h>

namespace profile {
enum Step {WAIT, ALIGN, FWD, PAUSE, REV, REST, DETENT, DONE};
constexpr uint32_t ends[] = {15000,16000,19000,20000,23000,25000,33000};
constexpr float pi = 3.14159265f;
struct Output { Step step; float angle, magnitude; };
inline float ease(float x) { return x*x*(3-2*x); }
inline Output at(uint32_t t) {
  int s=0;
  while (s<DONE && t>=ends[s]) ++s;
  Step step=static_cast<Step>(s);
  if (step==WAIT || step==DONE || step==REST) return {step,0,0};
  float ms=t-ends[s-1];
  // 11극쌍 기준 90도. 방향 전환 시 전기각 연속 유지.
  constexpr float sweep=11*pi/2;
  if (step==ALIGN) return {step,0,1.2f*ease(fminf(1,ms/500))};
  if (step==FWD) return {step,sweep*ease(ms/3000),1.2f};
  if (step==PAUSE) return {step,sweep,1.2f};
  if (step==REV) return {step,sweep*(1-ease(ms/3000)),1.2f};
  return {step,0,0.9f*ease(fminf(1,ms/400))};
}
inline float phase(float angle, float amplitude) { return 6 + amplitude*cosf(angle); }
}
