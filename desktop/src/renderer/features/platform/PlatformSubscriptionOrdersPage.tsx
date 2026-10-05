import { useCallback, useEffect, useRef, useState } from 'react'
import { Navigate } from 'react-router-dom'

import { useAuth } from '../../auth/AuthContext'
import { formatDateTime } from '../../shared/format'
import { InfoTip } from '../../shared/InfoTip'
import { useNotify } from '../../shared/notifications'
import { RefreshButton } from '../../shared/RefreshButton'
import { identityKey, RouteIdentityGuard } from '../definitions/routeIdentity'
import { subscriptionDurationLabel, subscriptionMoney } from '../subscription/presentation'
import { platformApi } from './api'
import { platformError } from './shared'
import type { SubscriptionOrder, SubscriptionOrderPage, SubscriptionOrderStatus } from './types'

const statusLabels: Record<SubscriptionOrderStatus, string> = {
  AWAITING_PAYMENT: 'Ödeme bekleniyor', PAYMENT_REPORTED: 'Onay bekliyor', APPROVED: 'Onaylandı',
  REJECTED: 'Reddedildi', CANCELLED: 'İptal edildi',
}

export function PlatformSubscriptionOrdersPage(): React.JSX.Element {
  const notify = useNotify()
  const { platformUser } = useAuth()
  const [status, setStatus] = useState<SubscriptionOrderStatus | ''>('PAYMENT_REPORTED')
  const [pageNumber, setPageNumber] = useState(0)
  const [data, setData] = useState<SubscriptionOrderPage | null>(null)
  const [selected, setSelected] = useState<SubscriptionOrder | null>(null)
  const [selectedContext, setSelectedContext] = useState('')
  const [reason, setReason] = useState('')
  const [loading, setLoading] = useState(true)
  const [mutations, setMutations] = useState<ReadonlyMap<string, symbol>>(new Map())
  const mutationOwners = useRef(new Map<string, symbol>())
  const [error, setError] = useState<string | null>(null)
  const identity = useRef(new RouteIdentityGuard())
  const contextKey = identityKey(status, String(pageNumber))
  identity.current.routeTo(contextKey)
  const busy = !!selected && mutations.has(selected.id)

  const load = useCallback(async () => {
    if (!platformUser) return
    const request = identity.current.request(contextKey)
    setLoading(true); setError(null); setData(null); setSelected(null); setSelectedContext(''); setReason('')
    try {
      const result = await platformApi.subscriptionOrders(status, pageNumber)
      if (!request.isCurrent()) return
      setData(result)
      setSelected(result.content[0] ?? null)
      setSelectedContext(result.content[0] ? contextKey : '')
    } catch (caught) {
      if (request.isCurrent()) setError(platformError(caught, 'Abonelik siparişleri yüklenemedi.'))
    } finally {
      if (request.isCurrent()) setLoading(false)
    }
  }, [platformUser, status, pageNumber, contextKey])

  useEffect(() => { void load() }, [load])
  if (!platformUser) return <Navigate to="/app" replace />

  function choose(order: SubscriptionOrder): void {
    setSelected(order); setSelectedContext(contextKey); setReason('')
  }

  async function approve(): Promise<void> {
    if (!selected || selectedContext !== contextKey || mutationOwners.current.has(selected.id)) return
    const targetId = selected.id, request = identity.current.request(contextKey)
    const owner = Symbol()
    mutationOwners.current.set(targetId, owner); setMutations(new Map(mutationOwners.current)); setError(null)
    try {
      await platformApi.approveSubscriptionOrder(targetId)
      if (!request.isCurrent()) return
      notify.success('Sipariş onaylandı.')
      await load()
    } catch (caught) {
      if (request.isCurrent()) setError(platformError(caught, 'Sipariş onaylanamadı.'))
    } finally {
      if (mutationOwners.current.get(targetId) === owner) {
        mutationOwners.current.delete(targetId); setMutations(new Map(mutationOwners.current))
      }
    }
  }

  async function reject(): Promise<void> {
    if (!selected || selectedContext !== contextKey || !reason.trim() || mutationOwners.current.has(selected.id)) return
    const targetId = selected.id, rejectionReason = reason.trim(), request = identity.current.request(contextKey)
    const owner = Symbol()
    mutationOwners.current.set(targetId, owner); setMutations(new Map(mutationOwners.current)); setError(null)
    try {
      await platformApi.rejectSubscriptionOrder(targetId, rejectionReason)
      if (!request.isCurrent()) return
      notify.success('Sipariş reddedildi.')
      await load()
    } catch (caught) {
      if (request.isCurrent()) setError(platformError(caught, 'Sipariş reddedilemedi.'))
    } finally {
      if (mutationOwners.current.get(targetId) === owner) {
        mutationOwners.current.delete(targetId); setMutations(new Map(mutationOwners.current))
      }
    }
  }

  async function receipt(): Promise<void> {
    if (!selected || selectedContext !== contextKey) return
    const target = selected, request = identity.current.request(contextKey)
    try {
      const blob = await platformApi.subscriptionOrderReceipt(target.id)
      if (!request.isCurrent()) return
      const url = URL.createObjectURL(blob), anchor = document.createElement('a')
      anchor.href = url; anchor.download = target.receiptOriginalName || `${target.orderReference}-dekont`
      anchor.click(); URL.revokeObjectURL(url)
    } catch (caught) {
      if (request.isCurrent()) setError(platformError(caught, 'Dekont indirilemedi.'))
    }
  }

  return <div className="feature-page platform-page">
    <header className="page-header"><div><p className="eyebrow">Platform</p><div className="title-row"><h1>Abonelik Ödeme Talepleri</h1><RefreshButton onClick={() => void load()} loading={loading} /><InfoTip align="start" text="Tenant banka havalesi bildirimlerini inceleyip onaylayın veya gerekçeyle reddedin." /></div></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    <label className="filter-field"><span>Durum</span><select value={status} onChange={event => { setStatus(event.target.value as SubscriptionOrderStatus | ''); setPageNumber(0) }}><option value="PAYMENT_REPORTED">Onay Bekleyen</option><option value="AWAITING_PAYMENT">Ödeme Bekleyen</option><option value="APPROVED">Onaylanan</option><option value="REJECTED">Reddedilen</option><option value="CANCELLED">İptal</option><option value="">Tümü</option></select></label>
    <section className="platform-dashboard-grid">
      <div>
        <div className="table-card table-scroll">{loading ? <div className="loading-state" role="status">Siparişler yükleniyor…</div> : !data?.content.length ? <div className="empty-state"><strong>Bu durumda sipariş yok.</strong></div> : <table className="data-table"><thead><tr><th>Referans</th><th>Organizasyon</th><th>Paket</th><th>Tutar</th><th>Durum</th></tr></thead><tbody>{data.content.map(order => <tr key={order.id} onClick={() => choose(order)}><td><button className="table-link platform-table-button">{order.orderReference}</button></td><td>{order.organizationCode} · {order.organizationName}</td><td>{order.productName}</td><td>{subscriptionMoney(order.grossAmount)}</td><td>{statusLabels[order.status]}</td></tr>)}</tbody></table>}</div>
        {data && <div className="pagination-controls"><button disabled={loading || data.first} onClick={() => setPageNumber(value => value - 1)}>Önceki</button><span>Sayfa {data.number + 1}/{Math.max(1, data.totalPages)}</span><button disabled={loading || data.last} onClick={() => setPageNumber(value => value + 1)}>Sonraki</button></div>}
      </div>
      {selected && selectedContext === contextKey && <article className="form-card subscription-order-card"><div className="subscription-current-heading"><div><span className="muted">{selected.orderReference}</span><h3>{selected.organizationName}</h3></div><strong>{statusLabels[selected.status]}</strong></div><div className="subscription-detail-grid"><div><span>Paket</span><strong>{selected.productSku} · {selected.productName}</strong></div><div><span>Süre</span><strong>{subscriptionDurationLabel(selected.durationValue, selected.durationUnit)}</strong></div><div><span>Toplam</span><strong>{subscriptionMoney(selected.grossAmount)}</strong></div><div><span>Bildirim</span><strong>{selected.submittedAt ? formatDateTime(selected.submittedAt) : 'Henüz bildirilmedi'}</strong></div></div>{selected.transferDate && <p><strong>Transfer tarihi:</strong> {selected.transferDate} · <strong>Gönderen:</strong> {selected.senderAccountName || 'Belirtilmedi'}</p>}{selected.paymentNote && <p>{selected.paymentNote}</p>}{selected.receiptAvailable && <button className="secondary-button" onClick={() => void receipt()}>Dekontu İndir</button>}{selected.status === 'PAYMENT_REPORTED' && <div className="platform-review-actions"><button className="primary-button compact" disabled={busy} onClick={() => void approve()}>Onayla</button><label>Red Nedeni<textarea maxLength={1000} value={reason} onChange={event => setReason(event.target.value)} /></label><button className="danger-button" disabled={busy || !reason.trim()} onClick={() => void reject()}>Reddet</button></div>}</article>}
    </section>
  </div>
}
