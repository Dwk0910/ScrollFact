import test from 'node:test'
import assert from 'node:assert/strict'
import { reviewRemote } from '../src/replyGuard/remote.ts'
import {checked} from '../src/replyGuard/suggest.ts'

test('분석 전에는 보내지 않고, Groq 장애와 수정 불필요를 구분한다',async()=>{
  const sent=[]
  let response={ok:true,answer:{needed:false}}
  globalThis.chrome={runtime:{sendMessage:async m=>{sent.push(m);return response}}}
  const context={origin:'ScrollFact',sources:[{id:'p',kind:'본문',text:'검토 중입니다.'}]}
  try{
    assert.equal(await reviewRemote('확정됐습니다.',{...context,origin:'화면 원문'},new AbortController().signal),null)
    assert.equal(sent.length,0)
    await assert.rejects(reviewRemote('확정됐습니다.',{...context,incomplete:true},new AbortController().signal),/연결된 조건/)
    assert.equal(sent.length,0)
    assert.equal((await reviewRemote('확정됐습니다.',context,new AbortController().signal)).clear,true)
    response={ok:false,detail:'Groq HTTP 429'}
    await assert.rejects(reviewRemote('확정됐습니다.',context,new AbortController().signal),/429/)
    response={ok:true,answer:{needed:true,issue:'확실성 과장',draftQuote:'확정',sourceId:'p',quote:'없는 근거',text:'변경',reason:'검토 중'}}
    await assert.rejects(reviewRemote('확정됐습니다.',context,new AbortController().signal),/수정 구간/)
    const ac=new AbortController();ac.abort()
    await assert.rejects(reviewRemote('확정됐습니다.',context,ac.signal),{name:'AbortError'})
  }finally{delete globalThis.chrome}
})


test('수정할 필요 없는 이유를 전달하고 사용자 추가 요청을 별도 모드로 보낸다',async()=>{
  const sent=[]
  const context={origin:'ScrollFact',sources:[{id:'p',kind:'본문',text:'연결된 본문'}]}
  globalThis.chrome={runtime:{sendMessage:async m=>{sent.push(m);return {ok:true,answer:{needed:false,reason:'이미 자신의 의견으로 구분해서 썼어요.'}}}}}
  try{
    const result=await reviewRemote('내 생각이야.',context,new AbortController().signal,3,[],'말투는 그대로 둬')
    assert.deepEqual(result,{clear:true,reason:'이미 자신의 의견으로 구분해서 썼어요.',source:'Groq AI'})
    assert.equal(sent[0].input.style,3)
    assert.equal(sent[0].input.deletionOnly,false)
    assert.equal(sent[0].input.userRequest,'말투는 그대로 둬')
    assert.equal(sent[0].input.draft,'내 생각이야.')
  }finally{delete globalThis.chrome}
})

test('명시적 표현 다듬기는 가짜 원문 근거 없이 처리하고 자동 제안에는 허용하지 않는다',()=>{
 const raw={needed:true,issue:'표현 다듬기',draftQuote:'',sourceId:'',quote:'',text:'바꾼 표현',reason:'요청한 표현을 다듬었어요.'}
 const context={origin:'ScrollFact',sources:[{id:'p',kind:'본문',text:'기사'}]}
 assert.equal(checked(raw,'원래 표현',context),null)
 assert.equal(checked(raw,'원래 표현',context,true).text,'바꾼 표현')
})


test('NVIDIA 검토 결과의 제공자 표시를 그대로 전달한다',async()=>{
  const context={origin:'ScrollFact',sources:[{id:'p',kind:'본문',text:'연결된 본문'}]}
  globalThis.chrome={runtime:{sendMessage:async()=>({ok:true,answer:{needed:false,provider:'NVIDIA',reason:'오해할 부분이 없어요.'}})}}
  try{
    const result=await reviewRemote('내 생각이야.',context,new AbortController().signal)
    assert.equal(result.source,'NVIDIA AI')
    assert.equal(result.clear,true)
  }finally{delete globalThis.chrome}
})

test('미완료 응답은 같은 초안으로 자동 재검토하고 정상 결과는 반복하지 않는다',async()=>{
 const context={origin:'ScrollFact',sources:[{id:'p',kind:'본문',text:'기사'}]},sent=[],progress=[]
 globalThis.chrome={runtime:{sendMessage:async m=>{
  sent.push(m)
  return {ok:true,answer:{...m.input,schemaVersion:2,needed:false,status:sent.length===1?'review_incomplete':'no_issue',reason:'검토 결과',edits:[],findings:[]}}
 }}}
 try{
  const result=await reviewRemote('내 의견임.',context,new AbortController().signal,0,[],'',p=>progress.push(p))
  assert.equal(sent[0].input.deletionOnly,false)
  assert.equal(sent.length,2);assert.notEqual(sent[0].id,sent[1].id)
  assert.equal(sent[0].input.draftVersion,sent[1].input.draftVersion);assert.equal(sent[0].input.sourceVersion,sent[1].input.sourceVersion)
  assert.equal(result.clear,true);assert.equal(result.retryable,undefined);assert.equal(progress[0].stage,'fallback')
 }finally{delete globalThis.chrome}
})
test('미완료 자동 재검토는 두 번으로 제한하며 실패를 정상 체크로 바꾸지 않는다',async()=>{
 const context={origin:'ScrollFact',sources:[{id:'p',kind:'본문',text:'기사'}]};let count=0
 globalThis.chrome={runtime:{sendMessage:async m=>{count++;return {ok:true,answer:{...m.input,schemaVersion:2,needed:false,status:'review_incomplete',reason:'검토 중단',edits:[],findings:[]}}}}}
 try{const result=await reviewRemote('내 의견임.',context,new AbortController().signal);assert.equal(count,2);assert.equal(result.retryable,true);assert.equal(result.reviewOnly,true)}finally{delete globalThis.chrome}
})
