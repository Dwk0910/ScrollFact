import assert from 'node:assert/strict';
import {mkdir,readFile} from 'node:fs/promises';
const {chromium}=await import(process.env.SCROLLFACT_PLAYWRIGHT_MODULE||'playwright');
const output='/private/tmp/scrollfact-structured-reading';await mkdir(output,{recursive:true});
const original=JSON.parse(await readFile(new URL('../../tmp/guard-recovery/opinion100-review-input.json',import.meta.url),'utf8'));
const live=JSON.parse(await readFile(new URL('../../tmp/guard-recovery/context-structured-live.json',import.meta.url),'utf8'));
const browser=await chromium.launch({headless:true,executablePath:process.env.SCROLLFACT_BROWSER_PATH});
try{
 const page=await browser.newPage({viewport:{width:440,height:1000}}),errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.route('**/structured-fixture',r=>r.fulfill({contentType:'text/html',body:'<!doctype html><meta charset="UTF-8"><main id="root" style="padding:20px"></main>'}));
 await page.goto('http://127.0.0.1:5177/structured-fixture');
 await page.evaluate(async({original,live})=>{
  const {default:R}=await import('/@react-refresh');R.injectIntoGlobalHook(window);window.$RefreshReg$=()=>{};window.$RefreshSig$=()=>type=>type;window.__vite_plugin_react_preamble_installed__=true;
  const {default:React}=await import('/node_modules/.vite/deps/react.js'),{default:DOM}=await import('/node_modules/.vite/deps/react-dom_client.js'),{default:ContextGuard}=await import('/src/reader/ContextGuard.tsx'),{default:Perspectives}=await import('/src/reader/Perspectives.tsx');
  for(const css of ['style','reading','design','theme'])await import('/src/reader/'+css+'.css');await import('/src/theme/dark.css');
  const root=DOM.createRoot(document.querySelector('#root'));
  window.comparisonFixture=()=>{live.report.cards[0].layout.comparison=[{label:"자료실 이용",text:"이용 대상은 누구나예요.",sourceId:"p1"},{label:"자료 대출",text:"대출 대상은 회원이에요.",sourceId:"p2"}];window.showContext()};
  window.showContext=()=>root.render(React.createElement(ContextGuard,{report:live.report,passages:[{id:'p1',text:'누구나 자료실을 이용할 수 있습니다.'},{id:'p2',text:'외부인은 사전 신청을 해야 하며 자료 대출은 회원만 가능합니다.'}],active:0,jump:()=>{}}));
  window.showOpinions=()=>root.render(React.createElement(Perspectives,{analysis:{...original,blocks:original.sourceBlocks},opinionStatus:original.opinionStatus,labels:{},jump:()=>{}}));window.showContext();
 },{original,live});
 await page.locator('.guard-layout').first().waitFor();
 for(const p of live.report.cards.flatMap(c=>[...(c.layout?.comparison||[]),...(c.layout?.conditions||[])]))assert.ok(await page.getByText(p.text,{exact:true}).first().isVisible());
 assert.equal(await page.locator('.guard-reading-section[aria-label="핵심 해설"] details').count(),0);
 await page.screenshot({path:output+'/context.png',fullPage:true});
 await page.evaluate(()=>window.comparisonFixture());await page.locator('.guard-comparison>div').first().waitFor();
 const cols=await page.locator('.guard-comparison>div').evaluateAll(rows=>rows.map(r=>r.getBoundingClientRect().top));assert.equal(cols[0],cols[1]);
 await page.screenshot({path:output+'/comparison-layout-fixture.png',fullPage:true});
 await page.evaluate(()=>window.showOpinions());await page.locator('.stance-legend button').first().waitFor();
 for(const width of [440,320]){
  await page.setViewportSize({width,height:1000});
  assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  const bounds=await page.locator('.stance-legend button').evaluateAll(buttons=>buttons.map(b=>{const name=b.querySelector('span').getBoundingClientRect(),count=b.querySelector('strong').getBoundingClientRect();return{nameRight:name.right,countLeft:count.left,left:b.getBoundingClientRect().left}}));
  assert.ok(bounds.every(b=>b.nameRight<=b.countLeft));assert.equal(new Set(bounds.map(b=>b.left)).size,1);
  await page.screenshot({path:output+`/opinions-${width}.png`});
 }
 await page.evaluate(()=>document.documentElement.classList.add('night','dark-mode'));await page.screenshot({path:output+'/opinions-dark.png'});
 assert.deepEqual(errors,[]);console.log('PASS actual AI summary/comparison/conditions visible, original 100-comment long labels one column, no number collision at 440/320px, dark mode');
}finally{await browser.close()}
