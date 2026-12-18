import test from 'node:test';import assert from 'node:assert/strict';import {addReadPageSources} from '../src/web-sources.mjs';
const result=text=>({choices:[{message:{content:text}}]});
const body=(name='read_page',data={url:'https://example.com/page',title:'Official',text:'Evidence'})=>({messages:[{role:'user',content:'Question'},{role:'assistant',tool_calls:[{id:'1',function:{name:'mcp__gemini_web__'+name}}]},{role:'tool',tool_call_id:'1',content:JSON.stringify({content:[{type:'text',text:JSON.stringify(data)}]})}]});
test('append only actually read source without mutating model result',()=>{const r=result('Answer');const out=addReadPageSources(body(),r);assert.match(out.choices[0].message.content,/\[Official\]\(https:\/\/example.com\/page\)/);assert.equal(r.choices[0].message.content,'Answer');});
test('do not cite search summaries or error results',()=>{for(const b of [body('web_search'),body('read_page',{error:'failed',url:'https://example.com',text:''})])assert.equal(addReadPageSources(b,result('Answer')).choices[0].message.content,'Answer');});
test('existing citation and previous turn sources are left alone',()=>{const r=result('See https://example.com/page');assert.equal(addReadPageSources(body(),r),r);const b=body();b.messages.push({role:'user',content:'New'});assert.equal(addReadPageSources(b,result('Answer')).choices[0].message.content,'Answer');});
test('a homepage citation does not hide the exact-version release page actually read',()=>{
 const b=body('web_search',{sources:[],pages:[{url:'https://example.com/',text:'current',title:'Home'},{url:'https://example.com/release/4.2.1',text:'4.2.1 released',title:'Release'}]});
 const r=result('Version 4.2.1. [Home](https://example.com/)');const out=addReadPageSources(b,r);assert.match(out.choices[0].message.content,/\[Release\]\(https:\/\/example.com\/release\/4.2.1\)/);assert.equal(addReadPageSources(b,out),out);
});

test('an existing citation to the same page with another fragment does not add unrelated pages',()=>{
 const b=body('web_search',{pages:[{url:'https://example.com/tutorial',title:'Tutorial',text:'Extra'}, {url:'https://example.com/docs#method',title:'Docs',text:'API'}]});
 const r=result('Answer [source](https://example.com/docs)');assert.equal(addReadPageSources(b,r),r);
});
