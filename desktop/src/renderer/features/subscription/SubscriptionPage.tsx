import { useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { formatDateTime } from '../../shared/format'
import { SubscriptionStatusBadge } from './SubscriptionStatusBadge'

export function SubscriptionPage(): React.JSX.Element {
  const { currentUser, subscription, refreshSubscription } = useAuth()
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  useEffect(() => { if (!subscription && currentUser) void refreshSubscription().catch(() => setError('Abonelik bilgisi yüklenemedi.')) }, [currentUser, subscription, refreshSubscription])
  if (!currentUser) return <Navigate to="/app" replace />
  async function refresh(): Promise<void> { setLoading(true); setError(null); try { await refreshSubscription() } catch { setError('Abonelik bilgisi yüklenemedi.') } finally { setLoading(false) } }
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Organizasyon</p><h1>Abonelik Durumu</h1><p>Bu ekran salt okunurdur. Abonelik değişiklikleri yalnız platform yöneticisi tarafından yapılır.</p></div><button className="secondary-button" disabled={loading} onClick={() => void refresh()}>{loading ? 'Yenileniyor…' : 'Yenile'}</button></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    {subscription ? <><section className="form-card detail-grid"><div className="detail-item"><span>Organizasyon</span><strong>{subscription.organizationCode} · {subscription.organizationName}</strong></div><div className="detail-item"><span>Paket</span><strong>{subscription.productName}</strong></div><div className="detail-item"><span>Durum</span><SubscriptionStatusBadge status={subscription.status} /></div><div className="detail-item"><span>Başlangıç</span><strong>{formatDateTime(subscription.startsAt)}</strong></div><div className="detail-item"><span>Bitiş</span><strong>{subscription.endsAt ? formatDateTime(subscription.endsAt) : 'Süresiz'}</strong></div><div className="detail-item"><span>Son Güncelleme</span><strong>{formatDateTime(subscription.updatedAt)}</strong></div></section>{!subscription.usable && <div className="page-error" role="status"><strong>Erişim sınırlı.</strong> {subscription.blockedReason}</div>}</> : <div className="loading-state page-loading">Abonelik bilgisi yükleniyor…</div>}
  </div>
}
