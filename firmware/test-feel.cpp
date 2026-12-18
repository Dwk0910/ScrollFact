#include "FeelCompare/Feel.h"
#include "PicoCheck/Profile.h"
#include <cassert>
#include <initializer_list>
int main(){
  for (uint32_t t : {0u,0xfffff000u}) {
    feel::Control c;
    auto key=[&](uint8_t k,uint32_t ms){c.update(k,k,t+ms);};
    key(5,0); key(5,2100); assert(!c.running);
    key(0,2200); key(1,2250); key(5,2300); key(5,4299); assert(!c.running);
    key(5,4300); assert(c.running && !c.mode);
    key(4,4380); key(0,4450); assert(!c.mode);
    for (unsigned m=0;m<4;m++){
      assert(c.mode==m);
      for(unsigned i=c.changed-c.start;i<8000;i++){
        auto f=feel::field(c,t+4300+i);
        assert(f.voltage>=0 && f.voltage<=0.90001 && fabsf(f.angle)<=0.201f);
        if (!m) {
          auto ref=profile::at(25000+i);
          assert(ref.angle==f.angle && fabsf(ref.magnitude-f.voltage)<1e-6f);
        }
      }
      key(4,4500+200*m); key(0,4600+200*m);
    }
    assert(!c.mode);
    key(1,5600); key(0,5700); assert(c.mode==3);
    key(0,12299); assert(c.running);
    key(0,12300); assert(!c.running);
    key(0,12400); key(5,12500); key(5,14500); assert(c.running);
    c.update(5,7,t+14501); assert(!c.running);
    key(5,14600); key(5,16700); assert(!c.running);
  }
}
