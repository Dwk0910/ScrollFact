import { destination } from '../pico/protocol'
import { originalInterventions } from './interventions'
import { StrictMode, useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { flushSync } from 'react-dom'
import { createTabTransition } from './tabTransition'
import { createRoot } from 'react-dom/client'
import { ChevronLeft, ChevronRight, ChevronDown, ExternalLink, MessageSquare, AlignLeft, ArrowRight, Settings2, CircleHelp, RotateCcw, Check } from 'lucide-react'
import ReaderHeader from './ReaderHeader'
import { useUpload } from './useUpload'
import { isRecord } from '../types'
import { originalReaderView, type ReaderCheck } from '../api/analyze'
import './style.css'
import './reading.css'
import './design.css'
import '../theme/dark.css'
import './theme.css'
import './motion.css'
import SettingsPanel from './SettingsPanel'
import ReaderMarkdown from './ReaderMarkdown'
import LoadingProgress from './LoadingProgress'
import ReadingFlow from './ReadingFlow'
import {useResearch} from './useResearch'
import Perspectives from './Perspectives'
import { asProfile, profileRequest, type Profile } from './profile'

const labels: Record<ReaderCheck['status'], string> = { supported: '자료와 일치', contradicted: '자료와 불일치', contested: '근거가 엇갈림', needs_verification: '확인되지 않음', opinion: '의견·제안' }
type Preferences = { dark: boolean; syncTheme: boolean; select: boolean; server: string; follow: boolean; mode: 'reader' | 'diagnostic' }
const defaults: Preferences = { dark:false, syncTheme:true, select:false, server: import.meta.env.VITE_API_BASE_URL || 'http://127.0.0.1:8080', follow: true, mode: 'reader' }
function loadPreferences(): Preferences {
  try {
    const p: unknown = JSON.parse(localStorage.getItem('scrollfact.reader.preferences') || 'null')
    if (isRecord(p)) return { dark: p.dark === true, syncTheme: p.syncTheme !== false, select: p.select === true, server: typeof p.server === 'string' ? p.server : defaults.server, follow: typeof p.follow === 'boolean' ? p.follow : true, mode: p.mode === 'diagnostic' ? 'diagnostic' : 'reader' }
  } catch { /* Storage may be unavailable; use session defaults. */ }
  return defaults
}

export default function Reader() {
  const [preferences, setPreferences] = useState(loadPreferences)
  const [systemDark, setSystemDark] = useState(() => matchMedia('(prefers-color-scheme: dark)').matches)
  const dark = preferences.syncTheme ? systemDark : preferences.dark
  useEffect(() => {
    const media = matchMedia('(prefers-color-scheme: dark)')
    const update = () => setSystemDark(media.matches)
    media.addEventListener('change', update)
    const sync = (event: StorageEvent) => {
      if (event.key !== 'scrollfact.reader.preferences') return
      const saved = loadPreferences()
      setPreferences(previous => ({...previous, dark:saved.dark, syncTheme:saved.syncTheme}))
    }
    window.addEventListener('storage',sync)
    return () => {media.removeEventListener('change', update);window.removeEventListener('storage',sync)}
  }, [])
  useEffect(() => {
    if (typeof chrome !== 'undefined' && chrome.storage?.local) {
      void chrome.storage.local.set({ 'scrollfact.replyGuard.server': preferences.server })
    }
  }, [preferences.server])
  const [profile, setProfile] = useState<Profile | null>(null)
  const { analysisServer, prepared, result, commentCollection, livePreview, atStart, busy, startedAt, responseStarted, notice, resumable, active, progress, upload, cancel, jump, jumpSource, applyResearch, inExtension } = useUpload(preferences.follow, JSON.stringify([profile?.id, profile?.provider, profile?.model, preferences.server, preferences.mode]))
  const [boundary,setBoundary] = useState(false)
  const [opinionCount, setOpinionCount] = useState(0)
  const [view, commitView] = useState<'opinions' | 'about' | 'settings' | null>(null)
  const [tabTransition] = useState(() => createTabTransition<typeof view>(null, next => {
    flushSync(() => commitView(next))
  }))
  const setView = useCallback((next: typeof view, animate = true) => tabTransition.change(next, animate), [tabTransition])
  useEffect(() => () => tabTransition.cancel(), [tabTransition])
  useEffect(() => {
    if (!busy && !responseStarted && view === 'opinions') setView(null)
  }, [busy, responseStarted, view, setView])
  const [settingsPage, setSettingsPage] = useState<'home' | 'ai'>('home')
  const [connection, setConnection] = useState('연결 상태를 확인해 주세요')
  const [checking, setChecking] = useState(false)
  const [saveNotice, setSaveNotice] = useState('')
  const dialog = useRef<HTMLDialogElement>(null)
  const connectionTask = useRef<AbortController | null>(null)
  useEffect(() => {
    if (busy || !result || !inExtension || (view && view !== 'opinions')) return
    function turn(event: Event) {
      const delta = (event as CustomEvent<number>).detail
      if (view === 'opinions') {
        window.dispatchEvent(new CustomEvent('sf-opinion-turn',{detail:delta}))
      } else {
        const next = destination(atStart ? -1 : active, delta, result!.passages.length)
        if (next >= 0 && (atStart || next !== active)) void jump(next)
      }
    }
    window.addEventListener('sf-pico-turn',turn)
    return () => window.removeEventListener('sf-pico-turn',turn)
  }, [active, atStart, busy, inExtension, jump, result, view])
  const passage = result?.passages[active]
  const original = result?.kind === 'original' ? result : null
  const analysis = original ? originalReaderView(original) : result?.kind === 'reader' ? result : null
  const unit = original?.readingUnits.find(u => u.sourceIds.includes(passage?.id || ''))
  const block = analysis?.blocks.find(b => b.id === passage?.id)
  const interventions=original?originalInterventions(original):null
  const checks=block?.checks.flatMap(c=>!interventions?[c]:interventions.sentences.filter(s=>s.sourceId===block.id&&s.status===c.status&&c.quote.includes(s.quote)).map(s=>({...c,quote:s.quote})))||[]
  useLayoutEffect(() => {
    if (view) { dialog.current?.showModal(); dialog.current?.scrollTo(0,0) }
    else dialog.current?.close()
  }, [view])
  useEffect(() => () => connectionTask.current?.abort(), [])
  function applyProfile(p: Profile | null) {
    setProfile(p)
    if (p?.id) {
      setPreferences(previous => {
        const updated = { ...previous, follow: p.follow, mode: p.mode }
        try { localStorage.setItem('scrollfact.reader.preferences', JSON.stringify(updated)) } catch { /* Session state still applies. */ }
        return updated
      })
    }
  }
  useEffect(() => {
    const controller = new AbortController()
    void profileRequest(preferences.server, 'profile', undefined, controller.signal)
      .then(data => { if (!controller.signal.aborted) applyProfile(asProfile(data)) })
      .catch(() => { if (!controller.signal.aborted) setProfile(null) })
    return () => controller.abort()
  }, [preferences.server])
  function change(next: Partial<Preferences>) {
    if (profile?.id && (next.follow !== undefined || next.mode !== undefined)) {
      void profileRequest(preferences.server, 'profile/preferences', { id: profile.id, follow: next.follow ?? preferences.follow, mode: next.mode ?? preferences.mode })
        .then(data => { applyProfile(asProfile(data)); setSaveNotice('계정에 설정을 저장했어요') })
        .catch(e => setSaveNotice(e instanceof Error ? e.message : '설정을 저장하지 못했어요'))
      return
    }
    changeLocal(next)
  }
  function changeLocal(next: Partial<Preferences>) {
    const updated = { ...preferences, ...next }
    setPreferences(updated)
    try { localStorage.setItem('scrollfact.reader.preferences', JSON.stringify(updated)); setSaveNotice('설정을 저장했어요') }
    catch { setSaveNotice('저장 공간을 사용할 수 없어 이번 패널에서만 적용돼요') }
    if (next.server !== undefined) { connectionTask.current?.abort(); setChecking(false); setConnection('새 서버의 연결 상태를 확인해 주세요') }
  }
  async function checkConnection() {
    connectionTask.current?.abort()
    const task = new AbortController(); connectionTask.current = task
    setChecking(true)
    try {
      const url = new URL(preferences.server)
      if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.search || url.hash) throw new Error('서버 주소를 확인해 주세요')
      const response = await fetch(`${url.href.replace(/\/$/, '')}/v1/reader/status`, { signal: AbortSignal.any([task.signal, AbortSignal.timeout(10000)]), cache: 'no-store' })
      const status: unknown = await response.json()
      if (!response.ok || !isRecord(status) || typeof status.configured !== 'boolean' || typeof status.model !== 'string' || typeof status.provider !== 'string') throw new Error('연결 상태를 확인하지 못했어요')
      if (!task.signal.aborted) setConnection(status.configured ? `서버 설정 확인 · ${status.provider} · ${status.model} (실제 API 인증은 분석 시 확인)` : 'API 키 또는 모델이 설정되지 않았어요')
    } catch (error) { if (!task.signal.aborted) setConnection(error instanceof Error ? error.message : '서버에 연결하지 못했어요') }
    finally { if (connectionTask.current === task) setChecking(false) }
  }
  const research=useResearch(analysisServer || preferences.server,result?.kind==='original'?result.analysisId:undefined,JSON.stringify([profile?.id,profile?.model]),applyResearch,result?.kind==='original'?result:undefined)
  const start = () => void upload(preferences.server, preferences.mode)
  const [selection, setSelection] = useState<{id:string} | null>(null)
  const [embedded, setEmbedded] = useState(false)
  useEffect(() => {
    function receive(event: MessageEvent) {
      if (event.source !== window.parent || window.parent === window || event.data?.type !== 'sf-tool') return
      setEmbedded(true)
      setSelection(typeof event.data.id === "string" ? {id:event.data.id} : null)
      const tool = event.data.tool
      if (tool === 'settings') setSettingsPage('home')
      setView(tool === 'settings' || tool === 'opinions' ? tool : null, event.data.animate !== false)
    }
    window.addEventListener('message', receive)
    return () => window.removeEventListener('message', receive)
  }, [setView])
  const stage = busy ? 1 : !result || view === 'about' || view === 'settings' ? 0 : view === 'opinions' ? 3 : 2
  const emphasis = stage === 3 ? boundary : stage === 2 && !atStart && (
    !!interventions?.paragraphIds.includes(passage?.id ?? '') ||
    !!block?.checks.some(check=>['contradicted','contested','needs_verification'].includes(check.status)))
  const items = stage === 3 ? (analysis ? opinionCount : 0) : stage === 2 ? result?.passages.length : 0
  useEffect(() => {
    document.documentElement.classList.toggle('night', dark)
    document.documentElement.classList.toggle('dark-mode', dark)
    if (window.parent !== window) window.parent.postMessage({
      type: 'sf-reader-state', stage, items, emphasis, tool: view ?? 'analysis', dark, select: preferences.select, responseStarted,
    }, '*')
  }, [view, dark, preferences.select, embedded, responseStarted, stage, items, emphasis])
  useEffect(() => {
    if (!selection || (view && view !== 'opinions')) return
    const target = view === 'opinions'
      ? dialog.current?.querySelector<HTMLElement>('[data-source="' + CSS.escape(selection.id) + '"]')
      : document.querySelector<HTMLElement>('.context')
    const section = target?.closest('details')
    if (section) section.open = true
    target?.scrollIntoView({block:'nearest'})
  }, [selection, view])
  return <div className="reader-shell">
    <ReaderHeader title={!result && !responseStarted ? "" : "문맥 분석"} dark={dark}>
        {!embedded && responseStarted && <button className="icon-button" aria-label="의견 분석" onClick={() => setView('opinions')}><MessageSquare size={17}/></button>}<button className="icon-button" aria-label="설정" onClick={() => { setSettingsPage('home'); setView('settings') }}><Settings2 size={18}/></button>
        <button className="icon-button" aria-label="ScrollFact 소개" onClick={() => setView('about')}><CircleHelp size={17}/></button>
      </ReaderHeader>
    {!result && !busy && !livePreview && !responseStarted ? <main className="welcome">
      <div className="welcome-copy"><span className="eyebrow">글의 맥락과 서로의 이유를 함께</span><h1>같은 글, 다른 생각.<br />서로의 이유를 읽어요.</h1><p>읽고 있는 글의 맥락과 사람들의 의견을 함께 살펴보세요.</p><button className="primary" disabled={!inExtension} onClick={() => void upload(preferences.server, preferences.mode, resumable)}>{resumable ? '기존 분석 이어보기' : '이 페이지 분석하기'} <ArrowRight size={17} /></button>
      {preferences.mode === 'diagnostic' && <small>현재 연결 점검 모드입니다</small>}
      {!inExtension && <small>설치한 확장 프로그램에서 분석할 수 있어요</small>}
      {notice && <div className="recovery-status" role="alert"><p>{notice}</p>{/Gemini HTTP 503/.test(notice) && <button className="text-button" onClick={() => { setSettingsPage('ai'); setView('settings') }}>다른 모델 선택 <ChevronRight size={14} /></button>}</div>}
      </div><button className="about-link" onClick={() => setView('about')}><CircleHelp size={16} /> ScrollFact란?</button>
    </main> : <main className="results continuous-results">
      {prepared && <p className="collection-note">시연 모드</p>}
      {busy && <LoadingProgress progress={progress} cancel={cancel} startedAt={startedAt} />}
      {result && atStart && <div className="document-heading"><span className="eyebrow">{result && new URL(result.document.url).hostname}</span><h1>{result?.document.title}</h1><div className="result-actions"><span className="status"><Check size={13} />{analysis ? (original && (original.contextGuard?.status==='partial'||original.opinionStatus==='not_analyzed'||original.opinionStatus==='partial'||original.perspectives.some(g=>!g.overview&&g.stance!=='off_topic')||original.issues?.length) ? (busy?'남은 부분 분석 중':'분석 중단') : '분석 완료') : '서버 수신 완료'} · {result?.passages.length}개 문단</span><button className="icon-button" onClick={start} aria-label="다시 분석"><RotateCcw size={15} /></button></div></div>}
      {notice && <div className="recovery-status" role="alert"><p>{notice}</p>{/Gemini HTTP 503/.test(notice) && <button className="text-button" onClick={() => { setSettingsPage('ai'); setView('settings') }}>다른 모델 선택 <ChevronRight size={14} /></button>}</div>}
      {analysis && !original && atStart && <p className="collection-note">불러온 댓글 {analysis.comments?.length || 0}개 · 본문 이미지 {analysis.images?.length || 0}개{analysis.commentAreaDetected && !analysis.comments?.length ? ' · 댓글 영역의 내용을 먼저 불러온 뒤 다시 분석해 주세요.' : ''}</p>}
      {analysis && !original && <details className="narrative-section" open={!original} key={analysis.snapshotId}>
        <summary className="narrative-label">{original ? '글의 흐름 해설' : '문단별 해설'} <ChevronDown className="chevron" size={16}/></summary>
        <div className="overview">{analysis.passages.map((item,index) => {
          const summary = analysis.blocks.find(b => b.id === item.id)?.summary
          return summary && <details key={item.id}><summary>{index+1}문단 · {summary.replace(/[*#]/g,'').slice(0,45)}{summary.length>45?'…':''}</summary><ReaderMarkdown text={summary}/><button className="source-link" onClick={() => void jump(index)}>원문 위치 <ExternalLink size={12}/></button></details>
        })}</div>
        <p className="narrative-scope">원문을 바탕으로 한 해설이에요. 외부 사실 확인은 실행하지 않았어요. 의견은 의견 분석에서 확인하세요.</p>
      </details>}


      {(original || busy || livePreview || responseStarted) && <ReadingFlow research={research} original={original} preview={livePreview} progress={progress} busy={busy} atStart={atStart} active={active} jump={id=>void jumpSource(id)}/>}
      {result && !original && <details open className="analysis-section context"><summary className="section-title"><AlignLeft size={17} /><h2>Context Guard</h2><span>맥락 연결</span><ChevronDown className="chevron" size={16}/></summary>
        {passage ? <div key={passage.id}>
          {!original && <nav className="paragraph-navigation" aria-label="문단 이동"><span className="selected-label">선택한 문단 · {active + 1}문단</span><button className="icon-button" disabled={active === 0} onClick={() => void jump(active - 1)} aria-label="이전 문단"><ChevronLeft size={14} /></button><span>{active + 1} / {result!.passages.length}</span><button className="icon-button" disabled={active === result!.passages.length - 1} onClick={() => void jump(active + 1)} aria-label="다음 문단"><ChevronRight size={14} /></button></nav>}
          {block && <details className="guard-reading"><summary>이 대목의 흐름 해설 <ChevronDown size={14}/></summary>
          {block && <section className="reading-context"><h3>기사 맥락 <small>{active + 1}문단</small></h3>{unit ? <><h4>{unit.title}</h4>{unit.paragraphs.map((p,i) => <ReaderMarkdown key={i} text={p.text}/>)}<p className="caption">연결된 원문 {unit.sourceIds.map(id => original!.passages.findIndex(p => p.id === id)+1).join('·')}문단</p></> : <ReaderMarkdown text={block.summary} checks={block.checks} />}{Array.from(new Set(block.checks.flatMap(c => c.evidence.map(e => e.url)))).map(url => <a className="context-source" key={url} href={url} target="_blank" rel="noopener noreferrer">{new URL(url).hostname} <ExternalLink size={12} /></a>)}</section>}
          </details>}
          {!!checks.length && <details className="article-evidence"><summary><span>문장별 확인 포인트</span><ChevronDown size={16} aria-hidden="true" /></summary><ul className="paragraph-judgments">{checks.map((c, i) => <li key={i} className={`check check-${c.status}`}><span className="check-label">{labels[c.status]}</span><q className="judgment-quote">{c.quote}</q><ReaderMarkdown text={c.reason} />{c.evidence.map((e, j) => <a key={j} href={e.url} target="_blank" rel="noopener noreferrer"><span>{new URL(e.url).hostname} <ExternalLink size={11} /></span><q>{e.quote}</q></a>)}</li>)}</ul></details>}
          <details className="original"><summary><ChevronDown size={14} aria-hidden="true" />원문 보기 · {active + 1}문단</summary><blockquote>{passage.text}</blockquote><button className="source-link" onClick={() => void jump(active)}>원문 위치 <ExternalLink size={12} /></button></details>
        </div> : <p className="empty-copy">분석할 본문을 찾지 못했어요. 원문 추출 범위를 확인해야 해요.</p>}
      </details>}
      {!original && atStart && !!analysis?.images?.length && <details className="analysis-section collected-images"><summary className="section-title"><h2>본문 이미지 {analysis.images.length}개</h2><ChevronDown className="section-chevron" size={16} aria-hidden="true"/></summary>{analysis.images.map(image=><article className="opinion-entry" key={image.id}><p className="caption">{image.caption}</p>{!image.included&&<p className="notice">{image.failure || '이미지를 읽지 못했어요. 캡션만 전달했어요.'}</p>}<ReaderMarkdown text={analysis.blocks.find(b=>b.id===image.id)?.summary || ''}/><button className="source-link" onClick={()=>void jumpSource(image.id)}>이미지 원문 위치 <ExternalLink size={12}/></button></article>)}</details>}
      {result && atStart && <details className="receipt"><summary><ChevronDown size={14} aria-hidden="true" />분석 정보</summary>{analysis ? <><p>분석 엔진 · {prepared ? 'ScrollFact' : analysis.model}</p>{original ? <p>원문 {original.passages.length}문단 · 해설 {original.readingUnits.length}개 흐름 · {original.verificationStatus==='partial'?'일부 구절 외부 자료 대조':'외부 사실 확인 전'}</p> : <p>부가정보로 분류된 블록 {analysis.excludedBlocks}개</p>}<p>입력 {analysis.inputTokens.toLocaleString()} · 출력 {analysis.outputTokens.toLocaleString()} 토큰</p><p>AI 판단은 오류가 있을 수 있어요. 연결된 원문과 근거를 함께 확인해 주세요.</p></> : <p>연결 점검 결과입니다. AI 분석은 실행하지 않았어요.</p>}</details>}
    </main>}
    <dialog ref={dialog} onCancel={event => { event.preventDefault(); setView(null) }} className="sheet" aria-label={view === 'settings' ? '설정' : view === 'opinions' ? '의견 분석' : 'ScrollFact란?'}>{view === 'about' && <div className="sheet-header"><button className="icon-button" aria-label="문맥 분석으로 돌아가기" onClick={() => setView(null)}><ChevronLeft size={18}/></button><h2>ScrollFact란?</h2></div>}
      {view === 'opinions' && <><ReaderHeader title="의견 분석" dark={dark}><button className="icon-button" aria-label="설정" onClick={() => { setSettingsPage('home'); setView('settings') }}><Settings2 size={18}/></button></ReaderHeader>
        <section className="opinions">{prepared && <p className="collection-note">시연 모드</p>}{busy && <LoadingProgress progress={progress} cancel={cancel} startedAt={startedAt}/>}<h2>{analysis?.comments?.length ? '댓글에서 모은 관점' : '글에서 모은 관점'}</h2>
        {analysis ? <Perspectives onBoundary={setBoundary} onCount={setOpinionCount} issue={original?.issues?.find(i=>i.stage==='opinions')} opinionStatus={original?.opinionStatus} analysis={analysis} interpretations={original?.commentInterpretations} collection={commentCollection} labels={labels} jump={id=>{setView(null); void jumpSource(id)}}/>
          : <p className="empty-copy">{busy ? `댓글의 입장과 이유를 모으고 있어요.${progress.detail ? ` 현재 수집한 댓글은 ${progress.detail.comments}개예요.` : ''}` : result ? '연결 점검에서는 의견을 분석하지 않아요.' : '먼저 문맥 분석에서 이 페이지를 읽어 주세요.'}</p>}
        </section></>}
      {view === 'about' ? <div className="about-content"><span className="eyebrow">READ WITH CONTEXT</span><h2>같은 글,<br />다른 생각.<br /><span>이유를 읽는 시간.</span></h2><p className="about-lead">스크롤로 글의 맥락과<br />서로의 이유를 읽어요.</p><div className="about-feature"><span>01</span><h3>글의 맥락을 읽어요</h3><p>문단의 주장과 앞뒤 흐름을 살피고, 자료와 대조할 부분을 원문에 연결해 확인해요.</p></div><div className="about-feature"><span>02</span><h3>관점과 이유를 함께 봐요</h3><p>찬반이라는 한마디보다, 글에 드러난 각자의 이유를 먼저 읽어요. 의견의 차이를 사실의 오류와 구분해요.</p></div><p className="about-note">ScrollFact는 판단을 대신하지 않아요.<br />원문과 근거를 읽고 스스로 판단하도록 돕습니다.</p></div> : view === 'settings' ? <SettingsPanel onBack={() => setView(null)} initialPage={settingsPage} profile={profile} updateProfile={applyProfile} preferences={{...preferences,dark}} change={change} busy={busy} checking={checking} connection={connection} saveNotice={saveNotice} checkConnection={checkConnection} /> : null}

    </dialog>
  </div>
}
createRoot(document.getElementById('root')!).render(<StrictMode><Reader /></StrictMode>)
