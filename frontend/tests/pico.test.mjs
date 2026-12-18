import test from 'node:test'
import assert from 'node:assert/strict'
import {decode,distance,destination} from '../src/pico/protocol.ts'

test('SF1 report and sensor flags',()=>{
  const bytes = Uint8Array.of(83,70,1,0,255,255,7,24)
  assert.deepEqual(decode(new DataView(bytes.buffer)),{position:65535,sensor:true,erm:true,feedback:true})
  assert.equal(decode(new DataView(bytes.buffer,0,7)), null)
  bytes[2]=3
  assert.equal(decode(new DataView(bytes.buffer)),null)
})
test('first report, repeats, reversals, wrap and implausible jumps',()=>{
  assert.deepEqual([distance(undefined,12),distance(1,1),distance(5,2),distance(65535,0),distance(0,65535),distance(8,99)],[0,0,-3,1,-1,0])
})
test('first selection and bounds',()=>{
  assert.deepEqual([-1,1,2].map(d=>destination(-1,d,5)),[4,0,1])
  assert.equal(destination(3,2,5),4)
  assert.equal(destination(0,-1,5),0)
  assert.equal(destination(-1,1,0),-1)
})

test('SF2 motor reports and bounded state output',async()=>{
  const {profile}=await import('../src/pico/protocol.ts')
  assert.deepEqual([...profile({stage:3,items:301,emphasis:true})],[83,70,2,3,45,1,1,0])
  assert.deepEqual([...profile({stage:1,items:301,emphasis:true})],[83,70,2,1,0,0,0,0])
  assert.deepEqual(profile({stage:4,items:1}),profile())
  const data = new DataView(Uint8Array.of(83,70,2,0,0,0,63,36).buffer)
  assert.deepEqual(decode(data).motor,{steps:36,engaged:true,calibrated:true,emphasis:true})
  data.setUint8(7,121)
  assert.equal(decode(data),null)
})
