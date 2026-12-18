import test from 'node:test'
import assert from 'node:assert/strict'
import {checkedPatches} from '../src/replyGuard/patches.ts'
import {reviewRemote} from '../src/replyGuard/remote.ts'
const context={origin:'ScrollFact',sources:[{id:'p1',kind:'본문',text:'수업 중 제한에는 찬성하지만 쉬는 시간 금지에는 반대한다.'}]}
const draft='🙂 수업 시간에도 허용하자는 거네. 난 제한 찬성이야. 모든 제한에 반대하네.'
const finding={id:'f1',issue:'근거 없는 인과관계',draftQuote:'모든 제한에 반대하네.',evidenceKind:'logic',sourceId:'',quote:'',reason:'검토 사항 안내'}
function fixture(){
 const patch=(id,draftQuote,replacement)=>({id,issue:'발언 오해',draftQuote,replacement,operation:replacement?'replace':'delete',reason:'원문 범위를 구분했어요.',evidenceKind:'source',sourceId:'p1',quote:'수업 중 제한에는 찬성하지만',start:draft.indexOf(draftQuote),end:draft.indexOf(draftQuote)+draftQuote.length})
 return {schemaVersion:2,needed:true,status:'suggestions_available',reason:'잘못 이해한 부분만 수정했어요.',applicationMode:'atomic',edits:[patch('e1','수업 시간에도','쉬는 시간에는'),patch('e2','모든 제한에 반대하네.','')],findings:[],text:'🙂 쉬는 시간에는 허용하자는 거네. 난 제한 찬성이야. '}
}
test('multiple replacement/deletion patches preserve untouched author text and emoji',()=>{const result=checkedPatches(fixture(),draft,context,false,'NVIDIA AI');assert.equal(result.text,fixture().text);assert.equal(result.edits.length,2)})
test('edited spans, overlapping edits, citations and forged final text are independently checked',()=>{
 for(const mutate of [v=>v.edits[0].start++,v=>v.edits[0].quote='가짜',v=>v.text='AI 반박문',v=>v.edits.push({...v.edits[0],id:'e3'}),v=>v.edits[1].replacement='삭제 아님',v=>v.status='no_issue']){const v=fixture();mutate(v);assert.throws(()=>checkedPatches(v,draft,context,false,'NVIDIA AI'))}
})
test('finding-only is neutral, cannot apply, and differs from no issue',()=>{
 const v={schemaVersion:2,needed:false,status:'no_useful_edit',reason:'수정 없이 확인할 점을 안내해요.',edits:[],findings:[finding]}
 const result=checkedPatches(v,draft,context,false,'NVIDIA AI');assert.equal(result.reviewOnly,true);assert.equal(result.text,undefined)
 assert.throws(()=>checkedPatches({...v,status:'no_issue'},draft,context,false,'NVIDIA AI'))
 assert.equal(checkedPatches({...v,status:'no_issue',findings:[]},draft,context,false,'NVIDIA AI').reviewOnly,false)
 assert.equal(checkedPatches({...v,status:'review_incomplete',findings:[]},draft,context,false,'NVIDIA AI').reviewOnly,true)
})
test('v2 response must match request, draft and source versions',async()=>{
 let stale=false
 globalThis.chrome={runtime:{sendMessage:async m=>({ok:true,answer:{...fixture(),requestId:stale?'old':m.input.requestId,draftVersion:m.input.draftVersion,sourceVersion:m.input.sourceVersion}})}}
 try{assert.equal((await reviewRemote(draft,context,new AbortController().signal)).text,fixture().text);assert.equal((await reviewRemote(draft,context,new AbortController().signal,3,[],'잘못 읽은 범위 수정')).text,fixture().text);stale=true;await assert.rejects(reviewRemote(draft,context,new AbortController().signal),/이전 초안/)}finally{delete globalThis.chrome}
})
test('insertion uses a zero-width position and preserves its anchor verbatim',()=>{
 for(const placement of ['before','after']){
  const v=fixture();const anchor='난 제한 찬성이야.';const start=draft.indexOf(anchor)+(placement==='after'?anchor.length:0)
  v.edits=[{...v.edits[0],operation:'insert',placement,draftQuote:anchor,replacement:'추가 조건. ',start,end:start}]
  v.text=draft.slice(0,start)+'추가 조건. '+draft.slice(start)
  const result=checkedPatches(v,draft,context,false,'NVIDIA AI');assert.equal(result.text,v.text);assert.equal(result.edits[0].start,result.edits[0].end)
  const bad=structuredClone(v);bad.edits[0].end++;assert.throws(()=>checkedPatches(bad,draft,context,false,'NVIDIA AI'))
 }
})
test('deletion-only stays deletion-only rather than generating a new comment',()=>{
 const v=fixture();v.edits=[v.edits[1]];v.text=draft.slice(0,v.edits[0].start)
 const result=checkedPatches(v,draft,context,false,'NVIDIA AI');assert.equal(result.text,v.text);assert.equal(result.edits[0].replacement,'')
})

test('unsupported time qualifier is removed without substituting another assertion',()=>{
 const draft='수업 시간에도 쓰자는 거네.'
 const span='수업 시간에도 '
 const raw={schemaVersion:2,needed:true,status:'suggestions_available',applicationMode:'atomic',reason:'잘못 덧붙인 시간 범위만 삭제했어요.',findings:[],text:'쓰자는 거네.',edits:[{id:'e1',operation:'delete',placement:'',issue:'발언 오해',draftQuote:span,replacement:'',start:0,end:span.length,evidenceKind:'source',sourceId:'p1',quote:context.sources[0].text,reason:'원문에 없는 시간 범위입니다.'}]}
 const result=checkedPatches(raw,draft,context,false,'NVIDIA AI')
 assert.equal(result.text,'쓰자는 거네.')
 assert.equal(result.edits[0].replacement,'')
 assert.throws(()=>checkedPatches({...raw,text:'쉬는 시간에는 쓰자는 거네.'},draft,context,false,'NVIDIA AI'))
})
