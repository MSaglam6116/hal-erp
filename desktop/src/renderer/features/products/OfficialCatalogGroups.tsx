import { Link } from 'react-router-dom'
import type { OfficialCatalogProduct, OfficialCatalogVariant } from './catalog'

export function OfficialCatalogGroups({ groups, expand, mutable, busy, onConfigure }: {
  groups: OfficialCatalogProduct[]; expand: boolean; mutable: boolean; busy: string | null
  onConfigure: (variant: OfficialCatalogVariant) => void
}): React.JSX.Element {
  if (!groups.length) return <div className="empty-state"><strong>Eşleşen resmi ürün veya cins yok.</strong></div>
  return <div className="official-catalog-groups">{groups.map(product =>
    <details className="table-card official-catalog-group" key={product.id} open={expand}>
      <summary><strong>{product.name}</strong><span className="official-catalog-source">Resmi · HKS / Tebliğ</span>
        <span>{product.variants.length} cins</span></summary>
      <div className="table-scroll"><table className="data-table"><thead><tr>
        <th>Malın cinsi</th><th>Bildirim birimi</th><th>İşletmedeki durum</th><th>İşlem</th>
      </tr></thead><tbody>{product.variants.map(variant => <tr key={variant.id}>
        <td><strong>{variant.name}</strong>{variant.organizationProductName &&
          <small className="official-catalog-custom-name">İşletme kartı: {variant.organizationProductName}</small>}</td>
        <td>{variant.notificationUnit}</td><td>{variant.active ? 'Aktif' : variant.organizationProductId ? 'Pasif' : 'Henüz kullanılmıyor'}</td>
        <td><div className="toolbar-actions">{mutable && <button type="button" className="secondary-button" disabled={busy !== null}
          aria-label={`${product.name} · ${variant.name}: ${variant.active ? 'Pasife al' : 'Kullan'}`}
          onClick={() => onConfigure(variant)}>{busy === variant.id ? 'Kaydediliyor…' : variant.active ? 'Pasife Al' : 'Kullan / Aktifleştir'}</button>}
          {variant.organizationProductId && <Link className="table-link" to={`/app/definitions/products/${variant.organizationProductId}`}>Ürün Kartı</Link>}
        </div></td>
      </tr>)}</tbody></table></div>
    </details>)}</div>
}
