import { useEffect, useRef, useState } from 'react'
import { isRecord } from '../types'
import { profileRequest } from './profile'

type Limits = { model: string; rpm: number; tpm: number; userConfigured: boolean }
function parse(value: unknown): Limits {
  if (!isRecord(value) || typeof value.model !== 'string' || !Number.isSafeInteger(value.rpm) || !Number.isSafeInteger(value.tpm) || typeof value.userConfigured !== 'boolean') throw new Error('호출 한도 응답을 확인하지 못했어요.')
  return value as Limits
}
export default function GeminiLimits({ server, profileId, disabled }: { server: string; profileId: string; disabled: boolean }) {
  const [limits, setLimits] = useState<Limits | null>(null)
  const [rpm, setRpm] = useState('')
  const [tpm, setTpm] = useState('')
  const [pending, setPending] = useState(false)
  const [message, setMessage] = useState('')
  const task = useRef<AbortController | null>(null)
  function apply(value: unknown) { const data = parse(value); setLimits(data); setRpm(String(data.rpm)); setTpm(String(data.tpm)) }
  useEffect(() => {
    const controller = new AbortController(); task.current = controller
    profileRequest(server, 'gemini-limits', undefined, controller.signal).then(data => { if (!controller.signal.aborted) apply(data) }).catch(e => { if (!controller.signal.aborted) setMessage(e instanceof Error ? e.message : '한도를 불러오지 못했어요.') })
    return () => { controller.abort(); task.current?.abort() }
  }, [server, profileId])
  async function save() {
    if (!limits) return
    const requests = Number(rpm), tokens = Number(tpm)
    if (!Number.isSafeInteger(requests) || requests < 1 || requests > 1000000 || !Number.isSafeInteger(tokens) || tokens < 1 || tokens > 1000000000) { setMessage('RPM·TPM에 양의 정수 한도를 입력해 주세요.'); return }
    task.current?.abort(); const controller = new AbortController(); task.current = controller; setPending(true); setMessage('')
    try {
      const data = await profileRequest(server, 'gemini-limits', { profileId, model: limits.model, rpm: requests, tpm: tokens }, controller.signal)
      if (!controller.signal.aborted) { apply(data); setMessage('저장했어요. 재시작 없이 적용되며, 최근 사용량과 대기 제한은 유지돼요.') }
    } catch (e) { if (!controller.signal.aborted) setMessage(e instanceof Error ? e.message : '한도를 저장하지 못했어요.') }
    finally { if (!controller.signal.aborted) setPending(false) }
  }
  return <>
    <p className="settings-footnote">Google AI Studio에서 현재 프로젝트·모델의 한도를 확인해 입력해 주세요. 다른 앱도 같은 프로젝트를 사용한다면 그 사용량을 고려해 더 낮게 설정해 주세요.</p>
    <a className="settings-action-row" href="https://aistudio.google.com/rate-limit" target="_blank" rel="noreferrer">Google AI Studio 한도 확인 ↗</a>
    {limits && <><p className="settings-section-label">{limits.model}</p><p className="settings-footnote">{limits.userConfigured ? '직접 입력한 서버 한도예요. Google에서 자동 조회한 값은 아니에요.' : '현재 보수적인 기본값이에요. 계정의 실제 한도와 다를 수 있어요.'}</p>
      <div className="settings-group ai-form">
        <label htmlFor="gemini-rpm">분당 요청 한도 · RPM</label><input id="gemini-rpm" type="number" min="1" max="1000000" step="1" value={rpm} disabled={disabled || pending} onChange={e => setRpm(e.target.value)} />
        <label htmlFor="gemini-tpm">분당 입력 토큰 한도 · TPM</label><input id="gemini-tpm" type="number" min="1" max="1000000000" step="1" value={tpm} disabled={disabled || pending} onChange={e => setTpm(e.target.value)} />
        <button disabled={disabled || pending} onClick={() => void save()}>{pending ? '저장 중…' : '확인한 한도 적용'}</button>
      </div><p className="settings-footnote">현재 서버에서 같은 모델을 사용하는 모든 계정에 적용돼요. 재시도도 요청 수에 포함되며 서버를 재시작해도 설정은 유지돼요.</p></>}
    <p className="settings-footnote" role="status">{message}</p>
  </>
}
