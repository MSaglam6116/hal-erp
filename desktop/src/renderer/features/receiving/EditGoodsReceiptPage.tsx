import { useCallback, useEffect, useRef, useState } from 'react'
import { identityKey, RouteIdentityGuard, type RouteRequest } from '../definitions/routeIdentity'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { useNotify } from '../../shared/notifications'
import { receivingApi } from './api'
import { GoodsReceiptForm } from './components/GoodsReceiptForm'
import type { GoodsReceiptFormValues, GoodsReceiptResponse } from './types'

export function EditGoodsReceiptPage(): React.JSX.Element {
  const notify = useNotify()
  const { receiptId } = useParams()
  const { currentUser, selectedBranch } = useAuth()
  const routeKey = identityKey(receiptId, currentUser?.organizationId, selectedBranch?.id)
  const identity = useRef(new RouteIdentityGuard()).current; identity.routeTo(routeKey)
  const [owner, setOwner] = useState<RouteRequest | null>(null)
  const navigate = useNavigate()
  const [receipt, setReceipt] = useState<GoodsReceiptResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!receiptId || !currentUser) return
    const request = identity.request(routeKey)
    setReceipt(null); setOwner(null)
    setLoading(true); setError(null)
    try {
      const receiptRow = await receivingApi.getReceipt(receiptId)
      if (!request.isCurrent() || receiptRow.id !== receiptId) return
      setReceipt(receiptRow)
      setOwner(request)
    } catch (caught) { if (request.isCurrent()) setError(loadError(caught)) } finally { if (request.isCurrent()) setLoading(false) }
  }, [receiptId, currentUser, identity, routeKey])
  useEffect(() => { identity.routeTo(routeKey); void load(); return () => identity.routeTo(undefined) }, [load, identity, routeKey])

  if (!receiptId || !selectedBranch) return <Navigate to="/app/receiving" replace />
  if ((loading && !receipt) || (receipt && (receipt.id !== receiptId || !owner?.isCurrent()))) return <div className="loading-state page-loading">Mal kabul taslağı yükleniyor…</div>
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
  return <GoodsReceiptForm key={`${routeKey}:${receipt.updatedAt}`} mode="edit"
    branchLabel={`${selectedBranch.code} · ${selectedBranch.name} · ${receipt.receiptNumber}`}
    organizationId={currentUser!.organizationId} initialValues={initialValues} persistedManualRules={receipt.selectedManualCommercialRules} loadingLookups={loading}
    isCurrent={() => !!owner?.isCurrent() && receipt.id === receiptId}
    onSubmit={payload => {
      if (!owner?.isCurrent() || receipt.id !== receiptId) return Promise.reject(new Error('Route changed'))
      return receivingApi.updateReceipt(receipt.id, payload)
    }}
    onSaved={saved => { if (!owner?.isCurrent() || saved.id !== receiptId) return; notify.success('Mal kabul güncellendi.'); navigate(`/app/receiving/${saved.id}`, { replace: true }) }} onReload={() => { if (owner?.isCurrent()) void load() }} />
}

function loadError(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu mal kabul kaydını düzenleme yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Mal kabul kaydı bulunamadı.'
    return error.details.message
  }
  return 'Mal kabul taslağı yüklenemedi.'
}
