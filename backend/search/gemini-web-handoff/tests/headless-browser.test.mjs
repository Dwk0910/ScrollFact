import test from 'node:test';
import assert from 'node:assert/strict';
import {HeadlessBrowser,publicBrowserURL} from '../src/headless-browser.mjs';
import {createWebService} from '../src/web-tools.mjs';
test('browser disallows non-public navigation before launching browser',async()=>{
 for(const url of ['file:///tmp/secret','http://example.com/','https://u:p@example.com','https://127.0.0.1/','https://example.com:123/'])await assert.rejects(publicBrowserURL(url));
});
test('headless search bypasses Google grounding; screenshot image is actually sent for vision then returned as text',async()=>{
 let calls=0,used=0,closed=false;
 const browser={async run(name){if(name==='web_search')return {sources:[{url:'https://example.com',title:'Example'}]};return {page:{url:'https://example.com',title:'Example',page_id:'1',links:[]},image:'aGVsbG8=',mime_type:'image/jpeg'};},async close(){closed=true;}};
 const web=await createWebService({apiKey:'key',token:'token',model:'gemini-3.5-flash-lite',budget:{reserve:()=>{used++;return true;},remainingMs:()=>5000},browserFactory:()=>browser,fetchImpl:async(url,opts)=>{calls++;const b=JSON.parse(opts.body);assert.equal(b.tools,undefined);assert.equal(b.contents[0].parts[1].inlineData.data,'aGVsbG8=');return Response.json({candidates:[{content:{parts:[{text:'Visible heading: Example'}]}}]});}});
 try{assert.equal((await web.run('web_search',{query:'example'})).sources.length,1);assert.equal(calls,0);const v=await web.run('browser_view',{question:'What is visible?'});assert.equal(v.observation,'Visible heading: Example');assert.equal(v.image,undefined);assert.equal(used,1);}finally{await web.close();}assert.equal(closed,true);
});
test('stale link IDs cannot navigate a different page',async()=>{
 const b=new HeadlessBrowser();b.start=async()=>{};b.pageId='new';b.links=[{id:1,url:'https://example.com'}];b.navigate=async()=>{throw Error('must not navigate');};
 await assert.rejects(b.run('browser_follow',{page_id:'old',link_id:1}),/Stale/);
});

test('navigation waits for new loader instead of accepting previous complete document',async()=>{
 const b=new HeadlessBrowser();let polls=0,snapshots=0;
 b.send=async name=>name==='Page.navigate'?{loaderId:'new'}:{frameTree:{frame:{loaderId:++polls===1?'old':'new'}}};
 b.evaluate=async()=> 'complete';b.snapshot=async()=>{snapshots++;return {url:'https://www.python.org/'};};
 await b.navigate('https://www.python.org/');assert.equal(polls,2);assert.equal(snapshots,1);
});

test('search waits for visible stable results and rejects mismatched query',async()=>{
 const b=new HeadlessBrowser();b.start=async()=>{};
 b.navigate=async url=>{assert.match(url,/search\.naver\.com/);return {url};};let n=0;
 b.evaluate=async()=>({query:'testing',results:++n===1?[]:[{title:'Test',url:'https://example.com',snippet:'result'}]});
 const r=await b.run('web_search',{query:'testing'});assert.equal(n,4);assert.equal(r.engine,'naver');
 b.evaluate=async()=>({query:'different',results:[{url:'https://example.com'}]});
 await assert.rejects(b.run('web_search',{query:'testing'}),/query mismatch/);
});
