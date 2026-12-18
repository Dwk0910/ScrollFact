#include "FreeScroll/Coast.h"
#include <cassert>
#include <initializer_list>
int main(){
  using namespace coast;
  for(int sign:{-1,1}){
    Map m;
    dial::Calibration cal;
    cal.zero=-54321;
    cal.sign=sign;
    assert(!m.finish(sign));
    assert(!m.record(100,cal.zero+3000,cal));
    for(unsigned t=0;t<Map::end;t+=2){
      float direction=t<Map::leg?1:-1;
      float a=Map::phase(t);
      float lag=0.10f*direction+0.042f*sinf(8*a/11);
      auto pos=cal.zero+sign*lroundf((a-lag)*16384/(11*dial::tau));
      assert(m.record(t,pos,cal));
    }
    assert(m.finish(sign));
    assert(m.coverage>950 && m.drag>0.01f);
    assert(m.lookup(cal.zero+512)>0.01f);
    assert(m.lookup(cal.zero-512)<-0.01f);
    Wheel w;
    w.update(0,0,0.002f,0,INFINITY_WHEEL);
    assert(!w.ticks() && !w.assist(m,0,0,INFINITY_WHEEL,0));
    w.update(sign*50,sign*10,0.002f,1,INFINITY_WHEEL);
    assert(w.virtualSpeed*sign>0 && !w.assist(m,0,sign*10,INFINITY_WHEEL,1));
    for(int i=2;i<200;i+=2) {
      w.update(sign*10,sign*2,0.002f,i,INFINITY_WHEEL);
      assert(w.assist(m,cal.zero,sign*2,INFINITY_WHEEL,i)*sign>0);
    }
    assert(w.ticks()*sign>0);
    assert(!w.assist(m,0,sign*2,INFINITY_WHEEL,1501));
    assert(!w.assist(m,0,0,INFINITY_WHEEL,200));
    Wheel rev=w;
    rev.update(-sign*10,-sign*2,0.002f,202,INFINITY_WHEEL);
    assert(!rev.virtualSpeed && rev.pending*sign<=0);
    for(int i=200;i<3000;i+=2) {
      w.update(0,0,0.002f,i,INFINITY_WHEEL);
      w.pending-=w.ticks();
    }
    assert(!w.ticks() && !w.virtualSpeed);
    w.reset();
    w.update(100,10,0.002f,0,RAW);
    assert(!w.virtualSpeed && !w.assist(m,0,3,RAW,20));
  }
}
