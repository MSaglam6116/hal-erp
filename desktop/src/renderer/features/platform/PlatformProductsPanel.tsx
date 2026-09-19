import { RefreshButton } from '../../shared/RefreshButton'
import { useNotify } from '../../shared/notifications'
import { useCallback, useEffect, useState } from 'react'
import { platformApi } from './api'
import { platformError } from './shared'
import { PlatformDialog } from './PlatformDialog'
import { subscriptionDurationLabel } from '../subscription/presentation'
import { businessDate, dateLabel, money, productStatusLabels } from './presentation'
import type { PlatformProduct, ProductPrice, ProductRequest, ProductStatus } from './types'

const empty: ProductRequest = { sku: '', name: '', shortDescription: '', longDescription: '', durationValue: 12, durationUnit: 'MONTHS', sortOrder: 100, visible: true }

export function PlatformProductsPanel(): React.JSX.Element {
  const notify = useNotify()
  const [rows, setRows] = useState<PlatformProduct[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [search, setSearch] = useState('')
  const [editor, setEditor] = useState<{ product: PlatformProduct | null; form: ProductRequest } | null>(null)
  const [priceProduct, setPriceProduct] = useState<PlatformProduct | null>(null)
  const [action, setAction] = useState<{ product: PlatformProduct; status: ProductStatus | 'REMOVE' } | null>(null)
  const [busy, setBusy] = useState(false)
  const [dialogError, setDialogError] = useState<string | null>(null)
  const load = useCallback(async () => {
    setLoading(true); setError(null)
    try { setRows(await platformApi.products()) } catch (caught) { setError(platformError(caught, 'Paketler yüklenemedi.')) } finally { setLoading(false) }
  }, [])
  useEffect(() => { void load() }, [load])
  async function save(): Promise<void> {
    if (!editor) return
    setBusy(true); setDialogError(null)
    try {
      const saved = editor.product ? await platformApi.updateProduct(editor.product.id, editor.form) : await platformApi.createProduct(editor.form)
      setEditor(null); notify.success(editor.product ? 'Paket güncellendi.' : 'Paket oluşturuldu.'); await load()
      if (!editor.product) setPriceProduct(saved)
    } catch (caught) { setDialogError(platformError(caught, 'Paket kaydedilemedi.')) } finally { setBusy(false) }
  }
  async function changeStatus(): Promise<void> {
    if (!action) return
    setBusy(true); setDialogError(null)
    try {
      if (action.status === 'REMOVE') await platformApi.removeDraft(action.product.id)
      else await platformApi.productStatus(action.product.id, action.status)
      setAction(null); await load()
    } catch (caught) { setDialogError(platformError(caught, 'Paket durumu değiştirilemedi.')) } finally { setBusy(false) }
  }
  function edit(product: PlatformProduct | null): void {
    setDialogError(null)
    setEditor({ product, form: product ? { sku: product.sku, name: product.name, shortDescription: product.shortDescription,
      longDescription: product.longDescription, durationValue: product.durationValue ?? 12,
      durationUnit: product.durationUnit ?? 'MONTHS', sortOrder: product.sortOrder,
      visible: product.visible, version: product.version } : { ...empty } })
  }
  const filtered = rows.filter(p => `${p.sku} ${p.name}`.toLocaleLowerCase('tr-TR').includes(search.toLocaleLowerCase('tr-TR')))
  return <>
    <div className="platform-toolbar"><label className="search-field"><span>Paket ara</span><input type="search" value={search} onChange={e => setSearch(e.target.value)} placeholder="SKU veya paket adı" /></label>
      <div className="toolbar-actions"><RefreshButton inline onClick={() => void load()} loading={loading} /><button className="primary-button compact" onClick={() => edit(null)}>+ Yeni Paket</button></div></div>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="table-card table-scroll">
      {loading && !rows.length ? <div className="loading-state">Paketler yükleniyor…</div> : !filtered.length ? <div className="empty-state"><strong>{search ? 'Aramanızla eşleşen paket yok.' : 'İlk abonelik paketinizi oluşturun.'}</strong><p>Paketin adını ve süresini belirleyin, fiyat ekleyin ve kullanıma açın.</p></div> :
        <table className="data-table platform-product-table"><thead><tr><th>Sıra</th><th>SKU</th><th>Paket Adı</th><th>Süre</th><th>Durum</th><th>Güncel Fiyat</th><th>İlk Satış</th><th>İşlemler</th></tr></thead>
          <tbody>{filtered.map(p => <tr key={p.id}>
            <td>{p.sortOrder}</td><td>{p.sku}</td><td><strong>{p.name}</strong><small className="table-subtitle">{p.shortDescription}</small>{!p.visible && <small className="muted">Katalogda gizli</small>}</td>
            <td>{subscriptionDurationLabel(p.durationValue, p.durationUnit)}</td><td><span className={`status-badge ${p.status === 'ACTIVE' ? 'status-active' : 'status-inactive'}`}>{productStatusLabels[p.status]}</span></td>
            <td>{p.currentPrice ? <><strong className="price-amount">{money(p.currentPrice.netAmount)}</strong><small className="table-subtitle">+ %{p.currentPrice.vatRate} KDV</small></> : <span className="muted">Fiyat tanımlanmamış</span>}</td><td>{p.firstSoldAt ? dateLabel(p.firstSoldAt) : 'Henüz kullanılmadı'}</td>
            <td><div className="platform-row-actions">
              {p.status !== 'ARCHIVED' && p.durationValue !== null && <button className="secondary-button" onClick={() => edit(p)}>Düzenle</button>}
              <button className="secondary-button" onClick={() => setPriceProduct(p)}>Fiyatlar</button>
              {p.status !== 'ARCHIVED' && <>
                <button className="secondary-button" onClick={() => { setDialogError(null); setAction({ product: p, status: p.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE' }) }}>{p.status === 'ACTIVE' ? 'Pasife Al' : 'Aktifleştir'}</button>
                <button className="secondary-button" onClick={() => { setDialogError(null); setAction({ product: p, status: 'ARCHIVED' }) }}>Arşivle</button>
              </>}
              {p.deletable && <button className="danger-button" onClick={() => { setDialogError(null); setAction({ product: p, status: 'REMOVE' }) }}>Taslağı Kaldır</button>}
            </div></td>
          </tr>)}</tbody></table>}
    </section>
    {editor && <PlatformDialog title={editor.product ? 'Paketi Düzenle' : 'Yeni Paket'} busy={busy} onClose={() => setEditor(null)} onSubmit={() => void save()}>
      {dialogError && <div className="form-error" role="alert">{dialogError}</div>}
      <div className="form-grid">
        <label>SKU<input required maxLength={50} disabled={!!editor.product?.firstSoldAt} value={editor.form.sku} onChange={e => setEditor({ ...editor, form: { ...editor.form, sku: e.target.value } })} /></label>
        <label>Paket Adı<input required maxLength={150} value={editor.form.name} onChange={e => setEditor({ ...editor, form: { ...editor.form, name: e.target.value } })} /></label>
        <label>Süre<input required type="number" min={1} max={editor.form.durationUnit === 'DAYS' ? 3650 : 120} disabled={!!editor.product?.firstSoldAt} value={editor.form.durationValue} onChange={e => setEditor({ ...editor, form: { ...editor.form, durationValue: Number(e.target.value) } })} /></label>
        <label>Süre Birimi<select required disabled={!!editor.product?.firstSoldAt} value={editor.form.durationUnit} onChange={e => setEditor({ ...editor, form: { ...editor.form, durationUnit: e.target.value as ProductRequest['durationUnit'] } })}><option value="DAYS">Gün</option><option value="MONTHS">Ay</option></select></label>
        <label>Sıra<input required type="number" min={0} value={editor.form.sortOrder} onChange={e => setEditor({ ...editor, form: { ...editor.form, sortOrder: Number(e.target.value) } })} /></label>
        <label className="platform-span">Kısa Açıklama<textarea rows={2} maxLength={500} value={editor.form.shortDescription ?? ''} onChange={e => setEditor({ ...editor, form: { ...editor.form, shortDescription: e.target.value } })} /></label>
        <label className="platform-span">Ayrıntılı Açıklama<textarea rows={3} maxLength={10000} value={editor.form.longDescription ?? ''} onChange={e => setEditor({ ...editor, form: { ...editor.form, longDescription: e.target.value } })} /></label>
      </div>
      <label className="platform-check"><input type="checkbox" checked={editor.form.visible} onChange={e => setEditor({ ...editor, form: { ...editor.form, visible: e.target.checked } })} /> Katalogda görünür</label>
      <p className="muted">{editor.product ? 'Satılmış paketlerin SKU ve süresi korunur. Fiyatlar ayrı yönetilir.' : 'Paket taslak olarak oluşturulur. Fiyatını tanımladıktan sonra aktifleştirin.'}</p>
    </PlatformDialog>}
    {action && <PlatformDialog title={action.status === 'REMOVE' ? 'Taslak Kaldırılsın mı?' : 'Paket Durumunu Değiştir'} busy={busy} onClose={() => setAction(null)} onSubmit={() => void changeStatus()} submitLabel="Onayla">
      <p><strong>{action.product.name}</strong></p>
      <p>{action.status === 'ARCHIVED' ? 'Paket yeni aboneliklere kapatılır ve düzenlemeye alınamaz. Mevcut abonelikler ve geçmiş kayıtlar korunur.' : action.status === 'REMOVE' ? 'Hiç kullanılmamış taslak listeden kaldırılır. Kayıt geçmişi korunur.' : action.status === 'ACTIVE' ? 'Geçerli fiyatı olan paket yeni organizasyonlara atanabilir.' : 'Paket yeni organizasyonlara kapatılır. Mevcut abonelikler devam eder.'}</p>
      {dialogError && <div className="form-error" role="alert">{dialogError}</div>}
    </PlatformDialog>}
    {priceProduct && <PriceDialog product={priceProduct} onClose={() => { setPriceProduct(null); void load() }} />}
  </>
}

function PriceDialog({ product, onClose }: { product: PlatformProduct; onClose: () => void }): React.JSX.Element {
  const [prices, setPrices] = useState<ProductPrice[]>([])
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [form, setForm] = useState({ netAmount: '', vatRate: '20', currency: 'TRY', validFrom: businessDate(), validUntil: '' })
  useEffect(() => { let live = true; platformApi.prices(product.id).then(data => { if (live) setPrices(data) }).catch(caught => { if (live) setError(platformError(caught, 'Fiyat geçmişi yüklenemedi.')) }).finally(() => { if (live) setLoading(false) }); return () => { live = false } }, [product.id])
  async function save(): Promise<void> {
    setBusy(true); setError(null)
    try { await platformApi.addPrice(product.id, { ...form, validUntil: form.validUntil || null }); setPrices(await platformApi.prices(product.id)); setForm(old => ({ ...old, netAmount: '' })) }
    catch (caught) { setError(platformError(caught, 'Fiyat kaydedilemedi.')) } finally { setBusy(false) }
  }
  return <PlatformDialog title={`${product.name} · Fiyatlar`} busy={busy} onClose={onClose} onSubmit={product.status !== 'ARCHIVED' && !loading ? () => void save() : undefined} submitLabel="Yeni Fiyatı Kaydet">
    {error && <div className="form-error" role="alert">{error}</div>}
    {product.status !== 'ARCHIVED' && <>
      <div className="form-grid">
        <label>Net Fiyat<input type="number" min="0" step="0.01" required value={form.netAmount} onChange={e => setForm({ ...form, netAmount: e.target.value })} /></label>
        <label>KDV (%)<input type="number" min="0" max="100" step="0.01" required value={form.vatRate} onChange={e => setForm({ ...form, vatRate: e.target.value })} /></label>
        <label>Para Birimi<select value={form.currency} onChange={e => setForm({ ...form, currency: e.target.value })}><option value="TRY">TRY · Türk Lirası</option></select></label>
        <label>Geçerlilik Başlangıcı<input type="date" required min={businessDate()} value={form.validFrom} onChange={e => setForm({ ...form, validFrom: e.target.value })} /></label>
        <label>Geçerlilik Bitişi (isteğe bağlı)<input type="date" min={form.validFrom} value={form.validUntil} onChange={e => setForm({ ...form, validUntil: e.target.value })} /></label>
      </div><p className="muted">Yeni fiyat, önceki açık fiyat dönemini başlangıç tarihinde kapatır. Bitiş tarihi döneme dahil değildir. Aynı başlangıç tarihine ikinci fiyat eklenemez.</p>
    </>}
    <h3>Fiyat Geçmişi</h3>
    {loading ? <p>Yükleniyor…</p> : !prices.length ? <p className="muted">Henüz fiyat tanımlanmadı.</p> : <div className="table-scroll"><table className="data-table"><thead><tr><th>Net Fiyat</th><th>KDV</th><th>Başlangıç</th><th>Bitiş</th></tr></thead><tbody>{prices.map(p => <tr key={p.id}><td>{money(p.netAmount)}</td><td>%{p.vatRate}</td><td>{dateLabel(p.validFrom)}</td><td>{p.validUntil ? dateLabel(p.validUntil) : 'Açık dönem'}</td></tr>)}</tbody></table></div>}
  </PlatformDialog>
}
