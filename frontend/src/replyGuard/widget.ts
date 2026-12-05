import { guardMark } from './motion.ts'
import { visibleContext, type ContextReader, type ReplyContext } from './context.ts'
import { reviewDraft, styles, type Result } from './suggest.ts'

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
function replaceDraft(el:HTMLElement,value:string){
  el.focus({preventScroll:true})
  if(document.activeElement!==el)return false
  if(el instanceof HTMLTextAreaElement || el instanceof HTMLInputElement){
    if(el.maxLength>=0 && value.length>el.maxLength)return false
    if(el instanceof HTMLInputElement && /[\r\n]/.test(value))return false
    // One native editing transaction keeps undo/redo and leaves the clipboard untouched.
    const start=el.selectionStart,end=el.selectionEnd,direction=el.selectionDirection
    el.setSelectionRange(0,el.value.length)
    const inserted=document.execCommand('insertText',false,value)
    if(!inserted)el.setSelectionRange(start,end,direction??'none')
    return inserted && read(el)===value
  }
  if(el.querySelector('img,a,[contenteditable=false],video,button'))return false
  const selection=window.getSelection()
  if(!selection)return false
  selection.selectAllChildren(el)
  return document.execCommand('insertText',false,value)
}

export function mountReplyGuard(logo:string,css:string,readContext:ContextReader=visibleContext,reviewer:typeof reviewDraft=reviewDraft,requireAnalysis=false){
  if(document.querySelector('scrollfact-reply-guard'))return
  const host=document.createElement('scrollfact-reply-guard')
  const root=host.attachShadow({mode:'closed'})
  root.innerHTML=`<style>${css}</style><div class="shell" hidden role="group" aria-label="Reply Guard">
    <section class="intro" id="intro" aria-label="Reply Guard 소개" inert><div class="clip">
      <div class="intro-body">
        <button class="brand" aria-label="Reply Guard by ScrollFact 소개 접기"><img alt="Reply Guard by ScrollFact" width="180" height="60"></button>
        <button class="intro-close" aria-label="소개 닫기"><svg viewBox="0 0 24 24"><path d="m6 6 12 12M18 6 6 18"/></svg></button>
        <p>댓글을 쓰면 ScrollFact가 글의 맥락과 상대가 실제로 한 말을 함께 살펴요. 오해할 만한 부분이 있으면 이유를 짚고, 내 입장을 살린 답글을 제안해요.${requireAnalysis?' 작성 중인 답글과 연결된 원문을 서버와 Groq에 보내 검토해요.':''}</p>
        <div class="intro-keys"><span><b>Tab</b> 추천 보기 · 바꾸기</span><span><b>Enter</b> 적용</span><span><b>Esc</b> 닫기</span></div>
      </div>
    </div></section>
    <div class="detail" id="review" inert><div class="clip"><div class="inner">
      <section class="why" aria-label="판단 근거">
        <div class="diagnosis"><strong id="issue"></strong><span id="origin"></span></div>
        <p id="reason"></p>
        <div class="comparison" hidden>
          <div id="draftLine"><b>내 표현</b><span id="mine"></span></div>
          <div id="quoteLine"><b id="who"></b><span id="quote"></span></div>
          <div id="articleLine"><b>글 본문</b><span id="article"></span></div>
          <div id="viewLine"><b>관점 해설</b><span id="view"></span></div>
        </div>
      </section>
      <div class="nav" role="group" aria-label="답글의 초점">
        ${styles.map((label,i)=>`<button id="style-${i}" aria-pressed="false">${label}</button>`).join('')}
      </div>
      <textarea rows="1" aria-label="추천 답글 직접 수정"></textarea>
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
  const completed=new WeakMap<HTMLElement,{key:string;data:Result|'clear'}>()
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
  function fresh(){
    if(!field || read(field)!==original)return false
    return JSON.stringify(readContext(field,original))===contextKey
  }
  function line(row:string,id:string,text?:string){
    get(row).hidden=!text
    get(id).textContent=text||''
  }
  function trace(data:Result|null){
    get('#issue').textContent=data?.issue??'연결된 원문'
    // Only the standalone source viewer needs the full comparison.
    get('.comparison').hidden=!!data
    if(!data){
      const evidence=context.sources[0]
      line('#draftLine','#mine',original)
      get('#who').textContent=evidence?.kind||''
      line('#quoteLine','#quote',evidence?.text)
      line('#articleLine','#article',evidence?.kind==='상대 댓글'?context.sources.find(s=>s.kind==='본문')?.text:undefined)
      line('#viewLine','#view',evidence?.perspective||evidence?.summary)
    }
    get('#origin').textContent=context.origin
    get('#reason').textContent=data?.reason??(context.sources.length?
      '적용할 수정안이 없어요. 원문과 직접 비교해 보세요. 외부 사실 확인은 하지 않았어요.':
      '연결된 원문이 없어요. ScrollFact에서 이 글을 분석한 뒤 다시 확인해 주세요.')
    get('.nav').hidden=editor.hidden=apply.hidden=!data
  }
  function inspectContext(){
    if(!field)return
    original=read(field);context=readContext(field,original);contextKey=JSON.stringify(context)
    settled=false;box.classList.remove('settled');icon.setAttribute('aria-label','Reply Guard')
    get('.kind').hidden=get('kbd').hidden=true
    inspecting=true;setWide(true)
    preview.hidden=dismiss.hidden=false
    preview.textContent='원문과 비교하기'
    preview.setAttribute('aria-label','원문과 비교하기')
    trace(null);review()
  }
  function position(){
    if(!field)return
    if(!field.isConnected){hide();return}
    const anchor=field.closest('[data-reply-anchor]')??field
    const r=anchor.getBoundingClientRect(),v=window.visualViewport
    const top=v?.offsetTop??0,left=v?.offsetLeft??0,width=v?.width??innerWidth,height=v?.height??innerHeight
    host.style.visibility=r.top<top+42 || r.top>top+height || r.right<left || r.left>left+width?'hidden':'visible'
    const w=Math.min(Math.max(210,r.width),width-16)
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
  new ResizeObserver(()=>{
    if(pane.clientWidth!==measuredWidth){
      measuredWidth=pane.clientWidth
      clearReservedSpace()
      if(!detail.inert)fitEditor()
    }
  }).observe(pane)
  function review(){
    expand(true)
    preview.focus({preventScroll:true})
    pane.scrollTop=0
  }
  function expand(open:boolean){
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
    showIntro(false)
    failed=false;state('')
    settled=false
    box.classList.remove('settled')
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
    resize.disconnect();field=null;composing=false;reset()
  }
  function leave(){
    if(!field)return
    if(!field.isConnected || window.matchMedia?.('(prefers-reduced-motion: reduce)').matches){
      hide();return
    }
    leaving=field;exitDraft=read(field)
    restart=!!timer || composing || (!!job && !result)
    clearTimeout(timer);timer=0;job?.abort();job=undefined
    resize.disconnect();field=null;composing=false
    box.inert=true
    box.classList.add('leaving')
    exitTimer=window.setTimeout(hide,190)
  }
  function controls(pending=index){
    box.classList.toggle('busy',loading)
    styles.forEach((_,i)=>{
      const button=get<HTMLButtonElement>('#style-'+i)
      button.disabled=false
      button.setAttribute('aria-pressed',String(i===pending))
    })
    pane.setAttribute('aria-busy',String(loading))
    icon.setAttribute('aria-busy',String(loading))
    editor.readOnly=loading
    apply.disabled=loading || !editor.value.trim()
  }
  function display(slot:number,data:Result){
    state('오해 지점 제안')
    const cycling=!detail.inert && !!result
    const animate=cycling && !window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
    // Keep the two text areas stable across the whole Tab cycle. A short
    // third option should not pull the controls down before the first returns.
    const from=cycling?pane.getBoundingClientRect().height:0
    const reasonHeight=cycling?reason.getBoundingClientRect().height:0
    const replyHeight=cycling?editor.getBoundingClientRect().height:0
    resizeMotion?.cancel()
    clearReservedSpace()
    index=requested=slot;result=data;loading=inspecting=false
    setWide(true)
    preview.hidden=dismiss.hidden=apply.hidden=get('kbd').hidden=false
    icon.setAttribute('aria-controls','review')
    icon.title='추천 답글 펼치기 또는 접기'
    icon.setAttribute('aria-label',icon.title)
    editor.value=preview.textContent=data.text
    preview.title=data.source+' · 전체 보기'
    preview.setAttribute('aria-keyshortcuts','Tab')
    preview.setAttribute('aria-label',data.source+' 전체 보기 · '+data.text)
    const badge=data.source==='기기 내 AI'?'AI':data.source==='예시 비교'?'예시':'대조'
    get('.kind').hidden=false
    get('.kind').textContent=data.issue
    get('#origin').title=data.source
    trace(data)
    get('.nav').setAttribute('aria-label','답글 방식 · Tab으로 다음 방식 선택')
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
  async function load(slot:number){
    if(!field)return
    if(read(field)!==original){schedule();return}
    if(loading && requested===slot)return
    const live=readContext(field,original),key=JSON.stringify(live)
    if(contextKey && contextKey!==key){schedule();return}
    if(requireAnalysis && live.origin!=='ScrollFact'){reset();status.textContent=icon.title='이 페이지를 ScrollFact로 분석한 뒤 검토할 수 있어요.';return}
    context=live;contextKey=key
    job?.abort();job=undefined;requested=slot
    const cached=versions.get(slot)
    if(cached){display(slot,cached);return}
    const target=field,draft=original,controller=new AbortController()
    job=controller;loading=true;controls(slot)
    status.textContent=styles[slot]+' 준비 중'
    source.textContent=''
    try{
      const signal=AbortSignal.any([controller.signal,AbortSignal.timeout(20000)])
      state('원문과 대조 중')
      const cacheKey=JSON.stringify([draft,key,slot])
      const saved=completed.get(target)
      const data=saved?.key===cacheKey?structuredClone(saved.data):await reviewer(draft,context,signal,slot,[...versions.values()].map(v=>v.text))
      if(!controller.signal.aborted && (data==='clear' || data && typeof data!=='string'))completed.set(target,{key:cacheKey,data:structuredClone(data)})
      if(controller.signal.aborted || field!==target)return
      if(!fresh()){schedule();return}
      if(!data || typeof data==='string'){
        if(!result){
          reset()
          contextKey=key
          settled=data==='clear'
          failed=!data
          state(settled?'수정 제안 없음':data==='example-only'?'AI 검사 미실행':'검토 실패 · 눌러 재시도')
          box.classList.toggle('settled',settled)
          const message=data==='clear'?'이번 검토에서 제안할 수정이 없어요.':
            data==='example-only'?'체험 예시에 해당하는 수정 제안이 없어요. AI 검사는 실행되지 않았어요.':
            '검사를 완료하지 못했어요. 연결된 원문을 확인할 수 있어요.'
          status.textContent=icon.title=message
          icon.setAttribute('aria-label','Reply Guard · '+message)
          return
        }
        loading=false;requested=index;controls()
        source.textContent='이 방식으로 바꿀 근거가 부족해 기존 제안을 유지했어요.'
        return
      }
      if(target instanceof HTMLInputElement)data.text=data.text.replace(/[\r\n]+/g,' ')
      versions.set(slot,data)
      display(slot,data)
    }catch(error){
      if(controller.signal.aborted)return
      if(result){loading=false;requested=index;controls();source.textContent='새 제안을 불러오지 못했어요. 다시 시도해 주세요.'}
      else{reset();failed=true;state('검토 실패 · 눌러 재시도');status.textContent=icon.title=error instanceof Error?error.message:'답글 검토를 완료하지 못했어요.'}
    }finally{if(job===controller)job=undefined}
  }
  function schedule(){
    if(!field || writing)return
    original=read(field)
    reset(!!original.trim())
    if(!original.trim() || composing)return
    timer=window.setTimeout(()=>{timer=0;return load(0)},1000)
  }
  function activate(target:EventTarget|null){
    if(target===host)return
    if(target instanceof HTMLElement && target.isContentEditable) target=target.closest('[contenteditable="true"],[contenteditable=""]')
    if(requireAnalysis && target instanceof HTMLElement && readContext(target,'').origin!=='ScrollFact'){hide();return}
    if(!commentField(target)){if(!job)leave();return}
    if(field===target)return
    if(target===leaving){
      cancelExit()
      field=target;resize.observe(field);position()
      if(restart || read(field)!==exitDraft || (contextKey && !fresh()))schedule()
      else if(loading && result){
        loading=false;requested=index;controls();status.textContent=result.reason
      }
      return
    }
    hide();field=target
    if(field.getBoundingClientRect().top<(window.visualViewport?.offsetTop??0)+52)
      field.scrollIntoView({block:'center',behavior:'instant'})
    resize.observe(field);position();box.hidden=false
    if(read(field).trim())schedule()
  }
  document.addEventListener('focusin',e=>activate(e.target),true)
  document.addEventListener('focusout',()=>window.setTimeout(()=>{
    if(field && document.activeElement!==host && document.activeElement!==field && !job)leave()
  }),true)
  document.addEventListener('input',e=>{if(e.target===field)schedule()},true)
  document.addEventListener('compositionstart',e=>{if(e.target===field){composing=true;reset(true)}},true)
  document.addEventListener('compositionend',e=>{if(e.target===field){composing=false;schedule()}},true)
  // Only review activation and dismissal belong to the draft. Ordinary editing, including undo,
  // stays with the page.
  function handleKey(e:KeyboardEvent,inside:boolean){
    if(!field || e.defaultPrevented || composing || e.isComposing || e.keyCode===229)return
    const plain=!e.altKey&&!e.metaKey&&!e.ctrlKey&&!e.shiftKey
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
    if(plain && e.key==='Tab'){
      consume()
      if(!e.repeat){preview.focus({preventScroll:true});void load((requested+1)%styles.length)}
      return
    }
    if(plain && (editing || root.activeElement===preview) && e.key==='Enter'){
      consume();if(!e.repeat && !apply.disabled)apply.click()
    }
  }
  document.addEventListener('keydown',e=>{
    if(e.target===field)handleKey(e,false)
  },true)
  window.addEventListener('scroll',position,true)
  window.addEventListener('resize',position)
  window.visualViewport?.addEventListener('resize',position)
  window.visualViewport?.addEventListener('scroll',position)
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
  dismiss.onclick=()=>{reset();field?.focus({preventScroll:true})}
  styles.forEach((_,slot)=>{
    get('#style-'+slot).onclick=()=>{
      if(!result)return
      preview.focus({preventScroll:true})
      return load(slot)
    }
  })
  editor.oninput=()=>{
    if(!result)return
    clearReservedSpace()
    fitEditor()
    preview.setAttribute('aria-label','추천 답글 · '+editor.value)
    result.text=editor.value;preview.textContent=editor.value || '추천 문구를 입력하세요';apply.disabled=!editor.value.trim()
  }
  apply.onclick=()=>{
    if(!field || !result || loading || !editor.value.trim())return
    if(!fresh()){schedule();return}
    writing=true
    try{
      const target=field
      if(replaceDraft(target,editor.value)){
        reset();status.textContent='답글에 적용했어요. Ctrl 또는 Command와 Z로 되돌릴 수 있어요.'
        target.dispatchEvent(new Event('scrollfact-reply-applied'))
      }
      else{expand(true);source.textContent='이 입력창에는 적용하지 못했어요. 길이와 서식을 확인해 주세요.'}
    }finally{writing=false}
  }
  function discover(){
    if(field?.isConnected || document.activeElement===host)return
    const candidates=[...document.querySelectorAll<HTMLElement>('textarea,input[type="text"],input:not([type]),[contenteditable="true"],[contenteditable=""]')]
    const target=candidates.find(el=>commentField(el) && el.getClientRects().length>0
      && el.getBoundingClientRect().top>=52 && el.getBoundingClientRect().top<innerHeight
      && (!requireAnalysis || readContext(el,'').origin==='ScrollFact'))
    if(target)activate(target)
  }
  let discoveryTimer=0
  const discoverSoon=()=>{if(!discoveryTimer)discoveryTimer=window.setTimeout(()=>{discoveryTimer=0;discover()},200)}
  if(requireAnalysis)new MutationObserver(discoverSoon).observe(document.body,{childList:true,subtree:true})
  document.addEventListener('scrollfact-reply-context',()=>{hide();discoverSoon()})
  if(requireAnalysis)window.addEventListener('scroll',discoverSoon,{passive:true})
  activate(document.activeElement)
  if(requireAnalysis)discoverSoon()
}
