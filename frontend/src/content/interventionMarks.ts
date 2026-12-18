import { judgments } from '../shared/judgments'
import { ParagraphTarget } from './paragraphTarget'
import { normalizeSource, sourceText } from './sourceSegments'
import { isRecord } from '../types'
// Match the existing reader category labels; uncertainty is never a falsehood verdict.
const colors:Record<string,string>={...Object.fromEntries(Object.entries(judgments).map(([key,value])=>[key,value.color])),contradicted:judgments.false.color,contested:judgments.uncertain.color,needs_verification:judgments.unchecked.color}
type Point={node:Text;offset:number}
// Exact whitespace-normalized coordinates. Never search the entire page for an AI quote.
export function interventionRange(target:HTMLElement|ParagraphTarget,quote:string):Range|null {
 const element=target instanceof ParagraphTarget?target.element:target
 const scope=target instanceof ParagraphTarget?target.range:document.createRange()
 if(!(target instanceof ParagraphTarget))scope.selectNodeContents(element)
 const chars:string[]=[],starts:(Point|null)[]=[],ends:(Point|null)[]=[]
 const add=(c:string,a:Point|null,b:Point|null)=>{if(/\s|\u00a0/.test(c)){if(!chars.length||chars.at(-1)===' ')return;c=' '};chars.push(c);starts.push(a);ends.push(b)}
 const blocks=new Set('div p li td th tr blockquote section article br'.split(' '))
 const walk=(node:Node)=>{
  if(node instanceof Text){for(let i=0;i<node.length;i++)if(scope.isPointInRange(node,i)&&scope.isPointInRange(node,i+1))add(node.data[i],{node,offset:i},{node,offset:i+1});return}
  if(!(node instanceof HTMLElement)||!scope.intersectsNode(node))return
  if(node!==element&&(node.matches('script,style,noscript,[hidden],[aria-hidden="true"],[data-scrollfact-root],button,textarea')||node.style.display==='none'||node.style.visibility==='hidden'))return
  if(blocks.has(node.localName))add(' ',null,null)
  node.childNodes.forEach(walk)
  if(blocks.has(node.localName))add(' ',null,null)
 }
 walk(element)
 while(chars.at(-1)===' '){chars.pop();starts.pop();ends.pop()}
 const text=chars.join(''),expected=target instanceof ParagraphTarget?target.sourceText:sourceText(element),needle=normalizeSource(quote)
 if(text!==normalizeSource(expected)||!needle)return null
 const start=text.indexOf(needle)
 if(start<0||text.indexOf(needle,start+1)>=0)return null
 const a=starts[start],b=ends[start+needle.length-1];if(!a||!b)return null
 const range=document.createRange();range.setStart(a.node,a.offset);range.setEnd(b.node,b.offset);return range
}
export function interventionMarks(value:unknown,targets:Map<string,HTMLElement|ParagraphTarget>,visible:()=>boolean) {
 const groups:string[][]=[]
 const paragraphs=new Set<string>(),sentences:{id:string;quote:string;status:string}[]=[]
 if(isRecord(value)) {
  if(Array.isArray(value.groups))for(const group of value.groups)if(Array.isArray(group))groups.push(group.filter((id):id is string=>typeof id==='string'&&targets.has(id)))
  if(Array.isArray(value.paragraphIds))for(const id of value.paragraphIds)if(typeof id==='string'&&targets.has(id))paragraphs.add(id)
  if(Array.isArray(value.sentences))for(const s of value.sentences)if(isRecord(s)&&typeof s.sourceId==='string'&&targets.has(s.sourceId)&&typeof s.quote==='string'&&typeof s.status==='string'&&Object.hasOwn(colors,s.status))sentences.push({id:s.sourceId,quote:s.quote,status:s.status})
 }
 const layer=document.createElement('div');layer.dataset.scrollfactRoot='true';layer.className='scrollfact-sentence-marks';layer.setAttribute('aria-hidden','true');document.documentElement.append(layer)
 let ranges:{range:Range;status:string}[]=[]
 let frame=0
 // Native text decorations participate in the source's own stacking/clipping.
 // Unlike a page-wide overlay, they cannot paint through an opaque fixed header.
 const native=typeof Highlight!=='undefined'&&typeof CSS!=='undefined'&&!!CSS.highlights
 const prefix='scrollfact-'+crypto.randomUUID()
 const nativeNames=new Set<string>()
 const nativeStyle=document.createElement('style');nativeStyle.dataset.scrollfactRoot='true'
 if(native){
  nativeStyle.textContent=Object.entries(colors).map(([status,color])=>`::highlight(${prefix}-${status}){text-decoration:underline ${status==='uncertain'||status==='contested'?'dashed':'solid'} ${color};text-decoration-thickness:${status==='supported'?3:2}px;text-underline-offset:4px;text-decoration-skip-ink:none}`).join('\n')
  layer.append(nativeStyle)
 }
 let paintedRanges:typeof ranges|null=null,paintedVisible:boolean|null=null
 const clearNative=()=>{for(const name of nativeNames)CSS.highlights.delete(name);nativeNames.clear()}
 const draw=()=>{
  if(native){
   const shown=visible();if(paintedRanges===ranges&&paintedVisible===shown)return
   clearNative();paintedRanges=ranges;paintedVisible=shown
   if(shown)for(const status of new Set(ranges.map(r=>r.status))){
    const name=prefix+'-'+status
    CSS.highlights.set(name,new Highlight(...ranges.filter(r=>r.status===status).map(r=>r.range)))
    nativeNames.add(name)
   }
   return
  }
  // Document coordinates travel with compositor scrolling; no scroll-event repaint lag.
  // Read every range first, then write once (avoid read/write layout thrashing).
  const lines=visible()?ranges.flatMap(({range,status})=>Array.from(range.getClientRects()).filter(r=>r.width&&r.height).map(rect=>({left:rect.left+scrollX,top:rect.bottom+scrollY-1,width:rect.width,status}))):[]
  const fragment=document.createDocumentFragment()
  for(const rect of lines){
   const line=document.createElement('i');Object.assign(line.style,{position:'absolute',left:`${rect.left}px`,top:`${rect.top}px`,width:`${rect.width}px`,borderBottom:`${rect.status==='supported'?3:2}px ${rect.status==='uncertain'||rect.status==='contested'?'dashed':'solid'} ${colors[rect.status]}`});fragment.append(line)
  }
  layer.replaceChildren(fragment)
 }
 const schedule=()=>{if(!frame)frame=requestAnimationFrame(()=>{frame=0;draw()})}
 const onScroll=(event:Event)=>{if(event.target!==document&&event.target!==window)schedule()}
 const resize=new ResizeObserver(schedule)
 for(const target of targets.values())resize.observe(target instanceof ParagraphTarget?target.element:target)
 const refresh=()=>{ranges=sentences.flatMap(s=>{const target=targets.get(s.id);const range=target?.isConnected?interventionRange(target,s.quote):null;return range?[{range,status:s.status}]:[]});draw()}
 window.addEventListener('scroll',onScroll,{capture:true,passive:true});window.addEventListener('resize',schedule);window.addEventListener('load',schedule,true);refresh()
 return {paragraphs,groups,refresh,draw,dispose:()=>{if(native)clearNative();layer.remove();cancelAnimationFrame(frame);resize.disconnect();window.removeEventListener('scroll',onScroll,true);window.removeEventListener('resize',schedule);window.removeEventListener('load',schedule,true)}}
}
