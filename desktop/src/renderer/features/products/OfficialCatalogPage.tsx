import { RefreshButton } from '../../shared/RefreshButton'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { OrganizationNotice, errorMessage, useCanMutate } from '../definitions/shared'
import { productCatalogApi } from './catalog'
import type { PageResponse, OfficialCatalogProduct, OfficialCatalogVariant } from './catalog'
import { OfficialCatalogGroups } from './OfficialCatalogGroups'

export function OfficialCatalogPage(): React.JSX.Element {
  const { currentUser } = useAuth(), mutable = useCanMutate()
  const [query, setQuery] = useState(''), [active, setActive] = useState(''), [page, setPage] = useState(0)
  const [data, setData] = useState<PageResponse<OfficialCatalogProduct> | null>(null)
  const [loading, setLoading] = useState(true), [revision, setRevision] = useState(0)
  const [busy, setBusy] = useState<string | null>(null), [error, setError] = useState<string | null>(null)
  useEffect(() => {
    if (!currentUser) return
    let live = true
    setLoading(true)
    setData(null)
    const timer = setTimeout(() => {
      const parameters = new URLSearchParams({ query, page: String(page), size: '20' })
      if (active) parameters.set('active', active)
      void productCatalogApi.official(currentUser.organizationId, parameters)
        .then(result => { if (live) { setData(result); setError(null) } })
        .catch(e => { if (live) setError(errorMessage(e, 'Resmi katalog yüklenemedi.')) })
        .finally(() => { if (live) setLoading(false) })
    }, 180)
    return () => { live = false; clearTimeout(timer) }
  }, [currentUser, query, active, page, revision])

  async function configure(variant: OfficialCatalogVariant) {
    if (!currentUser || busy) return
    setBusy(variant.id); setError(null)
    try {
      await productCatalogApi.configureOfficial(currentUser.organizationId, variant.id, !variant.active)
      setRevision(value => value + 1)
    } catch (e) { setError(errorMessage(e, 'Ürün durumu değiştirilemedi.')) }
    finally { setBusy(null) }
  }

  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Tanımlar</p><h1>Resmi Ürün Kataloğu</h1>
      <p>HKS / Tebliğ ürün ve cinsleri varsayılan olarak aktiftir. Kullanmadığınız ürünleri pasife alabilirsiniz.</p></div>
      {mutable && <Link className="primary-link" to="/app/definitions/products/new">Yeni Özel Ürün</Link>}
    </header>
    <OrganizationNotice />
    <section className="inventory-toolbar">
      <label className="search-field"><span>Ürün veya cins ara</span><input type="search" value={query}
        placeholder="Örn. domates, salkım, cherry" onChange={e => { setQuery(e.target.value); setPage(0) }} /></label>
      <label className="field"><span>İşletmedeki durum</span><select value={active} onChange={e => { setActive(e.target.value); setPage(0) }}>
        <option value="">Tüm resmi ürünler</option><option value="true">Aktif</option><option value="false">Pasif</option>
      </select></label>
      <RefreshButton onClick={() => setRevision(value => value + 1)} loading={loading} />
    </section>
    <p className="muted">Aktif ürünler Mal Kabul ve Satış ürün seçiminde kullanılabilir. Durum değişiklikleri yalnızca bu işletmeyi etkiler.</p>
    {error && <div className="page-error" role="alert">{error}</div>}
    {loading ? <div className="loading-state" role="status">Resmi katalog aranıyor…</div> :
      <OfficialCatalogGroups groups={data?.content ?? []} expand={query.trim().length > 0} mutable={mutable}
        busy={busy} onConfigure={variant => void configure(variant)} />}
    {data && <div className="pagination-bar"><button disabled={data.first || loading} onClick={() => setPage(value => value - 1)}>Önceki</button>
      <span>{data.totalElements} mal adı · {data.totalPages ? data.number + 1 : 0} / {data.totalPages}</span>
      <button disabled={data.last || loading} onClick={() => setPage(value => value + 1)}>Sonraki</button></div>}
  </div>
}
