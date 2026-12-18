import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
const { chromium } = await import(process.env.SCROLLFACT_PLAYWRIGHT_MODULE || 'playwright')
const html = await fs.readFile(process.env.SCROLLFACT_SOURCE_HTML, 'utf8')
const data = JSON.parse(await fs.readFile(process.env.SCROLLFACT_SOURCE_CASE, 'utf8'))
const browser = await chromium.launch({ executablePath: process.env.SCROLLFACT_BROWSER_PATH, headless: true })
try {
 const page = await browser.newPage()
 await page.route('**/*', route => {
  const url = new URL(route.request().url())
  if (url.pathname === '/source-map-fixture') return route.fulfill({ contentType: 'text/html; charset=utf-8', headers: { 'Content-Security-Policy': "script-src 'self'; object-src 'none'" }, body: html })
  if (url.origin !== 'http://127.0.0.1:5173') return route.abort()
  return route.continue()
 })
 await page.goto('http://127.0.0.1:5173/source-map-fixture', { waitUntil: 'domcontentloaded' })
 const result = await page.evaluate(async passages => {
  const { sourceSegments, sourceText, normalizeSource } = await import('/src/content/sourceSegments.ts')
  return passages.map(p => {
   const match = p.selector.match(/^(.*)::sf-paragraph\((\d+)\)$/)
   const elements = document.querySelectorAll(match ? match[1] : p.selector)
   const element = elements[0]
   const actual = element ? (match ? sourceSegments(element)[Number(match[2])]?.text : sourceText(element)) : null
   return { id: p.id, unique: elements.length === 1, matched: actual != null && normalizeSource(actual) === normalizeSource(p.text), actual }
  })
 }, [...data.passages, ...(data.comments || [])])
 assert.deepEqual(result.filter(r => !r.unique || !r.matched), [], 'Every backend source must resolve to exactly its original browser text')
 console.log(JSON.stringify({ matched: result.length, failed: 0, scope: 'real HTML snapshot and production browser source mapping; not installed-extension end-to-end' }))
} finally { await browser.close() }
