import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import { passwordViolation } from '../src/renderer/shared/validation.ts'

const source = (path: string): string => readFileSync(new URL(`../${path}`, import.meta.url), 'utf8')

test('desktop password feedback matches backend length, composition, common, username and sequence rules', () => {
  assert.match(passwordViolation('Short1') ?? '', /10/)
  assert.match(passwordViolation('password1234') ?? '', /yaygın/)
  assert.match(passwordViolation('Platform_Admin-57!', ' platform_admin ') ?? '', /kullanıcı adınızı/)
  assert.match(passwordViolation('Abcdefghi\u00071!') ?? '', /geçersiz/)
  assert.match(passwordViolation('abcdefghij') ?? '', /harf|ardışık/)
  assert.equal(passwordViolation('Güvenli-Şifre-57!'), null)
})

test('desktop enforces the BCrypt UTF-8 byte ceiling rather than JavaScript character count', () => {
  const overBytes = `${'Ş'.repeat(40)}A1!`
  assert.ok(overBytes.length < 64)
  assert.ok(new TextEncoder().encode(overBytes).length > 72)
  assert.match(passwordViolation(overBytes) ?? '', /en fazla 64/)
})

test('all password entry paths provide normalized target context and current guidance', () => {
  const newUser = source('src/renderer/features/users/NewUserPage.tsx')
  const detail = source('src/renderer/features/users/UserDetailPage.tsx')
  const change = source('src/renderer/features/users/PasswordChangePage.tsx')
  const provision = source('src/renderer/features/platform/PlatformOrganizationCreatePage.tsx')
  assert.match(newUser, /passwordViolation\(form\.password,form\.username\.trim\(\)\)/)
  assert.match(detail, /passwordViolation\(newPassword,user\.username\)/)
  assert.match(detail, /if\(!userId\|\|!user\|\|!identity\.matches\(userId,user\.id\)\)return/)
  assert.match(change, /passwordViolation\(next,sessionUser\?\.username\)/)
  assert.match(provision, /passwordViolation\(form\.adminPassword, form\.adminUsername\.trim\(\)\)/)
  assert.doesNotMatch(`${newUser}\n${detail}`, /şifre 8-64/i)
})

test('new platform-user security audits remain presentable through the existing audit contract', () => {
  const backend = source('../backend/src/main/java/com/halerp/backend/audit/domain/AuditEntityType.java')
  const types = source('src/renderer/features/audit/types.ts')
  const page = source('src/renderer/features/audit/AuditPage.tsx')
  const presentation = source('src/renderer/features/audit/presentation.ts')
  assert.match(backend, /PLATFORM_USER/)
  assert.match(types, /PLATFORM_USER/)
  assert.match(page, /PLATFORM_USER/)
  assert.match(presentation, /PLATFORM_USER: 'Platform Kullanıcısı'/)
})
