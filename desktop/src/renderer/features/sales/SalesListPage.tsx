import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { formatDate, formatDateTime, formatMoney } from '../../shared/format'
import { salesApi } from './api'
import { SaleStatusBadge } from './components/SaleStatusBadge'
import type { CustomerResponse, SaleResponse } from './types'

export function SalesListPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [sales, setSales] = useState<SaleResponse[]>([])
  const [customers, setCustomers] = useState<CustomerResponse[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!currentUser || !selectedBranch) return
    setLoading(true); setError(null)
    try {
      const [saleRows, customerRows] = await Promise.all([
        salesApi.listSales(selectedBranch.id), salesApi.listCustomers(currentUser.organizationId)
      ])
      setSales(saleRows); setCustomers(customerRows)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally { setLoading(false) }
  }, [currentUser, selectedBranch])

  useEffect(() => { void load() }, [load])

  if (!selectedBranch) return <BlockingState />
  const customerNames = new Map(customers.map(customer => [customer.id, customer.name]))
  return (
    <div className="feature-page">
      <header className="page-header">
        <div><p className="eyebrow">Satış</p><h1>Satışlar</h1><p>{selectedBranch.code} · {selectedBranch.name}</p></div>
        <div className="toolbar-actions">
          <button className="secondary-button" type="button" disabled={loading} onClick={() => void load()}>Yenile</button>
          <Link className="primary-link" to="/app/sales/new">Yeni Satış</Link>
        </div>
      </header>
      {error && <div className="page-error" role="alert">{error}</div>}
      <section className="table-card table-scroll">
        {loading ? <div className="loading-state">Satışlar yükleniyor…</div> : sales.length === 0 ? (
          <div className="empty-state"><strong>Bu şubede satış bulunmuyor.</strong><p>İlk taslağı “Yeni Satış” ile oluşturabilirsiniz.</p></div>
        ) : <table className="data-table"><thead><tr><th>Satış No</th><th>Tarih</th><th>Müşteri</th><th>Durum</th><th>Ara Toplam</th><th>Düzeltmeler</th><th>Genel Toplam</th><th>Oluşturma</th><th></th></tr></thead>
          <tbody>{sales.map(sale => <tr key={sale.id}>
            <td><strong>{sale.saleNumber}</strong></td><td>{formatDate(sale.saleDate)}</td>
            <td>{customerNames.get(sale.customerId) ?? 'Bilinmeyen müşteri'}</td><td><SaleStatusBadge status={sale.status} /></td>
            <td>{formatMoney(sale.subtotal)}</td><td>{formatMoney(sale.chargeTotal)}</td><td>{formatMoney(sale.totalAmount)}</td>
            <td>{formatDateTime(sale.createdAt)}</td><td><Link className="table-link" to={`/app/sales/${sale.id}`}>Aç</Link></td>
          </tr>)}</tbody></table>}
      </section>
    </div>
  )
}

function BlockingState(): React.JSX.Element {
  return <div className="feature-page"><div className="empty-state table-card"><strong>Satış için erişilebilir şube bulunmuyor.</strong><p>Şube erişiminiz olmadan satış işlemi yapılamaz.</p></div></div>
}

function errorMessage(error: unknown): string {
  if (error instanceof ApiClientError) return error.details.status === 403 ? 'Bu satış alanını görüntülemek için yetkiniz bulunmuyor.' : error.details.message
  return 'Satışlar yüklenemedi.'
}
