import assert from 'node:assert/strict'
import fs from 'node:fs'
import test from 'node:test'
import { identityKey, RouteIdentityGuard } from '../src/renderer/features/definitions/routeIdentity.ts'

const source = (path: string): string => fs.readFileSync(new URL(`../src/renderer/features/${path}`, import.meta.url), 'utf8')

test('multi-dimensional context keys reject stale parent and filter generations', () => {
  const guard = new RouteIdentityGuard()
  const contextA = identityKey('producer-a', 'branch-a', '2026-01-01')
  const contextB = identityKey('producer-b', 'branch-a', '2026-01-01')
  guard.routeTo(contextA)
  const requestA = guard.request(contextA)
  guard.routeTo(contextB)
  assert.equal(requestA.isCurrent(), false)
  assert.notEqual(contextA, contextB)
  assert.equal(guard.request(contextB).isCurrent(), true)
})

test('current-account operations bind header, statement, export and mutation to one party context', () => {
  const text = source('currentAccounts/components/AccountDetailPage.tsx')
  assert.ok(text.includes('identityKey(type,partyId,selectedBranch?.id)'))
  assert.ok(text.includes('party?.id!==partyId'))
  assert.ok(text.includes('target=party.id'))
  assert.ok(text.includes('request.isCurrent()'))
  assert.ok(text.includes('setCancelMovement(null)'))
})

test('treasury details and sibling statement refresh are account-bound', () => {
  const account = source('treasury/TreasuryPages.tsx')
  const transfer = source('treasury/TreasuryTransferPages.tsx')
  assert.ok(account.includes('key={`${accountId}:${revision}`}'))
  assert.ok(account.includes('row.id!==accountId'))
  assert.ok(account.includes('onMutated()'))
  assert.ok(transfer.includes('row?.id!==id'))
  assert.ok(transfer.includes('RouteIdentityGuard'))
})

test('settlement preview and actions require exact producer, branch, cutoff and settlement identity', () => {
  const text = source('settlement/SettlementPages.tsx')
  assert.ok(text.includes('identityKey(producerId,selectedBranch?.id,cutoffDate)'))
  assert.ok(text.includes('previewContext!==previewKey'))
  assert.ok(text.includes('producerId:targetProducer, cutoffDate:targetCutoff'))
  assert.ok(text.includes('row.id!==settlementId'))
})

test('HKS incoming draft actions reset producer and dialog state on account or draft changes', () => {
  const text = source('hks/HksIncomingPage.tsx')
  assert.ok(text.includes("identityKey(baseKey, accountId, selectedDraftId)"))
  assert.ok(text.includes("setSelectedDraftId(''); setDraft(null); setLoadedDraftKey(''); setProducerId('')"))
  assert.ok(text.includes('draft.id !== selectedDraftId'))
  assert.ok(text.includes('value.id !== selectedDraftId'))
  assert.ok(text.includes('draft.id === selectedDraftId'))
})

test('reminder create/edit/detail and note dialogs retain explicit current identities', () => {
  const reminders = source('operational/ReminderPages.tsx')
  const notes = source('operational/NotesSection.tsx')
  assert.ok(reminders.includes("identityKey(reminderId??'new'"))
  assert.ok(reminders.includes('loadedRouteKey!==routeKey'))
  assert.ok(reminders.includes('loadedReminderId!==reminderId'))
  assert.ok(reminders.includes("targetId:string"))
  assert.ok(notes.includes('identityKey(entityType, entityId)'))
  assert.ok(notes.includes('dialogContext !== contextKey'))
  assert.ok(notes.includes('setArchiving(null)'))
  assert.ok(notes.includes('loadedContext === contextKey'))
})
