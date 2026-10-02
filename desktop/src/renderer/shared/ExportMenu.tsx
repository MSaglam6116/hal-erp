import { useState } from 'react'
import { useNotify } from './notifications'
import { saveCsv, saveCsvContent, savePdf, todayStamp, type CsvRows, type ExportResult } from './exportDocument'
import { usePopover } from './usePopover'

interface ExportMenuProps {
  /** File name without extension; the date is appended. */
  fileName: string
  /** Wide tables print better sideways. */
  landscape?: boolean
  /** Rows for the CSV, possibly fetched on demand. Omit for documents that only export as PDF. */
  csvRows?: () => CsvRows | Promise<CsvRows>
  /** Ready-made CSV text (e.g. from a server export) instead of rows. */
  csvContent?: () => Promise<string>
  /** Runs before the PDF is captured (e.g. load every page of a paged table) and returns the function that restores the screen. */
  preparePdf?: () => Promise<() => void>
  /** Offer only the CSV entry (for pages without a printable layout). */
  csvOnly?: boolean
  /** Extra hint under the CSV entry, e.g. "Bu sayfadaki kayıtlar". */
  csvHint?: string
  /** Optional owner for async exports of route/filter-bound data. */
  isCurrent?: () => boolean
  disabled?: boolean
}

/** "Dışa aktar" button: real PDF of the page on screen and/or a CSV of its data, with a result toast. */
export function ExportMenu({ fileName, landscape = false, csvRows, csvContent, preparePdf, csvOnly = false, csvHint, isCurrent, disabled = false }: ExportMenuProps): React.JSX.Element {
  const { open, setOpen, ref } = usePopover()
  const [busy, setBusy] = useState(false)
  const notify = useNotify()
  const name = `${fileName}-${todayStamp()}`

  function report(kind: 'PDF' | 'CSV', result: ExportResult): void {
    if (isCurrent?.() === false) return
    if (result === 'saved') notify.success(`${kind} dosyası kaydedildi.`)
    else if (result === 'failed') notify.error(`${kind} dosyası oluşturulamadı. Lütfen tekrar deneyin.`)
  }
  async function exportPdf(): Promise<void> {
    if (disabled || isCurrent?.() === false) return
    setOpen(false); setBusy(true)
    // Let the menu leave the page before it is captured.
    let restore: (() => void) | null = null
    try {
      restore = preparePdf ? await preparePdf() : null
      await new Promise(resolve => window.setTimeout(resolve, 120))
      if (isCurrent?.() === false) return
      report('PDF', await savePdf(name, landscape))
    } catch { if (isCurrent?.() !== false) notify.error('PDF dosyası hazırlanamadı. Lütfen tekrar deneyin.') } finally { if (isCurrent?.() !== false) restore?.(); setBusy(false) }
  }
  async function exportCsv(): Promise<void> {
    if (disabled || isCurrent?.() === false || (!csvRows && !csvContent)) return
    setOpen(false); setBusy(true)
    try {
      const content = csvContent ? await csvContent() : await csvRows!()
      if (isCurrent?.() === false) return
      report('CSV', csvContent ? await saveCsvContent(name, content as string) : await saveCsv(name, content as CsvRows))
    } catch { if (isCurrent?.() !== false) notify.error('CSV dosyası oluşturulamadı. Lütfen tekrar deneyin.') } finally { setBusy(false) }
  }

  return (
    <div className="export-menu" ref={ref}>
      <button type="button" className="secondary-button export-button" aria-haspopup="menu" aria-expanded={open} disabled={busy||disabled} onClick={() => setOpen(value => !value)}>
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M12 4v11" /><path d="m7.5 10.5 4.5 4.5 4.5-4.5" /><path d="M5 19h14" /></svg>
        {busy ? 'Hazırlanıyor…' : 'Dışa aktar'}
      </button>
      {open && <div className="more-menu-panel export-panel" role="menu">
        {!csvOnly && <button type="button" role="menuitem" onClick={() => void exportPdf()}><strong>PDF olarak kaydet</strong><small>Ekrandaki belge, A4 düzeninde</small></button>}
        {(csvRows || csvContent) && <button type="button" role="menuitem" onClick={() => void exportCsv()}><strong>CSV olarak kaydet</strong><small>{csvHint ?? 'Excel ile açılabilir'}</small></button>}
      </div>}
    </div>
  )
}
