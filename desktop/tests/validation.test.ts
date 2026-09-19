import assert from 'node:assert/strict'
import test from 'node:test'
import {
  fieldErrorsFrom, isSafeText, isValidEmail, isValidTaxNumber, isValidTcKn, isValidVkn, maskIdentifier,
  normalizePhone, passwordViolation, rules, validateFields
} from '../src/renderer/shared/validation.ts'

test('email accepts real addresses and rejects malformed ones', () => {
  for (const ok of ['ali@example.com', ' ali@example.com ', 'ali.veli+hal@sub.example.com.tr', 'şükrü@örnek.com', 'a@b.co']) {
    assert.equal(isValidEmail(ok), true, ok)
  }
  for (const bad of ['test', 'test@', '@gmail.com', 'test@gmail', 'test..test@gmail.com', '.a@b.com', 'a.@b.com',
    'a b@c.com', 'a@@b.com', 'a@b..com', 'a@-b.com', 'a@b.c', 'a@1.2', '<script>@x.com', '']) {
    assert.equal(isValidEmail(bad), false, bad)
  }
  assert.equal(isValidEmail(`${'a'.repeat(65)}@example.com`), false)
})

test('phone numbers normalise to E.164 and impossible values are rejected', () => {
  assert.equal(normalizePhone('0532 123 45 67'), '+905321234567')
  assert.equal(normalizePhone('+90 532 123 45 67'), '+905321234567')
  assert.equal(normalizePhone('5321234567'), '+905321234567')
  assert.equal(normalizePhone('905321234567'), '+905321234567')
  assert.equal(normalizePhone('(0212) 555-12-34'), '+902125551234')
  assert.equal(normalizePhone('+49 151 12345678'), '+4915112345678')
  for (const bad of ['abc', 'abc<script>', '0532abc4567', '+90532123456', '053212345678', '0132 123 45 67', '1234', '', '   ']) {
    assert.equal(normalizePhone(bad), null, bad)
  }
})

test('T.C. Kimlik No and VKN are checked with their checksums', () => {
  assert.equal(isValidTcKn('10000000146'), true)
  assert.equal(isValidTcKn('12345678901'), false)
  assert.equal(isValidTcKn('00000000000'), false)
  assert.equal(isValidVkn('1234567890'), true)
  assert.equal(isValidVkn('1234567891'), false)
  assert.equal(isValidTaxNumber('10000000146'), true)
  assert.equal(isValidTaxNumber('9876543217'), true)
  assert.equal(isValidTaxNumber('123'), false)
})

test('free text allows Turkish characters and rejects markup and control characters', () => {
  assert.equal(isSafeText('Çiğdem Öztürk Şahin & Ortakları Ltd. Şti. 5 < 10'), true)
  assert.equal(isSafeText("' OR '1'='1"), true)
  assert.equal(isSafeText('<script>alert(1)</script>'), false)
  assert.equal(isSafeText('Ali\u0000x'), false)
})

test('optional rules let blanks through and report the first failing rule', () => {
  assert.equal(rules.email('  '), null)
  assert.equal(rules.email('test@gmail'), 'Lütfen geçerli bir e-posta adresi girin.')
  const errors = validateFields(
    { name: '', phone: 'abc', email: 'ok@example.com' },
    { name: [rules.required], phone: [rules.phone], email: [rules.email] }
  )
  assert.deepEqual(Object.keys(errors).sort(), ['name', 'phone'])
  assert.equal(errors.phone, 'Lütfen geçerli bir telefon numarası girin.')
})

test('server field errors are read from the new and the legacy response shape', () => {
  assert.deepEqual(fieldErrorsFrom({ fieldErrors: [{ code: 'VALIDATION_ERROR', field: 'phone', message: 'x' }] }), { phone: 'x' })
  assert.deepEqual(fieldErrorsFrom({ validationErrors: { email: 'y' } }), { email: 'y' })
  assert.deepEqual(fieldErrorsFrom(undefined), {})
})

test('identifiers are masked for display', () => {
  assert.equal(maskIdentifier('10000000146'), '••••••••146')
  assert.equal(maskIdentifier(null), '—')
})

test('password policy mirrors the backend rules', () => {
  assert.equal(passwordViolation('kirmizi-elma-57'), null)
  assert.notEqual(passwordViolation('short1'), null)
  assert.notEqual(passwordViolation('abcdefghijk'), null)
  assert.notEqual(passwordViolation('Password123'), null)
  assert.notEqual(passwordViolation('testadmin-2026!', 'testadmin'), null)
})
