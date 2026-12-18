#pragma once
#include <stdint.h>
#include <math.h>

namespace feel {
constexpr float tau=6.28318530718f;
struct Field { float angle, voltage; };
struct Control {
  unsigned mode=0;
  bool running=false, released=false, holding=false;
  uint8_t tap=0;
  uint32_t chord=0, start=0, changed=0;

  void stop() {
    running=released=holding=false;
    tap=0;
  }

  // mask: 20ms 디바운스. raw: 정지와 시작 조건을 따로 검사.
  void update(uint8_t mask,uint8_t raw,uint32_t now) {
    if ((raw&2) || (mask&2) || (running && now-start>=8000)) { stop(); return; }
    if (!mask && !raw) {
      if (tap && released) {
        mode=(mode+(tap==1?3:1))%4;
        changed=now;
      }
      tap=0;
      released=true;
      holding=false;
      return;
    }
    if (!released) return;
    if (raw==5 || mask==5) {
      tap=0;
      if (running) { released=false; return; }
      if (mask==5 && raw!=5) { released=holding=false; return; }
      if (mask!=5) return;
      if (!holding) { holding=true; chord=now; }
      if (now-chord>=2000) {
        start=changed=now;
        running=true;
        released=holding=false;
      }
      return;
    }
    if (holding) { released=holding=false; tap=0; return; }
    if (mask==raw && (mask==1 || mask==4)) tap=mask;
  }
};

inline Field field(const Control &c,uint32_t now) {
  uint32_t ms=now-c.start;
  if (!c.running || ms>=8000) return {0,0};
  float x=fminf(1.0f,ms/400.0f);
  float base=0.9f*(x*x*(3-2*x));
  float t=(now-c.changed)*0.001f;
  // 전기각 변조. 11극쌍에서 0.20rad는 기계각 약 1도에 해당한다.
  switch (c.mode) {
    case 1: return {0.20f*sinf(tau*18*t),base};
    case 2: return {0,base*(0.85f+0.15f*cosf(tau*45*t))};
    case 3: return {0.16f*sinf(tau*27*t),base*(0.87f+0.13f*cosf(tau*54*t))};
    default:return {0,base};
  }
}
}
