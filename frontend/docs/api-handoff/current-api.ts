/** HTTP implementation snapshot, 2026-12-05. Documentation types, not a runtime validator. */
export type UploadMode = 'reader' | 'narrative' | 'perspectives' | 'original' | 'diagnostic' | 'analysis'
export interface Metadata {
  snapshotId: string; url: string; title: string; htmlBytes: number; encoding: 'gzip'; mode: UploadMode
}
export interface DocumentInfo { url: string; title: string }
export interface Passage { id: string; selector: string; text: string }
export interface DocumentContext {
  publishedAt: string
  headings: Record<string, string[]>
  lists: { id: string; kind: string; sourceIds: string[]; precedingSourceId: string; parentListId?: string }[]
  quotations: { sourceId: string; text: string }[]
  sourceAuthors: Record<string, string>
  /** Explicit HTML nesting only; absent when not available. Not an inferred reply stance. */
  commentParents?: Record<string, string>
  /** DOM row/cell order, not a computed grid. Raw span/scope attributes; empty means absent. */
  tables?: { id: string; sourceIds: string[]; rows: {
    sourceIds: string[]; header: boolean; scope: string; rowSpan: string; colSpan: string
  }[][] }[]
  /** Unambiguous literal HTML marks. Offsets are UTF-16 [start,end) in the associated passage text. */
  markup?: { sourceId: string; tag: 'del' | 'ins' | 's' | 'code'; text: string; start: number; end: number }[]
}
export interface WorkProgress {
  /** Current original-mode operation, retained during provider activity; absent on older servers. */
  operation?: 'reading_body' | 'reading_sources' | 'reading_opinions' | 'reading_details' | null
  stage: 'extracting' | 'sources' | 'images' | 'reading_body' | 'reading_sources' | 'reading_opinions' | 'reading_details' | 'rate_wait' | 'requesting' | 'retry_wait' | 'validating' | 'repairing' | (string & {})
  paragraphs: number; comments: number; commentAreaDetected: boolean
  images: number; imagesCompleted: number; imagesFailed: number
  attempt: number; maxAttempts: number; retryAt: number
}
export interface JobFailure {
  code: string
  /** Backend failure status, not the polling HTTP response (which stays 200). */
  httpStatus: number
  providerHttpStatus?: number | null
  /** Suggestion for an explicit user action, never permission for automatic retries. */
  action: 'review_settings' | 'retry_later' | 'retry_manually' | 'review_input' | 'contact_support'
}
export interface JobView {
  analysisId: string; snapshotId: string
  status: 'queued' | 'running' | 'completed' | 'failed'
  phase?: 'queued' | 'extracting' | 'checking_sources' | 'summarizing' | null
  sources?: { completed: number; total: number | null; failed: number } | null
  error?: string | null
  failure?: JobFailure | null
  progress?: WorkProgress | null
}
export interface ProblemDetail {
  type?: string; title?: string; status: number; detail?: string; instance?: string; code?: string
}
export type CheckStatus = 'supported' | 'contradicted' | 'contested' | 'needs_verification' | 'opinion'
export interface Check {
  quote: string; status: CheckStatus; reason: string; evidence: { url: string; quote: string }[]
}
export interface Block { id: string; kind: 'body' | 'opinion'; title: string; summary: string; checks: Check[] }
export interface Perspective {
  label: string; entries: { blockId: string; quote: string; reason: string }[]
}
export interface ImageResult {
  id: string; selector: string; url: string; caption: string; included: boolean; failure?: string | null
}
interface ResultIdentity { analysisId: string; snapshotId: string; document: DocumentInfo }
interface GenerationUsage { model: string; inputTokens: number; outputTokens: number }
export interface ReaderResult extends ResultIdentity, GenerationUsage {
  kind: 'reader'; schemaVersion: '2.0'; htmlBytes: number
  passages: Passage[]; comments: Passage[]; commentAreaDetected: boolean; images: ImageResult[]
  blocks: Block[]; perspectives: Perspective[]; excludedBlocks: number
  verificationStatus: 'not_requested'; linkedSourceUrls: string[]
}
export interface ReadingUnit {
  id: string; sourceIds: string[]; title: string
  paragraphs: { sourceIds: string[]; text: string }[]
}
export interface NarrativeResult extends ResultIdentity, GenerationUsage {
  kind: 'narrative'; schemaVersion: '1.0'; htmlBytes: number
  passages: Passage[]; readingUnits: ReadingUnit[]; context: DocumentContext; linkedSourceUrls: string[]
  scope: { analyzedContent: 'body_text'; commentsNotAnalyzed: number; imagesNotAnalyzed: number; verificationStatus: 'not_requested' }
}
export interface CommentInterpretation { blockId: string; target: string; position: string; reason: string; qualification: string }
export interface PerspectivesResult extends ResultIdentity, GenerationUsage {
  kind: 'perspectives'; schemaVersion: '1.0'
  passages: Passage[]; comments: Passage[]; commentAreaDetected: boolean
  perspectives: Perspective[]; commentInterpretations: CommentInterpretation[]
  analysisStatus: 'analyzed' | 'no_comments'; verificationStatus: 'not_requested'; context: DocumentContext
}
/** Transmission diagnostic, not new stage-2 verification. */
export interface DiagnosticResult extends ResultIdentity {
  kind: 'diagnostic'; schemaVersion: '1.0'; htmlBytes: number; passages: Passage[]
  sources: { url: string; title?: string | null; textCharacters: number; failure?: string | null }[]
}
/** Legacy score API only. Never adapt its score into the new reader UI. */
export interface LegacyResult extends ResultIdentity {
  schemaVersion: '1.0' // No kind property in this legacy DTO.
  overview: { score: number; status: string; summary: string }
  sections: {
    id: string; selector: string; title: string; excerpt: string; score: number; status: string; summary: string
    reasons: { title: string; detail: string }[]
    sources: { title: string; publisher: string; url: string }[]
  }[]
}
/** Combined source-only path. No external verification; extension normal analysis uses this mode. */
export interface CombinedOriginalResult extends ResultIdentity {
  kind: 'original'; schemaVersion: '1.0'; htmlBytes: number
  passages: Passage[]; comments: Passage[]; commentAreaDetected: boolean; images: ImageResult[]
  readingUnits: ReadingUnit[]
  contextGuard?: { status: 'completed'|'partial'|'not_analyzed'; rejected: number; cards: {
    id: string; kind: 'condition'|'scope'|'attribution'|'uncertainty'|'statistic'|'contradiction'; heading: string;
    anchor: { sourceId: string; quote: string }; related: { sourceId: string; quote: string }[];
    explanation: string; boundary: string
  }[] }
  /** Source-level checks/image descriptions. Text summaries are source copies; check.reason is fixed stage-1 status guidance. */
  sourceBlocks: Block[]
  perspectives: Perspective[]; commentInterpretations: CommentInterpretation[]
  opinionStatus: 'no_comments' | 'analyzed'; verificationStatus: 'not_requested'
  context: DocumentContext; linkedSourceUrls: string[]
  stages: { stage: 'body' | 'sources' | 'opinions'; model: string; inputTokens: number; outputTokens: number }[]
  inputTokens: number; outputTokens: number
}
export type OriginalContentResult = ReaderResult | NarrativeResult | PerspectivesResult | CombinedOriginalResult
export type Result = OriginalContentResult | DiagnosticResult | LegacyResult
export type Provider = 'gemini' | 'openai'
export interface ReaderStatus { provider: 'Google Gemini' | 'OpenAI'; configured: boolean; model: string; authentication: 'server_api_key' }
export interface ProfileStatus {
  id: string; hasKey: boolean; follow: boolean; mode: 'reader' | 'diagnostic'; error: string
  provider?: Provider; model?: string
}
export interface ProfileInput { id: string }
export interface PreferencesInput extends ProfileInput { follow: boolean; mode: 'reader' | 'diagnostic' }
export interface ModelListInput { profileId: string; provider: Provider; apiKey?: string }
export interface ConfigurationInput extends ModelListInput { model: string }
export interface ModelItem { id: string; name: string }
export interface GeminiLimits {
  model: string; rpm: number; tpm: number; userConfigured: boolean; updatedAt: number; scope: 'server_model'
}
export interface GeminiLimitsInput { profileId: string; model: string; rpm: number; tpm: number }

/** Groq-only, synchronous draft review. Separate from main-analysis profile settings. */
export interface ReplyGuardInput {
  draft: string // nonblank, <=4000 UTF-16 code units
  style: 0 | 1 | 2
  sources: { id: string; kind: '본문' | '상대 댓글'; text: string; summary?: string; perspective?: string }[]
  previous: string[]
}
export type ReplyGuardIssue = '범위 확대' | '조건 누락' | '의도 추측' | '발언 오해' | '사실과 의견 혼동' | '확실성 과장' | '서로 다른 쟁점'
export type ReplyGuardResult =
  | { needed: false; basis?: 'explicit_personal_position'; issue?: string; draftQuote?: string; sourceId?: string; quote?: string; reason?: string; text?: string }
  | { needed: true; issue: ReplyGuardIssue; draftQuote: string; sourceId: string; quote: string; reason: string; text: string }

/** A validated body preview is partial, not a completed original result or external verification. */
export interface AnalysisStreamFrame { job: JobView; preview: { readingUnits: ReadingUnit[] } | null; draft?: { revision: number; text: string } | null }
