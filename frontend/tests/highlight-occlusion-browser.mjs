import assert from 'node:assert/strict';
import {mkdir} from 'node:fs/promises';
const {chromium}=await import(process.env.SCROLLFACT_PLAYWRIGHT_MODULE||'playwright');
const browser=await chromium.launch({headless:true,executablePath:process.env.SCROLLFACT_BROWSER_PATH});
const output='/private/tmp/scrollfact-highlight-occlusion';await mkdir(output,{recursive:true});
try{
 const page=await browser.newPage({viewport:{width:1000,height:800}});
 await page.route('**/occlusion-fixture',r=>r.fulfill({contentType:'text/html',body:`<!doctype html><meta charset="UTF-8"><link rel="stylesheet" href="/src/content/highlight.css"><style>body{margin:0;height:5000px;font:22px/2 sans-serif}header{position:fixed;z-index:20;top:0;left:0;width:100%;height:150px;background:white;border-bottom:1px solid #ddd}header h1{margin:20px 80px;font-size:36px}article{margin:350px 80px 0;width:700px;position:relative;z-index:1;background:white}#article{line-height:2}</style><header><h1>N 뉴스</h1></header><article id="article">첫 번째 문장은 고정 바 뒤에 가려져야 합니다.<br><br>두 번째 문장은 원문 아래에 밑줄이 보여야 합니다.</article>`}));
 await page.goto('http://127.0.0.1:5177/occlusion-fixture');
 await page.evaluate(async()=>{
  const {interventionMarks}=await import('/src/content/interventionMarks.ts'),{sourceSegments}=await import('/src/content/sourceSegments.ts'),{ParagraphTarget}=await import('/src/content/paragraphTarget.ts');
  const element=document.querySelector('#article'),segments=sourceSegments(element);
  const targets=new Map(segments.map((s,i)=>['p'+i,new ParagraphTarget(element,s.range,s.text)]));
  window.shown=true;window.targets=targets;targets.get('p0').classList.toggle('scrollfact-active',true);
  window.marks=interventionMarks({sentences:segments.map((s,i)=>({sourceId:'p'+i,quote:s.text,status:'supported'}))},targets,()=>window.shown);
 });
 await page.waitForTimeout(80);
 assert.equal(await page.locator('.scrollfact-sentence-marks i').count(),0);
 const names=await page.evaluate(()=>[...CSS.highlights.keys()].filter(n=>n.startsWith('scrollfact-')));assert.equal(names.length,1);
 // Source in its own positive stacking context remains visibly underlined.
 const bodyClip={x:70,y:350,width:720,height:150};
 const on=await page.screenshot({clip:bodyClip});
 await page.evaluate(()=>{window.shown=false;window.marks.draw()});
 const off=await page.screenshot({clip:bodyClip});assert.notDeepEqual(on,off);
 await page.evaluate(()=>{window.shown=true;window.marks.draw()});
 for(const position of ['fixed','sticky']){
  await page.evaluate(position=>{document.querySelector('header').style.position=position;scrollTo(0,0)},position);
  // Move first marked line entirely behind the opaque header, second below it.
  await page.evaluate(()=>scrollBy(0,window.targets.get('p0').range.getBoundingClientRect().top-80));
  await page.waitForTimeout(50);
  const clip={x:0,y:0,width:1000,height:150};const withMarks=await page.screenshot({clip});
  await page.evaluate(()=>{window.shown=false;window.marks.draw();window.targets.get('p0').classList.remove('scrollfact-active')});
  const withoutMarks=await page.screenshot({clip});assert.deepEqual(withMarks,withoutMarks,position+' header pixels must be unchanged');
  await page.evaluate(()=>{window.shown=true;window.marks.draw();window.targets.get('p0').classList.toggle('scrollfact-active',true)});
  await page.screenshot({path:output+'/'+position+'.png'});
 }
 const stable=await page.evaluate(async()=>{const name=[...CSS.highlights.keys()].find(n=>n.startsWith('scrollfact-')),highlight=CSS.highlights.get(name);for(let i=0;i<20;i++){scrollBy(0,9);await new Promise(requestAnimationFrame)}return CSS.highlights.get(name)===highlight});assert.equal(stable,true);
 await page.evaluate(()=>{window.marks.dispose();window.targets.get('p0').classList.remove('scrollfact-active')});assert.equal(await page.evaluate(()=>[...CSS.highlights.keys()].filter(n=>n.startsWith('scrollfact-')).length),0);
 console.log('PASS visible native underline, fixed/sticky header pixel equality, positive article stacking context, stable highlight through scroll, disposal');
}finally{await browser.close()}
