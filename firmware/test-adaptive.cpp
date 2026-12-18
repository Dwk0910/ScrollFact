#include "ScrollFactAdaptive/Detents.h"
#include "ScrollFactAdaptive/Ring.h"
#include <cassert>
int main() {
  using namespace dial;
  assert(density(2,1)==8 && density(2,17)==17 && density(2,90)==36);
  assert(density(3,20)==36 && density(3,65)==65 && density(3,200)==120);
  Calibration c;
  assert(!c.finish(0));
  for(int sign=-1;sign<=1;sign+=2) {
    c.forward=sign*1490;
    assert(c.finish(0) && c.sign==sign);
    for(unsigned n=8;n<=120;n++) {
      int centers=0;
      float prev=0;
      for(int i=0;i<16384;i++) {
        auto v=c.torque(i,0,n,0,1000,true);
        float force=v.volts*sign*sinf(v.phase-sign*i*tau*11/16384);
        if(prev>=0 && force<0) centers++;
        assert(fabsf(v.volts)<=voltage(n));
        prev=force;
      }
      assert(centers==int(n));
      assert(fabsf(c.torque(20,0,n,0,1000,true).volts)>fabsf(c.torque(20,0,n,0,1000,false).volts));
    }
  }
  assert(ringPoint(0).index==0);
  assert(ringPoint(4096).index==9);
  assert(ringPoint(-4096).index==3);
  for(int i=-32768;i<=32768;i++) {
    auto a=ringPoint(i), b=ringPoint(i+16384);
    assert(a.index<12 && a.fraction<16);
    assert(a.index==b.index && a.fraction==b.fraction);
  }
}
