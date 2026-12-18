import test from 'node:test';import assert from 'node:assert/strict';import {webEvidenceState} from '../src/web-evidence-state.mjs';
test('different find sections at offset zero retain both pieces of evidence',()=>{
 const b={messages:[{role:'user',content:'Compare read_bytes/read_text'}]};
 const add=(id,find,text)=>b.messages.push({role:'assistant',tool_calls:[{id,function:{name:'read_page',arguments:JSON.stringify({url:'https://docs.python.org/3/library/pathlib.html',find})}}]},{role:'tool',tool_call_id:id,content:JSON.stringify({url:'https://docs.python.org/3/library/pathlib.html',find,text,text_offset:0})});
 add('a','read_bytes','read_bytes returns bytes');add('b','read_text','read_text returns str');let s=webEvidenceState(b);assert.match(s.uniquePages[0].text,/returns bytes/);assert.match(s.uniquePages[0].text,/returns str/);assert.equal(s.uniquePages[0].segments.length,2);
 add('c','read_text','read_text returns str');s=webEvidenceState(b);assert.equal(s.events.at(-1).newPages.length,0);assert.equal(s.uniquePages[0].segments.length,2);
});

test('shorter excerpts of same section are not new research progress and retain evidence',()=>{
 const b={messages:[{role:'user',content:'Find fact'}]};const text='Official documentation landing page '.repeat(100);
 for(const [i,n]of [3000,1800,900].entries())b.messages.push({role:'assistant',tool_calls:[{id:String(i),function:{name:'web_search',arguments:JSON.stringify({query:'query '+i,preferred_domains:['example.org']})}}]},{role:'tool',tool_call_id:String(i),content:JSON.stringify({sources:[],pages:[{url:'https://example.org',text:text.slice(0,n),truncated:true}]})});
 const s=webEvidenceState(b);assert.equal(s.events[0].newPages.length,1);assert.equal(s.events[1].newPages.length,0);assert.equal(s.events[2].newPages.length,0);assert.equal(s.uniquePages[0].text,text.slice(0,3000));
});
