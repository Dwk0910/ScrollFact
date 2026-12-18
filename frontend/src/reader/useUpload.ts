import {needsContinuation,recoveryDelay,waitForContinuation} from './continueAnalysis'
import {articleServer, PREPARED_SERVER} from '../shared/preparedArticle'
import type {ResearchResult} from '../api/research'
import { hasResponseContent } from './responseStarted'
import { originalInterventions, previewInterventions } from './interventions'
import { useEffect, useRef, useState } from 'react'
import { AnalysisReadInterrupted, retryOriginal, createDiagnosticAnalyzer, createOriginalAnalyzer, originalReaderView, type OriginalResult, type ReaderResult, type DiagnosticResult } from '../api/analyze'
import { isDocumentSnapshot, isRecord, MessageType, type AnalysisProgress, type DocumentSnapshot } from '../types'

export function useUpload(followSource = true, settingsScope = '') {
  const researchResults=useRef(new Map<string,ResearchResult>())
  const completed=useRef<OriginalResult|null>(null)
  const pending = useRef<{ snapshot: DocumentSnapshot; jobId: string; baseUrl: string; mode: 'reader' | 'diagnostic'; tabId: number; scope: string } | null>(null)
  const [resumable, setResumable] = useState(false)
  const [analysisServer, setAnalysisServer] = useState('')
  function clearPending() { pending.current = null; setResumable(false) }
  const tab = useRef<number | null>(null)
  const task = useRef<AbortController | null>(null)
  const current = useRef<{snapshotId:string;passages:OriginalResult['passages']} | null>(null)
  const [result, setResult] = useState<DiagnosticResult | ReaderResult | OriginalResult | null>(null)
  const [commentCollection,setCommentCollection]=useState<DocumentSnapshot['commentCollection']>()
  const [livePreview, setLivePreview] = useState<AnalysisProgress['preview']>()
  const [atStart, setAtStart] = useState(true)
  const [busy, setBusy] = useState(false)
  const [startedAt, setStartedAt] = useState<number>()
  const [responseStarted, setResponseStarted] = useState(false)
  const [notice, setNotice] = useState('')
  const [active, setActive] = useState(0)
  const [progress, setProgress] = useState<AnalysisProgress>({ phase: 'capturing' })
  const inExtension = typeof chrome !== 'undefined' && Boolean(chrome.runtime?.id)

  const follow = useRef(followSource)
  useEffect(() => { follow.current = followSource }, [followSource])

  useEffect(() => {
    if (!inExtension) return
    const receive = (message: unknown, sender: chrome.runtime.MessageSender) => {
      if (sender.tab?.id !== tab.current || !isRecord(message)) return
      if (message.type === 'SF_PICO_TURN' && current.current && message.snapshotId === current.current.snapshotId &&
          typeof message.delta === 'number' && Number.isInteger(message.delta) && Math.abs(message.delta) <= 24 && message.delta) {
        window.dispatchEvent(new CustomEvent('sf-pico-turn', {detail:message.delta}))
      }
      if ((follow.current || message.explicit === true) && message.type === MessageType.activeSectionChanged && message.snapshotId === current.current?.snapshotId) {
        setAtStart(message.atStart === true)
        const index = current.current?.passages.findIndex(p => p.id === message.sectionId) ?? -1
        if (index >= 0) setActive(index)
      }
    }
    chrome.runtime.onMessage.addListener(receive)
    return () => {
      task.current?.abort(); task.current = null
      chrome.runtime.onMessage.removeListener(receive)
      if (tab.current !== null) void chrome.tabs.sendMessage(tab.current, { type: MessageType.stopWatching }).catch(() => undefined)
    }
  }, [inExtension])

  function cancel() {
    task.current?.abort(); task.current = null; setBusy(false); setResponseStarted(false)
    setProgress({ phase: 'capturing' })
    clearPending(); setNotice('전송을 중단했습니다.')
  }

  function retainedInterventions(original:OriginalResult) {
    const interventions=originalInterventions(original)
    for(const r of researchResults.current.values()) {
      if(r.analysisId!==original.analysisId)continue
      interventions.sentences=interventions.sentences.filter(s=>!(s.sourceId===r.sourceId&&s.quote===r.quote))
      interventions.sentences.push({sourceId:r.sourceId,quote:r.quote,status:r.status==='uncertain'?'contested':r.status})
    }
    return interventions
  }
  async function applyResearch(research:ResearchResult) {
    const original=completed.current
    if(!original||original.analysisId!==research.analysisId||tab.current===null)return
    researchResults.current.set(JSON.stringify([research.sourceId,research.quote]),research)
    const interventions=retainedInterventions(original)
    await chrome.tabs.sendMessage(tab.current,{type:MessageType.updateInterventions,snapshotId:original.snapshotId,interventions}).catch(()=>setNotice('리서치 결과는 받았지만 원문 밑줄을 갱신하지 못했어요.'))
  }

  async function upload(baseUrl: string, mode: 'reader' | 'diagnostic' = 'reader', resume = false) {
    if (!inExtension) { setNotice('설치한 확장 프로그램에서 페이지를 보내 주세요.'); return }
    const saved = resume ? pending.current : null
    if (resume && (!saved || saved.baseUrl !== baseUrl || saved.mode !== mode || saved.scope !== settingsScope)) {
      clearPending(); setNotice('서버 또는 계정 설정이 바뀌었어요. 현재 설정으로 다시 분석해 주세요.'); return
    }
    clearPending()
    researchResults.current.clear();completed.current=null
    task.current?.abort()
    let receivedPreview: AnalysisProgress['preview']
    let receivedDraft: AnalysisProgress['draft']
    let keepPartial = false
    let snapshot: DocumentSnapshot | null = saved?.snapshot ?? null
    const controller = new AbortController()
    task.current = controller
    const valid = () => task.current === controller && !controller.signal.aborted
    setAnalysisServer(''); setStartedAt(Date.now()); setBusy(true); setResponseStarted(false); setNotice(''); setResult(null); setLivePreview(undefined); setCommentCollection(undefined); setAtStart(true); current.current = null; setActive(0)
    setProgress({ phase: 'capturing' })
    const timeout = window.setTimeout(() => { controller.abort(new Error('1분 안에 분석을 마치지 못했어요. 받은 내용은 그대로 보여드려요.')); if(task.current===controller)setBusy(false) }, 60_000)
    try {
      const url = new URL(baseUrl)
      if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.search || url.hash)
        throw new Error('서버 주소는 인증정보·쿼리 없이 http 또는 https 주소로 입력해 주세요.')
      const context: unknown = await chrome.runtime.sendMessage({ type: MessageType.getContext })
      if (!valid()) return
      if (!isRecord(context) || typeof context.tabId !== 'number') throw new Error('이 패널의 원문 탭을 찾지 못했습니다. 원문에서 확장을 다시 열어 주세요.')
      if (saved && saved.tabId !== context.tabId) throw new Error('원문 탭이 바뀌었어요. 현재 페이지를 다시 분석해 주세요.')
      tab.current = context.tabId
      if (!saved) {
        const captured: unknown = await chrome.tabs.sendMessage(tab.current, { type: MessageType.captureDocument })
        if (!valid()) return
        if (!isRecord(captured) || captured.ok !== true || !isDocumentSnapshot(captured.snapshot))
          throw new Error(isRecord(captured) && typeof captured.error === 'string' ? captured.error : '원문을 가져오지 못했습니다. 페이지를 새로고침해 주세요.')
        snapshot = captured.snapshot
        setCommentCollection(snapshot.commentCollection)
      }
      if (!snapshot) throw new Error('이어서 조회할 원문이 없어요.')
      const requestServer = mode === 'reader' ? articleServer(baseUrl, snapshot.url) : baseUrl
      setAnalysisServer(requestServer)
      setCommentCollection(snapshot.commentCollection)
      let previewRevision = -1
      let watching = false
      let previewSync = Promise.resolve()
      const receiveProgress = (p:AnalysisProgress) => {
        if (!valid()) return
        setProgress(p)
        if(p.draft?.text?.trim()) receivedDraft=p.draft
        if (hasResponseContent(p)) setResponseStarted(true)
        const preview=p.preview
        if (!preview?.passages || !preview.document || (preview.revision ?? 0)<=previewRevision) return
        previewRevision=preview.revision ?? 0
        receivedPreview=preview
        setLivePreview(preview)
        current.current={snapshotId:snapshot!.snapshotId,passages:preview.passages}
        // Serialize attachment before later mark updates and the final result. A
        // preview must be navigable while the remaining model calls are running.
        previewSync=previewSync.then(async()=>{
          if(!valid())return
          const update={snapshotId:snapshot!.snapshotId,interventions:previewInterventions(preview.passages!,preview.contextGuard),replyAnalysis:{blocks:[],perspectives:[],contextLinks:[],passageIds:preview.passages!.filter(p=>!p.id.startsWith('comment-')).map(p=>p.id),commentIds:preview.passages!.filter(p=>p.id.startsWith('comment-')).map(p=>p.id)}}
          const response:unknown=await chrome.tabs.sendMessage(tab.current!,watching
            ?{type:MessageType.updateInterventions,...update}
            :{type:MessageType.watchSections,targets:preview.passages,...update})
          if(valid()&&isRecord(response)&&response.ok===true)watching=true
        }).catch(()=>undefined)
      }
      const response = await (mode === 'reader' ? createOriginalAnalyzer : createDiagnosticAnalyzer)(requestServer.replace(/\/$/, ''))(snapshot, controller.signal, receiveProgress, saved?.jobId)
      if (!valid()) return
      const publish=(response:DiagnosticResult | ReaderResult | OriginalResult)=>{
      const reader = response.kind === 'original' ? originalReaderView(response) : null
      // Rendering a validated result must not depend on DOM highlight attachment.
      current.current = response; setResult(response); if(response.kind==='original')completed.current=response; setResponseStarted(response.kind !== 'diagnostic')
      void previewSync.then(() => {
        if (current.current !== response) return
        return chrome.tabs.sendMessage(tab.current!, {
        type: MessageType.watchSections, snapshotId: response.snapshotId,
        ...(response.kind==='original'?{interventions:retainedInterventions(response)}:{}),
        replyAnalysis: reader ? {
          blocks: reader.blocks.map(({id,summary})=>({id,summary: response.kind === 'original'
            ? response.readingUnits.flatMap(unit => unit.paragraphs.filter(p => p.sourceIds.includes(id)).map(p => p.text)).join('\n\n') || summary
            : summary})),
          perspectives: reader.perspectives,
          contextLinks: response.kind === 'original' ? (response.contextGuard?.cards || []).flatMap(c=>c.related.map(q=>({from:c.anchor.sourceId==='$title'?response.passages[0]?.id:c.anchor.sourceId,to:q.sourceId}))) : [],
          passageIds: response.passages.map(p=>p.id),
          commentIds: (reader.comments||[]).map(c=>c.id),
        } : null,
        targets: [
          ...response.passages,
          ...(reader ? reader.comments || [] : []),
          ...(reader ? (reader.images || []).map(({id,selector})=>({id,selector})) : []),
        ],
        })
      }).catch(()=>undefined)
      }
      publish(response)
      window.clearTimeout(timeout)
      if(response.kind==='original'){
        let latest=response,stalled=0
        while(valid()&&needsContinuation(latest)){
          setProgress({phase:'summarizing',continuation:'running'})
          try{
            // Prepared comments are an explicitly bounded set; never spin on newly added comments.
            if(requestServer===PREPARED_SERVER)break
            const next=await retryOriginal(requestServer,latest,controller.signal)
            if(!valid())return
            const delay=recoveryDelay(latest,next,stalled)
            stalled=delay?stalled+1:0;latest=next;publish(next)
            if(needsContinuation(next))await waitForContinuation(delay,controller.signal)
          }catch(error){
            if(!valid())return
            if(isRecord(error)&&[401,403,404,422].includes(Number(error.status)))throw error
            setProgress({phase:'summarizing',continuation:'waiting'})
            await waitForContinuation(Math.min(30000,2000*2**Math.min(stalled++,4)),controller.signal)
          }
        }
      }

    } catch (error) {
      keepPartial=task.current===controller && Boolean(completed.current || receivedPreview || receivedDraft?.text)
      if (task.current === controller) {
        setResponseStarted(keepPartial)
        if(keepPartial) setProgress({phase:'summarizing',draft:receivedDraft,preview:receivedPreview})
      }
      if (valid() && error instanceof AnalysisReadInterrupted && snapshot && tab.current !== null) {
        pending.current = { snapshot, jobId: error.analysisId, baseUrl, mode, tabId: tab.current, scope: settingsScope }
        setResumable(true)
      }
      if (task.current === controller) setNotice(controller.signal.aborted
        ? String(controller.signal.reason?.message ?? '전송을 중단했습니다.')
        : keepPartial ? '받은 내용은 아래에 남겨 뒀어요. 일부 분석과 원문 연결 확인은 완료되지 않았어요.' : error instanceof Error ? error.message : '서버에 연결하지 못했습니다.')
    } finally {
      window.clearTimeout(timeout)
      if (task.current === controller) { task.current = null; setBusy(false); if(!keepPartial) setProgress({ phase: 'capturing' }) }
    }
  }

  async function jump(index: number) {
    const data = current.current
    if (!data || tab.current === null || !data.passages[index]) return
    try {
      const response: unknown = await chrome.tabs.sendMessage(tab.current, {
        type: MessageType.scrollToSection, snapshotId: data.snapshotId, sectionId: data.passages[index].id,
      })
      if (current.current !== data) return
      if (!isRecord(response) || response.ok !== true) throw new Error('원문 위치를 찾지 못했습니다. 페이지를 다시 보내 주세요.')
      setActive(index); setAtStart(false)
    } catch (error) { setNotice(error instanceof Error ? error.message : '원문으로 이동하지 못했습니다.') }
  }
  async function jumpSource(id: string) {
    const data = current.current
    if (!data || tab.current === null) return
    const index = data.passages.findIndex(p => p.id === id)
    if (index >= 0) { await jump(index); return }
    try {
      const response: unknown = await chrome.tabs.sendMessage(tab.current, {type: MessageType.scrollToSection, snapshotId:data.snapshotId, sectionId:id})
      if (!isRecord(response) || response.ok !== true) throw new Error('이 댓글이나 이미지의 원문 위치를 찾지 못했어요. 페이지에서 다시 불러온 뒤 분석해 주세요.')
    } catch (error) { setNotice(error instanceof Error ? error.message : '원문으로 이동하지 못했어요.') }
  }
  return { analysisServer, prepared:analysisServer===PREPARED_SERVER, applyResearch, result, commentCollection, livePreview, atStart, busy, startedAt, responseStarted, notice, resumable, active, progress, upload, cancel, jump, jumpSource, inExtension }
}
