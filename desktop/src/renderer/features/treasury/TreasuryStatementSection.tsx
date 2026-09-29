import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'

import { ExportMenu } from '../../shared/ExportMenu'
import { InfoTip } from '../../shared/InfoTip'
import { collectAllPages } from '../../shared/pagination'
import { localDateString } from '../../shared/dateRanges'
import { formatMoney } from '../../shared/format'
import { usePopover } from '../../shared/usePopover'
import { treasuryApi } from './api'
import { treasuryError } from './shared'
import type { TreasuryMovement, TreasuryMovementType, TreasuryStatement } from './types'

const labels: Record<TreasuryMovementType, string> = {
  OPENING_BALANCE: 'Açılış Bakiyesi',
  CUSTOMER_COLLECTION: 'Müşteri Tahsilatı',
  CUSTOMER_COLLECTION_REVERSAL: 'Tahsilat Ters Kaydı',
  PRODUCER_PAYMENT: 'Müstahsil Ödemesi',
  PRODUCER_PAYMENT_REVERSAL: 'Müstahsil Ödemesi Ters Kaydı',
  TREASURY_TRANSFER_OUT: 'Hesap Transferi Çıkış',
  TREASURY_TRANSFER_IN: 'Hesap Transferi Giriş',
  TREASURY_TRANSFER_OUT_REVERSAL: 'Transfer Çıkış Ters Kaydı',
  TREASURY_TRANSFER_IN_REVERSAL: 'Transfer Giriş Ters Kaydı',
}

const types = Object.keys(labels) as TreasuryMovementType[]

export function TreasuryStatementSection({ accountId }: { accountId: string }): React.JSX.Element {
  const [filters, setFilters] = useState<{ from: string; to: string; movementType: TreasuryMovementType | '' }>({
    from: '',
    to: '',
    movementType: '',
  })
  const [applied, setApplied] = useState(filters)
  const [page, setPage] = useState(0)
  const [data, setData] = useState<TreasuryStatement | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [printRows, setPrintRows] = useState<TreasuryMovement[] | null>(null)

  const load = useCallback(async () => {
    try {
      setData(await treasuryApi.statement(accountId, { ...applied, page }))
      setError(null)
    } catch (loadError) {
      setError(treasuryError(loadError, 'Kasa defteri yüklenemedi.'))
    }
  }, [accountId, applied, page])

  useEffect(() => {
    void load()
  }, [load])

  async function allMovements(): Promise<TreasuryMovement[]> {
    return collectAllPages(async (requestedPage) => {
      const result = await treasuryApi.statement(accountId, { ...applied, page: requestedPage, size: 100 })
      return result.movements
    })
  }

  const period = applied.from || applied.to ? `${applied.from || '…'} – ${applied.to || '…'}` : 'Tüm dönem'
  const filterPopover = usePopover()

  function applyFilters(patch: Partial<typeof filters>) {
    const next = { ...filters, ...patch }
    setFilters(next)
    setApplied(next)
    setPage(0)
  }

  const filterCount = (applied.from || applied.to ? 1 : 0) + (applied.movementType ? 1 : 0)

  return (
    <section className="detail-section">
      <div className="section-heading">
        <div>
          <h2>
            Kasa Defteri
            <InfoTip text="Devir, dönem ve kapanış bakiyeleri kesinleşmiş hesap hareketlerine göre hesaplanır." />
          </h2>
        </div>
        {data && (
          <ExportMenu
            fileName={`kasa-defteri-${data.account.code}`}
            csvHint="Dönemin tüm hareketleri"
            preparePdf={async () => {
              setPrintRows(await allMovements())
              return () => setPrintRows(null)
            }}
            csvRows={async () => {
              const rows = await allMovements()
              return [
                ['Kasa defteri', `${data.account.code} · ${data.account.name}`],
                ['Dönem', period],
                ['Devir bakiye', data.openingBalance, 'Kapanış bakiye', data.closingBalance],
                [],
                ['Tarih', 'İşlem', 'Kayıt', 'Açıklama', 'Giriş', 'Çıkış'],
                ...rows.map((movement) => {
                  const amount = Number(movement.amount)
                  return [
                    movement.movementDate,
                    labels[movement.movementType],
                    movement.businessReference ?? '',
                    movement.description ?? '',
                    amount > 0 ? movement.amount : '',
                    amount < 0 ? Math.abs(amount) : '',
                  ]
                }),
              ]
            }}
          />
        )}
      </div>

      <div className="list-filters statement-filters">
        <div className="topbar-menu" ref={filterPopover.ref}>
          <button
            type="button"
            className={`filter-button${filterCount > 0 ? ' active' : ''}`}
            aria-haspopup="dialog"
            aria-expanded={filterPopover.open}
            aria-controls="ledger-filter-panel"
            onClick={() => filterPopover.setOpen((value) => !value)}
          >
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M4 5h16l-6 8v5l-4 2v-7L4 5Z" />
            </svg>
            Filtre
            {filterCount > 0 && <span className="filter-count" aria-label={`${filterCount} filtre etkin`}>{filterCount}</span>}
          </button>
          {filterPopover.open && (
            <div className="menu-panel filter-panel" id="ledger-filter-panel" role="dialog" aria-label="Kasa defteri filtreleri">
              <p className="menu-caption">Hızlı seçim</p>
              <div className="filter-chip-row">
                {([['Bugün', 0], ['Son 7 gün', 6], ['Son 30 gün', 29]] as const).map(([label,back]) => {
                  const active = applied.from === localDateString(back) && applied.to === localDateString(0)
                  return <button key={label} type="button" className={`filter-chip${active ? ' on' : ''}`} aria-pressed={active} onClick={() => applyFilters({ from: localDateString(back), to: localDateString(0) })}>{label}</button>
                })}
                <button type="button" className={`filter-chip${!applied.from && !applied.to ? ' on' : ''}`} aria-pressed={!applied.from && !applied.to} onClick={() => applyFilters({ from: '', to: '' })}>Tüm dönem</button>
              </div>
              <p className="menu-caption">Ya da tarih aralığı</p>
              <div className="filter-date-row">
                <label>Başlangıç<input type="date" value={filters.from} max={filters.to || undefined} onChange={(event) => applyFilters({ from: event.target.value })} /></label>
                <label>Bitiş<input type="date" value={filters.to} min={filters.from || undefined} onChange={(event) => applyFilters({ to: event.target.value })} /></label>
              </div>
              <p className="menu-caption">Hareket</p>
              <select value={filters.movementType} aria-label="Hareket türü" onChange={(event) => applyFilters({ movementType: event.target.value as TreasuryMovementType | '' })}>
                <option value="">Tümü</option>
                {types.map((type) => <option key={type} value={type}>{labels[type]}</option>)}
              </select>
              <div className="filter-panel-footer">
                <button type="button" className="link-button" disabled={filterCount === 0} onClick={() => applyFilters({ from: '', to: '', movementType: '' })}>Filtreleri temizle</button>
                <button type="button" className="secondary-button" onClick={() => filterPopover.setOpen(false)}>Tamam</button>
              </div>
            </div>
          )}
        </div>
        <div className="active-filters" aria-label="Etkin filtreler">
          <span className="active-chip period-chip">Dönem: {period}</span>
          {applied.movementType && (
            <span className="active-chip">
              {labels[applied.movementType]}
              <button type="button" aria-label="Hareket filtresini kaldır" onClick={() => applyFilters({ movementType: '' })}>×</button>
            </span>
          )}
        </div>
      </div>

      {error && <div className="page-error">{error}</div>}
      {data && (
        <>
          <div className="metric-grid statement-summary">
            <div className="metric-card"><span>Devir Bakiye</span><strong>{formatMoney(data.openingBalance)}</strong></div>
            <div className="metric-card"><span>Dönem Hareketi</span><strong>{formatMoney(data.periodNetMovement)}</strong></div>
            <div className="metric-card"><span>Kapanış Bakiye</span><strong>{formatMoney(data.closingBalance)}</strong></div>
          </div>
          <section className="table-card table-scroll">
            <table className="data-table">
              <thead><tr><th>Tarih</th><th>İşlem</th><th>Açıklama</th><th>Giriş</th><th>Çıkış</th><th /></tr></thead>
              <tbody>
                {(printRows ?? data.movements.content).map((movement) => {
                  const amount = Number(movement.amount)
                  const path = movement.referenceType === 'TREASURY_TRANSFER' ? `/app/treasury/transfers/${movement.referenceId}` : null
                  return (
                    <tr key={movement.id}>
                      <td>{movement.movementDate}</td>
                      <td>{labels[movement.movementType]}</td>
                      <td>{movement.businessReference && <strong>{movement.businessReference} · </strong>}{movement.description || '—'}</td>
                      <td>{amount > 0 ? formatMoney(movement.amount) : '—'}</td>
                      <td>{amount < 0 ? formatMoney(Math.abs(amount)) : '—'}</td>
                      <td>{path && <Link className="table-link" to={path}>Kaynağı Aç</Link>}</td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </section>
          <div className="pagination-controls">
            <button disabled={data.movements.first} onClick={() => setPage((current) => current - 1)}>Önceki</button>
            <span>Sayfa {data.movements.number + 1}/{Math.max(1, data.movements.totalPages)}</span>
            <button disabled={data.movements.last} onClick={() => setPage((current) => current + 1)}>Sonraki</button>
          </div>
        </>
      )}
    </section>
  )
}
