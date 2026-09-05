import { useState } from 'react'
import type { FormEvent } from 'react'
import { ApiClientError } from '../api/client'
import { useAuth } from '../auth/AuthContext'

export function LoginPage(): React.JSX.Element {
  const { login, platformLogin, loading } = useAuth()
  const [mode, setMode] = useState<'organization' | 'platform'>('organization')
  const [organizationCode, setOrganizationCode] = useState('')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [sessionExpired] = useState(() => {
    const expired = sessionStorage.getItem('hal-erp-session-expired') === '1'
    sessionStorage.removeItem('hal-erp-session-expired')
    return expired
  })

  async function submit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault()
    if (loading) return
    setError(null)
    try {
      if (mode === 'platform') await platformLogin({ username, password })
      else await login({ organizationCode, username, password })
      setPassword('')
    } catch (caught) {
      setPassword('')
      if (caught instanceof ApiClientError && caught.details.status === 401) {
        setError(mode === 'platform' ? 'Platform kullanıcı adı veya parola hatalı.' : 'Organizasyon kodu, kullanıcı adı veya parola hatalı.')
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
            <p className="muted">{mode === 'platform' ? 'Platform yönetimi hesabınızla devam edin.' : 'Çalışma alanınıza devam etmek için bilgilerinizi girin.'}</p>
          </div>
          <div className="login-mode" role="group" aria-label="Giriş türü">
            <button type="button" className={mode === 'organization' ? 'active' : ''} onClick={() => { setMode('organization'); setError(null) }}>Organizasyon</button>
            <button type="button" className={mode === 'platform' ? 'active' : ''} onClick={() => { setMode('platform'); setError(null) }}>Platform</button>
          </div>
          {sessionExpired && <div className="form-error" role="status">Oturumunuz sona erdi. Lütfen tekrar giriş yapın.</div>}
          {mode === 'organization' && <label>
            Organizasyon kodu
            <input autoFocus autoComplete="organization" value={organizationCode}
              onChange={event => setOrganizationCode(event.target.value)} disabled={loading} required />
          </label>}
          <label>
            Kullanıcı adı
            <input autoFocus={mode === 'platform'} autoComplete="username" value={username}
              onChange={event => setUsername(event.target.value)} disabled={loading} required />
          </label>
          <label>
            Parola
            <input type="password" autoComplete="current-password" value={password}
              onChange={event => setPassword(event.target.value)} disabled={loading} required />
          </label>
          {error && <div className="form-error" role="alert">{error}</div>}
          <button className="primary-button" type="submit" disabled={loading}>
            {loading ? 'Oturum açılıyor…' : 'Oturum aç'}
          </button>
        </form>
      </section>
    </main>
  )
}
