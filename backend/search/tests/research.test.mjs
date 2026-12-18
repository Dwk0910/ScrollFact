import test from 'node:test';
import assert from 'node:assert/strict';
import {research,verifiedResult,nativeRequest} from '../research.mjs';
const url='https://example.org/source',text='2026년 12월 7일 공공도서관이 문을 엽니다.';
const envelope=parts=>({candidates:[{finishReason:'STOP',content:{role:'model',parts}}]});
const final={status:'supported',explanation:'도서관의 공지와 날짜가 같아요.',citations:[{url,quote:text,relation:'supports',sourceType:'primary_record'}],perspectives:[]};
const history={messages:[{role:'user',content:'claim'},{role:'assistant',tool_calls:[{id:'1',function:{name:'read_page',arguments:JSON.stringify({url})}}]},{role:'tool',tool_call_id:'1',content:JSON.stringify({url,text,title:'공지'})}]};
test('only actually read exact quotations may support a verdict',()=>{assert.equal(verifiedResult(history,JSON.stringify(final)).status,'supported');for(const patch of [{url:'https://example.org/unread'},{quote:'도서관은 12월 8일에 엽니다.'}])assert.throws(()=>verifiedResult(history,JSON.stringify({...final,citations:[{...final.citations[0],...patch}]})),/unread_or_inexact/)});
test('search snippets are not evidence and an unrelated context citation cannot prove a verdict',()=>{assert.throws(()=>verifiedResult({messages:[{role:'user',content:'claim'}]},JSON.stringify(final)),/no_read_evidence/);assert.throws(()=>verifiedResult(history,JSON.stringify({...final,citations:[{...final.citations[0],relation:'context'}]})),/missing_verdict_evidence/)});
test('native tool loop preserves model thought signatures and matching tool output',async()=>{let n=0;const signature='opaque-original-signature';const result=await research({claim:text,title:'도서관 안내',url:'https://example.org/article'},{web:{run:async(name,args)=>{assert.equal(name,'read_page');assert.equal(args.url,url);return {url,text,title:'공지'}}},invoke:async payload=>{if(n++===0)return envelope([{functionCall:{name:'read_page',args:{url}},thoughtSignature:signature}]);assert.equal(payload.contents[1].parts[0].thoughtSignature,signature);assert.equal(payload.contents[2].parts[0].functionResponse.response.text,text);return envelope([{text:JSON.stringify(final)}])}});assert.equal(result.readPageCount,1)});
test('host applies progress guard check, rather than merely removing declaration',async()=>{let n=0;await assert.rejects(research({claim:text,title:'공지',url},{web:{run:async()=>({sources:[{url}]})},invoke:async payload=>{if(n===2)assert.ok(!payload.tools[0].functionDeclarations.some(x=>x.name==='web_search'));n++;return envelope([{functionCall:{name:'web_search',args:{query:'도서관 개관'}}}])}}),/Repeated searches/);assert.equal(n,3)});
test('host executes evidence repair and requires an actual read before final',async()=>{let n=0;const result=await research({claim:text,title:'공지',url:'https://example.org/article'},{web:{run:async name=>name==='web_search'?{sources:[{url}]}:{url,text}},invoke:async payload=>{n++;if(n===1)return envelope([{functionCall:{name:'web_search',args:{query:'도서관 개관'}}}]);if(n===2||n===4)return envelope([{text:JSON.stringify(final)}]);assert.equal(payload.toolConfig.functionCallingConfig.mode,'ANY');return envelope([{functionCall:{name:'read_page',args:{url}}}])}});assert.equal(n,4);assert.equal(result.citations[0].quote,text)});
test('cancel/deadline stops before provider invocation and unsafe search query is rejected',async()=>{await assert.rejects(research({claim:text},{remainingMs:()=>0,invoke:()=>assert.fail(),web:{}}),/deadline/);await assert.rejects(research({claim:text},{invoke:async()=>envelope([{functionCall:{name:'web_search',args:{query:'private@example.org'}}}]),web:{run:()=>assert.fail()}}),/non_public_query/)});
test('when tools are removed, native request contains no empty tool config',()=>{assert.equal(nativeRequest({messages:[{role:'user',content:'x'}],tools:[]}).tools,undefined)});

test('MCP JSON schema is adapted to Gemini native Schema without unsupported fields',()=>{const p=nativeRequest({messages:[{role:'user',content:'x'}],tools:[{function:{name:'read_page',description:'read',parameters:{type:'object',additionalProperties:false,properties:{url:{type:'string',maxLength:4000}},required:['url']}}}]});const schema=p.tools[0].functionDeclarations[0].parameters;assert.equal(schema.additionalProperties,undefined);assert.equal(schema.properties.url.maxLength,undefined);assert.deepEqual(schema.required,['url']);});

test('secondary reports cannot turn a matching quote into verified fact',()=>{const r=verifiedResult(history,JSON.stringify({...final,citations:[{...final.citations[0],sourceType:'secondary_report'}]}));assert.equal(r.status,'uncertain');assert.match(r.explanation,/1차 자료/);});

test('overstatement needs read primary evidence that contradicts the excessive scope',()=>{
 const overstated={...final,status:'overstated',citations:[{...final.citations[0],relation:'contradicts'}]};
 assert.equal(verifiedResult(history,JSON.stringify(overstated)).status,'overstated');
 assert.throws(()=>verifiedResult(history,JSON.stringify({...overstated,citations:[{...overstated.citations[0],relation:'context'}]})),/missing_verdict_evidence/);
 assert.equal(verifiedResult(history,JSON.stringify({...overstated,citations:[{...overstated.citations[0],sourceType:'secondary_report'}]})).status,'uncertain');
});

test('same-article evidence triggers a bounded independent-source search, not a terminal error',async()=>{
 let n=0;const progress=[];
 const result=await research({claim:text,title:'공지',url},{progress:p=>progress.push(p.message),web:{run:async()=>({url,text})},invoke:async()=>{n++;return n===1?envelope([{functionCall:{name:'read_page',args:{url}}}]):envelope([{text:JSON.stringify(final)}])}});
 assert.equal(result.status,'uncertain');assert.match(result.explanation,/독립된 근거/);assert.equal(n,4);assert.equal(progress.filter(p=>p.includes('독립된 원문')).length,2);
});
test('independent evidence found after the article-only answer can complete verification',async()=>{
 let n=0;const other='https://independent.example.org/record';
 const result=await research({claim:text,title:'공지',url},{web:{run:async(_,args)=>({url:args.url,text})},invoke:async()=>{
 n++;if(n===1||n===3)return envelope([{functionCall:{name:'read_page',args:{url:n===1?url:other}}}]);
 return envelope([{text:JSON.stringify(n===2?final:{...final,citations:[{...final.citations[0],url:other}]})}]);}});
 assert.equal(n,4);assert.equal(result.status,'supported');assert.equal(result.citations[0].url,other);
});

test('portal tracking URLs and publisher mirrors cannot self-verify',async()=>{
 const original='https://n.news.naver.com/article/001/0001234?cds=news_media_pc';
 const mirror='https://news.kbs.co.kr/news/view.do?ncd=1234';
 let n=0;
 const claim='일부 중대 범죄에 한해 연령을 낮추자는 논의가 있었습니다. 정부는 일률 하향을 선택했습니다.';
 const verdict={...final,citations:[{...final.citations[0],url:mirror,quote:claim}],explanation:'원문과 일치합니다.'};
 const result=await research({claim,url:original,title:'촉법 연령 하향을 둘러싼 논의와 쟁점',articleText:claim},{web:{run:async()=>({url:mirror,title:'촉법 연령 하향을 둘러싼 논의와 쟁점 | KBS 뉴스',text:claim})},invoke:async()=>++n===1?envelope([{functionCall:{name:'read_page',args:{url:mirror}}}]):envelope([{text:JSON.stringify(verdict)}])});
 assert.equal(result.status,'uncertain');assert.match(result.explanation,/같은 기사/);
});
test('same article proof plus unrelated independent context is not verification',async()=>{
 let n=0;const other='https://record.example.net/context';
 const verdict={...final,citations:[...final.citations,{url:other,quote:text,relation:'context',sourceType:'primary_record'}]};
 const result=await research({claim:text,title:'공지',url},{web:{run:async(_,args)=>({url:args.url,text})},invoke:async()=>++n===1?envelope([{functionCall:{name:'read_page',args:{url}}},{functionCall:{name:'read_page',args:{url:other}}}]):envelope([{text:JSON.stringify(verdict)}])});
 assert.equal(result.status,'uncertain');assert.match(result.explanation,/독립된 근거/);
});
test('English verdict is rewritten in Korean before returning',async()=>{
 let n=0;
 const result=await research({claim:text,title:'공지',url:'https://example.org/article'},{web:{run:async()=>({url,text})},invoke:async()=>{n++;return n===1?envelope([{functionCall:{name:'read_page',args:{url}}}]):envelope([{text:JSON.stringify({...final,explanation:n===2?'The official notice confirms the date.':'공식 공지에 같은 날짜가 명시되어 있어요.'})}])}});
 assert.equal(n,3);assert.match(result.explanation,/공식 공지/);assert.equal(result.status,'supported');
});

test('inexact citation is repaired against the same read evidence automatically',async()=>{
 let n=0;const result=await research({claim:text,title:'선택 기사',url:'https://example.org/article'},{web:{run:async()=>({url,text})},invoke:async payload=>{
 n++;if(n===1)return envelope([{functionCall:{name:'read_page',args:{url}}}]);
 if(n===3)assert.match(payload.systemInstruction.parts[0].text,/failed exact-source validation/);
 return envelope([{text:JSON.stringify(n===2?{...final,citations:[{...final.citations[0],quote:'모델이 바꿔 쓴 인용 문장입니다.'}]}:final)}]);}});
 assert.equal(n,3);assert.equal(result.status,'supported');assert.equal(result.citations[0].quote,text);
});
test('persistently fabricated quotations never become verified or remain as cited evidence',async()=>{
 let n=0;const result=await research({claim:text,title:'선택 기사',url:'https://example.org/article'},{web:{run:async()=>({url,text})},invoke:async()=>{
 n++;return n===1?envelope([{functionCall:{name:'read_page',args:{url}}}]):envelope([{text:JSON.stringify({...final,citations:[{...final.citations[0],quote:'원문에 없는 조작된 인용입니다.'}]})}]);}});
 assert.equal(n,4);assert.equal(result.status,'uncertain');assert.deepEqual(result.citations,[]);assert.match(result.explanation,/대조하지 못/);
});

test('long research reserves a final turn without promoting the article itself to evidence',async()=>{
 let n=0,remaining=60000;
 const result=await research({claim:text,title:'공지',url},{remainingMs:()=>remaining,web:{run:async()=>{remaining=41000;return {url,text};}},invoke:async payload=>{
  if(n++===0)return envelope([{functionCall:{name:'read_page',args:{url}}}]);
  assert.equal(payload.tools,undefined);assert.match(payload.systemInstruction.parts[0].text,/Finish now/);
  return envelope([{text:JSON.stringify(final)}]);
 }});
 assert.equal(n,2);assert.equal(result.status,'uncertain');assert.match(result.explanation,/독립된 근거/);
});
