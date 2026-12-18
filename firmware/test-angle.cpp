#include "DialAngle/Angle.h"
#include <cassert>
int main() {
  for(int i=0;i<4096;i++){
    unsigned h=(16+i)*5, l=(4119-16-i)*5;
    unsigned pair=~(((h-1)<<16)|(l-2));
    assert(decodePulse(pair)==4*i);
  }
  assert(decodePulse(0)==-1);
  assert(decodePulse(~0u)==-1);
  Angle a;
  for(int i=0;i<4;i++) a.sample(16380,i);
  assert(a.valid() && !a.rotationDeg());
  for(int i=1;i<=32;i++) a.sample((16380+1024*i)%16384,i+3);
  assert(a.rotationDeg()==720);
  for(int i=1;i<=48;i++) a.sample((16380-1024*i+65536)%16384,i+35);
  assert(a.rotationDeg()==-360);
  a.timeout(184); assert(!a.valid());
  for(int i=0;i<4;i++) a.sample(500,i+190);
  assert(a.valid() && !a.rotationDeg());
  assert(strength(0)==0 && strength(400)==0.9f && strength(100000)==0.9f);
}
