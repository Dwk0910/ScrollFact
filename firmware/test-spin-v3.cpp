#include <cstdio>
#include <cstring>
#include "SpinDialV3/Coast.h"
#include "SpinDialV3/Angle.h"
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
    coast::Spin quick;
    for(int t=0;t<150;t+=2) quick.update(0,0,t,2);
    for(int t=150;t<250;t+=2) {
      quick.update(d*37.1f,d*37.1f,t,2);
      assert(!quick.torque(m,0,d*37.1f));
    }
    quick.update(d*10,d*13,250,2);
    assert(quick.torque(m,0,d*13)*d>0);
    quick.update(d*9,0,252,2);
    assert(!quick.torque(m,0,d*12));
    quick.update(d*9,d*10,254,2);
    assert(quick.torque(m,0,d*11)*d>0);
    for(int t=256;t<270;t+=2) quick.update(d*8,0,t,2);
    assert(quick.phase==coast::Spin::WAIT_STILL);
    assert(!strcmp(quick.reason,"STILL"));
    coast::Spin low;
    for(int t=0;t<150;t+=2) low.update(0,0,t,2);
    low.update(d,d,150,2);
    assert(low.torque(m,0,d)*d>0);
    low.update(0,0,152,2);
    assert(!low.torque(m,0,0));
    coast::Spin s;
    for(int t=0;t<200;t+=2) {s.update(0,0,t,2); assert(s.torque(m,0,0)==0);}
    for(int t=200;t<280;t+=2) {s.update(10*d,10*d,t,2); assert(s.torque(m,0,0)==0);}
    s.update(9*d,8*d,280,2);
    assert(s.launches==1 && s.torque(m,0,0)*d>0);
    auto stop=s,reverse=s,fast=s;
    stop.update(d*6,0,282,2); assert(stop.torque(m,0,0)==0);
    reverse.update(d*6,-d,282,2); assert(reverse.torque(m,0,0)==0);
    assert(!strcmp(reverse.reason,"REVERSE"));
    auto drop=s;
    drop.update(d*3,d*3,300,2);
    assert(!strcmp(drop.reason,"SPEED DROP") && drop.elapsed==20);
    auto loss=s; loss.reset("SIGNAL GAP");
    assert(!strcmp(loss.reason,"SIGNAL GAP") && !loss.torque(m,0,0));
    fast.update(d*18,d*20,282,2); assert(fast.torque(m,0,0)==0);
    for(int t=282;t<4500;t+=2) {
      float v=d*9*expf(-(t-280)/2200.f);
      float prev=s.target;
      s.update(v,v,t,2);
      assert(s.target<=prev && s.torque(m,0,0)*d>=0 && fabsf(s.torque(m,0,0))<=0.9f);
    }
    assert(!strcmp(s.reason,"TIME LIMIT"));
    fprintf(stderr,"q=%f ms=%u n=%u\n",s.torque(m,0,0),s.driveMs,s.launches);
    assert(s.torque(m,0,0)==0 && s.driveMs>2000 && s.driveMs<=3600 && s.launches==1);
  }
}
