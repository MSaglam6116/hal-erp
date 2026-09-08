import { useState } from 'react'
import type { FormEvent } from 'react'
import { ApiClientError } from '../api/client'
import { useAuth } from '../auth/AuthContext'

export function LoginPage(): React.JSX.Element {
  const { login, loading } = useAuth()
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
      await login({ organizationCode: organizationCode.trim(), username, password })
      setPassword('')
    } catch (caught) {
      setPassword('')
      if (caught instanceof ApiClientError && caught.details.status === 401) {
        setError('Giriş bilgileri doğrulanamadı. Lütfen bilgilerinizi kontrol edin.')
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
            <input autoFocus autoComplete="organization" value={organizationCode}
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
            <input type="password" autoComplete="current-password" maxLength={64} value={password}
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
