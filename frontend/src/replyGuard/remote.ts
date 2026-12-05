import { checked, type reviewDraft } from './suggest.ts'

/** Production path: no local-model or fixed-example fallback. */
export const reviewRemote: typeof reviewDraft = async (draft, context, signal, style = 0, previous = []) => {
  signal.throwIfAborted()
  if (context.origin !== 'ScrollFact' || !context.sources.length) return null
  const id = crypto.randomUUID()
  const abort = () => { void chrome.runtime.sendMessage({ type: 'replyGuard.cancel', id }).catch(() => {}) }
  signal.addEventListener('abort', abort, { once: true })
  try {
    const response = await chrome.runtime.sendMessage({ type: 'replyGuard.review', id,
      input: { draft, sources: context.sources, style, previous } })
    signal.throwIfAborted()
    if (!response?.ok) throw new Error(response?.detail || '답글 검토를 완료하지 못했어요.')
    const raw: unknown = response.answer
    if (raw && typeof raw === 'object' && 'needed' in raw && raw.needed === false) return 'clear'
    const result = checked(raw, draft, context)
    return result ? { ...result, source: 'Groq AI' } : null
  } finally { signal.removeEventListener('abort', abort) }
}
