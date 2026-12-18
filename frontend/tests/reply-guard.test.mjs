import test from 'node:test'
import assert from 'node:assert/strict'
import {linkedContext} from '../src/replyGuard/context.ts'
import {compare,suggest,checked,reviewDraft} from '../src/replyGuard/suggest.ts'
import {mountReplyGuard,commentField} from '../src/replyGuard/widget.ts'

const scope='수업 중 사용 제한에는 찬성하지만, 쉬는 시간까지 일괄 금지하는 데는 반대해요.'
const draft='수업 중에도 스마트폰 사용을 허용하자는 의견에는 동의하기 어렵습니다. 저는 수업 시간에는 사용을 제한해야 한다고 생각합니다.'
const context={origin:'ScrollFact',sources:[{id:'c',kind:'상대 댓글',text:scope,perspective:'시간별 구분'}]}
const answer={needed:true,issue:'범위 확대',draftQuote:'수업 중에도',sourceId:'c',quote:'수업 중 사용 제한에는 찬성',text:'수정안',reason:'시간 범위를 구분합니다.'}
test('정중한 오독도 짚고, 실제 입장 차이나 근거 없는 상황에는 개입하지 않는다',()=>{
  assert.equal(compare(draft,context,0).issue,'범위 확대')
  assert.equal(compare(draft,context,2).text,'저는 수업 시간에는 사용을 제한해야 한다고 생각합니다.')
  assert.equal(compare('저는 쉬는 시간에도 제한해야 한다고 봅니다.',context,0),null)
  assert.equal(compare(draft,{origin:'화면 원문',sources:[]},0),null)
  assert.equal(compare('당연히 말도 안 돼요',context,0),null)
})
test('본문 검토 단계와 확정 표현을 구분하고 작성자의 찬반은 보존한다',()=>{
  const article={origin:'ScrollFact',sources:[{kind:'본문',id:'p',text:'시는 버스 요금 인상을 검토하고 있습니다.'}]}
  const input='기사에 따르면 버스 요금 인상이 확정됐습니다. 저는 인상에 반대합니다.'
  assert.equal(compare(input,article,2).text,'저는 인상에 반대합니다.')
  assert.equal(compare(input,article,0).quote,article.sources[0].text)
  assert.equal(compare('저는 인상이 확정될 것 같습니다.',article,0),null)
  assert.equal(compare(input.replace('버스 요금 인상','주차장 건설'),article,0),null)
})
test('원문과 초안 양쪽에서 실제로 찾을 수 있는 인용만 허용한다',()=>{
  assert.ok(checked(answer,draft,context))
  for(const patch of [{reason:'가'.repeat(241)},{quote:'시간별 구분'},{sourceId:'other'},{draftQuote:'없는 말'},{needed:false}]){
    assert.equal(checked({...answer,...patch},draft,context),null)
  }
})
test('같은 스레드의 일치한 댓글과 본문 해설만 연결하고 바뀐 원문을 제외한다',()=>{
  const element={contains:()=>false},thread={textContent:scope,contains:n=>n===element,querySelectorAll:()=>[],querySelector:()=>null}
  const field={closest:()=>thread}
  const data={comments:[{id:'c',selector:'c',text:scope},{id:'x',selector:'x',text:'다른 사람'}],
    passages:[{id:'p',selector:'p',text:'쉬는 시간 확대 검토'}],blocks:[{id:'p',summary:'검토 단계'}],
    perspectives:[{label:'시간 구분',entries:[{blockId:'c',quote:scope,reason:'쉬는 시간 예외'}]}]}
  const result=linkedContext(data,field,draft,(_,text)=>({element,text}))
  assert.equal(result.origin,'ScrollFact');assert.equal(result.sources.length,2)
  assert.match(result.sources[0].perspective,/쉬는 시간 예외/)
  assert.equal(result.sources[1].summary,'검토 단계')
  assert.equal(linkedContext(data,field,draft,()=>({element,text:'변경됨'})).sources.length,0)
})
test('모델이 해설을 받고 수정 불필요와 취소를 구분한다',async()=>{
  const ac=new AbortController()
  let raw=answer
  globalThis.LanguageModel={availability:async()=>'available',create:async()=>({
    prompt:async input=>{assert.match(input,/시간별 구분/);return JSON.stringify(raw)},destroy(){}
  })}
  try{
    assert.equal((await suggest(draft,context,ac.signal)).source,'기기 내 AI')
    raw={needed:false};assert.equal(await suggest(draft,context,ac.signal),null)
    assert.equal(await reviewDraft(draft,context,ac.signal),'clear')
    raw={needed:true}
    assert.equal(await reviewDraft('일반 답글',context,ac.signal),null)
    ac.abort();await assert.rejects(suggest(draft,context,ac.signal),{name:'AbortError'})
  }finally{delete globalThis.LanguageModel}
})

test('포커스, 한글 조합, 펼치기, 대안 수정, 적용, 닫기와 비활성화',async()=>{
  const events={},nodes=new Map(),jobs=new Map()
  let seq=0,shadow
  const edits=[]
  class Element{
    style={setProperty(){}}
    isConnected=true
    classes=new Set()
    classList={add:k=>this.classes.add(k),remove:k=>this.classes.delete(k),toggle:(k,on)=>on?this.classes.add(k):this.classes.delete(k)}
    attachShadow(){shadow=this;return this}
    querySelectorAll(){return []}
    querySelector(k){if(!nodes.has(k))nodes.set(k,new Element());return nodes.get(k)}
    addEventListener(k,v){this[k]=v}
    replaceChildren(){}
    append(){}
    insertBefore(node){nodes.set("#"+node.id,node)}
    setAttribute(){}
    hasAttribute(k){return k==='data-reply-guard'}
    getAttribute(){return ''}
    closest(){return null}
    contains(other){return other===this}
    scrollIntoView(){}
    getBoundingClientRect(){return {top:400,left:10,right:510,width:500}}
    focus(){document.activeElement=this instanceof Area?this:shadow;shadow.activeElement=this}
    click(){this.onclick()}
    dispatchEvent(e){if(e.type==='input')events.input({target:this})}
    setSelectionRange(a,b){this.selectionStart=a;this.selectionEnd=b}
  }
  class Area extends Element{maxLength=-1;get value(){return this.text||''}set value(v){this.text=v}}
  Object.assign(globalThis,{Node:Element,MutationObserver:class{observe(){}disconnect(){}},HTMLElement:Element,HTMLTextAreaElement:Area,HTMLInputElement:class extends Element{},
    InputEvent:class{},ResizeObserver:class{observe(){}disconnect(){}},innerWidth:900,innerHeight:800,
    clearTimeout:id=>jobs.delete(id),window:{addEventListener(){},setTimeout(fn){jobs.set(++seq,fn);return seq}},
    document:{querySelector:()=>null,createElement:()=>new Element(),createTextNode:text=>({textContent:text}),documentElement:{append(){}},addEventListener:(k,v)=>events[k]=v}})
  document.execCommand=(command,_,value)=>{
    const target=document.activeElement
    assert.equal(command,'insertText')
    assert.ok(target.selectionStart>=0 && target.selectionEnd<=target.value.length)
    edits.push(target.value)
    target.value=target.value.slice(0,target.selectionStart)+value+target.value.slice(target.selectionEnd)
    target.dispatchEvent(new Event('input'))
    return true
  }
  const flush=async()=>{for(const [id,fn] of [...jobs]){jobs.delete(id);await fn()}}
  let overrideReview
  mountReplyGuard('logo','',()=>context,(...args)=>overrideReview?overrideReview(...args):reviewDraft(...args),true)
  assert.notEqual(nodes.get('.shell').hidden,false)
  events['scrollfact-reply-context']()
  assert.notEqual(nodes.get('.shell').hidden,false)
  const el=new Area(),event={target:el},box=nodes.get('.shell')
  let calls=0
  globalThis.LanguageModel={availability:async()=>'available',create:async()=>({
    prompt:async()=>JSON.stringify({...answer,draftQuote:'말도 안 돼요',text:'추천 '+(++calls),reason:'이유 '+calls}),destroy(){}
  })}
  el.focus();events.focusin(event)
  assert.equal(shadow.style.left,'10px')
  assert.equal(shadow.style.width,'500px')
  assert.equal(box.hidden,false);assert.equal(nodes.get('.actions').inert,true)
  const logo=nodes.get('button.logo')
  logo.click()
  assert.ok(box.classes.has('introducing'))
  assert.equal(nodes.get('.brand img').src,'logo')
  assert.equal(document.activeElement,el)
  let escaped=false
  events.keydown({target:el,key:'Escape',preventDefault(){escaped=true},stopPropagation(){}})
  assert.ok(escaped && !box.classes.has('introducing'))
  logo.click();nodes.get('.intro-close').click()
  assert.equal(nodes.get('.intro').inert,true)
  logo.click()
  events.compositionstart(event);el.value='말도 안 돼요';events.input(event)
  assert.equal(jobs.size,1);assert.ok(box.classes.has('busy'))
  assert.ok(!box.classes.has('introducing'))
  events.compositionend(event);await flush()
  assert.ok(box.classes.has('wide'))
  const key=(key,opts={})=>{
    let used=false
    const e={key,target:document.activeElement,preventDefault(){used=true},stopPropagation(){},...opts}
    if(e.target===shadow)shadow.keydown(e)
    else events.keydown(e)
    return used
  }
  for(const k of ['Enter','ArrowRight'])assert.equal(key(k),false)
  assert.equal(key('ArrowUp',{altKey:true}),false)
  assert.equal(key('F2',{isComposing:true}),false)
  const open=()=>key('Tab')
  assert.equal(key('Tab',{shiftKey:true}),false)
  assert.equal(key('Tab',{isComposing:true}),false)
  assert.equal(key("'",{ctrlKey:true,code:'Quote'}),false)
  assert.equal(key(';',{ctrlKey:true,code:'Semicolon'}),false)
  assert.equal(key("'",{ctrlKey:true,code:'Quote',isComposing:true}),false)
  assert.equal(key(';'),false)
  assert.equal(key(';',{ctrlKey:true,isComposing:true}),false)
  assert.equal(key('F2'),false)
  assert.equal(key(' ',{code:'Space'}),false)
  assert.ok(open());assert.ok(box.classes.has('expanded'))
  assert.equal(nodes.get('.comparison').hidden,true)
  assert.equal(nodes.get('#reason').textContent,'이유 1')
  assert.ok(!shadow.innerHTML.includes('<details>'))
  const edit=nodes.get('textarea'),first=edit.value
  assert.equal(key(';',{metaKey:true,code:'Semicolon'}),false)
  assert.ok(key('Escape'));assert.equal(document.activeElement,el)
  assert.ok(open());assert.equal(edit.value,first)
  // Three preset tabs cycle, and custom requests remain separate.
  assert.ok(open())
  await new Promise(resolve=>setImmediate(resolve))
  assert.equal(calls,2)
  assert.ok(shadow.innerHTML.includes('id="style-1"'))
  assert.ok(shadow.innerHTML.includes('id="style-2"'))
  nodes.get('#add-request').click()
  const request=nodes.get('#custom-request')
  nodes.get('#request-template-0').click()
  assert.equal(request.value,'내 입장과 말투는 유지하고, 원문을 잘못 이해했거나 왜곡한 부분만 고쳐줘.')
  assert.equal(calls,2) // Selecting a template does not send a request yet.
  nodes.get('.request-form').onsubmit({preventDefault(){}})
  await new Promise(resolve=>setImmediate(resolve))
  assert.equal(calls,3)
  assert.equal(edit.value,'추천 3')
  assert.ok(nodes.has('#style-3'))
  await nodes.get('#style-0').onclick()
  assert.equal(edit.value,first)
  assert.equal(calls,3)
  assert.equal(nodes.get('.changes-panel').open,false)
  edit.focus()
  assert.equal(key('Enter',{isComposing:true}),false)
  edit.value='직접 수정한 답글';edit.oninput()
  assert.ok(key('Escape'));assert.equal(shadow.activeElement,nodes.get('.preview'))
  delete globalThis.LanguageModel
  assert.ok(key('Escape'));assert.equal(document.activeElement,el)
  assert.equal(el.value,'말도 안 돼요')
  assert.ok(open());assert.equal(edit.value,'직접 수정한 답글')
  let finishRecheck,recheckedDraft
  overrideReview=(draft)=>{recheckedDraft=draft;return new Promise(resolve=>{finishRecheck=resolve})}
  assert.ok(key('Enter'))
  assert.equal(recheckedDraft,'직접 수정한 답글')
  assert.ok(box.classes.has('busy')&&!box.classes.has('settled'))
  assert.equal(nodes.get('.review-state').textContent,'수정한 답글 다시 확인 중')
  finishRecheck({clear:true,reason:'수정된 문장을 다시 확인했어요.',source:'원문 대조'})
  await new Promise(resolve=>setImmediate(resolve))
  assert.ok(box.classes.has('settled')&&!box.classes.has('busy'))
  overrideReview=undefined
  assert.equal(key('Tab'),false)
  assert.ok(edits.length>=1 && edits[0]==='말도 안 돼요')
  assert.equal(document.activeElement,el)
  assert.equal(key('z',{ctrlKey:true}),false)
  assert.equal(key('z',{metaKey:true}),false)
  assert.equal(el.value,'직접 수정한 답글');assert.ok(!box.classes.has('wide'))
  events.input(event);await flush();nodes.get('#dismiss').click()
  assert.equal(el.value,'직접 수정한 답글')
  // A late model response must never overwrite a more recent draft.
  let finish,started
  const ready=new Promise(resolve=>{started=resolve})
  globalThis.LanguageModel={availability:async()=>'available',create:async()=>({
    prompt:()=>new Promise(resolve=>{finish=resolve;started()}),destroy(){}
  })}
  el.value='다음 검토 문장';events.input(event)
  assert.equal(key('Tab'),false)
  const pending=flush()
  await ready
  el.value='새로운 답글';events.input(event)
  delete globalThis.LanguageModel
  finish('["이전 추천"]')
  await pending
  assert.notEqual(nodes.get('.preview').textContent,'이전 추천')
  assert.equal(el.value,'새로운 답글')
  globalThis.LanguageModel={availability:async()=>'available',create:async()=>({
    prompt:async()=>'{"needed":false,"reason":"내 의견임을 분명하게 밝혔어요."}',destroy(){}
  })}
  events.input(event);await flush()
  assert.ok(box.classes.has('settled'))
  assert.equal(key('Tab'),false)
  logo.click()
  assert.equal(nodes.get('#reason').textContent,'내 의견임을 분명하게 밝혔어요.')
  assert.equal(nodes.get('textarea').hidden,true)
  assert.equal(nodes.get('.nav').hidden,false)
  assert.ok(key('Escape'))
  assert.ok(box.classes.has('settled'))
  events.input(event);await flush()
  assert.ok(box.classes.has('settled'))
  delete globalThis.LanguageModel
  // An unchanged reviewed draft keeps its result without another AI call.
  events.input(event);await flush()
  assert.ok(box.classes.has('settled'))
  assert.equal(nodes.get('.review-state').textContent,'수정 제안 없음')
  el.value='다르게 작성한 답글'
  events.input(event)
  assert.ok(box.classes.has('busy') && !box.classes.has('settled'))
  await flush()
  assert.ok(!box.classes.has('settled'))
  // A Korean IME may never emit compositionend for the final syllable.
  let idleDraft
  overrideReview=async draft=>{idleDraft=draft;return {clear:true,reason:'입력 종료 후 확인했어요.',source:'원문 대조'}}
  events.compositionstart(event);el.value='조합이 끝나지 않은 마지막 글자';events.input({...event,isComposing:true})
  assert.ok(!box.classes.has('settled'));assert.equal(jobs.size,1)
  await flush();assert.equal(idleDraft,el.value);assert.ok(box.classes.has('settled'))
  el.value='다시 타이핑';events.input({...event,isComposing:true});assert.ok(!box.classes.has('settled'))
  overrideReview=undefined
  await flush()
  // Blur preserves the outgoing frame, but it cannot accept clicks.
  document.activeElement=null;events.focusout();await flush()
  assert.ok(box.classes.has('leaving') && box.inert && !box.hidden)
  el.focus();events.focusin(event);await flush()
  assert.ok(!box.classes.has('leaving') && !box.inert && !box.hidden)
  document.activeElement=null;events.focusout();await flush();await flush()
  assert.ok(box.hidden)
  // A pending check is cancelled on blur and restarted on quick refocus.
  el.focus();events.focusin(event)
  document.activeElement=null;events.focusin({target:new Element()})
  assert.ok(box.inert && !box.hidden)
  el.focus();events.focusin(event)
  assert.ok(box.classes.has('busy') && !box.inert)
  await flush()
  window.matchMedia=()=>({matches:true})
  document.activeElement=null;events.focusout();await flush()
  assert.ok(box.hidden && !box.classes.has('leaving'))
})

test('원형 로딩은 글 세 줄이 점과 한 획으로 합쳐지고 원 안에서 반복된다',async()=>{
  const {motionSvg}=await import('../src/replyGuard/motion.ts')
  assert.equal(motionSvg(0),motionSvg(1))
  const joined=[...motionSvg(.5).matchAll(/<rect class="rgDrop\d" x="([^"]+)" y="([^"]+)" width="([^"]+)"/g)]
  assert.equal(joined.length,3)
  assert.ok(joined.every((r,i)=>!i || +r[1]<=+joined[i-1][1]+Number(joined[i-1][3])))
  assert.ok(joined.every(r=>Math.abs(+r[2]-18)<.1))
  assert.match(motionSvg(),/prefers-reduced-motion/)
  for(let i=0;i<=96;i++){
    const shapes=[...motionSvg(i/96).matchAll(/<rect class="rgDrop\d" x="([^"]+)" y="([^"]+)" width="([^"]+)" height="([^"]+)"/g)]
    assert.equal(shapes.length,3)
    for(const shape of shapes){
      const [x,y,w,h]=shape.slice(1).map(Number)
      assert.ok(w>0 && h>0)
      for(const px of [x,x+w])for(const py of [y,y+h])assert.ok(Math.hypot(px-20,py-20)<17)
    }
  }
})

test('찬반 양쪽 모두 실제 이유를 인용하고, 상대의 동기 추측만 걷어내며 내 입장을 보존한다',async()=>{
  for(const [comment,stance,guess,reason] of [
    ['일괄 금지에는 반대해요. 급할 때 가족과 연락할 수도 있어야 하고, 학생이 스스로 사용을 조절할 기회도 필요하다고 봐요.',
      '수업 중에는 스마트폰을 금지해야죠.','반대하는 사람들은 공부할 생각이 없는 거 아닌가요?','가족'],
    ['수업 중에는 스마트폰 사용을 제한하면 좋겠어요. 옆자리에서 계속 화면이 켜지면 저도 수업에 집중하기 어렵더라고요.',
      '저는 사용 금지에 반대해요.','찬성하는 사람들은 학생들을 통제하고 싶은 거 아닌가요?','집중']
  ]){
    const ctx={origin:'체험 예시',sources:[{id:'reply',kind:'상대 댓글',text:comment}]}
    const input=stance+' '+guess
    const results=await Promise.all([0,1,2].map(i=>suggest(input,ctx,new AbortController().signal,i)))
    for(const r of results){
      assert.ok(comment.includes(r.quote) && r.quote.includes(reason))
      assert.equal(r.draftQuote,guess)
      assert.ok(r.text.includes(stance) && !r.text.includes(guess))
    }
    assert.equal(new Set(results.map(r=>r.reason)).size,3)
    assert.ok(results.every(r=>r.reason.length<=75))
    assert.equal(results[2].text,stance)
    assert.equal(compare(stance,ctx,0),null)
    assert.equal(compare(input,context,0),null)
  }
})


test('title로 설명된 댓글 편집기를 인식하고 일반 편집기는 제외한다',()=>{
 const previous=[globalThis.HTMLElement,globalThis.HTMLTextAreaElement,globalThis.HTMLInputElement]
 class Element { isContentEditable=true; constructor(title){this.title=title} hasAttribute(k){return k==='contenteditable'} getAttribute(k){return k==='title'?this.title:null} closest(){return null} }
 globalThis.HTMLElement=Element;globalThis.HTMLTextAreaElement=class extends Element{};globalThis.HTMLInputElement=class extends Element{}
 try {
  assert.equal(commentField(new Element('댓글')),true)
  assert.equal(commentField(new Element('Write a reply')),true)
  assert.equal(commentField(new Element('검색')),false)
  const readOnly=new globalThis.HTMLTextAreaElement('댓글');readOnly.readOnly=true
  assert.equal(commentField(readOnly),false)
 }finally{[globalThis.HTMLElement,globalThis.HTMLTextAreaElement,globalThis.HTMLInputElement]=previous}
})

test('단어가 덜 겹치는 먼 예외도 연결하며 긴 문단의 뒤쪽 조건을 자르지 않는다',()=>{
 const field={closest:()=>null},element={contains:()=>false}
 const data={passages:[
  {id:'p1',selector:'p1',text:'휴대전화 사용 제한을 시행합니다.'},
  {id:'p2',selector:'p2',text:'휴대전화 사용 제한 관련 안내입니다.'},
  {id:'p3',selector:'p3',text:'휴대전화 사용 제한 관련 일정입니다.'},
  {id:'p9',selector:'p9',text:'적용 안내. '.repeat(300)+'긴급 연락은 허용합니다.'}],blocks:[],perspectives:[],contextLinks:[{from:'p1',to:'p9'}]}
 const result=linkedContext(data,field,'휴대전화 사용 제한을 시행합니다.',(selector,text)=>({element,text}))
 assert.equal(result.sources[1].id,'p9')
 assert.ok(result.sources[1].text.endsWith('긴급 연락은 허용합니다.'))
 assert.equal(result.sources.length,4)
 const changed=linkedContext(data,field,'휴대전화 사용 제한을 시행합니다.',(selector,text)=>selector==='p9'?null:{element,text})
 assert.ok(!changed.sources.some(s=>s.id==='p9'))
 assert.equal(changed.incomplete,true)
})

 test('어휘 상위 세 문단 밖의 실제 조건도 원문으로 전달한다',()=>{
 const field={closest:()=>null},element={contains:()=>false}
 const data={passages:[
 {id:'p1',selector:'p1',text:'형사 처벌 관련 법 개정을 추진합니다.'},
 {id:'p2',selector:'p2',text:'형사 처벌 법 개정 관련 논의입니다.'},
 {id:'p3',selector:'p3',text:'법 개정 이후 형사 처벌 대상이 바뀝니다.'},
 {id:'p4',selector:'p4',text:'대부분은 현행과 동일하게 교화 선도의 대상이 됩니다.'}],blocks:[],perspectives:[]}
 const result=linkedContext(data,field,'형사 처벌만 되게 할거면 뭐하러 법 개정함?',(_,text)=>({element,text}))
 assert.ok(result.sources.some(s=>s.text.includes(data.passages[3].text)))
 assert.ok(result.sources.length<=5)
 })
