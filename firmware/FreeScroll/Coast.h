#pragma once
#include "Detents.h"
#include <stdlib.h>

namespace coast {
constexpr int bins=1024;
inline float clamp(float v,float cap) {return fminf(cap,fmaxf(-cap,v));}
inline int indexOf(int64_t p) {return (uint32_t(p)&16383u)/16;}
inline float electrical(int64_t pos,const dial::Calibration &c) {
  return c.sign*float((pos-c.zero)%16384)*dial::tau*11/16384;
}

// 고정 속도 양방향에서 필요했던 q축 전압의 평균은 위치 편차,
// 차이의 절반은 회전 저항과 역기전력의 합으로 근사한다.
struct Map {
  float sum[2][bins]={};
  uint16_t samples[2][bins]={};
  float correction[bins]={};
  float drag=0;
  int coverage=0;
  static constexpr unsigned leg=7000, end=2*leg+800;
  static float phase(unsigned ms) {
    float x=fminf(leg,ms)-fminf(leg,fmaxf(0,float(ms)-leg-400));
    return x*(11*dial::tau/leg);
  }
  bool record(unsigned ms,int64_t pos,const dial::Calibration &c) {
    float error=phase(ms)-c.sign*float(pos-c.zero)*dial::tau*11/16384;
    if(fabsf(error)>1.65f) return false;
    if(ms<leg || (ms>=leg+400 && ms<2*leg+400)) {
      int dir=ms>=leg, i=indexOf(pos);
      sum[dir][i]+=c.sign*0.9f*sinf(error);
      samples[dir][i]++;
    }
    return true;
  }
  bool finish(int sign) {
    coverage=0;
    float mean=0,friction=0;
    for(int i=0;i<bins;i++) {
      if(!samples[0][i] || !samples[1][i]) continue;
      float a=sum[0][i]/samples[0][i],b=sum[1][i]/samples[1][i];
      mean+=correction[i]=(a+b)*0.5f;
      friction+=sign*(a-b)*0.5f;
      coverage++;
    }
    if(coverage<bins*0.65f) return false;
    mean/=coverage;
    drag=fminf(0.07f,fmaxf(0,friction/coverage-0.055f));
    for(int i=0;i<bins;i++) {
      correction[i]=(samples[0][i] && samples[1][i])?clamp((correction[i]-mean)*0.55f,0.10f):0;
    }
    return true;
  }
  float lookup(int64_t pos) const {
    int i=indexOf(pos-8);
    float f=(uint32_t(pos-8)&15)/16.0f;
    return correction[i]*(1-f)+correction[(i+1)%bins]*f;
  }
};

enum Mode { RAW=4, COG, GLIDE, INFINITY_WHEEL };
struct Wheel {
  float pending=0, virtualSpeed=0;
  int dir=0;
  uint32_t began=0, flick=0;
  bool burst=false;
  void reset() { *this=Wheel{}; }
  void update(int64_t diff,float w,float dt,uint32_t now,unsigned mode) {
    float v=fabsf(w);
    if (v>0.45f && dir && dir*w<0) reset();
    if(v>0.45f && !dir) { dir=w>0?1:-1; began=now; }
    if(v<0.12f) dir=0;
    if(mode==INFINITY_WHEEL && v>6 && !burst) {
      burst=true; flick=now; virtualSpeed=w;
    }
    if (burst) {
      if(now-flick>=2400 || (w*virtualSpeed<0 && v>0.25f)) virtualSpeed=0;
      else {
        virtualSpeed*=expf(-dt/0.68f);
        if(now-flick<120 && v>fabsf(virtualSpeed)) virtualSpeed=clamp(w,18);
        if(fabsf(virtualSpeed)<0.38f) virtualSpeed=0;
      }
      if(!virtualSpeed && v<1) burst=false;
    }
    float delta=diff*dial::tau/16384;
    // 실제 회전과 관성을 중복 합산하지 않는다.
    if(fabsf(virtualSpeed)>v && virtualSpeed) delta=virtualSpeed*dt;
    pending=clamp(pending+delta*48/dial::tau,6);
  }
  int ticks() const {return int(clamp(pending,2));}

  float assist(const Map &map,int64_t pos,float w,unsigned mode,uint32_t now) const {
    float v=fabsf(w);
    if(mode<COG || !dir || w*dir<=0 || v<0.18f || v>=7 || now-began>=1500) return 0;
    float gain=dial::smooth((v-0.18f)/0.5f)*dial::smooth((7-v)/2)*
               dial::smooth((1500-(now-began))/350.0f);
    float q=map.lookup(pos);
    if(mode>=GLIDE) q+=dir*(0.054f*v+map.drag*0.65f);
    // 손으로 이미 돌리는 중에만 짧은 감속 보조. 정지나 역전 시 재시동하지 않는다.
    if(mode==INFINITY_WHEEL && virtualSpeed*w>0 && now-flick<550)
      q+=dir*0.012f*clamp(fmaxf(0,fabsf(virtualSpeed)-v),3);
    return gain*clamp(q,0.38f);
  }
};
}
