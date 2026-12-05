/** Copyable browser/extension reference client. No API keys are persisted here.
 * DTO typings are not full runtime schema validation. Use this through the extension
 * background worker where cross-origin fetch is permitted, not arbitrary page JS.
 */
import type { Metadata, UploadMode, JobView, Result, ProblemDetail, ReaderStatus,
  ProfileStatus, PreferencesInput, ModelListInput, ModelItem, ConfigurationInput,
  GeminiLimits, GeminiLimitsInput, ReplyGuardInput, ReplyGuardResult } from './current-api.js'

export class HttpProblem extends Error {
  constructor(readonly status: number, readonly problem: ProblemDetail, readonly retryAfter: string | null) {
    super(problem.detail || `HTTP ${status}`)
    this.name = 'HttpProblem'
  }
}
export class AnalysisFailed extends Error {
  constructor(readonly job: JobView) { super(job.error || '분석에 실패했습니다.'); this.name = 'AnalysisFailed' }
}

export async function prepareUpload(snapshot: { snapshotId: string; url: string; title: string; html: string }, mode: UploadMode = 'original') {
  const bytes = new TextEncoder().encode(snapshot.html)
  if (!bytes.length || bytes.length > 20 * 1024 * 1024) throw new Error('원문 크기 범위를 확인하세요.')
  const compressed = await new Response(new Blob([bytes]).stream().pipeThrough(new CompressionStream('gzip'))).blob()
  if (compressed.size > 5 * 1024 * 1024) throw new Error('압축 파일이 5 MiB를 초과합니다.')
  const metadata: Metadata = { snapshotId: snapshot.snapshotId, url: snapshot.url, title: snapshot.title,
    htmlBytes: bytes.length, encoding: 'gzip', mode }
  // Keep the same prepared capture/UUID for a transport retry. Do not recapture first.
  const form = new FormData()
  form.append('metadata', new Blob([JSON.stringify(metadata)], { type: 'application/json' }), 'metadata.json')
  form.append('document', compressed, 'document.html.gz')
  return { metadata, form }
}

function wait(ms: number, signal?: AbortSignal): Promise<void> {
  signal?.throwIfAborted()
  return new Promise((resolve, reject) => {
    const onAbort = () => { clearTimeout(timer); signal?.removeEventListener('abort', onAbort); reject(signal?.reason) }
    const timer = setTimeout(() => { signal?.removeEventListener('abort', onAbort); resolve() }, ms)
    signal?.addEventListener('abort', onAbort, { once: true })
  })
}

export function createScrollFactClient(baseUrl = 'http://127.0.0.1:8080', transport: typeof fetch = fetch) {
  const base = new URL(baseUrl)
  if (!['http:', 'https:'].includes(base.protocol) || base.username || base.password || base.search || base.hash)
    throw new Error('유효한 서버 주소를 입력하세요.')
  const root = base.href.replace(/\/$/, '')
  const pathId = (id: string) => encodeURIComponent(id)
  async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
    const response = await transport(root + path, { cache: 'no-store', ...init })
    if (!response.ok) {
      let problem: ProblemDetail = { status: response.status }
      try { problem = { ...problem, ...await response.json(), status: response.status } } catch { /* non-JSON failures */ }
      throw new HttpProblem(response.status, problem, response.headers.get('Retry-After'))
    }
    if (response.status === 204) return undefined as T
    return await response.json() as T
  }
  function post<T>(path: string, body: unknown, signal?: AbortSignal) {
    return request<T>(path, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body), signal })
  }
  const client = {
    status: (signal?: AbortSignal) => request<ReaderStatus>('/v1/reader/status', { signal }),
    profile: (signal?: AbortSignal) => request<ProfileStatus>('/v1/reader/profile', { signal }),
    login: (id: string, signal?: AbortSignal) => post<ProfileStatus>('/v1/reader/profile/login', { id }, signal),
    logout: (signal?: AbortSignal) => post<void>('/v1/reader/profile/logout', {}, signal),
    preferences: (input: PreferencesInput, signal?: AbortSignal) => post<ProfileStatus>('/v1/reader/profile/preferences', input, signal),
    forgetKey: (id: string, signal?: AbortSignal) => post<void>('/v1/reader/profile/forget-key', { id }, signal),
    models: (input: ModelListInput, signal?: AbortSignal) => post<ModelItem[]>('/v1/reader/models', input, signal),
    configure: (input: ConfigurationInput, signal?: AbortSignal) => post<ReaderStatus>('/v1/reader/configuration', input, signal),
    limits: (signal?: AbortSignal) => request<GeminiLimits>('/v1/reader/gemini-limits', { signal }),
    saveLimits: (input: GeminiLimitsInput, signal?: AbortSignal) => post<GeminiLimits>('/v1/reader/gemini-limits', input, signal),
    async create(upload: Awaited<ReturnType<typeof prepareUpload>>, signal?: AbortSignal): Promise<JobView> {
      const job = await request<JobView>('/v1/analyses', {
        method: 'POST', headers: { 'Idempotency-Key': upload.metadata.snapshotId }, body: upload.form, signal })
      if (!job.analysisId || job.snapshotId !== upload.metadata.snapshotId) throw new Error('다른 캡처의 작업 응답입니다.')
      return job
    },
    job: (id: string, signal?: AbortSignal) => request<JobView>(`/v1/analyses/${pathId(id)}`, { signal }),
    result: (id: string, signal?: AbortSignal) => request<Result>(`/v1/analyses/${pathId(id)}/result`, { signal }),
    delete: (id: string, signal?: AbortSignal) => request<void>(`/v1/analyses/${pathId(id)}`, { method: 'DELETE', signal }),
    replyGuard: (input: ReplyGuardInput, signal?: AbortSignal) => post<ReplyGuardResult>('/v1/reader/reply-guard', input, signal),
    async waitForResult(id: string, options: { signal?: AbortSignal; onProgress?: (job: JobView) => void; timeoutMs?: number } = {}): Promise<Result> {
      const deadline = Date.now() + (options.timeoutMs ?? 660_000)
      while (Date.now() < deadline) {
        const job = await client.job(id, options.signal)
        if (job.analysisId !== id) throw new Error('다른 분석 작업의 상태 응답입니다.')
        options.onProgress?.(job)
        if (job.status === 'failed') throw new AnalysisFailed(job)
        if (job.status === 'completed') {
          const result = await client.result(id, options.signal)
          if (result.analysisId !== id || result.snapshotId !== job.snapshotId) throw new Error('다른 캡처의 분석 결과입니다.')
          return result
        }
        if (job.status !== 'queued' && job.status !== 'running') throw new Error('지원하지 않는 작업 상태입니다.')
        await wait(2000, options.signal)
      }
      // Stopping polling is NOT server cancellation. Explicitly call delete if requested.
      throw new Error('상태 확인 시간이 지났습니다. 서버 작업 상태를 다시 확인하세요.')
    },
  }
  return client
}
