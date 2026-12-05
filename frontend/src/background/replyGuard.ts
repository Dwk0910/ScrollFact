import { isRecord } from '../types'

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
        const response = await fetch(`${url.href.replace(/\/$/, '')}/v1/reader/reply-guard`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(message.input), cache: 'no-store',
          signal: AbortSignal.any([controller.signal, AbortSignal.timeout(15000)]),
        })
        const answer: unknown = await response.json()
        if (!response.ok) throw new Error(isRecord(answer) && typeof answer.detail === 'string' ? answer.detail : `답글 검토 실패 (HTTP ${response.status})`)
        respond({ ok: true, answer })
      } catch (e) { respond({ ok: false, detail: e instanceof Error ? e.message : '답글 검토 연결 실패' }) }
      finally { jobs.delete(jobKey) }
    })()
    return true
  })
}
