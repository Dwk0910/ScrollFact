import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import vm from 'node:vm'
import ts from 'typescript'

const code = ts.transpileModule(readFileSync(new URL('../src/content/panelLayout.ts', import.meta.url), 'utf8'), {
  compilerOptions: { module: ts.ModuleKind.CommonJS },
}).outputText
function setup() {
  const exports = {}, frames = new Map(), offsets = []
  let now = 0, nextId = 0, visible = 0
  vm.runInNewContext(code, { exports, performance: { now: () => now },
    requestAnimationFrame: fn => { frames.set(++nextId, fn); return nextId },
    cancelAnimationFrame: id => frames.delete(id) })
  const sync = exports.createPanelLayoutSync(() => visible, width => offsets.push(width))
  return { sync, offsets, frames, set: value => { visible = value }, tick(value, time) {
    visible = value; now = time
    const queued = [...frames.values()]; frames.clear(); queued.forEach(fn => fn())
  } }
}

test('article reserves only the visible panel width throughout opening and closing', () => {
  const app = setup()
  app.sync.sync(420)
  assert.deepEqual(app.offsets, [0])
  app.tick(120, 50); app.tick(310, 150); app.tick(420, 300)
  assert.deepEqual(app.offsets, [0, 120, 310, 420])
  app.sync.sync(0)
  assert.equal(app.offsets.at(-1), 420)
  app.tick(200, 400); app.tick(0, 600)
  assert.deepEqual(app.offsets.slice(-3), [420, 200, 0])
  assert.equal(app.frames.size, 0)
})

test('reversing midway cancels the old target without allocating the full width', () => {
  const app = setup()
  app.sync.sync(420); app.tick(140, 70)
  const oldCallback = [...app.frames.values()][0]
  app.sync.sync(0)
  oldCallback()
  app.tick(60, 120); app.tick(0, 200)
  assert.deepEqual(app.offsets, [0, 140, 140, 60, 0])
})

test('immediate/reduced-motion geometry settles without a frame loop; dispose cancels updates', () => {
  const app = setup()
  app.set(420); app.sync.sync(420)
  assert.deepEqual(app.offsets, [420])
  assert.equal(app.frames.size, 0)
  app.sync.sync(0)
  const oldCallback = [...app.frames.values()][0]
  app.sync.cancel(); oldCallback()
  assert.equal(app.frames.size, 0)
  assert.equal(app.offsets.at(-1), 420)
})
