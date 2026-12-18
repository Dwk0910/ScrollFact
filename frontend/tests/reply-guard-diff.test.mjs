import test from 'node:test'
import assert from 'node:assert/strict'
import {draftEdits} from '../src/replyGuard/diff.ts'
function apply(before,edits){for(const e of [...edits].reverse()){assert.equal(before.slice(e.start,e.end),e.before);before=before.slice(0,e.start)+e.after+before.slice(e.end)}return before}
test('승인된 예시에서 잘못 읽은 구절만 바꾸고 나머지를 보존한다',()=>{
 const before='수업 시간에도 폰 쓰게 해달라는 거네. 난 수업 중엔 금지해야 한다고 봐.'
 const after='쉬는 시간에는 폰 쓰게 해달라는 거네. 난 수업 중엔 금지해야 한다고 봐.'
 const edits=draftEdits(before,after)
 assert.deepEqual(edits,[{start:0,end:7,before:'수업 시간에도',after:'쉬는 시간에는'}])
 assert.equal(apply(before,edits),after)
})
test('복수 변경과 반복 구절, 줄바꿈, 이모지를 정확한 위치에 적용한다',()=>{
 for(const [a,b] of [['a b c d','x b c y'],['반대 반대 반대','반대 찬성 반대'],['줄 하나\n줄 둘','줄 하나\n새 줄 둘'],['🙂 그대로 😄 유지','🙂 그대로 😢 유지'],['','추가'],['삭제',''],['똑같음','똑같음']])assert.equal(apply(a,draftEdits(a,b)),b)
 // Different edits on both sides must not replace the middle sentence.
 const edits=draftEdits('앞 원문 보존 뒤','첫 원문 보존 끝')
 assert.equal(edits.length,2)
 assert.ok(edits.every(e=>!e.before.includes('원문 보존')))
})
