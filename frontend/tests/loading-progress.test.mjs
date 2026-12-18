import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
import test from 'node:test'
import vm from 'node:vm'
import ts from 'typescript'
import * as React from 'react'
import * as ReactDOM from 'react-dom'
import * as jsxRuntime from 'react/jsx-runtime'
import {renderToStaticMarkup} from 'react-dom/server'
import * as icons from 'lucide-react'
import Markdown from 'react-markdown'
import remarkGfm from 'remark-gfm'

// Render the actual components and Markdown sanitizer. CSS layout and browser
// animation are not asserted by this server-rendered regression.
const components=new Map()
function component(name){
 if(components.has(name))return components.get(name)
 const source=readFileSync(new URL(`../src/reader/${name}.tsx`,import.meta.url),'utf8')
 const code=ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.CommonJS,jsx:ts.JsxEmit.ReactJSX,target:ts.ScriptTarget.ES2022,esModuleInterop:true}}).outputText
 const module={exports:{}}
 const require=id=>{
  if(id==='../shared/judgments')return {judgments:{unchecked:{label:'확인하지 않음',color:'#8b95a5'}}}
  if(id==='./useResearch')return {researchKey:(id,quote)=>JSON.stringify([id,quote])}
  if(['./opinionGroups','./contextGroups','./opinionOverview','./contextPresentation','../pico/protocol'].includes(id)){
   const source=readFileSync(new URL(`../src/reader/${id}.ts`,import.meta.url),'utf8')
   const nested={exports:{}}
   vm.runInNewContext(ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText,{module:nested,exports:nested.exports})
   return nested.exports
  }
  if(id==='react')return React
  if(id==='react-dom')return ReactDOM
  if(id==='react/jsx-runtime')return jsxRuntime
  if(id==='lucide-react')return icons
  if(id==='react-markdown')return {__esModule:true,default:Markdown}
  if(id==='remark-gfm')return {__esModule:true,default:remarkGfm}
  if(id.endsWith('.css'))return {}
  if(id.startsWith('./'))return {__esModule:true,default:component(id.slice(2))}
  throw new Error(`Unexpected component import ${id}`)
 }
 vm.runInNewContext(code,{module,exports:module.exports,require,Date,setInterval,clearInterval},{filename:name})
 components.set(name,module.exports.default)
 return module.exports.default
}
const LoadingProgress=component('LoadingProgress')
const ReadingFlow=component('ReadingFlow')
const preview={overview:'신청 대상과 이용 조건을 안내하는 글이에요.',revision:1,document:{url:'https://example.test',title:'원문'},passages:[{id:'p1',selector:'p',text:'신청할 수 있어요.'},{id:'p2',selector:'p+p',text:'회원만 신청할 수 있어요.'}],readingUnits:[{id:'u1',title:'신청 조건',sourceIds:['p1','p2'],paragraphs:[{text:'회원은 신청할 수 있어요.',sourceIds:['p1','p2']}]}]}
const render=(progress,atStart=false,busy=true)=>renderToStaticMarkup(React.createElement(ReadingFlow,{progress,preview:progress.preview,original:null,atStart,active:0,busy,jump:()=>{}}))

test('loading is an inline status with no spinner, screen replacement, steps, or disabled controls',()=>{
 const html=renderToStaticMarkup(React.createElement(LoadingProgress,{progress:{phase:'summarizing'},cancel:()=>{}}))
 assert.match(html,/role="status"/);assert.match(html,/status-shimmer/)
 assert.doesNotMatch(html,/<main|<svg|spinner|loading-steps|aria-busy|disabled|먼저 읽는/)
})
test('top shows only the overview; reading a paragraph shows its links with live navigation',()=>{
 const contextGuard={status:'partial',cards:[{id:'c1',kind:'condition',heading:'회원 조건을 함께 읽어요',anchor:{sourceId:'p1',quote:'신청할 수 있어요.'},related:[{sourceId:'p2',quote:'회원만 신청할 수 있어요.'}],explanation:'신청 대상은 회원이에요.',boundary:''}],rejected:0}
 const p={phase:'summarizing',preview:{...preview,contextGuard}}
 const top=render(p,true,false)
 assert.match(top,/글 전체 맥락/);assert.match(top,/신청 대상과 이용 조건/);assert.doesNotMatch(top,/문단 맥락/);assert.doesNotMatch(top.split('<div class="flow-intervention">')[0],/회원은 신청할 수 있어요/)
 const reading=render(p,false,false)
 assert.match(reading,/회원 조건을 함께 읽어요/);assert.match(reading,/2문단 원문으로 이동/);assert.doesNotMatch(reading,/disabled|글 전체 맥락/)
})
test('provisional text clears on retry and never replaces validated overview or creates a card',()=>{
 const p={phase:'summarizing',preview,contextDraft:{revision:1,stage:'context-review',text:'**작성 중인 연결**'},draft:{revision:1,text:'이전 해설 초안'}}
 assert.match(render(p),/<strong>작성 중인 연결<\/strong>/)
 assert.doesNotMatch(render(p,true).split('<div class="flow-intervention">')[0],/이전 해설 초안|작성 중인 연결/)
 assert.doesNotMatch(render(p,true),/회원은 신청할 수 있어요/)
 const cleared=render({...p,contextDraft:null})
 assert.doesNotMatch(cleared,/작성 중인 연결|guard-card/)
})
test('streamed Markdown cannot inject HTML, images, or clickable invented URLs',()=>{
 const text='안내\n\n<script>alert(1)</script>\n\n![그림](https://example.test/a.png)\n\n[원문](https://invented.example/claim) [실행](javascript:alert(3))'
 const html=render({phase:'summarizing',preview,contextDraft:{revision:1,stage:'context-review',text}},false)
 assert.match(html,/안내/);assert.match(html,/원문/)
 assert.doesNotMatch(html,/<script|<img|javascript:|<a\b|href=/)
 const complete=renderToStaticMarkup(React.createElement(component('ReaderMarkdown'),{text:'[원문](https://example.test)'}))
 assert.match(complete,/<a href=/)
})

test('finished partial analysis shows available overview and concrete failure instead of pretending to load',()=>{
 const original={...preview,contextGuard:{status:'partial',cards:[],rejected:0},issues:[{stage:'context',code:'provider_failed',providerHttpStatus:413,message:'Groq HTTP 413 · 입력 한도 초과'}]}
 const html=renderToStaticMarkup(React.createElement(ReadingFlow,{original,progress:{phase:'summarizing'},busy:false,atStart:false,active:0,jump:()=>{}}))
 assert.match(html,/신청 대상과 이용 조건/);assert.doesNotMatch(html,/guard-status|notice/)
 assert.doesNotMatch(html,/일부 맥락 확인 중|status-shimmer|작성 중/)
})
test('inline loading shows elapsed seconds without adding a blocking screen',()=>{
 const html=renderToStaticMarkup(React.createElement(LoadingProgress,{progress:{phase:'summarizing'},startedAt:Date.now()-12000,cancel:()=>{}}))
 assert.match(html,/12초/);assert.doesNotMatch(html,/spinner|disabled|<main/)
})

test('quiet paragraphs show the existing orientation and actual context destinations without inventing a verdict',()=>{
 const original={...preview,contextGuard:{status:'completed',cards:[{id:'c2',kind:'condition',heading:'주말 운영 조건',anchor:{sourceId:'p2',quote:'회원만 신청할 수 있어요.'},related:[],explanation:'안내',boundary:''}],rejected:0}}
 const html=renderToStaticMarkup(React.createElement(ReadingFlow,{original,progress:{phase:'summarizing'},busy:false,atStart:false,active:0,jump:()=>{}}))
 assert.match(html,/글 전체 맥락/);assert.match(html,/신청 대상과 이용 조건/);assert.doesNotMatch(html,/함께 읽을 대목|주말 운영 조건/)
 assert.doesNotMatch(html,/할 게 없|문제가 없|사실입니다|guard-card|읽는 중/)
 const none=renderToStaticMarkup(React.createElement(ReadingFlow,{original:{...original,contextGuard:{status:'completed',cards:[],rejected:0}},progress:{phase:'summarizing'},busy:false,atStart:false,active:0,jump:()=>{}}))
 assert.match(none,/글 전체 맥락/);assert.doesNotMatch(none,/함께 읽을 대목|분석을 완료하지 못/)
})


test('rate-limited opinions retain every original comment without inventing a distribution',()=>{
 const html=renderToStaticMarkup(React.createElement(component('Perspectives'),{opinionStatus:'not_analyzed',issue:{stage:'opinions',code:'provider_failed',message:'Groq HTTP 429',providerHttpStatus:429},analysis:{comments:[{id:'comment-1',text:'첫 번째 의견'},{id:'comment-2',text:'두 번째 의견'},{id:'comment-3',text:'세 번째 의견'}],blocks:[],perspectives:[]},labels:{},jump:()=>{},retry:()=>{}}))
 assert.match(html,/첫 번째 의견/);assert.match(html,/두 번째 의견/);assert.match(html,/세 번째 의견/)
 assert.match(html,/아직 분류하지 못한 댓글/);assert.doesNotMatch(html,/다시 분석하기|남은 부분 재시도/)
 assert.doesNotMatch(html,/opinion-gauge|33.3%|관점을 찾지 못/)
})

test('replies show their actual parent and original link in classified and pending views',()=>{
 const comments=[{id:'parent',text:'예산 사용 근거를 공개해야 한다.'},{id:'reply',text:'그러니까요.'}]
 for(const perspectives of [[],[{label:'근거 공개 요구',entries:[{blockId:'reply',quote:'그러니까요.',reason:'부모 댓글의 근거 공개 요구에 동의해요.'}]}]]){
  const analysis={comments,blocks:[],perspectives,context:{commentParents:{reply:'parent'}}}
  const html=renderToStaticMarkup(React.createElement(component('Perspectives'),{analysis,labels:{},jump:()=>{}}))
  assert.match(html,/답글 대상 · 부모 댓글/)
  assert.match(html,/class="comment-parent"[^]*?예산 사용 근거를 공개해야 한다\./)
  assert.match(html,/부모 댓글 원문/)
  const noParent=renderToStaticMarkup(React.createElement(component('Perspectives'),{analysis:{...analysis,context:{}},labels:{},jump:()=>{}}))
  assert.doesNotMatch(noParent,/부모 댓글 원문|comment-parent/)
 }
})

test('overview displays actual streamed text before final overview and replaces it on validation',()=>{
 const props={original:null,progress:{phase:'summarizing',draft:{revision:1,text:'시장은 위험 가능성에'}},busy:true,atStart:true,active:0,jump:()=>{}}
 const html=renderToStaticMarkup(React.createElement(ReadingFlow,props))
 assert.match(html,/시장은 위험 가능성에/)
 assert.doesNotMatch(html,/정리하는 중이에요/)
 const checked=renderToStaticMarkup(React.createElement(ReadingFlow,{...props,preview:{...preview,overview:'확정된 전체 맥락'}}))
 assert.match(checked,/확정된 전체 맥락/)
 assert.doesNotMatch(checked,/시장은 위험 가능성에/)
})

// Generation must remain visible at the top and in the middle of an article.
test('live HTTP text is visible at every scroll position without waiting for a completed preview',()=>{
 for(const atStart of [true,false]) {
  const p={phase:'summarizing',preview:{...preview,overview:'',readingUnits:[]},draft:{revision:1,text:'신청 대상'},contextDraft:{revision:1,stage:'context-review',text:'회원 조건'}}
  const first=render(p,atStart)
  assert.match(first,/신청 대상/);if(atStart)assert.doesNotMatch(first,/회원 조건/);else assert.match(first,/회원 조건/)
  const next=render({...p,draft:{revision:1,text:'신청 대상은 회원이에요.'},contextDraft:{revision:1,stage:'context-review',text:'회원 조건을 함께 읽어요.'}},atStart)
  assert.match(next,/신청 대상은 회원이에요/);if(atStart)assert.doesNotMatch(next,/회원 조건을 함께 읽어요/);else assert.match(next,/회원 조건을 함께 읽어요/)
  assert.doesNotMatch(next,/disabled|spinner/)
 }
})

test('completed context cards stay readable while the independent opinion task is running',()=>{
 const contextGuard={status:'completed',cards:[{id:'c1',kind:'condition',heading:'회원 조건을 함께 읽어요',anchor:{sourceId:'p2',quote:'회원만 신청할 수 있어요.'},related:[{sourceId:'p1',quote:'신청할 수 있어요.'}],explanation:'신청 대상은 회원이에요.',boundary:''}],rejected:0}
 const p={phase:'summarizing',preview:{...preview,contextGuard},contextDraft:null}
 assert.match(render(p,false),/회원 조건을 함께 읽어요/)
 assert.match(render(p,false),/원문으로 이동/)
 assert.doesNotMatch(render(p,true),/회원 조건을 함께 읽어요/)
 assert.doesNotMatch(render(p,true,false),/회원 조건을 함께 읽어요/)
})

test('same highlighted component keeps all quotes, navigation and research unchanged while scrolling',()=>{
 const card=(id,anchor,related)=>({id,kind:'scope',heading:id,explanation:'대상과 조건을 함께 읽어요.',anchor:{sourceId:anchor,quote:anchor+' 원문'},related:related.map(sourceId=>({sourceId,quote:sourceId+' 원문'})),boundary:''})
 const passages=['p1','p2','p3','p4','p5'].map(id=>({id,text:id+' 원문'}))
 const report={status:'completed',cards:[card('해외 추산','p1',['p2']),card('국내 범위','p2',['p3']),card('다른 연결','p4',['p5'])]}
 const original={passages,contextGuard:report,overview:'전체 맥락',sourceBlocks:passages.map(p=>({...p,checks:[{status:'needs_verification',quote:p.text}]}))}
 const renderAt=active=>renderToStaticMarkup(React.createElement(ReadingFlow,{original,progress:{phase:'completed'},busy:false,atStart:false,active,jump:()=>{},research:{states:{},start:()=>{},cancel:()=>{}}}))
 const first=renderAt(0)
 assert.equal(first,renderAt(1));assert.equal(first,renderAt(2))
 assert.match(first,/1·2·3문단 · 연결된 맥락/)
 assert.match(first,/p2 원문/);assert.match(first,/p3 원문/)
 assert.match(first,/연결 안내 1 \/ 2곳/)
 assert.notEqual(first,renderAt(3));assert.equal(renderAt(3),renderAt(4))
 assert.match(renderAt(3),/4·5문단 · 연결된 맥락/)
})

test('a shared title does not combine independently highlighted body groups',()=>{
 const passages=['p1','p2'].map(id=>({id,text:id+' 원문'}))
 const report={status:'completed',cards:passages.map(p=>({id:p.id,kind:'scope',heading:p.id+' 설명',explanation:p.id+' 설명',anchor:{sourceId:'$title',quote:'제목'},related:[{sourceId:p.id,quote:p.text}],boundary:''}))}
 const C=component('ContextGuard')
 const html=active=>renderToStaticMarkup(React.createElement(C,{report,passages,active,jump:()=>{}}))
 assert.match(html(0),/p1 설명/);assert.doesNotMatch(html(0).split('guard-map')[0],/p2 설명/)
 assert.match(html(1),/p2 설명/);assert.doesNotMatch(html(1).split('guard-map')[0],/p1 설명/)
})

test('model fallback uses inline progress without an error panel',()=>{
 const html=renderToStaticMarkup(React.createElement(component('LoadingProgress'),{progress:{phase:'summarizing',detail:{stage:'model_fallback',attempt:2,maxAttempts:3}},cancel:()=>{}}))
 assert.match(html,/다른 모델로 이어서 분석 중/)
 assert.doesNotMatch(html,/class="notice"|role="alert"/)
})


test('reader does not hand automatic provider recovery back to a manual retry button',()=>{
 const main=readFileSync(new URL('../src/reader/main.tsx',import.meta.url),'utf8')
 const upload=readFileSync(new URL('../src/reader/useUpload.ts',import.meta.url),'utf8')
 assert.doesNotMatch(main,/남은 부분 재시도|recoveryNotice|retry=\{/)
 assert.doesNotMatch(upload,/확인된 내용부터|async function recover/)
 assert.match(upload,/while\(valid\(\)\&\&needsContinuation\(latest\)\)/)
})

test('upload connection recovery is an inline live status with cancellation',()=>{
 const html=renderToStaticMarkup(React.createElement(LoadingProgress,{progress:{phase:'uploading',connection:'recovering'},cancel:()=>{}}))
 assert.match(html,/서버 연결을 복구하고 있어요/)
 assert.match(html,/분석 중단/)
 assert.doesNotMatch(html,/Failed to fetch|role="alert"/)
})

test('판단 보류는 무관·분류 대기 뒤에 놓고 부모 원문과 이유를 유지한다',()=>{
 const comments=[{id:'c1',text:'근거 공개 요구'},{id:'c2',text:'어휴'},{id:'c3',text:'광고'},{id:'c4',text:'미분류'}];
 const group=(id,label,overview)=>({label,overview,target:'지원 정책',entries:[{blockId:id,quote:comments.find(c=>c.id===id).text,reason:'원문에 근거한 해석'}]});
 const analysis={comments,blocks:[],context:{commentParents:{c2:'c1'}},perspectives:[group('c2','짧은 반응','판단 보류'),group('c1','공개 요구','근거 공개 요구'),{...group('c3','광고',undefined),stance:'off_topic'}]};
 const html=renderToStaticMarkup(React.createElement(component('Perspectives'),{analysis,labels:{},jump:()=>{}}));
 assert.ok(html.indexOf('judgment-deferred')>html.indexOf('아직 분류하지 못한 댓글'));
 assert.ok(html.indexOf('judgment-deferred')>html.indexOf('off-topic'));
 const held=html.slice(html.indexOf('judgment-deferred'));
 assert.match(held,/부모 댓글 원문/);assert.match(held,/근거 공개 요구/);assert.match(held,/원문에 근거한 해석/);
 assert.match(html,/관련 댓글 1개 기준/);
});
