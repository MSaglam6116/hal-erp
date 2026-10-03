import { useEffect, useState } from 'react'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { InfoTip } from '../../shared/InfoTip'
import { formatDateTime } from '../../shared/format'
import { definitionsApi } from './api'
import { errorMessage } from './shared'
import type { CustomerResponse, CustomerRiskStatus, UpdateCustomerRiskRequest } from './types'

const labels: Record<CustomerRiskStatus, string> = { NORMAL: 'Normal', WARNING: 'Uyarı', BLOCKED: 'Satış Bloklu' }
const formFrom = (risk: CustomerResponse['risk']): UpdateCustomerRiskRequest => ({ status: risk.configuredStatus, reason: risk.reason, validFrom: risk.validFrom, validTo: risk.validTo })

export function RiskBadge({ status }: { status: CustomerRiskStatus }): React.JSX.Element {
  return <span className={`risk-badge risk-${status.toLowerCase()}`}>{labels[status]}</span>
}

export function CustomerRiskPanel({ customer, mutable, onUpdated, isCurrent }: { customer: CustomerResponse; mutable: boolean; onUpdated: (risk: CustomerResponse['risk']) => void; isCurrent: () => boolean }): React.JSX.Element {
  const [editing, setEditing] = useState(false)
  const [pending, setPending] = useState<'block' | 'unblock' | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [form, setForm] = useState<UpdateCustomerRiskRequest>(() => formFrom(customer.risk))

  useEffect(() => {
    setEditing(false); setPending(null); setBusy(false); setError(null); setForm(formFrom(customer.risk))
  }, [customer.id])
  useEffect(() => { if (!editing) setForm(formFrom(customer.risk)) }, [customer.risk, editing])

  function openEditor(): void { setForm(formFrom(customer.risk)); setError(null); setEditing(true) }
  function cancelEditor(): void { setForm(formFrom(customer.risk)); setPending(null); setError(null); setEditing(false) }
  async function save(confirmed = false): Promise<void> {
    if (!isCurrent() || busy) return
    if (form.status !== 'NORMAL' && !form.reason?.trim()) { setError('Uyarı veya blok durumu için sebep zorunludur.'); return }
    if (form.validFrom && form.validTo && form.validFrom > form.validTo) { setError('Başlangıç tarihi bitiş tarihinden sonra olamaz.'); return }
    if (!confirmed) {
      if (form.status === 'BLOCKED') { setPending('block'); return }
      if (customer.risk.configuredStatus === 'BLOCKED' && form.status === 'NORMAL') { setPending('unblock'); return }
    }
    setBusy(true); setError(null)
    try {
      const risk = await definitionsApi.updateCustomerRisk(customer.id, { ...form, reason: form.status === 'NORMAL' ? null : form.reason?.trim() || null, validFrom: form.status === 'NORMAL' ? null : form.validFrom, validTo: form.status === 'NORMAL' ? null : form.validTo })
      if (!isCurrent()) return
      setForm(formFrom(risk)); onUpdated(risk); setEditing(false)
    } catch (caught) { if (isCurrent()) setError(errorMessage(caught, 'Risk durumu güncellenemedi.')) }
    finally { if (isCurrent()) setBusy(false) }
  }

  const risk = customer.risk
  return <>
    <section className="form-card risk-panel"><div className="section-heading"><div><h2>Risk Durumu<InfoTip text="Cari bakiyeyi veya geçmiş işlemleri değiştirmeyen operasyonel satış kısıtı." /></h2></div>{mutable && !editing && <button className="secondary-button" onClick={openEditor}>Risk Durumunu Düzenle</button>}</div>
      {error && <div className="page-error">{error}</div>}
      {editing ? <div className="definition-form"><label className="field">Durum<select value={form.status} onChange={event => setForm({ ...form, status: event.target.value as CustomerRiskStatus })}><option value="NORMAL">Normal</option><option value="WARNING">Uyarı</option><option value="BLOCKED">Satış Bloklu</option></select></label><label className="field">Başlangıç<input type="date" disabled={form.status === 'NORMAL'} value={form.validFrom ?? ''} onChange={event => setForm({ ...form, validFrom: event.target.value || null })} /></label><label className="field">Bitiş<input type="date" disabled={form.status === 'NORMAL'} value={form.validTo ?? ''} onChange={event => setForm({ ...form, validTo: event.target.value || null })} /></label><label className="field detail-wide">Sebep<textarea maxLength={500} rows={3} disabled={form.status === 'NORMAL'} value={form.reason ?? ''} onChange={event => setForm({ ...form, reason: event.target.value })} /><small>Yalnız gerekli operasyonel açıklamayı girin; hassas kişisel veri eklemeyin.</small></label><div className="form-actions"><button type="button" className="secondary-button" onClick={cancelEditor}>Vazgeç</button><button type="button" className="primary-button compact" disabled={busy} onClick={() => void save()}>{busy ? 'Kaydediliyor…' : 'Kaydet'}</button></div></div>
        : <div className="detail-grid"><div className="detail-item"><span>Etkin Durum</span><strong><RiskBadge status={risk.effectiveStatus} />{risk.expired ? ' · Süresi Doldu' : ''}</strong></div>{risk.configuredStatus !== risk.effectiveStatus && <div className="detail-item"><span>Tanımlı Durum</span><strong>{labels[risk.configuredStatus]}</strong></div>}<div className="detail-item"><span>Geçerlilik</span><strong>{risk.validFrom ?? 'Başlangıçsız'} – {risk.validTo ?? 'Süresiz'}</strong></div><div className="detail-item"><span>Son Güncelleyen</span><strong>{risk.updatedByUsername ?? 'Henüz risk kaydı yok'}</strong></div><div className="detail-item"><span>Son Güncelleme</span><strong>{risk.updatedAt ? formatDateTime(risk.updatedAt) : '—'}</strong></div><div className="detail-item detail-wide"><span>Sebep</span><strong>{risk.reason ?? '—'}</strong></div></div>}
    </section>
    {pending && <ConfirmDialog title={pending === 'block' ? 'Müşteri satışa bloklansın mı?' : 'Satış kısıtı kaldırılsın mı?'} confirmLabel={pending === 'block' ? 'Blokla' : 'Kısıtı Kaldır'} danger={pending === 'block'} busy={busy} onClose={() => setPending(null)} onConfirm={() => { setPending(null); void save(true) }}><p>{pending === 'block' ? 'Bu müşteri bloklandığında yeni satış taslakları oluşturulamaz, mevcut taslaklar kaydedilemez ve satışlar tamamlanamaz. Geçmiş satışlar ve cari hareketler etkilenmez.' : 'Satış kısıtı kaldırılacak. Müşteri için yeniden satış yapılabilecek.'}</p></ConfirmDialog>}
  </>
}
