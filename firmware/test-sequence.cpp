#include "GM3506Auto/Sequence.h"
#include <cassert>
#include <initializer_list>
int main() {
  for (auto start : {0u,0xfffff000u}) {
    Sequence seq;
    seq.since = start;
    for (unsigned t = 0; t < 60000; ++t) {
      seq.update(start+t);
      int expected = t>=15000 && t<16000 ? 1 : t>=18000 && t<19000 ? -1 : 0;
      assert(seq.direction()==expected);
      assert((seq.phase==Sequence::DETENT)==(t>=21000 && t<29000));
    }
    seq.update(0xffffffffu);
    seq.update(0);
    assert(seq.phase==Sequence::DONE);
  }
}
