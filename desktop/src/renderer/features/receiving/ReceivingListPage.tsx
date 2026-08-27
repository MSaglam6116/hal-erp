import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { receivingApi } from './api'
import { formatDate, formatDateTime, formatMoney } from './format'
import { ReceiptStatusBadge } from './components/ReceiptStatusBadge'
import type { GoodsReceiptResponse, ProducerResponse } from './types'

export function ReceivingListPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [receipts, setReceipts] = useState<GoodsReceiptResponse[]>([])
  const [producers, setProducers] = useState<ProducerResponse[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!currentUser || !selectedBranch) return
    setLoading(true)
    setError(null)
    try {
      const [receiptData, producerData] = await Promise.all([
        receivingApi.listReceipts(selectedBranch.id),
        receivingApi.listProducers(currentUser.organizationId)
      ])
      setReceipts(receiptData)
      setProducers(producerData)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setLoading(false)
    }
  }, [currentUser, selectedBranch])

  useEffect(() => { void load() }, [load])

  if (!selectedBranch) {
    return <EmptyPanel title="Şube erişimi bulunmuyor" message="Mal kabul işlemleri için erişilebilir bir şube gereklidir." />
  }

  const producerNames = new Map(producers.map(producer => [producer.id, producer.name]))

  return (
    <div className="feature-page">
      <header className="page-header">
        <div><p className="eyebrow">Operasyon</p><h1>Mal Kabul</h1><p>{selectedBranch.code} · {selectedBranch.name}</p></div>
        <div className="toolbar-actions">
          <button type="button" className="secondary-button" onClick={() => void load()} disabled={loading}>Yenile</button>
          <Link className="primary-link" to="/app/receiving/new">Yeni Mal Kabul</Link>
        </div>
      </header>
      {error && <div className="page-error" role="alert">{error}</div>}
      <section className="table-card">
        {loading ? <div className="loading-state">Mal kabuller yükleniyor…</div> : receipts.length === 0 ? (
          <EmptyPanel title="Henüz mal kabul yok" message="Bu şube için ilk taslak mal kabulü oluşturabilirsiniz." />
        ) : (
          <div className="table-scroll"><table className="data-table">
            <thead><tr><th>Fiş No</th><th>Tarih</th><th>Üretici</th><th>Durum</th><th>Alım Tutarı</th><th>Masraf</th><th>Üretici Alacağı</th><th>Oluşturma</th><th></th></tr></thead>
            <tbody>{receipts.map(receipt => (
              <tr key={receipt.id}>
                <td><strong>{receipt.receiptNumber}</strong></td>
                <td>{formatDate(receipt.receiptDate)}</td>
                <td>{producerNames.get(receipt.producerId) ?? 'Üretici kaydı'}</td>
                <td><ReceiptStatusBadge status={receipt.status} /></td>
                <td>{formatMoney(receipt.purchaseSubtotal)}</td>
                <td>{formatMoney(receipt.chargeTotal)}</td>
                <td>{formatMoney(receipt.producerPayableAmount)}</td>
                <td>{formatDateTime(receipt.createdAt)}</td>
                <td><Link className="table-link" to={`/app/receiving/${receipt.id}`}>Aç</Link></td>
              </tr>
            ))}</tbody>
          </table></div>
        )}
      </section>
    </div>
  )
}

function EmptyPanel({ title, message }: { title: string, message: string }): React.JSX.Element {
  return <div className="empty-state"><strong>{title}</strong><p>{message}</p></div>
}

function errorMessage(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu şubenin mal kabul kayıtlarını görüntüleme yetkiniz bulunmuyor.'
    return error.details.message
  }
  return 'Mal kabul kayıtları yüklenemedi.'
}
