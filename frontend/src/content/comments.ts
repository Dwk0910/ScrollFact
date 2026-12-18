/** Public rendered comments only. Read-more controls are scoped to a comment widget;
 * never submit, vote, log in, or use undocumented service APIs. */
export const COMMENT_AREAS='[data-comments],#comments,.comments,.comment-list,.u_cbox,[itemprop=comment]'
const BODIES='[data-comment-body],.comment-body,.comment-content,.u_cbox_contents,[itemtype$="/Comment"] [itemprop=text]'
const ROOTS='[itemtype$="/Answer"],[itemtype$="/Comment"],[itemprop=comment],[data-comment-id],.comment,.comment-item,.u_cbox_comment'
export type CollectedComment={text:string;selector:string;url:string;parentSelector?:string}
export type CommentCollection={loaded:number;reportedTotal:number|null;partial:boolean;sourceUrl:string;reason?:string}
export type CommentPage={comments:CollectedComment[];collection:CommentCollection}
const visible=(e:Element)=>e.getClientRects().length>0&&!e.closest('[hidden],[aria-hidden=true]')
export function nodeSelector(element:Element):string {
 const parts:string[]=[]
 for(let e:Element|null=element;e;e=e.parentElement){
  const siblings=e.parentElement?[...e.parentElement.children].filter(n=>n.localName===e!.localName):[e]
  parts.unshift(e.localName+(siblings.length>1?`:nth-of-type(${siblings.indexOf(e)+1})`:''))
 }
 return parts.join(' > ')
}
export function commentPageLink(doc:Document):string|null {
 const current=new URL(doc.URL)
 for(const a of doc.querySelectorAll<HTMLAnchorElement>('a[href]')){
  if(!/댓글|comment|repl|반응/i.test(a.textContent||a.getAttribute('aria-label')||''))continue
  const url=new URL(a.href,doc.URL)
  if(url.origin!==current.origin||url.username||url.password||url.pathname===current.pathname)continue
  if(!/comments?|replies/i.test(url.pathname))continue
  // The link must retain the current document's last path identifier.
  if(!url.pathname.split('/').includes(current.pathname.split('/').filter(Boolean).at(-1)||''))continue
  return url.href
 }
 return null
}
export function readComments(doc:Document):CollectedComment[] {
 const seen=new Set<Element>(),rows:CollectedComment[]=[]
 const owners=new Map<Element,CollectedComment>(),bodies=new Map<CollectedComment,Element>()
 for(const e of doc.querySelectorAll<HTMLElement>(BODIES)){
  if(!visible(e)||!e.closest(COMMENT_AREAS)||e.closest('form,textarea,[contenteditable=true],blockquote,q'))continue
  if([...seen].some(parent=>parent.contains(e)))continue
  const text=e.innerText.trim()
  if(text){
   const row={text,selector:nodeSelector(e),url:doc.URL}
   rows.push(row);seen.add(e);bodies.set(row,e)
   const root=e.closest(ROOTS)
   if(root&&!owners.has(root))owners.set(root,row)
  }
 }
 for(const row of rows){
  const root=bodies.get(row)?.closest(ROOTS)
  const parent=root?.parentElement?.closest(ROOTS)
  // Only an explicit owning DOM ancestor, never the previous comment or matching words.
  const parentRow=parent?owners.get(parent):undefined
  if(parentRow&&parentRow!==row)row.parentSelector=parentRow.selector
 }
 return rows
}
export function commentCount(doc:Document):number|null {
 for(const area of doc.querySelectorAll(COMMENT_AREAS)){
  const match=(area.textContent||'').match(/현재\s*댓글\s*([\d,]+)/)
  if(match)return Number(match[1].replaceAll(',',''))
 }
 return null
}
/** Read the site's linked public comment page without opening a browser tab.
 * Same-origin DOM only; no private comment API or login automation. */
export async function collectLinkedComments(doc:Document,url:string):Promise<CommentPage>{
 const target=new URL(url,doc.URL),current=new URL(doc.URL)
 if(target.origin!==current.origin||target.username||target.password||!/^https?:$/.test(target.protocol))throw new Error('댓글 출처를 확인하지 못했어요.')
 const frame=doc.createElement('iframe')
 frame.setAttribute('data-scrollfact-root','');frame.setAttribute('aria-hidden','true');frame.tabIndex=-1
 frame.setAttribute('sandbox','allow-scripts allow-same-origin')
 frame.style.cssText='position:fixed;left:-12000px;top:0;width:1000px;height:800px;pointer-events:none;border:0'
 frame.src=target.href;doc.body.append(frame)
 try{
  const deadline=Date.now()+6500
  while(Date.now()<deadline){
   const inner=frame.contentDocument
   if(inner&&inner.URL===target.href&&inner.querySelector(BODIES))return await collectCommentPage(inner)
   await new Promise(resolve=>setTimeout(resolve,100))
  }
  throw new Error('전체 댓글 페이지를 읽지 못했어요.')
 }finally{frame.remove()}
}
function changed(doc:Document,before:number,timeout=1400):Promise<void>{
 return new Promise(resolve=>{
  const done=()=>{observer.disconnect();clearTimeout(timer);resolve()}
  const observer=new MutationObserver(()=>{if(readComments(doc).length!==before)done()})
  const timer=setTimeout(done,timeout);observer.observe(doc.body,{childList:true,subtree:true,characterData:true})
 })
}
export async function collectCommentPage(doc:Document,limit=200):Promise<CommentPage>{
 const deadline=Date.now()+20_000,clicked=new WeakSet<Element>()
 // Widgets may mount after document_idle. Keep this work outside the user's tab.
 while(!doc.querySelector(BODIES)&&Date.now()<deadline)await changed(doc,0,400)
 let more=false
 while(Date.now()<deadline&&readComments(doc).length<limit){
  const controls=[...doc.querySelectorAll<HTMLElement>(`${COMMENT_AREAS.split(',').map(s=>`${s} button,${s} a`).join(',')}`)]
  const next=controls.find(e=>{
   if(!visible(e)||clicked.has(e)||e.getAttribute('aria-expanded')==='true'||e.getAttribute('aria-disabled')==='true')return false
   const text=(e.textContent||'').replace(/\s+/g,' ').trim()
   if(!/^(?:더보기|댓글 더보기|답글 더보기|more(?: comments| replies)?|show more(?: comments| replies)?|답글\s*[1-9][0-9]*|replies\s*[1-9][0-9]*)$/i.test(text))return false
   if(e.localName==='a'){const u=new URL(e.getAttribute('href')||'',doc.URL),current=new URL(doc.URL);if(u.origin!==current.origin||u.pathname!==current.pathname||u.search!==current.search)return false}
   return true
  })
  more=!!next
  if(!next)break
  const before=readComments(doc).length,waiting=changed(doc,before)
  next.click();await waiting
  if(readComments(doc).length===before||!/더보기|more/i.test(next.textContent||''))clicked.add(next)
 }
 const comments=readComments(doc)
 // Prefer a current/nondeleted count, not likes or arbitrary digits in prose.
 const reportedTotal=commentCount(doc)
 return {comments:comments.slice(0,limit),collection:{loaded:Math.min(comments.length,limit),reportedTotal,
  partial:(!comments.length&&Date.now()>=deadline)||comments.length>limit||more||(reportedTotal!==null&&comments.length<reportedTotal),sourceUrl:doc.URL}}
}
