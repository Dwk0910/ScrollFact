import {mkdir} from 'node:fs/promises';
import assert from 'node:assert/strict';
const {chromium}=await import(process.env.SCROLLFACT_PLAYWRIGHT_MODULE||'playwright');
const output='/private/tmp/scrollfact-context-readability';await mkdir(output,{recursive:true});
const browser=await chromium.launch({headless:true,executablePath:process.env.SCROLLFACT_BROWSER_PATH});
try {
 const page=await browser.newPage({viewport:{width:440,height:940}}),errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.route('**/readability-fixture',r=>r.fulfill({contentType:'text/html',body:'<!doctype html><meta charset="UTF-8"><main id="root" style="padding:20px"></main>'}));
 await page.goto('http://127.0.0.1:5177/readability-fixture');
 await page.evaluate(async()=>{
  const {default:R}=await import('/@react-refresh');R.injectIntoGlobalHook(window);window.$RefreshReg$=()=>{};window.$RefreshSig$=()=>type=>type;window.__vite_plugin_react_preamble_installed__=true;
  const {default:React}=await import('/node_modules/.vite/deps/react.js'),{default:DOM}=await import('/node_modules/.vite/deps/react-dom_client.js'),{default:ContextGuard}=await import('/src/reader/ContextGuard.tsx');
  await import('/src/theme/dark.css');
  for(const css of ['style','design','reading','theme'])await import('/src/reader/'+css+'.css');
  // Reproduce the reported repeated explanation without another model call.
  const card={id:'first',kind:'condition',heading:'13세 범죄가 모두 형사처벌된다고 볼 수 없어요',anchor:{sourceId:'p1',quote:'열세 살의 범죄는 모두 형사책임을 물을 수 있게 하는 걸로 결정됐습니다.'},related:[{sourceId:'p2',quote:'다만 공소청 검사가 범죄의 중대성에 따라 기소 여부를 결정할 수 있습니다.'}],explanation:'만 13세 범죄는 형사책임 대상이 될 수 있지만, 검사가 범죄의 중대성에 따라 기소 여부를 결정할 수 있다고 설명되어 있어요. 모든 범죄가 자동으로 처벌된다는 인상을 피하려면 이 기소 재량 조건이 필요해요. 실제 처벌은 극히 일부 중범죄 위주로 이뤄질 것으로 예상된다고 법무부 차관 발언에서 언급돼요. 형사처벌 범위를 넓힌 결정의 주체는 촉법소년에서 제외되는 열세 살이에요. 10대 전체나 다른 연령대를 통틀어 형사처벌 대상이 됐다는 의미가 아니에요.',boundary:'형사책임을 물을 수 있다는 것과 실제 기소·처벌은 구분해서 읽어야 해요.'};
  const additions=['만 13세를 촉법소년에서 제외해 형사책임을 물을 수 있게 했다고 해도, 기소 여부는 검사가 결정할 수 있습니다.','만 13세 범죄가 모두 형사처벌 대상으로 보이지만 기소 여부를 결정할 수 있다는 예외가 있어요.','범죄 중대성을 따져 일부만 연령을 낮추자는 당초 논의와 달리 일률 하향을 선택했습니다.'];
  const cards=[card,...additions.map((explanation,i)=>({...card,id:'extra'+i,explanation}))];
  window.jumpTo=null;DOM.createRoot(document.querySelector('#root')).render(React.createElement(ContextGuard,{report:{status:'completed',cards},passages:[{id:'p1',text:card.anchor.quote},{id:'p2',text:card.related[0].quote}],active:0,jump:id=>{window.jumpTo=id}}));
 });
 await page.locator('.guard-card').waitFor();
 assert.equal(await page.locator('.guard-card').count(),1);
 assert.equal(await page.locator('.guard-additions').getAttribute('open'),null);
 assert.equal(await page.locator('.guard-reading-section[aria-label="핵심 해설"] .guard-key-points').first().locator('> .reader-markdown').count(),2);
 const initial=await page.locator('.guard-card').boundingBox();assert.ok(initial.height<850,JSON.stringify(initial));
 await page.screenshot({path:output+'/light.png',fullPage:true});
 await page.getByText('해설 더 보기',{exact:true}).first().click();
 assert.ok(await page.getByText('10대 전체나 다른 연령대를 통틀어 형사처벌 대상이 됐다는 의미가 아니에요.',{exact:true}).isVisible());
 await page.getByText('추가 해설 3개',{exact:true}).click();assert.ok(await page.getByText('범죄 중대성을 따져 일부만 연령을 낮추자는 당초 논의와 달리 일률 하향을 선택했습니다.',{exact:true}).isVisible());
 await page.getByRole('button',{name:'2문단 원문으로 이동'}).click();assert.equal(await page.evaluate(()=>window.jumpTo),'p2');
 await page.evaluate(()=>document.querySelectorAll('details').forEach(d=>d.open=false));
 await page.setViewportSize({width:320,height:900});
 assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
 await page.screenshot({path:output+'/narrow.png',fullPage:true});
 await page.evaluate(()=>document.documentElement.classList.add('night','dark-mode'));
 await page.screenshot({path:output+'/dark.png',fullPage:true});
 assert.deepEqual(errors,[]);console.log('PASS bounded initial card, expanded complete content, recovery notes separated, source navigation, 320px overflow, light/dark screenshots');
} finally {await browser.close()}
