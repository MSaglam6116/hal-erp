import { useCreateSubmission } from '../../shared/useCreateSubmission'
import { useSubmissionLock } from '../../shared/useSubmissionLock'
import { BusinessNumberField } from '../../shared/BusinessNumberField'
import { useEffect, useMemo, useRef, useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { useNotify } from '../../shared/notifications'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { formatQuantity, unitLabel } from '../../shared/format'
import { useUnsavedChanges } from '../../shared/UnsavedChangesContext'
import { ProductSelector } from '../products/ProductSelector'
import type { CatalogProduct } from '../products/catalog'
import { inventoryApi } from './api'
import type { BranchInventoryResponse, CreateStockAdjustmentRequest, StockAdjustmentType } from './types'
import { projectedQuantity } from '../../shared/documentMath'

const typeLabels: Record<StockAdjustmentType, string> = {
  ADJUSTMENT_IN: 'Stok Girişi', ADJUSTMENT_OUT: 'Stok Çıkışı', WASTE: 'Fire / Zayi'
}

export function NewStockAdjustmentPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const notify = useNotify()
  const submission = useCreateSubmission()
  const [product,setProduct]=useState<CatalogProduct|null>(null)
  const [inventory, setInventory] = useState<BranchInventoryResponse[]>([])
  const [type, setType] = useState<StockAdjustmentType>('ADJUSTMENT_IN')
  const [productId, setProductId] = useState('')
  const [quantity, setQuantity] = useState('')
  const [reason, setReason] = useState('')
  const [notes, setNotes] = useState('')
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useSubmissionLock()
  const [confirming, setConfirming] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const quantityRef=useRef<HTMLInputElement>(null)
  const dirty = productId !== '' || quantity !== '' || reason !== '' || notes !== '' || type !== 'ADJUSTMENT_IN'
  const { setDirty, guardAction } = useUnsavedChanges(dirty)
  const stock = inventory.find(row => row.productId === productId && row.unit === product?.defaultUnit)
  const insufficient = type !== 'ADJUSTMENT_IN' && !!quantity && Number(quantity) > Number(stock?.totalQuantity ?? 0)
  const projectedStock = product && quantity ? projectedQuantity(stock?.totalQuantity ?? 0, quantity, type === 'ADJUSTMENT_IN') : null
  const allowed = currentUser?.roles.some(role => role === 'ORG_ADMIN' || role === 'MANAGER') ?? false

  useEffect(() => {
    if (!currentUser || !selectedBranch || !allowed) return
    let active = true; setLoading(true); setError(null)
    void inventoryApi.getBranchInventory(selectedBranch.id).then(stockRows => {
      if(active)setInventory(stockRows)
    }).catch(caught => { if (active) setError(message(caught, 'Stok düzeltme bilgileri yüklenemedi.')) })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [currentUser, selectedBranch, allowed])

  const validation = useMemo(() => {
    if (!product) return 'Ürün seçin.'
    if (!quantity || !Number.isFinite(Number(quantity)) || Number(quantity) <= 0) return 'Sıfırdan büyük bir miktar girin.'
    if (!reason.trim()) return 'Sebep zorunludur.'
    if (reason.trim().length > 500 || notes.length > 1000) return 'Sebep veya not izin verilen uzunluğu aşıyor.'
    return null
  }, [product, quantity, reason, notes])

  if (!selectedBranch || !allowed) return <Navigate to="/app/inventory" replace />
  const submit = async (): Promise<void> => {
    if (!product || validation) { setError(validation); setConfirming(false); return }
    const payload: CreateStockAdjustmentRequest = { productId, type, quantity, unit: product.defaultUnit,
      reason: reason.trim(), notes: notes.trim() || null }
    if (!setBusy(true)) return; setError(null)
    try {
      const created = await submission.execute({branchId: selectedBranch.id, payload}, key => inventoryApi.createAdjustment(selectedBranch.id, payload, key))
      setDirty(false); setConfirming(false)
      notify.success('Stok düzeltme kaydedildi.')
      navigate(`/app/inventory/adjustments/${created.id}`, { replace: true })
    } catch (caught) { setError(message(caught, 'Stok düzeltme kaydedilemedi.')); setConfirming(false) }
    finally { setBusy(false) }
  }

  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Stok Kontrolü</p><h1>Stok Düzelt</h1><p>{selectedBranch.code} · {selectedBranch.name}</p></div></header>
    <div className="info-panel"><p>Stok düzeltmeleri mevcut hareketleri değiştirmez; yeni, değiştirilemez stok ve denetim kayıtları oluşturur.</p></div>
    {error && <div className="page-error" role="alert">{error}</div>}
    <form className="form-card definition-form" onSubmit={event => { event.preventDefault(); if (validation) setError(validation); else setConfirming(true) }}>
      <BusinessNumberField label="Stok Düzeltme No" />
      <label className="field">İşlem Türü<select value={type} disabled={busy} onChange={event => setType(event.target.value as StockAdjustmentType)}>{Object.entries(typeLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
      <label className="field">Ürün<ProductSelector value={productId} disabled={busy||loading} onChange={row=>{setProduct(row);setProductId(row?.id??'');if(row)requestAnimationFrame(()=>quantityRef.current?.focus())}}/></label>
      <label className="field">Birim<input value={product ? unitLabel(product.defaultUnit) : ''} readOnly placeholder="Üründen belirlenir" /></label>
      <label className="field">Miktar<input ref={quantityRef} type="number" min="0.001" step="0.001" value={quantity} disabled={busy} onChange={event => setQuantity(event.target.value)} /></label>
      <label className="field field-wide">Sebep<input maxLength={500} value={reason} disabled={busy} onChange={event => setReason(event.target.value)} placeholder="Örn. Pilot stok sayım farkı" /></label>
      <label className="field field-wide">Not (isteğe bağlı)<textarea maxLength={1000} value={notes} disabled={busy} onChange={event => setNotes(event.target.value)} /></label>
      {product && <div className="info-panel field-wide"><strong>Mevcut stok</strong><p>{formatQuantity(stock?.totalQuantity ?? 0, product.defaultUnit)}</p><strong>Beklenen işlem sonrası stok</strong><p>{projectedStock?formatQuantity(projectedStock,product.defaultUnit):'Miktar girildiğinde gösterilir.'}</p><small>Beklenen değer görüntülenen stok anlık görüntüsüne dayanır; kayıt sırasında güncel stok sunucuda yeniden doğrulanır.</small>{insufficient && <p className="stock-warning">Girilen miktar görüntülenen stoktan yüksek. Sunucu güncel stokla işlemi reddedecektir.</p>}</div>}
      <div className="form-actions"><button type="button" className="secondary-button" disabled={busy} onClick={() => guardAction(() => navigate('/app/inventory'))}>Vazgeç</button><button type="submit" className="primary-button compact" disabled={busy || loading}>{busy ? 'Kaydediliyor…' : 'Stok Düzeltmesini Kaydet'}</button></div>
    </form>
    {confirming && <ConfirmDialog title={typeLabels[type]} confirmLabel="İşlemi Kaydet" busy={busy} onClose={() => setConfirming(false)} onConfirm={() => void submit()}><p>{confirmation(type)}</p><p>İşlem denetim kaydına alınır; geçmiş stok hareketleri değiştirilmez.</p></ConfirmDialog>}
  </div>
}

function confirmation(type: StockAdjustmentType): string {
  if (type === 'ADJUSTMENT_IN') return 'Bu işlem stoğu artıracak ve değiştirilemez bir stok hareketi oluşturacaktır.'
  if (type === 'ADJUSTMENT_OUT') return 'Bu işlem mevcut stoktan FIFO sırasıyla düşüm yapacak ve değiştirilemez stok hareketleri oluşturacaktır.'
  return 'Bu işlem seçilen miktarı fire/zayi olarak stoktan düşecektir.'
}
function message(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu şubede stok düzeltme yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Şube veya ürün bulunamadı.'
    return error.details.message
  }
  return fallback
}
