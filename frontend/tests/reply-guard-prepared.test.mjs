import test from 'node:test'
import assert from 'node:assert/strict'
import {articleReplyGuard} from '../src/replyGuard/preparedIntent.ts'

const article='https://n.news.naver.com/article/056/0012310537?ntype=RANKING#comments'
const phrase='아는 사람 챙겨주려는 거네'
const signal=new AbortController().signal
const empty={origin:'화면 원문',sources:[],incomplete:true}
const noRequest=async()=>assert.fail('unexpected remote review')

test('the intent phrase alone opens all three local edits without selected passages',async()=>{
  const guard=articleReplyGuard(()=>article,()=>empty,noRequest)
  const draft=phrase+'.'
  const context=guard.readContext(null,draft)
  assert.equal(context.origin,'ScrollFact')
  const expected=['좀 찜찜하네.','왜 자꾸 거기서 여는지 궁금하네.','좀 찜찜하네. 다른 데랑 비교한 자료도 안 내놨다며.']
  for(const [style,text] of expected.entries()){
    const result=await guard.review(draft,context,signal,style)
    assert.equal(result.text,text)
    assert.equal(result.prepared,true)
    assert.equal(result.issue,'의도 추측')
    assert.equal(result.edits[0].draftQuote,phrase)
    if(style===2)assert.equal(result.evidence.text,result.quote)
  }
})

test('preserves surrounding text, punctuation, UTF-16 offsets and repeated phrases',async()=>{
  const guard=articleReplyGuard(()=>article,()=>empty,noRequest)
  const draft='😲 '+phrase+'! 아는\u00a0사람\n챙겨주려는\u200b거네?'
  const result=await guard.review(draft,guard.readContext(null,draft),signal)
  assert.equal(result.text,'😲 좀 찜찜하네! 좀 찜찜하네?')
  for(const edit of result.edits)assert.equal(draft.slice(edit.start,edit.end),edit.draftQuote)
})

test('other drafts and other articles retain normal review routing',async()=>{
  let url=article
  const guard=articleReplyGuard(()=>url,()=>empty,async()=>null)
  for(const [page,draft] of [[article,'다른 댓글'],[article.replace('10537','10538'),phrase]]){
    url=page
    assert.equal(guard.readContext(null,draft),empty)
    assert.equal(await guard.review(draft,empty,signal),null)
  }
})

test('first review reveals the reason progressively, switching tabs skips playback',async t=>{
  t.mock.timers.enable({apis:['setTimeout']})
  const guard=articleReplyGuard(()=>article,()=>empty,noRequest)
  const context=guard.readContext(null,phrase)
  const chunks=[]
  const review=style=>guard.review(phrase,context,signal,style,[],'',event=>chunks.push(event.text))
  const first=review(0)
  t.mock.timers.tick(1799)
  await Promise.resolve()
  assert.equal(chunks.length,0)
  t.mock.timers.tick(1)
  await Promise.resolve()
  assert.equal(chunks.length,1)
  for(let i=0;i<32;i++){
    t.mock.timers.tick(250)
    await Promise.resolve()
  }
  const result=await first
  assert.ok(chunks.length>1)
  assert.equal(chunks.at(-1),result.reason)
  assert.ok(chunks.every((s,i)=>result.reason.startsWith(s)&&(!i||s.length>chunks[i-1].length)))
  chunks.length=0
  await review(1)
  await review(2)
  assert.deepEqual(chunks,[])
})

test('changing the draft cancels pending reveal',async()=>{
  const guard=articleReplyGuard(()=>article,()=>empty,noRequest)
  const controller=new AbortController()
  const result=guard.review(phrase,guard.readContext(null,phrase),controller.signal,0,[],'',()=>assert.fail())
  controller.abort()
  await assert.rejects(result,{name:'AbortError'})
})
