import bookmarks from '../reader/bookmarks.txt?raw'
import bookmarkStyles from '../reader/bookmarks.css?inline'
import { linkedContext, visibleContext, type ContextReader, type ReaderLink } from '../replyGuard/context'
import { normalizeSource, sourceSegments, sourceText } from './sourceSegments'
import { ParagraphTarget } from './paragraphTarget'
import { serializeUpload } from './snapshot'
import {
  isRecord,
  MAX_HTML_BYTES,
  MessageType,
  type DocumentSnapshot,
} from '../types'

export type ContentHandler = (message: unknown, respond: (response: unknown) => void) => void
export interface ContentHost {
  setReplyContext?: (reader:ContextReader)=>void
  minimumPanelWidth?: number
  shadowMode?: ShadowRootMode
  onFrameMount?: (frame: HTMLIFrameElement) => void
  panelUrl: string
  emit: (message: unknown) => void
  listen: (handler: ContentHandler) => () => void
  loadSettings: () => Promise<unknown>
  saveSettings: (value: { width: number }) => void
}

// The installed extension and local simulator run this same DOM watcher and panel.
export function mountContentController(host: ContentHost) {
  let snapshot: { snapshotId: string; url: string } | null = null
  let stopWatch: (() => void) | null = null
  let navigationTimer: number | undefined
  let panelGeneration = 0
  let panelOffset = 0
  let detachPanel: (() => void) | null = null
  let activeId: string | null = null
  let selectedId: string | null = null
  let targets = new Map<string, HTMLElement | ParagraphTarget>()

  const emit = host.emit

  function clearWatch() {
    stopWatch?.()
    stopWatch = null
    for (const element of targets.values())
      element.classList.remove('scrollfact-active')
    targets = new Map()
    activeId = null
    selectedId = null
  }

  function activate(id: string | null, explicit = false) {
    activeId = id
    for (const element of targets.values()) element.classList.remove('scrollfact-active')
    if (id) targets.get(id)?.classList.toggle('scrollfact-active', !document.getElementById('scrollfact-root')?.classList.contains('collapsed'))
    if (id && snapshot) emit({
      type: MessageType.activeSectionChanged,
      snapshotId: snapshot.snapshotId,
      sectionId: id, explicit,
    })
  }

  function resetSnapshot() {
    clearWatch()
    window.clearInterval(navigationTimer)
    navigationTimer = undefined
    snapshot = null
  }

  function checkLocation() {
    if (!snapshot || snapshot.url === location.href) return
    resetSnapshot()
    emit({ type: MessageType.documentChanged })
  }

  function captureDocument(): DocumentSnapshot {
    host.setReplyContext?.(visibleContext)
    resetSnapshot()
    const html = serializeUpload(document)
    if (new Blob([html]).size > MAX_HTML_BYTES)
      throw new Error('페이지 HTML이 20 MiB를 초과해 분석할 수 없습니다.')
    snapshot = { snapshotId: crypto.randomUUID(), url: location.href }
    navigationTimer = window.setInterval(checkLocation, 500)
    return {
      ...snapshot,
      title: document.title,
      html,
    }
  }

  // Local export is independent of analysis: saving must not reset the active watch.
  function serializePageHtml(): string {
    const clone = document.documentElement.cloneNode(true) as HTMLElement
    clone.querySelectorAll('#scrollfact-root, [data-scrollfact-root]').forEach(node => node.remove())
    clone.classList.remove('scrollfact-open')
    clone.style.removeProperty('--scrollfact-offset')
    clone.querySelectorAll('.scrollfact-active').forEach((node) => {
      node.classList.remove('scrollfact-active')
    })
    return `<!DOCTYPE html>\n${clone.outerHTML}`
  }

  const textOf = (element: HTMLElement | ParagraphTarget) => element instanceof ParagraphTarget ? normalizeSource(element.textContent) : sourceText(element)

  function matchElement(selector: string, expected?: string): HTMLElement | ParagraphTarget | null {
    try {
      const part = selector.match(/::sf-paragraph\((\d+)\)$/)
      const matches = document.querySelectorAll(part ? selector.slice(0, part.index) : selector)
      if (matches.length !== 1) return null
      const element = matches[0]
      if (
        !(element instanceof HTMLElement) ||
        element.closest('[data-scrollfact-root]') ||
        ['HTML', 'BODY', 'SCRIPT', 'STYLE', 'NOSCRIPT', 'IFRAME'].includes(
          element.tagName,
        )
      )
        return null
      if (part) {
        const segments = sourceSegments(element)
        let segment = segments[Number(part[1])]
        if (expected !== undefined && segment?.text !== normalizeSource(expected)) {
          const matches = segments.filter(s => s.text === normalizeSource(expected))
          if (matches.length !== 1) return null
          segment = matches[0]
        }
        return segment ? new ParagraphTarget(element, segment.range, segment.text) : null
      }
      return element
    } catch {
      return null
    }
  }

  function watchSections(value: unknown, snapshotId: unknown) {
    checkLocation()
    if (!snapshot || snapshot.snapshotId !== snapshotId || !Array.isArray(value))
      return { ok: false }
    const specs: { id: string; selector: string; text?: string }[] = []
    const ids = new Set<string>()
    for (const item of value) {
      if (
        !isRecord(item) ||
        typeof item.id !== 'string' ||
        typeof item.selector !== 'string' ||
        !item.id ||
        !item.selector ||
        ids.has(item.id)
      )
        return { ok: false }
      ids.add(item.id)
      specs.push({ id: item.id, selector: item.selector, text: typeof item.text === 'string' ? item.text : undefined })
    }
    clearWatch()
    const unmatchedIds: string[] = []
    const originalText = new Map<string, string>()
    const matchedElements = new Set<HTMLElement | ParagraphTarget>()
    for (const spec of specs) {
      const element = matchElement(spec.selector, spec.text)
      if (!element || matchedElements.has(element) || (spec.text !== undefined && textOf(element) !== normalizeSource(spec.text))) {
        unmatchedIds.push(spec.id)
        continue
      }
      matchedElements.add(element)
      targets.set(spec.id, element)
      originalText.set(spec.id, textOf(element))
    }

    let frame = 0
    let mutationTimer: number | undefined
    const updateActive = () => {
      frame = 0
      checkLocation()
      if (!snapshot) return
      if (selectedId) {
        const selected = targets.get(selectedId)
        if (selected?.isConnected) {
          // A site can replace the DOM node without changing its text. Restore
          // the explicit selection on the new node instead of returning early.
          if (activeId !== selectedId || !selected.classList.contains('scrollfact-active')) activate(selectedId)
          return
        }
      }
      const middle = window.innerHeight * 0.45
      let bestId: string | null = null
      let bestDistance = Infinity
      for (const [id, element] of targets) {
        if (
          !element.isConnected ||
          !element.getClientRects().length ||
          getComputedStyle(element instanceof ParagraphTarget ? element.element : element).visibility === 'hidden'
        )
          continue
        const rect = element.getBoundingClientRect()
        if (
          rect.bottom <= 0 ||
          rect.top >= window.innerHeight ||
          rect.right <= 0 ||
          rect.left >= window.innerWidth - panelOffset
        )
          continue
        // Distance to the visible paragraph's interval, with its midpoint as a tiebreaker.
        const distance =
          Math.max(rect.top - middle, middle - rect.bottom, 0) * 1000 +
          Math.abs((rect.top + rect.bottom) / 2 - middle)
        if (distance < bestDistance) {
          bestDistance = distance
          bestId = id
        }
      }
      if (bestId === activeId) return
      activate(bestId)
    }
    const schedule = () => {
      if (!frame) frame = window.requestAnimationFrame(updateActive)
    }
    const resumeFollowing = (event: Event) => {
      if (event.composedPath().some(node => node instanceof HTMLElement && node.id === 'scrollfact-root')) return
      if (event instanceof KeyboardEvent) {
        if (!['ArrowDown', 'ArrowUp', 'PageDown', 'PageUp', 'Home', 'End', ' '].includes(event.key)) return
        if (event.target instanceof HTMLElement && event.target.closest('input, textarea, select, [contenteditable]')) return
      }
      selectedId = null
      schedule()
    }
    for (const type of ['wheel', 'touchstart', 'pointerdown', 'keydown'])
      window.addEventListener(type, resumeFollowing, { capture: true, passive: true })
    const observer = new MutationObserver(() => {
      window.clearTimeout(mutationTimer)
      mutationTimer = window.setTimeout(() => {
        checkLocation()
        if (!snapshot) return
        for (const spec of specs) {
          if (!originalText.has(spec.id)) continue
          const element = matchElement(spec.selector, spec.text)
          const previous = targets.get(spec.id)
          if (element && textOf(element) !== originalText.get(spec.id)) {
            resetSnapshot()
            emit({ type: MessageType.documentChanged })
            return
          }
          if (previous !== element) {
            previous?.classList.remove('scrollfact-active')
            if (element) targets.set(spec.id, element)
            else targets.delete(spec.id)
            activeId = null
          }
        }
        schedule()
      }, 150)
    })
    observer.observe(document.body, {
      childList: true,
      subtree: true,
      characterData: true,
    })
    window.addEventListener('scroll', schedule, { capture: true, passive: true })
    window.addEventListener('resize', schedule)
    window.addEventListener('popstate', checkLocation)
    window.addEventListener('hashchange', checkLocation)
    stopWatch = () => {
      for (const type of ['wheel', 'touchstart', 'pointerdown', 'keydown'])
        window.removeEventListener(type, resumeFollowing, true)
      observer.disconnect()
      window.clearTimeout(mutationTimer)
      window.cancelAnimationFrame(frame)
      window.removeEventListener('scroll', schedule, true)
      window.removeEventListener('resize', schedule)
      window.removeEventListener('popstate', checkLocation)
      window.removeEventListener('hashchange', checkLocation)
    }
    // Do not jump past the overall gauge until the reader actually scrolls the source.
    return { ok: true, unmatchedIds }
  }

  function setPageOffset(width: number) {
    panelOffset = width
    document.documentElement.style.setProperty(
      '--scrollfact-offset',
      `${width}px`,
    )
    document.documentElement.classList.toggle('scrollfact-open', width > 0)
  }

  function closePanel() {
    panelGeneration += 1
    detachPanel?.()
    detachPanel = null
    document.getElementById('scrollfact-root')?.remove()
    setPageOffset(0)
    resetSnapshot()
  }

  function clampWidth(width: number) {
    const min = Math.min(host.minimumPanelWidth ?? 320, Math.max(200, window.innerWidth - 48))
    const max = Math.max(min, Math.round(window.innerWidth * 0.7))
    return Math.min(max, Math.max(min, width))
  }

  async function openPanel() {
    if (document.getElementById('scrollfact-root')) return
    const generation = ++panelGeneration
    const saved = await host.loadSettings()
    if (
      generation !== panelGeneration ||
      document.getElementById('scrollfact-root')
    )
      return
    let width = clampWidth(
      isRecord(saved) &&
        typeof saved.width === 'number' &&
        Number.isFinite(saved.width)
        ? saved.width
        : 420,
    )
    let collapsed = false
    const root = document.createElement('div')
    root.id = 'scrollfact-root'
    root.dataset.scrollfactRoot = 'true'
    const shadow = root.attachShadow({ mode: host.shadowMode ?? 'closed' })
    const reader = new URL(host.panelUrl, location.href).pathname.endsWith('/reader.html')
    let tool = 'analysis'
    let selectClosed = false
    shadow.innerHTML = `<style>
      :host { all: initial; position: fixed !important; inset: 0 0 0 auto !important; height: 100dvh !important; z-index: 2147483646 !important; background: #ffffff !important; box-shadow: -8px 0 30px #2034280c !important; }
      .shell { display: flex; height: 100%; width: 100%; font-family: sans-serif; }
      .handle { width: 7px; flex-shrink: 0; border: 0; border-left: 1px solid #dfe7db; background: #edf2e9; cursor: ew-resize; touch-action: none; padding: 0; }
      .body { flex: 1; min-width: 0; display: flex; flex-direction: column; }
      .tools { height: 20px; flex-shrink: 0; display: flex; align-items: center; justify-content: flex-end; gap: 4px; border-bottom: 1px solid #edf0f4; background: #ffffff; padding: 0 8px; }
      .tools button { border: 0; background: transparent; color: #929bab; padding: 2px 6px; font: 11px sans-serif; cursor: pointer; }
      iframe { flex: 1; min-height: 0; width: 100%; border: 0; }
      .expand { display: none; width: 44px; height: 100%; border: 0; background: #375fa8; color: #fff; writing-mode: vertical-rl; font: 600 12px sans-serif; letter-spacing: 2px; cursor: pointer; }
      :host(.collapsed) .body, :host(.collapsed) .handle { display: none; }
      :host(.collapsed) .expand { display: block; }
      button:focus-visible { outline: 2px solid #288563; outline-offset: -2px; }
      ${reader ? bookmarkStyles : ''}
      .bookmark-tabs { position:absolute; right:100%; transition:none; --color-accent:#2563eb; font:14px sans-serif }
      .bookmark-tab { box-sizing:border-box; cursor:pointer }
      :host(.night) .bookmark-tab { filter:brightness(.82) }
      :host(.reader) .handle { width:4px; background:transparent;border-color:#e2e8f0 }
      :host(.reader) .tools,:host(.reader) .expand { display:none }
      @media(prefers-reduced-motion:reduce){.bookmark-tabs *{transition:none!important}}
    </style>${reader ? '<div class="layout">'+bookmarks+'</div>' : ''}<div class="shell"><button class="handle" aria-label="패널 너비 조절. 좌우 방향키로 조절할 수 있습니다."></button><div class="body"><div class="tools"><button class="collapse" aria-label="패널 접기">접기 −</button><button class="close" aria-label="패널 닫기">닫기 ×</button></div><iframe title="ScrollFact 분석 패널"></iframe></div><button class="expand" aria-label="ScrollFact 패널 펼치기">SCROLLFACT</button></div>`
    const frame = shadow.querySelector('iframe')!
    host.onFrameMount?.(frame)
    frame.src = host.panelUrl
    const handle = shadow.querySelector<HTMLButtonElement>('.handle')!
    const persist = () => {
      host.saveSettings({ width })
    }
    root.classList.toggle('reader',reader)
    const buttons = Array.from(shadow.querySelectorAll<HTMLButtonElement>('.bookmark-tab'))
    const names = ['analysis','opinions','settings']
    const sync = () => {
      buttons.forEach((button,i)=>{
        const active = !collapsed && names[i] === tool
        button.classList.toggle('is-active',active)
        button.setAttribute('aria-selected',String(active))
        button.setAttribute('aria-controls','reader-pane')
      })
    }
    frame.id = 'reader-pane'
    const apply = () => {
      sync()
      root.classList.toggle('collapsed', collapsed)
      shadow.querySelector('.layout')?.classList.toggle('reader-closed',collapsed)
      const size = collapsed ? (reader ? 0 : 44) : width
      if (reader && activeId) targets.get(activeId)?.classList.toggle('scrollfact-active', !collapsed)
      root.style.setProperty('width', size+'px', 'important')
      setPageOffset(size)
    }
    shadow.querySelector('.collapse')!.addEventListener('click', () => {
      collapsed = true
      apply()
    })
    shadow.querySelector('.expand')!.addEventListener('click', () => {
      collapsed = false
      width = clampWidth(width)
      apply()
    })
    shadow.querySelector('.close')!.addEventListener('click', closePanel)
    const panelUrl = new URL(host.panelUrl, location.href)
    const origin = panelUrl.protocol === 'chrome-extension:' ? 'chrome-extension://' + panelUrl.host : panelUrl.origin
    const sendTool = (id?:string) => frame.contentWindow?.postMessage({type:'sf-tool',tool,id},origin)
    const show = (next:string,id?:string) => {
      collapsed = false
      tool = next
      apply()
      sendTool(id)
    }
    buttons.forEach((button,i)=>button.addEventListener('click',()=>{
      if (!collapsed && tool === names[i]) { collapsed = true; apply() }
      else show(names[i])
    }))
    const receive = (event:MessageEvent) => {
      if (event.source !== frame.contentWindow || event.origin !== origin || event.data?.type !== 'sf-reader-state') return
      tool = event.data.tool === 'about' ? 'analysis' : event.data.tool
      selectClosed = event.data.select === true
      root.classList.toggle('night',event.data.dark === true)
      sync()
    }
    const selectSource = (event:MouseEvent) => {
      if ((collapsed || tool !== 'analysis') && !selectClosed) return
      if (event.defaultPrevented || event.button || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey ||
          !(event.target instanceof Element) || event.target.closest('a,button,input,textarea,select,[contenteditable],[role=button]') ||
          !window.getSelection()?.isCollapsed) return
      for (const [id,target] of targets) {
        const element = target instanceof ParagraphTarget ? target.element : target
        if (!element.contains(event.target)) continue
        if (target instanceof ParagraphTarget && !Array.from(target.getClientRects()).some(rect =>
          event.clientX >= rect.left && event.clientX <= rect.right && event.clientY >= rect.top && event.clientY <= rect.bottom)) continue
        show(id.startsWith('comment-') ? 'opinions' : 'analysis',id)
        selectedId = id
        activate(id,true)
        break
      }
    }
    if (reader) {
      frame.addEventListener('load',()=>sendTool())
      window.addEventListener('message',receive)
      document.addEventListener('click',selectSource)
    }
    let dragging = false
    handle.addEventListener('pointerdown', (event) => {
      if (event.button !== 0) return
      dragging = true
      handle.setPointerCapture(event.pointerId)
      frame.style.pointerEvents = 'none'
    })
    handle.addEventListener('pointermove', (event) => {
      if (!dragging) return
      width = clampWidth(window.innerWidth - event.clientX)
      apply()
    })
    const stopDrag = () => {
      dragging = false
      frame.style.pointerEvents = ''
      persist()
    }
    handle.addEventListener('pointerup', stopDrag)
    handle.addEventListener('pointercancel', stopDrag)
    handle.addEventListener('lostpointercapture', stopDrag)
    handle.addEventListener('keydown', (event) => {
      if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
      event.preventDefault()
      width = clampWidth(width + (event.key === 'ArrowLeft' ? 24 : -24))
      apply()
      persist()
    })
    const onResize = () => {
      width = clampWidth(width)
      apply()
    }
    window.addEventListener('resize', onResize)
    detachPanel = () => {
      window.removeEventListener('resize', onResize)
      window.removeEventListener('message',receive)
      document.removeEventListener('click',selectSource)
    }
    document.documentElement.append(root)
    apply()
  }

  const detachMessages = host.listen((message: unknown, sendResponse) => {
      if (!isRecord(message)) return
      if (message.type === MessageType.togglePanel) {
        if (document.getElementById('scrollfact-root')) closePanel()
        else void openPanel()
      }
      if (message.type === MessageType.getPageHtml) {
        try {
          sendResponse({
            ok: true,
            payload: {
              url: location.href,
              title: document.title,
              html: serializePageHtml(),
            },
          })
        } catch {
          sendResponse({ ok: false, error: '페이지 HTML을 가져오지 못했습니다.' })
        }
      }
      if (message.type === MessageType.captureDocument) {
        try {
          sendResponse({ ok: true, snapshot: captureDocument() })
        } catch (error) {
          sendResponse({
            ok: false,
            error:
              error instanceof Error
                ? error.message
                : '페이지를 가져오지 못했습니다.',
          })
        }
      }
      if (message.type === MessageType.watchSections) {
        const watched=watchSections(message.targets,message.snapshotId)
        const info=message.replyAnalysis
        if(watched.ok && host.setReplyContext && isRecord(info) && Array.isArray(message.targets)
          && Array.isArray(info.blocks) && Array.isArray(info.perspectives)
          && Array.isArray(info.passageIds) && Array.isArray(info.commentIds)){
          const rows=message.targets.filter(t=>typeof t.text==='string' && targets.has(t.id))
          const passages=new Set(info.passageIds),comments=new Set(info.commentIds)
          const data:ReaderLink={passages:rows.filter(t=>passages.has(t.id)),comments:rows.filter(t=>comments.has(t.id)),
            blocks:info.blocks,perspectives:info.perspectives,
            contextLinks:Array.isArray(info.contextLinks)?info.contextLinks.filter((v:unknown):v is {from:string;to:string}=>isRecord(v)&&typeof v.from==='string'&&typeof v.to==='string'&&passages.has(v.from)&&passages.has(v.to)):[]}
          const url=location.href
          // Keep the analysis available after closing the panel. Recheck every source on use.
          host.setReplyContext((field,draft)=>location.href!==url?visibleContext(field):
            linkedContext(data,field,draft,(selector,text)=>{
              const node=matchElement(selector,text)
              return node?{element:node instanceof ParagraphTarget?node.element:node,text:textOf(node)}:null
            }))
        }
        sendResponse(watched)
      }
      if (message.type === MessageType.stopWatching) {
        resetSnapshot()
        sendResponse({ ok: true })
      }
      if (message.type === MessageType.scrollToSection) {
        checkLocation()
        const element =
          typeof message.sectionId === 'string'
            ? targets.get(message.sectionId)
            : null
        if (
          !snapshot ||
          snapshot.snapshotId !== message.snapshotId ||
          !element?.isConnected
        ) {
          sendResponse({ ok: false })
          return
        }
        selectedId = String(message.sectionId)
        activate(selectedId)
        element.scrollIntoView({
          block: 'center',
          behavior: matchMedia('(prefers-reduced-motion: reduce)').matches
            ? 'instant'
            : 'smooth',
        })
        sendResponse({ ok: true })
      }
    },
  )

  return () => { detachMessages(); closePanel() }
}
