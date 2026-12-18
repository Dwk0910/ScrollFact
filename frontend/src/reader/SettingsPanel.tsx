import ReaderHeader from './ReaderHeader'
import { useEffect, useRef, useState, type ReactNode } from 'react'
import ProfileAccount from './ProfileAccount'
import type { Profile } from './profile'
import AiConnection from './AiConnection'
import GeminiLimits from './GeminiLimits'
import { ChevronLeft, ChevronRight, Cpu, SlidersHorizontal, Check } from 'lucide-react'

type Preferences = { dark: boolean; syncTheme: boolean; select: boolean; server: string; follow: boolean; mode: 'reader' | 'diagnostic' }
type Props = { onBack: () => void; initialPage?: Page; profile: Profile | null; updateProfile: (p: Profile | null) => void; preferences: Preferences; change: (next: Partial<Preferences>) => void; busy: boolean; checking: boolean; connection: string; saveNotice: string; checkConnection: () => Promise<void> }
type Page = 'home' | 'account' | 'ai' | 'advanced' | 'limits'
const titles: Record<Page, string> = { home: '설정', account: '계정', ai: 'AI 연결', advanced: '고급 설정', limits: 'Gemini 호출 한도' }
function Row({ icon, title, value, onClick }: { icon: ReactNode; title: string; value: string; onClick: () => void }) {
  return <button className="settings-nav-row" onClick={onClick}><span className="settings-row-icon">{icon}</span><span>{title}</span><span className="settings-value">{value}</span><ChevronRight size={15} aria-hidden="true" /></button>
}
export default function SettingsPanel({ onBack, initialPage = 'home', profile, updateProfile, preferences, change, busy, checking, connection, saveNotice, checkConnection }: Props) {
  const [page, setPage] = useState<Page>(initialPage)
  const [server, setServer] = useState(preferences.server)
  const [error, setError] = useState('')
  const title = useRef<HTMLHeadingElement>(null)
  useEffect(() => { title.current?.focus() }, [page])
  function saveServer() {
    try {
      const url = new URL(server)
      if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.search || url.hash) throw new Error()
      change({ server: url.href.replace(/\/$/, '') }); setError('')
    } catch { setError('http:// 또는 https://로 시작하는 서버 주소를 입력해 주세요.') }
  }
  return <div className="settings-page">
    {page === 'home' ? <ReaderHeader title="설정" dark={preferences.dark} titleRef={title}><button className="icon-button" aria-label="문맥 분석으로 돌아가기" onClick={onBack}><ChevronLeft size={20} /></button></ReaderHeader> : <header className="settings-header">
      <button className="icon-button" aria-label="설정으로 돌아가기" onClick={() => setPage('home')}><ChevronLeft size={20} /></button>
      <h2 ref={title} tabIndex={-1}>{titles[page]}</h2>
    </header>}
    <div className="settings-body">
      {page === 'limits' && profile?.id && <GeminiLimits key={`${profile.id}:${profile.model}`} server={preferences.server} profileId={profile.id} disabled={busy} />}
      {page === 'home' && <><p className="settings-section-label">읽기 동작</p>
        <div className="settings-group">
          <label className="settings-toggle-row">원문 스크롤 따라가기<input className="switch" type="checkbox" role="switch" checked={preferences.follow} onChange={e=>change({follow:e.target.checked})}/></label>
          <label className="settings-toggle-row">문장 선택 기능<input className="switch" type="checkbox" role="switch" checked={preferences.select} onChange={e=>change({select:e.target.checked})}/></label>
        </div><p className="settings-footnote">분석이 열려 있을 때 원문을 누르면 해당 문단으로 이동해요. 문장 선택을 켜면 패널을 접어 둔 상태에서도 열 수 있어요.</p>
        <p className="settings-section-label">화면</p><div className="settings-group">
          <label className="settings-toggle-row">시스템 테마와 동기화<input className="switch" type="checkbox" role="switch" checked={preferences.syncTheme} onChange={e=>change({syncTheme:e.target.checked})}/></label>
          {!preferences.syncTheme && <label className="settings-toggle-row">다크 모드<input className="switch" type="checkbox" role="switch" checked={preferences.dark} onChange={e=>change({dark:e.target.checked})}/></label>}
        </div><p className="settings-section-label">계정 및 실행 환경</p><div className="settings-group">
        <Row icon={<Cpu size={17} />} title="계정" value={profile?.id || '로그인'} onClick={() => setPage('account')} />
         {globalThis.chrome?.runtime?.id && <Row icon={<SlidersHorizontal size={17} />} title="Pico 다이얼" value="USB 연결" onClick={()=>void chrome.tabs.create({url:chrome.runtime.getURL('pico.html')})} />}
        <Row icon={<Cpu size={17} />} title="AI 연결" value="제공자 · 모델" onClick={() => setPage('ai')} />
        {profile?.hasKey && profile.provider === 'gemini' && <Row icon={<SlidersHorizontal size={17} />} title="Gemini 호출 한도" value="RPM · TPM" onClick={() => setPage('limits')} />}
        <Row icon={<SlidersHorizontal size={17} />} title="고급 설정" value={preferences.mode === 'reader' ? 'AI 분석' : '전송 점검'} onClick={() => setPage('advanced')} />
      </div><p className="settings-footnote">로그인하면 계정별로 설정을 불러와요.</p></>}
      {page === 'account' && <ProfileAccount key={preferences.server} server={preferences.server} profile={profile} update={updateProfile} disabled={busy} />}
      {page === 'ai' && <><AiConnection key={preferences.server} profile={profile} updateProfile={updateProfile} login={() => setPage('account')} server={preferences.server} disabled={busy} saved={checkConnection} /><p className="settings-section-label">연결된 AI</p><div className="settings-group"><div className="settings-info-row"><span>원문 통합 분석</span><span>Gemini</span></div><div className="settings-info-row"><span>연결 방식</span><span>서버 API 키</span></div><button className="settings-action-row" onClick={() => void checkConnection()} disabled={checking}>{checking ? '확인 중…' : '연결 확인'}<ChevronRight size={15} /></button></div><p className="settings-footnote connection-status" role="status">{connection}</p>
        <p className="settings-footnote">현재 화면의 원문 통합 분석은 Gemini를 사용해요. OpenAI 설정은 기존 reader API용으로 보존돼요. 연결 확인은 설정 유무만 확인하며, 실제 인증은 분석할 때 진행돼요.</p>

      </>}
      {page === 'advanced' && <><p className="settings-section-label">실행 모드</p><div className="settings-group settings-radio-group" role="radiogroup" aria-label="실행 모드">
        {(['reader', 'diagnostic'] as const).map(mode => <label className="settings-radio-row" key={mode}><input type="radio" name="execution-mode" value={mode} checked={preferences.mode === mode} disabled={busy} onChange={() => change({ mode })} /><span>{mode === 'reader' ? 'AI 분석' : '페이지 전송 점검'}</span>{preferences.mode === mode && <Check size={17} aria-hidden="true" />}</label>)}
      </div><p className="settings-footnote">{preferences.mode === 'reader' ? '현재 페이지의 본문·댓글·이미지를 Gemini로 분석해요. 외부 사실 확인은 실행하지 않아요.' : '페이지 전송과 문단 추출만 확인해요. AI를 호출하지 않아요.'}</p>
        <label className="settings-section-label" htmlFor="server">서버 주소</label><div className="settings-group settings-server"><input id="server" type="url" value={server} disabled={busy} spellCheck={false} onChange={e => setServer(e.target.value)} /><button disabled={busy || server === preferences.server} onClick={saveServer}>적용</button></div>{error && <p className="settings-footnote settings-error" role="alert">{error}</p>}<p className="settings-footnote">현재 페이지를 처리할 서버 주소예요. 분석 중에는 변경할 수 없어요.</p>
      </>}
      <p className="settings-save-notice" role="status">{saveNotice}</p>
    </div>
  </div>
}
