import { useEffect, useRef, useState } from 'react'
import { useParams, Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { einvoiceApi } from './api'
import type { SaleInvoicePreview } from './types'
import { RouteIdentityGuard } from '../definitions/routeIdentity'
import './invoice-preview.css'

function fmtMoney(value: string | null): string {
  if (value == null || value === '') return '0,00 TL'
  const n = Number(value)
  if (!Number.isFinite(n)) return value
  return new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(n) + ' TL'
}
function fmtQty(value: string): string {
  const n = Number(value)
  if (!Number.isFinite(n)) return value
  return new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 0, maximumFractionDigits: 3 }).format(n)
}
function fmtRate(value: string): string {
  const n = Number(value)
  if (!Number.isFinite(n)) return value + '%'
  return `%${new Intl.NumberFormat('tr-TR', { maximumFractionDigits: 2 }).format(n)}`
}
function fmtDate(iso: string): string {
  const [y, m, d] = iso.split('-')
  return `${d}/${m}/${y}`
}

const docTypeLabel: Record<string, string> = { EFATURA: 'e-Fatura', EARSIV: 'e-Arşiv Fatura' }
const chargeLabel: Record<string, string> = {
  COMMISSION: 'Komisyon', MARKET_FEE: 'Rüsum', SERVICE_FEE: 'Hizmet Bedeli', OTHER: 'Diğer'
}

export function SaleInvoicePreviewPage(): React.JSX.Element {
  const { saleId } = useParams()
  const identity = useRef(new RouteIdentityGuard())
  identity.current.routeTo(saleId)
  const [preview, setPreview] = useState<SaleInvoicePreview | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    setPreview(null); setError(''); setLoading(true)
    if (!saleId) { setLoading(false); return }
    const request = identity.current.request(saleId)
    void (async () => {
      try {
        const value = await einvoiceApi.invoicePreview(saleId)
        if (request.accepts(value.saleId)) setPreview(value)
      }
      catch (caught) { if (request.isCurrent()) setError(caught instanceof ApiClientError ? caught.details.message : 'Önizleme yüklenemedi.') }
      finally { if (request.isCurrent()) setLoading(false) }
    })()
    return () => request.cancel()
  }, [saleId])

  if (loading) return <div className="feature-page"><div className="loading-state page-loading">Fatura önizleniyor…</div></div>
  if (error || !preview || preview.saleId !== saleId) return <div className="feature-page"><div className="page-error">{error || 'Önizleme yüklenemedi.'}</div></div>

  const p = preview
  return (
    <div className="feature-page invoice-preview-shell">
      <div className="invoice-preview-toolbar no-print">
        <Link className="secondary-link" to={`/app/sales/${p.saleId}`}>← Satış detayına dön</Link>
        <button type="button" className="primary-button compact" onClick={() => window.print()}>PDF olarak indir / Yazdır</button>
      </div>
      {p.mockProvider && <div className="invoice-mock-banner no-print">
        <strong>Mock sağlayıcı aktif.</strong> Bu önizleme gerçek verilerden üretildi, ancak GİB'e gönderilmedi ve imzalanmadı. Gerçek entegratör bağlandığında bu uyarı otomatik kaybolur.
      </div>}

      <article className="invoice-sheet">
        <header className="invoice-header">
          <div className="invoice-seller">
            <table className="invoice-party-table">
              <tbody>
                <tr><th>Satıcı (Şube)</th><td><strong>{p.seller.name}</strong></td></tr>
                {p.seller.address && <tr><th>Adres</th><td>{p.seller.address}{p.seller.country ? `, ${p.seller.country}` : ''}</td></tr>}
                {p.seller.phone && <tr><th>Telefon / Faks</th><td>{p.seller.phone}</td></tr>}
                {p.seller.email && <tr><th>E-Posta / Web</th><td>{p.seller.email}{p.seller.website ? ` / ${p.seller.website}` : ''}</td></tr>}
                {p.seller.taxNumber && <tr><th>Vergi No / Dairesi</th><td>{p.seller.taxNumber}{p.seller.taxOffice ? ` / ${p.seller.taxOffice}` : ''}</td></tr>}
                {p.seller.tradeRegistryNumber && <tr><th>Ticaret Sicil No</th><td>{p.seller.tradeRegistryNumber}</td></tr>}
                {p.seller.mersisNumber && <tr><th>Mersis No</th><td>{p.seller.mersisNumber}</td></tr>}
              </tbody>
            </table>
          </div>
          <div className="invoice-center">
            <div className="invoice-gib-mark" aria-hidden="true">GİB</div>
            <div className="invoice-doc-type">{docTypeLabel[p.documentType]}</div>
          </div>
          <div className="invoice-brand">
            <div className="invoice-brand-logo">HAL<span>360</span></div>
            <div className="invoice-brand-sub">HAL ERP · Dahili Düzenlendi</div>
          </div>
        </header>

        <section className="invoice-meta-row">
          <div className="invoice-buyer">
            <table className="invoice-party-table">
              <tbody>
                <tr><th>Alıcı (Şube)</th><td><strong>{p.buyer.name}</strong></td></tr>
                {p.buyer.address && <tr><th>Adres</th><td>{p.buyer.address}{p.buyer.country ? `, ${p.buyer.country}` : ''}</td></tr>}
                {p.buyer.phone && <tr><th>Telefon / Faks</th><td>{p.buyer.phone}</td></tr>}
                {p.buyer.taxNumber && <tr><th>Vergi No / Dairesi</th><td>{p.buyer.taxNumber}{p.buyer.taxOffice ? ` / ${p.buyer.taxOffice}` : ''}</td></tr>}
              </tbody>
            </table>
          </div>
          <div className="invoice-meta">
            <table className="invoice-party-table">
              <tbody>
                <tr><th>Özelleştirme No</th><td>TR1.2</td></tr>
                <tr><th>Senaryo</th><td>{p.scenario}</td></tr>
                <tr><th>Fatura Tipi</th><td>{p.invoiceTypeCode}</td></tr>
                <tr><th>Fatura No</th><td>{p.invoiceNumber}</td></tr>
                <tr><th>Fatura Tarihi</th><td>{fmtDate(p.issueDate)}</td></tr>
                <tr><th>Fatura Saati</th><td>{p.issueTime}</td></tr>
              </tbody>
            </table>
          </div>
        </section>

        <section className="invoice-ettn">
          <strong>ETTN:</strong> {p.ettn}
        </section>

        <table className="invoice-lines-table">
          <thead>
            <tr>
              <th>Sıra No</th><th>Ürün / Hizmet Adı</th><th>Miktar / Birim</th><th className="numeric">Birim Fiyat</th>
              <th className="numeric">Brüt Fiyat</th><th className="numeric">KDV Oranı</th><th className="numeric">KDV Tutarı</th>
              <th className="numeric">Ürün / Hizmet Tutarı</th>
            </tr>
          </thead>
          <tbody>
            {p.lines.map(line => (
              <tr key={line.rowNumber}>
                <td>{line.rowNumber}</td>
                <td><div><strong>{line.productName}</strong></div>{line.productCode && <small>{line.productCode}</small>}</td>
                <td>{fmtQty(line.quantity)} {line.unit}</td>
                <td className="numeric">{fmtMoney(line.unitPrice)}</td>
                <td className="numeric">{fmtMoney(line.grossAmount)}</td>
                <td className="numeric">{fmtRate(line.vatRate)}</td>
                <td className="numeric">{fmtMoney(line.vatAmount)}</td>
                <td className="numeric">{fmtMoney(line.lineTotalInclVat)}</td>
              </tr>
            ))}
          </tbody>
        </table>

        {p.commissionAndFees.length > 0 && <section className="invoice-charges">
          <h3>Ücretler ve Komisyonlar</h3>
          <table className="invoice-charges-table">
            <thead><tr><th>Tanım</th><th>Tip</th><th className="numeric">Matrah</th><th className="numeric">Tutar</th></tr></thead>
            <tbody>
              {p.commissionAndFees.map(ch => (
                <tr key={ch.code}>
                  <td><strong>{ch.name}</strong><small>{ch.code}</small></td>
                  <td>{chargeLabel[ch.chargeType] ?? ch.chargeType}</td>
                  <td className="numeric">{fmtMoney(ch.baseAmount)}</td>
                  <td className={`numeric ${ch.effect === 'DEDUCT' ? 'negative' : 'positive'}`}>
                    {ch.effect === 'DEDUCT' ? '-' : '+'}{fmtMoney(ch.amount)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>}

        <section className="invoice-totals-row">
          <div className="invoice-tax-breakdown">
            {p.taxBreakdown.length > 0 && <>
              <h4>KDV Dökümü</h4>
              <table>
                <thead><tr><th>Oran</th><th className="numeric">Matrah</th><th className="numeric">KDV</th></tr></thead>
                <tbody>{p.taxBreakdown.map(tb => (
                  <tr key={tb.vatRate}><td>{fmtRate(tb.vatRate)}</td><td className="numeric">{fmtMoney(tb.taxableAmount)}</td><td className="numeric">{fmtMoney(tb.taxAmount)}</td></tr>
                ))}</tbody>
              </table>
            </>}
          </div>
          <div className="invoice-totals">
            <table>
              <tbody>
                <tr><th>Mal / Hizmet Toplam Tutarı:</th><td className="numeric">{fmtMoney(p.totals.lineExtensionAmount)}</td></tr>
                {p.totals.commissionTotal !== '0.00' && p.totals.commissionTotal !== '0' && Number(p.totals.commissionTotal) !== 0 &&
                  <tr><th>Komisyon:</th><td className="numeric">{fmtMoney(p.totals.commissionTotal)}</td></tr>}
                {Number(p.totals.marketFeeTotal) !== 0 &&
                  <tr><th>Rüsum:</th><td className="numeric">{fmtMoney(p.totals.marketFeeTotal)}</td></tr>}
                {Number(p.totals.serviceFeeTotal) !== 0 &&
                  <tr><th>Hizmet Bedeli:</th><td className="numeric">{fmtMoney(p.totals.serviceFeeTotal)}</td></tr>}
                {Number(p.totals.otherChargeTotal) !== 0 &&
                  <tr><th>Diğer:</th><td className="numeric">{fmtMoney(p.totals.otherChargeTotal)}</td></tr>}
                <tr><th>Vergiler Hariç Toplam Tutar:</th><td className="numeric">{fmtMoney(p.totals.taxExclusiveAmount)}</td></tr>
                <tr><th>Hesaplanan K.D.V.:</th><td className="numeric">{fmtMoney(p.totals.taxTotal)}</td></tr>
                <tr><th>Vergiler Dahil Toplam Tutar:</th><td className="numeric">{fmtMoney(p.totals.taxInclusiveAmount)}</td></tr>
                <tr className="payable"><th>ÖDENECEK TUTAR:</th><td className="numeric"><strong>{fmtMoney(p.totals.payableAmount)}</strong></td></tr>
              </tbody>
            </table>
          </div>
        </section>

        <section className="invoice-notes">
          <h4>Notlar</h4>
          <p>Yalnız: {p.amountInWords}</p>
          {p.notes.map((n, i) => <p key={i}>{n}</p>)}
        </section>

        <footer className="invoice-footer">HAL ERP · Dahili operasyon belgesi — Resmi e-belge için entegratör bağlantısı gerekir.</footer>
      </article>
    </div>
  )
}
