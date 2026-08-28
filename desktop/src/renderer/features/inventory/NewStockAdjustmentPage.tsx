import { useEffect, useMemo, useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { formatQuantity, unitLabel } from '../../shared/format'
import { useUnsavedChanges } from '../../shared/UnsavedChangesContext'
import { receivingApi } from '../receiving/api'
import type { ProductResponse } from '../receiving/types'
import { inventoryApi } from './api'
import type { BranchInventoryResponse, CreateStockAdjustmentRequest, StockAdjustmentType } from './types'

const typeLabels: Record<StockAdjustmentType, string> = {
  ADJUSTMENT_IN: 'Stok Girişi', ADJUSTMENT_OUT: 'Stok Çıkışı', WASTE: 'Fire / Zayi'
}

export function NewStockAdjustmentPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [products, setProducts] = useState<ProductResponse[]>([])
  const [inventory, setInventory] = useState<BranchInventoryResponse[]>([])
  const [type, setType] = useState<StockAdjustmentType>('ADJUSTMENT_IN')
  const [productId, setProductId] = useState('')
  const [quantity, setQuantity] = useState('')
  const [reason, setReason] = useState('')
  const [notes, setNotes] = useState('')
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const dirty = productId !== '' || quantity !== '' || reason !== '' || notes !== '' || type !== 'ADJUSTMENT_IN'
  const { setDirty, guardAction } = useUnsavedChanges(dirty)
  const product = products.find(row => row.id === productId)
  const stock = inventory.find(row => row.productId === productId && row.unit === product?.defaultUnit)
  const insufficient = type !== 'ADJUSTMENT_IN' && !!quantity && Number(quantity) > Number(stock?.totalQuantity ?? 0)
  const allowed = currentUser?.roles.some(role => role === 'ORG_ADMIN' || role === 'MANAGER') ?? false

  useEffect(() => {
    if (!currentUser || !selectedBranch || !allowed) return
    let active = true; setLoading(true); setError(null)
    void Promise.all([receivingApi.listProducts(currentUser.organizationId),
      inventoryApi.getBranchInventory(selectedBranch.id)]).then(([productRows, stockRows]) => {
      if (active) { setProducts(productRows.filter(row => row.active)); setInventory(stockRows) }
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
    setBusy(true); setError(null)
    try {
      const created = await inventoryApi.createAdjustment(selectedBranch.id, payload)
      setDirty(false); setConfirming(false)
      navigate(`/app/inventory/adjustments/${created.id}`, { replace: true })
    } catch (caught) { setError(message(caught, 'Stok düzeltme kaydedilemedi.')); setConfirming(false) }
    finally { setBusy(false) }
  }

  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Stok Kontrolü</p><h1>Stok Düzelt</h1><p>{selectedBranch.code} · {selectedBranch.name}</p></div></header>
    <div className="info-panel"><p>Stok düzeltmeleri mevcut hareketleri değiştirmez; yeni, değiştirilemez ledger ve denetim kayıtları oluşturur.</p></div>
    {error && <div className="page-error" role="alert">{error}</div>}
    <form className="form-card definition-form" onSubmit={event => { event.preventDefault(); if (validation) setError(validation); else setConfirming(true) }}>
      <label className="field">İşlem Türü<select value={type} disabled={busy} onChange={event => setType(event.target.value as StockAdjustmentType)}>{Object.entries(typeLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
      <label className="field">Ürün<select value={productId} disabled={busy || loading} onChange={event => setProductId(event.target.value)}><option value="">Ürün seçin</option>{products.map(row => <option key={row.id} value={row.id}>{row.code} · {row.name}</option>)}</select></label>
      <label className="field">Birim<input value={product ? unitLabel(product.defaultUnit) : ''} readOnly placeholder="Üründen belirlenir" /></label>
      <label className="field">Miktar<input type="number" min="0.001" step="0.001" value={quantity} disabled={busy} onChange={event => setQuantity(event.target.value)} /></label>
      <label className="field field-wide">Sebep<input maxLength={500} value={reason} disabled={busy} onChange={event => setReason(event.target.value)} placeholder="Örn. Pilot stok sayım farkı" /></label>
      <label className="field field-wide">Not (isteğe bağlı)<textarea maxLength={1000} value={notes} disabled={busy} onChange={event => setNotes(event.target.value)} /></label>
      {product && <div className="info-panel field-wide"><strong>Mevcut stok</strong><p>{formatQuantity(stock?.totalQuantity ?? 0, product.defaultUnit)}</p>{insufficient && <p className="stock-warning">Girilen miktar görüntülenen stoktan yüksek. Sunucu güncel stokla işlemi reddedecektir.</p>}</div>}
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
