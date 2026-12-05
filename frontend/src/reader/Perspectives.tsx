import { ChevronDown, ExternalLink } from 'lucide-react'
import type { ReaderCheck, ReaderResult, OriginalResult } from '../api/analyze'
import { opinionGroups } from './opinionGroups'
import ReaderMarkdown from './ReaderMarkdown'

const colors = ['#5975d9', '#a88b55', '#5b9a9a', '#9c79c2']

type Props = {
  analysis: ReaderResult
  interpretations?: OriginalResult['commentInterpretations']
  labels: Record<ReaderCheck['status'], string>
  jump: (id: string) => void
}

export default function Perspectives({analysis, labels, jump, interpretations = []}: Props) {
  const groups = opinionGroups(analysis).filter(group => group.entries.length)
  const total = groups.reduce((sum, group) => sum + group.entries.length, 0)
  const comments = new Map(analysis.comments?.map(comment => [comment.id, comment.text]))
  const blocks = new Map(analysis.blocks.map(block => [block.id, block]))
  const color = (i:number) => groups[i].label === '관점 분류 누락' ? '#9aa3b1' : colors[i % colors.length]
  if (!total) return <p className="empty-copy">{analysis.commentAreaDetected
    ? '댓글 영역은 찾았지만 표시할 관점이 없어요. 댓글을 불러온 뒤 다시 분석해 보세요.'
    : '이번 분석에서 표시할 관점을 찾지 못했어요.'}</p>

  return <>
    <div className="opinion-gauge" aria-hidden="true">
      {groups.map((group,i)=><span key={i} style={{flex:group.entries.length,background:color(i)}}/>)}
    </div>
    <div className="opinion-legend">
      {groups.map((group,i)=><div key={i} className="opinion-legend-item">
        <strong className="opinion-percent">{(100*group.entries.length/total).toLocaleString('ko-KR',{maximumFractionDigits:1})}%</strong>
        <span className="opinion-legend-label"><i className="opinion-legend-dot" style={{background:color(i)}}/>{group.label}</span>
      </div>)}
    </div>
    <p className="caption">{comments.size ? '불러온 댓글' : '글에 나온 발언'} {total}개 기준이며 전체 여론을 뜻하지 않아요.</p>
    {groups.map((group,i)=><details className="perspective" key={i}>
      <summary><ChevronDown size={14}/>{group.label}<span>{group.entries.length}개</span></summary>
      {group.entries.map((entry,j)=><div className="opinion-entry" key={j} data-source={entry.blockId}>
        <small className="source-kind">{comments.has(entry.blockId) ? '댓글' : '글에 나온 발언'}</small>
        <blockquote>{comments.get(entry.blockId) || entry.quote}</blockquote>
        <ReaderMarkdown text={entry.reason}/>
        {interpretations.find(item => item.blockId === entry.blockId)?.qualification && <p className="caption">{interpretations.find(item => item.blockId === entry.blockId)!.qualification}</p>}
        {comments.has(entry.blockId) && blocks.get(entry.blockId)?.checks.map((check,k)=>
          <details key={k} className={`check check-${check.status}`}>
            <summary><span className="comment-check-heading"><span className="check-label">{labels[check.status]}</span><ChevronDown size={14}/></span><span>{check.quote}</span></summary>
            <ReaderMarkdown text={check.reason}/>
            {check.evidence.map(e=><a key={e.url+e.quote} href={e.url} target="_blank" rel="noopener noreferrer">{e.quote}</a>)}
          </details>)}
        <button className="source-link" onClick={()=>jump(entry.blockId)}>원문 위치 <ExternalLink size={12}/></button>
      </div>)}
    </details>)}
  </>
}
