import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'

const source = (path: string): string => readFileSync(new URL(`../${path}`, import.meta.url), 'utf8')

test('inventory summary carries its applied branch through product and lot drill-down', () => {
  const summary = source('src/renderer/features/inventory/InventoryOperationSummaryPage.tsx')
  const product = source('src/renderer/features/inventory/InventoryProductDetailPage.tsx')
  const lot = source('src/renderer/features/inventory/LotDetailPage.tsx')
  assert.match(summary, /unit=\$\{row\.unit\}&branchId=\$\{applied\.branchId\}/)
  assert.match(product, /accessibleBranches\.find\(item => item\.id === requestedBranchId\)/)
  assert.match(product, /branchId=\$\{branch\.id\}/)
  assert.match(lot, /requestedBranchId \? linkedBranch : selectedBranch/)
  assert.match(lot, /branchId=\$\{branch\.id\}/)
  assert.match(product, /Bağlantıdaki şubeye erişim yetkiniz bulunmuyor/)
})

test('settlement entry and direct pages require the backend ORG_ADMIN role', () => {
  const account = source('src/renderer/features/currentAccounts/components/AccountDetailPage.tsx')
  const settlement = source('src/renderer/features/settlement/SettlementPages.tsx')
  const controller = source('../backend/src/main/java/com/halerp/backend/settlement/api/ProducerSettlementController.java')
  assert.match(account, /currentUser\?\.roles\.includes\('ORG_ADMIN'\)/)
  assert.match(settlement, /const admin = currentUser\?\.roles\.includes\('ORG_ADMIN'\) \?\? false/)
  assert.match(settlement, /if \(!producerId \|\| !admin\) return/)
  assert.match(settlement, /if \(!settlementId \|\| !canConfirmOrReverse\) return/)
  assert.match(controller, /@PreAuthorize\("hasRole\('ORG_ADMIN'\)"\)/)
})

test('settlement unit prices retain four-place precision while money totals stay monetary', () => {
  const settlement = source('src/renderer/features/settlement/SettlementPages.tsx')
  const formatting = source('src/renderer/shared/format.ts')
  assert.ok((settlement.match(/formatUnitPrice\([^)]*\.unitPrice\)/g) ?? []).length >= 2)
  assert.match(settlement, /formatMoney\(row\.grossProceedsAmount\)/)
  assert.match(formatting, /unitPriceFormatter[^\n]+minimumFractionDigits: 2, maximumFractionDigits: 4/)
  assert.match(formatting, /moneyFormatter[^\n]+minimumFractionDigits: 2, maximumFractionDigits: 2/)
})
