import React, { act } from 'react'
import { createRoot } from 'react-dom/client'
import { MemoryRouter, Routes, Route, useNavigate, useLocation } from 'react-router-dom'
import { PartyDetailPage, EditPartyPage } from '../src/renderer/features/definitions/PartyPages'
import { ProductDetailPage, EditProductPage } from '../src/renderer/features/definitions/ProductPages'
import { GoodsReceiptDetailPage } from '../src/renderer/features/receiving/GoodsReceiptDetailPage'
import { EditGoodsReceiptPage } from '../src/renderer/features/receiving/EditGoodsReceiptPage'
import { LotDetailPage } from '../src/renderer/features/inventory/LotDetailPage'
import { InventoryProductDetailPage } from '../src/renderer/features/inventory/InventoryProductDetailPage'
import { CloneCommercialRulePage } from '../src/renderer/features/definitions/CommercialRulePages'

globalThis.IS_REACT_ACT_ENVIRONMENT = true
let f: any, root: any
const check = (value: unknown, message: string) => { if (!value) throw Error(message) }
const deferred = () => { let resolve: any, reject: any; const promise = new Promise((a, b) => { resolve = a; reject = b }); return { promise, resolve, reject } }
const risk = { configuredStatus: 'NORMAL', effectiveStatus: 'NORMAL', reason: null, validFrom: null, validTo: null, expired: false }
const row = (id: string, name = id) => ({ id, lotId: id, productId: id, organizationId: 'org', branchId: 'branch', name, displayName: name, productName: name, productCode: id, code: id,
  businessNumber: id, customerType: 'COMPANY', producerType: 'COMPANY', active: id === 'A', risk,
  defaultUnit: 'KG', unit: 'KG', totalQuantity: '1', lotNumber: name, totalReceived: '1', totalOutgoing: '0', remainingQuantity: '1', receivedAt: '2026-10-01T00:00:00Z',
  imageUrl: '/image-' + id, receiptNumber: name, receiptDate: '2026-10-01', producerId: 'producer-' + id, notes: 'notes-' + name,
  status: f?.status ?? 'DRAFT', charges: [], selectedManualCommercialRules: [],
  items: [{ id: 'item-' + id, productId: 'product-' + id, quantity: '1', unit: 'KG', unitCost: '2' }],
  createdAt: '2026-10-01T00:00:00Z', updatedAt: '2026-10-01T00:00:00Z' })
const paths: Record<string, string> = { partyDetail: '/customers/', partyEdit: '/customer-edit/', producerDetail: '/producers/', producerEdit: '/producer-edit/', productDetail: '/products/', productEdit: '/product-edit/', receiptDetail: '/receipts/', receiptEdit: '/receipt-edit/', lot: '/lots/', inventory: '/inventory/', clone: '/clones/' }
function Probe() {
  f.navigate = useNavigate(); f.location = useLocation().pathname
  return <Routes>
    <Route path='/customers/:customerId' element={<PartyDetailPage kind='customer' />} />
    <Route path='/customer-edit/:customerId' element={<EditPartyPage kind='customer' />} />
    <Route path='/producers/:producerId' element={<PartyDetailPage kind='producer' />} />
    <Route path='/producer-edit/:producerId' element={<EditPartyPage kind='producer' />} />
    <Route path='/products/:productId' element={<ProductDetailPage />} />
    <Route path='/product-edit/:productId' element={<EditProductPage />} />
    <Route path='/receipts/:receiptId' element={<GoodsReceiptDetailPage />} />
    <Route path='/receipt-edit/:receiptId' element={<EditGoodsReceiptPage />} />
    <Route path='/lots/:lotId' element={<LotDetailPage />} />
    <Route path='/inventory/:productId' element={<InventoryProductDetailPage />} />
    <Route path='/clones/:definitionId' element={<CloneCommercialRulePage />} />
    <Route path='*' element={<div>saved</div>} />
  </Routes>
}
async function mount(page: string, status = 'DRAFT') {
  if (root) await act(async () => root.unmount())
  const branch = { id: 'branch', code: 'branch', name: 'branch' }
  f = { page, status, pending: {}, writes: [], notices: [], currentUser: { organizationId: 'org', roles: ['ORG_ADMIN'], accessibleBranches: [branch] }, selectedBranch: branch }
  f.get = (id: string) => { const d = deferred(); (f.pending[id] ??= []).push(d); return d.promise }
  f.write = async (kind: string, id: string, value: any) => { f.writes.push({ kind, id, value }); return f.mutation ? f.mutation.promise : kind === 'risk' ? {...risk,...value,effectiveStatus:value.status,configuredStatus:value.status} : { ...row(id), active: kind === 'active' ? value : row(id).active } }
  ;(window as any).__zip = f
  root = createRoot(document.getElementById('root')!)
  await act(async () => root.render(<MemoryRouter initialEntries={[paths[page] + 'A']}><Probe /></MemoryRouter>))
}
const navigate = async (id: string) => act(async () => f.navigate(paths[f.page] + id))
const finish = async (id: string, index = 0, name = id) => act(async () => f.pending[id][index].resolve(f.page === 'inventory' ? [] : row(id, name)))
const click = async (label: string, scope: ParentNode = document) => {
  const button = Array.from(scope.querySelectorAll('button')).find(b => b.textContent === label) as HTMLButtonElement
  check(button && !button.disabled, 'enabled button missing: ' + label)
  await act(async () => button.click())
}
const submit = async () => { const form = document.querySelector('form'); check(form, 'current form missing'); await act(async () => form!.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }))) }
const inputValue = async (input: HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement, value: string) => {
  const prototype = input instanceof HTMLSelectElement ? HTMLSelectElement.prototype : input instanceof HTMLTextAreaElement ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype
  await act(async () => { Object.getOwnPropertyDescriptor(prototype, 'value')!.set!.call(input, value); input.dispatchEvent(new Event(input instanceof HTMLSelectElement ? 'change' : 'input', { bubbles: true })) })
}
const scenarios: Array<[string, () => Promise<void>]> = []
for (const page of ['partyDetail', 'partyEdit', 'producerDetail', 'producerEdit', 'productDetail', 'productEdit', 'receiptDetail', 'receiptEdit', 'lot', 'inventory']) {
  for (const route of ['AB', 'ABC', 'ABA']) scenarios.push([page + ' ' + route + ' rejects obsolete load generations', async () => {
    await mount(page)
    await navigate('B')
    if (route.length === 3) await navigate(route[2])
    const current = route.at(-1)!, index = route === 'ABA' ? 1 : 0
    await finish(current, index, 'Fresh-' + current)
    if (route === 'ABC') await finish('B')
    await finish('A', 0, 'Old-A')
    if (route === 'ABA') await finish('B')
    const content = document.body.textContent!
    check(!content.includes('Old-A'), 'obsolete A displayed under ' + current)
    if (page.endsWith('Edit')) {
      if (page === 'receiptEdit') check(content.includes('Fresh-' + current), 'receipt form source is stale')
      else check(Array.from(document.querySelectorAll('input')).some(input => input.value === 'Fresh-' + current), 'edit values lost current identity')
      await submit()
      check(f.writes[0]?.id === current, 'edit mutation did not target current route')
      check(page === 'receiptEdit' ? f.writes[0].value.notes === 'notes-Fresh-' + current : f.writes[0].value.name === 'Fresh-' + current, 'stale fields submitted')
    } else if (page === 'partyDetail' || page === 'producerDetail' || page === 'productDetail') {
      check(document.querySelector('h1')?.textContent === 'Fresh-' + current, 'detail lost current row')
      if (current === 'A') { await click('Pasife Al'); await click('Pasife Al', document.querySelector('.confirm-dialog')!) } else await click('Aktif Et')
      check(f.writes.length === 1 && f.writes[0].id === current && f.writes[0].value === (current !== 'A'), 'active request borrowed stale state')
    } else if (page === 'receiptDetail') {
      check(document.querySelector('h1')?.textContent === 'Fresh-' + current, 'receipt lost current row')
      await click('Mal Kabulü Tamamla'); await click('Tamamla', document.querySelector('.confirm-dialog')!)
      check(f.writes[0]?.id === current, 'receipt action targeted obsolete row')
    } else if (page === 'lot') check(document.querySelector('h1')?.textContent === 'Fresh-' + current, 'lot lost current row')
    else check(document.querySelector('h1')?.textContent === current, 'inventory lost current row')
  }])
}
for (const page of ['partyEdit', 'productEdit', 'receiptEdit']) scenarios.push([page + ' removes loaded A form during B load', async () => {
  await mount(page); await finish('A'); await navigate('B'); check(!document.querySelector('form'), 'obsolete form remains actionable'); await finish('B'); await submit(); check(f.writes[0]?.id === 'B', 'valid B save failed')
}])
for (const action of ['complete', 'cancel', 'reverse']) scenarios.push(['receipt stale ' + action + ' dialog removed, current B action works', async () => {
  await mount('receiptDetail', action === 'reverse' ? 'COMPLETED' : 'DRAFT'); await finish('A')
  const label = action === 'complete' ? 'Mal Kabulü Tamamla' : action === 'cancel' ? 'Taslağı İptal Et' : 'Mal Kabulü Tersine Al'
  await click(label); await navigate('B'); check(!document.querySelector('.confirm-dialog'), 'old receipt dialog retained'); await finish('B'); await click(label)
  await click(action === 'complete' ? 'Tamamla' : label, document.querySelector('.confirm-dialog')!)
  check(f.writes.length === 1 && f.writes[0].kind === action && f.writes[0].id === 'B', 'wrong receipt action target')
}])
scenarios.push(['product edit clears stale media selection and current B remove/upload works', async () => {
  await mount('productEdit'); await finish('A'); await click('Görseli Kaldır'); await navigate('B'); await finish('B'); await submit()
  check(f.writes.length === 1 && f.writes[0].id === 'B', 'A remove leaked to B')
  await mount('productEdit'); await navigate('B'); await finish('B'); await click('Görseli Kaldır'); await submit()
  check(f.writes[1]?.kind === 'remove' && f.writes[1].id === 'B', 'valid B removal failed')
  await mount('productEdit'); await navigate('B'); await finish('B'); const file = new File(['png'], 'B.png', { type: 'image/png' }); const input = document.querySelector('input[type=file]')!; Object.defineProperty(input, 'files', { value: [file] }); await act(async () => input.dispatchEvent(new Event('change', { bubbles: true }))); await submit()
  check(f.writes[1]?.kind === 'upload' && f.writes[1].id === 'B', 'valid B upload failed')
}])
for (const page of ['partyDetail', 'productDetail', 'partyEdit', 'productEdit', 'receiptDetail', 'receiptEdit']) scenarios.push([page + ' obsolete mutation completion cannot alter B or navigate', async () => {
  await mount(page); await finish('A'); f.mutation = deferred()
  if (page.endsWith('Edit')) { if (page === 'productEdit') await click('Görseli Kaldır'); await submit() }
  else if (page === 'receiptDetail') { await click('Mal Kabulü Tamamla'); await click('Tamamla', document.querySelector('.confirm-dialog')!) }
  else { await click('Pasife Al'); await click('Pasife Al', document.querySelector('.confirm-dialog')!) }
  await navigate('B'); await finish('B'); await act(async () => f.mutation.resolve(row('A', 'obsolete-mutation')))
  check(f.location === paths[page] + 'B' && !document.body.textContent!.includes('obsolete-mutation'), 'obsolete completion changed current UI/navigation')
  check(f.writes.every((write: any) => write.id === 'A') && (page !== 'productEdit' || f.writes.length === 1), 'obsolete continuation sent media mutation')
}])
scenarios.push(['product A upload selection cannot carry into B save', async () => {
  await mount('productEdit'); await finish('A');
  const input = document.querySelector('input[type=file]')!
  Object.defineProperty(input, 'files', { value: [new File(['A'], 'A.png', { type: 'image/png' })] })
  await act(async () => input.dispatchEvent(new Event('change', { bubbles: true })))
  await navigate('B'); await finish('B'); await submit()
  check(f.writes.length === 1 && f.writes[0].id === 'B', 'stale A upload sent for B')
}])
scenarios.push(['product options are owned by their edit route generation', async () => {
  await mount('productEdit'); f.deferOptions = []; await navigate('B'); await finish('B'); await navigate('C'); await finish('C')
  const requests = f.deferOptions
  check(requests.length === 6, 'expected two complete option batches')
  await act(async () => requests.slice(3).forEach((d: any) => d.resolve({ content: [{ id: 'C', name: 'Fresh-C-option', active: true }] })))
  await act(async () => requests.slice(0, 3).forEach((d: any) => d.resolve({ content: [{ id: 'B', name: 'Old-B-option', active: true }] })))
  const options = Array.from(document.querySelectorAll('datalist option')).map(o => o.getAttribute('value'))
  check(options.includes('Fresh-C-option') && !options.includes('Old-B-option'), 'obsolete option batch populated C')
}])
scenarios.push(['customer risk completion cannot overwrite B and current B risk mutation works', async () => {
  await mount('partyDetail'); await finish('A'); await click('Risk Durumunu Düzenle'); f.mutation = deferred(); await click('Kaydet')
  await navigate('B'); await finish('B'); const pending = f.mutation; f.mutation = null
  await act(async () => pending.resolve({ ...risk, configuredStatus: 'BLOCKED', effectiveStatus: 'BLOCKED', reason: 'Old-A-risk' }))
  check(document.querySelector('h1')?.textContent === 'B' && !document.body.textContent!.includes('Old-A-risk'), 'obsolete risk changed B')
  await click('Risk Durumunu Düzenle'); await inputValue(document.querySelector('.risk-panel select')!, 'WARNING'); await inputValue(document.querySelector('.risk-panel textarea')!, 'B-risk'); await click('Kaydet')
  check(f.writes.length === 2 && f.writes[1].id === 'B' && f.writes[1].value.reason === 'B-risk', 'valid B risk mutation failed')
}])
for (const page of ['partyDetail', 'productDetail', 'receiptDetail']) scenarios.push([page + ' stale dialog cannot enable A mutation during B load', async () => {
  await mount(page); await finish('A'); await click(page === 'receiptDetail' ? 'Mal Kabulü Tamamla' : 'Pasife Al')
  await navigate('B'); check(!document.querySelector('.confirm-dialog'), 'obsolete mutation dialog retained')
  await finish('B'); check(f.writes.length === 0, 'route change submitted stale mutation')
}])
for (const route of ['AB', 'ABC', 'ABA']) scenarios.push(['rule clone ' + route + ' rejects obsolete source and submits only current fields', async () => {
  await mount('clone'); await navigate('B'); if (route.length === 3) await navigate(route[2]); const current = route.at(-1)!
  await finish(current, route === 'ABA' ? 1 : 0, 'Fresh-' + current); if (route === 'ABC') await finish('B'); await finish('A', 0, 'Old-A'); if (route === 'ABA') await finish('B')
  check(!document.body.textContent!.includes('Old-A'), 'obsolete source displayed'); await submit()
  check(f.writes[0]?.id === current && f.writes[0].value.name === 'Fresh-' + current + ' V2', 'clone payload borrowed obsolete source')
}])
scenarios.push(['rule clone clears stale form and ignores obsolete save navigation', async () => {
  await mount('clone'); await finish('A'); f.mutation = deferred(); await submit(); await navigate('B'); check(!document.querySelector('form'), 'stale clone form retained'); await finish('B')
  await act(async () => f.mutation.resolve(row('obsolete-clone'))); check(f.location === '/clones/B', 'obsolete clone completion navigated away from B')
}])
for (const page of ['partyDetail', 'producerDetail']) {
  for (const active of [true, false]) scenarios.push([page + ' availability explanation matches ' + (active ? 'ACTIVE' : 'INACTIVE'), async () => {
    await mount(page)
    if (!active) await navigate('B')
    await finish(active ? 'A' : 'B')
    const explanation = document.querySelector('.info-panel')
    check(active ? !explanation : explanation?.textContent?.includes('kullanılamaz'), 'availability copy contradicts entity state')
  }])
}
scenarios.push(['reactivated NORMAL customer has no unavailability warning and retains separate risk messaging', async () => {
  await mount('partyDetail'); await navigate('B'); await finish('B'); await click('Aktif Et')
  check(f.writes[0]?.id === 'B' && f.writes[0].value === true, 'reactivation request failed')
  check(!document.querySelector('.info-panel'), 'reactivated customer still described as unavailable')
  check(document.querySelector('.risk-panel')?.textContent?.includes('Normal'), 'NORMAL risk projection was lost')
}])
;(window as any).runZipScenarios = async () => {
  const results = []
  for (const [name, run] of scenarios) { try { await run(); results.push({ name, ok: true }) } catch (e: any) { results.push({ name, ok: false, error: e.stack }) } }
  if (root) await act(async () => root.unmount())
  return results
}
