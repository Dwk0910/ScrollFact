import test from 'node:test';
import assert from 'node:assert/strict';
import {spawn} from 'node:child_process';
import {fileURLToPath} from 'node:url';
import {publicIPv4,pageText,groundingResult,createWebService,readPage} from '../src/web-tools.mjs';
const grounded={candidates:[{content:{parts:[{text:'Example fact'}]},groundingMetadata:{groundingChunks:[{web:{uri:'https://example.com/',title:'Example'}}],webSearchQueries:['example']}}]};
test('reader blocks private destinations and preserves text and source links',async()=>{
 for(const ip of ['127.0.0.1','10.0.0.1','169.254.169.254','192.168.1.1','172.16.0.1','100.64.0.1','::1'])assert.equal(publicIPv4(ip),false);
 assert.equal(publicIPv4('1.1.1.1'),true);
 await assert.rejects(readPage('http://example.com'),/HTTPS/);
 await assert.rejects(readPage('https://example.com',{resolveHost:async()=>[{address:'127.0.0.1',family:4}]}),/Private/);
 const page=pageText('<title>A &amp; B</title><script>secret()</script><p>Fact</p><a href="/source">Source</a>','https://example.com');
 assert.equal(page.title,'A & B');assert.ok(!page.text.includes('secret'));assert.equal(page.links[0].url,'https://example.com/source');
 assert.throws(()=>groundingResult({candidates:[{content:{parts:[{text:'made up'}]}}]}),/no grounded/);
});
test('stdio MCP discovery and search preserve sources and share call budget',async()=>{
 let used=0,commits=0;
 const web=await createWebService({searchMode:'google',apiKey:'secret-key',token:'token',model:'gemini-3.5-flash-lite',budget:{reserve:()=>++used<=2,remainingMs:()=>10000},beforeAttempt:async()=>({commit(){commits++;}}),fetchImpl:async(url,options)=>{assert.ok(JSON.parse(options.body).tools[0].google_search);return Response.json(grounded);}});
 const child=spawn(process.execPath,[fileURLToPath(new URL('../src/web-mcp.mjs',import.meta.url))],{env:{...process.env,CODEX_WEB_ENDPOINT:web.endpoint,CODEX_GEMINI_TOKEN:'token'},stdio:['pipe','pipe','pipe']});
 try{
  let buffer='';const waits=new Map();child.stdout.on('data',c=>{buffer+=c;let i;while((i=buffer.indexOf('\n'))>=0){const m=JSON.parse(buffer.slice(0,i));buffer=buffer.slice(i+1);waits.get(m.id)?.(m);}});
  let id=0;const call=(method,params)=>new Promise((resolve,reject)=>{const n=++id;const t=setTimeout(()=>reject(Error('MCP timeout')),5000);waits.set(n,m=>{clearTimeout(t);resolve(m.result);});child.stdin.write(JSON.stringify({jsonrpc:'2.0',id:n,method,params})+'\n');});
  assert.equal((await call('initialize',{protocolVersion:'2024-11-05'})).serverInfo.name,'gemini-web');
  assert.equal((await call('tools/list',{})).tools.length,5);
  const answer=await call('tools/call',{name:'web_search',arguments:{query:'example'}});
  assert.equal(answer.isError,false);assert.match(answer.content[0].text,/https:\/\/example.com/);assert.equal(used,1);assert.equal(commits,1);
  assert.equal((await fetch(web.endpoint,{method:'POST'})).status,403);
 }finally{child.kill();await web.close();}
});
test('Google 429 is recorded and repeated search is stopped before another paid request',async()=>{
 let calls=0;const events=[];
 const web=await createWebService({searchMode:'google',apiKey:'secret',token:'token',model:'gemini-3.5-flash-lite',budget:{reserve:()=>true,remainingMs:()=>10000},onEvent:e=>events.push(e),fetchImpl:async()=>{calls++;return Response.json({error:{message:'Daily quota exceeded'}},{status:429});}});
 try{await assert.rejects(web.run('web_search',{query:'test'}),/429/);await assert.rejects(web.run('web_search',{query:'test again'}),/paused/);assert.equal(calls,1);assert.equal(events.find(e=>e.kind==='web_search_rate_limited').pause,'session');}finally{await web.close();}
});
