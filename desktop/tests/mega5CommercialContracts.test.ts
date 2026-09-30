import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'

const source = (path: string): string => readFileSync(new URL(`../${path}`, import.meta.url), 'utf8')

test('party selector renders customer risk only for applicable present customer evidence', () => {
  const text = source('src/renderer/features/parties/PartySelector.tsx')
  assert.match(text, /kind === 'customer' && row\.risk != null && row\.risk\.effectiveStatus !== 'NORMAL'/)
  assert.doesNotMatch(text, /row\.risk\?\.effectiveStatus !== 'NORMAL'/)
})

test('party creation payload excludes the hidden non-applicable identity', () => {
  const text = source('src/renderer/features/definitions/PartyPages.tsx')
  assert.match(text, /nationalId: type === 'INDIVIDUAL' \? clean\(fields\.nationalId\) : null/)
  assert.match(text, /taxNumber: type === 'COMPANY' \? clean\(fields\.taxNumber\) : null/)
  assert.match(text, /taxOffice: type === 'COMPANY' \? clean\(fields\.taxOffice\) : null/)
})

test('customer risk editor restores authoritative state on open, cancel, save and identity change', () => {
  const text = source('src/renderer/features/definitions/CustomerRiskPanel.tsx')
  assert.match(text, /setForm\(formFrom\(customer\.risk\)\)/)
  assert.match(text, /\[customer\.id\]/)
  assert.match(text, /function cancelEditor/)
  assert.match(text, /setForm\(formFrom\(risk\)\); onUpdated\(risk\)/)
})

test('invalid manual rules can be removed but not re-added on sale and receiving drafts', () => {
  for (const path of ['src/renderer/features/sales/components/SaleForm.tsx', 'src/renderer/features/receiving/components/GoodsReceiptForm.tsx']) {
    const text = source(path)
    assert.match(text, /disabled=\{disabled \|\| \(!selectable && !selected\)\}/)
    assert.match(text, /onClick=\{\(\) => onToggle\(rule\.id\)\}/)
  }
})

test('commercial rule guidance describes selectable manual rules and immutable clone terms truthfully', () => {
  const text = source('src/renderer/features/definitions/CommercialRulePages.tsx')
  assert.match(text, /Manuel \(satış\/mal kabul taslaklarında seçilebilir\)/)
  assert.match(text, /Kopyalama mevcut finansal şartları aynen korur/)
  assert.match(text, /Yeni Ticari Kural akışını kullanın/)
  assert.doesNotMatch(text, /henüz seçim akışı yok/)
  assert.doesNotMatch(text, /kuralı kopyalayarak yeni sürüm oluşturun/)
})
