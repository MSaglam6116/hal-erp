const INVALID_NAME_CHARS = /[<>:"/\\|?*\x00-\x1F]/g
const TURKISH: Record<string, string> = { ç: 'c', Ç: 'C', ğ: 'g', Ğ: 'G', ı: 'i', İ: 'I', ö: 'o', Ö: 'O', ş: 's', Ş: 'S', ü: 'u', Ü: 'U' }
const BYTE_ORDER_MARK = String.fromCharCode(0xfeff)

/** Safe, readable file name: no path separators or reserved characters, Turkish letters folded, extension forced. */
export function safeFileName(name: unknown, extension: 'pdf' | 'csv'): string {
  const raw = typeof name === 'string' ? name : ''
  const folded = raw.replace(/[çÇğĞıİöÖşŞüÜ]/g, letter => TURKISH[letter])
  const base = folded.replace(/\.(pdf|csv)$/i, '').replace(INVALID_NAME_CHARS, '').replace(/\s+/g, '-').replace(/\.+$/g, '').replace(/^-+|-+$/g, '').slice(0, 100)
  return `${base || 'hal-erp-belge'}.${extension}`
}

/** CSV text as Excel opens it in Turkish locale: semicolon separated, quoted, formula prefixes neutralised, UTF-8 BOM. */
export function buildCsv(rows: Array<Array<string | number | null | undefined>>): string {
  const cell = (value: string | number | null | undefined): string => {
    let text = value == null ? '' : String(value)
    if (/^[=+\-@\t\r]/.test(text)) text = `'${text}`
    return `"${text.replaceAll('"', '""')}"`
  }
  return `${BYTE_ORDER_MARK}${rows.map(row => row.map(cell).join(';')).join('\r\n')}`
}

/** Upper bound for a CSV handed to the main process; larger exports must come from the server. */
export const MAX_CSV_CHARS = 20_000_000

export const PDF_FOOTER_TEMPLATE = `<div style="width:100%;padding:0 14mm;font-size:8px;color:#6b7770;font-family:Segoe UI,Arial,sans-serif;display:flex;justify-content:space-between">
<span>HAL ERP · Dahili operasyon belgesi (resmi e-belge değildir)</span><span><span class="pageNumber"></span> / <span class="totalPages"></span></span></div>`

export function pdfOptions(landscape: boolean): Electron.PrintToPDFOptions {
  return {
    pageSize: 'A4', landscape, printBackground: true, displayHeaderFooter: true,
    headerTemplate: '<span></span>', footerTemplate: PDF_FOOTER_TEMPLATE,
    margins: { top: 0.5, bottom: 0.65, left: 0.45, right: 0.45 }
  }
}
