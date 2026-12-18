import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import vm from 'node:vm'
import ts from 'typescript'

const code = ts.transpileModule(readFileSync(new URL('../src/reader/tabTransition.ts', import.meta.url), 'utf8'), {
  compilerOptions: { module: ts.ModuleKind.CommonJS },
}).outputText
function setup({ reduced = false, supported = true } = {}) {
  const commits = [], pending = [], exports = {}
  const document = { hidden: false }
  if (supported) document.startViewTransition = update => {
    const entry = { update, skipped: false }
    pending.push(entry)
    return { skipTransition() { entry.skipped = true }, ready: Promise.resolve(), finished: new Promise(() => {}) }
  }
  vm.runInNewContext(code, { exports, document, matchMedia: () => ({ matches: reduced }) })
  return { controller: exports.createTabTransition(null, view => commits.push(view)), commits, pending }
}

test('all six peer-tab directions use the same transition path', () => {
  const app = setup()
  for (const next of ['opinions', 'settings', 'opinions', null, 'settings', null]) {
    app.controller.change(next)
    app.pending.at(-1).update()
    assert.equal(app.commits.at(-1), next)
  }
  assert.equal(app.pending.length, 6)
})

test('rapid selections cannot commit an older deferred tab after the latest tab', () => {
  const app = setup()
  app.controller.change('settings')
  app.controller.change('opinions')
  app.controller.change(null)
  app.pending[2].update()
  app.pending[0].update()
  app.pending[1].update()
  assert.deepEqual(app.commits, [null])
  assert.ok(app.pending[0].skipped && app.pending[1].skipped)
})

test('reduced motion, unsupported browsers and panel opening commit without nested animation', () => {
  for (const options of [{ reduced: true }, { supported: false }, {}]) {
    const app = setup(options)
    app.controller.change('settings', false)
    assert.deepEqual(app.commits, ['settings'])
    assert.equal(app.pending.length, 0)
  }
  for (const options of [{ reduced: true }, { supported: false }]) {
    const app = setup(options)
    app.controller.change('opinions')
    assert.deepEqual(app.commits, ['opinions'])
    assert.equal(app.pending.length, 0)
  }
})

test('same-tab messages do not replay motion; cleanup suppresses queued updates', () => {
  const app = setup()
  app.controller.change(null)
  assert.equal(app.pending.length, 0)
  app.controller.change('settings')
  app.controller.change('settings')
  assert.equal(app.pending.length, 1)
  app.controller.cancel()
  app.pending[0].update()
  assert.equal(app.commits.length, 0)
})
