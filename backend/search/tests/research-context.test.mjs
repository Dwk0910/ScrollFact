import test from 'node:test';
import assert from 'node:assert/strict';
import {boundedResearchHistory} from '../research-context.mjs';
import {nativeRequest,verifiedResult,research} from '../research.mjs';
const page=(url,text)=>({url,text,text_offset:0,text_total_chars:text.length});
const history=(pages)=>({messages:[{role:'system',content:'Read only original quotes.'},{role:'user',content:'selected public claim'},...pages.flatMap((p,i)=>[{role:'assistant',tool_calls:[{id:`c${i}`,function:{name:'read_page',arguments:JSON.stringify({url:p.url})}}],nativeParts:[{functionCall:{id:`c${i}`,name:'read_page',args:{url:p.url}}}]},{role:'tool',name:'read_page',tool_call_id:`c${i}`,nativeCallId:`c${i}`,content:JSON.stringify(p)}])],tools:[]});
test('history budget preserves exact excerpts, UTF-8 size and tool pairing without mutating collected sources',()=>{
 const pages=Array.from({length:5},(_,i)=>page(`https://example.org/${i}`,'공식 기록의 확인 가능한 문장입니다. '.repeat(300)));
 const body=history(pages),original=JSON.stringify(body),request=boundedResearchHistory(body,nativeRequest,15000);
 assert.ok(Buffer.byteLength(JSON.stringify(nativeRequest(request)))<=15000);
 assert.equal(JSON.stringify(body),original);
 assert.equal(request.messages.length,body.messages.length);
 for(const msg of request.messages.filter(m=>m.role==='tool')){const p=JSON.parse(msg.content);assert.ok(pages.find(x=>x.url===p.url).text.startsWith(p.text));assert.equal(p.truncated,true);assert.equal(p.next_offset,p.text.length);}
});
test('duplicate page excerpts are sent once and unseen omitted text cannot support a final verdict',()=>{
 const p=page('https://example.org/source','읽은 내용입니다. '.repeat(500)+'마지막에만 있는 별도 근거입니다.');
 const request=boundedResearchHistory(history([p,p]),nativeRequest,6500);
 const outputs=request.messages.filter(m=>m.role==='tool').map(m=>JSON.parse(m.content));
 assert.equal(outputs[0].text,undefined);assert.ok(outputs[1].text);assert.ok(outputs[1].truncated);
 assert.throws(()=>verifiedResult(request,JSON.stringify({status:'supported',explanation:'검증',citations:[{url:p.url,quote:'마지막에만 있는 별도 근거입니다.',relation:'supports',sourceType:'primary_record'}],perspectives:[]})),/inexact/);
});
test('noncompressible instructions are rejected locally instead of sending an oversized request',()=>{
 assert.throws(()=>boundedResearchHistory({messages:[{role:'user',content:'가'.repeat(10000)}],tools:[]},nativeRequest,12000),/research_context_limit/);
});
test('a provider 413 retries only a genuinely smaller evidence request',async()=>{
 let calls=0,large=0,small=0;
 const url='https://example.org/read',quote='검증 대상의 정확한 조건입니다.';
 const envelope=parts=>({candidates:[{finishReason:'STOP',content:{role:'model',parts}}]});
 const result=await research({claim:quote,title:'제목',url:'https://example.org/article'},{web:{run:async()=>page(url,quote+' 부가 문장입니다.'.repeat(1800))},invoke:async payload=>{
  calls++;const size=Buffer.byteLength(JSON.stringify(payload));
  if(calls===1)return envelope([{functionCall:{id:'read',name:'read_page',args:{url}}}]);
  if(calls===2){large=size;throw Object.assign(Error('too large'),{status:413});}
  small=size;return envelope([{text:JSON.stringify({status:'uncertain',explanation:'확인한 범위만 안내합니다.',citations:[{url,quote,relation:'context',sourceType:'secondary_report'}],perspectives:[]})}]);
 }});
 assert.equal(calls,3);assert.ok(small<large);assert.ok(small<=12000);assert.equal(result.status,'uncertain');
});

test('large stale model explanations are dropped while exact tool evidence and call pairs remain',()=>{
 const p=page('https://example.org/record','검증을 위한 정확한 원문 문장입니다.');
 const body=history([p]);body.messages.push({role:'assistant',content:'이미 했던 설명입니다.'.repeat(3000)});
 body.messages.push({role:'system',content:'Return a concise result.'});
 const bounded=boundedResearchHistory(body,nativeRequest,7000);
 assert.ok(Buffer.byteLength(JSON.stringify(nativeRequest(bounded)))<=7000);
 assert.equal(bounded.messages.filter(m=>m.role==='tool').length,1);
 assert.equal(JSON.parse(bounded.messages.find(m=>m.role==='tool').content).text,p.text);
});

test('long research retains recent evidence and marks older excerpts omitted without breaking tool pairs',()=>{
 const body=history(Array.from({length:18},(_,i)=>page(`https://example.org/${i}`,'실제로 읽은 문장입니다. '.repeat(150))));
 const request=boundedResearchHistory(body,nativeRequest,12000);
 assert.ok(Buffer.byteLength(JSON.stringify(nativeRequest(request)))<=12000);
 const tools=request.messages.filter(m=>m.role==='tool');assert.equal(tools.length,18);
 assert.ok(tools.some(m=>JSON.parse(m.content).omitted));
 assert.ok(JSON.parse(tools.at(-1).content).text);
});
