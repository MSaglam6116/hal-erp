import React, { useEffect } from 'react'
import { createRoot } from 'react-dom/client'
import { flushSync } from 'react-dom'
import { MemoryRouter, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { NotificationProvider } from '../../src/renderer/shared/notifications'
import { UnsavedChangesProvider, useUnsavedChanges } from '../../src/renderer/shared/UnsavedChangesContext'
import { KeyboardShortcutsProvider } from '../../src/renderer/shortcuts/KeyboardShortcutsContext'
import { AppShell } from '../../src/renderer/routes/AppShell'
import { GoodsReceiptForm } from '../../src/renderer/features/receiving/components/GoodsReceiptForm'
import { SaleForm } from '../../src/renderer/features/sales/components/SaleForm'
import { NewStockAdjustmentPage } from '../../src/renderer/features/inventory/NewStockAdjustmentPage'
import { PlatformOrganizationCreatePage } from '../../src/renderer/features/platform/PlatformOrganizationCreatePage'
import { NewPartyPage, EditPartyPage } from '../../src/renderer/features/definitions/PartyPages'
import { definitionsApi } from '../../src/renderer/features/definitions/api'
import { NotesSection } from '../../src/renderer/features/operational/NotesSection'
import { receivingApi } from '../../src/renderer/features/receiving/api'
import { salesApi } from '../../src/renderer/features/sales/api'
import { inventoryApi } from '../../src/renderer/features/inventory/api'
import { platformApi } from '../../src/renderer/features/platform/api'
import { operationalApi } from '../../src/renderer/features/operational/api'
import { SubscriptionPage } from '../../src/renderer/features/subscription/SubscriptionPage'
import { subscriptionApi } from '../../src/renderer/features/subscription/api'

const testWindow = window as any
testWindow.findTestField = (text: string, root = document) => [...root.querySelectorAll('label')].find(label => {
  const copy = label.cloneNode(true) as HTMLElement
  copy.querySelectorAll('input,textarea,select').forEach(input => input.remove())
  return copy.textContent?.trim() === text
})?.querySelector('input,textarea')
testWindow.desktop = { platform: 'win32', setUnsavedChanges: (dirty: boolean) => { testWindow.nativeDirty = dirty } }
testWindow.testAuth = {
  currentUser: { organizationId: 'test-organization', roles: ['ORG_ADMIN'], accessibleBranches: [{id: 'branch-a', code: 'A', name: 'Test şubesi'}] },
  platformUser: { id: 'platform-admin' },
  sessionUser: { roles: ['ORG_ADMIN', 'SUPER_ADMIN'], firstName: 'Test', lastName: 'Kullanıcı' },
  subscription: { usable: true, status:'ACTIVE', startsAt:'2026-09-10T10:00:00Z', endsAt:null, durationValue:1, durationUnit:'MONTHS', productSku:'TEST', productName:'Test paketi' }, selectedBranch: {id: 'branch-a', code: 'A', name: 'Test şubesi'},
  logout: () => { testWindow.writes.push('logout') }
}

async function write(kind: string, payload: unknown, submissionKey?: string) {
  testWindow.writes.push({kind, payload, submissionKey})
  if (testWindow.deferSave) await new Promise(resolve => { testWindow.finishSave = resolve })
  if (testWindow.failSave) throw new Error('Test save failure')
  return {id: 'saved'} as any
}
definitionsApi.createCustomer = async (_org, payload, key) => write('customer', payload, key)
definitionsApi.createProducer = async (_org, payload, key) => write('producer', payload, key)
definitionsApi.updateCustomer = async (_id, payload) => write('customerUpdate', payload)
definitionsApi.updateProducer = async (_id, payload) => write('producerUpdate', payload)
definitionsApi.getCustomer = async () => ({id:'customer-a',businessNumber:'MUS-000001',customerType:'INDIVIDUAL',name:'Kayıtlı müşteri'}) as any
definitionsApi.getProducer = async () => ({id:'producer-a',businessNumber:'URE-000001',producerType:'INDIVIDUAL',name:'Kayıtlı müstahsil'}) as any
subscriptionApi.overview = async () => ({ packages: [{id:'package-a',sku:'TEST',name:'Test paketi',durationValue:1,durationUnit:'MONTHS',currentPrice:{netAmount:100,vatRate:20,grossAmount:120}}] }) as any
subscriptionApi.orders = async () => []
subscriptionApi.createOrder = async productId => {
  await write('subscriptionOrder', {productId})
  return {id:'order-a',orderReference:'HAL-SIP-000001',status:'AWAITING_PAYMENT',productName:'Test paketi',netAmount:100,vatRate:20,vatAmount:20,grossAmount:120,createdAt:'2026-09-10T10:00:00Z'} as any
}
for (const api of [receivingApi, salesApi]) {
  api.selectableManualRules = async () => []
  api.previewRules = async (_organization, _date, subtotal) => ({
    baseAmount: subtotal, matchingRules: [], automaticCommercialAdjustment: '0',
    manualCommercialAdjustment: '0', totalCommercialAdjustment: '0', calculatedTotal: subtotal
  })
}
inventoryApi.getBranchInventory = async () => []
inventoryApi.createAdjustment = async (_branch, payload) => write('adjustment', payload)
platformApi.products = async () => []
platformApi.provision = async payload => write('provision', payload)
const savedNote = {id: 'note-a', title: 'Kayıtlı başlık', content: 'Kayıtlı not', editable: true,
  authorName: 'Test', createdAt: '2026-09-10T10:00:00Z', updatedAt: '2026-09-10T10:00:00Z', archivedAt: null}
operationalApi.notes = async () => [savedNote] as any
operationalApi.createNote = async payload => write('createNote', payload)
operationalApi.updateNote = async (_id, payload) => write('updateNote', payload)
operationalApi.archiveNote = async id => write('archiveNote', id)

function Receipt({mode}: {mode: 'create' | 'edit'}) {
  const navigate = useNavigate()
  return <GoodsReceiptForm mode={mode} organizationId="test-organization" branchLabel="Test şubesi"
    initialValues={{producerId: 'producer-a', receiptNumber: '', receiptDate: '2026-09-10', notes: '',
      selectedManualCommercialRuleIds: [], items: [{key: 'line-a', productId: 'product-a', quantity: '2', unit: 'CRATE', unitCost: '3.50',
        notes: '', unitWeightKg: '', grossWeightKg: '', tareWeightKg: '', netWeightKg: ''}]}}
    persistedManualRules={[]} loadingLookups={false} onSubmit={payload => write('receipt', payload)}
    onSaved={saved => navigate(`/app/receiving/${saved.id}`)} />
}
function Sale({mode}: {mode: 'create' | 'edit'}) {
  const navigate = useNavigate()
  return <SaleForm mode={mode} organizationId="test-organization" branchLabel="Test şubesi"
    initialValues={{customerId: 'customer-a', saleNumber: '', saleDate: '2026-09-10', notes: '', selectedManualCommercialRuleIds: [],
      items: [{key: 'line-a', productId: 'product-a', quantity: '2', unit: 'CRATE', unitPrice: '3.50', notes: ''}]}}
    persistedManualRules={[]} inventory={new Map()} loadingLookups={false} refreshingStock={false} onRefreshStock={() => {}}
    onSubmit={payload => write('sale', payload)} onSaved={saved => navigate(`/app/sales/${saved.id}`)} />
}
function Probe() {
  const location = useLocation(), navigate = useNavigate()
  const { dirty, setDirty, guardAction } = useUnsavedChanges()
  useEffect(() => {
    testWindow.testState = {path: location.pathname + location.search + location.hash, dirty}
    testWindow.goBack = () => guardAction(() => navigate(-1))
    testWindow.goTo = (path: string) => guardAction(() => navigate(path))
    testWindow.clearThenNavigate = () => { setDirty(false); guardAction(() => navigate('/app/saved-immediately')) }
  }, [location, dirty, setDirty, guardAction, navigate])
  return null
}
let version = 0
const root = createRoot(document.getElementById('root')!)
testWindow.mountUnsavedTest = (path: string) => {
  testWindow.writes = []; testWindow.failSave = false; testWindow.deferSave = false
  flushSync(() => root.render(<React.StrictMode><MemoryRouter key={++version} initialEntries={['/app/return?from=history#row', path]}>
    <NotificationProvider><UnsavedChangesProvider><KeyboardShortcutsProvider><Probe /><Routes>
      <Route path="/app" element={<AppShell />}>
        <Route path="definitions/customers/new" element={<NewPartyPage kind="customer" />} />
        <Route path="definitions/producers/new" element={<NewPartyPage kind="producer" />} />
        <Route path="definitions/customers/:customerId/edit" element={<EditPartyPage kind="customer" />} />
        <Route path="definitions/producers/:producerId/edit" element={<EditPartyPage kind="producer" />} />
        <Route path="receiving/new" element={<Receipt mode="create" />} />
        <Route path="receiving/draft/edit" element={<Receipt mode="edit" />} />
        <Route path="sales/new" element={<Sale mode="create" />} />
        <Route path="sales/draft/edit" element={<Sale mode="edit" />} />
        <Route path="inventory/adjustments/new" element={<NewStockAdjustmentPage />} />
        <Route path="platform/organizations/new" element={<PlatformOrganizationCreatePage />} />
        <Route path="notes-test" element={<NotesSection entityType="GOODS_RECEIPT" entityId="receipt-a" />} />
        <Route path="subscription" element={<SubscriptionPage />} />
        <Route path="*" element={<p>Hedef sayfa</p>} />
      </Route>
    </Routes></KeyboardShortcutsProvider></UnsavedChangesProvider></NotificationProvider>
  </MemoryRouter></React.StrictMode>))
}
