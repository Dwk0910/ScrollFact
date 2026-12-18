import assert from 'node:assert/strict';
const {chromium}=await import(process.env.SCROLLFACT_PLAYWRIGHT_MODULE||'playwright');
const browser=await chromium.launch({headless:true,executablePath:process.env.SCROLLFACT_BROWSER_PATH});
try{
 const page=await browser.newPage({viewport:{width:1000,height:800}});
 await page.route('**/scroll-fixture',r=>r.fulfill({contentType:'text/html',body:`<!doctype html><meta charset="UTF-8"><link rel="stylesheet" href="/src/content/highlight.css"><style>body{margin:0;height:6000px}#article{margin:450px 80px 0;width:600px;font:20px/2 sans-serif}#nested{height:100px;overflow:auto;margin:20px 80px;width:600px}#nested p{height:250px}</style><article id="article">첫 문단입니다.<br><br>둘째 문단은 조건입니다.</article><div id="nested"><p id="inner">안쪽 스크롤의 문장입니다.</p></div>`}));
 await page.goto('http://127.0.0.1:5177/scroll-fixture');
 await page.evaluate(async()=>{
  // Exercise legacy overlay fallback independently of native text painting.
  window.Highlight=undefined;
  const {ParagraphTarget}=await import('/src/content/paragraphTarget.ts'),{sourceSegments}=await import('/src/content/sourceSegments.ts'),{interventionMarks}=await import('/src/content/interventionMarks.ts');
  const element=document.querySelector('#article'),segment=sourceSegments(element)[1];
  window.target=new ParagraphTarget(element,segment.range,segment.text);window.target.classList.toggle('scrollfact-active',true);
  window.marks=interventionMarks({sentences:[{sourceId:'p',quote:segment.text,status:'supported'},{sourceId:'n',quote:'안쪽 스크롤의 문장입니다.',status:'needs_verification'}]},new Map([['p',window.target],['n',document.querySelector('#inner')]]),()=>true);
 });
 await page.waitForTimeout(80);
 const stats=await page.evaluate(async()=>{
  const line=document.querySelector('.scrollfact-sentence-marks i'),overlay=document.querySelector('.scrollfact-range-overlay');let maxError=0;
  for(let i=0;i<24;i++){
   scrollTo(0,50+i*17);
   // Check immediately, BEFORE a scroll handler or animation-frame callback runs.
   const source=window.target.range.getBoundingClientRect(),mark=line.getBoundingClientRect(),bg=overlay.getBoundingClientRect();
   maxError=Math.max(maxError,Math.abs(mark.top-(source.bottom-1)),Math.abs(bg.top-(source.top-4)));
   await new Promise(requestAnimationFrame);
  }
  return {maxError,sameLine:line===document.querySelector('.scrollfact-sentence-marks i')};
 });
 assert.ok(stats.maxError<1,JSON.stringify(stats));assert.equal(stats.sameLine,true);
 await page.evaluate(()=>{document.querySelector('#nested').scrollTop=40});await page.waitForTimeout(60);
 assert.ok(await page.evaluate(()=>{const range=document.createRange();range.selectNodeContents(document.querySelector('#inner'));return Math.abs(document.querySelector('.scrollfact-sentence-marks i:last-child').getBoundingClientRect().top-(range.getBoundingClientRect().bottom-1))<1}));
 await page.evaluate(()=>{window.target.classList.remove('scrollfact-active');window.marks.dispose()});
 assert.equal(await page.locator('.scrollfact-range-overlay,.scrollfact-sentence-marks').count(),0);
 console.log('PASS 24 immediate scroll positions <1px drift, same underline nodes, nested scrolling, dispose');
}finally{await browser.close()}
