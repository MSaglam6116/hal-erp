import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import { toBase64 } from '../src/renderer/features/einvoice/encoding.ts'

for (const [name, xml] of [
  ['ASCII', '<Invoice>synthetic</Invoice>'],
  ['Turkish', '<Invoice>İzmir çağla Şube üzüm</Invoice>'],
  ['multibyte', '<Invoice>😀🍇𐍈</Invoice>'],
  ['1 MiB', '<Invoice>' + 'x'.repeat(1_048_576 - 19) + '</Invoice>'],
  // HTTP DTO allows 6,000,000 base64 characters: exactly 4,500,000 raw bytes.
  ['request limit', '<Invoice>' + 'x'.repeat(4_500_000 - 19) + '</Invoice>'],
  ['XML validator limit', '<Invoice>' + 'x'.repeat(6_000_000 - 19) + '</Invoice>']
] as const) {
  test(`exact UTF-8 base64 roundtrip: ${name}`, () => {
    const encoded = toBase64(xml)
    assert.deepEqual(Buffer.from(encoded, 'base64'), Buffer.from(xml, 'utf8'))
    if (name === 'request limit') assert.equal(encoded.length, 6_000_000)
  })
}
test('oversized or non-XML strings remain encodable for authoritative backend validation', () => {
  const oversized = 'x'.repeat(4_500_001)
  assert.ok(toBase64(oversized).length > 6_000_000)
  assert.equal(Buffer.from(toBase64('not XML'), 'base64').toString('utf8'), 'not XML')
  for (const file of ['SaleEInvoiceSection.tsx', 'EInvoiceTestPage.tsx']) {
    const source = readFileSync(new URL('../src/renderer/features/einvoice/' + file, import.meta.url), 'utf8')
    assert.match(source, /import \{ toBase64 \} from '\.\/encoding'/)
    assert.doesNotMatch(source, /String\.fromCharCode\(\.\.\.new TextEncoder/)
  }
})
