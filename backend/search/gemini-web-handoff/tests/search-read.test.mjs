import test from 'node:test';import assert from 'node:assert/strict';
import {searchAndRead} from '../src/search-read.mjs';import {prepareWebEvidence} from '../src/web-progress.mjs';import {addReadPageSources} from '../src/web-sources.mjs';
test('reads primary-domain pages concurrently and preserves read failures',async()=>{
 let active=0,peak=0;
 const r=await searchAndRead({query:'Python documentation',preferredDomains:['python.org'],search:async()=>({sources:[{url:'https://blog.example/post'},{url:'https://python.org/a'},{url:'https://python.org/b'}]}),read:async url=>{peak=Math.max(peak,++active);await new Promise(r=>setTimeout(r,10));active--;if(url.endsWith('/b'))throw Error('HTTP 503');return {url,text:'Python 3.15.2',title:'Release'};}});
 assert.equal(peak,2);assert.equal(r.pages[0].text,'Python 3.15.2');assert.equal(r.pages[1].error,'HTTP 503');assert.equal(r.sources.length,3);
});
test('retrieved bundled page satisfies evidence and gets cited, snippet alone does not',()=>{
 const b={messages:[{role:'user',content:'Latest version?'},{role:'assistant',tool_calls:[{id:'a',function:{name:'mcp__gemini_web__web_search'}}]},{role:'tool',tool_call_id:'a',content:JSON.stringify({sources:[{url:'https://python.org/a'}],pages:[{url:'https://python.org/a',title:'Release',text:'Python 3.15.2'}]})}],tools:[{type:'function',function:{name:'mcp__gemini_web__read_page',parameters:{properties:{url:{type:'string'}}}}}]};
 const r={choices:[{message:{content:'Python 3.15.2'}}]};assert.equal(prepareWebEvidence(b,r),null);assert.match(addReadPageSources(b,r).choices[0].message.content,/https:\/\/python.org\/a/);
 b.messages.at(-1).content=JSON.stringify({sources:[{url:'https://python.org/a'}],pages:[{url:'https://python.org/a',error:'failed'}]});assert.ok(prepareWebEvidence(b,r));assert.equal(addReadPageSources(b,r),r);
});
test('latest query prefers an overview over a historical release on the same preferred domain',async()=>{
 const r=await searchAndRead({query:'latest Python stable',preferredDomains:['python.org'],search:async()=>({sources:[{url:'https://www.python.org/downloads/release/python-3150/'},{url:'https://www.python.org/downloads/'}]}),read:async url=>({url,text:'source'})});
 assert.equal(r.pages[0].url,'https://www.python.org/downloads/');
});

test('www preferred domain ranks official overview ahead of unrelated results',async()=>{
 const r=await searchAndRead({query:'latest release',preferredDomains:['www.python.org'],search:async()=>({sources:[{url:'https://other.example/1'},{url:'https://other.example/2'},{url:'https://www.python.org/downloads/'}]}),read:async url=>({url,text:'source'})});
 assert.equal(r.pages[0].url,'https://www.python.org/downloads/');
});
test('latest LTS major-only answer conflicts with explicit current patch label',()=>{
 const body={messages:[{role:'user',content:[{type:'text',text:'최신 LTS 버전과 공개 날짜'}]},{role:'assistant',tool_calls:[{id:'a',function:{name:'web_search'}}]},{role:'tool',tool_call_id:'a',content:JSON.stringify({sources:[{url:'https://nodejs.org/'}],pages:[{url:'https://nodejs.org/',text:'v26.13.1 Latest LTS v27.0.0 Latest Release'}]})}],tools:[]};
 const g=prepareWebEvidence(body,{choices:[{message:{content:'v26, May 5'}}]});assert.equal(g.reason,'latest_patch_omitted');assert.throws(()=>g.check({choices:[{message:{content:'v26'}}]}));g.check({choices:[{message:{content:'v26.13.1, patch date not verified'}}]});
});

test('primary evidence must be read before reformulating, and read failure unlocks search',async()=>{
 const {prepareWebProgress}=await import('../src/web-progress.mjs');
 const b={tools:[{function:{name:'web_search'}},{function:{name:'read_page'}}],messages:[{role:'user',content:'latest release'},{role:'assistant',tool_calls:[{id:'a',function:{name:'web_search',arguments:JSON.stringify({query:'latest release',preferred_domains:['www.python.org']})}}]},{role:'tool',tool_call_id:'a',content:JSON.stringify({sources:[{url:'https://python.org/downloads/'}]})}]};
 const g=prepareWebProgress(b);assert.equal(g.reason,'primary_source_unread');assert.deepEqual(g.body.tools.map(t=>t.function.name),['read_page']);
 b.messages.push({role:'assistant',tool_calls:[{id:'b',function:{name:'read_page',arguments:JSON.stringify({url:'https://python.org/downloads/'})}}]},{role:'tool',tool_call_id:'b',content:JSON.stringify({error:'HTTP 503'})});assert.equal(prepareWebProgress(b),null);
});
test('requested official homepage is read when search yields only third-party results',async()=>{
 const r=await searchAndRead({query:'latest LTS',preferredDomains:['nodejs.org'],search:async()=>({sources:[{url:'https://blog.example/article'}]}),read:async url=>({url,text:'official'})});assert.deepEqual(r.pages.map(p=>p.url),['https://nodejs.org/']);
});
test('v-prefixed correct LTS answer does not trigger an unnecessary correction',()=>{
 const b={messages:[{role:'user',content:'latest LTS'},{role:'assistant',tool_calls:[{id:'a',function:{name:'web_search'}}]},{role:'tool',tool_call_id:'a',content:JSON.stringify({sources:[{url:'https://nodejs.org/'}],pages:[{url:'https://nodejs.org/',text:'v26.13.1 Latest LTS'}]})}],tools:[]};
 assert.equal(prepareWebEvidence(b,{choices:[{message:{content:'Latest LTS is v26.13.1'}}]}),null);
});
test('follows actual current-release link rather than guessing release URL',async()=>{
 const seen=[];const r=await searchAndRead({query:'latest LTS',preferredDomains:['nodejs.org'],search:async()=>({sources:[{url:'https://nodejs.org/'}]}),read:async url=>{seen.push(url);return {url,text:url.endsWith('/')?'v26.13.1 Latest LTS':'Released 2026-11-11',links:[{url:'https://nodejs.org/en/blog/release/v26.13.1',title:'v26.13.1'}]};}});
 assert.equal(seen.length,2);assert.equal(r.pages[1].text,'Released 2026-11-11');
});
test('latest query reads current official landing page even when search returns only series-history pages',async()=>{
 const seen=[];const r=await searchAndRead({query:'latest Node.js LTS version release date',preferredDomains:['nodejs.org'],search:async()=>({sources:[{url:'https://nodejs.org/en/about/previous-releases'}]}),read:async url=>{seen.push(url);return {url,text:url==='https://nodejs.org/'?'v26.13.1 Latest LTS':'v26 first released May 5, 2026',links:url==='https://nodejs.org/'?[{url:'https://nodejs.org/en/blog/release/v26.13.1',title:'Current patch'}]:[]};}});
 assert.equal(r.pages[0].url,'https://nodejs.org/');assert.ok(seen.includes('https://nodejs.org/en/blog/release/v26.13.1'));
});
test('product domain from actual result provides current landing evidence when preferred_domains was omitted',async()=>{
 const seen=[];const r=await searchAndRead({query:'Node.js latest LTS version release date',search:async()=>({sources:[{url:'https://nodejs.org/en/about/previous-releases'},{url:'https://other.example/nodejs'}]}),read:async url=>{seen.push(url);return {url,text:url==='https://nodejs.org/'?'v26.13.1 Latest LTS':'release series',links:[]};}});
 assert.equal(r.pages[0].url,'https://nodejs.org/');assert.equal(seen.length,2);
});
