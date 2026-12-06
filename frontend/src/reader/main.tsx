import { StrictMode, useEffect, useRef, useState } from 'react'
import { createRoot } from 'react-dom/client'
import { ChevronLeft, ChevronRight, ChevronDown, ExternalLink, MessageSquare, AlignLeft, ArrowRight, Settings2, CircleHelp, X, RotateCcw, Check } from 'lucide-react'
import logo from '../../../assets/branding/scrollfact-logo.png'
import { useUpload } from './useUpload'
import { isRecord } from '../types'
import { originalReaderView, type ReaderCheck } from '../api/analyze'
import './style.css'
import './reading.css'
import './design.css'
import SettingsPanel from './SettingsPanel'
import ReaderMarkdown from './ReaderMarkdown'
import LoadingProgress from './LoadingProgress'
import ContextGuard from './ContextGuard'
import Perspectives from './Perspectives'
import { asProfile, profileRequest, type Profile } from './profile'

const labels: Record<ReaderCheck['status'], string> = { supported: '자료와 일치', contradicted: '자료와 불일치', contested: '근거가 엇갈림', needs_verification: '확인하지 않음', opinion: '의견·제안' }
type Preferences = { dark: boolean; select: boolean; server: string; follow: boolean; mode: 'reader' | 'diagnostic' }
const defaults: Preferences = { dark:false, select:false, server: import.meta.env.VITE_API_BASE_URL || 'http://127.0.0.1:8080', follow: true, mode: 'reader' }
function loadPreferences(): Preferences {
  try {
    const p: unknown = JSON.parse(localStorage.getItem('scrollfact.reader.preferences') || 'null')
    if (isRecord(p)) return { dark: p.dark === true, select: p.select === true, server: typeof p.server === 'string' ? p.server : defaults.server, follow: typeof p.follow === 'boolean' ? p.follow : true, mode: p.mode === 'diagnostic' ? 'diagnostic' : 'reader' }
  } catch { /* Storage may be unavailable; use session defaults. */ }
  return defaults
}

export default function Reader() {
  const [preferences, setPreferences] = useState(loadPreferences)
  useEffect(() => {
    if (typeof chrome !== 'undefined' && chrome.storage?.local) {
      void chrome.storage.local.set({ 'scrollfact.replyGuard.server': preferences.server })
    }
  }, [preferences.server])
  const [profile, setProfile] = useState<Profile | null>(null)
  const { result, busy, notice, resumable, active, progress, upload, cancel, jump, jumpSource, inExtension } = useUpload(preferences.follow, JSON.stringify([profile?.id, profile?.provider, profile?.model, preferences.server, preferences.mode]))
  const [view, setView] = useState<'opinions' | 'about' | 'settings' | null>(null)
  const [settingsPage, setSettingsPage] = useState<'home' | 'ai'>('home')
  const [connection, setConnection] = useState('연결 상태를 확인해 주세요')
  const [checking, setChecking] = useState(false)
  const [saveNotice, setSaveNotice] = useState('')
  const dialog = useRef<HTMLDialogElement>(null)
  const connectionTask = useRef<AbortController | null>(null)
  const passage = result?.passages[active]
  const original = result?.kind === 'original' ? result : null
  const analysis = original ? originalReaderView(original) : result?.kind === 'reader' ? result : null
  const unit = original?.readingUnits.find(u => u.sourceIds.includes(passage?.id || ''))
  const block = analysis?.blocks.find(b => b.id === passage?.id)
  useEffect(() => {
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
      setView(tool === 'settings' || tool === 'opinions' ? tool : null)
    }
    window.addEventListener('message', receive)
    return () => window.removeEventListener('message', receive)
  }, [])
  useEffect(() => {
    document.documentElement.classList.toggle('night', preferences.dark)
    if (window.parent !== window) window.parent.postMessage({
      type: 'sf-reader-state', tool: view ?? 'analysis', dark: preferences.dark, select: preferences.select,
    }, '*')
  }, [view, preferences.dark, preferences.select, embedded])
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
    <header className="app-header"><div className="brand"><img className="brand-logo-svg" src={logo} alt="ScrollFact" />분석</div>
      <div className="header-actions">
        {!embedded && <><button className="icon-button" aria-label="모든 관점" onClick={() => setView('opinions')}><MessageSquare size={17}/></button><button className="icon-button" aria-label="설정" onClick={() => { setSettingsPage('home'); setView('settings') }}><Settings2 size={18}/></button></>}
        <button className="icon-button" aria-label="ScrollFact 소개" onClick={() => setView('about')}><CircleHelp size={17}/></button>
      </div></header>
    {!result && !busy ? <main className="welcome">
      <div className="welcome-copy"><span className="eyebrow">읽던 글에서, 한 걸음 더</span><h1>글의 흐름을 따라<br />필요한 해설을 읽어요.</h1><p>분석에서 문단별 해설을 읽고, 모든 관점에서 서로 다른 의견과 이유를 살펴보세요.</p><button className="primary" disabled={!inExtension} onClick={() => void upload(preferences.server, preferences.mode, resumable)}>{resumable ? '기존 분석 이어보기' : '이 페이지 분석하기'} <ArrowRight size={17} /></button>
      {preferences.mode === 'diagnostic' && <small>현재 연결 점검 모드입니다</small>}
      {!inExtension && <small>설치한 확장 프로그램에서 분석할 수 있어요</small>}
      {notice && <div className="notice" role="alert"><p>{notice}</p>{/Gemini HTTP 503/.test(notice) && <button className="text-button" onClick={() => { setSettingsPage('ai'); setView('settings') }}>다른 모델 선택 <ChevronRight size={14} /></button>}</div>}
      </div><button className="about-link" onClick={() => setView('about')}><CircleHelp size={16} /> ScrollFact란?</button>
    </main> : busy ? <LoadingProgress progress={progress} cancel={cancel} /> : <main className="results">
      <div className="document-heading"><span className="eyebrow">{result && new URL(result.document.url).hostname}</span><h1>{result?.document.title}</h1><div className="result-actions"><span className="status"><Check size={13} />{analysis ? 'AI 분석 완료' : '서버 수신 완료'} · {result?.passages.length}개 문단</span><button className="icon-button" onClick={start} aria-label="다시 분석"><RotateCcw size={15} /></button></div></div>
      {notice && <div className="notice" role="alert"><p>{notice}</p>{/Gemini HTTP 503/.test(notice) && <button className="text-button" onClick={() => { setSettingsPage('ai'); setView('settings') }}>다른 모델 선택 <ChevronRight size={14} /></button>}</div>}
      {analysis && <p className="collection-note">불러온 댓글 {analysis.comments?.length || 0}개 · 본문 이미지 {analysis.images?.length || 0}개{analysis.commentAreaDetected && !analysis.comments?.length ? ' · 댓글 영역의 내용을 먼저 불러온 뒤 다시 분석해 주세요.' : ''}</p>}
      {analysis && <details className="narrative-section" open key={analysis.snapshotId}>
        <summary className="narrative-label">{original ? '글의 흐름 해설' : '문단별 해설'} <ChevronDown className="chevron" size={16}/></summary>
        <div className="overview">{original ? original.readingUnits.map(item => <details key={item.id}><summary>{item.title}</summary>{item.paragraphs.map((p,i) => <div key={i}><ReaderMarkdown text={p.text}/><div>{p.sourceIds.map(id => <button className="source-link" key={id} onClick={() => void jumpSource(id)}>원문 {original.passages.findIndex(s => s.id === id)+1}문단 <ExternalLink size={12}/></button>)}</div></div>)}</details>) : analysis.passages.map((item,index) => {
          const summary = analysis.blocks.find(b => b.id === item.id)?.summary
          return summary && <details key={item.id}><summary>{index+1}문단 · {summary.replace(/[*#]/g,'').slice(0,45)}{summary.length>45?'…':''}</summary><ReaderMarkdown text={summary}/><button className="source-link" onClick={() => void jump(index)}>원문 위치 <ExternalLink size={12}/></button></details>
        })}</div>
        <p className="narrative-scope">원문을 바탕으로 한 해설이에요. 외부 사실 확인은 실행하지 않았어요. 의견은 모든 관점에서 확인하세요.</p>
      </details>}


      <details open className="analysis-section context"><summary className="section-title"><AlignLeft size={17} /><h2>Context Guard</h2><span>맥락 연결</span><ChevronDown className="chevron" size={16}/></summary>
        {passage ? <div key={passage.id}>
          <nav className="paragraph-navigation" aria-label="문단 이동"><span className="selected-label">선택한 문단 · {active + 1}문단</span><button className="icon-button" disabled={active === 0} onClick={() => void jump(active - 1)} aria-label="이전 문단"><ChevronLeft size={14} /></button><span>{active + 1} / {result!.passages.length}</span><button className="icon-button" disabled={active === result!.passages.length - 1} onClick={() => void jump(active + 1)} aria-label="다음 문단"><ChevronRight size={14} /></button></nav>
          {original && <ContextGuard report={original.contextGuard} passages={original.passages} active={active} jump={id=>void jumpSource(id)}/>}
          {block && <details className="guard-reading"><summary>이 대목의 흐름 해설 <ChevronDown size={14}/></summary>
          {block && <section className="reading-context"><h3>기사 맥락 <small>{active + 1}문단</small></h3>{unit ? <><h4>{unit.title}</h4>{unit.paragraphs.map((p,i) => <ReaderMarkdown key={i} text={p.text}/>)}<p className="caption">연결된 원문 {unit.sourceIds.map(id => original!.passages.findIndex(p => p.id === id)+1).join('·')}문단</p></> : <ReaderMarkdown text={block.summary} checks={block.checks} />}{Array.from(new Set(block.checks.flatMap(c => c.evidence.map(e => e.url)))).map(url => <a className="context-source" key={url} href={url} target="_blank" rel="noopener noreferrer">{new URL(url).hostname} <ExternalLink size={12} /></a>)}</section>}
          </details>}
          {block && <details className="article-evidence"><summary><span>문장별 확인 포인트</span><ChevronDown size={16} aria-hidden="true" /></summary><ul className="paragraph-judgments">{block.checks.map((c, i) => <li key={i} className={`check check-${c.status}`}><span className="check-label">{labels[c.status]}</span><q className="judgment-quote">{c.quote}</q><ReaderMarkdown text={c.reason} />{c.evidence.map((e, j) => <a key={j} href={e.url} target="_blank" rel="noopener noreferrer"><span>{new URL(e.url).hostname} <ExternalLink size={11} /></span><q>{e.quote}</q></a>)}</li>)}{!block.checks.length && <li className="empty-copy">이 문단에 표시할 구절별 판단이 없어요.</li>}</ul></details>}
          <details className="original"><summary><ChevronDown size={14} aria-hidden="true" />원문 보기 · {active + 1}문단</summary><blockquote>{passage.text}</blockquote><button className="source-link" onClick={() => void jump(active)}>원문 위치 <ExternalLink size={12} /></button></details>
        </div> : <p className="empty-copy">분석할 본문을 찾지 못했어요. 원문 추출 범위를 확인해야 해요.</p>}
      </details>
      {!!analysis?.images?.length && <details className="analysis-section collected-images"><summary className="section-title"><h2>본문 이미지 {analysis.images.length}개</h2><ChevronDown className="section-chevron" size={16} aria-hidden="true"/></summary>{analysis.images.map(image=><article className="opinion-entry" key={image.id}><p className="caption">{image.caption}</p>{!image.included&&<p className="notice">{image.failure || '이미지를 읽지 못했어요. 캡션만 전달했어요.'}</p>}<ReaderMarkdown text={analysis.blocks.find(b=>b.id===image.id)?.summary || ''}/><button className="source-link" onClick={()=>void jumpSource(image.id)}>이미지 원문 위치 <ExternalLink size={12}/></button></article>)}</details>}
      <details className="receipt"><summary><ChevronDown size={14} aria-hidden="true" />분석 정보</summary>{analysis ? <><p>AI 모델 · {analysis.model}</p>{original ? <p>원문 {original.passages.length}문단 · 해설 {original.readingUnits.length}개 흐름 · 외부 사실 확인 전</p> : <p>부가정보로 분류된 블록 {analysis.excludedBlocks}개</p>}<p>입력 {analysis.inputTokens.toLocaleString()} · 출력 {analysis.outputTokens.toLocaleString()} 토큰</p><p>AI 판단은 오류가 있을 수 있어요. 연결된 원문과 근거를 함께 확인해 주세요.</p></> : <p>연결 점검 결과입니다. AI 분석은 실행하지 않았어요.</p>}</details>
    </main>}
    <dialog ref={dialog} onCancel={() => setView(null)}  className="sheet" aria-label={view === 'settings' ? '설정' : view === 'opinions' ? '모든 관점' : 'ScrollFact란?'}>{view === 'about' && <div className="sheet-header"><h2>ScrollFact란?</h2><button className="icon-button" aria-label="닫기" onClick={() => setView(null)}><X size={18} /></button></div>}
      {view === 'opinions' && <><header className="sheet-header"><div className="brand"><img className="brand-logo-svg" src={logo} alt="ScrollFact"/>모든 관점</div><button className="icon-button" aria-label="닫기" onClick={() => setView(null)}><X size={18}/></button></header>
        <section className="opinions"><h2>{analysis?.comments?.length ? '댓글에서 모은 관점' : '글에서 모은 관점'}</h2>
        {analysis ? <Perspectives analysis={analysis} interpretations={original?.commentInterpretations} labels={labels} jump={id=>{setView(null); void jumpSource(id)}}/>
          : <p className="empty-copy">{busy ? '분석이 끝나면 관점을 확인할 수 있어요.' : result ? '연결 점검에서는 의견을 분석하지 않아요.' : '먼저 분석에서 이 페이지를 읽어 주세요.'}</p>}
        </section></>}
      {view === 'about' ? <div className="about-content"><span className="eyebrow">READ WITH CONTEXT</span><h2>같은 글,<br />다른 생각.<br /><span>이유를 읽는 시간.</span></h2><p className="about-lead">답글을 쓰기 전에,<br />상대가 왜 그렇게 말했는지.</p><div className="about-feature"><span>01</span><h3>글의 맥락을 읽어요</h3><p>문단의 주장과 앞뒤 흐름을 살피고, 자료와 대조할 부분을 원문에 연결해 확인해요.</p></div><div className="about-feature"><span>02</span><h3>관점과 이유를 함께 봐요</h3><p>찬반이라는 한마디보다, 글에 드러난 각자의 이유를 먼저 읽어요. 의견의 차이를 사실의 오류와 구분해요.</p></div><p className="about-note">ScrollFact는 판단을 대신하지 않아요.<br />원문과 근거를 읽고 스스로 판단하도록 돕습니다.</p></div> : view === 'settings' ? <SettingsPanel initialPage={settingsPage} profile={profile} updateProfile={applyProfile} preferences={preferences} change={change} busy={busy} checking={checking} connection={connection} saveNotice={saveNotice} checkConnection={checkConnection} close={() => setView(null)} /> : null}

    </dialog>
  </div>
}
createRoot(document.getElementById('root')!).render(<StrictMode><Reader /></StrictMode>)
