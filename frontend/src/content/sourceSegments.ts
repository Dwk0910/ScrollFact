/** DOM paragraph boundaries, mirrored by HtmlParser. Never reparse outerHTML here. */
const blocks = new Set('address article aside blockquote div dl dt dd fieldset figcaption figure footer form h1 h2 h3 h4 h5 h6 header hr li main nav ol p pre section table tbody thead tr td th ul'.split(' '))
const excluded = 'script,style,noscript,nav,header,footer,aside,iframe,form,h1,h2,h3,h4,h5,h6,button,textarea,select,[hidden],[aria-hidden="true"],[data-scrollfact-root],#scrollfact-root,[contenteditable]:not([contenteditable="false"])'
// Keep comment ownership aligned with the backend CommentExtractor; quoted markup remains context.
const commentRoots = '[itemtype$="/Answer"],[itemtype$="/Comment"],[itemprop="comment"],[data-comment-id],.comment,.comment-item,.u_cbox_comment'
export const normalizeSource = (text: string) => text.replace(/[\s\u00a0]+/g, ' ').trim()
export type SourceSegment = { range: Range; text: string }
export function sourceSegments(element: HTMLElement): SourceSegment[] {
  const nodes: Node[] = []
  function flatten(parent: Element) {
    for (const node of parent.childNodes) {
      if (node instanceof Text) nodes.push(node)
      else if (node instanceof HTMLElement) {
        if (node.style.display === 'none' || node.style.visibility === 'hidden' || node.hasAttribute('hidden') || node.getAttribute('aria-hidden') === 'true') continue
        if (blocks.has(node.localName) || node.localName === 'br' || node.matches(excluded) || (node.matches('span,a') && node.querySelector('img'))) nodes.push(node)
        else flatten(node)
      }
    }
  }
  flatten(element)
  const chunks: Node[][] = []
  let current: Node[] = [], breaks = 0
  for (const node of nodes) {
    if (node instanceof HTMLElement && node.localName !== 'br') {
      chunks.push(current); current = []; breaks = 0
    } else if (node instanceof HTMLElement) {
      if (++breaks === 2) { chunks.push(current); current = [] }
      else if (breaks === 1) current.push(node)
    } else {
      current.push(node)
      if (normalizeSource(node.textContent || '')) breaks = 0
    }
  }
  chunks.push(current)
  return chunks.map(chunk => {
    const range = document.createRange()
    const textNodes = chunk.filter((n): n is Text => n instanceof Text)
    if (textNodes.length) { range.setStart(textNodes[0], 0); range.setEnd(textNodes.at(-1)!, textNodes.at(-1)!.length) }
    else { range.selectNodeContents(element); range.collapse(true) }
    return { range, text: normalizeSource(chunk.map(n => n instanceof Text ? n.data : ' ').join('')) }
  })
}
export function sourceText(element: HTMLElement): string {
  const parts: string[] = []
  const inComment = element.closest(commentRoots) !== null
  function visit(node: Node) {
    if (node instanceof Text) { parts.push(node.data); return }
    if (!(node instanceof HTMLElement)) return
    // Comments retain authored quotations/headings, matching CommentExtractor's body cleanup.
    const omitted = inComment ? 'script,style,form,button,[hidden],[aria-hidden="true"],[contenteditable]:not([contenteditable="false"])' : excluded
    if (node.matches(omitted)) return
    if (inComment && node !== element && node.matches(commentRoots) && !node.closest('blockquote,q')) return
    const style = node.style
    if (style.display === 'none' || style.visibility === 'hidden') return
    const boundary = blocks.has(node.localName) || node.localName === 'br'
    if (boundary) parts.push(' ')
    node.childNodes.forEach(visit)
    if (boundary) parts.push(' ')
  }
  visit(element)
  return normalizeSource(parts.join(''))
}
