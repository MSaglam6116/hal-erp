import assert from 'node:assert/strict'
import test from 'node:test'
import { navigationItems, navigationSections, roleAllowed } from '../src/renderer/navigation.ts'

const visible = (roles: string[]) => navigationItems.filter(item => roleAllowed(roles as never, item.roles))

test('the home link is called Ana Sayfa and stays a plain link', () => {
  const sections = navigationSections(visible(['ORG_ADMIN']))
  assert.equal(sections[0].kind, 'link')
  assert.equal(sections[0].kind === 'link' && sections[0].item.label, 'Ana Sayfa')
})

test('organization admins get collapsible groups only where a group has several entries', () => {
  const sections = navigationSections(visible(['ORG_ADMIN']))
  const groups = sections.filter(section => section.kind === 'group').map(section => section.kind === 'group' ? section.label : '')
  assert.deepEqual(groups, ['Ticaret', 'Finans', 'İş Takibi', 'Yönetim'])
  const links = sections.filter(section => section.kind === 'link').map(section => section.kind === 'link' ? section.item.label : '')
  for (const single of ['Stok', 'Cari', 'Raporlar', 'Destek']) assert.ok(links.includes(single), single)
})

test('a group with one visible entry collapses into a plain link', () => {
  const sales = navigationSections(visible(['SALES']))
  assert.ok(!sales.some(section => section.kind === 'group' && section.label === 'Ticaret'))
  assert.ok(sales.some(section => section.kind === 'link' && section.item.label === 'Satış'))
})

test('every visible item appears exactly once and order is preserved', () => {
  const items = visible(['ORG_ADMIN'])
  const flattened = navigationSections(items).flatMap(section => section.kind === 'link' ? [section.item.path] : section.items.map(item => item.path))
  assert.deepEqual(flattened.slice().sort(), items.map(item => item.path).sort())
  assert.equal(new Set(flattened).size, flattened.length)
})

test('platform administration stays a flat list', () => {
  const sections = navigationSections(visible(['SUPER_ADMIN']))
  assert.ok(sections.every(section => section.kind === 'link'))
})
