import { ArrowUpRight, ChevronDown, Link2, ScanText } from 'lucide-react'
import type { ContextCard, ContextQuote, ContextReport } from '../api/analyze'
import ReaderMarkdown from './ReaderMarkdown'
import './contextGuard.css'
const labels:Record<ContextCard['kind'],string>={condition:'조건과 예외',scope:'적용 범위',attribution:'발언의 주체',uncertainty:'추정과 확정',statistic:'수치의 기준',contradiction:'원문 사이의 차이'}
type Props={report?:ContextReport;passages:{id:string;text:string}[];active:number;jump:(id:string)=>void}
export default function ContextGuard({report,passages,active,jump}:Props){
 const current=passages[active]?.id
 const cards=report?.cards.filter(c=>c.anchor.sourceId===current||(active===0&&c.anchor.sourceId==='$title')||c.related.some(q=>q.sourceId===current))||[]
 const name=(id:string)=>id==='$title'?'제목':`${passages.findIndex(p=>p.id===id)+1}문단`
 const open=(id:string)=>jump(id==='$title'?passages[0]?.id:id)
 const source=(q:ContextQuote,label:string)=><div className="guard-source"><div><span>{label}</span><button onClick={()=>open(q.sourceId)} aria-label={`${q.sourceId==='$title'?'본문 시작':name(q.sourceId)} 원문으로 이동`}>{q.sourceId==='$title'?'제목 · 본문 시작':name(q.sourceId)} <ArrowUpRight size={13}/></button></div><blockquote>{q.quote}</blockquote></div>
 return <div className="context-guard">
  <p className="guard-intro">읽던 표현에 빠진 조건을, 같은 글의 다른 대목과 연결해요.</p>
  {!cards.length&&<div className="guard-quiet"><ScanText size={19}/><div><strong>{!report||report.status==='not_analyzed'?'맥락 연결을 아직 분석하지 않았어요':'이 문단에 별도로 연결한 맥락은 없어요'}</strong><p>{!report||report.status==='not_analyzed'?'다시 분석하면 조건·범위·발언의 연결을 함께 살펴봐요.':'다른 위치의 조건을 확인할 필요가 있는 대목에서 연결 안내가 나타나요.'}</p></div></div>}
  {cards.map(c=><article key={c.id} className="guard-card"><span className="guard-kind"><Link2 size={13}/>{labels[c.kind]}</span><h3>{c.heading}</h3>
   <div className="guard-pair">{source(c.anchor,'읽던 표현')}<div className="guard-related">{c.related.map((q,i)=><div key={i}>{source(q,'함께 읽을 대목')}</div>)}</div></div>
   <div className="guard-explanation"><ReaderMarkdown text={c.explanation}/></div><div className="guard-boundary"><span>여기까지 읽을 수 있어요</span><ReaderMarkdown text={c.boundary}/></div>
  </article>)}
  {report?.status==='partial'&&<p className="guard-status" role="status">원문 연결이 확인되지 않은 안내는 제외했어요. 현재 안내가 전체 검토 결과는 아니에요.</p>}
  {!!report?.cards.length&&<details className="guard-map"><summary>글에서 연결한 맥락 {report.cards.length}곳 <ChevronDown size={14}/></summary>{report.cards.map(c=><button key={c.id} onClick={()=>open(c.anchor.sourceId)}><span>{name(c.anchor.sourceId)}</span>{c.heading}<ArrowUpRight size={14}/></button>)}</details>}
  <p className="guard-footnote">원문 안의 표현을 대조한 안내예요. 외부 사실 확인은 하지 않았어요.</p>
 </div>
}
