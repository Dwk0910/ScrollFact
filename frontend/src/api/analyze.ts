import { analysisEvents } from './events.ts'
import {
  isAnalysisJob,
  isAnalysisResponse,
  type AnalyzeDocument,
  type AnalysisResponse,
  type DocumentSnapshot,
  type AnalysisProgress,
  type AnalysisJob,
  isRecord,
  MAX_HTML_BYTES,
  MAX_UPLOAD_BYTES,
} from '../types'

export function waitForPoll(ms: number, signal: AbortSignal): Promise<void> {
  return new Promise((resolve, reject) => {
    const abort = () => {
      clearTimeout(timer)
      reject(signal.reason ?? new DOMException('Aborted', 'AbortError'))
    }
    const timer = setTimeout(() => {
      signal.removeEventListener('abort', abort)
      resolve()
    }, ms)
    if (signal.aborted) abort()
    else signal.addEventListener('abort', abort, { once: true })
  })
}

async function readBody(response: Response): Promise<unknown> {
  const body: unknown = await response.json().catch(() => null)
  if (!response.ok) {
    throw new Error(
      isRecord(body) && typeof body.detail === 'string'
        ? body.detail
        : response.status === 413
          ? '이 페이지는 분석할 수 있는 크기를 초과했습니다.'
          : '분석 서버에 연결하지 못했습니다. 다시 시도해 주세요.',
    )
  }
  return body
}

async function readJob(response: Response): Promise<AnalysisJob> {
  const body = await readBody(response)
  if (!isAnalysisJob(body))
    throw new Error('분석 작업의 응답 형식이 올바르지 않습니다.')
  return body
}

export function createApiAnalyzer(baseUrl: string): AnalyzeDocument {
  return createJobRunner<AnalysisResponse>(baseUrl, 'analysis', isAnalysisResponse)
}

export function createDiagnosticAnalyzer(baseUrl: string) {
  return createJobRunner<DiagnosticResult>(baseUrl, 'diagnostic', isDiagnosticResult)
}

export interface DiagnosticResult {
  schemaVersion: '1.0'
  kind: 'diagnostic'
  analysisId: string
  snapshotId: string
  document: { url: string; title: string }
  htmlBytes: number
  passages: { id: string; selector: string; text: string }[]
  sources: { url: string; title: string; textCharacters: number; failure?: string }[]
}

function isDiagnosticResult(value: unknown): value is DiagnosticResult {
  return isRecord(value) && value.schemaVersion === '1.0' && value.kind === 'diagnostic'
    && typeof value.analysisId === 'string' && typeof value.snapshotId === 'string'
    && isRecord(value.document) && typeof value.document.url === 'string' && typeof value.document.title === 'string'
    && Number.isSafeInteger(value.htmlBytes) && Number(value.htmlBytes) > 0
    && Array.isArray(value.passages) && value.passages.every((p: unknown) => isRecord(p)
      && typeof p.id === 'string' && typeof p.selector === 'string' && typeof p.text === 'string')
    && Array.isArray(value.sources) && value.sources.every((s: unknown) => isRecord(s)
      && typeof s.url === 'string' && typeof s.title === 'string'
      && Number.isSafeInteger(s.textCharacters) && Number(s.textCharacters) >= 0
      && (s.failure === undefined || typeof s.failure === 'string'))
}

export class AnalysisReadInterrupted extends Error {
  readonly analysisId: string
  constructor(analysisId: string) {
    super('서버 작업 조회가 끊겼어요. 기존 분석 이어보기를 누르면 새 분석 없이 다시 확인해요.')
    this.name = 'AnalysisReadInterrupted'
    this.analysisId = analysisId
  }
}

function createJobRunner<T extends { analysisId: string; snapshotId: string; document: { url: string } }>(
  baseUrl: string,
  mode: 'analysis' | 'diagnostic' | 'reader' | 'original',
  validate: (value: unknown) => value is T,
): (snapshot: DocumentSnapshot, signal: AbortSignal, onProgress?: (progress: AnalysisProgress) => void, resumeJobId?: string) => Promise<T> {
  return async (snapshot, signal, onProgress, resumeJobId) => {
    if (!baseUrl.trim())
      throw new Error('분석 서버가 아직 연결되지 않았습니다.')
    const endpoint = `${baseUrl.replace(/\/$/, '')}/v1/analyses`
    let jobId: string | undefined = resumeJobId
    let terminal = false
    let streamAvailable: boolean
    let preview: AnalysisProgress['preview']
    let draft: AnalysisProgress['draft']
    const request = (url: string, init: RequestInit = {}) =>
      fetch(url, {
        ...init,
        signal: AbortSignal.any([signal, AbortSignal.timeout(60_000)]),
        cache: 'no-store',
      })
    // Read-only recovery never creates another paid generation job.
    const readRequest = async (url: string): Promise<Response> => {
      for (let attempt = 0; ; attempt++) {
        signal.throwIfAborted()
        try {
          const response = await request(url)
          if (![502, 503, 504].includes(response.status)) return response
          if (attempt >= 2) throw new AnalysisReadInterrupted(jobId!)
          await response.body?.cancel()
        } catch (error) {
          signal.throwIfAborted()
          if (!(error instanceof TypeError || (error instanceof DOMException && error.name === 'TimeoutError'))) throw error
          if (attempt >= 2) throw new AnalysisReadInterrupted(jobId!)
        }
        await waitForPoll(1000 * (attempt + 1), signal)
      }
    }

    try {
      signal.throwIfAborted()
      const html = new Blob([snapshot.html], { type: 'text/html;charset=utf-8' })
      let uploadedBytes: number | undefined
      let job: AnalysisJob
      if (resumeJobId) {
        onProgress?.({ phase: 'queued' })
        const resumed = await readRequest(`${endpoint}/${encodeURIComponent(resumeJobId)}`)
        streamAvailable = resumed.headers.get('X-ScrollFact-Events') === '1'
        job = await readJob(resumed)
        if (job.analysisId !== resumeJobId) throw new Error('다른 분석 작업이 도착했습니다.')
      } else {
        onProgress?.({ phase: 'compressing' })
        if (html.size > MAX_HTML_BYTES)
          throw new Error(
            '페이지 HTML이 20 MiB를 초과해 분석할 수 없습니다. 원문을 잘라 보내지는 않습니다.',
          )
        const compressed = await new Response(
          html.stream().pipeThrough(new CompressionStream('gzip'), { signal }),
        ).blob()
        signal.throwIfAborted()
        if (compressed.size > MAX_UPLOAD_BYTES)
          throw new Error('압축한 페이지가 5 MiB를 초과해 분석할 수 없습니다.')

        const payload = new FormData()
        payload.append(
          'metadata',
          new Blob(
            [
              JSON.stringify({
                snapshotId: snapshot.snapshotId,
                url: snapshot.url,
                title: snapshot.title,
                htmlBytes: html.size,
                encoding: 'gzip',
                mode,
              }),
            ],
            { type: 'application/json' },
          ),
          'metadata.json',
        )
        payload.append('document', compressed, 'document.html.gz')
        onProgress?.({
          phase: 'uploading',
          originalBytes: html.size,
          uploadedBytes: compressed.size,
        })
        const accepted = await request(endpoint, {
          method: 'POST',
          body: payload,
          headers: { 'Idempotency-Key': snapshot.snapshotId },
        })
        if (accepted.ok && accepted.status !== 202)
          throw new Error('서버가 비동기 분석 접수 형식을 지원하지 않습니다.')
        streamAvailable = accepted.headers.get('X-ScrollFact-Events') === '1'
        job = await readJob(accepted)
        uploadedBytes = compressed.size
      }
      if (job.snapshotId !== snapshot.snapshotId)
        throw new Error('다른 페이지의 분석 작업이 도착했습니다.')
      jobId = job.analysisId
      if (streamAvailable && mode === 'original' && !['completed','failed'].includes(job.status)) {
        const streamController = new AbortController()
        const streamSignal = AbortSignal.any([signal, streamController.signal])
        let idle = setTimeout(() => streamController.abort(), 25_000)
        try {
          const response = await fetch(`${endpoint}/${encodeURIComponent(jobId)}/events`, {signal: streamSignal, cache: 'no-store'})
          for await (const frame of analysisEvents(response, streamSignal, () => {
            clearTimeout(idle); idle = setTimeout(() => streamController.abort(), 25_000)
          })) {
            if (!isRecord(frame) || !isAnalysisJob(frame.job)) throw new Error('Invalid stream frame')
            if (frame.job.analysisId !== jobId || frame.job.snapshotId !== snapshot.snapshotId)
              throw new Error('Invalid stream identity')
            job = frame.job
            if (isReadingPreview(frame.preview)) { preview = frame.preview; draft = null }
            if ('draft' in frame) {
              if (frame.draft === null) draft = null
              else if (isRecord(frame.draft) && Number.isSafeInteger(frame.draft.revision) && Number(frame.draft.revision) > 0
                && typeof frame.draft.text === 'string' && frame.draft.text.length <= 1_000_000)
                draft = {revision: Number(frame.draft.revision), text: frame.draft.text}
              else throw new Error('Invalid draft frame')
            }
            if (job.status === 'completed' || job.status === 'failed') break
            onProgress?.({phase: job.phase, sources: job.sources, detail: job.progress, preview, draft, originalBytes: html.size, uploadedBytes})
          }
        } catch {
          draft = null // A disconnected provisional draft must not look like a validated result.
          signal.throwIfAborted()
          // Resume read-only polling of this same job; never create a second generation.
        } finally { clearTimeout(idle); streamController.abort() }
      }
      for (;;) {
        signal.throwIfAborted()
        if (job.snapshotId !== snapshot.snapshotId || job.analysisId !== jobId)
          throw new Error('다른 페이지의 분석 작업이 도착했습니다.')
        if (job.status === 'completed') {
          terminal = true
          const result = await readBody(
            await readRequest(`${endpoint}/${encodeURIComponent(jobId)}/result`),
          )
          if (!validate(result))
            throw new Error('분석 결과의 형식이 올바르지 않습니다.')
          if (
            result.analysisId !== jobId ||
            result.snapshotId !== snapshot.snapshotId ||
            result.document.url !== snapshot.url
          )
            throw new Error('다른 페이지의 분석 결과가 도착했습니다.')
          return result
        }
        if (job.status === 'failed') {
          terminal = true
          const guidance = job.failure ? {
            review_settings: '설정에서 AI 키와 모델을 확인해 주세요.',
            retry_later: '잠시 후 다시 분석해 주세요. 자동으로 새 작업을 시작하지 않아요.',
            retry_manually: '다시 분석 버튼으로 새 분석을 시작할 수 있어요.',
            review_input: '원문 페이지의 본문과 댓글이 제대로 표시되는지 확인해 주세요.',
            contact_support: '오류 내용과 번호를 보관해 문의해 주세요.',
          }[job.failure.action] : ''
          throw new Error([job.error, guidance].filter(Boolean).join('\n'))
        }
        onProgress?.({
          phase: job.phase,
          sources: job.sources,
          detail: job.progress,
          preview,
          draft,
          originalBytes: html.size,
          uploadedBytes,
        })
        await waitForPoll(2000, signal)
        job = await readJob(
          await readRequest(`${endpoint}/${encodeURIComponent(jobId)}`),
        )
      }
    } finally {
      // A lost read response is not a cancellation. Only an explicit abort cancels work.
      // Best effort, independent of the aborted polling request. Server TTL is the fallback.
      if (jobId && !terminal && signal.aborted) {
        void fetch(`${endpoint}/${encodeURIComponent(jobId)}`, {
          method: 'DELETE',
          keepalive: true,
          signal: AbortSignal.timeout(5000),
        }).catch(() => undefined)
      }
    }
  }
}

export type ReaderCheck = {
  quote: string
  status: 'supported' | 'contradicted' | 'contested' | 'needs_verification' | 'opinion'
  reason: string
  evidence: { url: string; quote: string }[]
}
export interface ReaderImage { id: string; selector: string; url: string; caption: string; included: boolean; failure?: string | null }
export interface ReaderResult {
  comments?: { id: string; selector: string; text: string }[]
  commentAreaDetected?: boolean
  images?: ReaderImage[]
  schemaVersion: '2.0'
  kind: 'reader'
  analysisId: string
  snapshotId: string
  document: { url: string; title: string }
  htmlBytes: number
  passages: { id: string; selector: string; text: string }[]
  blocks: { id: string; kind: 'body' | 'opinion'; title: string; summary: string; checks: ReaderCheck[] }[]
  perspectives: { label: string; entries: { blockId: string; quote: string; reason: string }[] }[]
  excludedBlocks: number
  model: string
  inputTokens: number
  outputTokens: number
}
export function isReaderResult(value: unknown): value is ReaderResult {
  if (!isRecord(value) || value.schemaVersion !== '2.0' || value.kind !== 'reader'
    || typeof value.analysisId !== 'string' || typeof value.snapshotId !== 'string'
    || !isRecord(value.document) || typeof value.document.url !== 'string' || typeof value.document.title !== 'string'
    || !Number.isSafeInteger(value.htmlBytes) || !Number.isSafeInteger(value.excludedBlocks)
    || !Number.isSafeInteger(value.inputTokens) || !Number.isSafeInteger(value.outputTokens) || typeof value.model !== 'string'
    || !Array.isArray(value.passages) || !Array.isArray(value.blocks) || !Array.isArray(value.perspectives)) return false
  const passages = new Map<string, string>()
  if (value.comments !== undefined && !Array.isArray(value.comments)) return false
  if (value.commentAreaDetected !== undefined && typeof value.commentAreaDetected !== 'boolean') return false
  if (value.images !== undefined && !Array.isArray(value.images)) return false
  const imagePassages: { id: string; selector: string; text: string }[] = []
  for (const image of (value.images || []) as unknown[]) {
    if (!isRecord(image) || typeof image.id !== 'string' || typeof image.selector !== 'string' || typeof image.caption !== 'string'
      || typeof image.url !== 'string' || typeof image.included !== 'boolean' || (image.failure != null && typeof image.failure !== 'string')) return false
    try { if (!['http:', 'https:'].includes(new URL(image.url).protocol)) return false } catch { return false }
    imagePassages.push({id:image.id,selector:image.selector,text:image.caption})
  }
  for (const p of [...value.passages, ...((value.comments || []) as unknown[]), ...imagePassages]) {
    if (!isRecord(p) || typeof p.id !== 'string' || passages.has(p.id) || typeof p.selector !== 'string' || typeof p.text !== 'string') return false
    passages.set(p.id, p.text)
  }
  const ids = new Set<string>()
  for (const b of value.blocks) {
    if (!isRecord(b) || typeof b.id !== 'string' || !passages.has(b.id) || ids.has(b.id)
      || !['body', 'opinion'].includes(String(b.kind)) || typeof b.title !== 'string' || typeof b.summary !== 'string' || !Array.isArray(b.checks)) return false
    ids.add(b.id)
    for (const c of b.checks) {
      if (!isRecord(c) || typeof c.quote !== 'string' || !c.quote || !passages.get(b.id)!.includes(c.quote)
        || !['supported', 'contradicted', 'contested', 'needs_verification', 'opinion'].includes(String(c.status))
        || typeof c.reason !== 'string' || !Array.isArray(c.evidence)) return false
      for (const e of c.evidence) {
        if (!isRecord(e) || typeof e.url !== 'string' || typeof e.quote !== 'string') return false
        try { if (!['http:', 'https:'].includes(new URL(e.url).protocol)) return false } catch { return false }
      }
    }
  }
  return ids.size === passages.size && value.perspectives.every(p => isRecord(p) && typeof p.label === 'string'
    && Array.isArray(p.entries) && p.entries.length > 0 && p.entries.every((e: unknown) => isRecord(e)
      && typeof e.blockId === 'string' && passages.has(e.blockId) && !imagePassages.some(image => image.id === e.blockId) && typeof e.quote === 'string'
      && Boolean(e.quote) && passages.get(e.blockId)!.includes(e.quote) && typeof e.reason === 'string'))
}
export function createReaderAnalyzer(baseUrl: string) {
  return createJobRunner<ReaderResult>(baseUrl, 'reader', isReaderResult)
}


export type ContextQuote = { sourceId: string; quote: string }
export type ContextCard = { id: string; kind: 'condition'|'scope'|'attribution'|'uncertainty'|'statistic'|'contradiction'; heading: string; anchor: ContextQuote; related: ContextQuote[]; explanation: string; boundary: string }
export type ContextReport = { status: 'completed'|'partial'|'not_analyzed'; cards: ContextCard[]; rejected: number }
export function validContextGuard(value: unknown, passages: {id:string;text:string}[], title:string): value is ContextReport {
  if (!isRecord(value) || !['completed','partial','not_analyzed'].includes(String(value.status)) || !Array.isArray(value.cards)
    || value.cards.length>24 || !Number.isSafeInteger(value.rejected) || Number(value.rejected)<0) return false
  const sources=new Map(passages.map(p=>[p.id,p.text])); sources.set('$title',title)
  const quote=(q:unknown):q is ContextQuote=>isRecord(q)&&typeof q.sourceId==='string'&&typeof q.quote==='string'&&!!q.quote.trim()&&q.quote.length<=1200&&!!sources.get(q.sourceId)?.includes(q.quote)
  const ids=new Set<string>()
  return value.cards.every(c=>{
    if(!isRecord(c)||typeof c.id!=='string'||ids.has(c.id)||!['condition','scope','attribution','uncertainty','statistic','contradiction'].includes(String(c.kind))
      ||!(['heading','explanation','boundary'] as const).every(k=>typeof c[k]==='string'&&!!c[k].trim()&&c[k].length<=700)
      ||!quote(c.anchor)||!Array.isArray(c.related)||!c.related.length||c.related.length>6||!c.related.every(quote))return false
    ids.add(c.id);return true
  }) && (value.status!=='not_analyzed'||value.cards.length===0)
}

export interface OriginalResult extends Omit<ReaderResult, 'kind' | 'schemaVersion' | 'blocks' | 'model' | 'excludedBlocks'> {
  kind: 'original'
  contextGuard?: ContextReport
  schemaVersion: '1.0'
  comments: NonNullable<ReaderResult['comments']>
  images: ReaderImage[]
  sourceBlocks: ReaderResult['blocks']
  readingUnits: { id: string; sourceIds: string[]; title: string; paragraphs: { sourceIds: string[]; text: string }[] }[]
  opinionStatus: 'no_comments' | 'analyzed'
  verificationStatus: 'not_requested'
  commentInterpretations: { blockId: string; target: string; position: string; reason: string; qualification: string }[]
  stages: { stage: 'body' | 'sources' | 'opinions'; model: string; inputTokens: number; outputTokens: number }[]
}

// View compatibility only: source summaries remain source inspections, never narrative.
export function originalReaderView(result: OriginalResult): ReaderResult {
  return { ...result, kind: 'reader', schemaVersion: '2.0', blocks: result.sourceBlocks,
    model: [...new Set(result.stages.map(s => s.model))].join(' · '), excludedBlocks: 0 }
}

export function isOriginalResult(value: unknown): value is OriginalResult {
  if (!isRecord(value) || value.kind !== 'original' || value.schemaVersion !== '1.0'
    || value.verificationStatus !== 'not_requested' || !Array.isArray(value.comments)
    || !Array.isArray(value.images) || !Array.isArray(value.sourceBlocks)
    || !Array.isArray(value.readingUnits) || !Array.isArray(value.commentInterpretations)
    || !Array.isArray(value.stages) || !value.stages.every(s => isRecord(s)
      && ['body','sources','opinions'].includes(String(s.stage)) && typeof s.model === 'string'
      && Number.isSafeInteger(s.inputTokens) && Number(s.inputTokens) >= 0
      && Number.isSafeInteger(s.outputTokens) && Number(s.outputTokens) >= 0)) return false
  if (!isReaderResult({ ...value, kind: 'reader', schemaVersion: '2.0', blocks: value.sourceBlocks, model: '', excludedBlocks: 0 })) return false
  const data = value as unknown as OriginalResult
  if (data.contextGuard !== undefined && !validContextGuard(data.contextGuard,data.passages,data.document.title)) return false
  const body = new Set(data.passages.map(p => p.id)), covered = new Set<string>(), units = new Set<string>()
  for (const unit of data.readingUnits) {
    if (!isRecord(unit) || typeof unit.id !== 'string' || units.has(unit.id) || typeof unit.title !== 'string'
      || !Array.isArray(unit.sourceIds) || !unit.sourceIds.length || !Array.isArray(unit.paragraphs) || !unit.paragraphs.length) return false
    units.add(unit.id)
    for (const id of unit.sourceIds) {
      if (!body.has(id) || covered.has(id)) return false
      covered.add(id)
    }
    const explained = new Set<string>()
    for (const p of unit.paragraphs) {
      if (!isRecord(p) || typeof p.text !== 'string' || !p.text.trim() || !Array.isArray(p.sourceIds)
        || !p.sourceIds.length || !p.sourceIds.every(id => unit.sourceIds.includes(id))) return false
      p.sourceIds.forEach(id => explained.add(id))
    }
    if (unit.sourceIds.some(id => !explained.has(id))) return false
  }
  if (covered.size !== body.size) return false
  const comments = new Set(data.comments.map(c => c.id)), assigned = new Set<string>()
  for (const group of data.perspectives) for (const entry of group.entries) {
    if (!comments.has(entry.blockId) || assigned.has(entry.blockId)) return false
    assigned.add(entry.blockId)
  }
  const interpreted = new Set<string>()
  for (const c of data.commentInterpretations) {
    if (!isRecord(c) || !comments.has(c.blockId) || interpreted.has(c.blockId)
      || !(['target','position','reason','qualification'] as const).every(k => typeof c[k] === 'string')) return false
    interpreted.add(c.blockId)
  }
  return assigned.size === comments.size && interpreted.size === comments.size
    && data.opinionStatus === (comments.size ? 'analyzed' : 'no_comments')
    && data.sourceBlocks.every(b => b.checks.every(c => ['needs_verification','opinion'].includes(c.status) && c.evidence.length === 0))
}
export function createOriginalAnalyzer(baseUrl: string) {
  return createJobRunner<OriginalResult>(baseUrl, 'original', isOriginalResult)
}

function isReadingPreview(value: unknown): value is NonNullable<AnalysisProgress['preview']> {
  return isRecord(value) && Array.isArray(value.readingUnits) && value.readingUnits.length <= 200
    && value.readingUnits.every(unit => isRecord(unit) && typeof unit.id === 'string'
      && typeof unit.title === 'string' && Array.isArray(unit.paragraphs) && unit.paragraphs.length <= 200
      && unit.paragraphs.every(p => isRecord(p) && typeof p.text === 'string' && p.text.length <= 200_000))
}
