#include <cstdio>
#include "SpinDial/Coast.h"
#include "SpinDial/Angle.h"
#include <cassert>
#include <initializer_list>
int main() {
  Angle a;
  for(unsigned i=0;i<4;i++) a.sample(16000,2*i);
  a.sample(116,8); // valid rapid motion across zero, more than 320 counts
  assert(a.valid() && a.total==500 && a.jumps==0);
  a.sample(8000,10);
  assert(a.jumps==1 && a.total==500);
  a.sample(-1,12);
  a.sample(1116,14);
  assert(a.total==1500 && a.bad==1);
  a.timeout(115); assert(!a.valid());
  coast::Map m;
  for(int d:{1,-1}) {
    coast::Spin s;
    for(int t=0;t<200;t+=2) {s.update(0,0,t,2); assert(s.torque(m,0)==0);}
    for(int t=200;t<280;t+=2) {s.update(10*d,10*d,t,2); assert(s.torque(m,0)==0);}
    s.update(9*d,8*d,280,2);
    assert(s.launches==1 && s.torque(m,0)*d>0);
    auto stop=s,reverse=s,fast=s;
    stop.update(d*6,0,282,2); assert(stop.torque(m,0)==0);
    reverse.update(d*6,-d,282,2); assert(reverse.torque(m,0)==0);
    fast.update(d*18,d*20,282,2); assert(fast.torque(m,0)==0);
    for(int t=282;t<4500;t+=2) {
      float v=d*9*expf(-(t-280)/1950.f);
      float prev=s.target;
      s.update(v,v,t,2);
      assert(s.target<=prev && s.torque(m,0)*d>=0 && fabsf(s.torque(m,0))<=0.9f);
    }
    fprintf(stderr,"q=%f ms=%u n=%u\n",s.torque(m,0),s.driveMs,s.launches);
    assert(s.torque(m,0)==0 && s.driveMs>2000 && s.driveMs<=3600 && s.launches==1);
  }
}
