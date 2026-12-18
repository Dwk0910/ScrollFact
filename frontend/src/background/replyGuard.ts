import {readReplyStream} from '../replyGuard/stream'
import {articleServer} from '../shared/preparedArticle'
import { isRecord } from '../types'

const sessions = new Map<string,string>()
const jobs = new Map<string, AbortController>()
export function mountReplyGuardProxy() {
  chrome.runtime.onMessage.addListener((message: unknown, sender, respond) => {
    if (!isRecord(message) || !['replyGuard.review', 'replyGuard.cancel'].includes(String(message.type))) return
    if (sender.id !== chrome.runtime.id || sender.tab?.id === undefined || typeof message.id !== 'string' || message.id.length > 80) return
    const key = `${sender.tab.id}:${sender.frameId ?? 0}`
    if (message.type === 'replyGuard.cancel') {
      jobs.get(`${key}:${message.id}`)?.abort()
      return
    }
    if(!sessions.has(key))sessions.set(key,crypto.randomUUID())
    const jobKey = `${key}:${message.id}`
    for (const [id, job] of jobs) if (id.startsWith(`${key}:`)) { job.abort(); jobs.delete(id) }
    const controller = new AbortController()
    jobs.set(jobKey, controller)
    void (async () => {
      try {
        const stored = await chrome.storage.local.get('scrollfact.replyGuard.server')
        const base = stored['scrollfact.replyGuard.server']
        if (typeof base !== 'string') throw new Error('ScrollFact 분석 패널을 먼저 열어 주세요.')
        const url = new URL(base)
        if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.search || url.hash) throw new Error('서버 주소를 확인해 주세요.')
        const selected = articleServer(url.href.replace(/\/$/, ''), sender.tab?.url || '')
        const options: RequestInit = {
          method: 'POST', headers: { 'Content-Type': 'application/json', 'X-Reply-Session': sessions.get(key)! },
          body: JSON.stringify(message.input), cache: 'no-store',
          signal: AbortSignal.any([controller.signal, AbortSignal.timeout(23000)]),
        }
        let response = await fetch(`${selected}/v1/reader/reply-guard/stream`, options)
        // Unscripted drafts still receive a real review; no invented prepared verdict.
        if(response.status===422 && selected!==url.href.replace(/\/$/, '')) {
          await response.body?.cancel()
          response=await fetch(`${url.href.replace(/\/$/, '')}/v1/reader/reply-guard/stream`, options)
        }
        if(!response.ok){const error:unknown=await response.json();throw new Error(isRecord(error)&&typeof error.detail==='string'?error.detail:`답글 검토 연결 오류 (HTTP ${response.status})`)}
        const answer=await readReplyStream(response,controller.signal,event=>{
          if(!controller.signal.aborted)void chrome.tabs.sendMessage(sender.tab!.id!,{type:'replyGuard.progress',id:message.id,...event},{frameId:sender.frameId??0}).catch(()=>undefined)
        })
        respond({ ok: true, answer })
      } catch (e) { respond({ ok: false, detail: e instanceof Error ? e.message : '답글 검토 연결 실패' }) }
      finally { jobs.delete(jobKey) }
    })()
    return true
  })
}
