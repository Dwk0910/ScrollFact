import {useLayoutEffect, useRef, useState} from 'react'
import type { ResearchState } from './useResearch'
import { judgments } from '../shared/judgments'
import { ChevronDown } from 'lucide-react'
import type { OriginalResult } from '../api/analyze'
import type { AnalysisProgress } from '../types'
import ContextGuard from './ContextGuard'
import { contextGroups } from './contextGroups'
import ReaderMarkdown from './ReaderMarkdown'

// Move only the new content. The controls stay live, even if the next group
// arrives before this one has settled.
function useReadingMotion(documentKey:string, order:number) {
 const flow=useRef<HTMLElement>(null)
 const last=useRef<{documentKey:string;order:number;time:number} | null>(null)
 useLayoutEffect(()=>{
  const root=flow.current, previous=last.current
  const now=performance.now()
  const changed=previous?.documentKey===documentKey && previous.order!==order
  last.current={documentKey,order,time:changed?now:-Infinity}
  if(!changed || !root?.animate || document.hidden || matchMedia('(prefers-reduced-motion: reduce)').matches)return

  const fast=now-previous.time<220
  const direction=order>previous.order?1:-1
  const animations:Animation[]=[]
  function enter(node:Element,distance:number,delay=0) {
   const y=direction*(fast?distance*.35:distance)
   animations.push(node.animate([
    {opacity:fast ? .84 : .55,transform:`translateY(${y}px)`},
    {opacity:1,transform:'translateY(0)'},
   ],{id:'sf-reading',duration:fast?145:340,delay:fast?0:delay,fill:'backwards',easing:'cubic-bezier(.2,.85,.22,1)'}))
  }
  root.querySelectorAll('.flow-overview, .guard-navigation > span:first-child').forEach(node=>enter(node,7))
  root.querySelectorAll('.guard-card').forEach(card=>{
   enter(card,12)
   if(!fast)card.querySelectorAll(':scope > section, :scope > .guard-layout').forEach((node,i)=>enter(node,6,Math.min(48,16*(i+1))))
  })
  return ()=>animations.forEach(animation=>animation.cancel())
 },[documentKey,order])
 return flow
}

type Props={original:OriginalResult|null;preview?:AnalysisProgress['preview'];progress:AnalysisProgress;busy:boolean;atStart:boolean;active:number;jump:(id:string)=>void;research?:{states:Record<string,ResearchState>;start:(id:string,quote:string)=>void;cancel:(id:string,quote:string)=>void}}
export default function ReadingFlow({original,preview,progress,busy,atStart,active,jump,research}:Props) {
 const passages=original?.passages||preview?.passages||[]
 const report=original?.contextGuard||preview?.contextGuard||undefined
 const documentKey=original?.document?.url||preview?.document?.url||''
 const groups=contextGroups(report?.cards||[],passages)
 const currentGroup=groups.find(g=>g.sourceIds.includes(passages[active]?.id))
 const [last,setLast]=useState<{documentKey:string;id:string|null}>({documentKey,id:null})
 const retained=last.documentKey===documentKey?groups.find(g=>g.sourceIds.includes(last.id||'')):undefined
 const group=atStart?undefined:currentGroup||retained
 const nextId=(!atStart&&currentGroup?currentGroup.sourceIds[0]:retained?.sourceIds[0])||null
 // Conditional state adjustment preserves visit history, without an effect's stale frame.
 if(last.documentKey!==documentKey||last.id!==nextId)setLast({documentKey,id:nextId})
 const shownActive=group?passages.findIndex(p=>p.id===group.sourceIds[0]):active
 const overview=atStart||!group
 const flow=useReadingMotion(documentKey,overview?-1:shownActive)
 return <section ref={flow} className="reading-flow" aria-label={overview?'글 전체 맥락':'읽는 대목의 맥락'}>
  {overview&&<div className="flow-overview"><h2>글 전체 맥락</h2>
   {(original?.overview||preview?.overview)?<ReaderMarkdown text={original?.overview||preview?.overview||''}/>:busy&&progress.draft?.text?<div className="streaming-copy"><ReaderMarkdown text={progress.draft.text} links={false}/></div>:<p className="caption">{busy?'핵심 맥락을 정리하는 중이에요.':'전체 맥락을 아직 받지 못했어요.'}</p>}
  </div>}
  {!overview&&<div className="flow-intervention">
   <ContextGuard key={original?.analysisId||documentKey} busy={busy} hideStatus report={report} passages={passages} sourceBlocks={original?.sourceBlocks} active={shownActive} jump={jump} research={original?research:undefined}/>
  </div>}
  {!overview&&<details className="judgment-legend"><summary>밑줄 색의 의미 <ChevronDown size={12}/></summary>{Object.entries(judgments).map(([key,value])=><span key={key} style={{textDecorationColor:value.color}}>{value.label}</span>)}<p>보라색은 의견이나 제안이에요. 사실 여부를 판정한 색이 아니에요.</p></details>}
  {!atStart&&!group&&busy&&progress.contextDraft?.text&&<div className="streaming-copy flow-draft"><ReaderMarkdown text={progress.contextDraft.text} links={false}/><small className="draft-note">작성 중 · 원문 연결을 확인하기 전이에요</small></div>}
 </section>
}
