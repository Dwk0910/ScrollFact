import test from 'node:test';import assert from 'node:assert/strict';
import {prepareWebProgress} from '../src/web-progress.mjs';
const tools=['mcp__gemini_web__web_search','mcp__gemini_web__read_page'].map(name=>({type:'function',function:{name}}));
function add(b,q,urls,name=tools[0].function.name){const id=String(b.messages.length);b.messages.push({role:'assistant',tool_calls:[{id,function:{name,arguments:JSON.stringify({query:q})}}]},{role:'tool',tool_call_id:id,content:JSON.stringify({content:[{type:'text',text:JSON.stringify({sources:urls.map(url=>({url}))})}]})});}
const body=()=>({messages:[{role:'user',content:'Research'}],tools});
test('twenty productive searches are not capped',()=>{const b=body();for(let i=0;i<20;i++)add(b,'query '+i,['https://example.com/'+i]);assert.equal(prepareWebProgress(b),null);});
test('exact repeated query stops only search',()=>{const b=body();add(b,'Python latest',['https://python.org']);add(b,'  PYTHON latest ',['https://python.org']);assert.deepEqual(prepareWebProgress(b).body.tools,[tools[1]]);});
test('three renamed searches with identical sources detect lack of progress',()=>{const b=body();for(let i=0;i<3;i++)add(b,'different '+i,['https://python.org']);assert.ok(prepareWebProgress(b));add(b,'',['https://python.org/downloads'],tools[1].function.name);b.messages.at(-1).content=JSON.stringify({url:'https://python.org/downloads',text:'New page'});assert.equal(prepareWebProgress(b),null);});
test('new question resets evidence',()=>{const b=body();add(b,'x',[]);add(b,'x',[]);b.messages.push({role:'user',content:'Again please'});assert.equal(prepareWebProgress(b),null);});

import {prepareWebEvidence} from '../src/web-progress.mjs';
test('source reading is required only at final answer, not during searches',()=>{
 const b=body();b.tools[1].function.parameters={type:'object',properties:{url:{type:'string'}},required:['url']};add(b,'q',['https://example.com/source']);
 assert.equal(prepareWebEvidence(b,{choices:[{message:{tool_calls:[{function:{name:tools[0].function.name}}]}}]}),null);
 const r=prepareWebEvidence(b,{choices:[{message:{content:'Officially verified.'}}]});assert.ok(r);assert.deepEqual(r.body.tools[0].function.parameters.properties.url.enum,['https://example.com/source']);
 assert.throws(()=>r.check({choices:[{message:{content:'No'}}]}));
 r.check({choices:[{message:{tool_calls:[{function:{name:tools[1].function.name,arguments:JSON.stringify({url:'https://example.com/source'})}}]}}]});
 add(b,'',[],tools[1].function.name);b.messages.at(-1).content=JSON.stringify({url:'https://example.com/source',text:'Answer evidence'});assert.equal(prepareWebEvidence(b,{choices:[{message:{content:'Answer'}}]}),null);
});
test('old release page cannot satisfy a new version claim after another search',()=>{
 const b=body();b.tools[1].function.parameters={type:'object',properties:{url:{type:'string'}}};
 add(b,'old release',['https://www.python.org/downloads/release/python-3150/']);
 add(b,'',[],tools[1].function.name);b.messages.at(-1).content=JSON.stringify({url:'https://www.python.org/downloads/release/python-3150/',text:'Python 3.15.0 released October 9'});
 add(b,'new release',['https://www.python.org/downloads/release/python-3152/']);
 const r=prepareWebEvidence(b,{choices:[{message:{content:'Python 3.15.2 released October 25.'}}]});
 assert.deepEqual(r.body.tools[0].function.parameters.properties.url.enum,['https://www.python.org/downloads/release/python-3152/']);
 add(b,'',[],tools[1].function.name);b.messages.at(-1).content=JSON.stringify({url:'https://www.python.org/downloads/release/python-3152/',text:'Python 3.15.2 released October 25'});
 assert.equal(prepareWebEvidence(b,{choices:[{message:{content:'Python 3.15.2 released October 25.'}}]}),null);
});
test('latest version cannot be justified by an explicitly superseded release',()=>{
 const b={messages:[{role:'user',content:'오늘 최신 Python 버전과 날짜?'},{role:'assistant',tool_calls:[{id:'s',function:{name:'web_search'}}]},{role:'tool',tool_call_id:'s',content:JSON.stringify({sources:[{url:'https://python.org/downloads/'}],pages:[{url:'https://python.org/downloads/',text:'Python 3.15.0 has been superseded by Python 3.15.2. Python 3.15.2 Oct. 25, 2026'}]})}],tools:[]};
 const result=text=>({choices:[{message:{content:text}}]});
 b.messages[0].content=[{type:'text',text:'오늘 최신 Python 버전과 날짜?'}];
 const correction=prepareWebEvidence(b,result('최신은 3.15.0입니다.'));
 assert.equal(correction.reason,'superseded_version_claim');
 assert.throws(()=>correction.check(result('최신은 3.15.0입니다.')));
 correction.check(result('최신은 3.15.2이며 2026-10-25입니다.'));
 assert.equal(prepareWebEvidence(b,result('3.15.2')),null);
 b.messages[0].content='Python 3.15.0 출시 날짜?';
 assert.equal(prepareWebEvidence(b,result('3.15.0')),null);
});
