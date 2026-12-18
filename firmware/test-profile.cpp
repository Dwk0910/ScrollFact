#include "GM3506Check/Profile.h"
#include <cassert>
int main(){
  using namespace profile;
  float prev=0;
  unsigned counts[8]={};
  for (unsigned t=0;t<40000;t++){
    auto o=at(t);
    ++counts[o.step];
    assert(o.magnitude>=0 && o.magnitude<=1.201);
    if (o.step==FWD) assert(o.angle>=prev-0.0001);
    if (o.step==REV) assert(o.angle<=prev+0.0001);
    assert(fabsf(o.angle-prev)<0.01);
    prev=o.angle;
    float sum=0;
    for(int p=-1;p<=1;p++){
      float v=phase(o.angle+p*2*pi/3,o.magnitude);
      assert(v>4.79 && v<7.21);
      sum+=v;
    }
    assert(fabsf(sum-18)<0.001);
  }
  assert(counts[FWD]==3000 && counts[REV]==3000 && counts[DETENT]==8000);
  assert(at(16400).magnitude>1 && at(32999).magnitude>0.89 && at(33000).magnitude==0);
}
