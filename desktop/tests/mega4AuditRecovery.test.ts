import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'

import { auditActionPresentation, auditActionVerb, auditEntityTypeLabel } from '../src/renderer/features/audit/presentation.ts'

const repoSource = (path: string): string => readFileSync(new URL(`../../${path}`, import.meta.url), 'utf8')
const desktopSource = (path: string): string => readFileSync(new URL(`../${path}`, import.meta.url), 'utf8')

function javaEnumValues(path: string): string[] {
  const source = repoSource(path)
  const body = source.slice(source.indexOf('{') + 1, source.lastIndexOf('}'))
  return body.match(/[A-Z][A-Z0-9_]+/g) ?? []
}

test('every current backend audit action has a frontend presentation and verb', () => {
  const actions = javaEnumValues('backend/src/main/java/com/halerp/backend/audit/domain/AuditAction.java')
  const frontendTypes = desktopSource('src/renderer/features/audit/types.ts')
  for (const action of actions) {
    assert.match(frontendTypes, new RegExp(`\\b${action}\\b`))
    assert.notEqual(auditActionPresentation(action).label, action)
    assert.notEqual(auditActionVerb(action), 'işlendi')
  }
})

test('every current backend audit entity is filterable and presentable', () => {
  const entities = javaEnumValues('backend/src/main/java/com/halerp/backend/audit/domain/AuditEntityType.java')
  const frontendTypes = desktopSource('src/renderer/features/audit/types.ts')
  const page = desktopSource('src/renderer/features/audit/AuditPage.tsx')
  for (const entity of entities) {
    assert.match(frontendTypes, new RegExp(`\\b${entity}\\b`))
    assert.match(page, new RegExp(`'${entity}'`))
    assert.ok(auditEntityTypeLabel(entity).length > 0)
  }
})

test('unknown future audit values have bounded readable table and export fallbacks', () => {
  assert.deepEqual(auditActionPresentation('FUTURE_ACTION'), { label: 'FUTURE ACTION', tone: 'info' })
  assert.equal(auditActionVerb('FUTURE_ACTION'), 'işlendi')
  assert.equal(auditEntityTypeLabel('FUTURE_ENTITY'), 'FUTURE ENTITY')
  assert.equal(auditActionPresentation('X'.repeat(100)).label.length, 80)
  const page = desktopSource('src/renderer/features/audit/AuditPage.tsx')
  assert.match(page, /auditEntityTypeLabel\(event\.entityType\)/)
  assert.match(page, /auditActionPresentation\(event\.action\)\.label/)
})

test('V59 makes six digits a minimum width without resetting or rewriting history', () => {
  const migration = repoSource('backend/src/main/resources/db/migration/V59__subscription_order_reference_growth.sql')
  assert.match(migration, /CREATE OR REPLACE FUNCTION assign_and_protect_subscription_order_reference/)
  assert.match(migration, /lpad\(reference_digits, greatest\(6, length\(reference_digits\)\), '0'\)/)
  assert.match(migration, /nextval\('subscription_order_reference_seq'\)/)
  assert.doesNotMatch(migration, /ALTER SEQUENCE|setval|UPDATE\s+subscription_orders/i)
  const format = (value: number): string => String(value).padStart(6, '0')
  assert.equal(format(1), '000001')
  assert.equal(format(999999), '999999')
  assert.equal(format(1000000), '1000000')
})
