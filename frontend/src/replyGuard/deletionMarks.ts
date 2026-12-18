import type {DraftEdit} from './diff.ts'

/** Paint only decoration. Never insert markup into the user's editor or change its value. */
export function markDraftDeletions(field:HTMLElement,original:string,edits:DraftEdit[]){
 const host=document.createElement('scrollfact-reply-deletions')
 host.setAttribute('aria-hidden','true')
 Object.assign(host.style,{position:'fixed',pointerEvents:'none',zIndex:'2147482990',overflow:'hidden',display:'block'})
 const root=host.attachShadow({mode:'open'});document.documentElement.append(host)
 const isText=field instanceof HTMLTextAreaElement||field instanceof HTMLInputElement
 const read=()=>isText?field.value:field.innerText
 const update=()=>{
  root.replaceChildren()
  if(!field.isConnected||read()!==original){host.style.display='none';return}
  const rect=field.getBoundingClientRect();let left=Math.max(0,rect.left),top=Math.max(0,rect.top),right=Math.min(innerWidth,rect.right),bottom=Math.min(innerHeight,rect.bottom)
  for(let parent=field.parentElement;parent;parent=parent.parentElement){const s=getComputedStyle(parent),r=parent.getBoundingClientRect();if(/auto|scroll|hidden|clip/.test(s.overflowX)){left=Math.max(left,r.left);right=Math.min(right,r.right)}if(/auto|scroll|hidden|clip/.test(s.overflowY)){top=Math.max(top,r.top);bottom=Math.min(bottom,r.bottom)}}
  Object.assign(host.style,{display:right>left&&bottom>top?'block':'none',left:left+'px',top:top+'px',width:Math.max(0,right-left)+'px',height:Math.max(0,bottom-top)+'px'})
  let mirror:HTMLDivElement|undefined,source:HTMLElement=field
  if(isText){
   mirror=document.createElement('div');source=mirror;const style=getComputedStyle(field)
   for(const key of ['fontFamily','fontSize','fontWeight','fontStyle','fontVariant','lineHeight','letterSpacing','wordSpacing','textIndent','textTransform','textAlign','direction','tabSize','paddingTop','paddingRight','paddingBottom','paddingLeft','borderTopWidth','borderRightWidth','borderBottomWidth','borderLeftWidth','boxSizing'] as const)mirror.style[key]=style[key]
   Object.assign(mirror.style,{position:'fixed',visibility:'hidden',pointerEvents:'none',left:rect.left+'px',top:rect.top+'px',width:rect.width+'px',height:rect.height+'px',borderStyle:'solid',whiteSpace:field instanceof HTMLInputElement||field.wrap==='off'?'pre':'pre-wrap',overflowWrap:'break-word',overflow:'hidden'})
   mirror.textContent=original+'\u200b';document.documentElement.append(mirror);mirror.scrollTop=field.scrollTop;mirror.scrollLeft=field.scrollLeft
  }else if(field.textContent!==original)return // Rich-editor line breaks must be mapped, never guessed.
  try{
   const boundary=(offset:number)=>{const walker=document.createTreeWalker(source,NodeFilter.SHOW_TEXT);let node:Node|null;while((node=walker.nextNode())){const size=node.textContent?.length||0;if(offset<=size)return {node,offset};offset-=size}return null}
   for(const edit of edits){if(edit.after||original.slice(edit.start,edit.end)!==edit.before)continue
    const start=boundary(edit.start),end=boundary(edit.end);if(!start||!end)continue
    const range=document.createRange();range.setStart(start.node,start.offset);range.setEnd(end.node,end.offset)
    for(const r of range.getClientRects()){
     const x=Math.max(r.left,left),y=r.top+r.height*.53,w=Math.min(r.right,right)-x;if(w<=0||y<top||y>bottom)continue
     // Do not paint through a fixed header or another control covering the editor.
     const covering=document.elementsFromPoint(x+w/2,y).find(el=>el!==host&&!host.contains(el));if(covering&&covering!==field&&!field.contains(covering))continue
     const line=document.createElement('i');Object.assign(line.style,{position:'absolute',left:x-left+'px',top:y-top+'px',width:w+'px',height:'2px',background:'#d32f3f',borderRadius:'1px'});root.append(line)
    }
   }
  }finally{mirror?.remove()}
 }
 const resize=new ResizeObserver(update);resize.observe(field)
 window.addEventListener('scroll',update,true);window.addEventListener('resize',update);update()
 return ()=>{resize.disconnect();window.removeEventListener('scroll',update,true);window.removeEventListener('resize',update);host.remove()}
}
