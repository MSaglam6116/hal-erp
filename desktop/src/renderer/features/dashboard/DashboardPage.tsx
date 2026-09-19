import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { ApiClientError } from '../../api/client'
import { formatMoney } from '../../shared/format'
import { InfoTip } from '../../shared/InfoTip'
import { RefreshButton } from '../../shared/RefreshButton'
import { dashboardApi } from './api'
import { MetricCard } from './components/MetricCard'
import { PrimaryActions } from './components/QuickActions'
import { RecentActivity } from './components/RecentActivity'
import { dashboardLayout } from './presentation'
import type { DashboardResponse } from './types'

const AUTO_REFRESH_MS = 60_000

export function DashboardPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [summary, setSummary] = useState<DashboardResponse | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [refreshedAt, setRefreshedAt] = useState<Date | null>(null)
  const requestSequence = useRef(0)
  const branchId = selectedBranch?.id

  const load = useCallback(async (silent = false): Promise<void> => {
    if (!branchId) return
    const sequence = ++requestSequence.current
    if (!silent) { setLoading(true); setError(null); setSummary(null) }
    try {
      const response = await dashboardApi.get(branchId)
      if (sequence === requestSequence.current) { setSummary(response); setError(null); setRefreshedAt(new Date()) }
    } catch (caught) {
      if (sequence === requestSequence.current && !silent) { setSummary(null); setError(dashboardError(caught)) }
    } finally {
      if (sequence === requestSequence.current && !silent) setLoading(false)
    }
  }, [branchId])

  useEffect(() => { void load(); return () => { requestSequence.current++ } }, [load])

  // The numbers refresh themselves every minute and when the window returns to the front.
  useEffect(() => {
    if (!branchId) return
    const refresh = (): void => { if (!document.hidden) void load(true) }
    const timer = window.setInterval(refresh, AUTO_REFRESH_MS)
    document.addEventListener('visibilitychange', refresh)
    return () => { window.clearInterval(timer); document.removeEventListener('visibilitychange', refresh) }
  }, [branchId, load])

  if (!currentUser) return <></>
  const layout = dashboardLayout(currentUser.accessibleBranches.length)
  if (layout === 'EMPTY' || !selectedBranch) {
    return <div className="feature-page"><div className="empty-state table-card"><strong>Şube erişimi bulunmuyor.</strong><p>Ana sayfadaki operasyon özeti için erişilebilir bir şube gereklidir.</p></div></div>
  }
  const single = layout === 'SINGLE_BRANCH'
  return (
    <div className="dashboard-page">
      <header className="dashboard-header">
        <div className="title-row">
          <h1>Ana Sayfa</h1>
          <RefreshButton onClick={() => void load()} loading={loading} />
          {refreshedAt && <small className="refreshed-at">Son güncelleme {refreshedAt.toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' })}</small>}
        </div>
      </header>
      <PrimaryActions roles={currentUser.roles} />
      {error && <div className="dashboard-error" role="alert"><div><strong>Ana sayfa yüklenemedi</strong><p>{error}</p></div><button className="secondary-button" onClick={() => void load()}>Tekrar Dene</button></div>}
      {loading && !summary ? <div className="loading-state dashboard-loading">Operasyon özeti yükleniyor…</div>
        : summary && <DashboardSummary summary={summary} single={single} branchId={selectedBranch.id} roles={currentUser.roles} refreshKey={refreshedAt} />}
    </div>
  )
}

interface SummaryProps { summary: DashboardResponse; single: boolean; branchId: string; roles: import('../../auth/types').UserRole[]; refreshKey: unknown }

function DashboardSummary({ summary, single, branchId, roles, refreshKey }: SummaryProps): React.JSX.Element {
  const branchScope = single ? 'Şube' : 'Seçili şube'
  const { today, financials, inventory } = summary
  return <>
    <section className="dashboard-section dashboard-today">
      <div className="dashboard-section-heading">
        <div><h2>Bugünün ticari akışı<InfoTip align="start" text="Satış ve mal kabul şube; tahsilat ve ödeme organizasyon kapsamındadır." /></h2></div>
      </div>
      <div className="dashboard-today-grid">
        {today.completedSaleCount !== null && <MetricCard label="Bugünkü Satış" scope={branchScope} value={formatMoney(today.completedSaleTotal)} supporting={`${today.completedSaleCount} tamamlanan satış`} tone="inflow" to="/app/sales" />}
        {today.completedReceiptCount !== null && <MetricCard label="Bugünkü Mal Kabul" scope={branchScope} value={formatMoney(today.completedReceiptTotal)} supporting={`${today.completedReceiptCount} tamamlanan mal kabul`} to="/app/receiving" />}
        {financials && today.customerCollections !== null && <MetricCard label="Bugünkü Tahsilat" scope="Organizasyon" value={formatMoney(today.customerCollections)} supporting="Kaydedilen müşteri tahsilatı" tone="inflow" to="/app/current-accounts/customers" />}
        {financials && today.producerPayments !== null && <MetricCard label="Bugünkü Müstahsil Ödemesi" scope="Organizasyon" value={formatMoney(today.producerPayments)} supporting="Kaydedilen müstahsil ödemesi" tone="outflow" to="/app/current-accounts/producers" />}
      </div>
    </section>

    <RecentActivity branchId={branchId} roles={roles} refreshKey={refreshKey} />

    <div className="dashboard-overview-grid">
      {financials && <section className="dashboard-panel dashboard-position">
        <div className="dashboard-section-heading"><div><h2>Güncel cari pozisyon<InfoTip align="start" text="Organizasyonun tüm şubelerindeki güncel bakiyeler." /></h2></div></div>
        <div className="dashboard-position-grid">
          {financials.customerPositiveBalanceTotal !== null && <MetricCard variant="position" tone="financial" label="Müşteriden Alacak" scope="Pozisyon" value={formatMoney(financials.customerPositiveBalanceTotal)} supporting={financials.customerPositiveBalanceCount ? `${financials.customerPositiveBalanceCount} müşteride alacak` : 'Müşteri alacağı yok'} to="/app/current-accounts/customers" />}
          {financials.producerPositiveBalanceTotal !== null && <MetricCard variant="position" tone="outflow" label="Müstahsile Borç" scope="Pozisyon" value={formatMoney(financials.producerPositiveBalanceTotal)} supporting={financials.producerPositiveBalanceCount ? `${financials.producerPositiveBalanceCount} müstahside borç` : 'Müstahsil borcu yok'} to="/app/current-accounts/producers" />}
        </div>
      </section>}
      {inventory && <section className="dashboard-panel stock-panel">
        <div className="dashboard-section-heading"><div><h2>Stok<InfoTip align="start" text={`${summary.branch.code} · ${summary.branch.name} şubesinin stok durumu.`} /></h2></div></div>
        <dl className="stock-figures">
          <div><dt>Kalem</dt><dd>{inventory.rowCount}</dd></div>
          <div><dt>Stokta</dt><dd>{inventory.positiveRowCount}</dd></div>
          <div className={inventory.zeroRowCount > 0 ? 'stock-warning' : undefined}><dt>Biten</dt><dd>{inventory.zeroRowCount}</dd></div>
        </dl>
        <Link className="secondary-link stock-link" to="/app/inventory">Stoğa git</Link>
      </section>}
    </div>
  </>
}

function dashboardError(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu şubenin özet bilgilerini görüntüleme yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Seçili şube bulunamadı.'
    return error.details.message
  }
  return 'Ana sayfa bilgileri yüklenemedi.'
}
