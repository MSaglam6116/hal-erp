import { useCallback, useEffect, useState } from 'react'
import { apiHost, apiRequest, apiTarget, ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'

interface Diagnostics {
  reachable: boolean
  backendVersion: string
  organizationId: string
  branch: string | null
  databaseStatus: string
  schemaVersion: string
  environment: string
  serverTime: string
  javaVersion: string
}

export function DiagnosticsPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [data, setData] = useState<Diagnostics | null>(null)
  const [desktopVersion, setDesktopVersion] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const load = useCallback(async () => {
    setError(null)
    try {
      const q = selectedBranch ? `?branchId=${selectedBranch.id}` : ''
      setData(await apiRequest<Diagnostics>(`/api/diagnostics${q}`))
      setDesktopVersion(await window.desktop.version())
    } catch (caught) {
      setData(null)
      setError(caught instanceof ApiClientError ? caught.details.message : 'Sunucuya ulaşılamıyor.')
    }
  }, [selectedBranch])
  useEffect(() => { void load() }, [load])

  const supportInfo = (): Record<string, unknown> => ({
    desktopVersion, backendTarget: apiTarget(), backendHost: apiHost(), backend: data,
    authenticated: Boolean(currentUser), platform: window.desktop.platform
  })
  const copy = async (): Promise<void> => {
    await navigator.clipboard.writeText(JSON.stringify(supportInfo(), null, 2))
    setNotice('Destek bilgisi panoya kopyalandı.')
  }
  const exportInfo = async (): Promise<void> => {
    const saved = await window.desktop.exportSupportInfo(supportInfo())
    if (saved) setNotice('Destek bilgisi kaydedildi.')
  }

  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Destek</p><h1>Bağlantı ve Tanılama</h1><p>Destek için güvenli çalışma bilgileri; parola ve kişisel dosya yolu içermez.</p></div><div className="toolbar-actions"><button className="secondary-button" onClick={() => void copy()}>Kopyala</button><button className="secondary-button" onClick={() => void exportInfo()}>Dışa Aktar</button><button className="secondary-button" onClick={() => void load()}>Tekrar Dene</button></div></header>
    {error && <div className="page-error">{error}</div>}{notice && <div className="page-success">{notice}</div>}
    <section className="detail-section"><dl className="detail-grid">
      <div><dt>Uygulama Sunucusu</dt><dd>{data?.reachable ? 'Ulaşılabilir' : 'Ulaşılamıyor'}</dd></div><div><dt>Veritabanı</dt><dd>{data?.databaseStatus ?? 'Bilinmiyor'}</dd></div>
      <div><dt>Kimlik Doğrulama</dt><dd>{currentUser ? 'Doğrulandı' : 'Doğrulanmadı'}</dd></div><div><dt>Bağlantı Adresi</dt><dd>{apiTarget()}</dd></div>
      <div><dt>Masaüstü Sürümü</dt><dd>{desktopVersion || '—'}</dd></div><div><dt>Sunucu Sürümü</dt><dd>{data?.backendVersion || '—'}</dd></div>
      <div><dt>Şema / Flyway</dt><dd>{data?.schemaVersion ? `V${data.schemaVersion}` : '—'}</dd></div><div><dt>Ortam</dt><dd>{data?.environment || '—'}</dd></div>
      <div><dt>Sunucu Zamanı</dt><dd>{data?.serverTime || '—'}</dd></div><div><dt>Java</dt><dd>{data?.javaVersion || '—'}</dd></div>
      <div><dt>Organizasyon</dt><dd>{data?.organizationId || currentUser?.organizationId || '—'}</dd></div><div><dt>Şube</dt><dd>{data?.branch || 'Şube seçilmedi'}</dd></div>
      <div><dt>Platform</dt><dd>{window.desktop.platform}</dd></div><div><dt>Sunucu Adresi</dt><dd>{apiHost()}</dd></div>
    </dl></section>
  </div>
}
