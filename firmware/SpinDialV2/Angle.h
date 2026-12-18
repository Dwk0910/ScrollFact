#pragma once
#include <stdint.h>
#include <math.h>

struct Angle {
  int previous=0;
  int64_t total=0;
  uint32_t last=0;
  unsigned good=0, jumps=0, bad=0;
  bool valid() const { return good>=4; }
  void timeout(uint32_t now) { if (now-last>100) good=0; }
  void sample(int raw,uint32_t now) {
    timeout(now);
    if(raw<0 || raw>=16384) { ++bad; return; }
    if(!good) {
      total=0;
    } else {
      int delta=(raw-previous+24576)%16384-8192;
      // 급회전과 짧은 결측은 허용하고 단발성 위상 점프는 누적하지 않는다.
      unsigned dt=now-last;
      if(dt<12 && abs(delta)>int(96+268*(dt+1))) { ++jumps; return; }
      total+=delta;
    }
    previous=raw;
    last=now;
    if(good<4 && ++good==4) total=0;
  }
  long rotationDeg() const { return lround(total*(360.0/16384)); }
};
inline float strength(uint32_t elapsed) {
  float x=fminf(1,elapsed/400.0f);
  return 0.9f*x*x*(3-2*x);
}

// AS5048A PWM: 4119 ticks, high = 16 + 12-bit angle.
inline int decodePulse(uint32_t pair) {
  int high=(~pair>>16)+1;
  int low=(~pair&65535)+2;
  int period=high+low;
  if(period<18000 || period>22200) return -1;
  int width=(high*4119+period/2)/period;
  if(width<16 || width>4111) return -1;
  return (width-16)*4;
}
