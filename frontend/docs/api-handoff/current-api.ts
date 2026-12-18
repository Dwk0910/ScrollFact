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
  lists: { id: string; kind: string; sourceIds: string[]; precedingSourceId: string; parentListId?: string; items?: string[][] }[]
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
  /** Explicit in-document reference targets; not an AI-inferred logical relation. */
  references?: { sourceId: string; targetSourceIds: string[]; label: string }[]
  /** Authored HTML dl/dt/dd groups. Each side may contain several original source units. */
  definitionLists?: { id: string; entries: { termSourceIds: string[]; descriptionSourceIds: string[] }[] }[]
}
export interface WorkProgress {
  /** Current original-mode operation, retained during provider activity; absent on older servers. */
  operation?: 'reading_body' | 'reading_context' | 'reading_sources' | 'reading_opinions' | 'reading_details' | null
  stage: 'extracting' | 'sources' | 'images' | 'reading_body' | 'reading_context' | 'reading_sources' | 'reading_opinions' | 'reading_details' | 'rate_wait' | 'requesting' | 'retry_wait' | 'validating' | 'repairing' | (string & {})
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
  stance?: 'support'|'oppose'|'skeptical'|'other'|'off_topic'; target?: string; overview?: string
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
export interface ConditionInspection {
  sourceId: string; status: 'found' | 'none' | 'uncertain'; reason: string; items: {
    quote: string; kind: 'condition' | 'exception' | 'limit' | 'uncertainty' | 'attribution' | 'definition'; reason: string
  }[]
}
/** Collection receipts, not proof that every condition or applicable claim was found. */
export interface ConditionInventory {
  status: 'inventory_not_linked_not_quality_proof' | 'inventory_partial' | 'inventory_unavailable' | (string & {})
  /** Kept candidates may precede the latest review. An uncertain latestInspection remains pending. */
  inspections: (ConditionInspection & { latestInspection?: ConditionInspection })[]
  candidates: { id: string; sourceId: string; quote: string; kind: string; reason: string }[]
  unreviewedSourceIds: string[]; unlinkedCandidateIds: string[]
  failureCode?: string
  collectionIssues?: { sourceId: string; location: string; reason: string; matchingOtherSourceIds?: string[] }[]
  /** Exact literal markers, not AI judgments, warnings or verified qualifications. UTF-16 offsets. */
  sourceSignals?: { id: string; sourceId: string; quote: string; start: number; end: number;
    ruleVersion: string; provenance: 'source_literal_signal'; semanticValidated: false;
    status: 'unreviewed' | 'represented_by_candidate' | 'reviewed_no_qualification'; representedCandidateIds: string[];
    review?: { signalId: string; sourceId: string; quote: string; disposition: 'no_qualification' | 'uncertain';
      reason: string; provenance: 'model_signal_review'; semanticValidated: false } }[]
  /** Raw model receipts are retained for diagnosis and can be malformed. Prefer the checked sourceSignals.review. */
  signalReviews?: unknown
  signalReviewIssues?: { signalId: string; sourceId: string; location: string; reason: string }[]
  /** Missing collection of a literal marker. Do not render it as a fact-check grade or card. */
  unreviewedSignalIds?: string[]
  unreviewedSignalSourceIds?: string[]
  /** Internal checkpoint identity; never display as a confidence score. */
  inputFingerprint?: string
  /** Further server review records are additive; do not render these as validated cards. */
  [key: string]: unknown
}
/** Combined source-only path. No external verification; extension normal analysis uses this mode. */
export interface CombinedOriginalResult extends ResultIdentity {
  kind: 'original'; schemaVersion: '1.0'; htmlBytes: number
  passages: Passage[]; comments: Passage[]; commentAreaDetected: boolean; images: ImageResult[]
  readingUnits: ReadingUnit[]
  contextGuard?: { status: 'completed'|'partial'|'not_analyzed'; rejected: number; coverage?: { method: 'model_review'; reviewedSourceIds: string[]; unreviewedSourceIds: string[] } | null; cards: {
    id: string; kind: 'condition'|'scope'|'attribution'|'uncertainty'|'statistic'|'contradiction'; heading: string;
    anchor: { sourceId: string; quote: string }; related: { sourceId: string; quote: string }[];
    explanation: string; boundary: string
  }[]; conditionInventory?: ConditionInventory | null }
  /** Source-level checks/image descriptions. Text summaries are source copies; check.reason is fixed stage-1 status guidance. */
  sourceBlocks: Block[]
  perspectives: Perspective[]; commentInterpretations: CommentInterpretation[]
  opinionStatus: 'no_comments' | 'analyzed' | 'not_analyzed' | 'partial'; verificationStatus: 'not_requested'
  context: DocumentContext; linkedSourceUrls: string[]
  /** Separate 2–3 sentence overview, maximum 350 characters; absent on older saved results. */
  overview?: string
  readingMode?: 'selective' | 'narrative'
  issues?: {stage: 'context' | 'opinions' | 'overview'; code: string; message: string; providerHttpStatus: number | null}[]
  stages: { stage: 'body' | 'sources' | 'opinions' | 'overview' | 'context'; model: string; inputTokens: number; outputTokens: number }[]
  inputTokens: number; outputTokens: number
}
export type OriginalContentResult = ReaderResult | NarrativeResult | PerspectivesResult | CombinedOriginalResult
export type Result = OriginalContentResult | DiagnosticResult | LegacyResult
export type Provider = 'groq' | 'gemini' | 'openai'
export interface ReaderStatus { provider: 'Groq' | 'Google Gemini' | 'OpenAI'; configured: boolean; model: string; authentication: 'server_api_key' }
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
export interface AnalysisPreview {
  readingUnits: ReadingUnit[]
  /** Legacy previews omit all four added fields. New previews supply them together. */
  revision?: number
  document?: DocumentInfo
  passages?: Passage[]
  contextGuard?: NonNullable<CombinedOriginalResult['contextGuard']> | null
}
/** Provisional user-facing context guidance only; never internal reasoning or a validated card. */
export interface ContextDraft {
  revision: number
  stage: 'context-inventory' | 'context-graph' | 'context-review' | 'context-anchor' | 'context-repair'
  text: string
}
export interface AnalysisStreamFrame {
  job: JobView
  preview: AnalysisPreview | null
  draft?: { revision: number; text: string } | null
  contextDraft?: ContextDraft | null
}
