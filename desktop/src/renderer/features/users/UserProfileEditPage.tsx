import { useEffect, useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { useUnsavedChanges } from '../../shared/UnsavedChangesContext'
import { usersApi } from './api'
import { userError } from './shared'

interface ProfileForm { firstName: string; lastName: string; email: string }
const empty: ProfileForm = { firstName: '', lastName: '', email: '' }

export function UserProfileEditPage(): React.JSX.Element {
  const { userId } = useParams()
  const { currentUser, refreshCurrentUser } = useAuth()
  const navigate = useNavigate()
  const allowed = currentUser?.roles.includes('ORG_ADMIN') ?? false
  const [form, setForm] = useState<ProfileForm>(empty)
  const [baseline, setBaseline] = useState<string | null>(null)
  const [loadedUserId, setLoadedUserId] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  useEffect(() => {
    if (!allowed || !userId) return
    let active = true
    setLoading(true); setError(null); setForm(empty); setBaseline(null); setLoadedUserId(null)
    void usersApi.get(userId).then(user => {
      if (!active) return
      const value = { firstName: user.firstName, lastName: user.lastName, email: user.email ?? '' }
      setForm(value); setBaseline(JSON.stringify(value)); setLoadedUserId(user.id)
    }).catch(caught => { if (active) setError(userError(caught, 'Kullanıcı profili yüklenemedi.')) })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [allowed, userId])
  const dirty = useMemo(() => baseline !== null && JSON.stringify(form) !== baseline, [form, baseline])
  const { setDirty } = useUnsavedChanges(dirty)
  if (!allowed) return <Navigate to="/app" replace />
  async function submit(event: FormEvent): Promise<void> {
    event.preventDefault()
    if (!userId || loadedUserId !== userId || !form.firstName.trim() || !form.lastName.trim()) { setError('Ad ve soyad zorunludur.'); return }
    setBusy(true); setError(null)
    try {
      const updated = await usersApi.updateProfile(userId, {
        firstName: form.firstName.trim(), lastName: form.lastName.trim(), email: form.email.trim() || null
      })
      setDirty(false)
      if (updated.id === currentUser?.id) await refreshCurrentUser().catch(() => undefined)
      navigate(`/app/users/${userId}`, { replace: true })
    } catch (caught) { setError(userError(caught, 'Kullanıcı profili güncellenemedi.')) } finally { setBusy(false) }
  }
  if (loading) return <div className="loading-state page-loading">Kullanıcı profili yükleniyor…</div>
  if (!userId || loadedUserId !== userId) return <div className="feature-page"><header className="page-header"><h1>Kullanıcı Profili</h1><Link className="secondary-link" to="/app/users">Listeye Dön</Link></header>{error && <div className="page-error" role="alert">{error}</div>}</div>
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Kullanıcı Profili</p><h1>Profil Bilgilerini Düzenle</h1><p>Organizasyon ve kullanıcı adı bu işlemle değiştirilemez.</p></div><Link className="secondary-link" to={`/app/users/${userId}`}>Detaya Dön</Link></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    <form className="form-card" onSubmit={event => void submit(event)}><div className="form-grid"><label>Ad<input maxLength={100} value={form.firstName} onChange={event => setForm({ ...form, firstName: event.target.value })} required /></label><label>Soyad<input maxLength={100} value={form.lastName} onChange={event => setForm({ ...form, lastName: event.target.value })} required /></label><label>E-posta<input type="email" maxLength={150} value={form.email} onChange={event => setForm({ ...form, email: event.target.value })} /></label></div><div className="form-actions"><Link className="secondary-link" to={`/app/users/${userId}`}>Vazgeç</Link><button className="primary-button compact" disabled={busy}>{busy ? 'Kaydediliyor…' : 'Kaydet'}</button></div></form>
  </div>
}
