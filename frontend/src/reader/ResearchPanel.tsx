import {useEffect,useLayoutEffect,useRef} from 'react'
import {ChevronDown,ArrowUpRight,X} from 'lucide-react'
import {type ResearchState} from './useResearch'
import {judgments} from '../shared/judgments'
import ReaderMarkdown from './ReaderMarkdown'
type Props={initial?:'opinion'|'unchecked';anchor:HTMLElement;sourceId:string;quote:string;state?:ResearchState;start:(sourceId:string,quote:string)=>void;cancel:(sourceId:string,quote:string)=>void;close:()=>void}
export default function ResearchPanel({initial='unchecked',anchor,sourceId,quote,state,start,cancel,close}:Props){
 const judgment=state?.result?.status==='contradicted'?'false':state?.result?.status||initial
 const dialog=useRef<HTMLDivElement>(null),result=state?.result
 useEffect(()=>{const target=dialog.current,previous=document.activeElement;target?.showPopover();return()=>{target?.hidePopover();if(previous instanceof HTMLElement)previous.focus()}},[])
 useLayoutEffect(()=>{
  const popup=dialog.current;if(!popup)return
  const position=()=>{
   const rect=anchor.getBoundingClientRect(),gap=8,edge=12,width=Math.min(320,window.innerWidth-2*edge)
   popup.style.width=width+'px';popup.style.maxHeight=Math.min(320,window.innerHeight-2*edge)+'px'
   const height=popup.getBoundingClientRect().height
   const above=rect.top-gap-height,below=rect.bottom+gap
   popup.style.left=Math.max(edge,Math.min(rect.left,window.innerWidth-width-edge))+'px'
   popup.style.top=Math.max(edge,Math.min(above>=edge?above:below,window.innerHeight-height-edge))+'px'
  }
  position();const observer=new ResizeObserver(position);observer.observe(popup)
  window.addEventListener('scroll',position,true);window.addEventListener('resize',position)
  return()=>{observer.disconnect();window.removeEventListener('scroll',position,true);window.removeEventListener('resize',position)}
 },[anchor])
 return <div ref={dialog} popover="auto" role="dialog" aria-modal="false" className="research-popup" aria-label="선택한 구절 리서치" onToggle={e=>{if(e.newState==='closed')close()}}>

 <section className="research-panel"><header><h3>AI Research</h3><button onClick={close} aria-label="리서치 닫기"><X size={18}/></button></header><article className="research-claim">
 <blockquote className="research-selected-quote">{quote}</blockquote>
 <div className="research-heading"><span className={`research-label ${result?.status||initial}`} style={{color:judgments[judgment].color}}>{judgments[judgment].label}</span>{!result&&!state?.busy&&<button onClick={()=>start(sourceId,quote)}>AI Research <ArrowUpRight size={13}/></button>}{state?.busy&&<button onClick={()=>cancel(sourceId,quote)}>중단</button>}</div>

 {state?.busy&&<p role="status" className="status-shimmer">{state.message}</p>}{!state?.busy&&state?.message&&<p>{state.message}</p>}{state?.error&&<p role="alert" className="research-error">{state.error}</p>}
 {result&&<div className="research-result"><ReaderMarkdown text={result.explanation} links={false}/>{result.citations.map((s,i)=><div className="research-source" key={i}><a href={s.url} target="_blank" rel="noreferrer">{s.title} <ArrowUpRight size={12}/></a><small>{({primary_record:'1차 자료',firsthand_statement:'당사자 발언',secondary_report:'2차 보도',opinion:'의견'} as const)[s.sourceType]||'출처 유형 미확인'}</small><blockquote>{s.quote}</blockquote></div>)}{!!result.perspectives.length&&<details className="external-perspectives"><summary>다른 출처에서 읽은 관점 {result.perspectives.length}개 <ChevronDown size={12}/></summary><p>현재 페이지 댓글 분포에는 포함하지 않아요.</p>{result.perspectives.map((p,i)=><article key={i}><h4>{p.title}</h4><ReaderMarkdown text={p.reason} links={false}/><a href={p.url} target="_blank" rel="noreferrer">출처에서 읽기 <ArrowUpRight size={12}/></a><blockquote>{p.quote}</blockquote></article>)}</details>}<small>읽은 자료 {result.readPageCount}개에 한정한 검토예요.</small></div>}
 </article></section></div>
}
