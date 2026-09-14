import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { receivingApi } from './api'
import { formatDate, formatDateTime, formatMoney } from './format'
import { ReceiptStatusBadge } from './components/ReceiptStatusBadge'
import type { GoodsReceiptResponse, ProducerResponse } from './types'
import { useShortcutActions } from '../../shortcuts/KeyboardShortcutsContext'
import { EmptyState } from '../../shared/EmptyState'

export function ReceivingListPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [receipts, setReceipts] = useState<GoodsReceiptResponse[]>([])
  const [producers, setProducers] = useState<ProducerResponse[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [filters, setFilters] = useState({ receiptNumber: '', status: '', from: '', to: '', producerId: '' })
  const [applied, setApplied] = useState(filters); const [page,setPage]=useState(0); const [totalPages,setTotalPages]=useState(0); const [totalElements,setTotalElements]=useState(0)
  const pageRef = useRef<HTMLDivElement>(null)

  const load = useCallback(async () => {
    if (!currentUser || !selectedBranch) return
    setLoading(true)
    setError(null)
    try {
      const params=new URLSearchParams({page:String(page),size:'25'}); Object.entries(applied).forEach(([key,value])=>{if(value)params.set(key,value)})
      const [receiptPage, producerData] = await Promise.all([
        receivingApi.searchReceipts(selectedBranch.id,params.toString()),
        receivingApi.listProducers(currentUser.organizationId)
      ])
      setReceipts(receiptPage.content); setTotalPages(receiptPage.totalPages); setTotalElements(receiptPage.totalElements)
      setProducers(producerData)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setLoading(false)
    }
  }, [currentUser, selectedBranch, applied, page])

  useEffect(() => { void load() }, [load])
  useShortcutActions({ focusSearch: () => pageRef.current?.querySelector<HTMLInputElement>('.filter-bar input')?.focus(), refresh: () => { if (!loading) void load() } })

  if (!selectedBranch) {
    return <EmptyState title="Şube erişimi bulunmuyor" description="Mal kabul işlemleri için erişilebilir bir şube gereklidir." />
  }

  const producerNames = new Map(producers.map(producer => [producer.id, producer.name]))

  return (
    <div ref={pageRef} className="feature-page">
      <header className="page-header">
        <div><p className="eyebrow">Operasyon</p><h1>Mal Kabul</h1><p>{selectedBranch.code} · {selectedBranch.name}</p></div>
        <div className="toolbar-actions">
          <button type="button" className="secondary-button" onClick={() => void load()} disabled={loading}>Yenile</button>
          <Link className="primary-link" to="/app/receiving/new">Yeni Mal Kabul</Link>
        </div>
      </header>
      {error && <div className="page-error" role="alert">{error}</div>}
      <div className="filter-bar"><label className="field"><span>Fiş No</span><input value={filters.receiptNumber} onChange={event=>setFilters({...filters,receiptNumber:event.target.value})}/></label><label className="field"><span>Durum</span><select value={filters.status} onChange={event=>setFilters({...filters,status:event.target.value})}><option value="">Tümü</option><option value="DRAFT">Taslak</option><option value="COMPLETED">Tamamlandı</option><option value="CANCELLED">İptal Edildi</option><option value="REVERSED">Tersine Alındı</option></select></label><label className="field"><span>Başlangıç</span><input type="date" value={filters.from} onChange={event=>setFilters({...filters,from:event.target.value})}/></label><label className="field"><span>Bitiş</span><input type="date" value={filters.to} onChange={event=>setFilters({...filters,to:event.target.value})}/></label><label className="field"><span>Müstahsil</span><select value={filters.producerId} onChange={event=>setFilters({...filters,producerId:event.target.value})}><option value="">Tümü</option>{producers.map(row=><option key={row.id} value={row.id}>{row.name}</option>)}</select></label><button className="primary-button compact" onClick={()=>{setPage(0);setApplied(filters)}}>Ara</button></div>
      <section className="table-card">
        {loading ? <div className="loading-state">Mal kabuller yükleniyor…</div> : receipts.length === 0 ? (
          <EmptyState title="Henüz mal kabul bulunmuyor" description="İlk mal kabul taslağınızı oluşturarak alım ve stok hareketlerini burada takip edebilirsiniz."
            action={<Link className="primary-link" to="/app/receiving/new">Yeni Mal Kabul</Link>} />
        ) : (
          <div className="table-scroll"><table className="data-table">
            <thead><tr><th>Fiş No</th><th>Tarih</th><th>Üretici</th><th>Durum</th><th>Alım Tutarı</th><th>Masraf</th><th>Üretici Alacağı</th><th>Oluşturma</th><th></th></tr></thead>
            <tbody>{receipts.map(receipt => (
              <tr key={receipt.id}>
                <td><strong>{receipt.receiptNumber}</strong></td>
                <td>{formatDate(receipt.receiptDate)}</td>
                <td>{producerNames.get(receipt.producerId) ?? 'Üretici kaydı'}</td>
                <td><ReceiptStatusBadge status={receipt.status} /></td>
                <td className="numeric-cell">{formatMoney(receipt.purchaseSubtotal)}</td>
                <td className="numeric-cell">{formatMoney(receipt.chargeTotal)}</td>
                <td className="numeric-cell">{formatMoney(receipt.producerPayableAmount)}</td>
                <td>{formatDateTime(receipt.createdAt)}</td>
                <td><Link className="table-link" to={`/app/receiving/${receipt.id}`}>Aç</Link></td>
              </tr>
            ))}</tbody>
          </table></div>
        )}
      </section>
      <div className="pagination-controls"><button className="secondary-button" disabled={page===0||loading} onClick={()=>setPage(value=>value-1)}>Önceki</button><span>Sayfa {page+1} / {Math.max(totalPages,1)} · {totalElements} kayıt</span><button className="secondary-button" disabled={page+1>=totalPages||loading} onClick={()=>setPage(value=>value+1)}>Sonraki</button></div>
    </div>
  )
}

function errorMessage(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu şubenin mal kabul kayıtlarını görüntüleme yetkiniz bulunmuyor.'
    return error.details.message === 'İşlem tamamlanamadı.'
      ? 'Mal kabul kayıtları yüklenemedi. Lütfen tekrar deneyin.' : error.details.message
  }
  return 'Mal kabul kayıtları yüklenemedi. Lütfen tekrar deneyin.'
}
