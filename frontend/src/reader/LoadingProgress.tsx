import { useEffect, useState } from 'react'
import type { AnalysisProgress } from '../types'

const labels: Record<AnalysisProgress['phase'], string> = {
 capturing:'페이지를 읽는 중…', compressing:'페이지를 준비하는 중…', uploading:'페이지를 전달하는 중…',
 queued:'응답을 기다리는 중…', extracting:'본문과 댓글을 읽는 중…', checking_sources:'연결된 자료를 읽는 중…', summarizing:'맥락을 살펴보는 중…',
}
// An inline status, never a replacement screen or a modal. Streaming content lives
// in ReadingFlow, the same component used after completion.
export default function LoadingProgress({progress,cancel,startedAt}:{progress:AnalysisProgress;cancel:()=>void;startedAt?:number}) {
 const [now,setNow]=useState(Date.now)
 useEffect(()=>{const timer=setInterval(()=>setNow(Date.now()),1000);return()=>clearInterval(timer)},[])
 const d=progress.detail, operation=d?.operation || d?.stage
 const title=progress.connection==='recovering'?'서버 연결을 복구하고 있어요…':progress.continuation==='running'?'남은 문맥과 댓글을 이어서 분석 중…':progress.continuation==='waiting'?'완료된 내용은 유지하고 다음 AI 응답을 기다리는 중…':d?.stage==='model_fallback'?'다른 모델로 이어서 분석 중…':d?.stage==='rate_wait'?'호출 순서를 기다리는 중…':d?.stage==='retry_wait'?'응답을 다시 기다리는 중…':d?.stage==='images'?'이미지를 읽는 중…':d?.stage==='validating'?'원문 연결을 확인하는 중…':
 operation==='reading_details'?'이미지와 댓글을 살펴보는 중…':operation==='reading_context'?'함께 읽을 맥락을 찾는 중…':operation==='reading_body'?'글의 맥락을 쓰는 중…':operation==='reading_sources'?'원문과 이미지를 살펴보는 중…':operation==='reading_opinions'?'댓글의 이유를 모으는 중…':labels[progress.phase]
 return <div className="analysis-live-status"><span className="analysis-activity" aria-hidden="true"><i/><i/><i/></span><span role="status" aria-live="polite" className="status-shimmer">{title}{startedAt ? ` · ${Math.max(0,Math.floor((now-startedAt)/1000))}초` : ''}</span><button className="stop-analysis" onClick={cancel} aria-label="분석 중단">중단</button></div>
}
