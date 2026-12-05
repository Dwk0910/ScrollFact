import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
import {stripTypeScriptTypes} from 'node:module'
import vm from 'node:vm'

// Hook state harness: exercise event handling and request selection; no browser/UI claim.
function harness(){
 const slots=[],effects=[],calls=[];let cursor=0,receiver,attempt=0,tabId=7,scope='profile-A'
 const snapshot={snapshotId:'s1',url:'https://example.test/post',title:'글',html:'<p>원문</p>'}
 class AnalysisReadInterrupted extends Error {constructor(){super('조회 중단');this.analysisId='job-1'}}
 const result={kind:'diagnostic',snapshotId:'s1',analysisId:'job-1',passages:[{id:'p1',selector:'p',text:'원문'}]}
 const api=()=>async (...args)=>{calls.push({type:'analyze',snapshot:args[0],resume:args[3]});if(++attempt===1)throw new AnalysisReadInterrupted();return result}
 const context=vm.createContext({URL,AbortController,Error,AnalysisReadInterrupted,
  createOriginalAnalyzer:api,createDiagnosticAnalyzer:api,originalReaderView:()=>null,
  isRecord:v=>v!==null&&typeof v==='object',isDocumentSnapshot:v=>v?.snapshotId==='s1',
  MessageType:{documentChanged:'changed',getContext:'context',captureDocument:'capture',watchSections:'watch',stopWatching:'stop'},
  useRef:v=>{const i=cursor++;return slots[i]??=( {current:v})},
  useState:v=>{const i=cursor++;if(!(i in slots))slots[i]=v;return[slots[i],v=>{slots[i]=v}]},
  useEffect:(fn,deps)=>{const i=cursor++;if(!slots[i]||deps.some((v,j)=>slots[i][j]!==v)){slots[i]=deps;effects.push(fn)}},
  window:{setTimeout:()=>1,clearTimeout:()=>{}},
  chrome:{runtime:{id:'test',onMessage:{addListener:fn=>{receiver=fn},removeListener:()=>{}},sendMessage:async()=>({tabId})},
   tabs:{sendMessage:async(id,msg)=>{calls.push({type:msg.type,id});return msg.type==='capture'?{ok:true,snapshot}:{ok:true}}}},
 })
 const code=readFileSync(new URL('../src/reader/useUpload.ts',import.meta.url),'utf8').replace(/^import .*\n/gm,'').replace('export function','function')
 vm.runInContext(stripTypeScriptTypes(code),context)
 const render=()=>{cursor=0;context.scope=scope;const value=vm.runInContext('useUpload(true,scope)',context);while(effects.length)effects.shift()();return value}
 return {render,calls,result,changePage:()=>receiver({type:'changed'},{tab:{id:7}}),changeScope:()=>{scope='profile-B'},changeTab:()=>{tabId=8}}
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
test('document change clears the pending resume before another read',async()=>{
 const h=harness();await h.render().upload('http://localhost:8080');h.changePage()
 assert.equal(h.render().resumable,false)
 await h.render().upload('http://localhost:8080','reader',true)
 assert.equal(h.calls.filter(c=>c.type==='analyze').length,1)
})
