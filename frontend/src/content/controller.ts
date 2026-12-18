import { commentPageLink, commentCount, readComments, collectLinkedComments, type CommentPage, type CollectedComment } from './comments'
import { interventionMarks } from './interventionMarks'
import { createPanelLayoutSync, PANEL_MOTION_MS } from './panelLayout'
import bookmarks from '../reader/bookmarks.txt?raw'
import bookmarkStyles from '../reader/bookmarks.css?inline'
import launcherStyles from '../reader/launcher.css?inline'
import launcherLogo from '../../../assets/branding/scrollfact-logo.png?inline'
import darkTheme from '../theme/dark.css?inline'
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

export type ContentHandler = (message: unknown, respond: (response: unknown) => void) => boolean | void
export interface ContentHost {
  collectComments?: (url:string)=>Promise<CommentPage>
  openComment?: (comment:CollectedComment)=>Promise<void>
  startCollapsed?: boolean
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
  let captureGeneration=0
  let snapshot: { snapshotId: string; url: string } | null = null
  let stopWatch: (() => void) | null = null
  let navigationTimer: number | undefined
  let panelGeneration = 0
  let panelOffset = 0
  let detachPanel: (() => void) | null = null
  let dialState = {stage:0,items:0,emphasis:false}
  let dialVisible: (() => boolean) | null = null
  let toggleMountedPanel: ((open?: boolean) => void) | null = null
  let initialPanel: Promise<void> = Promise.resolve()
  let activeId: string | null = null
  let selectedId: string | null = null
  let targets = new Map<string, HTMLElement | ParagraphTarget>()
  let marks:ReturnType<typeof interventionMarks>|null=null
  let selective=false
  const collectedComments=new Map<string,CollectedComment>()
  const externalTargets=new Map<string,CollectedComment>()

  const emit = host.emit

  function clearWatch() {
    marks?.dispose();marks=null;selective=false
    stopWatch?.()
    stopWatch = null
    for (const element of targets.values())
      element.classList.remove('scrollfact-active')
    targets = new Map()
    externalTargets.clear()
    activeId = null
    selectedId = null
  }

  function activate(id: string | null, explicit = false) {
    activeId = id
    const linked=new Set(id?(marks?.groups.find(group=>group.includes(id))||[id]):[])
    const visible=!document.getElementById('scrollfact-root')?.classList.contains('collapsed')
    // Keep range overlays mounted while moving inside the same local group.
    for(const [key,element] of targets){
      const enabled=visible&&linked.has(key)&&(!selective||!!marks?.paragraphs.has(key))
      if(element.classList.contains('scrollfact-active')!==enabled)element.classList.toggle('scrollfact-active',enabled)
    }
    marks?.draw()
    if (snapshot) emit({
      type: MessageType.activeSectionChanged,
      snapshotId: snapshot.snapshotId,
      sectionId: id, explicit, atStart: id === null && window.scrollY <= 16,
    })
  }

  function resetSnapshot() {
    captureGeneration++
    clearWatch()
    window.clearInterval(navigationTimer)
    navigationTimer = undefined
    snapshot = null
  }

  function checkLocation() {
    if (!snapshot || snapshot.url === location.href) return
    resetSnapshot()
    // Detach old page marks on navigation; keep already received analysis visible.
  }

  async function captureDocument(): Promise<DocumentSnapshot> {
    host.setReplyContext?.(visibleContext)
    resetSnapshot()
    collectedComments.clear()
    const generation=captureGeneration
    const captureUrl=location.href
    let page:CommentPage|undefined
    const commentsUrl=commentPageLink(document)
    if(commentsUrl&&host.collectComments){
      try{page=await host.collectComments(commentsUrl)}catch{/* Retain current visible comments and disclose the collection gap. */}
    }
    if(commentsUrl&&!page){
      try{page=await collectLinkedComments(document,commentsUrl)}catch{/* Framing can be blocked by the publisher. Keep the real collection count. */}
    }
    if(commentsUrl&&!page){
      const comments=readComments(document),reportedTotal=commentCount(document)
      page={comments,collection:{loaded:comments.length,reportedTotal,partial:true,sourceUrl:captureUrl,reason:'전체 댓글 페이지를 읽지 못해 현재 화면에 열린 댓글만 분석했어요.'}}
    }
    if(generation!==captureGeneration||location.href!==captureUrl)throw new Error('댓글을 읽는 동안 원문이 바뀌었어요. 다시 분석해 주세요.')
    const html = serializeUpload(document,page?.comments,(selector,comment)=>collectedComments.set(selector,comment))
    if (new Blob([html]).size > MAX_HTML_BYTES)
      throw new Error('페이지 HTML이 20 MiB를 초과해 분석할 수 없습니다.')
    snapshot = { snapshotId: crypto.randomUUID(), url: location.href }
    navigationTimer = window.setInterval(checkLocation, 500)
    return {
      ...snapshot,
      title: document.title,
      html,
      ...(page?{commentCollection:page.collection}:commentsUrl?{commentCollection:{loaded:0,reportedTotal:null,partial:true,sourceUrl:commentsUrl,reason:'전체 댓글을 불러오지 못해 현재 페이지의 댓글만 분석했어요.'}}:{}),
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

  function watchSections(value: unknown, snapshotId: unknown, interventions?:unknown) {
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
      const remote=collectedComments.get(spec.selector)
      if(spec.id.startsWith('comment-')&&remote&&normalizeSource(remote.text)===normalizeSource(spec.text||'')){
        externalTargets.set(spec.id,remote);continue
      }
      const element = matchElement(spec.selector, spec.text)
      if (!element || matchedElements.has(element) || (spec.text !== undefined && textOf(element) !== normalizeSource(spec.text))) {
        unmatchedIds.push(spec.id)
        continue
      }
      matchedElements.add(element)
      targets.set(spec.id, element)
      originalText.set(spec.id, textOf(element))
    }

    selective=interventions!==undefined
    if(selective)marks=interventionMarks(interventions,targets,()=>!document.getElementById('scrollfact-root')?.classList.contains('collapsed'))
    let frame = 0
    let mutationTimer: number | undefined
    const updateActive = () => {
      frame = 0
      checkLocation()
      if (!snapshot) return
      if (window.scrollY <= 16) { selectedId=null;activate(null);return }
      if (selectedId) {
        const selected = targets.get(selectedId)
        if (selected?.isConnected) {
          // A site can replace the DOM node without changing its text. Restore
          // the explicit selection on the new node instead of returning early.
          if (activeId !== selectedId || ((!selective || marks?.paragraphs.has(selectedId)) && !selected.classList.contains('scrollfact-active'))) activate(selectedId)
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
            previous?.classList.remove('scrollfact-active')
            targets.delete(spec.id)
            continue
          }
          if (previous !== element) {
            previous?.classList.remove('scrollfact-active')
            if (element) targets.set(spec.id, element)
            else targets.delete(spec.id)
            activeId = null
          }
        }
        marks?.refresh()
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
    // Attach to the current reading position even when a preview arrives mid-scroll.
    schedule()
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
    toggleMountedPanel = null
    dialVisible = null
    dialState = {stage:0,items:0,emphasis:false}
    document.getElementById('scrollfact-root')?.remove()
    setPageOffset(0)
    resetSnapshot()
  }

  function clampWidth(width: number) {
    const min = Math.min(host.minimumPanelWidth ?? 320, Math.max(200, window.innerWidth - 48))
    const max = Math.max(min, Math.round(window.innerWidth * 0.7))
    return Math.min(max, Math.max(min, width))
  }

  async function openPanel(startCollapsed = false) {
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
    let collapsed = startCollapsed
    const root = document.createElement('div')
    root.id = 'scrollfact-root'
    root.dataset.scrollfactRoot = 'true'
    const shadow = root.attachShadow({ mode: host.shadowMode ?? 'closed' })
    const reader = new URL(host.panelUrl, location.href).pathname.endsWith('/reader.html')
    let tool = 'analysis'
    dialVisible = () => reader && root.isConnected && !collapsed && (tool === 'analysis' || tool === 'opinions')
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
      .bookmark-tabs,.layout.reader-closed .bookmark-tabs { position:absolute; right:100%; transition:none; --color-accent:#2563eb; font:14px sans-serif }
      .bookmark-tab { box-sizing:border-box; cursor:pointer }
      ${reader ? darkTheme.replaceAll('html.dark-mode', ':host(.night)') : ''}
      :host(.night) { background:var(--color-card)!important }
      :host(.night) .handle { border-color:var(--color-border) }
      :host(.reader) .handle { width:4px; background:transparent;border-color:#e2e8f0 }
      :host(.reader) .tools,:host(.reader) .expand { display:none }
      :host(.reader) { transform:translateX(0); transition:transform ${PANEL_MOTION_MS}ms cubic-bezier(.22,1,.36,1) }
      :host(.reader.collapsed) { transform:translateX(100%); box-shadow:none!important }
      :host(.reader.collapsed) .body { display:flex; visibility:hidden; transition:visibility 0s ${PANEL_MOTION_MS}ms }
      :host(.reader.collapsed) .handle { display:block; visibility:hidden }
      @media(prefers-reduced-motion:reduce){:host(.reader),:host(.reader.collapsed) .body,.bookmark-tabs *{transition:none!important}}
      ${reader ? launcherStyles : ''}
    </style>${reader ? '<div class="layout">'+bookmarks.replace('<div class="analysis-bookmarks">', '<div class="analysis-bookmarks"><button class="sf-launcher" type="button" aria-label="ScrollFact 열기" aria-expanded="false" aria-controls="reader-pane"><svg aria-hidden="true" class="sf-launcher-symbol" width="20" height="25" viewBox="200 145 420 505"><image href="'+launcherLogo+'" width="2172" height="724" /></svg></button>')+'</div>' : ''}<div class="shell"><button class="handle" aria-label="패널 너비 조절. 좌우 방향키로 조절할 수 있습니다."></button><div class="body"><div class="tools"><button class="collapse" aria-label="패널 접기">접기 −</button><button class="close" aria-label="패널 닫기">닫기 ×</button></div><iframe title="ScrollFact 분석 패널"></iframe></div><button class="expand" aria-label="ScrollFact 패널 펼치기">SCROLLFACT</button></div>`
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
    const launcher = shadow.querySelector<HTMLButtonElement>('.sf-launcher')
    let responseStarted = false
    const sync = () => {
      root.classList.toggle('has-response', responseStarted)
      if (launcher) {
        launcher.inert = responseStarted
        launcher.classList.toggle('is-active', !collapsed && tool === 'analysis')
        launcher.setAttribute('aria-expanded', String(!collapsed && tool === 'analysis'))
        launcher.setAttribute('aria-label', !collapsed && tool === 'analysis' ? 'ScrollFact 접기' : 'ScrollFact 열기')
      }
      buttons.forEach((button,i)=>{
        button.inert = names[i] !== 'settings' && !responseStarted
        const active = !collapsed && names[i] === tool
        button.classList.toggle('is-active',active)
        button.setAttribute('aria-selected',String(active))
        button.setAttribute('aria-controls','reader-pane')
      })
    }
    frame.id = 'reader-pane'
    const layoutSync = createPanelLayoutSync(() => {
      const transform = getComputedStyle(root).transform
      const translated = transform === 'none' ? 0 : new DOMMatrixReadOnly(transform).m41
      return Math.min(width, Math.max(0, width - translated))
    }, offset => {
      setPageOffset(offset)
      marks?.draw()
    })
    const apply = () => {
      sync()
      root.classList.toggle('collapsed', collapsed)
      shadow.querySelector('.layout')?.classList.toggle('reader-closed',collapsed)
      const size = collapsed ? (reader ? 0 : 44) : width
      // Keep the iframe's width stable while the whole panel slides offscreen.
      // Bookmarks sit outside its left edge, so remain at the viewport edge.
      root.style.setProperty('width', (reader ? width : size)+'px', 'important')
      shadow.querySelector<HTMLElement>('.body')!.inert = collapsed
      handle.tabIndex = collapsed ? -1 : 0
      if (reader && root.isConnected) layoutSync.sync(size)
      else {
        layoutSync.cancel()
        setPageOffset(size)
      }
      // Recompute source rectangles after the panel changes the page width.
      if (reader && activeId) activate(activeId)
      marks?.draw()
    }
    toggleMountedPanel = (open = false) => {
      collapsed = open ? false : !collapsed
      width = clampWidth(width)
      apply()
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
    const sendTool = (id?:string, animate = true) => frame.contentWindow?.postMessage({type:'sf-tool',tool,id,animate},origin)
    const show = (next:string,id?:string) => {
      const wasOpen = !collapsed
      collapsed = false
      tool = next
      apply()
      sendTool(id,wasOpen)
    }
    launcher?.addEventListener('click', () => {
      if (!collapsed && tool === 'analysis') { collapsed = true; apply() }
      else show('analysis')
    })
    buttons.forEach((button,i)=>button.addEventListener('click',()=>{
      if (!collapsed && tool === names[i]) { collapsed = true; apply() }
      else show(names[i])
    }))
    const receive = (event:MessageEvent) => {
      if (event.source !== frame.contentWindow || event.origin !== origin || event.data?.type !== 'sf-reader-state') return
      tool = event.data.tool === 'about' ? 'analysis' : event.data.tool
      const {stage,items} = event.data
      dialState = Number.isInteger(stage) && stage >= 0 && stage <= 3 && Number.isInteger(items) && items >= 0
        ? {stage,items,emphasis:event.data.emphasis === true} : {stage:0,items:0,emphasis:false}
      const focusOnLauncher = shadow.activeElement === launcher
      responseStarted = event.data.responseStarted === true
      selectClosed = event.data.select === true
      root.classList.toggle('night',event.data.dark === true)
      sync()
      if (responseStarted && focusOnLauncher) buttons[0]?.focus()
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
      frame.addEventListener('load',()=>sendTool(undefined,false))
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
      layoutSync.cancel()
      window.removeEventListener('resize', onResize)
      window.removeEventListener('message',receive)
      document.removeEventListener('click',selectSource)
    }
    apply()
    document.documentElement.append(root)
  }

  const detachMessages = host.listen((message: unknown, sendResponse) => {
      if (!isRecord(message)) return
      if (message.type === 'SF_PICO_STATE') {
        checkLocation()
        sendResponse(snapshot && dialVisible?.() && !document.hidden && document.hasFocus()
          ? dialState : {stage:0,items:0,emphasis:false})
        return
      }
      if (message.type === 'SF_PICO_TURN') {
        checkLocation()
        const delta = message.delta
        if (snapshot && dialVisible?.() && !document.hidden && document.hasFocus() &&
            typeof delta === 'number' && Number.isInteger(delta) && delta && Math.abs(delta) <= 24) {
          emit({type: 'SF_PICO_TURN', snapshotId: snapshot.snapshotId, delta})
          sendResponse({ok:true})
        } else sendResponse({ok:false})
        return
      }
      if (message.type === MessageType.togglePanel || message.type === MessageType.openPanel) {
        void initialPanel.then(async () => {
          if (!document.getElementById('scrollfact-root') && toggleMountedPanel) closePanel()
          if (toggleMountedPanel) toggleMountedPanel(message.type === MessageType.openPanel)
          else await openPanel()
          sendResponse({ ok: true })
        }).catch(error => {
          console.error('[ScrollFact] 패널 생성 실패:', error)
          sendResponse({ ok: false })
        })
        return true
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
        void captureDocument().then(snapshot=>sendResponse({ok:true,snapshot}),error=>sendResponse({ok:false,error:error instanceof Error?error.message:'페이지를 가져오지 못했습니다.'}))
        return true
      }
      if (message.type === MessageType.watchSections) {
        const watched=watchSections(message.targets,message.snapshotId,message.interventions)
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
      if (message.type === MessageType.updateInterventions) {
        if (!snapshot || snapshot.snapshotId !== message.snapshotId) { sendResponse({ok:false}); return }
        marks?.dispose()
        selective=true
        marks=interventionMarks(message.interventions,targets,()=>!document.getElementById('scrollfact-root')?.classList.contains('collapsed'))
        activate(activeId)
        sendResponse({ok:true})
      }
      if (message.type === MessageType.stopWatching) {
        resetSnapshot()
        sendResponse({ ok: true })
      }
      if (message.type === MessageType.scrollToSection) {
        checkLocation()
        const remote=typeof message.sectionId==='string'?externalTargets.get(message.sectionId):undefined
        if(remote&&snapshot?.snapshotId===message.snapshotId&&host.openComment){
          void host.openComment(remote).then(()=>sendResponse({ok:true}),()=>sendResponse({ok:false}));return true
        }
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

  if (host.startCollapsed) {
    initialPanel = openPanel(true).catch(error => {
      console.error('[ScrollFact] 책갈피 초기화 실패:', error)
    })
  }
  return () => { try { detachMessages() } finally { closePanel() } }
}
