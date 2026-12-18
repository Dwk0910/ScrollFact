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
    let contextDraft: AnalysisProgress['contextDraft']
    let contextRevision = 0
    let closedContextRevision = 0
    let latestProgress: AnalysisProgress | undefined
    const reportProgress = (progress: AnalysisProgress) => {
      latestProgress = progress
      onProgress?.(progress)
    }
    const clearDrafts = () => {
      const hadDraft = Boolean(draft || contextDraft || latestProgress?.draft || latestProgress?.contextDraft)
      draft = null
      contextDraft = null
      closedContextRevision = contextRevision
      if (hadDraft && latestProgress) reportProgress({ ...latestProgress, preview, draft: null, contextDraft: null })
    }
    const request = (url: string, init: RequestInit = {}, timeout = 10_000) =>
      fetch(url, {
        ...init,
        signal: AbortSignal.any([signal, AbortSignal.timeout(timeout)]),
        cache: 'no-store',
      })
    // Server deduplication uses snapshotId + digest, including a lost acceptance.
    // Retries must reuse this exact compressed payload and Idempotency-Key.
    const acceptUpload = async (payload: FormData, progress: AnalysisProgress) => {
      for (let attempt = 0; ; attempt++) {
        signal.throwIfAborted()
        try {
          const response = await request(endpoint, {
            method: 'POST', body: payload,
            headers: { 'Idempotency-Key': snapshot.snapshotId },
          }, 8000)
          if ([502, 503, 504].includes(response.status) && attempt < 2) {
            const body: unknown = await response.clone().json().catch(() => null)
            if (isRecord(body) && ['reader_unconfigured','evaluator_unconfigured'].includes(String(body.code)))
              return { response, job: await readJob(response) }
            await response.body?.cancel()
          } else {
            if (response.ok && response.status !== 202)
              throw new Error('서버가 비동기 분석 접수 형식을 지원하지 않습니다.')
            return { response, job: await readJob(response) }
          }
        } catch (error) {
          signal.throwIfAborted()
          if (!(error instanceof TypeError || (error instanceof DOMException && error.name === 'TimeoutError'))) throw error
          if (attempt >= 2)
            throw new Error('분석 서버와 연결되지 않았어요. 설정의 서버 주소와 서버 실행 상태를 확인해 주세요.', { cause: error })
        }
        reportProgress({ ...progress, connection: 'recovering' })
        await waitForPoll(1000 * (attempt + 1), signal)
      }
    }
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
        const uploading: AnalysisProgress = {
          phase: 'uploading',
          originalBytes: html.size,
          uploadedBytes: compressed.size,
        }
        reportProgress(uploading)
        const accepted = await acceptUpload(payload, uploading)
        streamAvailable = accepted.response.headers.get('X-ScrollFact-Events') === '1'
        job = accepted.job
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
            if (frame.preview != null) {
              if (!isReadingPreview(frame.preview, snapshot.url)) throw new Error('Invalid reading preview')
              // Replayed SSE frames must not replace a newer checked snapshot. Legacy
              // previews remain readable, but cannot overwrite a revisioned snapshot.
              if (!preview || (frame.preview.revision ?? 0) > (preview.revision ?? 0)
                || (preview.revision === undefined && frame.preview.revision === undefined)) {
                preview = frame.preview; if(preview?.readingUnits.length) draft = null
              }
            }
            if ('draft' in frame) {
              if (frame.draft === null) draft = null
              else if (isRecord(frame.draft) && Number.isSafeInteger(frame.draft.revision) && Number(frame.draft.revision) > 0
                && typeof frame.draft.text === 'string' && frame.draft.text.length <= 1_000_000)
                draft = preview?.readingUnits.length ? null : {revision: Number(frame.draft.revision), text: frame.draft.text}
              else throw new Error('Invalid draft frame')
            }
            if ('contextDraft' in frame) {
              const next = frame.contextDraft
              if (next === null) {
                contextDraft = null
                closedContextRevision = contextRevision
              } else if (isRecord(next) && Number.isSafeInteger(next.revision) && Number(next.revision) > 0
                && typeof next.stage === 'string'
                && ['context-inventory','context-graph','context-review','context-anchor','context-repair'].includes(next.stage)
                && typeof next.text === 'string' && next.text.length <= 1_000_000) {
                const revision = Number(next.revision)
                if (revision >= contextRevision && revision > closedContextRevision) {
                  if (contextDraft && revision === contextRevision && next.stage !== contextDraft.stage)
                    throw new Error('Invalid context draft revision')
                  contextRevision = revision
                  // Full replacement snapshots: never append text from another attempt or stage.
                  contextDraft = {revision, stage: next.stage as NonNullable<AnalysisProgress['contextDraft']>['stage'], text: next.text}
                }
              } else throw new Error('Invalid context draft frame')
            }
            if (job.status === 'completed' || job.status === 'failed') break
            reportProgress({phase: job.phase, sources: job.sources, detail: job.progress, preview, draft, contextDraft, originalBytes: html.size, uploadedBytes})
          }
        } catch {
          signal.throwIfAborted()
          // Resume read-only polling of this same job; never create a second generation.
        } finally {
          clearTimeout(idle); streamController.abort()
          // Also clear on a clean EOF and before fetching a terminal result, not just errors.
          clearDrafts()
        }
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
        reportProgress({
          phase: job.phase,
          sources: job.sources,
          detail: job.progress,
          preview,
          draft,
          contextDraft,
          originalBytes: html.size,
          uploadedBytes,
        })
        await waitForPoll(2000, signal)
        job = await readJob(
          await readRequest(`${endpoint}/${encodeURIComponent(jobId)}`),
        )
      }
    } finally {
      clearDrafts()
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
  evidence: { url: string; quote: string; title?: string; sourceType?: 'primary_record' | 'firsthand_statement' | 'secondary_report' | 'opinion' }[]
}
export interface ReaderImage { id: string; selector: string; url: string; caption: string; included: boolean; failure?: string | null }
export interface ReaderResult {
  context?: {commentParents?: Record<string,string>} | null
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
  perspectives: { label: string; stance?: 'support'|'oppose'|'skeptical'|'other'|'off_topic'; target?: string; overview?: string; entries: { blockId: string; quote: string; reason: string }[] }[]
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
  if(value.context!=null){
    if(!isRecord(value.context))return false
    const parents=value.context.commentParents
    if(parents!==undefined){
      if(!isRecord(parents))return false
      const ids=new Set(((value.comments||[]) as {id:string}[]).map(c=>c?.id))
      for(const [child,parent] of Object.entries(parents)){
        if(typeof parent!=='string'||!ids.has(child)||!ids.has(parent)||child===parent)return false
        const seen=new Set([child]);let cursor:string|undefined=parent
        while(cursor!==undefined){if(seen.has(cursor))return false;seen.add(cursor);cursor=parents[cursor] as string|undefined}
      }
    }
  }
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
        if (!isRecord(e) || typeof e.url !== 'string' || typeof e.quote !== 'string' || (e.title !== undefined && typeof e.title !== 'string') || (e.sourceType !== undefined && !['primary_record','firsthand_statement','secondary_report','opinion'].includes(String(e.sourceType)))) return false
        try { if (!['http:', 'https:'].includes(new URL(e.url).protocol)) return false } catch { return false }
      }
    }
  }
  return ids.size === passages.size && value.perspectives.every(p => isRecord(p) && typeof p.label === 'string'
    && ((p.overview!==undefined&&typeof p.overview==='string'&&p.overview.trim().length>0&&p.overview.length<=80&&typeof p.target==='string'&&p.target.trim().length>0&&p.target.length<=160&&p.stance===undefined)||(p.stance===undefined&&p.target===undefined&&p.overview===undefined)||(typeof p.stance==='string'&&['support','oppose','skeptical','other','off_topic'].includes(p.stance)&&p.overview===undefined&&typeof p.target==='string'&&p.target.trim().length>0&&p.target.length<=160))
    && Array.isArray(p.entries) && p.entries.length > 0 && p.entries.every((e: unknown) => isRecord(e)
      && typeof e.blockId === 'string' && passages.has(e.blockId) && !imagePassages.some(image => image.id === e.blockId) && typeof e.quote === 'string'
      && Boolean(e.quote) && passages.get(e.blockId)!.includes(e.quote) && typeof e.reason === 'string'))
}
export function createReaderAnalyzer(baseUrl: string) {
  return createJobRunner<ReaderResult>(baseUrl, 'reader', isReaderResult)
}


export type ContextQuote = { sourceId: string; quote: string }
export type ContextReadingPoint = { label:string; text:string; sourceId:string }
export type ContextReadingLayout = { comparison:ContextReadingPoint[]; conditions:ContextReadingPoint[] }
export type ContextCard = { id: string; kind: 'condition'|'scope'|'attribution'|'uncertainty'|'statistic'|'contradiction'; heading: string; anchor: ContextQuote; related: ContextQuote[]; explanation: string; boundary: string; layout?: ContextReadingLayout | null }
export type ContextReport = { status: 'completed'|'partial'|'not_analyzed'; cards: ContextCard[]; rejected: number; coverage?: { method: 'model_review'; reviewedSourceIds: string[]; unreviewedSourceIds: string[] } | null }
export function validContextGuard(value: unknown, passages: {id:string;text:string}[], title:string): value is ContextReport {
  if (!isRecord(value) || !['completed','partial','not_analyzed'].includes(String(value.status)) || !Array.isArray(value.cards)
    || value.cards.length>Math.max(48,(passages.length+(title.trim()?1:0))*48) || !Number.isSafeInteger(value.rejected) || Number(value.rejected)<0) return false
  const sources=new Map(passages.map(p=>[p.id,p.text])); sources.set('$title',title)
  if (value.coverage != null) {
    const coverage=value.coverage
    if(!isRecord(coverage)||coverage.method!=='model_review'||!Array.isArray(coverage.reviewedSourceIds)||!Array.isArray(coverage.unreviewedSourceIds))return false
    const expected=new Set(passages.map(p=>p.id));if(title.trim())expected.add('$title')
    const all=[...coverage.reviewedSourceIds,...coverage.unreviewedSourceIds]
    if(all.some(id=>typeof id!=='string'||!expected.has(id))||new Set(all).size!==all.length||all.length!==expected.size)return false
    if(value.status==='completed'&&coverage.unreviewedSourceIds.length>0)return false
  }
  const quote=(q:unknown):q is ContextQuote=>isRecord(q)&&typeof q.sourceId==='string'&&typeof q.quote==='string'&&!!q.quote.trim()&&q.quote.length<=1200&&!!sources.get(q.sourceId)?.includes(q.quote)
  const ids=new Set<string>()
  return value.cards.every(c=>{
    if(!isRecord(c)||typeof c.id!=='string'||ids.has(c.id)||!['condition','scope','attribution','uncertainty','statistic','contradiction'].includes(String(c.kind))
      ||!(['heading','explanation'] as const).every(k=>typeof c[k]==='string'&&!!c[k].trim()&&c[k].length<=700)
      ||typeof c.boundary!=='string'||c.boundary.length>350||(c.boundary!==''&&!c.boundary.trim())
      ||!quote(c.anchor)||!Array.isArray(c.related)||!c.related.length||!c.related.every(quote)
      ||c.related.reduce((total,q)=>total+q.quote.length,0)>12_000)return false
    if(c.layout!=null){
      if(!isRecord(c.layout)||!Array.isArray(c.layout.comparison)||![0,2].includes(c.layout.comparison.length)||!Array.isArray(c.layout.conditions)||c.layout.conditions.length>4)return false
      const linked=new Set([c.anchor.sourceId,...c.related.map(q=>q.sourceId)])
      if([...c.layout.comparison,...c.layout.conditions].some(p=>!isRecord(p)||typeof p.label!=='string'||!p.label.trim()||p.label.length>24||typeof p.text!=='string'||!p.text.trim()||p.text.length>160||typeof p.sourceId!=='string'||!linked.has(p.sourceId)))return false
    }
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
  overview?: string
  issues?: {stage: 'context' | 'opinions' | 'overview'; code: string; message: string; providerHttpStatus?: number | null}[]
  readingUnits: { id: string; sourceIds: string[]; title: string; paragraphs: { sourceIds: string[]; text: string }[] }[]
  readingMode?: 'selective' | 'narrative'
  opinionStatus: 'no_comments' | 'analyzed' | 'not_analyzed' | 'partial'
  verificationStatus: 'not_requested' | 'partial'
  commentInterpretations: { blockId: string; target: string; position: string; reason: string; qualification: string }[]
  stages: { stage: 'body' | 'sources' | 'opinions' | 'overview' | 'context'; model: string; inputTokens: number; outputTokens: number }[]
}

// View compatibility only: source summaries remain source inspections, never narrative.
export function originalReaderView(result: OriginalResult): ReaderResult {
  return { ...result, kind: 'reader', schemaVersion: '2.0', blocks: result.sourceBlocks,
    model: [...new Set(result.stages.map(s => s.model))].join(' · '), excludedBlocks: 0 }
}

export function isOriginalResult(value: unknown): value is OriginalResult {
  if (!isRecord(value) || value.kind !== 'original' || value.schemaVersion !== '1.0'
    || !['not_requested','partial'].includes(String(value.verificationStatus)) || !Array.isArray(value.comments)
    || !Array.isArray(value.images) || !Array.isArray(value.sourceBlocks)
    || !Array.isArray(value.readingUnits) || !Array.isArray(value.commentInterpretations)
    || !Array.isArray(value.stages) || !value.stages.every(s => isRecord(s)
      && ['body','sources','opinions','overview','context'].includes(String(s.stage)) && typeof s.model === 'string'
      && Number.isSafeInteger(s.inputTokens) && Number(s.inputTokens) >= 0
      && Number.isSafeInteger(s.outputTokens) && Number(s.outputTokens) >= 0)) return false
  if (!isReaderResult({ ...value, kind: 'reader', schemaVersion: '2.0', blocks: value.sourceBlocks, model: '', excludedBlocks: 0 })) return false
  if(value.overview !== undefined && (typeof value.overview !== 'string' || [...value.overview].length > 350)) return false
  if(value.issues !== undefined && (!Array.isArray(value.issues) || !value.issues.every(issue=>isRecord(issue) && ['context','opinions','overview'].includes(String(issue.stage)) && typeof issue.code==='string' && typeof issue.message==='string' && (issue.providerHttpStatus==null || (Number.isInteger(issue.providerHttpStatus) && Number(issue.providerHttpStatus)>=100 && Number(issue.providerHttpStatus)<=599))))) return false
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
  if (covered.size !== body.size && !(data.readingMode==='selective' && data.readingUnits.length===0 && data.contextGuard && typeof data.overview==='string')) return false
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
  return ((assigned.size === comments.size && interpreted.size === comments.size && data.opinionStatus === (comments.size ? 'analyzed' : 'no_comments')) || (data.readingMode==='selective' && data.opinionStatus==='partial' && assigned.size>0 && assigned.size<comments.size && interpreted.size===assigned.size && [...interpreted].every(id=>assigned.has(id))) || (data.readingMode==='selective' && data.opinionStatus==='not_analyzed' && assigned.size===0 && interpreted.size===0))
    && data.sourceBlocks.every(b => b.checks.every(c => {
      if (['needs_verification','opinion'].includes(c.status)) return c.evidence.length === 0
      return data.verificationStatus === 'partial' && body.has(b.id) && c.evidence.length > 0
        && c.reason.trim().length > 0 && c.evidence.every(e => {
          const url = new URL(e.url)
          return url.protocol === 'https:' && !url.username && !url.password && e.quote.trim().length > 0
        })
    }))
    && (data.verificationStatus !== 'partial' || data.sourceBlocks.some(b => b.checks.some(c => c.evidence.length > 0)))
}
export function createOriginalAnalyzer(baseUrl: string) {
  return createJobRunner<OriginalResult>(baseUrl, 'original', isOriginalResult)
}

function isReadingPreview(value: unknown, expectedUrl: string): value is NonNullable<AnalysisProgress['preview']> {
  // Original mode preserves up to 1,000 source units (including lists/tables).
  // The old 200-unit diagnostic limit must not silently disable its live preview.
  if (!(isRecord(value) && Array.isArray(value.readingUnits) && value.readingUnits.length <= 1000
    && value.readingUnits.every(unit => isRecord(unit) && typeof unit.id === 'string'
      && typeof unit.title === 'string' && Array.isArray(unit.paragraphs) && unit.paragraphs.length <= 1000
      && unit.paragraphs.every(p => isRecord(p) && typeof p.text === 'string' && p.text.length <= 200_000)))) return false
  if (!['revision','document','passages','contextGuard'].some(key => key in value)) return true
  if (!Number.isSafeInteger(value.revision) || Number(value.revision) < 1
    || !isRecord(value.document) || value.document.url !== expectedUrl || typeof value.document.title !== 'string'
    || !Array.isArray(value.passages) || value.passages.length > 1000 || !('contextGuard' in value)) return false
  const sources = new Map<string,string>()
  for (const source of value.passages) {
    if (!isRecord(source) || typeof source.id !== 'string' || !source.id || source.id === '$title'
      || sources.has(source.id) || typeof source.selector !== 'string' || !source.selector
      || typeof source.text !== 'string' || !source.text.trim()) return false
    sources.set(source.id, source.text)
  }
  const covered = new Set<string>(), unitIds = new Set<string>()
  for (const unit of value.readingUnits) {
    if (!isRecord(unit) || typeof unit.id !== 'string' || unitIds.has(unit.id)
      || !Array.isArray(unit.sourceIds) || !unit.sourceIds.length || !Array.isArray(unit.paragraphs) || !unit.paragraphs.length) return false
    unitIds.add(unit.id)
    const unitSources = unit.sourceIds
    for (const id of unitSources) {
      if (typeof id !== 'string' || !sources.has(id) || covered.has(id)) return false
      covered.add(id)
    }
    const explained = new Set<string>()
    for (const paragraph of unit.paragraphs) {
      if (!isRecord(paragraph) || !Array.isArray(paragraph.sourceIds) || !paragraph.sourceIds.length
        || typeof paragraph.text !== 'string' || !paragraph.text.trim()
        || !paragraph.sourceIds.every(id => typeof id === 'string' && unitSources.includes(id))) return false
      paragraph.sourceIds.forEach(id => explained.add(id))
    }
    if (unitSources.some(id => !explained.has(id))) return false
  }
  if (value.overview !== undefined && (typeof value.overview !== 'string' || [...value.overview].length > 350)) return false
  return (covered.size === sources.size || (value.readingUnits.length === 0 && (value.contextGuard === null || (typeof value.overview === 'string' && !!value.overview.trim()) || (isRecord(value.contextGuard) && ['partial','completed'].includes(String(value.contextGuard.status)))))) && (value.contextGuard === null
    || validContextGuard(value.contextGuard, [...sources].map(([id,text])=>({id,text})), value.document.title))
}

/** Recover failed stages against the stored snapshot; never recapture or reset completed content. */
export async function retryOriginal(baseUrl:string,previous:OriginalResult,signal:AbortSignal):Promise<OriginalResult>{
 const response=await fetch(`${baseUrl.replace(/\/$/,'')}/v1/analyses/${encodeURIComponent(previous.analysisId)}/retry`,{method:'POST',signal,cache:'no-store'})
 const value=await readBody(response).catch(error=>{throw Object.assign(error,{status:response.status})})
 if(!isOriginalResult(value)||value.analysisId!==previous.analysisId||value.snapshotId!==previous.snapshotId||JSON.stringify(value.passages)!==JSON.stringify(previous.passages))throw new Error('복구 결과의 원문 연결을 확인하지 못했어요. 기존 결과는 유지해요.')
 return value
}
