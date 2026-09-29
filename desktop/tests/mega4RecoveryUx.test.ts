import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'

import { identityKey, RouteIdentityGuard } from '../src/renderer/features/definitions/routeIdentity.ts'

const source = (path: string): string => readFileSync(new URL(`../${path}`, import.meta.url), 'utf8')

test('consignment list consumes page metadata and binds responses to branch/filter/page context', () => {
  const text = source('src/renderer/features/receiving/ConsignmentReceiptPages.tsx')
  assert.match(text, /page: String\(pageNumber\), size: '25'/)
  assert.match(text, /setPageData\(page\)/)
  assert.match(text, /pageData\.totalPages/)
  assert.match(text, /setPageNumber\(0\)/)
  assert.match(text, /RouteIdentityGuard/)
  assert.doesNotMatch(text, /page: '0', size: '100'/)
})

test('reminder filter changes reset pagination while page navigation preserves the requested page', () => {
  const text = source('src/renderer/features/operational/ReminderPages.tsx')
  assert.match(text, /function changeFilter[\s\S]*?next\.set\('page','0'\)/)
  assert.match(text, /function changePage\(value:number\)[\s\S]*?next\.set\('page',String\(value\)\)/)
  assert.match(text, /onClick=\{\(\)=>changePage\(page\+1\)\}/)
})

test('subscription orders page retains metadata and rejects stale status/page responses', () => {
  const text = source('src/renderer/features/platform/PlatformSubscriptionOrdersPage.tsx')
  assert.match(text, /subscriptionOrders\(status, pageNumber\)/)
  assert.match(text, /RouteIdentityGuard/)
  assert.match(text, /request\.isCurrent\(\)/)
  assert.match(text, /data\.totalPages/)
  assert.match(text, /setPageNumber\(0\)/)
})

test('HKS attempt evidence is owned by the selected notification', () => {
  const text = source('src/renderer/features/hks/HksNotificationQueuePage.tsx')
  assert.match(text, /attemptsOwnerId === selected\.id/)
  assert.match(text, /attemptIdentity\.current\.request\(selectedId\)/)
  assert.match(text, /request\.isCurrent\(\)/)
  assert.match(text, /setAttempts\(\[\]\); setAttemptsOwnerId\(''\)/)
})

test('HKS query result and export use the captured account/type/criteria context', () => {
  const text = source('src/renderer/features/hks/HksReadOnlyPage.tsx')
  assert.match(text, /identityKey\(selectedId, dataset, parentId\)/)
  assert.match(text, /capturedDataset = dataset, capturedParentId = parentId/)
  assert.match(text, /setSyncResult\(\{ key: capturedKey, accountId, dataset: capturedDataset, parentId: capturedParentId, result \}\)/)
  assert.match(text, /identityKey\(selectedId, queryType, identifier, from, to, plate, documentNo, queryDate\)/)
  assert.match(text, /capturedType = queryType, capturedKey = queryKey/)
  assert.match(text, /accountId, queryType: capturedType, result/)
  assert.match(text, /verifiedQuery\.queryType\.toLowerCase\(\)/)
  assert.match(text, /queryResultRows\(verifiedQuery\.result\)/)
})

test('treasury transfer account selection distinguishes loading, failure, retry and successful empty state', () => {
  const text = source('src/renderer/features/treasury/NewTreasuryTransferPage.tsx')
  assert.match(text, /type SelectorState = 'loading' \| 'ready' \| 'error'/)
  assert.match(text, /setLoadRevision\(value => value \+ 1\)/)
  assert.match(text, /accounts\.length === 0/)
  assert.match(text, /selectorState !== 'ready'/)
  assert.match(text, /RouteIdentityGuard/)
})

test('shared context guard rejects stale success, error and finally work', () => {
  const guard = new RouteIdentityGuard()
  const a = identityKey('account-a', 'QUERY-X')
  const b = identityKey('account-b', 'QUERY-Y')
  guard.routeTo(a)
  const requestA = guard.request(a)
  guard.routeTo(b)
  const requestB = guard.request(b)
  assert.equal(requestA.isCurrent(), false)
  assert.equal(requestB.isCurrent(), true)
})
