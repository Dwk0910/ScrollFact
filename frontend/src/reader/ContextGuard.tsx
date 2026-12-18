import {useState} from 'react'
import ResearchPanel from './ResearchPanel'
import {researchKey,type ResearchState} from './useResearch'
import {judgments} from '../shared/judgments'
import { ArrowUpRight, ChevronDown, ChevronLeft, ChevronRight, Link2 } from 'lucide-react'
import type { ContextCard, ContextReadingLayout, ContextQuote, ContextReport, OriginalResult } from '../api/analyze'
import ReaderMarkdown from './ReaderMarkdown'
import { contextGroups } from './contextGroups'
import { contextPresentation, explanationBlocks } from './contextPresentation'
import './contextGuard.css'
const labels:Record<ContextCard['kind'],string>={condition:'조건과 예외',scope:'적용 범위',attribution:'발언의 주체',uncertainty:'추정과 확정',statistic:'수치의 기준',contradiction:'원문 사이의 차이'}
type Props={sourceBlocks?:OriginalResult['sourceBlocks'];research?:{states:Record<string,ResearchState>;start:(id:string,quote:string)=>void;cancel:(id:string,quote:string)=>void};report?:ContextReport;passages:{id:string;text:string}[];active:number;jump:(id:string)=>void;readOnly?:boolean;showAll?:boolean;busy?:boolean;hideStatus?:boolean;issue?:NonNullable<OriginalResult['issues']>[number]}
export default function ContextGuard({report,passages,sourceBlocks,active,jump,readOnly=false,showAll=false,busy=false,hideStatus=false,issue,research}:Props){
 const [selectedQuote,setSelectedQuote]=useState<(ContextQuote&{element:HTMLElement})|null>(null)
 const current=passages[active]?.id
 const groups=contextGroups(report?.cards||[],passages)
 const selected=groups.find(g=>g.sourceIds.includes(current))
 const selectedCards=selected?.cards||(active===0?(report?.cards||[]).filter(c=>c.anchor.sourceId==='$title'):[])
 const presentations=contextPresentation(readOnly||showAll?report?.cards||[]:selectedCards)
 const cards=presentations.map(p=>p.card)
 const mapCards=contextPresentation(report?.cards||[]).map(p=>p.card)
 const locations=groups.map(g=>g.sourceIds[0]||passages[0]?.id).filter(Boolean)
 const position=selected?groups.indexOf(selected):-1
 const groupLabel=(selected?.sourceIds||[current]).map(id=>passages.findIndex(p=>p.id===id)+1).join('·')
 const navigate=(step:number)=>{const next=position<0?(step>0?0:locations.length-1):(position+step+locations.length)%locations.length;open(locations[next])}
 const name=(id:string)=>id==='$title'?'제목':`${passages.findIndex(p=>p.id===id)+1}문단`
 const open=(id:string)=>jump(id==='$title'?passages[0]?.id:id)
 const initialJudgment=(q:ContextQuote)=>{
  const checks=sourceBlocks?.find(block=>block.id===q.sourceId)?.checks
  return checks?.some(check=>check.status==='opinion'&&check.quote.includes(q.quote))?'opinion':'unchecked'
 }
 const underline=(q:ContextQuote)=>{
  const status=research?.states[researchKey(q.sourceId,q.quote)]?.result?.status
  const judgment=status==='contradicted'?'false':status||initialJudgment(q)
  return research&&q.sourceId!=='$title'?<button className="judgment-underline research-underline" style={{textDecorationColor:judgments[judgment].color}} title={`${judgments[judgment].label} · 눌러서 리서치`} onClick={e=>setSelectedQuote({...q,element:e.currentTarget})}>{q.quote}</button>:<span className={`judgment-underline judgment-${judgment}`} style={{textDecorationColor:judgments[judgment].color}} title={judgments[judgment].label}>{q.quote}</span>
 }
 const source=(q:ContextQuote,label:string)=><div className="guard-source"><div><span>{initialJudgment(q)==='opinion'?judgments.opinion.label:label}</span>{readOnly?<span>{name(q.sourceId)}</span>:<button onClick={()=>open(q.sourceId)} aria-label={`${q.sourceId==='$title'?'본문 시작':name(q.sourceId)} 원문으로 이동`}>{q.sourceId==='$title'?'제목 · 본문 시작':name(q.sourceId)} <ArrowUpRight size={13}/></button>}</div><blockquote>{underline(q)}</blockquote></div>
 return <div className="context-guard">
  {selectedQuote&&research&&<ResearchPanel initial={initialJudgment(selectedQuote)} anchor={selectedQuote.element} sourceId={selectedQuote.sourceId} quote={selectedQuote.quote} state={research.states[researchKey(selectedQuote.sourceId,selectedQuote.quote)]} start={research.start} cancel={research.cancel} close={()=>setSelectedQuote(null)}/>}
  {!!cards.length&&<div className="guard-navigation"><span>{readOnly||showAll?`먼저 도착한 연결 안내 ${cards.length}곳`:`${groupLabel}문단 · 연결된 맥락`}</span>{!readOnly&&!!locations.length&&<div><button aria-label="이전 연결 안내" onClick={()=>navigate(-1)}><ChevronLeft size={15}/></button><span>연결 안내 {position>=0?`${position+1} / `:''}{locations.length}곳</span><button aria-label="다음 연결 안내" onClick={()=>navigate(1)}><ChevronRight size={15}/></button></div>}
   {!readOnly&&!showAll&&position>=0&&locations.length>1&&<span aria-hidden="true" className="guard-position"><i style={{width:`${100/locations.length}%`,transform:`translateX(${position*100}%)`}}/></span>}
  </div>}
  {presentations.map(({card:c,additions})=><article key={c.id} className="guard-card"><header className="guard-card-heading"><span className="guard-kind"><Link2 size={13}/>{labels[c.kind]}</span><h3>{c.heading}</h3></header>
   <section className="guard-reading-section" aria-label="핵심 해설"><h4>핵심</h4><Explanation text={c.explanation} complete={!!c.layout}/></section>
   {c.layout&&<ReadingLayout layout={c.layout}/>}
   {c.boundary&&<section className="guard-reading-section guard-boundary" aria-label="함께 볼 조건"><h4>함께 볼 조건</h4><Explanation text={c.boundary}/></section>}
   {!!c.related.length&&<section className="guard-related" aria-label="연결된 원문">{c.related.slice(0,2).map((q,i)=><div key={i}>{source(q,'함께 읽을 대목')}</div>)}
    {c.related.length>2&&<details className="guard-details"><summary>연결 원문 {c.related.length-2}개 더 보기 <ChevronDown size={14}/></summary>{c.related.slice(2).map((q,i)=><div key={i}>{source(q,'함께 읽을 대목')}</div>)}</details>}
   </section>}
   {!!additions.length&&<details className="guard-details guard-additions"><summary>추가 해설 {additions.length}개 <ChevronDown size={14}/></summary>{additions.map((note,i)=><section className="guard-reading-section" key={i}><h4>{note.heading}</h4><Explanation text={note.explanation} complete={!!note.layout}/>{note.layout&&<ReadingLayout layout={note.layout}/>}{note.boundary&&<div className="guard-boundary"><h4>함께 볼 조건</h4><Explanation text={note.boundary}/></div>}</section>)}</details>}
   <details className="guard-details"><summary>분석한 표현 <ChevronDown size={14}/></summary>{source(c.anchor,'연결한 표현')}</details>
  </article>)}
  {report?.status==='partial'&&!busy&&!hideStatus&&<div className="guard-status" role="status"><p>{issue?.providerHttpStatus===413?'요청 크기 제한으로 문맥 분석을 마치지 못했어요.':issue?.providerHttpStatus===429?'AI 사용량 제한으로 문맥 분석을 마치지 못했어요.':issue?.code==='analysis_deadline'?'대기 시간이 길어져 문맥 분석을 중단했어요.':'일부 문맥 분석을 완료하지 못했어요.'}</p>{issue&&<details><summary>오류 정보</summary><p>{issue.message}</p><small>{issue.code}{issue.providerHttpStatus ? ` · HTTP ${issue.providerHttpStatus}` : ''}</small></details>}</div>}
  {!readOnly&&!!mapCards.length&&<details className="guard-map"><summary>글에서 연결한 맥락 {mapCards.length}곳 <ChevronDown size={14}/></summary>{mapCards.map(c=><button key={c.id} onClick={()=>open(c.anchor.sourceId)}><span>{name(c.anchor.sourceId)}</span>{c.heading}<ArrowUpRight size={14}/></button>)}</details>}

 </div>
}

function Explanation({text,complete=false}:{text:string;complete?:boolean}) {
 const blocks=explanationBlocks(text)
 return <div className="guard-explanation">
  <div className="guard-key-points">{(complete?blocks:blocks.slice(0,2)).map((block,i)=><ReaderMarkdown key={i} text={block}/>)}</div>
  {!complete&&blocks.length>2&&<details className="guard-details guard-more"><summary>해설 더 보기 <ChevronDown size={14}/></summary><div className="guard-key-points">{blocks.slice(2).map((block,i)=><ReaderMarkdown key={i} text={block}/>)}</div></details>}
 </div>
}

function ReadingLayout({layout}:{layout:ContextReadingLayout}) {
 return <div className="guard-layout">
  {!!layout.comparison.length&&<dl className="guard-comparison" aria-label="비교">{layout.comparison.map((p,i)=><div key={i}><dt>{p.label}</dt><dd>{p.text}</dd></div>)}</dl>}
  {!!layout.conditions.length&&<section className="guard-conditions" aria-label="조건"><h4>함께 볼 조건</h4><dl>{layout.conditions.map((p,i)=><div key={i}><dt>{p.label}</dt><dd>{p.text}</dd></div>)}</dl></section>}
 </div>
}
