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
// 출력이 없는 상태에서 측정한 손의 회전으로만 시작한다.
// 시작 후에는 목표 속도가 감소만 하며 보조로 인한 재트리거를 막는다.
struct Spin {
  enum Phase { WAIT_STILL, READY, TRACK, COAST };
  Phase phase=WAIT_STILL;
  int dir=0;
  float peak=0,target=0,assist=0,fast=0;
  uint32_t start=0,quiet=0,launches=0,driveMs=0;
  void reset() {
    phase=WAIT_STILL; quiet=0; dir=0; peak=target=assist=fast=0;
  }
  void update(float w,float instant,uint32_t now,unsigned dt) {
    assist=0;
    fast=instant;
    float v=fabsf(w);
    if(phase==WAIT_STILL) {
      if(v<0.65f && fabsf(instant)<1.5f) quiet+=dt;
      else quiet=0;
      if(quiet>=120) phase=READY;
      return;
    }
    if(phase==READY) {
      if(v<4.0f || instant*w<=0) return;
      phase=TRACK; start=now; dir=w>0?1:-1; peak=v;
      return;
    }
    uint32_t age=now-start;
    if(w*dir<1.35f || instant*dir<0 || age>=3600) { reset(); return; }
    if(phase==TRACK) {
      peak=fmaxf(peak,v);
      if(age<24 || v>14 || v>peak*0.95f || instant*dir<1) return;
      phase=COAST;
      peak=fminf(14.0f,v);
      ++launches; start=now; age=0;
    }
    target=peak*expf(-float(age)/1950.0f);
    if(target<1.6f || v<target*0.55f || instant*dir<0.45f) { reset(); return; }
    if(v>target+0.8f || instant*dir>16) return;
    // 역기전력 추정과 속도 오차를 합치고 종료 시 부드럽게 줄인다.
    float fade=dial::smooth((3600-age)/350.0f)*dial::smooth((target-1.6f)/0.7f);
    assist=fade*clamp(0.056f*v+0.095f+0.15f*(target-v),0.90f);
    if(assist>0) driveMs+=dt;
  }
  float torque(const Map& map,int64_t pos) const {
    if(phase!=COAST || assist<=0) return 0;
    return dir*clamp(assist+clamp(dir*map.lookup(pos),0.04f)*fminf(1,assist*3),0.90f);
  }
};
}
