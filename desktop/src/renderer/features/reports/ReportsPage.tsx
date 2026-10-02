import { useEffect, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { apiRequest } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { formatMoney } from '../../shared/format'
import { reportCatalog, roleCanSee, type ReportEntry, type ReportIcon } from './catalog'
import { RouteIdentityGuard, identityKey, type RouteRequest } from '../definitions/routeIdentity'
import { reportPermissionContext } from './permissionContext'

const FAVORITES_KEY = 'hal-erp-report-favorites'
const CATEGORIES = ['Tümü', 'Satış', 'Alım', 'Cari'] as const

const iconPaths: Record<ReportIcon, React.ReactNode> = {
  trend: <><path d="M3 17l6-6 4 4 7-8" /><path d="M14 7h6v6" /></>,
  box: <><path d="M21 8l-9-5-9 5 9 5 9-5Z" /><path d="M3 8v8l9 5 9-5V8" /><path d="M12 13v8" /></>,
  users: <><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20a6.5 6.5 0 0 1 13 0" /><path d="M16 4.5a3.5 3.5 0 0 1 0 7" /><path d="M18 14.5a6.5 6.5 0 0 1 3.5 5.5" /></>,
  receipt: <><path d="M6 3h12v18l-3-2-3 2-3-2-3 2V3Z" /><path d="M9 8h6" /><path d="M9 12h6" /></>,
  truck: <><path d="M3 6h11v10H3z" /><path d="M14 10h4l3 3v3h-7" /><circle cx="7" cy="18" r="1.8" /><circle cx="17" cy="18" r="1.8" /></>,
  plant: <><path d="M12 21v-9" /><path d="M12 12c0-4 3-6 7-6 0 4-3 6-7 6Z" /><path d="M12 15c0-3-2-5-6-5 0 3 2 5 6 5Z" /></>,
  cash: <><rect x="2.5" y="6" width="19" height="12" rx="2" /><circle cx="12" cy="12" r="2.5" /></>,
  wallet: <><path d="M3 7h16a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7Z" /><path d="M3 7l12-3v3" /><circle cx="17" cy="14" r="1.2" /></>,
  card: <><rect x="2.5" y="5" width="19" height="14" rx="2" /><path d="M2.5 10h19" /></>,
  alert: <><path d="M12 3 2 21h20L12 3Z" /><path d="M12 10v5" /><path d="M12 18h.01" /></>
}

const tones: Record<string, string> = { Satış: 'green', Alım: 'amber', Cari: 'blue' }

function readFavorites(defaults: string[]): string[] {
  try {
    const raw = localStorage.getItem(FAVORITES_KEY)
    const parsed: unknown = raw ? JSON.parse(raw) : null
    if (Array.isArray(parsed) && parsed.every(value => typeof value === 'string')) return parsed
  } catch { /* storage unavailable: use defaults */ }
  return defaults
}

function writeFavorites(values: string[]): void {
  try { localStorage.setItem(FAVORITES_KEY, JSON.stringify(values)) } catch { /* storage unavailable */ }
}

const isoDate = (date: Date): string => {
  const offset = date.getTimezoneOffset() * 60_000
  return new Date(date.getTime() - offset).toISOString().slice(0, 10)
}

interface MonthFigures { sales: number | null; profit: number | null; margin: number | null; receivable: number | null; receivableCount: number | null }

function toNumber(value: unknown): number | null {
  if (value === null || value === undefined || value === '') return null
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : null
}

/** This month's headline numbers; each one appears only when the role may see the underlying report. */
function useMonthFigures(roles: string[], branchId: string | undefined, organizationId: string | null | undefined, userId: string | undefined, permissionContext: string): MonthFigures | null {
  const [loaded, setLoaded] = useState<{figures:MonthFigures;request:RouteRequest} | null>(null)
  const sees = (allowed: string[]): boolean => allowed.some(role => roles.includes(role))
  const now = new Date(), from = isoDate(new Date(now.getFullYear(), now.getMonth(), 1)), to = isoDate(now)
  const key = identityKey(organizationId,userId,permissionContext,branchId,from,to)
  const identity = useRef(new RouteIdentityGuard()).current; identity.routeTo(key)
  useEffect(() => {
    const request = identity.request(key); setLoaded(null)
    const range = `from=${from}&to=${to}${branchId ? `&branchId=${branchId}` : ''}`
    const summary = (path: string): Promise<Record<string, unknown> | null> =>
      apiRequest<{ summary: Record<string, unknown> }>(`/api/reports/${path}`).then(page => page.summary).catch(() => null)
    void Promise.all([
      sees(['ORG_ADMIN', 'MANAGER', 'SALES']) ? summary(`sales?page=0&size=1&status=COMPLETED&${range}`) : Promise.resolve(null),
      sees(['ORG_ADMIN', 'MANAGER']) ? summary(`profitability/sales?page=0&size=1&${range}`) : Promise.resolve(null),
      sees(['ORG_ADMIN', 'MANAGER', 'SALES', 'CASHIER']) ? summary('customer-receivables?page=0&size=1&positiveOnly=true') : Promise.resolve(null)
    ]).then(([sales, profit, receivable]) => {
      if (!request.isCurrent()) return
      setLoaded({request,figures:{
        sales: toNumber(sales?.totalAmount), profit: toNumber(profit?.grossProfit), margin: toNumber(profit?.marginPercent),
        receivable: toNumber(receivable?.totalBalance), receivableCount: toNumber(receivable?.partyCount)
      }})
    })
    return () => request.cancel()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key,identity])
  return loaded&&loaded.request.isCurrent()?loaded.figures:null
}

export function ReportsPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const roles = currentUser?.roles ?? []
  const visible = useMemo(() => reportCatalog.filter(entry => roleCanSee(entry, roles)), [roles.join(',')]) // eslint-disable-line react-hooks/exhaustive-deps
  const defaults = useMemo(() => visible.filter(entry => entry.featured).map(entry => entry.to), [visible])
  const [favorites, setFavorites] = useState<string[]>(() => readFavorites(defaults))
  const [category, setCategory] = useState<(typeof CATEGORIES)[number]>('Tümü')
  const [query, setQuery] = useState('')
  const figures = useMonthFigures(roles, selectedBranch?.id,currentUser?.organizationId,currentUser?.id,reportPermissionContext(currentUser))

  function toggleFavorite(path: string): void {
    setFavorites(current => {
      const next = current.includes(path) ? current.filter(value => value !== path) : [...current, path]
      writeFavorites(next); return next
    })
  }

  const term = query.trim().toLocaleLowerCase('tr-TR')
  const shown = visible.filter(entry => (category === 'Tümü' || entry.category === category)
    && (!term || `${entry.label} ${entry.detail}`.toLocaleLowerCase('tr-TR').includes(term)))
  const favoriteEntries = visible.filter(entry => favorites.includes(entry.to))
  const showFavorites = favoriteEntries.length > 0 && category === 'Tümü' && !term
  const kpis = [
    figures?.sales != null ? { label: 'Bu ay satış', value: formatMoney(figures.sales), note: 'Tamamlanan satışlar' } : null,
    figures?.profit != null ? { label: 'Bu ay brüt kâr', value: formatMoney(figures.profit), note: figures.margin != null ? `Marj %${figures.margin.toLocaleString('tr-TR', { maximumFractionDigits: 1 })}` : '' } : null,
    figures?.receivable != null ? { label: 'Müşteriden alacak', value: formatMoney(figures.receivable), note: figures.receivableCount != null ? `${figures.receivableCount} müşteri` : '' } : null
  ].filter((kpi): kpi is { label: string; value: string; note: string } => kpi !== null)

  return (
    <div className="feature-page report-home">
      <header className="page-header">
        <h1>Rapor Merkezi</h1>
        <label className="report-search"><span className="sr-only">Rapor ara</span>
          <input type="search" value={query} placeholder="Rapor ara" maxLength={80} onChange={event => setQuery(event.target.value)} /></label>
      </header>

      {kpis.length > 0 && <section className="report-kpis" aria-label="Bu ay özeti">
        {kpis.map(kpi => <div className="report-kpi-card" key={kpi.label}><small>{kpi.label}</small><strong>{kpi.value}</strong>{kpi.note && <em>{kpi.note}</em>}</div>)}
      </section>}

      <div className="report-categories" role="tablist" aria-label="Kategori">
        {CATEGORIES.map(name => <button key={name} type="button" role="tab" aria-selected={category === name}
          className={`filter-chip${category === name ? ' on-dark' : ''}`} onClick={() => setCategory(name)}>{name}</button>)}
      </div>

      {showFavorites && <section aria-labelledby="report-fav-title">
        <h2 id="report-fav-title" className="report-section-title">Favorilerim</h2>
        <div className="report-card-grid">{favoriteEntries.map(entry => <ReportCard key={entry.to} entry={entry} favorite onToggle={toggleFavorite} />)}</div>
      </section>}

      <section aria-labelledby="report-all-title">
        <h2 id="report-all-title" className="report-section-title">{category === 'Tümü' ? 'Tüm raporlar' : `${category} raporları`}</h2>
        {shown.length === 0
          ? <p className="report-empty">Aramanla eşleşen rapor yok.</p>
          : <div className="report-card-grid">{shown.map(entry => <ReportCard key={entry.to} entry={entry} favorite={favorites.includes(entry.to)} onToggle={toggleFavorite} />)}</div>}
      </section>

      <p className="report-related">İlgili ekranlar:
        {[['Güncel Stok', '/app/inventory'], ['Stok Hareketleri', '/app/inventory/movements'], ['Kasa ve Hesaplar', '/app/treasury'], ['Hesap Transferleri', '/app/treasury/transfers']].map(([label, to]) => <Link key={to} to={to}>{label}</Link>)}
      </p>
    </div>
  )
}

function ReportCard({ entry, favorite, onToggle }: { entry: ReportEntry; favorite: boolean; onToggle: (path: string) => void }): React.JSX.Element {
  return (
    <div className="report-card">
      <Link className="report-card-link" to={entry.to}>
        <span className={`report-icon ${tones[entry.category] ?? 'green'}`} aria-hidden="true">
          <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">{iconPaths[entry.icon]}</svg>
        </span>
        <span><strong>{entry.label}</strong><small>{entry.detail}</small></span>
      </Link>
      <button type="button" className={`report-star${favorite ? ' on' : ''}`} aria-pressed={favorite}
        aria-label={favorite ? `${entry.label} favorilerden çıkar` : `${entry.label} favorilere ekle`} onClick={() => onToggle(entry.to)}>{favorite ? '★' : '☆'}</button>
    </div>
  )
}
