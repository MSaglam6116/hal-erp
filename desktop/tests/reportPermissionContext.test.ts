import assert from 'node:assert/strict'
import test from 'node:test'
import type { CurrentUser, TenantUserRole } from '../src/renderer/auth/types.ts'
import { reportPermissionContext } from '../src/renderer/features/reports/permissionContext.ts'

function scope(roles: TenantUserRole[], ids: string[]): Pick<CurrentUser, 'roles' | 'accessibleBranches'> {
  return { roles, accessibleBranches: ids.map(id => ({ id, code: id, name: id })) }
}

test('roles are sorted and deduplicated without depending on array references', () => {
  assert.equal(reportPermissionContext(scope(['MANAGER', 'SALES'], ['A'])),
    reportPermissionContext(scope(['SALES', 'MANAGER', 'SALES'], ['A'])))
})

test('branch permissions are sorted and deduplicated by identity', () => {
  assert.equal(reportPermissionContext(scope(['MANAGER'], ['A', 'B'])),
    reportPermissionContext(scope(['MANAGER'], ['B', 'A', 'A'])))
})

test('branch labels and other presentation metadata do not identify permission scope', () => {
  const user = scope(['MANAGER'], ['A'])
  assert.equal(reportPermissionContext(user), reportPermissionContext({
    ...user, accessibleBranches: [{ id: 'A', code: 'RENAMED', name: 'New label' }]
  }))
})

test('organization-wide and restricted roles have different permission identities', () => {
  assert.notEqual(reportPermissionContext(scope(['ORG_ADMIN'], ['A'])),
    reportPermissionContext(scope(['MANAGER'], ['A'])))
})

test('adding or removing branch permission changes identity even when roles remain allowed', () => {
  assert.notEqual(reportPermissionContext(scope(['MANAGER'], ['A', 'B'])),
    reportPermissionContext(scope(['MANAGER'], ['A'])))
})

test('different allowed role sets change identity and missing Auth has an empty scope', () => {
  assert.notEqual(reportPermissionContext(scope(['MANAGER'], ['A'])),
    reportPermissionContext(scope(['SALES'], ['A'])))
  assert.equal(reportPermissionContext(null), reportPermissionContext(scope([], [])))
})

test('canonicalization leaves the supplied authorization collections untouched', () => {
  const user = scope(['SALES', 'MANAGER'], ['B', 'A'])
  const before = structuredClone(user)
  reportPermissionContext(user)
  assert.deepEqual(user, before)
})
