import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import vm from 'node:vm'
import ts from 'typescript'

const code=ts.transpileModule(readFileSync(new URL('../src/background/panelLauncher.ts',import.meta.url),'utf8'),{compilerOptions:{module:ts.ModuleKind.CommonJS}}).outputText
function setup({send=async()=>({ok:true}),inject=async()=>{},manifest={content_scripts:[{run_at:'document_idle',js:['assets/current-loader.js'],css:['src/content/highlight.css']}]},timeout=false}={}){
 let click
 const calls=[],errors=[],exports={}
 const action=Object.fromEntries(['setBadgeText','setBadgeBackgroundColor','setTitle'].map(name=>[name,async value=>calls.push({name,...value})]))
 action.onClicked={addListener:handler=>{click=handler}}
 vm.runInNewContext(code,{exports,console:{error:(...args)=>errors.push(args)},setTimeout:timeout?(fn,ms)=>setTimeout(fn,Math.min(ms,10)):setTimeout,clearTimeout,Date,
  fetch:async(url,options)=>{calls.push({name:'manifest',url,options});return {ok:true,json:async()=>manifest}},
  chrome:{action,tabs:{sendMessage:async(...args)=>{calls.push({name:'send',args});return send(...args)},reload:()=>{throw Error('Must never reload the article')}},
   runtime:{getURL:path=>'chrome-extension://fixture/'+path},
   scripting:{insertCSS:async args=>calls.push({name:'css',...args}),executeScript:async args=>{calls.push({name:'inject',...args});return inject(args)}}},
  require:()=>({isRecord:value=>value!==null&&typeof value==='object',MessageType:{openPanel:'SF_OPEN_PANEL'}}),
 })
 exports.mountPanelLauncher()
 return {click,calls,errors}
}
const tab={id:7,url:'https://example.com/article'}
test('healthy panel opens idempotently without injection',async()=>{
 const app=setup();await app.click(tab)
 assert.deepEqual(JSON.parse(JSON.stringify(app.calls[0].args)),[7,{type:'SF_OPEN_PANEL'},{frameId:0}])
 assert.ok(!app.calls.some(c=>c.name==='inject'));assert.equal(app.errors.length,0)
 assert.equal(app.calls.findLast(c=>c.name==='setBadgeText').text,'')
})
test('missing receiver injects current packaged files and opens without page reload',async()=>{
 let ready=false
 const app=setup({send:async()=>{if(!ready)throw Error('Receiving end does not exist');return {ok:true}},inject:async()=>{ready=true}})
 await app.click(tab)
 assert.equal(app.errors.length,0)
 assert.equal(app.calls.filter(c=>c.name==='inject').length,1)
 assert.equal(app.calls.find(c=>c.name==='inject').files[0],'assets/current-loader.js')
 assert.equal(app.calls.find(c=>c.name==='inject').target.frameIds[0],0)
 assert.equal(app.calls.find(c=>c.name==='manifest').options.cache,'no-store')
 assert.equal(app.calls.findLast(c=>c.name==='setBadgeText').text,'')
})
test('hung old listener is bounded and recovers',async()=>{
 let ready=false
 const app=setup({timeout:true,send:()=>ready?Promise.resolve({ok:true}):new Promise(()=>{}),inject:async()=>{ready=true}})
 await app.click(tab);assert.equal(app.errors.length,0);assert.equal(app.calls.filter(c=>c.name==='inject').length,1)
})
test('concurrent icon clicks share one recovery',async()=>{
 let ready=false,release
 const wait=new Promise(resolve=>release=resolve)
 const app=setup({send:async()=>{if(!ready)throw Error('No receiver');return {ok:true}},inject:async()=>{await wait;ready=true}})
 const first=app.click(tab);await app.click(tab);release();await first
 assert.equal(app.calls.filter(c=>c.name==='inject').length,1)
})
test('restricted pages and failed injections never claim success',async()=>{
 const blocked=setup();await blocked.click({});assert.equal(blocked.calls.length,0)
 await blocked.click({id:8,url:'chrome://extensions'});assert.ok(!blocked.calls.some(c=>c.name==='inject'));assert.match(blocked.calls.find(c=>c.name==='setTitle').title,/일반 웹페이지/)
 const failed=setup({send:async()=>({ok:false}),inject:async()=>{throw Error('Cannot access tab')}})
 await failed.click(tab);assert.equal(failed.calls.findLast(c=>c.name==='setBadgeText').text,'!');assert.equal(failed.errors.length,1)
})
test('invalid packaged paths are rejected before injection',async()=>{
 const app=setup({send:async()=>{throw Error('Missing')},manifest:{content_scripts:[{run_at:'document_idle',js:['https://untrusted.test/a.js']}]}})
 await app.click(tab);assert.ok(!app.calls.some(c=>c.name==='inject'));assert.equal(app.calls.findLast(c=>c.name==='setBadgeText').text,'!')
})
