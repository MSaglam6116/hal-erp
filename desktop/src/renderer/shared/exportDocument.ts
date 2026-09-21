import { buildCsv } from '../../shared/documentExport'

export type ExportResult = 'saved' | 'cancelled' | 'failed'
export type CsvRows = Array<Array<string | number | null | undefined>>

/** yyyy-MM-dd in local time, appended to file names so repeated exports do not collide. */
export function todayStamp(): string {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}

/** Saves the page on screen as an A4 PDF through the desktop shell; in a plain browser it falls back to the print dialog. */
export async function savePdf(fileName: string, landscape = false): Promise<ExportResult> {
  if (!window.desktop?.savePdf) { window.print(); return 'saved' }
  try { return await window.desktop.savePdf(fileName, landscape) } catch { return 'failed' }
}

/** Saves rows as a CSV (semicolon separated, UTF-8 with BOM); in a plain browser it downloads the file. */
export async function saveCsv(fileName: string, rows: CsvRows): Promise<ExportResult> {
  return saveCsvContent(fileName, buildCsv(rows))
}

/** Saves CSV text that is already built (e.g. produced by the server); a BOM is added when missing so Excel reads Turkish letters. */
export async function saveCsvContent(fileName: string, text: string): Promise<ExportResult> {
  const content = text.charCodeAt(0) === 0xfeff ? text : `${String.fromCharCode(0xfeff)}${text}`
  if (window.desktop?.saveCsv) {
    try { return await window.desktop.saveCsv(fileName, content) } catch { return 'failed' }
  }
  const url = URL.createObjectURL(new Blob([content], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url; link.download = fileName.endsWith('.csv') ? fileName : `${fileName}.csv`; link.click(); URL.revokeObjectURL(url)
  return 'saved'
}
