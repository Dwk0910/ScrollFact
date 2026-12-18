import test from 'node:test';import assert from 'node:assert/strict';import {compactWebOutput} from '../src/web-output.mjs';import {webEvidenceState} from '../src/web-evidence-state.mjs';
test('large multilingual MCP output stays valid bounded JSON with exact pageable excerpts',()=>{
 const text='공식 발표\nPython 3.15.2 released October 25, 2026.\n'.repeat(1200),input={sources:[{url:'https://python.org/',title:'Official'}],pages:[{url:'https://python.org/',text,links:Array.from({length:60},(_,i)=>({url:'https://python.org/'+i,title:'link'}))}]};
 const out=compactWebOutput(input);assert.ok(Buffer.byteLength(JSON.stringify(out))<=8000);assert.equal(JSON.parse(JSON.stringify(out)).pages[0].text,out.pages[0].text);assert.ok(text.startsWith(out.pages[0].text));assert.equal(out.pages[0].next_offset,out.pages[0].text.length);assert.equal(out.pages[0].text_total_chars,text.length);assert.equal(input.pages[0].text,text);
 const next=compactWebOutput({url:'https://python.org/',text:text.slice(out.pages[0].next_offset),text_offset:out.pages[0].next_offset,text_total_chars:text.length});assert.equal(next.next_offset,next.text_offset+next.text.length);assert.equal(next.text,text.slice(next.text_offset,next.next_offset));
});
test('page excerpts retain earlier evidence and unchanged repeated offsets do not unlock search',()=>{
 const body={messages:[{role:'user',content:'Read source'}]};const add=(id,offset,text)=>body.messages.push({role:'assistant',tool_calls:[{id,function:{name:'read_page',arguments:JSON.stringify({url:'https://example.org/',offset})}}]},{role:'tool',tool_call_id:id,content:JSON.stringify({url:'https://example.org/',text,text_offset:offset})});
 add('a',0,'Version 3.15.2');add('b',100,'Release date October 25');add('c',0,'Version 3.15.2');const state=webEvidenceState(body);assert.match(state.uniquePages[0].text,/Version 3.15.2/);assert.match(state.uniquePages[0].text,/Release date October 25/);assert.equal(state.events.at(-1).newPages.length,0);
});
test('semantic main text preserves release evidence without navigation token overhead',async()=>{
 const {pageText}=await import('../src/web-tools.mjs');
 const p=pageText('<title>Release</title><nav>'+('Navigation '.repeat(1000))+'</nav><main><h1>Python 3.15.2</h1><p>Release date: October 25, 2026</p></main><footer>Footer</footer>','https://example.org/release');
 assert.match(p.text,/3.15.2/);assert.match(p.text,/October 25, 2026/);assert.doesNotMatch(p.text,/Navigation|Footer/);assert.equal(p.title,'Release');
});
test('release labels outside main content are retained as exact page evidence',async()=>{
 const {pageText}=await import('../src/web-tools.mjs');const p=pageText('<main>Product introduction</main><footer><b>v26.13.1</b> Latest LTS</footer>','https://example.org/');assert.match(p.text,/v26.13.1 Latest LTS/);
});
