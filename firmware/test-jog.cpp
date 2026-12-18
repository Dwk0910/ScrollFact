#include <initializer_list>
#include "GM3506Test/Jog.h"
#include <cassert>
int main() {
  for (auto base : {0u, 0xffffff00u}) {
    for (unsigned key = 1; key <= 7; ++key) {
      for (unsigned next = 0; next <= 7; ++next) {
        Jog j;
        j.update(key, base);
        j.update(key, base + 700);
        assert(!j.active);
        j.update(0, base + 710);
        j.update(0, base + 960);
        j.update(key, base + 970);
        j.update(key, base + 1049);
        assert(!j.active);
        j.update(key, base + 1050);
        bool direction = key == 1 || key == 4;
        assert(j.active == (direction ? key : 0));
        j.update(next, base + 1051);
        assert(j.active == (direction && next == key ? key : 0));
        j.update(next, base + 2050);
        assert(!j.active);
        j.update(next, base + 4050);
        assert(!j.active);
      }
    }
  }
}
