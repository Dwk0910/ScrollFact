import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
import {stripTypeScriptTypes} from 'node:module'
import vm from 'node:vm'
const preparedCode=stripTypeScriptTypes(readFileSync(new URL('../src/shared/preparedArticle.ts',import.meta.url),'utf8'))
const {articleServer,PREPARED_SERVER}=await import(`data:text/javascript;base64,${Buffer.from(preparedCode).toString('base64')}`)

// Hook state harness: exercise event handling and request selection; no browser/UI claim.
function harness(analyze, watch = async()=>({ok:true}), retry = async()=>{throw new Error("Unexpected retry")}, snapshotUrl="https://example.test/post"){
 const slots=[],effects=[],calls=[];let cursor=0,receiver,timeout,attempt=0,tabId=7,scope='profile-A'
 const snapshot={snapshotId:'s1',url:snapshotUrl,title:'글',html:'<p>원문</p>'}
 class AnalysisReadInterrupted extends Error {constructor(){super('조회 중단');this.analysisId='job-1'}}
 const result={kind:'diagnostic',snapshotId:'s1',analysisId:'job-1',passages:[{id:'p1',selector:'p',text:'원문'}]}
 const api=base=>async (...args)=>{calls.push({type:'analyze',base,snapshot:args[0],resume:args[3]});if(analyze)return analyze(args,result);if(++attempt===1)throw new AnalysisReadInterrupted();return result}
 const context=vm.createContext({URL,AbortController,Error,AnalysisReadInterrupted,
  articleServer,PREPARED_SERVER,retryOriginal:retry,waitForContinuation:async()=>{},recoveryDelay:()=>0, originalInterventions:()=>({paragraphIds:[],sentences:[]}),
  createOriginalAnalyzer:api,createDiagnosticAnalyzer:api,originalReaderView:()=>null,previewInterventions:()=>({paragraphIds:[],sentences:[]}),
  isRecord:v=>v!==null&&typeof v==='object',isDocumentSnapshot:v=>v?.snapshotId==='s1',
  MessageType:{activeSectionChanged:'active',updateInterventions:'marks',scrollToSection:'jump',documentChanged:'changed',getContext:'context',captureDocument:'capture',watchSections:'watch',stopWatching:'stop'},
  useRef:v=>{const i=cursor++;return slots[i]??=( {current:v})},
  useState:v=>{const i=cursor++;if(!(i in slots))slots[i]=v;return[slots[i],v=>{slots[i]=v}]},
  useEffect:(fn,deps)=>{const i=cursor++;if(!slots[i]||deps.some((v,j)=>slots[i][j]!==v)){slots[i]=deps;effects.push(fn)}},
  window:{setTimeout:(fn,ms)=>{timeout={fn,ms};return 1},clearTimeout:()=>{}},
  chrome:{runtime:{id:'test',onMessage:{addListener:fn=>{receiver=fn},removeListener:()=>{}},sendMessage:async()=>({tabId})},
   tabs:{sendMessage:async(id,msg)=>{calls.push({...JSON.parse(JSON.stringify(msg)),id});return msg.type==='capture'?{ok:true,snapshot}:msg.type==='watch'?watch():{ok:true}}}},
 })
 const code=readFileSync(new URL('../src/reader/useUpload.ts',import.meta.url),'utf8').replace(/^import .*\n/gm,'').replace('export function','function')
 const responseCode=readFileSync(new URL('../src/reader/responseStarted.ts',import.meta.url),'utf8').replace(/^import .*\n/gm,'').replace('export function','function')
 const continuation=readFileSync(new URL('../src/reader/continueAnalysis.ts',import.meta.url),'utf8').split('export function recoveryDelay')[0].replace(/^import .*\n/gm,'').replace('export function','function')
 vm.runInContext(stripTypeScriptTypes(continuation),context)
 vm.runInContext(stripTypeScriptTypes(responseCode),context)
 vm.runInContext(stripTypeScriptTypes(code),context)
 const render=()=>{cursor=0;context.scope=scope;const value=vm.runInContext('useUpload(true,scope)',context);while(effects.length)effects.shift()();return value}
 return {render,calls,result,timeout:()=>timeout,changePage:()=>receiver({type:'changed'},{tab:{id:7}}),changeScope:()=>{scope='profile-B'},changeTab:()=>{tabId=8}}
}
test('resume retains capture, does not recapture, and attaches the final result',async()=>{
 const h=harness();await h.render().upload('http://localhost:8080');assert.equal(h.render().resumable,true)
 await h.render().upload('http://localhost:8080','reader',true)
 assert.equal(h.render().result,h.result);assert.equal(h.render().resumable,false)
 assert.equal(h.calls.filter(c=>c.type==='capture').length,1)
 assert.deepEqual(h.calls.filter(c=>c.type==='analyze').map(c=>c.resume),[undefined,'job-1'])
})
test('server, profile, and tab changes never resume a stale analysis',async()=>{
 for(const change of ['server','profile','tab']){
  const h=harness();await h.render().upload('http://localhost:8080')
  if(change==='profile')h.changeScope();if(change==='tab')h.changeTab()
  await h.render().upload(change==='server'?'http://localhost:8081':'http://localhost:8080','reader',true)
  assert.equal(h.calls.filter(c=>c.type==='analyze').length,1);assert.equal(h.render().result,null);assert.equal(h.render().resumable,false)
 }
})
test('page update notifications do not discard a pending analysis',async()=>{
 const h=harness();await h.render().upload('http://localhost:8080');h.changePage()
 assert.equal(h.render().resumable,true)
 assert.equal(h.render().notice,'조회 중단')
 await h.render().upload('http://localhost:8080','reader',true)
 assert.equal(h.calls.filter(c=>c.type==='analyze').length,2)
 assert.equal(h.render().result,h.result)
})

test('context draft clears on cancellation, failure, and completion; page notifications do not interrupt it',async()=>{
 for(const action of ['cancel','page','failure','complete']){
  let finish,fail,emit,started
  const ready=new Promise(resolve=>{started=resolve})
  const h=harness((args,result)=>new Promise((resolve,reject)=>{
   emit=args[2];finish=()=>resolve(result);fail=()=>reject(new Error('분석 실패'))
   emit({phase:'summarizing',contextDraft:{revision:1,stage:'context-review',text:'생성 중 안내'}});started()
  }))
  const upload=h.render().upload('http://localhost:8080');await ready
  assert.equal(h.render().progress.contextDraft.text,'생성 중 안내')
  if(action==='cancel')h.render().cancel()
  if(action==='page')h.changePage()
  if(action==='failure')fail();else finish()
  await upload
  assert.equal(h.render().progress.contextDraft,undefined)
  assert.equal(h.render().busy,false)
  emit({phase:'summarizing',contextDraft:{revision:2,stage:'context-review',text:'늦게 도착한 안내'}})
  assert.equal(h.render().progress.contextDraft,undefined,'an old callback cannot restore the draft')
  assert.equal(h.render().result,['complete','page'].includes(action)?h.result:null)
  assert.equal(h.calls.filter(c=>c.type==='watch').length,['complete','page'].includes(action)?1:0)
 }
})

test('new upload cannot inherit a draft or be cleared by the previous request finishing',async()=>{
 const pending=[];let ready
 const h=harness((args,result)=>new Promise(resolve=>{pending.push({emit:args[2],finish:()=>resolve(result)});ready?.()}))
 let started=new Promise(resolve=>{ready=resolve})
 const first=h.render().upload('http://localhost:8080');await started
 pending[0].emit({phase:'summarizing',contextDraft:{revision:8,stage:'context-review',text:'이전 글 안내'}})
 assert.equal(h.render().progress.contextDraft.text,'이전 글 안내')
 started=new Promise(resolve=>{ready=resolve})
 const second=h.render().upload('http://localhost:8080');await started
 assert.equal(h.render().progress.contextDraft,undefined)
 pending[1].emit({phase:'summarizing',contextDraft:{revision:1,stage:'context-review',text:'새 글 안내'}})
 pending[0].emit({phase:'summarizing',contextDraft:{revision:9,stage:'context-review',text:'이전 글 지연 응답'}})
 pending[0].finish();await first
 assert.equal(h.render().progress.contextDraft.text,'새 글 안내')
 assert.equal(h.render().busy,true)
 pending[1].finish();await second
 assert.equal(h.render().progress.contextDraft,undefined)
})

async function pendingUpload() {
 let progress, resolve, reject
 const h=harness(args=>{progress=args[2];return new Promise((yes,no)=>{resolve=yes;reject=no})})
 const done=h.render().upload('http://localhost:8080')
 for(let i=0;i<10&&!progress;i++)await Promise.resolve()
 assert.ok(progress)
 return {h,done,progress,resolve,reject}
}
test('launcher waits for content, stays unfolded through retries, and resets on cancellation',async()=>{
 const a=await pendingUpload()
 assert.equal(a.h.render().responseStarted,false)
 a.progress({phase:'summarizing'});assert.equal(a.h.render().responseStarted,false)
 a.progress({phase:'summarizing',preview:{readingUnits:[],contextGuard:{status:'partial',cards:[]}}});assert.equal(a.h.render().responseStarted,false)
 a.progress({phase:'summarizing',draft:{revision:1,text:'  '}});assert.equal(a.h.render().responseStarted,false)
 a.progress({phase:'summarizing',contextDraft:{revision:1,text:'앞 문단의 조건을 함께 읽어 보세요.'}})
 assert.equal(a.h.render().responseStarted,true)
 a.progress({phase:'summarizing',contextDraft:null});assert.equal(a.h.render().responseStarted,true)
 a.h.render().cancel();assert.equal(a.h.render().responseStarted,false)
 a.progress({phase:'summarizing',draft:{revision:1,text:'늦게 도착한 응답'}})
 assert.equal(a.h.render().responseStarted,false)
 a.resolve(a.h.result);await a.done
})
test('a completed AI result and tools stay visible after page update notifications',async()=>{
 const a=await pendingUpload()
 a.progress({phase:'summarizing',preview:{readingUnits:[],overview:'완료한 전체 맥락'}})
 assert.equal(a.h.render().responseStarted,true)
 a.resolve({...a.h.result,kind:'reader'});await a.done
 assert.equal(a.h.render().responseStarted,true)
 a.h.changePage();assert.equal(a.h.render().responseStarted,true)
 assert.equal(a.h.render().result.kind,'reader');assert.equal(a.h.render().notice,'')
})
test('failure preserves received content without marking it as a completed result',async()=>{
 const a=await pendingUpload()
 a.progress({phase:'summarizing',draft:{revision:1,text:'초안'}})
 a.reject(new Error('검증 실패'));await a.done
 assert.equal(a.h.render().responseStarted,true)
 assert.equal(a.h.render().result,null)
 assert.equal(a.h.render().progress.draft.text,'초안')
 const h=harness(async(_,result)=>result)
 await h.render().upload('http://localhost:8080','diagnostic')
 assert.equal(h.render().responseStarted,false)
})

test('validated preview attaches source navigation before completion and mark updates do not reset it',async()=>{
 let emit,finish,started
 const ready=new Promise(resolve=>{started=resolve})
 const h=harness((args,result)=>new Promise(resolve=>{emit=args[2];finish=()=>resolve(result);started()}))
 const work=h.render().upload('http://localhost:8080');await ready
 const preview={revision:1,document:{url:'https://example.test',title:'원문'},passages:[{id:'p1',selector:'p',text:'원문'}],readingUnits:[{id:'u1',title:'흐름',sourceIds:['p1'],paragraphs:[{text:'해설',sourceIds:['p1']}]}]}
 emit({phase:'summarizing',preview});await new Promise(resolve=>setImmediate(resolve))
 assert.equal(h.render().busy,true);assert.equal(h.render().result,null)
 assert.equal(h.render().livePreview.revision,1)
 assert.deepEqual(h.calls.find(c=>c.type==='watch').replyAnalysis,{blocks:[],perspectives:[],contextLinks:[],passageIds:['p1'],commentIds:[]})
 assert.equal(h.calls.filter(c=>c.type==='watch').length,1)
 await h.render().jump(0)
 assert.equal(h.calls.filter(c=>c.type==='jump').length,1)
 emit({phase:'summarizing',preview:{...preview,revision:2}});await new Promise(resolve=>setImmediate(resolve))
 assert.equal(h.calls.filter(c=>c.type==='watch').length,1)
 assert.equal(h.calls.filter(c=>c.type==='marks').length,1)
 finish();await work
})


test('highlight rejection or missing targets never hide a completed result or show a page-change warning',async()=>{
 for(const watch of [async()=>({ok:false}),async()=>({ok:true,unmatchedIds:['p1']}),async()=>{throw new Error('no receiver')}]){
  const h=harness(async(_,result)=>result,watch)
  await h.render().upload('http://localhost:8080')
  assert.equal(h.render().result,h.result)
  assert.equal(h.render().notice,'')
  assert.equal(h.render().busy,false)
 }
})

test('analysis is visible before highlight attachment acknowledges it',async()=>{
 let finish
 const h=harness(async(_,result)=>result,()=>new Promise(resolve=>{finish=resolve}))
 const upload=h.render().upload('http://localhost:8080')
 for(let i=0;i<20&&!finish;i++)await Promise.resolve()
 assert.ok(finish)
 assert.equal(h.render().busy,false)
 assert.equal(h.render().result,h.result)
 h.changePage()
 assert.equal(h.render().result,h.result)
 assert.equal(h.render().notice,'')
 finish({ok:false});await upload
})


test('one-minute deadline stops loading and keeps validated preview',async()=>{
 let emit
 const h=harness(args=>{emit=args[2];return new Promise((resolve,reject)=>args[1].addEventListener('abort',()=>reject(args[1].reason),{once:true}))})
 const work=h.render().upload('http://localhost:8080')
 for(let i=0;i<20&&!emit;i++)await Promise.resolve()
 const preview={revision:1,document:{url:'https://example.test',title:'원문'},passages:[{id:'p1',selector:'p',text:'원문'}],overview:'완료한 요약',readingUnits:[]}
 emit({phase:'summarizing',preview})
 assert.equal(h.timeout().ms,60000)
 h.timeout().fn();await work
 assert.equal(h.render().busy,false)
 assert.equal(h.render().livePreview.overview,'완료한 요약')
 assert.equal(h.render().responseStarted,true)
 assert.match(h.render().notice,/1분 안에 분석을 마치지 못했어요/)
})


test('partial original automatically continues on same snapshot while completed content stays readable',async()=>{
 const first={kind:'original',schemaVersion:'1.0',readingMode:'selective',analysisId:'job-1',snapshotId:'s1',passages:[{id:'p1',text:'원문'}],comments:[],perspectives:[],overview:'완료된 요약',opinionStatus:'no_comments',contextGuard:{status:'partial',cards:[],coverage:{reviewedSourceIds:[],unreviewedSourceIds:['p1']}}};
 let resolveRetry,entered;const started=new Promise(r=>{entered=r});let count=0;
 const h=harness(async()=>first,undefined,async(base,previous)=>{assert.equal(previous,first);count++;entered();return new Promise(r=>{resolveRetry=r})});
 const running=h.render().upload('http://localhost:8080');await started;
 assert.equal(h.render().result.overview,'완료된 요약');assert.equal(h.render().busy,true);
 resolveRetry({...first,contextGuard:{...first.contextGuard,status:'completed'}});await running;
 assert.equal(count,1);assert.equal(h.render().busy,false);assert.equal(h.render().result.contextGuard.status,'completed');
 assert.equal(h.calls.filter(c=>c.type==='capture').length,1);assert.equal(h.calls.filter(c=>c.type==='analyze').length,1);
});
test('cancelling automatic continuation ignores a late recovery result',async()=>{
 const first={kind:'original',readingMode:'selective',analysisId:'job-1',snapshotId:'s1',passages:[],comments:[],perspectives:[],overview:'요약',opinionStatus:'no_comments',contextGuard:{status:'partial',cards:[]}};
 let finish,entered;const started=new Promise(r=>{entered=r});
 const h=harness(async()=>first,undefined,async()=>{entered();return new Promise(r=>{finish=r})});
 const running=h.render().upload('http://localhost:8080');await started;h.render().cancel();finish({...first,overview:'늦은 변경'});await running;
 assert.equal(h.render().result.overview,'요약');assert.equal(h.render().busy,false);
});


test('prepared article upload and resume stay on the replay server without changing configured server',async()=>{
 const h=harness(undefined,undefined,undefined,'https://n.news.naver.com/article/056/0012310537?ntype=RANKING');
 await h.render().upload('http://localhost:8080');
 assert.equal(h.render().resumable,true);assert.equal(h.render().prepared,true);
 await h.render().upload('http://localhost:8080','reader',true);
 assert.ok(h.calls.filter(c=>c.type==='analyze').every(c=>c.base===PREPARED_SERVER));
 assert.equal(h.calls.filter(c=>c.type==='capture').length,1);
 assert.equal(h.render().analysisServer,PREPARED_SERVER);
});
test('diagnostic requests for prepared article still use the configured real server',async()=>{
 const h=harness(async(_,r)=>r,undefined,undefined,'https://n.news.naver.com/article/056/0012310537');
 await h.render().upload('http://localhost:8080','diagnostic');
 assert.equal(h.calls.find(c=>c.type==='analyze').base,'http://localhost:8080');
 assert.equal(h.render().prepared,false);
});
