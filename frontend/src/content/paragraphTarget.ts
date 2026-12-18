// A paragraph separated by blank <br> lines shares its parent with other paragraphs.
// Keep the source DOM intact and anchor only its text range.
export class ParagraphTarget {
  readonly element: HTMLElement
  readonly range: Range
  readonly sourceText: string
  constructor(element: HTMLElement, range: Range, sourceText = range.toString()) { this.element = element; this.range = range; this.sourceText = sourceText }
  get isConnected() { return this.element.isConnected }
  get textContent() { return this.sourceText }
  getClientRects() { return this.range.getClientRects() }
  getBoundingClientRect() { return this.range.getBoundingClientRect() }
  private active = false
  classList = {
    contains: (_name: string) => { void _name; return this.active },
    remove: (_name: string) => { void _name; this.setActive(false) },
    toggle: (_name: string, enabled: boolean) => { void _name; this.setActive(enabled) },
  }
  private overlay: HTMLDivElement | null = null
  private draw = () => {
    if (!this.overlay) return
    const rect = this.range.getBoundingClientRect()
    const parent = this.element.getBoundingClientRect()
    Object.assign(this.overlay.style, {
      left: `${parent.left + scrollX - 8}px`, top: `${rect.top + scrollY - 4}px`,
      width: `${parent.width + 16}px`, height: `${rect.height + 8}px`,
      display: this.isConnected && rect.height > 0 ? 'block' : 'none',
    })
  }
  private frame = 0
  private resize: ResizeObserver | null = null
  private schedule = () => { if (!this.frame) this.frame=requestAnimationFrame(()=>{this.frame=0;this.draw()}) }
  private onScroll = (event: Event) => { if(event.target!==document&&event.target!==window)this.schedule() }
  private setActive(enabled: boolean) {
    if (enabled === this.active) { if (enabled) this.draw(); return }
    this.active = enabled
    if (enabled) {
      this.overlay = document.createElement('div')
      this.overlay.className = 'scrollfact-range-overlay'
      this.overlay.dataset.scrollfactRoot = 'true'
      this.overlay.setAttribute('aria-hidden', 'true')
      // Outside body: never enter article extraction or trigger its DOM watcher.
      document.documentElement.append(this.overlay)
      this.draw()
      window.addEventListener('scroll', this.onScroll, {capture:true,passive:true})
      window.addEventListener('resize', this.schedule)
      window.addEventListener('load', this.schedule, true)
      this.resize=new ResizeObserver(this.schedule);this.resize.observe(this.element)
    } else {
      this.overlay?.remove()
      this.overlay = null
      window.removeEventListener('scroll', this.onScroll, true)
      window.removeEventListener('resize', this.schedule)
      window.removeEventListener('load', this.schedule, true)
      cancelAnimationFrame(this.frame);this.frame=0;this.resize?.disconnect();this.resize=null
    }
  }
  scrollIntoView(options: ScrollIntoViewOptions) {
    window.scrollBy({ top: this.range.getBoundingClientRect().top - window.innerHeight * .45, behavior: options.behavior })
  }
}
