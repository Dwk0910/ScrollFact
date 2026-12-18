// Production React components with controlled progressive snapshots; no provider calls.
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
const { chromium } = await import(process.env.SCROLLFACT_PLAYWRIGHT_MODULE || 'playwright')
const browser = await chromium.launch({ executablePath: process.env.SCROLLFACT_BROWSER_PATH, headless: true })
const output = process.env.SCROLLFACT_QA_DIR || '/private/tmp/scrollfact-context-preview'
await fs.mkdir(output, {recursive:true})
await fs.rm(`${output}/result.json`, {force:true})
try {
 const page = await browser.newPage({viewport:{width:420,height:1000},reducedMotion:'reduce'})
 const errors=[];page.on('pageerror',e=>errors.push(e.message))
 await page.route('**/context-preview-fixture',r=>r.fulfill({contentType:'text/html',body:'<!doctype html><html lang="ko"><meta charset="UTF-8"><title>Context preview check</title><body><div id="preview"></div></body></html>'}))
 await page.goto('http://127.0.0.1:5173/context-preview-fixture')
 await page.evaluate(async()=>{
  const runtime=await import('/@react-refresh');runtime.default.injectIntoGlobalHook(window)
  window.$RefreshReg$=()=>{};window.$RefreshSig$=()=>type=>type;window.__vite_plugin_react_preamble_installed__=true
  const ReactModule=await import('/node_modules/.vite/deps/react.js'),React=ReactModule.default||ReactModule
  const domModule=await import('/node_modules/.vite/deps/react-dom_client.js'),{createRoot}=domModule.default||domModule
  const {default:LoadingProgress}=await import('/src/reader/LoadingProgress.tsx')
  const {default:ContextGuard}=await import('/src/reader/ContextGuard.tsx')
  await import('/src/reader/style.css');await import('/src/reader/reading.css');await import('/src/reader/design.css')
  document.body.style.margin='0';document.getElementById('preview').style.cssText='max-width:420px;margin:auto;min-height:100vh;background:white'
  const passages=[{id:'s1',selector:'#one',text:'회원은 공간을 예약할 수 있습니다.'},{id:'s2',selector:'#two',text:'주말 예약은 별도 요금제 가입자에게 제공됩니다.'},{id:'s3',selector:'#three',text:'예약 변경은 이용 하루 전까지 가능합니다.'}]
  const units=[{id:'unit-1',title:'공간 예약 안내',sourceIds:passages.map(p=>p.id),paragraphs:[{sourceIds:passages.map(p=>p.id),text:'회원은 공간을 예약할 수 있어요. 주말 예약과 예약 변경에는 각각 조건이 있어요.'}]}]
  const card={id:'c1',kind:'condition',heading:'주말 예약의 조건',anchor:{sourceId:'s1',quote:passages[0].text},related:[{sourceId:'s2',quote:passages[1].text}],explanation:'주말에 예약하려면 **별도 요금제**에 가입해야 해요.',boundary:'연결된 원문을 함께 읽어보세요.'}
  const second={...card,id:'c2',heading:'예약 변경의 시점',related:[{sourceId:'s3',quote:passages[2].text}],explanation:'예약을 바꾸려면 이용 하루 전까지 변경해야 해요.'}
  const root=createRoot(document.getElementById('preview'));window.cancelled=0
  window.renderProgress=(count,contextDraft=null)=>root.render(React.createElement(LoadingProgress,{cancel:()=>window.cancelled++,progress:{phase:'summarizing',contextDraft,detail:{operation:'reading_context',stage:'requesting',paragraphs:3,comments:0,commentAreaDetected:false,images:0,imagesCompleted:0,imagesFailed:0,attempt:1,maxAttempts:2,retryAt:0},preview:{revision:count+1,document:{url:'https://example.org/reservation',title:'공간 예약'},passages,readingUnits:units,contextGuard:count?{status:'partial',rejected:0,cards:count===1?[card]:[card,second],coverage:{method:'model_review',reviewedSourceIds:[],unreviewedSourceIds:['$title','s1','s2','s3']}}:null}}}))
  window.renderNavigation=()=>{
   const navigationCards=[{...card,id:'title',heading:'제목에서 연결한 조건',anchor:{sourceId:'$title',quote:'공간 예약'}},card,{...second,anchor:{sourceId:'s3',quote:passages[2].text},related:[{sourceId:'s2',quote:passages[1].text}]}]
   const render=active=>{window.activePreview=active;root.render(React.createElement(ContextGuard,{report:{status:'completed',cards:navigationCards,rejected:0},passages,active,jump:id=>render(passages.findIndex(p=>p.id===id))}))}
   render(0)
  }
  window.renderSameParagraph=()=>{
   const text='회원은 공간을 예약할 수 있습니다. 주말 예약은 별도 요금제 가입자에게 제공됩니다.'
   root.render(React.createElement(ContextGuard,{report:{status:'completed',cards:[{...card,related:[{sourceId:'s1',quote:passages[1].text}]}],rejected:0},passages:[{id:'s1',text}],active:0,jump:()=>{}}))
  }
  window.renderProgress(0)
 })
 await page.getByRole('heading',{name:'공간 예약 안내',exact:true}).waitFor()
 assert.equal(await page.locator('.guard-card').count(),0)
 await page.evaluate(()=>window.renderProgress(0,{revision:1,stage:'context-review',text:'**주말 예약**은'}))
 await page.getByRole('heading',{name:'맥락 안내 작성 중',exact:true}).waitFor()
 assert.equal(await page.locator('.context-streaming-draft strong').textContent(),'주말 예약')
 assert.equal(await page.getByRole('heading',{name:'공간 예약 안내',exact:true}).count(),1,'body preview must coexist with a context draft')
 assert.equal(await page.locator('.guard-card,.context-streaming-draft mark').count(),0,'draft must not become a card or highlight')
 await page.evaluate(()=>window.renderProgress(0,{revision:1,stage:'context-review',text:'**주말 예약**은 별도 요금제 가입이 필요해요.\n\n[원문](https://invented.example/claim)과 <https://invented.example/detail>을 확인해요.'}))
 await page.waitForFunction(()=>document.querySelector('.context-streaming-draft')?.textContent.includes('별도 요금제 가입이 필요해요.'))
 assert.equal(await page.locator('.context-streaming-draft a,.context-streaming-draft button').count(),0,'provisional URLs are not actionable')
 assert.equal(await page.locator('.context-streaming-draft .streaming-caret').count(),1)
 const draftHeading=await page.locator('.context-streaming-draft h2').evaluate(el=>({font:getComputedStyle(el).fontSize,top:el.getBoundingClientRect().top}))
 assert.equal(draftHeading.font,'14px')
 assert.ok(draftHeading.top<1000,'active generation should remain visible above the completed body preview')
 await page.screenshot({path:`${output}/context-draft-420.png`,fullPage:true})
 await page.setViewportSize({width:360,height:900})
 assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth),true,'draft must not overflow the narrow side panel')
 await page.screenshot({path:`${output}/context-draft-360.png`,fullPage:true})
 await page.evaluate(()=>window.renderProgress(0,{revision:2,stage:'context-repair',text:''}))
 await page.waitForFunction(()=>document.querySelector('.context-streaming-draft .reader-markdown')?.textContent==='')
 assert.equal(await page.locator('.context-streaming-draft .streaming-caret').count(),1)
 await page.evaluate(()=>window.renderProgress(0,{revision:2,stage:'context-repair',text:'다시 확인한 안내예요.'}))
 await page.waitForFunction(()=>document.querySelector('.context-streaming-draft')?.textContent.includes('다시 확인한 안내예요.'))
 assert.equal((await page.locator('.context-streaming-draft').textContent()).includes('별도 요금제 가입이 필요해요.'),false)
 await page.evaluate(()=>window.renderProgress(0,null))
 await page.waitForFunction(()=>document.querySelector('.context-streaming-draft')===null)
 assert.equal(await page.getByRole('heading',{name:'공간 예약 안내',exact:true}).count(),1)
 await page.setViewportSize({width:420,height:1000})
 await page.evaluate(()=>window.renderProgress(1))
 await page.getByRole('heading',{name:'주말 예약의 조건',exact:true}).waitFor()
 await page.locator('.guard-details summary').click()
 assert.equal(await page.locator('.guard-details[open]').count(),1)
 await page.evaluate(()=>window.renderProgress(2))
 await page.getByRole('heading',{name:'예약 변경의 시점',exact:true}).waitFor()
 assert.equal(await page.locator('.guard-card').count(),2)
 assert.equal(await page.locator('.guard-details[open]').count(),1,'a later snapshot must not collapse already opened source details')
 assert.equal(await page.getByRole('heading',{name:'공간 예약 안내',exact:true}).count(),1)
 assert.equal(await page.getByRole('button',{name:/원문으로 이동|이전 연결 안내|다음 연결 안내/}).count(),0)
 assert.equal(await page.locator('.guard-explanation strong').first().textContent(),'별도 요금제')
 await page.screenshot({path:`${output}/progressive-context-420.png`,fullPage:true})
 await page.setViewportSize({width:360,height:900})
 assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth),true,'narrow side panel must not overflow horizontally')
 await page.getByRole('button',{name:'분석 중단',exact:true}).click()
 assert.equal(await page.evaluate(()=>window.cancelled),1)
 await page.evaluate(()=>window.renderNavigation())
 await page.getByRole('button',{name:'다음 연결 안내',exact:true}).click()
 assert.equal(await page.evaluate(()=>window.activePreview),2,'title and first-paragraph anchors share one navigation destination')
 await page.getByRole('button',{name:'다음 연결 안내',exact:true}).click()
 assert.equal(await page.evaluate(()=>window.activePreview),0)
 await page.evaluate(()=>window.renderSameParagraph())
 await page.waitForFunction(()=>document.querySelectorAll('.guard-card').length===1)
 await page.locator('.guard-details summary').click()
 assert.ok((await page.locator('.guard-details').textContent()).includes('주말 예약은 별도 요금제 가입자에게 제공됩니다.'))
 assert.deepEqual(errors,[])
 await fs.writeFile(`${output}/result.json`,JSON.stringify({status:'passed',scope:'production React components in Chrome; controlled snapshots; no model or live analysis call',checks:['body shown before cards','context draft coexists with body and grows','draft Markdown renders without clickable URLs, cards or highlights','14px draft heading','empty revision resets and null clears draft','360px draft no overflow','checked cards append','expanded source details preserved','no unavailable source jump buttons','Markdown rendered','360px no horizontal overflow','cancel action','title and first paragraph do not trap navigation','same-paragraph counterpart remains readable','no browser exceptions'],screenshots:[`${output}/context-draft-420.png`,`${output}/context-draft-360.png`,`${output}/progressive-context-420.png`]},null,2))
 console.log('PASS progressive Context Guard preview, narrow panel, source details, cancellation')
} finally {await browser.close()}
