import {flushSync} from 'react-dom'
import {destination} from '../pico/protocol'
import {useEffect,useRef,useState} from 'react'
import './perspectives.css'
import type { CommentCollection } from '../content/comments'
import { ChevronDown, ExternalLink } from 'lucide-react'
import type { ReaderCheck, ReaderResult, OriginalResult } from '../api/analyze'
import { opinionGroups } from './opinionGroups'
import {opinionOverview} from './opinionOverview'
import ReaderMarkdown from './ReaderMarkdown'



type Props = {
  onBoundary?: (strong:boolean) => void
  onCount?: (count:number) => void
  opinionStatus?: OriginalResult['opinionStatus']
  issue?: NonNullable<OriginalResult['issues']>[number]
  collection?: CommentCollection
  analysis: ReaderResult
  interpretations?: OriginalResult['commentInterpretations']
  labels: Record<ReaderCheck['status'], string>
  jump: (id: string) => void
}

export default function Perspectives({analysis, onCount, onBoundary, jump, interpretations = [], collection}: Props) {
  const [selected,setSelected]=useState<string|null>(null)
  const [expanded,setExpanded]=useState<string[]>([])
  const allGroups = opinionGroups(analysis).filter(group => group.entries.length)
  const missing=allGroups.find(group=>group.label==='관점 분류 누락')
  const groups=allGroups.filter(group=>group!==missing).sort((a,b)=>b.entries.length-a.entries.length)
  const overview=opinionOverview(groups)
  const root = useRef<HTMLDivElement>(null)
  useEffect(() => {
    const panel = root.current
    if (!panel) return
    function turn(event: Event) {
      const delta = (event as CustomEvent<number>).detail
      const keys = [...overview.order,'unclassified'].filter(key =>
        (!selected || key === selected) && overview.buckets[key].length > 3)
      if (keys.some(key=>!expanded.includes(key))) {
        flushSync(()=>setExpanded(value=>Array.from(new Set([...value,...keys]))))
      }
      const entries = Array.from(panel!.querySelectorAll<HTMLElement>(
        selected ? '.stance-section .opinion-entry' : '.opinion-entry'))
      const index = entries.findIndex(entry=>entry.classList.contains('pico-current'))
      const entry = entries[destination(index,delta,entries.length)]
      if (!entry) return
      const previous = entries[index]
      onBoundary?.(!!previous && previous.closest('details') !== entry.closest('details'))
      entries[index]?.classList.remove('pico-current')
      const details = entry.closest('details')
      if (details) details.open = true
      entry.classList.add('pico-current')
      entry.scrollIntoView({block:'center',behavior:'instant'})
    }
    window.addEventListener('sf-opinion-turn',turn)
    return () => window.removeEventListener('sf-opinion-turn',turn)
  })
  useEffect(() => {
    onBoundary?.(false)
    root.current?.querySelector('.pico-current')?.classList.remove('pico-current')
  }, [selected, analysis.snapshotId, onBoundary])
  const stanceOrder=overview.order, stanceInfo=overview.info
  const total = allGroups.reduce((sum, group) => sum + group.entries.length, 0)
  const visibleCount = selected ? overview.counts[selected] ?? 0 : total
  useEffect(() => { onCount?.(visibleCount) }, [onCount,visibleCount])
  const comments = new Map(analysis.comments?.map(comment => [comment.id, comment.text]))
  const parents=analysis.context?.commentParents||{}
  const parentReference=(id:string)=>{
    const parentId=parents[id],text=comments.get(parentId)
    if(!parentId||!text||parentId===id)return null
    return <aside className="comment-parent"><small>답글 대상 · 부모 댓글</small><blockquote>{text}</blockquote><button className="source-link" onClick={()=>jump(parentId)}>부모 댓글 원문 <ExternalLink size={12}/></button></aside>
  }


  if (!total) return <p className="empty-copy">{analysis.commentAreaDetected
    ? '댓글 영역은 찾았지만 표시할 관점이 없어요. 댓글을 불러온 뒤 다시 분석해 보세요.'
    : '이번 분석에서 표시할 관점을 찾지 못했어요.'}</p>

  return <div ref={root} className="perspectives-compact">
    <div className="perspective-coverage"><span>댓글 {total}개{missing?` · ${total-missing.entries.length}개 분류`:''}</span><span>수집한 댓글 기준</span></div>
    {collection?.partial && <p className="caption">{collection.reportedTotal!==null?`공개 댓글 ${collection.reportedTotal}개 중 ${total}개를 불러왔어요.`:'일부 댓글만 불러왔어요.'}</p>}
    {overview.target&&<p className="opinion-axis"><small>이 글에서 논의하는 주제</small><strong>{overview.target}</strong></p>}
    {overview.classified>0&&<div className="stance-overview">
      <p className="stance-denominator">관점별로 모은 관련 댓글 {overview.classified}개 기준</p>
      <div className="stance-gauge" aria-label="관련 댓글의 주요 관점 분포">{stanceOrder.map(key=>overview.counts[key]>0&&<button key={key} style={{flex:overview.counts[key],background:stanceInfo[key].color}} aria-label={`${stanceInfo[key].label} ${overview.counts[key]}개`} onClick={()=>setSelected(selected===key?null:key)}/>)}</div>
      <div className="stance-legend">{stanceOrder.map(key=><button key={key} className={selected===key?'selected':''} aria-pressed={selected===key} disabled={!overview.counts[key]} onClick={()=>setSelected(selected===key?null:key)}><i style={{background:stanceInfo[key].color}}/><span>{stanceInfo[key].label}</span><strong>{(100*overview.counts[key]/overview.classified).toLocaleString('ko-KR',{maximumFractionDigits:1})}%</strong><small>{overview.counts[key]}개</small></button>)}</div>
      <p className="perspective-footnote">무관 {overview.counts.off_topic}개 · 판단 보류 {overview.counts.undetermined}개 · 분류 대기 {overview.counts.unclassified+(missing?.entries.length||0)}개는 위 비율에서 제외했어요.</p>
    </div>}
    <div className="stance-detail-heading"><strong>세부 관점과 이유</strong>{selected&&<button onClick={()=>setSelected(null)}>전체 보기</button>}</div>
    {[...stanceOrder,'unclassified'].filter(key=>overview.buckets[key].length&&(!selected||selected===key)).map(key=><section key={key} className="stance-section"><h3><i style={{background:stanceInfo[key].color}}/>{stanceInfo[key].label}<span>{overview.counts[key]}개</span></h3>
    {(expanded.includes(key)?overview.buckets[key]:overview.buckets[key].slice(0,3)).map(group=><details className="perspective perspective-row" key={group.label}>
      <summary><div className="perspective-row-heading"><ChevronDown size={14}/><strong title={group.label}>{group.label}</strong><span className="perspective-count">{group.entries.length}개</span></div></summary>
      {group.entries.map((entry,j)=><div className="opinion-entry" key={j} data-source={entry.blockId}>
        {parentReference(entry.blockId)}
        <small className="source-kind">{comments.has(entry.blockId) ? parents[entry.blockId] ? '대댓글' : '댓글' : '글에 나온 발언'}</small>
        <blockquote>{comments.get(entry.blockId) || entry.quote}</blockquote>
        {!entry.reason.includes('이유가 명시되지')&&<div className="comment-reading"><small>이 댓글의 입장</small><ReaderMarkdown text={entry.reason}/></div>}
        {interpretations.find(item => item.blockId === entry.blockId)?.qualification && <p className="caption">{interpretations.find(item => item.blockId === entry.blockId)!.qualification}</p>}
        <button className="source-link" onClick={()=>jump(entry.blockId)}>원문 위치 <ExternalLink size={12}/></button>
      </div>)}
    </details>)}
    {overview.buckets[key].length>3&&<button className="perspective-more" onClick={()=>setExpanded(value=>value.includes(key)?value.filter(k=>k!==key):[...value,key])}>{expanded.includes(key)?'접기':`세부 관점 ${overview.buckets[key].length-3}개 더 보기`}<ChevronDown size={14}/></button>}
    </section>)}
    {overview.buckets.off_topic.length>0&&<details className="perspective-pending off-topic"><summary><ChevronDown size={14}/>주제와 무관한 댓글<span>{overview.counts.off_topic}개</span></summary>{overview.buckets.off_topic.map(group=><div key={group.label}>{group.entries.map(entry=><div className="opinion-entry" key={entry.blockId}>{parentReference(entry.blockId)}<blockquote>{comments.get(entry.blockId)||entry.quote}</blockquote><button className="source-link" onClick={()=>jump(entry.blockId)}>원문 위치 <ExternalLink size={12}/></button></div>)}</div>)}</details>}
    {missing&&<details className="perspective-pending"><summary><ChevronDown size={14}/>아직 분류하지 못한 댓글 <span>{missing.entries.length}개</span></summary><p className="caption">아래 댓글은 관점을 임의로 정하지 않았어요. 전체 입장 비율에는 포함하지 않았어요.</p>{missing.entries.map(entry=><div className="opinion-entry" key={entry.blockId}>{parentReference(entry.blockId)}<blockquote>{entry.quote}</blockquote><button className="source-link" onClick={()=>jump(entry.blockId)}>원문 위치 <ExternalLink size={12}/></button></div>)}</details>}
    {overview.buckets.undetermined.length>0&&<details className="perspective-pending judgment-deferred"><summary><ChevronDown size={14}/>판단 보류<span>{overview.counts.undetermined}개</span></summary>
      <p className="caption">확보한 기사와 부모 댓글 문맥으로도 입장을 특정하기 어려운 댓글이에요.</p>
      {overview.buckets.undetermined.flatMap(group=>group.entries).map(entry=><div className="opinion-entry" key={entry.blockId}>
        {parentReference(entry.blockId)}
        <blockquote>{comments.get(entry.blockId)||entry.quote}</blockquote>
        <div className="comment-reading"><ReaderMarkdown text={entry.reason}/></div>
        {interpretations.find(item=>item.blockId===entry.blockId)?.qualification&&<p className="caption">{interpretations.find(item=>item.blockId===entry.blockId)!.qualification}</p>}
        <button className="source-link" onClick={()=>jump(entry.blockId)}>원문 위치 <ExternalLink size={12}/></button>
      </div>)}
    </details>}
    <p className="perspective-footnote">현재 수집한 댓글의 분포이며 전체 여론을 뜻하지 않아요.</p>
  </div>
}
