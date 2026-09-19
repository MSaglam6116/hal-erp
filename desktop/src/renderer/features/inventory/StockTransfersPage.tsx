import { RefreshButton } from '../../shared/RefreshButton'
import { InventoryTabs } from './InventoryTabs'
import { InfoTip } from '../../shared/InfoTip'
import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { formatDate, formatDateTime } from '../../shared/format'
import { inventoryApi } from './api'
import type { StockTransferListResponse, StockTransferStatus } from './types'

const labels: Record<StockTransferStatus, string> = { DRAFT: 'Taslak', COMPLETED: 'Tamamlandı', REVERSED: 'Tersine Alındı', CANCELLED: 'İptal Edildi' }

export function StockTransfersPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [rows, setRows] = useState<StockTransferListResponse[]>([])
  const [page, setPage] = useState(0), [pages, setPages] = useState(0)
  const [loading, setLoading] = useState(true), [error, setError] = useState<string | null>(null)
  const mutate = currentUser?.roles.some(role => role === 'ORG_ADMIN' || role === 'MANAGER')
  const load = useCallback(async () => { if (!selectedBranch) return; setLoading(true); setError(null); try { const result = await inventoryApi.listTransfers(selectedBranch.id, page); setRows(result.content); setPages(result.totalPages) } catch (e) { setError(message(e)) } finally { setLoading(false) } }, [selectedBranch, page])
  useEffect(() => { void load() }, [load])
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Stok</p><div className="title-row"><h1>Şubeler Arası Transferler</h1><RefreshButton onClick={() => void load()} /><InfoTip align="start" text="Transferler aynı organizasyondaki şubeler arasında FIFO sırası ve lot izlenebilirliği korunarak yapılır; cari veya finansal etki oluşturmaz." /></div><p>{selectedBranch ? `${selectedBranch.code} · kaynak veya hedef olduğu kayıtlar` : ''}</p></div><div className="toolbar-actions">{mutate && <Link className="primary-link" to="/app/inventory/transfers/new">Yeni Transfer</Link>}</div></header><InventoryTabs />
        {error && <div className="page-error">{error}</div>}
    <section className="table-card table-scroll">{loading ? <div className="loading-state">Transferler yükleniyor…</div> : rows.length === 0 ? <div className="empty-state"><strong>Bu şube için stok transferi bulunmuyor.</strong></div> : <table className="data-table"><thead><tr><th>Transfer No</th><th>Tarih</th><th>Kaynak</th><th>Hedef</th><th>Durum</th><th>Kalem</th><th>Oluşturma</th><th></th></tr></thead><tbody>{rows.map(row => <tr key={row.id}><td><strong>{row.transferNumber}</strong></td><td>{formatDate(row.transferDate)}</td><td>{row.sourceBranchCode} · {row.sourceBranchName}</td><td>{row.destinationBranchCode} · {row.destinationBranchName}</td><td><span className={`status-badge status-${row.status.toLowerCase()}`}>{labels[row.status]}</span></td><td>{row.itemCount}</td><td>{formatDateTime(row.createdAt)}</td><td><Link className="table-link" to={`/app/inventory/transfers/${row.id}`}>Detay</Link></td></tr>)}</tbody></table>}</section>
    {pages > 1 && <div className="pagination"><button disabled={page === 0} onClick={() => setPage(x => x - 1)}>Önceki</button><span>{page + 1} / {pages}</span><button disabled={page + 1 >= pages} onClick={() => setPage(x => x + 1)}>Sonraki</button></div>}
  </div>
}
function message(e: unknown): string { return e instanceof ApiClientError ? (e.details.status === 403 ? 'Stok transferlerini görüntüleme yetkiniz bulunmuyor.' : e.details.message) : 'Sunucuya ulaşılamıyor.' }
