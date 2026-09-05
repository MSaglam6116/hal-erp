import assert from 'node:assert/strict'
import test from 'node:test'
import type { UserRole } from '../src/renderer/auth/types.ts'
import { dashboardLayout } from '../src/renderer/features/dashboard/presentation.ts'
import { subscriptionStatusClass, subscriptionStatusLabels } from '../src/renderer/features/subscription/presentation.ts'
import { homePathForRoles, navigationItems, roleAllowed, tenantApplicationRedirect } from '../src/renderer/navigation.ts'

function visiblePathsFor(roles: UserRole[]): string[] {
  return navigationItems
    .filter(item => roleAllowed(roles, item.roles))
    .map(item => item.path)
}

test('SUPER_ADMIN navigation is limited to platform workflows', () => {
  const paths = visiblePathsFor(['SUPER_ADMIN'])

  assert.deepEqual(paths, [
    '/app/platform/organizations',
    '/app/platform/subscriptions',
    '/app/platform/audit'
  ])
  assert.ok(!paths.includes('/app'))
  assert.ok(!paths.includes('/app/users'))
  assert.equal(homePathForRoles(['SUPER_ADMIN']), '/app/platform/organizations')
})

test('ORG_ADMIN navigation includes tenant subscription and user workflows only', () => {
  const paths = visiblePathsFor(['ORG_ADMIN'])

  assert.ok(paths.includes('/app'))
  assert.ok(paths.includes('/app/subscription'))
  assert.ok(paths.includes('/app/users'))
  assert.ok(!paths.some(path => path.startsWith('/app/platform/')))
  assert.equal(homePathForRoles(['ORG_ADMIN']), '/app')
})

test('MANAGER navigation excludes user and platform management', () => {
  const paths = visiblePathsFor(['MANAGER'])

  assert.ok(paths.includes('/app'))
  assert.ok(!paths.includes('/app/users'))
  assert.ok(!paths.some(path => path.startsWith('/app/platform/')))
})

test('tenant route guard keeps platform and blocked subscriptions out of business routes', () => {
  assert.equal(tenantApplicationRedirect('PLATFORM', true), '/app/platform/organizations')
  assert.equal(tenantApplicationRedirect('ORGANIZATION', false), '/app/subscription')
  assert.equal(tenantApplicationRedirect('ORGANIZATION', true), null)
})

test('dashboard layout reflects zero, one, and multiple accessible branches', () => {
  assert.equal(dashboardLayout(0), 'EMPTY')
  assert.equal(dashboardLayout(1), 'SINGLE_BRANCH')
  assert.equal(dashboardLayout(2), 'MULTI_BRANCH')
})

test('subscription statuses expose the expected labels and classes', () => {
  const expected = [
    ['ACTIVE', 'Aktif', 'status-active'],
    ['SUSPENDED', 'Askıda', 'status-suspended'],
    ['EXPIRED', 'Süresi Dolmuş', 'status-expired'],
    ['CANCELLED', 'İptal Edilmiş', 'status-cancelled']
  ] as const

  for (const [status, label, className] of expected) {
    assert.equal(subscriptionStatusLabels[status], label)
    assert.equal(subscriptionStatusClass(status), className)
  }
})
