import test from 'node:test'
import assert from 'node:assert/strict'
import { reviewRemote } from '../src/replyGuard/remote.ts'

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
    assert.equal(await reviewRemote('확정됐습니다.',context,new AbortController().signal),'clear')
    response={ok:false,detail:'Groq HTTP 429'}
    await assert.rejects(reviewRemote('확정됐습니다.',context,new AbortController().signal),/429/)
    response={ok:true,answer:{needed:true,issue:'확실성 과장',draftQuote:'확정',sourceId:'p',quote:'없는 근거',text:'변경',reason:'검토 중'}}
    assert.equal(await reviewRemote('확정됐습니다.',context,new AbortController().signal),null)
    const ac=new AbortController();ac.abort()
    await assert.rejects(reviewRemote('확정됐습니다.',context,ac.signal),{name:'AbortError'})
  }finally{delete globalThis.chrome}
})
