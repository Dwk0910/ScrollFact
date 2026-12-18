#include "DetentDial/Detents.h"
#include <cassert>
#include <initializer_list>
int main(){
  using namespace dial;
  Calibration c;
  assert(!c.finish(0));
  c.forward=730; assert(!c.finish(0));
  c.forward=1490; assert(!c.finish(400));
  assert(fabsf(c.sweep(2100).phase-tau)<1e-5);
  assert(c.sweep(3700).phase==0);
  for(int sign:{1,-1}) {
    c.origin=16400; c.forward=c.origin+sign*1490;
    assert(c.finish(c.origin) && c.sign==sign);
    for(unsigned m=0;m<4;m++) {
      int centers=0;
      float prev=0;
      for(int i=0;i<16384;i++) {
        auto v=c.torque(c.origin+i,c.origin,m,0,1000);
        float force=v.volts*sign*sinf(v.phase-sign*i*tau*11/16384);
        if(prev>=0 && force<0) centers++;
        if(i==10) assert(force<0);
        assert(fabsf(v.volts)<=limits[m]);
        prev=force;
      }
      assert(centers==counts[m]);
      assert(c.torque(900,1,m,1,0).volts==0);
      for(int speed=-40;speed<41;speed++)
        assert(fabsf(c.torque(-70000,0,m,speed,200).volts)<=limits[m]);
    }
  }
}
