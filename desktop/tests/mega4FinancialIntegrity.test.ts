import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'

import { collectAllPages } from '../src/renderer/shared/pagination.ts'

const source = (path: string): string => readFileSync(new URL(`../${path}`, import.meta.url), 'utf8')

test('collectAllPages reads one page and stops on the authoritative last marker', async () => {
  const requested: number[] = []
  const rows = await collectAllPages(async (page) => {
    requested.push(page)
    return { content: ['only'], number: page, last: true }
  })
  assert.deepEqual(rows, ['only'])
  assert.deepEqual(requested, [0])
})

test('collectAllPages has no historical 100-page export ceiling', async () => {
  const rows = await collectAllPages(async (page) => ({ content: [page], number: page, last: page === 104 }))
  assert.equal(rows.length, 105)
  assert.equal(rows.at(-1), 104)
})

test('collectAllPages propagates request failures and rejects malformed page numbering', async () => {
  await assert.rejects(() => collectAllPages(async () => { throw new Error('request failed') }), /request failed/)
  await assert.rejects(() => collectAllPages(async (page) => ({ content: [], number: page + 1, last: false })), /ilerlemedi/)
})

test('current-account movement types match the backend enum and unknown labels remain readable', () => {
  const backend = source('../backend/src/main/java/com/halerp/backend/financial/domain/FinancialMovementType.java')
  const frontend = source('src/renderer/features/currentAccounts/types.ts')
  const presentation = source('src/renderer/features/currentAccounts/format.ts')
  const backendValues = [...backend.matchAll(/^\s{4}([A-Z_]+),?$/gm)].map((match) => match[1])
  for (const value of backendValues) assert.match(frontend, new RegExp(`\\b${value}\\b`))
  assert.match(presentation, /replaceAll\('_', ' '\)/)
})

test('cancellation rendering uses server eligibility rather than visible reversal rows', () => {
  const table = source('src/renderer/features/currentAccounts/components/FinancialMovementTable.tsx')
  assert.match(table, /row\.cancellable/)
  assert.doesNotMatch(table, /reversedIds/)
})

test('both full-period export surfaces use uncapped guarded pagination', () => {
  for (const path of [
    'src/renderer/features/currentAccounts/components/AccountDetailPage.tsx',
    'src/renderer/features/treasury/TreasuryStatementSection.tsx',
  ]) {
    const text = source(path)
    assert.match(text, /collectAllPages/)
    assert.doesNotMatch(text, /index\s*<\s*100/)
  }
})
