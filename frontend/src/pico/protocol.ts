export function decode(data: DataView) {
  if (data.byteLength !== 8 || data.getUint8(0) !== 0x53 || data.getUint8(1) !== 0x46 ||
      ![1,2].includes(data.getUint8(2))) return null
  const adaptive = data.getUint8(2) === 2
  const steps = data.getUint8(7)
  if (adaptive ? steps < 8 || steps > 120 : steps !== 24) return null
  const flags = data.getUint8(6)
  const motor = adaptive ? {steps, engaged:!!(flags&8), calibrated:!!(flags&16), emphasis:!!(flags&32)} : undefined
  return { ...(motor && {motor}), position: data.getUint16(4,true), sensor: !!(flags&1), erm: !!(flags&2), feedback: !!(flags&4) }
}

export function distance(previous: number | undefined, next: number) {
  if (previous === undefined) return 0
  const delta = ((next - previous + 98304) % 65536) - 32768
  return Math.abs(delta) <= 24 ? delta : 0
}

export function destination(index: number, delta: number, length: number) {
  if (length === 0) return -1
  if (index < 0 && delta < 0) index = length
  return Math.min(length - 1, Math.max(0, index + delta))
}

export function profile(state?: {stage: number; items: number; emphasis?: boolean}) {
  const packet = Uint8Array.of(83,70,2,0,0,0,0,0)
  if (!state || !Number.isInteger(state.stage) || state.stage < 1 || state.stage > 3 ||
      !Number.isInteger(state.items) || state.items < 0) return packet
  packet[3] = state.stage
  if (state.stage > 1) {
    new DataView(packet.buffer).setUint16(4,Math.min(state.items,65535),true)
    packet[6] = state.emphasis === true ? 1 : 0
  }
  return packet
}
