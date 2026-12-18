import type { ContextCard } from '../api/analyze'

const normalized = (text: string) => text.replace(/\s+/g, ' ').trim()

// Recovery can return several explanations for the same quote. Keep them separate;
// concatenating them makes a single endlessly growing paragraph on every retry.
export function contextPresentation(cards: ContextCard[]) {
 const groups = new Map<string, { card: ContextCard; additions: ContextCard[] }>()
 for (const card of cards) {
  const key = card.anchor.sourceId + '\n' + normalized(card.anchor.quote)
  const group = groups.get(key)
  if (!group) { groups.set(key, { card: { ...card, related: [...card.related] }, additions: [] }); continue }
  if (![group.card, ...group.additions].some(c => normalized(c.explanation) === normalized(card.explanation) && normalized(c.boundary) === normalized(card.boundary) && JSON.stringify(c.layout) === JSON.stringify(card.layout))) group.additions.push(card)
  for (const quote of card.related) {
   if (!group.card.related.some(q => q.sourceId === quote.sourceId && normalized(q.quote) === normalized(quote.quote))) group.card.related.push(quote)
  }
 }
 return [...groups.values()]
}

// Preserve the model's wording and complete sentences. Never invent a summary,
// infer a verdict, or split a Markdown table/list into broken fragments.
export function explanationBlocks(text: string): string[] {
 const blocks = text.trim().split(/\n\s*\n/).filter(Boolean)
 const segmenter = new Intl.Segmenter('ko', { granularity: 'sentence' })
 return blocks.flatMap(block => /(^|\n)\s*(?:[#>*|`~-]|\d+[.)])|\[[^\]]*\]\(/.test(block)
  ? [block] : [...segmenter.segment(block)].map(s => s.segment.trim()).filter(Boolean))
}
