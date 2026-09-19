import assert from 'node:assert/strict'
import test from 'node:test'
import { buildMailtoUrl } from '../src/shared/mailto.ts'

test('a plain address with subject and body becomes an encoded mailto link', () => {
  const url = buildMailtoUrl('destek@halerp.example', 'HAL ERP Destek - TEST', 'Merhaba\nKullanıcı: ali')
  assert.equal(url, 'mailto:destek@halerp.example?subject=HAL%20ERP%20Destek%20-%20TEST&body=Merhaba%0AKullan%C4%B1c%C4%B1%3A%20ali')
})

test('addresses that could smuggle extra recipients, headers or schemes are rejected', () => {
  const bad = ['a@b.com,c@d.com', 'a@b.com;c@d.com', 'a b@c.com', 'a@b.com?cc=x@y.com', '"x"@y.com', 'javascript:alert(1)', 'a@b.com\n', '', 'x']
  for (const value of bad) assert.equal(buildMailtoUrl(value, 's', 'b'), null, JSON.stringify(value))
})

test('non-string arguments are rejected', () => {
  assert.equal(buildMailtoUrl(undefined, 's', 'b'), null)
  assert.equal(buildMailtoUrl('a@b.com', 5, 'b'), null)
  assert.equal(buildMailtoUrl('a@b.com', 's', {}), null)
})

test('control characters are removed and lengths are capped', () => {
  const nul = String.fromCharCode(0)
  const bell = String.fromCharCode(7)
  const url = buildMailtoUrl('a@b.com', `x${nul}y${bell}z`, 'q'.repeat(5000)) ?? ''
  assert.ok(url.includes('subject=xyz'))
  assert.ok(url.length < 1800)
})
