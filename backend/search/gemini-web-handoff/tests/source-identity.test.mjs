import test from 'node:test';import assert from 'node:assert/strict';
import {prepareSourceIdentity,enforceSourceIdentity,schoolTarget} from '../src/source-identity.mjs';
const body=(pages,q='오늘 오남고등학교 학사일정좀 가져와봐')=>({messages:[{role:'user',content:q},{role:'assistant',tool_calls:[{id:'a',function:{name:'mcp__gemini_web__web_search'}}]},{role:'tool',tool_call_id:'a',content:JSON.stringify({pages})}]});
const result=text=>({choices:[{message:{content:text}}]});
const page=(title,text=title)=>({title,text,url:'https://example.com/'+encodeURIComponent(title)});
test('reject screenshot case: other middle/high school and preserve input',()=>{
 const b=body([page('오남중학교 학사일정'),page('진건고등학교 학사일정')]);const before=JSON.stringify(b),events=[];
 const p=prepareSourceIdentity(b,e=>events.push(e));assert.equal(JSON.stringify(b),before);assert.equal(JSON.parse(p.messages[2].content).pages.length,0);assert.equal(events[0].count,2);
 const out=enforceSourceIdentity(p,result('12월 7일 시험입니다.'));assert.doesNotMatch(out.choices[0].message.content,/12월 7일/);assert.match(out.choices[0].message.content,/확보하지 못했습니다/);
});
test('school mentioned in unrelated page does not validate its schedule',()=>{
 const p=prepareSourceIdentity(body([page('진건고등학교 학사일정','관련 학교 오남고등학교')]));assert.equal(JSON.parse(p.messages[2].content).pages.length,0);
});
test('correct school evidence survives and lets normal answer through',()=>{
 const p=prepareSourceIdentity(body([page('오남고등학교 학사일정','오남고등학교 2026년 12월')]));const r=result('확인한 일정입니다.');assert.equal(enforceSourceIdentity(p,r),r);
});
test('comparison and unrelated coding tasks are unaffected',()=>{
 for(const q of ['오남중학교와 오남고등학교 학사일정을 비교해줘','학교 시간표 코드를 수정해줘']){const b=body([],q);assert.equal(schoolTarget(b),null);assert.equal(prepareSourceIdentity(b),b);}
});
test('tool calls remain available for finding the correct school',()=>{
 const r={choices:[{message:{content:'학교가 다른 자료라 다시 확인하겠습니다.',tool_calls:[{id:'b',function:{name:'web_search'}}]}}]};assert.equal(enforceSourceIdentity(body([]),r),r);
});
test('a citation to an incorrect school blocks even with a correct page read',()=>{
 const wrong=page('진건고등학교');const b=body([wrong,page('오남고등학교')]);const out=enforceSourceIdentity(b,result(`[일정](${wrong.url})`));assert.match(out.choices[0].message.content,/확보하지 못했습니다/);
});
