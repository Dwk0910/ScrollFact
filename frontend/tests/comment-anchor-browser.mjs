import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import { execFileSync } from 'node:child_process'

const { chromium } = await import(process.env.SCROLLFACT_PLAYWRIGHT_MODULE || 'playwright')
const base = process.env.SCROLLFACT_PREVIEW_URL || 'http://127.0.0.1:5199'
const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'sf-comment-anchor-'))
const browser = await chromium.launch({ executablePath: process.env.SCROLLFACT_BROWSER_PATH, headless: true })
try {
  await fs.writeFile(path.join(dir, 'ParsePage.java'), `import java.nio.file.*;
class ParsePage { public static void main(String[] args)throws Exception {
var page=new org.onamhs.scrollfact.analysis.HtmlParser().parseOriginal(Files.readString(Path.of(args[0])),args[1]);
System.out.println(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(page));
}}`)
  const page = await browser.newPage({ viewport: { width: 1200, height: 800 } })
  await page.route('**/comment-anchor-fixture', route => route.fulfill({ contentType: 'text/html; charset=utf-8', body: `
    <meta charset="utf-8">
    <style>body{padding:24px}article{height:350px}[data-comment-body]{padding:20px;border:1px solid #ddd}p{margin:18px 0}</style>
    <article><p>자료 공개의 조건을 논의합니다.</p></article>
    <div data-comment-id="parent"><a rel="author">은재</a><div data-comment-body id="parent-body">
      <p>동의한 자료는 공개하자.</p><p>개인 보관은 별개다.</p>
      <div data-comment-id="reply"><a rel="author">도윤</a><div data-comment-body id="reply-body">
        <blockquote><p>동의한 자료는 공개하자.</p><p>개인 보관은 별개다.</p></blockquote>
        <p>날짜도 지우면 찬성한다.<br>지우지 않는 공개에는 반대한다.</p>
      </div></div>
    </div></div>
    <div data-comment-id="third"><div data-comment-body id="third-body">
      <blockquote><div class="comment"><div class="comment-body">모두 공개하자.</div></div></blockquote>
      <p>그 주장에는 반대한다.</p><ul><li>동의 필요</li><li>날짜 삭제 필요</li></ul>
    </div></div>` }))
  await page.goto(`${base}/comment-anchor-fixture`)
  await page.addStyleTag({ path: new URL('../src/content/highlight.css', import.meta.url).pathname })
  const capture = await page.evaluate(async () => {
    const { mountContentController } = await import('/src/content/controller.ts')
    mountContentController({ panelUrl: '/reader.html', listen: h => { window.handler = h; return () => {} }, emit: () => {}, loadSettings: async () => ({}), saveSettings: () => {} })
    return new Promise(resolve => window.handler({ type: 'SF_CAPTURE_DOCUMENT' }, resolve))
  })
  assert.equal(capture.ok, true)
  const snapshotFile = path.join(dir, 'snapshot.xml')
  await fs.writeFile(snapshotFile, capture.snapshot.html)
  const parsed = JSON.parse(execFileSync('java', ['--class-path', process.env.SCROLLFACT_JAVA_CLASSPATH,
    path.join(dir, 'ParsePage.java'), snapshotFile, `${base}/comment-anchor-fixture`], { encoding: 'utf8' }))
  assert.equal(parsed.comments.length, 3)
  assert.ok(parsed.comments[0].text.includes('\n'))
  assert.ok(!parsed.comments[0].text.includes('날짜도 지우면'))
  const watch = await page.evaluate(({ snapshotId, targets }) => new Promise(resolve => window.handler({ type: 'SF_WATCH_SECTIONS', snapshotId, targets }, resolve)),
    { snapshotId: capture.snapshot.snapshotId, targets: [...parsed.passages, ...parsed.comments] })
  assert.deepEqual(watch.unmatchedIds, [])
  for (const comment of parsed.comments) {
    const moved = await page.evaluate(({ snapshotId, sectionId }) => new Promise(resolve => window.handler({ type: 'SF_SCROLL_TO_SECTION', snapshotId, sectionId }, resolve)),
      { snapshotId: capture.snapshot.snapshotId, sectionId: comment.id })
    assert.equal(moved.ok, true)
    assert.equal(await page.locator(`${comment.selector}.scrollfact-active`).count(), 1)
    const highlighted = page.locator(`${comment.selector}.scrollfact-active`)
    const rect = await highlighted.boundingBox()
    assert.ok(rect && rect.width > 0 && rect.height > 0)
    assert.equal(await highlighted.evaluate(el => getComputedStyle(el).backgroundColor), 'rgb(239, 244, 250)')
  }
  await page.evaluate(({ snapshotId, sectionId }) => new Promise(resolve => window.handler({ type: 'SF_SCROLL_TO_SECTION', snapshotId, sectionId }, resolve)),
    { snapshotId: capture.snapshot.snapshotId, sectionId: parsed.comments[0].id })
  await page.locator('#parent-body').evaluate(el => {
    const replacement = el.cloneNode(true)
    replacement.classList.remove('scrollfact-active')
    el.replaceWith(replacement)
  })
  await page.waitForFunction(() => document.querySelector('#parent-body')?.classList.contains('scrollfact-active'))
  // The source DOM remains intact; the parent must still contain its independent reply.
  const parentText = await page.locator('#parent-body').textContent()
  assert.ok(parentText.includes('날짜도 지우면'), parentText)
  console.log('PASS: browser snapshot → real parser → all 3 comment anchors, styled manual highlights, parent rerender restoration, intact nested reply and quoted markup')
} finally {
  await browser.close()
  await fs.rm(dir, { recursive: true, force: true })
}
