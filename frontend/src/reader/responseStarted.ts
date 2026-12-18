import type { AnalysisProgress } from '../types'

// A request/status update is not a reply. Open the tools only once content arrives.
export function hasResponseContent(progress: AnalysisProgress): boolean {
  return Boolean(progress.draft?.text.trim() || progress.contextDraft?.text.trim() || progress.preview?.overview?.trim() || progress.preview?.readingUnits.length || progress.preview?.contextGuard?.cards.length)
}
