import type { ContextReport, OriginalResult, ReaderCheck } from '../api/analyze'
import { contextGroups } from './contextGroups'
export type SentenceIntervention = { sourceId:string; quote:string; status:ReaderCheck['status']|'overstated' }
export type Interventions = { paragraphIds:string[]; groups?:string[][]; sentences:SentenceIntervention[] }
// Reviewing a sentence is not a reason to decorate it. Unknown facts and ordinary
// opinions are marked only where an actual Context Guard card needs intervention.
export function originalInterventions(result:OriginalResult):Interventions {
 const ids=new Set(result.passages.map(p=>p.id))
 const quotes=new Map<string,string[]>()
 for(const card of result.contextGuard?.cards||[])for(const q of [card.anchor,...card.related]) {
  if(ids.has(q.sourceId))quotes.set(q.sourceId,[...(quotes.get(q.sourceId)||[]),q.quote])
 }
 const sentences:SentenceIntervention[]=[]
 for(const block of result.sourceBlocks)for(const check of block.checks) {
  if(!ids.has(block.id))continue
  const evidenceBased=['supported','contradicted','contested'].includes(check.status)&&check.evidence.length>0
  const spans=evidenceBased?[check.quote]:(quotes.get(block.id)||[]).flatMap(q=>q.includes(check.quote)?[check.quote]:check.quote.includes(q)?[q]:[])
  for(const quote of spans)if(!sentences.some(s=>s.sourceId===block.id&&s.quote===quote&&s.status===check.status))sentences.push({sourceId:block.id,quote,status:check.status})
 }
 // Keep preview marks when the source-level analyzer did not repeat the same quote.
 for(const [sourceId,spans] of quotes)for(const quote of spans)
  if(!sentences.some(s=>s.sourceId===sourceId&&(s.quote.includes(quote)||quote.includes(s.quote))))
   sentences.push({sourceId,quote,status:'needs_verification'})
 return {paragraphIds:[...quotes.keys()],groups:contextGroups(result.contextGuard?.cards||[],result.passages).map(g=>g.sourceIds),sentences}
}

// A validated Context Guard preview has source-bound quotes before source checks
// arrive. Mark the exact quotes as unchecked; do not invent a fact verdict.
export function previewInterventions(passages:OriginalResult['passages'],report?:ContextReport|null):Interventions {
 const ids=new Set(passages.map(p=>p.id))
 const sentences:SentenceIntervention[]=[]
 for(const c of report?.cards||[])for(const q of [c.anchor,...c.related]) {
  if(ids.has(q.sourceId)&&!sentences.some(s=>s.sourceId===q.sourceId&&s.quote===q.quote))
   sentences.push({...q,status:'needs_verification'})
 }
 return {paragraphIds:[...new Set(sentences.map(s=>s.sourceId))],groups:contextGroups(report?.cards||[],passages).map(g=>g.sourceIds),sentences}
}
