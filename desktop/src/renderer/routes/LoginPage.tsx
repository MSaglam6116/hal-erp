import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { ApiClientError } from '../api/client'
import { useAuth } from '../auth/AuthContext'

const REMEMBER_KEY = 'hal-erp-remembered-login'

interface RememberedLogin { organizationCode: string; username: string }

/** Only the organization code and user name are ever remembered; the password is never stored. */
function readRemembered(): RememberedLogin | null {
  try {
    const raw = localStorage.getItem(REMEMBER_KEY)
    const parsed: unknown = raw ? JSON.parse(raw) : null
    if (parsed && typeof parsed === 'object') {
      const { organizationCode, username } = parsed as Partial<RememberedLogin>
      if (typeof organizationCode === 'string' && typeof username === 'string') return { organizationCode, username }
    }
  } catch { /* storage unavailable or corrupt: start empty */ }
  return null
}

function writeRemembered(value: RememberedLogin | null): void {
  try {
    if (value) localStorage.setItem(REMEMBER_KEY, JSON.stringify(value)); else localStorage.removeItem(REMEMBER_KEY)
  } catch { /* storage unavailable */ }
}

export function LoginPage(): React.JSX.Element {
  const { login, loading } = useAuth()
  const [remembered] = useState(readRemembered)
  const [organizationCode, setOrganizationCode] = useState(remembered?.organizationCode ?? '')
  const [username, setUsername] = useState(remembered?.username ?? '')
  const [rememberMe, setRememberMe] = useState(true)
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [showPassword, setShowPassword] = useState(false)
  // Too many failed attempts: the server tells us how long to wait, and we count it down on screen.
  const [lockedUntil, setLockedUntil] = useState<number | null>(null)
  const [secondsLeft, setSecondsLeft] = useState(0)
  const [sessionExpired] = useState(() => {
    const expired = sessionStorage.getItem('hal-erp-session-expired') === '1'
    sessionStorage.removeItem('hal-erp-session-expired')
    return expired
  })

  useEffect(() => {
    if (lockedUntil === null) return
    const tick = (): void => {
      const remaining = Math.max(0, Math.ceil((lockedUntil - Date.now()) / 1000))
      setSecondsLeft(remaining)
      if (remaining === 0) { setLockedUntil(null); setError(null) }
    }
    tick()
    const timer = window.setInterval(tick, 250)
    return () => window.clearInterval(timer)
  }, [lockedUntil])

  const locked = lockedUntil !== null && secondsLeft > 0

  async function submit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault()
    if (loading || locked) return
    setError(null)
    try {
      await login({ organizationCode: organizationCode.trim(), username, password })
      writeRemembered(rememberMe ? { organizationCode: organizationCode.trim(), username: username.trim() } : null)
      setPassword('')
    } catch (caught) {
      setPassword('')
      if (caught instanceof ApiClientError && caught.details.status === 401) {
        setError('Giriş bilgileri doğrulanamadı. Lütfen bilgilerinizi kontrol edin.')
      } else if (caught instanceof ApiClientError && caught.details.status === 429) {
        const wait = Number(caught.details.details?.retryAfterSeconds)
        setLockedUntil(Date.now() + (Number.isFinite(wait) && wait > 0 ? wait : 30) * 1000)
        setError('Çok fazla hatalı giriş denemesi yapıldı.')
      } else if (caught instanceof ApiClientError) {
        setError(caught.details.message)
      } else {
        setError('Oturum açılamadı. Lütfen tekrar deneyin.')
      }
    }
  }

  return (
    <main className="login-page">
      <section className="login-brand" aria-label="HAL ERP">
        <div className="brand-mark">HAL</div>
        <p className="eyebrow">Ticari operasyon yönetimi</p>
        <h1>İşletmenizin akışı tek bir masaüstünde.</h1>
        <p className="brand-copy">Mal kabulden satışa, stoktan cari hesaba uzanan güvenli ve izlenebilir ERP deneyimi.</p>
      </section>
      <section className="login-panel">
        <form className="login-card" onSubmit={submit}>
          <div>
            <p className="eyebrow">HAL ERP</p>
            <h2>Oturum açın</h2>
            <p className="muted">Çalışma alanınıza devam etmek için bilgilerinizi girin.</p>
          </div>
          {sessionExpired && <div className="form-error" role="status">Oturumunuz sona erdi. Lütfen tekrar giriş yapın.</div>}
          <label>
            Organizasyon kodu
            <input autoFocus={!remembered} autoComplete="organization" value={organizationCode}
              maxLength={50} onChange={event => setOrganizationCode(event.target.value)} disabled={loading}
              aria-describedby="organization-code-help" />
            <small id="organization-code-help" className="muted">Hesabınıza organizasyon kodu verilmediyse boş bırakın.</small>
          </label>
          <label>
            Kullanıcı adı
            <input autoComplete="username" maxLength={100} value={username}
              onChange={event => setUsername(event.target.value)} disabled={loading} required />
          </label>
          <label>
            Parola
            <span className="password-field">
              <input autoFocus={!!remembered} type={showPassword ? 'text' : 'password'} autoComplete="current-password" maxLength={64} value={password}
                onChange={event => setPassword(event.target.value)} disabled={loading} required />
              <button type="button" className="password-toggle" aria-pressed={showPassword}
                aria-label={showPassword ? 'Parolayı gizle' : 'Parolayı göster'} title={showPassword ? 'Parolayı gizle' : 'Parolayı göster'}
                onClick={() => setShowPassword(value => !value)}>
                <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                  <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" />
                  <circle cx="12" cy="12" r="3" />
                  {showPassword && <path d="M3 3l18 18" />}
                </svg>
              </button>
            </span>
          </label>
          <label className="remember-row">
            <input type="checkbox" checked={rememberMe} onChange={event => setRememberMe(event.target.checked)} disabled={loading} />
            <span>Kullanıcı adımı bu bilgisayarda hatırla</span>
          </label>
          {locked
            ? <div className="form-error" role="alert">Çok fazla hatalı giriş denemesi yapıldı. Tekrar denemek için <strong>{secondsLeft} sn</strong> bekleyin.</div>
            : error && <div className="form-error" role="alert">{error}</div>}
          <button className="primary-button" type="submit" disabled={loading || locked}>
            {loading ? 'Oturum açılıyor…' : locked ? `Tekrar denemek için ${secondsLeft} sn` : 'Oturum aç'}
          </button>
        </form>
      </section>
    </main>
  )
}
