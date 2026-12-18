#pragma once
#include "pulse.pio.h"
#include <hardware/clocks.h>
#include "Angle.h"
struct PulseReader {
  PIO port=pio1;
  int sm=-1;
  bool begin(unsigned pin) {
    pinMode(pin,INPUT_PULLDOWN);
    if (!pio_can_add_program(port,&pulse_program)) return false;
    sm=pio_claim_unused_sm(port,false);
    if(sm<0) return false;
    uint offset=pio_add_program(port,&pulse_program);
    auto config=pulse_program_get_default_config(offset);
    sm_config_set_in_pins(&config,pin);
    sm_config_set_jmp_pin(&config,pin);
    sm_config_set_in_shift(&config,false,false,32);
    sm_config_set_fifo_join(&config,PIO_FIFO_JOIN_RX);
    sm_config_set_clkdiv(&config,clock_get_hz(clk_sys)/40000000.0f);
    pio_sm_init(port,sm,offset,&config);
    pio_sm_set_enabled(port,sm,true);
    return true;
  }
  void poll(Angle& angle,uint32_t now) {
    if(sm<0) return;
    while(!pio_sm_is_rx_fifo_empty(port,sm))
      angle.sample(decodePulse(pio_sm_get(port,sm)),now);
  }
};
