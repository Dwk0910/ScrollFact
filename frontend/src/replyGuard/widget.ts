import { draftEdits, type DraftEdit } from './diff.ts'
import { markDraftDeletions } from './deletionMarks.ts'
import { guardMark } from './motion.ts'
import { visibleContext, type ContextReader, type ReplyContext } from './context.ts'
import { reviewDraft, isClear, type ClearResult, type Result } from './suggest.ts'

export function commentField(node:EventTarget|null):node is HTMLElement {
  if(!(node instanceof HTMLElement))return false
  if(node instanceof HTMLTextAreaElement || node instanceof HTMLInputElement){
    if(node.disabled || node.readOnly || (node instanceof HTMLInputElement && node.type!=='text'))return false
  }else if(!node.isContentEditable || !node.hasAttribute('contenteditable'))return false
  const hints=['placeholder','aria-label','title','name','id','class','data-placeholder'].map(k=>node.getAttribute(k)).join(' ')
  return node.hasAttribute('data-reply-guard') || /댓글|답글|답변 작성|comment|\breply\b/i.test(hints)
    || !!node.closest('[data-comment-id],.comment-form,#commentform,ytd-commentbox')
}
function read(el:HTMLElement){
  return el instanceof HTMLTextAreaElement || el instanceof HTMLInputElement ? el.value : el.innerText
}
function replaceDraft(el:HTMLElement,value:string,patches?:DraftEdit[]){
  el.focus({preventScroll:true})
  if(document.activeElement!==el)return false
  const original=read(el),edits=patches??draftEdits(original,value)
  let assembled=original
  for(const edit of [...edits].reverse()){
    if(original.slice(edit.start,edit.end)!==edit.before)return false
    assembled=assembled.slice(0,edit.start)+edit.after+assembled.slice(edit.end)
  }
  if(assembled!==value)return false
  if(!edits.length)return true
  if(el instanceof HTMLTextAreaElement || el instanceof HTMLInputElement){
    if(el.maxLength>=0 && value.length>el.maxLength)return false
    if(el instanceof HTMLInputElement && /[\r\n]/.test(value))return false
    // Right-to-left edits preserve original offsets and leave unchanged text untouched.
    let applied=0
    for(const edit of [...edits].reverse()){
      el.setSelectionRange(edit.start,edit.end)
      if(!document.execCommand('insertText',false,edit.after)){
        while(applied-->0)document.execCommand('undo');return false
      }
      applied++
    }
    return read(el)===value
  }
  if(el.querySelector('img,a,[contenteditable=false],video,button'))return false
  // Rich editors may serialize line breaks differently. Only edit a fully mapped text surface.
  if(el.textContent!==original)return false
  const selection=window.getSelection()
  if(!selection)return false
  const boundary=(offset:number)=>{
    const walker=document.createTreeWalker(el,NodeFilter.SHOW_TEXT)
    let node:Node|null,left=offset,last:Node|null=null
    while((node=walker.nextNode())){
      last=node
      if(left<=(node.textContent?.length||0))return {node,offset:left}
      left-=node.textContent?.length||0
    }
    return last?{node:last,offset:last.textContent?.length||0}:null
  }
  let applied=0
  for(const edit of [...edits].reverse()){
    const start=boundary(edit.start),end=boundary(edit.end)
    if(!start||!end){while(applied-->0)document.execCommand('undo');return false}
    const range=document.createRange();range.setStart(start.node,start.offset);range.setEnd(end.node,end.offset)
    selection.removeAllRanges();selection.addRange(range)
    if(!document.execCommand('insertText',false,edit.after)){
      while(applied-->0)document.execCommand('undo');return false
    }
    applied++
  }
  return read(el)===value
}

const requestTemplates=[
  ['잘못 이해한 부분만 수정','내 입장과 말투는 유지하고, 원문을 잘못 이해했거나 왜곡한 부분만 고쳐줘.'],
  ['내 주장과 근거를 명확하게','내 경험과 입장은 그대로 두고, 주장과 근거 사이의 논리적 연결을 더 분명하게 만들어줘.'],
  ['서로 다른 쟁점 확인','상대방과 내가 서로 다른 쟁점에 대해 이야기하고 있는지 확인하고, 필요한 경우 차이를 확인하는 질문으로 바꿔줘.'],
] as const

export function mountReplyGuard(logo:string,css:string,readContext:ContextReader=visibleContext,reviewer:typeof reviewDraft=reviewDraft,requireAnalysis=false){
  if(document.querySelector('scrollfact-reply-guard'))return
  const lifetime=new AbortController()
  const capture={capture:true,signal:lifetime.signal}
  const listen={signal:lifetime.signal}
  const host=document.createElement('scrollfact-reply-guard')
  const root=host.attachShadow({mode:'closed'})
  root.innerHTML=`<style>${css}</style><div class="shell" hidden role="group" aria-label="Reply Guard">
    <section class="intro" id="intro" aria-label="Reply Guard 소개" inert><div class="clip">
      <div class="intro-body">
        <button class="brand" aria-label="Reply Guard by ScrollFact 소개 접기"><img alt="Reply Guard by ScrollFact" width="180" height="60"></button>
        <button class="intro-close" aria-label="소개 닫기"><svg viewBox="0 0 24 24"><path d="m6 6 12 12M18 6 6 18"/></svg></button>
        <p>댓글을 쓰면 ScrollFact가 글의 맥락과 상대가 실제로 한 말을 함께 살펴요. 오해할 만한 부분이 있으면 이유를 짚고, 내 입장을 살린 답글을 제안해요.${requireAnalysis?' 작성 중인 답글과 연결된 원문을 서버에 설정된 AI 제공자에게 보내 검토해요.':''}</p>
        <div class="intro-keys"><span><b>Tab</b> 추천 보기 · 바꾸기</span><span><b>Enter</b> 적용</span><span><b>Esc</b> 닫기</span></div>
      </div>
    </div></section>
    <div class="detail" id="review" inert><div class="clip"><div class="inner">
      <section class="why" aria-label="판단 근거">
        <div class="diagnosis"><strong id="issue"></strong><span id="origin"></span></div>
        <p id="reason"></p><ul class="findings" hidden aria-label="아직 남은 검토 사항"></ul>
        <div class="comparison" hidden>
          <div id="draftLine"><b>내 표현</b><span id="mine"></span></div>
          <div id="quoteLine"><b id="who"></b><span id="quote"></span></div>
          <div id="articleLine"><b>글 본문</b><span id="article"></span></div>
          <div id="viewLine"><b>관점 해설</b><span id="view"></span></div>
        </div>
      </section>
      <div class="nav" role="group" aria-label="답글의 초점">
        <button id="style-0" aria-pressed="false">오해 바로잡기</button>
        <button id="style-1" aria-pressed="false">뜻 분명히 하기</button>
        <button id="style-2" aria-pressed="false">이유 보강하기</button>
        <button type="button" id="add-request" aria-label="원하는 수정 방향 추가" title="원하는 수정 방향 추가"><svg viewBox="0 0 16 16" aria-hidden="true"><path d="M3 8h10M8 3v10"/></svg></button>
      </div>
      <form class="request-form" hidden>
        <label for="custom-request">어떻게 바꾸고 싶으세요?</label>
        <div class="request-templates" role="group" aria-label="수정 요청 템플릿">${requestTemplates.map(([label],i)=>`<button type="button" id="request-template-${i}">${label}</button>`).join('')}</div>
        <input id="custom-request" type="text" maxlength="500" placeholder="말투와 경험은 그대로 두고 이유를 더 분명하게">
        <div><button type="button" id="cancel-request">취소</button><button type="submit">추가하고 제안 받기</button></div>
      </form>
      <details class="changes-panel" hidden><summary>변경 내용 보기</summary><div class="changes" aria-label="바뀌는 부분"></div></details>
      <textarea rows="1" maxlength="4000" aria-label="추천 답글 직접 수정"></textarea>
      <span id="source" role="status"></span>
    </div></div></div>
    <div class="row"><span class="review-state" aria-live="polite"></span><button class="logo" aria-label="Reply Guard">${guardMark(logo)}</button>
    <div class="actions" inert><span class="kind" hidden></span><button class="preview" hidden></button>
    <kbd hidden>Tab</kbd><button id="dismiss" hidden title="제안 닫기" aria-label="제안 닫기"><svg viewBox="0 0 24 24"><path d="m6 6 12 12M18 6 6 18"/></svg></button>
    <button class="apply" hidden title="입력창에 적용" aria-label="입력창에 적용" aria-keyshortcuts="Enter"><span class="keycap" aria-hidden="true">Enter</span><svg viewBox="0 0 24 24"><path d="M12 4v16m-7-7 7 7 7-7"/></svg></button></div></div>
    <span class="sr" role="status"></span></div>`
  const get=<T extends HTMLElement=HTMLElement>(s:string)=>root.querySelector<T>(s)!
  const box=get('.shell'),icon=get('button.logo'),preview=get('.preview'),apply=get<HTMLButtonElement>('.apply')
  const detail=get('.detail'),editor=get<HTMLTextAreaElement>('textarea'),dismiss=get('#dismiss')
  const status=get('.sr'),source=get('#source'),stateLabel=get('.review-state')
  const completed=new WeakMap<HTMLElement,{key:string;data:Result|ClearResult|'clear'}>()
  const choices=['오해 바로잡기','뜻 분명히 하기','이유 보강하기']
  const customRequests=new Map<number,string>()
  let clearDeletionMarks=()=>{}
  let lastReview:ClearResult|null=null
  let streamed=false,streamDismissed=false
  let failed=false
  function state(text:string){stateLabel.textContent=text;stateLabel.hidden=!text}
  const intro=get('.intro'),row=get('.row')
  get<HTMLImageElement>('.brand img').src=logo
  icon.setAttribute('aria-controls','intro')
  document.documentElement.append(host)
  let field:HTMLElement|null=null, job:AbortController|undefined,timer=0, composing=false,writing=false
  const versions=new Map<number,Result>()
  let result:Result|null=null, original='',index=0,loading=false,requested=0
  let context:ReplyContext={origin:'화면 원문',sources:[]}
  let contextKey='',inspecting=false
  function sourceKey(value:ReplyContext){return JSON.stringify([value.origin,value.sources.map(s=>[s.id,s.kind,s.text]).sort((a,b)=>String(a[0]).localeCompare(String(b[0])))])}
  function fresh(){
    if(!field || read(field)!==original)return false
    return sourceKey(readContext(field,original))===contextKey
  }
  function line(row:string,id:string,text?:string){
    get(row).hidden=!text
    get(id).textContent=text||''
  }
  function trace(data:Result|null){
    get('#issue').textContent=data?.issue??(lastReview?(lastReview.reviewOnly?'검토 안내':'수정 제안이 없는 이유'):'연결된 원문')
    const findings=get('.findings');findings.replaceChildren()
    for(const f of data?.findings||lastReview?.findings||[]){const li=document.createElement('li');const quote=document.createElement('blockquote');quote.textContent=f.draftQuote;const why=document.createElement('p');why.textContent=f.reason;li.append(quote,why);findings.append(li)}
    findings.hidden=!findings.childElementCount
    // Only the standalone source viewer needs the full comparison.
    get('.comparison').hidden=!!data||!!lastReview
    if(!data){
      const evidence=context.sources[0]
      line('#draftLine','#mine',original)
      get('#who').textContent=evidence?.kind||''
      line('#quoteLine','#quote',evidence?.text)
      line('#articleLine','#article',evidence?.kind==='상대 댓글'?context.sources.find(s=>s.kind==='본문')?.text:undefined)
      line('#viewLine','#view',evidence?.perspective||evidence?.summary)
    }
    get('#origin').textContent=lastReview?.source||context.origin
    get('#reason').textContent=data?.reason??lastReview?.reason??(context.sources.length?
      '적용할 수정안이 없어요. 원문과 직접 비교해 보세요. 외부 사실 확인은 하지 않았어요.':
      '연결된 원문이 없어요. ScrollFact에서 이 글을 분석한 뒤 다시 확인해 주세요.')
    get('.nav').hidden=!data&&!lastReview
    choices.forEach((_,slot)=>{get('#style-'+slot).hidden=false})
    editor.hidden=apply.hidden=!data
    get('.changes-panel').hidden=!data
  }
  function inspectContext(){
    if(!field)return
    original=read(field);context=readContext(field,original);contextKey=sourceKey(context)
    if(!lastReview){settled=false;box.classList.remove('settled','review-only')}
    icon.setAttribute('aria-label','Reply Guard')
    get('.kind').hidden=get('kbd').hidden=true
    inspecting=true;setWide(true)
    preview.hidden=dismiss.hidden=false
    preview.textContent=lastReview?(lastReview.reviewOnly?'검토 안내':'수정 제안 없음'):'원문과 비교하기'
    preview.setAttribute('aria-label',preview.textContent)
    trace(null);review()
  }
  function position(){
    if(!field)return
    if(!field.isConnected){hide();return}
    const anchor=field.closest('[data-reply-anchor]')??field
    const r=anchor.getBoundingClientRect(),v=window.visualViewport
    const top=v?.offsetTop??0,left=v?.offsetLeft??0,width=v?.width??innerWidth,height=v?.height??innerHeight
    host.style.visibility=r.top<top+42 || r.top>top+height || r.right<left || r.left>left+width?'hidden':'visible'
    const w=Math.min(560,Math.max(210,r.width),width-16)
    host.style.left=Math.max(left+8,Math.min(r.left,left+width-w-8))+'px'
    host.style.top=r.top-6+'px'
    host.style.width=w+'px'
    box.style.setProperty('--panel-width',(w-2)+'px')
    box.style.setProperty('--room',Math.max(36,Math.min(440,r.top-top-64))+'px')
  }
  const resize=new ResizeObserver(position)
  const pane=get('.inner'),reason=get('#reason')
  let resizeMotion:Animation|undefined
  function clearReservedSpace(){
    reason.style.minHeight=editor.style.minHeight=''
  }
  function fitEditor(){
    editor.style.height='auto'
    editor.style.height=Math.max(27,editor.scrollHeight+2)+'px'
  }
  // The pill may still be widening when Tab opens a new result.
  let measuredWidth=0
  const paneResize=new ResizeObserver(()=>{
    if(pane.clientWidth!==measuredWidth){
      measuredWidth=pane.clientWidth
      clearReservedSpace()
      if(!detail.inert)fitEditor()
    }
  })
  paneResize.observe(pane)
  function review(){
    expand(true)
    preview.focus({preventScroll:true})
    pane.scrollTop=0
  }
  function expand(open:boolean){
    if(!open&&streamed&&loading)streamDismissed=true
    if(!open && loading && result){
      job?.abort();job=undefined;loading=false;requested=index;controls()
      status.textContent=result.reason
    }
    box.classList.toggle('expanded',open)
    detail.inert=!open
    preview.setAttribute('aria-describedby',open?'issue reason':'')
    if(open){
      clearReservedSpace()
      fitEditor()
    }
    preview.setAttribute('aria-expanded',String(open))
    icon.setAttribute('aria-expanded',String(open))
    icon.setAttribute('aria-controls',open || result?'review':'intro')
    const anchor=field?.closest('[data-reply-anchor]')??field
    if(open && anchor && anchor.getBoundingClientRect().top-(window.visualViewport?.offsetTop??0)<pane.scrollHeight+56){
      const reduce=window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
      anchor.scrollIntoView({block:'end',behavior:reduce?'instant':'smooth'})
      position()
    }
  }
  function setWide(wide:boolean){
    box.classList.toggle('wide',wide)
    get('.actions').inert=!wide
  }
  let introducing=false
  function showIntro(open:boolean){
    introducing=open
    box.classList.toggle('introducing',open)
    intro.inert=!open
    row.inert=open
    icon.setAttribute('aria-expanded',String(open))
    if(open && field){
      field.focus({preventScroll:true})
      status.textContent=get('.intro-body p').textContent+' Tab으로 추천 보기와 전환, Enter로 적용, Esc로 닫기.'
      const anchor=field.closest('[data-reply-anchor]')??field
      if(anchor.getBoundingClientRect().top-(window.visualViewport?.offsetTop??0)<get('.intro-body').scrollHeight+16){
        anchor.scrollIntoView({block:'end',behavior:window.matchMedia?.('(prefers-reduced-motion: reduce)').matches?'instant':'smooth'})
      }
    }
  }
  let settled=false
  function reset(busy=false){
    clearDeletionMarks();clearDeletionMarks=()=>{}
    box.classList.remove('deletion-only')
    showIntro(false)
    failed=false;streamed=false;streamDismissed=false;box.classList.remove('streaming');state('');lastReview=null
    get('.request-form').hidden=true
    settled=false
    box.classList.remove('settled','review-only')
    icon.setAttribute('aria-label','Reply Guard')

    clearTimeout(timer);timer=0;job?.abort();job=undefined;result=null;index=requested=0;loading=inspecting=false;versions.clear();contextKey='';context={origin:'화면 원문',sources:[]}
    source.textContent=''
    icon.setAttribute('aria-busy',String(busy))
    // Keep the outgoing layout intact while it fades. Inert prevents stale actions.
    expand(false)
    setWide(false);box.classList.toggle('busy',busy)
    icon.title=busy?'답글을 살펴보고 있어요':field && read(field).trim()?'연결된 원문 확인':'Reply Guard 소개'
    icon.setAttribute('aria-label',icon.title)
    status.textContent=busy?'입력이 끝나면 원문과 대조합니다.':''
    state(busy?'입력 중':'')
  }
  // Detach input handling immediately, but keep the last frame intact until
  // the exit finishes. A quick refocus can then reverse the same transition.
  let leaving:HTMLElement|null=null,exitTimer=0,restart=false,exitDraft=''
  function cancelExit(){
    clearTimeout(exitTimer);exitTimer=0;leaving=null
    box.classList.remove('leaving')
    box.inert=false
  }
  function hide(){
    box.hidden=true
    cancelExit()
    inputObserver.disconnect();resize.disconnect();field=null;composing=false;reset()
  }
  function leave(){
    clearDeletionMarks();clearDeletionMarks=()=>{}
    if(!field)return
    if(!field.isConnected || window.matchMedia?.('(prefers-reduced-motion: reduce)').matches){
      hide();return
    }
    leaving=field;exitDraft=read(field)
    restart=!!timer || composing || (!!job && !result)
    clearTimeout(timer);timer=0;job?.abort();job=undefined
    inputObserver.disconnect();resize.disconnect();field=null;composing=false
    box.inert=true
    box.classList.add('leaving')
    exitTimer=window.setTimeout(hide,190)
  }
  function controls(pending=index){
    box.classList.toggle('busy',loading)
    choices.forEach((_,i)=>{
      const button=get<HTMLButtonElement>('#style-'+i)
      button.disabled=false
      button.setAttribute('aria-pressed',String(i===pending))
    })
    pane.setAttribute('aria-busy',String(loading))
    icon.setAttribute('aria-busy',String(loading))
    editor.readOnly=loading
    apply.disabled=loading || !editor.value.trim()
  }
  function currentEdits():DraftEdit[]{
    // Use the actual operations returned by the model and checked by the server.
    // A local diff is only needed after the user manually edits the suggestion.
    if(result?.edits && editor.value===result.text)
      return result.edits.map(e=>({start:e.start,end:e.end,before:original.slice(e.start,e.end),after:e.replacement}))
    return draftEdits(original,editor.value)
  }
  function showChanges(){
    const container=get('.changes')
    container.replaceChildren()
    let cursor=0
    for(const edit of currentEdits()){
      container.append(document.createTextNode(original.slice(cursor,edit.start)))
      if(edit.before){const before=document.createElement('del');before.textContent=edit.before;before.setAttribute('aria-label','삭제');container.append(before)}
      if(edit.after){const after=document.createElement('ins');after.textContent=edit.after;after.setAttribute('aria-label','추가');container.append(after)}
      cursor=edit.end
    }
    container.append(document.createTextNode(original.slice(cursor)))
  }
  function display(slot:number,data:Result){
    state(data.issue==='표현 다듬기'?'요청한 수정 제안':'오해 지점 제안')
    const cycling=!detail.inert && !!result
    const animate=cycling && !window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
    // Keep the two text areas stable across the whole Tab cycle. A short
    // third option should not pull the controls down before the first returns.
    const from=cycling?pane.getBoundingClientRect().height:0
    const reasonHeight=cycling?reason.getBoundingClientRect().height:0
    const replyHeight=cycling?editor.getBoundingClientRect().height:0
    resizeMotion?.cancel()
    clearReservedSpace()
    index=requested=slot;result=data;lastReview=null;loading=inspecting=false;box.classList.remove('streaming')
    setWide(true)
    preview.hidden=dismiss.hidden=apply.hidden=get('kbd').hidden=false
    icon.setAttribute('aria-controls','review')
    icon.title='추천 답글 펼치기 또는 접기'
    icon.setAttribute('aria-label',icon.title)
    editor.value=preview.textContent=data.text
    preview.title=data.source+' · 전체 보기'
    preview.setAttribute('aria-keyshortcuts','Tab')
    preview.setAttribute('aria-label',data.source+' 전체 보기 · '+data.text)
    const badge=(data.source==='기기 내 AI'||data.source==='Groq AI'||data.source==='NVIDIA AI'||data.source==='ScrollFact')?'AI':data.source==='예시 비교'?'예시':'대조'
    get('.kind').hidden=false
    get('.kind').textContent=data.issue
    get('#origin').title=data.source
    get<HTMLDetailsElement>('.changes-panel').open=false
    trace(data);showChanges()
    clearDeletionMarks();clearDeletionMarks=()=>{}
    const deletionOnly=!!data.edits?.length&&data.edits.every(edit=>edit.operation==='delete')
    box.classList.toggle('deletion-only',deletionOnly)
    get<HTMLDetailsElement>('.changes-panel').open=!!data.edits?.length
    get('.changes-panel summary').textContent=deletionOnly?'삭제할 부분 · 나머지 원문 유지':'변경 내용 보기'
    editor.hidden=deletionOnly
    apply.title=deletionOnly?'표시한 부분 삭제':'입력창에 적용'
    apply.setAttribute('aria-label',apply.title)
    get('.apply .keycap').textContent=deletionOnly?'표시한 부분 삭제':'Enter'
    if(deletionOnly){
      state('삭제 제안')
      preview.textContent='빨간 취소선 부분 삭제 · '+data.edits!.length+'곳'
      preview.setAttribute('aria-label',preview.textContent)
      if(field)clearDeletionMarks=markDraftDeletions(field,original,currentEdits())
    }
    get('.nav').setAttribute('aria-label','수정 제안과 직접 추가한 요청')
    get('#origin').textContent=(context.origin==='체험 예시' && badge==='예시')?context.origin:context.origin+' · '+badge
    source.textContent=''
    status.textContent=data.source+' '+data.issue+' '+data.reason+' '+data.text
    controls();fitEditor();position()
    if(cycling){
      reason.style.minHeight=reasonHeight+'px'
      editor.style.minHeight=replyHeight+'px'
      // Never introduce a scrollbar just to keep empty space.
      if(pane.scrollHeight>pane.clientHeight)clearReservedSpace()
    }
    editor.scrollTop=pane.scrollTop=0
    if(animate && pane.animate){
      const to=pane.getBoundingClientRect().height
      if(from!==to)resizeMotion=pane.animate([
        {height:from+'px',overflow:'clip'},{height:to+'px',overflow:'clip'}
      ],{duration:190,easing:'ease-out'})
      for(const part of [reason,editor]){
        part.getAnimations().forEach(animation=>{
          if(animation.id==='reply-change')animation.cancel()
        })
        part.animate([{opacity:.55},{opacity:1}],{id:'reply-change',duration:145,easing:'ease-out'})
      }
    }
  }
  async function load(slot:number,recheck=false){
    if(!field)return
    if(read(field)!==original){schedule();return}
    if(loading && requested===slot)return
    const live=readContext(field,original),key=sourceKey(live)
    if(contextKey && contextKey!==key){schedule();return}
    if(requireAnalysis && live.origin!=='ScrollFact'){reset();status.textContent=icon.title='이 페이지를 ScrollFact로 분석한 뒤 검토할 수 있어요.';return}
    context=live;contextKey=key
    job?.abort();job=undefined;requested=slot
    const cached=versions.get(slot)
    if(cached){display(slot,cached);return}
    const target=field,draft=original,controller=new AbortController()
    job=controller;loading=true;controls(slot)
    status.textContent=choices[slot]+' 준비 중'
    settled=false;box.classList.remove('settled','review-only')
    source.textContent=''
    try{
      const signal=AbortSignal.any([controller.signal,AbortSignal.timeout(25000)])
      state(recheck?'수정한 답글 다시 확인 중':'원문과 대조 중')
      const custom=customRequests.get(slot)||''
      const cacheKey=JSON.stringify([draft,key,slot,custom])
      const saved=completed.get(target)
      const data=!recheck&&saved?.key===cacheKey?structuredClone(saved.data):await reviewer(draft,context,signal,custom?3:slot,[...versions.values()].map(v=>v.text).slice(-3),custom,update=>{
        if(controller.signal.aborted||field!==target||read(target)!==draft)return
        if(update.stage==='fallback'){
          state('다른 모델로 검토 중');get('#reason').textContent='';get('#issue').textContent='검토 중';source.textContent='이전 미완성 제안은 적용하지 않아요.';return
        }
        if(update.stage!=='draft'||!update.text)return
        const first=!streamed;streamed=true
        box.classList.add('streaming');setWide(true);state('답변 작성 중')
        preview.hidden=dismiss.hidden=false;preview.textContent='작성 중';apply.hidden=true;apply.disabled=true
        get('.comparison').hidden=get('.nav').hidden=get('.changes-panel').hidden=editor.hidden=get('.findings').hidden=true
        get('#issue').textContent='검토 중';get('#origin').textContent='ReplyGuard';get('#reason').textContent=update.text
        source.textContent='작성 중 · 확인 후 적용할 수 있어요'
        if(first&&!streamDismissed)expand(true)
        position()
      })
      // Re-entering the same demo draft replays its reveal. Tab changes still use versions.
      if(!controller.signal.aborted && (data==='clear' || data && typeof data!=='string' && (isClear(data)?!data.retryable:!data.prepared)))completed.set(target,{key:cacheKey,data:structuredClone(data)})
      if(controller.signal.aborted || field!==target)return
      if(!fresh()){schedule();return}
      if(data==='clear'||isClear(data)) {
        const memo:ClearResult=isClear(data)?data:{clear:true,reason:'이번 검토에서 제안할 수정이 없어요. 외부 사실을 확인한 것은 아니에요.',source:'원문 대조'}
        const wasOpen=streamed&&!detail.inert
        reset();context=live;contextKey=key;lastReview=memo;settled=true
        box.classList.toggle('settled',!lastReview?.reviewOnly);box.classList.toggle('review-only',!!lastReview?.reviewOnly)
        state(memo.reviewOnly?'검토 안내':'수정 제안 없음');status.textContent=memo.reason
        icon.title=lastReview?.reviewOnly?'수정 없이 검토 안내 보기':'수정 제안이 없는 이유 보기';icon.setAttribute('aria-label',icon.title)
        if(wasOpen){setWide(true);preview.hidden=dismiss.hidden=false;preview.textContent=memo.reviewOnly?'검토 안내':'수정 제안 없음';trace(null);expand(true)}
        return
      }
      if(!data || typeof data==='string'){
        if(!result){
          reset();contextKey=key;failed=!data
          state(data==='example-only'?'AI 검사 미실행':'다시 검토하기')
          status.textContent=icon.title=data==='example-only'?'체험 예시에 해당하는 수정 제안이 없어요. AI 검사는 실행되지 않았어요.':'검사를 완료하지 못했어요. 연결된 원문을 확인할 수 있어요.'
          icon.setAttribute('aria-label','Reply Guard · '+icon.title)
          return
        }
        loading=false;requested=index;controls()
        source.textContent='새 제안을 만들지 못해 기존 제안을 유지했어요.'
        return
      }
      if(target instanceof HTMLInputElement)data.text=data.text.replace(/[\r\n]+/g,' ')
      versions.set(slot,data)
      display(slot,data)
      if(data.prepared && !streamDismissed && detail.inert)expand(true)
    }catch(error){
      if(controller.signal.aborted)return
      if(result){loading=false;requested=index;controls();source.textContent='새 제안을 불러오지 못했어요. 다시 시도해 주세요.'}
      else{reset();failed=true;state('다시 검토하기');status.textContent=icon.title=error instanceof Error?error.message:'답글 검토를 완료하지 못했어요.'}
    }finally{if(job===controller)job=undefined}
  }
  function schedule(force=false){
    if(!field || writing)return
    const next=read(field)
    if(!force&&next===original&&!composing&&(timer||loading||result||settled))return
    original=next
    reset(!!original.trim())
    if(!original.trim())return
    // Some Korean IMEs keep the last syllable composing until focus moves.
    // Review only the stable visible draft; do not commit or rewrite the IME.
    const target=field,draft=original
    timer=window.setTimeout(()=>{
      timer=0
      if(field!==target||read(target)!==draft)return
      composing=false
      return load(0)
    },composing?1200:650)
  }
  function activate(target:EventTarget|null){
    if(target===host)return
    if(target instanceof HTMLElement && target.isContentEditable) target=target.closest('[contenteditable="true"],[contenteditable=""]')
    if(!commentField(target)){leave();return}
    if(requireAnalysis && readContext(target,read(target)).origin!=='ScrollFact'){hide();return}
    if(field===target)return
    if(target===leaving){
      cancelExit()
      field=target;resize.observe(field);observeInput(field);position()
      if(restart || read(field)!==exitDraft || (contextKey && !fresh()))schedule(true)
      else if(loading && result){
        loading=false;requested=index;controls();status.textContent=result.reason
      }
      return
    }
    hide();field=target
    if(field.getBoundingClientRect().top<(window.visualViewport?.offsetTop??0)+52)
      field.scrollIntoView({block:'center',behavior:'instant'})
    resize.observe(field);observeInput(field);position();box.hidden=false
    if(read(field).trim())schedule()
  }
  document.addEventListener('focusin',e=>activate(e.target),capture)
  document.addEventListener('focusout',()=>window.setTimeout(()=>{
    if(field && document.activeElement!==host && document.activeElement!==field&&!field.contains(document.activeElement))leave()
  }),capture)
  const fromField=(target:EventTarget|null)=>!!field&&target instanceof Node&&(target===field||field.contains(target))
  document.addEventListener('input',e=>{
    if(!field && requireAnalysis && e.target===document.activeElement)activate(e.target)
    if(!fromField(e.target)||writing)return
    // Final input can arrive before/without compositionend in controlled editors.
    if(typeof (e as InputEvent).isComposing==='boolean')composing=(e as InputEvent).isComposing
    schedule()
  },capture)
  document.addEventListener('compositionstart',e=>{if(fromField(e.target)){composing=true;reset(true)}},capture)
  document.addEventListener('compositionend',e=>{if(fromField(e.target)){composing=false;schedule()}},capture)
  document.addEventListener('keyup',e=>{
    if(!fromField(e.target)||writing||e.isComposing||e.keyCode===229)return
    const wasComposing=composing;composing=false
    if(wasComposing||(field&&read(field)!==original))schedule()
  },capture)
  // Some rich editors change nested text nodes instead of firing input on the root.
  const inputObserver=new MutationObserver(()=>{if(field&&!writing&&!composing&&read(field)!==original)schedule()})
  const observeInput=(target:HTMLElement)=>{inputObserver.disconnect();if(target.isContentEditable)inputObserver.observe(target,{subtree:true,childList:true,characterData:true})}
  // Only review activation and dismissal belong to the draft. Ordinary editing, including undo,
  // stays with the page.
  function handleKey(e:KeyboardEvent,inside:boolean){
    if(!field || e.defaultPrevented || composing || e.isComposing || e.keyCode===229)return
    const plain=!e.altKey&&!e.metaKey&&!e.ctrlKey&&!e.shiftKey
    if(inside && (root.activeElement as HTMLElement|null)?.closest('.request-form'))return
    const editing=inside && root.activeElement===editor
    const consume=()=>{e.preventDefault();e.stopPropagation()}
    // Only a visible, current suggestion can take Tab from the page.
    if(!inside && plain && e.key==='Tab' && result && !box.hidden &&
       host.style.visibility!=='hidden' && read(field)===original){
      consume()
      if(!fresh()){schedule();return}
      if(!e.repeat)review()
      return
    }
    if(plain && e.key==='Escape' && (result || inspecting || introducing || job || timer || settled)){
      consume()
      if(e.repeat)return
      if(inspecting)dismiss.click()
      else if(editing)review()
      else if(!detail.inert){expand(false);field.focus({preventScroll:true})}
      else dismiss.click()
      return
    }
    if(!inside || !result || detail.inert)return
    if(plain && e.key==='Tab' && choices.length>1){
      consume()
      if(!e.repeat){preview.focus({preventScroll:true});void load((requested+1)%choices.length)}
      return
    }
    if(plain && (editing || root.activeElement===preview) && e.key==='Enter'){
      consume();if(!e.repeat && !apply.disabled)apply.click()
    }
  }
  document.addEventListener('keydown',e=>{
    if(e.target===field)handleKey(e,false)
  },capture)
  window.addEventListener('scroll',position,capture)
  window.addEventListener('resize',position,listen)
  window.visualViewport?.addEventListener('resize',position,listen)
  window.visualViewport?.addEventListener('scroll',position,listen)
  root.addEventListener('keydown',event=>{
    const e=event as KeyboardEvent
    // Leave the main ScrollFact shortcut available even inside the widget.
    if((e.ctrlKey || e.metaKey) && (e.code==='Semicolon' || e.key===';'))return
    handleKey(e,true);e.stopPropagation()
  })
  root.addEventListener('mousedown',e=>{if((e.target as Element).closest('button'))e.preventDefault()})
  function toggleReview(){
    if(inspecting){dismiss.click();return}
    if(!fresh()){schedule();return}
    if(detail.inert)review()
    else {expand(false);field?.focus({preventScroll:true})}
  }
  icon.onclick=()=>{
    if(result)toggleReview()
    else if(inspecting || introducing)dismiss.click()
    else if(field && !job && !timer && !composing){
      if(failed){schedule();return}
      if(read(field).trim())inspectContext()
      else showIntro(true)
    }
  }
  get('.intro-close').onclick=get('.brand').onclick=()=>dismiss.click()
  preview.onclick=toggleReview
  dismiss.onclick=()=>{
    const memo=lastReview,live=context,key=contextKey
    reset()
    if(memo){state(memo.reviewOnly?'검토 안내':'수정 제안 없음');lastReview=memo;context=live;contextKey=key;settled=true;box.classList.toggle('settled',!lastReview?.reviewOnly);box.classList.toggle('review-only',!!lastReview?.reviewOnly);icon.title=lastReview?.reviewOnly?'수정 없이 검토 안내 보기':'수정 제안이 없는 이유 보기';icon.setAttribute('aria-label',icon.title)}
    field?.focus({preventScroll:true})
  }
  choices.forEach((_,slot)=>{
    get('#style-'+slot).onclick=()=>{
      if(!result&&!lastReview)return
      inspecting=false
      preview.focus({preventScroll:true})
      return load(slot)
    }
  })
  const requestForm=get<HTMLFormElement>('.request-form'),requestInput=get<HTMLInputElement>('#custom-request')
  requestTemplates.forEach(([,request],i)=>{
    get('#request-template-'+i).onclick=()=>{requestInput.value=request;requestInput.focus({preventScroll:true})}
  })
  get('#add-request').onclick=()=>{
    requestForm.hidden=!requestForm.hidden
    if(!requestForm.hidden)requestInput.focus({preventScroll:true})
  }
  get('#cancel-request').onclick=()=>{requestForm.hidden=true;get('#add-request').focus({preventScroll:true})}
  requestForm.onsubmit=event=>{
    event.preventDefault()
    const request=requestInput.value.trim()
    if(!request)return
    if(customRequests.size>=5){source.textContent='추가 요청은 한 번에 5개까지 만들 수 있어요.';return}
    const slot=choices.length
    choices.push(request);customRequests.set(slot,request)
    const button=document.createElement('button')
    button.id='style-'+slot;button.type='button';button.textContent=request.length>18?request.slice(0,18)+'…':request
    button.title=request;button.setAttribute('aria-pressed','false')
    button.onclick=()=>{inspecting=false;void load(slot)}
    get('.nav').insertBefore(button,get('#add-request'))
    preview.focus({preventScroll:true})
    requestForm.hidden=true;requestInput.value='';inspecting=false
    void load(slot)
  }
  editor.oninput=()=>{
    if(!result)return
    result.edits=undefined
    clearReservedSpace()
    fitEditor()
    preview.setAttribute('aria-label','추천 답글 · '+editor.value)
    showChanges();result.text=editor.value;preview.textContent=editor.value || '추천 문구를 입력하세요';apply.disabled=!editor.value.trim()
  }
  apply.onclick=()=>{
    if(!field || !result || loading || !editor.value.trim())return
    if(!fresh()){schedule();return}
    writing=true
    let applied:HTMLElement|null=null
    try{
      const target=field
      if(replaceDraft(target,editor.value,currentEdits())){
        reset();status.textContent='답글에 적용했어요. Ctrl 또는 Command와 Z로 변경 구간을 되돌릴 수 있어요.'
        applied=target
        target.dispatchEvent(new Event('scrollfact-reply-applied'))
      }
      else{expand(true);source.textContent='이 입력창에는 적용하지 못했어요. 길이와 서식을 확인해 주세요.'}
    }finally{writing=false}
    if(applied&&field===applied){
      completed.delete(applied)
      original=read(applied);composing=false
      void load(0,true)
    }
  }
  // Discovering a composer is not intent to write. Only focus/input activates it.
  document.addEventListener('scrollfact-reply-context',()=>{
    const active=document.activeElement
    if(active===host)return
    if(field&&(active===field||field.contains(active))){if(!composing&&!fresh())schedule();return}
    activate(active)
  },listen)
  activate(document.activeElement)
  return ()=>{lifetime.abort();hide();paneResize.disconnect();resizeMotion?.cancel();host.remove()}
}
