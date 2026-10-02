import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { useNotify } from '../../shared/notifications'
import { exportSupportDiagnostics, loadSupportDiagnostics } from './diagnostics'
import type { DiagnosticsSnapshot } from './diagnostics'

export function DiagnosticsDetails({ snapshot }: { snapshot: DiagnosticsSnapshot }): React.JSX.Element {
  const { diagnostics, connection } = snapshot
  const backend = diagnostics.backend
  const fields = [
    ['Masaüstü sürümü', diagnostics.desktopVersion], ['Backend sürümü', backend.backendVersion],
    ['Backend adresi', diagnostics.backendTarget], ['Platform', diagnostics.platform],
    ['Ortam', backend.environment], ['Veritabanı durumu', backend.databaseStatus],
    ['Flyway şema sürümü', backend.schemaVersion], ['Java sürümü', backend.javaVersion],
    ['Sunucu zamanı (UTC)', backend.serverTime], ['Organizasyon', backend.organizationId],
    ['Şube', backend.branch]
  ]
  return <section className="dashboard-panel" aria-label="Bağlantı bilgileri">
    <p role="status">{connection === 'connected' ? 'Backend bağlantısı başarılı.'
      : connection === 'unavailable' ? 'Sunucuya ulaşılamıyor. Bağlantınızı ve sunucu durumunu kontrol edin.'
        : 'Tanılama bilgileri alınamadı. Sunucu durumunu kontrol edip yeniden deneyin.'}</p>
    <dl className="detail-grid">{fields.map(([label, value]) => <div className="detail-item" key={label}>
      <dt><span>{label}</span></dt><dd>{value || 'Alınamadı'}</dd>
    </div>)}</dl>
  </section>
}

export function SupportDiagnosticsPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const notify = useNotify()
  const identity = `${currentUser?.id ?? ''}:${selectedBranch?.id ?? ''}`
  const branchId = selectedBranch?.id ?? null
  const [result, setResult] = useState<{ identity: string; snapshot: DiagnosticsSnapshot } | null>(null)
  const [refresh, setRefresh] = useState(0)
  const [loading, setLoading] = useState(true)
  const [exporting, setExporting] = useState(false)
  const snapshot = result?.identity === identity ? result.snapshot : null

  useEffect(() => {
    let active = true
    setLoading(true)
    setResult(null)
    void loadSupportDiagnostics(branchId, window.desktop).then(value => {
      if (active) { setResult({ identity, snapshot: value }); setLoading(false) }
    })
    return () => { active = false }
  }, [identity, branchId, refresh])

  async function exportInfo(): Promise<void> {
    if (!snapshot || loading || exporting) return
    setExporting(true)
    const outcome = await exportSupportDiagnostics(snapshot.diagnostics, window.desktop)
    setExporting(false)
    if (outcome === 'saved') notify.success('Destek bilgileri kaydedildi.')
    else if (outcome === 'failed') notify.error('Destek bilgileri kaydedilemedi. Yeniden deneyin.')
  }

  return <div className="feature-page support-page">
    <nav className="report-crumb" aria-label="Konum"><Link to="/app/support">Destek</Link>
      <span aria-hidden="true"> › </span><span>Bağlantı ve Tanılama</span></nav>
    <header className="page-header">
      <div><h1>Bağlantı ve Tanılama</h1><p className="receipt-number-note">
        Bağlantı durumunu kontrol edin ve güvenli destek bilgilerini JSON olarak kaydedin.
      </p></div>
      <div className="toolbar-actions">
        <button type="button" className="secondary-button" disabled={loading || exporting}
          onClick={() => setRefresh(value => value + 1)}>Yenile</button>
        <button type="button" className="primary-button" disabled={!snapshot || loading || exporting}
          onClick={() => { void exportInfo() }}>{exporting ? 'Kaydediliyor…' : 'Destek bilgisini kaydet'}</button>
      </div>
    </header>
    {loading || !snapshot ? <div className="loading-state" role="status">Tanılama bilgileri alınıyor…</div>
      : <DiagnosticsDetails snapshot={snapshot} />}
  </div>
}
