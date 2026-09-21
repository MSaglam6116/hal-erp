import assert from 'node:assert/strict'
import test from 'node:test'
import { MAX_CSV_CHARS, PDF_FOOTER_TEMPLATE, buildCsv, pdfOptions, safeFileName } from '../src/shared/documentExport.ts'

test('file names lose path separators and reserved characters, fold Turkish letters and keep the extension', () => {
  assert.equal(safeFileName('cari-ekstre-MUS-000001-2026-09-21', 'pdf'), 'cari-ekstre-MUS-000001-2026-09-21.pdf')
  assert.equal(safeFileName('Şeker Portakalı: Çiğdem/Ödeme', 'csv'), 'Seker-Portakali-CigdemOdeme.csv')
  assert.equal(safeFileName('..\\..\\Windows\\System32\\evil', 'pdf'), '....WindowsSystem32evil.pdf')
  assert.equal(safeFileName('rapor.pdf', 'pdf'), 'rapor.pdf')
  assert.equal(safeFileName('', 'pdf'), 'hal-erp-belge.pdf')
  assert.equal(safeFileName(42, 'csv'), 'hal-erp-belge.csv')
  assert.ok(!safeFileName('a'.repeat(400), 'pdf').includes('..'))
  assert.ok(safeFileName('a'.repeat(400), 'pdf').length <= 104)
})

test('a file name can never carry a directory part', () => {
  for (const hostile of ['../x', '..\\x', 'C:\\x', '/etc/passwd', 'a/b/c', 'con:aux']) {
    const name = safeFileName(hostile, 'csv')
    assert.ok(!/[\\/:]/.test(name), `${hostile} -> ${name}`)
  }
})

test('CSV is semicolon separated, quoted, starts with a BOM and neutralises spreadsheet formulas', () => {
  const csv = buildCsv([['Ad', 'Tutar'], ['Ali "Usta"', 1250.5], ['=SUM(A1:A2)', null], ['+90 555', '@cmd'], []])
  assert.equal(csv.charCodeAt(0), 0xfeff)
  const lines = csv.slice(1).split('\r\n')
  assert.equal(lines[0], '"Ad";"Tutar"')
  assert.equal(lines[1], '"Ali ""Usta""";"1250.5"')
  assert.equal(lines[2], '"\'=SUM(A1:A2)";""')
  assert.equal(lines[3], '"\'+90 555";"\'@cmd"')
  assert.equal(lines[4], '')
})

test('PDF options describe an A4 page with a page-numbered footer and no header', () => {
  const portrait = pdfOptions(false)
  const landscape = pdfOptions(true)
  assert.equal(portrait.pageSize, 'A4')
  assert.equal(portrait.landscape, false)
  assert.equal(landscape.landscape, true)
  assert.equal(portrait.printBackground, true)
  assert.equal(portrait.displayHeaderFooter, true)
  assert.match(PDF_FOOTER_TEMPLATE, /pageNumber/)
  assert.match(PDF_FOOTER_TEMPLATE, /totalPages/)
  assert.match(PDF_FOOTER_TEMPLATE, /resmi e-belge değildir/)
})

test('the CSV size limit leaves room for large but bounded exports', () => {
  assert.ok(MAX_CSV_CHARS >= 1_000_000 && MAX_CSV_CHARS <= 100_000_000)
})
