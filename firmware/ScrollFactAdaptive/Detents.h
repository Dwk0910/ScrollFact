#pragma once
#include <stdint.h>
#include <math.h>
namespace dial {
constexpr float tau=6.28318530718f;
inline unsigned density(unsigned stage,unsigned count) {
  if(stage==2) return count<8?8:count>36?36:count;
  return count<36?36:count>120?120:count;
}
inline float voltage(unsigned steps) {
  return steps<=24?0.66f:steps<=36?0.55f:steps<=72?0.34f:0.21f;
}
inline float smooth(float x) {
  x=fmaxf(0,fminf(1,x));
  return x*x*(3-2*x);
}
struct Vector { float phase, volts; };
struct Calibration {
  int64_t origin=0,forward=0,zero=0;
  int sign=0;
  // 한 전기 주기만큼 왕복. 각 정지 구간의 끝에서 실제 회전량을 확인한다.
  Vector sweep(unsigned t) const {
    float x=smooth((float(t)-900)/1200)-smooth((float(t)-2500)/1200);
    return {tau*x,0.9f*smooth(t/400.0f)};
  }
  bool finish(int64_t end) {
    const float step=16384.0f/11;
    float a=forward-origin,b=forward-end;
    sign=0;
    if(a*b<=0 || fabsf(a)<step*0.83f || fabsf(a)>step*1.17f ||
       fabsf(b)<step*0.83f || fabsf(b)>step*1.17f || fabsf(float(end-origin))>100) return false;
    zero=(origin+end)/2;
    sign=a>0?1:-1;
    return true;
  }
  Vector torque(int64_t pos,int64_t center,unsigned steps,float speed,unsigned age,bool emphasis) const {
    const float mech=(float((pos-center)%16384))*tau/16384;
    const float rotor=sign*float((pos-zero)%16384)*tau*11/16384;
    const float limit=voltage(steps)*(emphasis?1.0f:0.68f);
    // 빠른 회전에서는 샘플 지연으로 힘의 방향이 뒤집히지 않도록 감쇠.
    float fade=smooth((95-fabsf(speed)*steps/tau)/50);
    float q=-limit*sinf(mech*steps)*fade-0.032f*speed;
    q=fmaxf(-limit,fminf(limit,q))*smooth(age/180.0f);
    return {rotor+tau/4,sign*q};
  }
};
}
enum State { COUNTDOWN, CAL, ENGAGED, STOPPED, RETRY, LOST, ERROR_PWM };
