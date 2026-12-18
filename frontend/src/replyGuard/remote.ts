import { checkedPatches } from './patches.ts'
import { checked, type reviewDraft } from './suggest.ts'

/** Production path: no local-model or fixed-example fallback. */
const reviewOnce: typeof reviewDraft = async (draft, context, signal, style = 0, previous = [], userRequest = '', onProgress) => {
  signal.throwIfAborted()
  if (context.incomplete) throw new Error('연결된 조건의 원문을 모두 읽지 못했어요. 페이지를 다시 분석해 주세요.')
  if (context.origin !== 'ScrollFact' || !context.sources.length) return null
  const id = crypto.randomUUID()
  const digest=async(value:string)=>Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(value)))).map(n=>n.toString(16).padStart(2,'0')).join('')
  const draftVersion=await digest(draft),sourceVersion=await digest(JSON.stringify(context.sources))
  signal.throwIfAborted()
  const abort = () => { void chrome.runtime.sendMessage({ type: 'replyGuard.cancel', id }).catch(() => {}) }
  let latestAttempt=0
  const receive=(message:unknown,sender:chrome.runtime.MessageSender)=>{
    if(signal.aborted||sender.id!==chrome.runtime.id||!message||typeof message!=='object')return
    const value=message as Record<string,unknown>
    if(value.type!=='replyGuard.progress'||value.id!==id||!value.data||typeof value.data!=='object')return
    const data=value.data as Record<string,unknown>
    const attempt=Number(data.attempt)||0
    if(attempt<latestAttempt)return
    latestAttempt=attempt
    if(value.event==='draft'&&typeof data.text==='string')onProgress?.({stage:'draft',text:data.text,attempt:Number(data.attempt)})
    else if(value.event==='status')onProgress?.({stage:data.stage==='fallback'?'fallback':'reviewing',attempt:Number(data.attempt)})
  }
  chrome.runtime.onMessage?.addListener(receive)
  signal.addEventListener('abort', abort, { once: true })
  try {
    const response = await chrome.runtime.sendMessage({ type: 'replyGuard.review', id,
      input: { requestId:id, draftVersion, sourceVersion, draft, sources: context.sources, style, previous, userRequest, deletionOnly: false } })
    signal.throwIfAborted()
    if (!response?.ok) throw new Error(response?.detail || '답글 검토를 완료하지 못했어요.')
    const raw: unknown = response.answer
    const source = raw && typeof raw==='object' && 'provider' in raw && raw.provider==='Prepared demo' ? 'ScrollFact' : raw && typeof raw==='object' && 'provider' in raw && raw.provider==='NVIDIA' ? 'NVIDIA AI' : 'Groq AI'
    if(raw&&typeof raw==='object'&&'schemaVersion' in raw){
      const v=raw as Record<string,unknown>
      if(v.requestId!==id||v.draftVersion!==draftVersion||v.sourceVersion!==sourceVersion)throw new Error('이전 초안의 검토 결과라 적용하지 않았어요.')
      const checked=checkedPatches(v,draft,context,style>0||!!userRequest.trim(),source)
      return checked
    }
    if (raw && typeof raw === 'object' && 'needed' in raw && raw.needed === false) {
      const reason='reason' in raw&&typeof raw.reason==='string'&&raw.reason.trim()?raw.reason:'이번 검토에서 제안할 수정이 없어요. 구체적인 이유는 전달되지 않았어요.'
      return {clear:true,reason,source:'basis' in raw?'원문 대조':source,...('basis' in raw && /withheld|no_reason/.test(String(raw.basis))?{reviewOnly:true}:{})}
    }
    if(!userRequest.trim())throw new Error('수정 구간을 확인하지 못했어요. 원문은 유지했어요.')
    const result = checked(raw, draft, context,style>0||!!userRequest.trim())
    return result ? { ...result, source } : null
  } finally { signal.removeEventListener('abort', abort);chrome.runtime.onMessage?.removeListener(receive) }
}

/** Retry an interrupted review automatically, retaining the caller's single deadline. */
export const reviewRemote: typeof reviewDraft = async (...args) => {
  let result=await reviewOnce(...args)
  if(result && typeof result==='object' && 'clear' in result && result.retryable){
    args[2].throwIfAborted()
    args[6]?.({stage:'fallback'})
    result=await reviewOnce(...args)
  }
  return result
}
