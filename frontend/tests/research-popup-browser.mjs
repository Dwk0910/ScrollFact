import {mkdir} from 'node:fs/promises';
const {chromium}=await import(process.env.SCROLLFACT_PLAYWRIGHT_MODULE||'playwright');
const base=process.env.SCROLLFACT_DEV_URL||'http://127.0.0.1:5177';
const output=process.env.SCROLLFACT_QA_DIR||'/private/tmp/scrollfact-research-popup';await mkdir(output,{recursive:true});
import assert from 'node:assert/strict';
const browser=await chromium.launch({headless:true,executablePath:process.env.SCROLLFACT_BROWSER_PATH});
try{
 const page=await browser.newPage({viewport:{width:520,height:900},reducedMotion:'no-preference'}),errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.route('**/research-fixture',r=>r.fulfill({contentType:'text/html',body:'<!doctype html><meta charset="UTF-8"><main id="reading" class="reader-shell" style="padding:20px;margin-top:320px"></main><p id="source" style="position:absolute;top:0;left:0;z-index:1">주말 예약은 등록한 회원만 가능합니다.</p>'}));
 let verdict='supported',requests=0;
 await page.route('**/v1/analyses/fixture/research',async r=>{
  requests++;const {sourceId,quote}=r.request().postDataJSON();await new Promise(resolve=>setTimeout(resolve,150));
  const result={analysisId:'fixture',sourceId,quote,status:verdict,explanation:'읽은 자료의 대상과 조건을 대조한 결과입니다.',citations:[{url:'https://example.org/notice',title:'운영 공지',quote,relation:verdict==='supported'?'supports':'contradicts',sourceType:'primary_record'}],perspectives:[],readPageCount:1,verificationScope:'retrieved_excerpts'};
  await r.fulfill({contentType:'text/event-stream',body:'event: progress\ndata: '+JSON.stringify({message:'자료를 읽고 있어요.'})+'\n\nevent: result\ndata: '+JSON.stringify(result)+'\n\n'});
 });
 await page.goto(base+'/research-fixture');
 await page.evaluate(async()=>{
  const {default:R}=await import('/@react-refresh');R.injectIntoGlobalHook(window);window.$RefreshReg$=()=>{};window.$RefreshSig$=()=>type=>type;window.__vite_plugin_react_preamble_installed__=true;
  const {default:React}=await import('/node_modules/.vite/deps/react.js'),{default:DOM}=await import('/node_modules/.vite/deps/react-dom_client.js');
  const {default:ReadingFlow}=await import('/src/reader/ReadingFlow.tsx'),{useResearch}=await import('/src/reader/useResearch.ts'),{interventionMarks}=await import('/src/content/interventionMarks.ts'),{contextGroups}=await import('/src/reader/contextGroups.ts');
  await import('/src/reader/style.css');await import('/src/reader/design.css');await import('/src/reader/reading.css');await import('/src/reader/theme.css');await import('/src/reader/motion.css');
  const passages=Array.from({length:12},(_,i)=>({id:'p'+(i+1),text:i===1?'주말 예약은 등록한 회원만 가능합니다.':'본문 '+(i+1)}));
  const card={id:'c1',kind:'condition',heading:'주말 예약의 조건',anchor:{sourceId:'p1',quote:'본문 1'},related:[{sourceId:'p2',quote:passages[1].text},{sourceId:'p12',quote:'본문 12'}],explanation:'주말 예약에는 회원 등록 조건이 있어요.',boundary:''};
  window.localGroups=contextGroups([card],passages).map(g=>g.sourceIds);
  const original={analysisId:'fixture',document:{url:'https://example.test'},passages,overview:'도서관 운영 안내입니다.',sourceBlocks:[{id:'p12',checks:[{quote:'본문 12',status:'opinion',evidence:[]}]}],contextGuard:{status:'completed',cards:[card]}};
  const {originalInterventions}=await import('/src/reader/interventions.ts');
  const proposal=document.createElement('p');proposal.textContent=passages[11].text;proposal.id='proposal';document.body.append(proposal);
  interventionMarks(originalInterventions(original),new Map([['p12',proposal]]),()=>true);
  let marks;function App(){const research=useResearch(location.origin,'fixture','same',(result)=>{marks?.dispose();marks=interventionMarks({sentences:[result]},new Map([['p2',document.querySelector('#source')]]),()=>true)});return React.createElement(ReadingFlow,{original,progress:{phase:'completed'},busy:false,active:window.active??0,atStart:window.atStart??false,jump:()=>{},research});}
  const root=DOM.createRoot(document.querySelector('#reading'));window.show=()=>root.render(React.createElement(React.Profiler,{id:'reader',onRender:()=>window.committed?.()},React.createElement(App,{key:window.generation||0})));window.show();
 });
 assert.deepEqual(await page.evaluate(()=>window.localGroups),[['p1','p2'],['p12']]);
 const quote=page.locator('.guard-related .research-underline').first();await quote.waitFor();
 assert.equal(await quote.evaluate(e=>getComputedStyle(e).textDecorationColor),'rgb(139, 149, 165)');
 assert.equal(await page.locator('.research-panel').count(),0);
 const purple='rgb(137, 84, 223)';
 const proposal=page.locator('.guard-related .research-underline').last();
 assert.equal(await proposal.evaluate(e=>getComputedStyle(e).textDecorationColor),purple);
 assert.equal(await page.locator('.judgment-legend span').last().textContent(),'의견·제안');
 assert.equal(await page.evaluate(()=>{
  const name=[...CSS.highlights.keys()].find(n=>n.endsWith('-opinion'));
  return getComputedStyle(document.querySelector('#proposal'),'::highlight('+name+')').textDecorationColor;
 }),purple);
 await proposal.click();await page.locator('.research-label.opinion').waitFor();
 await page.keyboard.press('Escape');await page.getByRole('dialog').waitFor({state:'detached'});

 // The same card spans two distant groups. Changes inside one group and gaps
 // must keep its animation, even while the next scroll is already arriving.
 const move=active=>page.evaluate(async active=>{
  await new Promise((resolve,reject)=>{
   const timer=setTimeout(()=>reject(Error('ReadingFlow did not commit')),2000);
   window.committed=()=>{clearTimeout(timer);resolve()};window.active=active;window.show();
  });
  const card=document.querySelector('.guard-card');
  const animation=card.getAnimations().find(a=>a.id==='sf-reading');
  const previous=window.motion;window.motion=animation;
  return {same:!!animation&&animation===previous,oldStopped:previous?.playState==='idle',
   y:animation?new DOMMatrix(animation.effect.getKeyframes()[0].transform).m42:0,
   duration:animation?.effect.getTiming().duration,position:document.querySelector('.guard-position i').style.transform};
 },active);
 const down=await move(11);assert.ok(down.y>0,JSON.stringify(down));assert.equal(down.position,'translateX(100%)');
 const up=await move(0);assert.ok(up.y<0&&up.duration<down.duration&&up.oldStopped);
 await page.evaluate(()=>window.motion.pause());
 assert.ok((await move(1)).same);assert.ok((await move(6)).same);
 await page.emulateMedia({reducedMotion:'reduce'});assert.equal((await move(11)).y,0);
 await page.emulateMedia({reducedMotion:'no-preference'});await move(0);await page.waitForTimeout(400);

 for(const [status,color] of [['supported','rgb(23, 131, 74)'],['contradicted','rgb(195, 85, 96)'],['uncertain','rgb(201, 163, 43)'],['overstated','rgb(216, 138, 55)']]){
  verdict=status;

  await quote.click();await page.getByRole('dialog').waitFor();await page.waitForTimeout(50);
  const bounds=await page.getByRole('dialog').boundingBox(),anchor=await quote.boundingBox();assert.ok(bounds.width<=320);assert.ok(bounds.height<=320);assert.ok(bounds.y+bounds.height<=anchor.y || anchor.y<bounds.height+20);assert.equal(await page.getByRole('dialog').getAttribute('aria-modal'),'false');
  await page.getByRole('button',{name:'AI Research',exact:true}).click();
  await page.getByText('읽은 자료의 대상과 조건을 대조한 결과입니다.').waitFor();
  await quote.evaluate(async e=>{await Promise.all(e.getAnimations().map(a=>a.finished))});
  assert.equal(await quote.evaluate(e=>getComputedStyle(e).textDecorationColor),color);
  const native=await page.evaluate(status=>{const name=[...CSS.highlights.keys()].find(n=>n.startsWith('scrollfact-')&&n.endsWith('-'+status));if(!name)return null;const style=getComputedStyle(document.querySelector('#source'),'::highlight('+name+')');return {color:style.textDecorationColor,width:style.textDecorationThickness}},status);
  assert.equal(native?.color,color);if(status==='supported')assert.equal(native.width,'3px');
  await page.screenshot({path:output+'/research-popup.png'});
  await page.keyboard.press('Escape');await page.getByRole('dialog').waitFor({state:'detached'});
  const count=requests;await quote.click();assert.equal(requests,count);await page.getByRole('button',{name:'리서치 닫기'}).click();
  const before=await page.locator('#reading').innerText();await page.evaluate(()=>{window.active=1;window.show()});await page.waitForTimeout(60);assert.equal(await page.locator('#reading').innerText(),before);
  await page.evaluate(()=>{window.active=5;window.show()});await page.waitForTimeout(60);assert.equal(await page.locator('#reading').innerText(),before);
  await page.evaluate(()=>{window.atStart=true;window.show()});await page.waitForTimeout(60);assert.equal(await page.locator('.guard-card').count(),0);
  await page.evaluate(()=>{window.active=0;window.atStart=false;window.generation=(window.generation||0)+1;window.show()});await page.waitForTimeout(60);
 }
 assert.deepEqual(errors,[]);console.log('PASS directional motion, rapid reversal, reduced motion, purple opinion marks, real quote click, SSE result, all four completed verdict colors + unchecked gray, popup reopen without request, Escape/focus, local grouping, retained card, overview only');
}finally{await browser.close()}
