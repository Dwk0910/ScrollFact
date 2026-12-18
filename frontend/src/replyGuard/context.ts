export type Evidence={id:string;kind:'본문'|'상대 댓글';text:string;summary?:string;perspective?:string}
export type ReplyContext={origin:'ScrollFact'|'화면 원문'|'체험 예시';sources:Evidence[];incomplete?:boolean}
export type ContextReader=(field:HTMLElement,draft:string)=>ReplyContext
export type ReaderLink={
  contextLinks?:{from:string;to:string}[]
  passages:{id:string;selector:string;text:string}[]
  comments?:{id:string;selector:string;text:string}[]
  blocks:{id:string;summary:string}[]
  perspectives:{label:string;entries:{blockId:string;quote:string;reason:string}[]}[]
}
const normalize=(s:string)=>s.replace(/\s+/g,' ').trim()
function threadOf(field:HTMLElement){
  return field.closest('[data-reply-thread],[data-comment-id],.comment,li[id^="comment-"],ytd-comment-thread-renderer')
}
export function visibleContext(field:HTMLElement):ReplyContext{
  const thread=threadOf(field)
  const nodes=thread?.querySelectorAll('[data-reply-context],.comment-content,ytd-comment-view-model #content-text')
  const sources:Evidence[]=[]
  if(nodes?.length===1 && !nodes[0].contains(field)){
    const text=normalize(nodes[0].textContent||'')
    if(text)sources.push({id:'reply',kind:'상대 댓글',text:text.slice(0,1800)})
  }
  const article=thread?.querySelector('[data-reply-article]')?.textContent
  if(article)sources.push({id:'article',kind:'본문',text:normalize(article)})
  return {origin:'화면 원문',sources}
}

function terms(text:string){
  return new Set((text.toLowerCase().match(/[가-힣a-z0-9]{2,}/g)||[]).map(t=>t.replace(/(에서|으로|에는|에도|은|는|이|가|을|를|에|도)$/,'')))
}

// The reader supplies interpretations, but only a still-matching source can be quoted.
export function linkedContext(data:ReaderLink,field:HTMLElement,draft:string,
  resolve:(selector:string,text:string)=>{element:HTMLElement;text:string}|null):ReplyContext{
  const thread=threadOf(field)
  const visible=visibleContext(field)
  const sources:Evidence[]=[]
  const comments:Evidence[]=[]
  const threadText=normalize(thread?.textContent||'')
  if(thread)for(const c of data.comments||[]){
    if(!threadText.includes(normalize(c.text).slice(0,32)))continue
    const live=resolve(c.selector,c.text)
    if(c.text.length>6000 || !live || !thread.contains(live.element) || live.element.contains(field) || normalize(live.text)!==normalize(c.text))continue
    const group=data.perspectives.find(g=>g.entries.some(e=>e.blockId===c.id && c.text.includes(e.quote)))
    const entry=group?.entries.find(e=>e.blockId===c.id && c.text.includes(e.quote))
    comments.push({id:c.id,kind:'상대 댓글',text:c.text,
      perspective:entry?group!.label+' · '+entry.reason:undefined})
  }
  if(comments.length===1)sources.push(comments[0])
  const words=terms(draft+' '+(sources[0]?.text||''))
  const summaries=new Map(data.blocks.map(b=>[b.id,b.summary]))
  const ranked=data.passages.map(p=>{
    const keys=terms(p.text+' '+(summaries.get(p.id)||''))
    return {p,score:[...keys].filter(k=>k.length>1 && words.has(k)).length}
  }).sort((a,b)=>b.score-a.score)
  // Include a distant condition before unrelated lexical matches. Never crop away an exception.
  const first=ranked[0]?.p
  const connected=first?(data.contextLinks||[]).flatMap(e=>e.from===first.id?[e.to]:e.to===first.id?[e.from]:[]):[]
  const ordered=[...(first?[first]:[]),...connected.flatMap(id=>data.passages.filter(p=>p.id===id)),...ranked.slice(1,8).map(r=>r.p)]
  const used=new Set<string>()
  for(const p of ordered){
    if(used.has(p.id)||p.text.length>6000)continue
    used.add(p.id)
    const live=resolve(p.selector,p.text)
    if(!live || live.element.contains(field) || normalize(live.text)!==normalize(p.text))continue
    sources.push({id:p.id,kind:'본문',text:p.text,summary:summaries.get(p.id)?.slice(0,350)})
    if(sources.filter(s=>s.kind==='본문').length===3)break
  }
  // Keep the remaining original article available too: lexical top-three alone can
  // omit an exception that contradicts a question's premise. Never cite AI summaries.
  const included=new Set(sources.map(s=>s.id))
  let remaining=6000-sources.reduce((n,s)=>n+s.text.length,0)
  const background:string[]=[]
  for(const p of data.passages){
    if(included.has(p.id)||p.id.startsWith('comment-')||p.id.startsWith('image-'))continue
    if(p.text.length+2>remaining)continue
    const live=resolve(p.selector,p.text)
    if(!live||live.element.contains(field)||normalize(live.text)!==normalize(p.text))continue
    background.push(p.text);included.add(p.id);remaining-=p.text.length+2
  }
  if(background.length)sources.push({id:'scrollfact-article-context',kind:'본문',text:background.join('\n\n')})
  if(!sources.length)return visible
  return {origin:'ScrollFact',sources,incomplete:connected.some(id=>!included.has(id))}
}
