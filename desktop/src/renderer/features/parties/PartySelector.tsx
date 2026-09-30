import { useEffect, useId, useRef, useState } from 'react'
import type { Ref } from 'react'
import { apiRequest } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'

export type PartyKind = 'customer' | 'producer'
export type RiskStatus = 'NORMAL' | 'WARNING' | 'BLOCKED'
export interface PartyOption {
  id: string
  organizationId: string
  name: string
  nationalId: string | null
  taxNumber: string | null
  phone: string | null
  city: string | null
  district: string | null
  active: boolean
  risk?: { effectiveStatus: RiskStatus; reason: string | null; validTo: string | null }
}

interface Props {
  kind: PartyKind
  value: string
  disabled?: boolean
  autoFocus?: boolean
  inputRef?: Ref<HTMLInputElement>
  onChange: (party: PartyOption | null) => void
  onResolved?: (party: PartyOption | null) => void
}

export function PartySelector({ kind, value, disabled = false, autoFocus = false, inputRef, onChange, onResolved }: Props): React.JSX.Element {
  const { currentUser } = useAuth()
  const listId = useId()
  const [selected, setSelected] = useState<PartyOption | null>(null)
  const [query, setQuery] = useState('')
  const [rows, setRows] = useState<PartyOption[]>([])
  const [open, setOpen] = useState(false)
  const [loading, setLoading] = useState(false)
  const [failed, setFailed] = useState(false)
  const [highlight, setHighlight] = useState(0)
  const resolved = useRef(onResolved); resolved.current = onResolved

  useEffect(() => {
    let active = true
    if (!value) { setSelected(null); setQuery(''); resolved.current?.(null); return }
    if (selected?.id === value) return
    void get(kind, value).then(row => {
      if (active) { setSelected(row); setQuery(label(row)); resolved.current?.(row) }
    }).catch(() => { if (active) { setSelected(null); setQuery(''); resolved.current?.(null) } })
    return () => { active = false }
  }, [kind, value, selected?.id])

  useEffect(() => {
    if (!open || !currentUser) return
    let active = true
    const timer = window.setTimeout(() => {
      setLoading(true); setFailed(false)
      void search(kind, currentUser.organizationId, query).then(result => {
        if (active) { setRows(result); setHighlight(0) }
      }).catch(() => { if (active) { setRows([]); setFailed(true) } })
        .finally(() => { if (active) setLoading(false) })
    }, 180)
    return () => { active = false; window.clearTimeout(timer) }
  }, [kind, open, query, currentUser])

  const currentIndex = Math.min(highlight, Math.max(0, rows.length - 1))
  function choose(row: PartyOption): void { setSelected(row); setQuery(label(row)); setOpen(false); resolved.current?.(row); onChange(row) }
  function clear(): void { setSelected(null); setQuery(''); resolved.current?.(null); onChange(null) }
  const entity = kind === 'customer' ? 'müşteri' : 'müstahsil'
  return <div className="product-selector party-selector"><div className="product-selector-input"><input ref={inputRef} autoFocus={autoFocus}
    role="combobox" aria-expanded={open} aria-controls={listId} aria-autocomplete="list"
    aria-activedescendant={open && rows[currentIndex] ? `${listId}-${rows[currentIndex].id}` : undefined}
    value={query} disabled={disabled} placeholder={`Ad, telefon veya kimlik no ile ${entity} ara`}
    onFocus={() => { setOpen(true); if (selected) setQuery('') }}
    onBlur={() => window.setTimeout(() => { setOpen(false); if (selected) setQuery(label(selected)) }, 120)}
    onChange={event => { setQuery(event.target.value); setOpen(true) }}
    onKeyDown={event => {
      if (event.key === 'ArrowDown') { event.preventDefault(); setOpen(true); setHighlight(index => Math.min(index + 1, rows.length - 1)) }
      else if (event.key === 'ArrowUp') { event.preventDefault(); setHighlight(index => Math.max(0, index - 1)) }
      else if (event.key === 'Enter' && open && rows[currentIndex]) { event.preventDefault(); choose(rows[currentIndex]) }
      else if (event.key === 'Escape') { event.preventDefault(); setOpen(false); if (selected) setQuery(label(selected)) }
    }}/>{value && !disabled && <button type="button" aria-label={`${entity} seçimini temizle`} onMouseDown={event => event.preventDefault()} onClick={clear}>×</button>}</div>
    {open && !disabled && <div className="product-selector-menu" id={listId} role="listbox">{loading
      ? <div className="product-selector-state">{kind === 'customer' ? 'Müşteriler' : 'Müstahsiller'} aranıyor…</div>
      : failed ? <div className="product-selector-state" role="alert">Arama yapılamadı. Tekrar deneyin.</div>
      : rows.length === 0 ? <div className="product-selector-state">Eşleşen aktif {entity} yok.</div>
      : rows.map((row, index) => <button id={`${listId}-${row.id}`} type="button" role="option" aria-selected={index === currentIndex}
        className={index === currentIndex ? 'active' : ''} key={row.id} onMouseDown={event => event.preventDefault()} onClick={() => choose(row)}>
        <span><strong>{row.name}</strong><small>{details(row)}</small></span>{kind === 'customer' && row.risk != null && row.risk.effectiveStatus !== 'NORMAL' && <span className={`risk-badge ${row.risk.effectiveStatus === 'BLOCKED' ? 'risk-blocked' : 'risk-warning'}`}>{row.risk.effectiveStatus === 'BLOCKED' ? 'Satış Bloklu' : 'Risk Uyarısı'}</span>}
      </button>)}</div>}
  </div>
}

function search(kind: PartyKind, organizationId: string, query: string): Promise<PartyOption[]> {
  const plural = kind === 'customer' ? 'customers' : 'producers'
  const parameters = new URLSearchParams({ query, active: 'true', limit: '20' })
  return apiRequest<PartyOption[]>(`/api/organizations/${organizationId}/${plural}/search?${parameters}`)
}
function get(kind: PartyKind, id: string): Promise<PartyOption> { return apiRequest<PartyOption>(`/api/${kind === 'customer' ? 'customers' : 'producers'}/${id}`) }
function label(row: PartyOption): string { return row.name }
function details(row: PartyOption): string { return [row.city, row.district, row.taxNumber ?? row.nationalId, row.phone].filter(Boolean).join(' · ') || 'Ek bilgi yok' }
