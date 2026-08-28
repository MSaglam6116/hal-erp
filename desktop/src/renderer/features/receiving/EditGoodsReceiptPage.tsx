import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { receivingApi } from './api'
import { GoodsReceiptForm } from './components/GoodsReceiptForm'
import type { GoodsReceiptFormValues, GoodsReceiptResponse, ProducerResponse, ProductResponse } from './types'

export function EditGoodsReceiptPage(): React.JSX.Element {
  const { receiptId } = useParams()
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [receipt, setReceipt] = useState<GoodsReceiptResponse | null>(null)
  const [producers, setProducers] = useState<ProducerResponse[]>([])
  const [products, setProducts] = useState<ProductResponse[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!receiptId || !currentUser) return
    setLoading(true); setError(null)
    try {
      const [receiptRow, producerRows, productRows] = await Promise.all([
        receivingApi.getReceipt(receiptId), receivingApi.listProducers(currentUser.organizationId),
        receivingApi.listProducts(currentUser.organizationId)
      ])
      setReceipt(receiptRow)
      const currentProductIds = new Set(receiptRow.items.map(item => item.productId))
      setProducers(producerRows.filter(row => row.active || row.id === receiptRow.producerId))
      setProducts(productRows.filter(row => row.active || currentProductIds.has(row.id)))
    } catch (caught) { setError(loadError(caught)) } finally { setLoading(false) }
  }, [receiptId, currentUser])
  useEffect(() => { void load() }, [load])

  if (!receiptId || !selectedBranch) return <Navigate to="/app/receiving" replace />
  if (loading && !receipt) return <div className="loading-state page-loading">Mal kabul taslağı yükleniyor…</div>
  if (error && !receipt) return <div className="feature-page"><div className="page-error" role="alert">{error}</div><Link className="secondary-link" to="/app/receiving">Listeye dön</Link></div>
  if (!receipt) return <Navigate to="/app/receiving" replace />
  if (receipt.branchId !== selectedBranch.id) return <Navigate to="/app/receiving" replace />
  if (receipt.status !== 'DRAFT') return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Mal Kabul</p><h1>Bu kayıt düzenlenemez</h1><p>Yalnızca Taslak durumundaki mal kabuller değiştirilebilir. Mevcut durum: {receipt.status}.</p></div></header><Link className="secondary-link" to={`/app/receiving/${receipt.id}`}>Detaya dön</Link></div>

  const initialValues: GoodsReceiptFormValues = {
    producerId: receipt.producerId, receiptNumber: receipt.receiptNumber, receiptDate: receipt.receiptDate,
    notes: receipt.notes ?? '', items: receipt.items.map(item => ({ key: item.id, productId: item.productId,
      quantity: String(item.quantity), unit: item.unit, unitCost: item.unitCost == null ? '' : String(item.unitCost),
      unitWeightKg: item.unitWeightKg == null ? '' : String(item.unitWeightKg),
      grossWeightKg: item.grossWeightKg == null ? '' : String(item.grossWeightKg),
      tareWeightKg: item.tareWeightKg == null ? '' : String(item.tareWeightKg),
      netWeightKg: item.netWeightKg == null ? '' : String(item.netWeightKg), notes: item.notes ?? '' })),
    selectedManualCommercialRuleIds:receipt.selectedManualCommercialRules.map(rule=>rule.id)
  }
  return <GoodsReceiptForm key={`${receipt.id}:${receipt.updatedAt}`} mode="edit"
    branchLabel={`${selectedBranch.code} · ${selectedBranch.name} · ${receipt.receiptNumber}`}
    organizationId={currentUser!.organizationId} initialValues={initialValues} persistedManualRules={receipt.selectedManualCommercialRules} producers={producers} products={products} loadingLookups={loading}
    onSubmit={payload => receivingApi.updateReceipt(receipt.id, payload)}
    onSaved={saved => navigate(`/app/receiving/${saved.id}`, { replace: true })} onReload={() => void load()} />
}

function loadError(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu mal kabul kaydını düzenleme yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Mal kabul kaydı bulunamadı.'
    return error.details.message
  }
  return 'Mal kabul taslağı yüklenemedi.'
}
