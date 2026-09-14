import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { formatQuantity, unitLabel } from '../../shared/format'
import { inventoryApi } from './api'
import { StockLevelBadge } from './components/StockLevelBadge'
import type { BranchInventoryResponse } from './types'

export function InventoryListPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [rows, setRows] = useState<BranchInventoryResponse[]>([])
  const [search, setSearch] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!selectedBranch) return
    setRows([]); setLoading(true); setError(null)
    try { setRows(await inventoryApi.getBranchInventory(selectedBranch.id)) }
    catch (caught) { setError(errorMessage(caught, 'Stok bilgisi yüklenemedi.')) }
    finally { setLoading(false) }
  }, [selectedBranch])

  useEffect(() => { void load() }, [load])
  const filteredRows = useMemo(() => {
    const term = search.trim().toLocaleLowerCase('tr-TR')
    return term ? rows.filter(row => `${row.productCode} ${row.productName}`.toLocaleLowerCase('tr-TR').includes(term)) : rows
  }, [rows, search])
  const unitCount = new Set(rows.map(row => row.unit)).size
  const positiveCount = rows.filter(row => Number(row.totalQuantity) > 0).length
  const zeroCount = rows.filter(row => Number(row.totalQuantity) === 0).length

  if (!selectedBranch) return <div className="feature-page"><div className="empty-state table-card"><strong>Stok için erişilebilir şube bulunmuyor.</strong><p>Şube erişiminiz olmadan stok görüntülenemez.</p></div></div>
  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Envanter</p><h1>Stok</h1><p>{selectedBranch.code} · {selectedBranch.name}</p></div>
      <div className="toolbar-actions"><Link className="secondary-link" to="/app/inventory/movements">Stok Hareketleri</Link>
        <Link className="secondary-link" to="/app/inventory/summary">Satış / Stok Özeti</Link>
        <Link className="secondary-link" to="/app/inventory/transfers">Şube Transferleri</Link>
        {currentUser?.roles.some(role => role === 'ORG_ADMIN' || role === 'MANAGER') &&
          <Link className="primary-link" to="/app/inventory/adjustments/new">Stok Düzelt</Link>}
        <button className="primary-button compact" type="button" disabled={loading} onClick={() => void load()}>{loading ? 'Yenileniyor…' : 'Stoku Yenile'}</button></div></header>
    <section className="inventory-report-summary"><div className="section-heading"><div><p className="eyebrow">Güncel Durum</p><h2>Birim duyarlı stok özeti</h2></div><p>Miktarlar farklı birimler arasında toplanmaz.</p></div><div className="inventory-kpis"><div><span>Stok kalemi</span><strong>{rows.length}</strong></div><div><span>Pozitif stok</span><strong>{positiveCount}</strong></div><div><span>Sıfır bakiye</span><strong>{zeroCount}</strong></div><div><span>Farklı birim</span><strong>{unitCount}</strong></div></div><p>Stok miktarları kesinleşmiş mal kabul, satış ve iade hareketlerine göre hesaplanır.</p></section>
    <section className="inventory-toolbar"><label className="search-field"><span>Ürün ara</span><input type="search" value={search} onChange={event => setSearch(event.target.value)} placeholder="Ürün kodu veya adı" /></label></section>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="table-card table-scroll">{loading ? <div className="loading-state">Stok yükleniyor…</div> : filteredRows.length === 0 ?
      <div className="empty-state"><strong>{rows.length ? 'Aramayla eşleşen ürün bulunamadı.' : 'Bu şubede stok hareketi bulunmuyor.'}</strong><p>{rows.length ? 'Arama ifadesini değiştirin.' : 'Ürünler ilk kesinleşmiş stok hareketinden sonra burada görünür.'}</p></div> :
      <table className="data-table"><thead><tr><th>Ürün Kodu</th><th>Ürün</th><th>Birim</th><th>Mevcut Stok</th><th>Durum</th><th></th></tr></thead><tbody>{filteredRows.map(row =>
        <tr key={`${row.productId}:${row.unit}`}><td><strong>{row.productCode}</strong></td><td>{row.productName}</td><td>{unitLabel(row.unit)}</td><td className="quantity-value">{formatQuantity(row.totalQuantity, row.unit)}</td><td><StockLevelBadge quantity={row.totalQuantity} /></td>
          <td><Link className="table-link" to={`/app/inventory/products/${row.productId}?unit=${row.unit}`}>Detay</Link></td></tr>)}</tbody></table>}
    </section>
  </div>
}

function errorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Stok bilgilerini görüntülemek için yetkiniz bulunmuyor.'
    return error.details.message === 'İşlem tamamlanamadı.' ? `${fallback} Lütfen tekrar deneyin.` : error.details.message
  }
  return `${fallback} Lütfen tekrar deneyin.`
}
