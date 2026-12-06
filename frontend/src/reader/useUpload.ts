import { useEffect, useRef, useState } from 'react'
import { AnalysisReadInterrupted, createDiagnosticAnalyzer, createOriginalAnalyzer, originalReaderView, type OriginalResult, type ReaderResult, type DiagnosticResult } from '../api/analyze'
import { isDocumentSnapshot, isRecord, MessageType, type AnalysisProgress, type DocumentSnapshot } from '../types'

export function useUpload(followSource = true, settingsScope = '') {
  const pending = useRef<{ snapshot: DocumentSnapshot; jobId: string; baseUrl: string; mode: 'reader' | 'diagnostic'; tabId: number; scope: string } | null>(null)
  const [resumable, setResumable] = useState(false)
  function clearPending() { pending.current = null; setResumable(false) }
  const tab = useRef<number | null>(null)
  const task = useRef<AbortController | null>(null)
  const current = useRef<DiagnosticResult | ReaderResult | OriginalResult | null>(null)
  const [result, setResult] = useState<DiagnosticResult | ReaderResult | OriginalResult | null>(null)
  const [busy, setBusy] = useState(false)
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
      if (message.type === MessageType.documentChanged) {
        task.current?.abort(); task.current = null
        clearPending(); current.current = null; setResult(null); setBusy(false)
        setNotice('원문이 변경되었습니다. 현재 페이지를 다시 보내 주세요.')
      }
      if ((follow.current || message.explicit === true) && message.type === MessageType.activeSectionChanged && message.snapshotId === current.current?.snapshotId) {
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
    task.current?.abort(); task.current = null; setBusy(false)
    clearPending(); setNotice('전송을 중단했습니다.')
  }

  async function upload(baseUrl: string, mode: 'reader' | 'diagnostic' = 'reader', resume = false) {
    if (!inExtension) { setNotice('설치한 확장 프로그램에서 페이지를 보내 주세요.'); return }
    const saved = resume ? pending.current : null
    if (resume && (!saved || saved.baseUrl !== baseUrl || saved.mode !== mode || saved.scope !== settingsScope)) {
      clearPending(); setNotice('서버 또는 계정 설정이 바뀌었어요. 현재 설정으로 다시 분석해 주세요.'); return
    }
    clearPending()
    task.current?.abort()
    let snapshot: DocumentSnapshot | null = saved?.snapshot ?? null
    const controller = new AbortController()
    task.current = controller
    const valid = () => task.current === controller && !controller.signal.aborted
    setBusy(true); setNotice(''); setResult(null); current.current = null; setActive(0)
    setProgress({ phase: 'capturing' })
    const timeout = window.setTimeout(() => controller.abort(new Error('서버 처리 시간이 10분을 넘었습니다. 다시 시도해 주세요.')), 600_000)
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
      }
      if (!snapshot) throw new Error('이어서 조회할 원문이 없어요.')
      const response = await (mode === 'reader' ? createOriginalAnalyzer : createDiagnosticAnalyzer)(url.href.replace(/\/$/, ''))(snapshot, controller.signal, p => { if (valid()) setProgress(p) }, saved?.jobId)
      if (!valid()) return
      const reader = response.kind === 'original' ? originalReaderView(response) : null
      const watched: unknown = await chrome.tabs.sendMessage(tab.current, {
        type: MessageType.watchSections, snapshotId: response.snapshotId,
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
      if (!valid()) return
      if (!isRecord(watched) || watched.ok !== true) throw new Error('전송 중 원문이 변경되었습니다. 다시 보내 주세요.')
      if (Array.isArray(watched.unmatchedIds) && watched.unmatchedIds.length)
        setNotice(`${watched.unmatchedIds.length}개 항목은 원문과 연결되지 않았습니다. 원문 변경 여부를 확인해 주세요.`)
      current.current = response; setResult(response)
    } catch (error) {
      if (valid() && error instanceof AnalysisReadInterrupted && snapshot && tab.current !== null) {
        pending.current = { snapshot, jobId: error.analysisId, baseUrl, mode, tabId: tab.current, scope: settingsScope }
        setResumable(true)
      }
      if (task.current === controller) setNotice(controller.signal.aborted
        ? String(controller.signal.reason?.message ?? '전송을 중단했습니다.')
        : error instanceof Error ? error.message : '서버에 연결하지 못했습니다.')
    } finally {
      window.clearTimeout(timeout)
      if (task.current === controller) { task.current = null; setBusy(false) }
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
      setActive(index)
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
  return { result, busy, notice, resumable, active, progress, upload, cancel, jump, jumpSource, inExtension }
}
