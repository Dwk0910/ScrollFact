// Real browser DOM/controller checks; no model calls or network article fixtures.
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
const { chromium } = await import(process.env.SCROLLFACT_PLAYWRIGHT_MODULE || 'playwright')
const browser = await chromium.launch({ executablePath: process.env.SCROLLFACT_BROWSER_PATH, headless: true })
const output = process.env.SCROLLFACT_QA_DIR || '/private/tmp/scrollfact-interventions'
await fs.mkdir(output, { recursive: true })
try {
 const page = await browser.newPage({ viewport: { width: 1300, height: 900 }, reducedMotion: 'reduce' })
 page.setDefaultTimeout(10000)
 page.on('pageerror', error => console.error('browser error:', error.message))
 await page.route('**/reader.html', r => r.fulfill({ contentType: 'text/html', body: '<!doctype html><title>Panel test transport</title>' }))
 await page.route('**/intervention-fixture', r => r.fulfill({ contentType: 'text/html; charset=utf-8', body: `<!doctype html><html lang="ko"><head><meta charset="UTF-8"><title>연결 표시 검증</title><link rel="stylesheet" href="/src/content/highlight.css"><style>body{font-family:sans-serif;padding:30px}article{max-width:650px}p,#split{font-size:20px;line-height:2;margin:36px 0}</style></head><body><article><p id="ordinary">평일 운영 시간은 오전 아홉 시부터 오후 다섯 시까지입니다.</p><p id="claim">회원은 <strong>공간을 예약</strong>할 수 있습니다.</p><p id="condition">주말 예약은 추가 요금제에 가입한 회원에게만 제공됩니다.</p><div id="split">첫 번째 문단입니다.<br><br>두 번째 <em>문단에만</em> 표시합니다.</div><p id="duplicate">같은 표현. 같은 표현.</p></article></body></html>` }))
 await page.goto('http://127.0.0.1:5173/intervention-fixture')
 const ranges = await page.evaluate(async () => {
  const { interventionRange } = await import('/src/content/interventionMarks.ts')
  const { sourceSegments } = await import('/src/content/sourceSegments.ts')
  const { ParagraphTarget } = await import('/src/content/paragraphTarget.ts')
  const element = document.querySelector('#split'), segments = sourceSegments(element)
  const target = new ParagraphTarget(element, segments[1].range, segments[1].text)
  return {
   inline: interventionRange(document.querySelector('#claim'), '공간을 예약할 수 있습니다.')?.toString(),
   second: interventionRange(target, '문단에만 표시합니다.')?.toString(),
   wrongParagraph: interventionRange(target, '첫 번째 문단입니다.') === null,
   ambiguous: interventionRange(document.querySelector('#duplicate'), '같은 표현.') === null,
   invented: interventionRange(document.querySelector('#claim'), '누구나 예약할 수 있습니다.') === null,
  }
 })
 assert.deepEqual(ranges, { inline: '공간을 예약할 수 있습니다.', second: '문단에만 표시합니다.', wrongParagraph: true, ambiguous: true, invented: true })
 console.log('PASS exact source ranges')
 const setup = await page.evaluate(async () => {
  const { mountContentController } = await import('/src/content/controller.ts')
  const { originalInterventions } = await import('/src/reader/interventions.ts')
  const { sourceText } = await import('/src/content/sourceSegments.ts')
  window.events = []
  mountContentController({ panelUrl: '/reader.html', shadowMode: 'open', listen: h => { window.handler = h; return () => {} }, emit: e => window.events.push(e), loadSettings: async () => ({}), saveSettings: () => {} })
  window.send = message => new Promise(r => window.handler(message, r))
  const targets = ['ordinary', 'claim', 'condition'].map(id => ({ id, selector: `#${id}`, text: sourceText(document.getElementById(id)) }))
  const cards = [{ id: 'condition-card', kind: 'condition', anchor: { sourceId: 'claim', quote: targets[1].text }, related: [{ sourceId: 'condition', quote: targets[2].text }], heading: '주말 예약에는 별도 조건이 있어요', explanation: '예약 안내와 함께 **주말의 요금제 조건**도 확인하세요.', boundary: '원문은 평일 예약의 요금제 조건까지 설명하지 않습니다.' }]
  const result = { passages: targets, sourceBlocks: targets.map(p => ({ id: p.id, checks: [{ quote: p.text, status: 'needs_verification', reason: '외부 확인 전', evidence: [] }] })), contextGuard: { status: 'completed', cards } }
  const interventions = originalInterventions(result)
  const capture = await window.send({ type: 'SF_CAPTURE_DOCUMENT' })
  window.snapshotId = capture.snapshot.snapshotId
  window.targets = targets
  const watch = await window.send({ type: 'SF_WATCH_SECTIONS', snapshotId: window.snapshotId, targets, interventions })
  window.fixture = { cards, passages: targets }
  return { interventions, watch }
 })
 assert.deepEqual(setup.interventions.paragraphIds, ['claim', 'condition'])
 assert.deepEqual(setup.interventions.sentences.map(s => s.sourceId), ['claim', 'condition'])
 assert.deepEqual(setup.watch.unmatchedIds, [])
 console.log('PASS intervention selection and watch')
 const move = id => page.evaluate(id => window.send({ type: 'SF_SCROLL_TO_SECTION', snapshotId: window.snapshotId, sectionId: id }), id)
 await move('ordinary')
 assert.equal(await page.locator('.scrollfact-active').count(), 0)
 await move('claim')
 assert.equal(await page.locator('#claim.scrollfact-active').count(), 1)
 assert.ok(await page.evaluate(()=>[...CSS.highlights.keys()].some(n=>n.startsWith('scrollfact-'))))
 assert.equal(await page.locator('#claim strong').textContent(), '공간을 예약')
 // A same-text publisher rerender must restore the range without inserting marks in the source.
 await page.locator('#claim').evaluate(el => { const copy = el.cloneNode(true); copy.classList.remove('scrollfact-active'); el.replaceWith(copy) })
 await page.waitForFunction(() => document.querySelector('#claim.scrollfact-active') && [...CSS.highlights.keys()].some(n=>n.startsWith('scrollfact-')))
 assert.equal(await page.locator('article mark,article i').count(), 0)
 console.log('PASS selection and rerender')
 // A collapsed panel hides both paragraph and sentence intervention layers.
 await page.evaluate(() => { window.handler({ type: 'SF_TOGGLE_PANEL' }, () => {}) })
 await page.getByRole('tab', { name: '분석서', exact: true }).click()
 await page.locator('#scrollfact-root.collapsed').waitFor({ state: 'attached' })
 assert.equal(await page.locator('.scrollfact-active').count(), 0)
 assert.equal(await page.evaluate(()=>[...CSS.highlights.keys()].filter(n=>n.startsWith('scrollfact-')).length),0)
 await page.getByRole('tab', { name: '분석서', exact: true }).click()
 assert.equal(await page.locator('#claim.scrollfact-active').count(), 1)
 assert.ok(await page.evaluate(()=>[...CSS.highlights.keys()].some(n=>n.startsWith('scrollfact-'))))
 // Legacy diagnostic messages remain usable; no intervention layers survive a new watch.
 await page.evaluate(() => window.send({ type: 'SF_WATCH_SECTIONS', snapshotId: window.snapshotId, targets: window.targets }))
 await move('ordinary')
 assert.equal(await page.locator('#ordinary.scrollfact-active').count(), 1)
 assert.equal(await page.locator('.scrollfact-sentence-marks').count(), 0)
 await page.evaluate(() => window.send({ type: 'SF_STOP_WATCHING' }))
 assert.equal(await page.locator('.scrollfact-active').count(), 0)
 // Mount the actual tab-body component for keyboard/navigation and visual inspection.
 await page.evaluate(async () => {
  const runtime = await import('/@react-refresh'); runtime.default.injectIntoGlobalHook(window)
  window.$RefreshReg$ = () => {}; window.$RefreshSig$ = () => type => type; window.__vite_plugin_react_preamble_installed__ = true
  const ReactModule = await import('/node_modules/.vite/deps/react.js')
  const React = ReactModule.default || ReactModule
  const domModule = await import('/node_modules/.vite/deps/react-dom_client.js')
  const { createRoot } = domModule.default || domModule
  const { default: ContextGuard } = await import('/src/reader/ContextGuard.tsx')
  for (const style of document.head.querySelectorAll('style')) if (style.textContent.includes('article{max-width:650px}')) style.remove()
  await import('/src/reader/style.css')
  await import('/src/reader/reading.css')
  await import('/src/reader/design.css')
  document.getElementById('scrollfact-root')?.remove()
  document.body.innerHTML = '<main id="guard-preview" style="width:400px;margin:32px auto;padding:24px;background:#fff;border:1px solid #dbe4f2;border-radius:18px;--color-text:#263247"></main>'
  const root = createRoot(document.getElementById('guard-preview'))
  const render = active => root.render(React.createElement(ContextGuard, { report: { status: 'completed', cards: window.fixture.cards }, passages: window.fixture.passages, active, jump: id => render(window.fixture.passages.findIndex(p => p.id === id)) }))
  window.renderGuard = render
  render(1)
 })
 await page.getByRole('heading', { name: '주말 예약에는 별도 조건이 있어요' }).waitFor()
 assert.equal(await page.locator('.guard-details').getAttribute('open'), null)
 assert.equal(await page.locator('.guard-related blockquote').textContent(), '주말 예약은 추가 요금제에 가입한 회원에게만 제공됩니다.')
 await page.getByRole('button', { name: '3문단 원문으로 이동', exact: true }).click()
 assert.equal(await page.locator('.guard-related blockquote').count(), 0)
 await page.getByRole('button', { name: /이 조건이 연결된 2문단/ }).click()
 await page.locator('#guard-preview').screenshot({ path: `${output}/context-guard-body.png` })
 await page.evaluate(() => window.renderGuard(0))
 await page.getByText('이 대목에서는 원문을 이어 읽으세요.', { exact: true }).waitFor()
 assert.equal(await page.locator('.guard-card').count(), 0)
 assert.ok((await page.locator('.guard-quiet').boundingBox()).height < 100)
 await page.locator('#guard-preview').screenshot({ path: `${output}/context-guard-quiet.png` })
 await page.getByRole('button', { name: /다른 대목의 연결 안내 보기/ }).click()
 await page.getByRole('heading', { name: '주말 예약에는 별도 조건이 있어요' }).waitFor()
 console.log(JSON.stringify({ status: 'passed', checks: ['exact inline range', 'BR paragraph isolation', 'duplicate/invented quote abstention', 'selective paragraphs', 'targeted sentences', 'source DOM unchanged', 'publisher rerender', 'collapse and restore', 'legacy diagnostic', 'cleanup', 'context navigation'], screenshot: `${output}/context-guard-body.png`, scope: 'production modules in Chrome, mocked messages, no live AI' }))
} finally { await browser.close() }
