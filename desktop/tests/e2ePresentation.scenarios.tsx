import React, { act } from 'react'
import { createRoot } from 'react-dom/client'
import { MemoryRouter } from 'react-router-dom'
import { ProductThumbnail } from '../src/renderer/features/products/ProductThumbnail'
import { ConsignmentReceiptFormPage } from '../src/renderer/features/receiving/ConsignmentReceiptPages'
import { HksReadOnlyPage } from '../src/renderer/features/hks/HksReadOnlyPage'
import { EInvoiceTestPage } from '../src/renderer/features/einvoice/EInvoiceTestPage'

globalThis.IS_REACT_ACT_ENVIRONMENT = true
let root: ReturnType<typeof createRoot> | undefined
const fixture: any = { writes: [], images: [], revoked: [],
  auth: { currentUser: { id: 'admin', organizationId: 'org', roles: ['ORG_ADMIN'] }, selectedBranch: { id: 'branch' } } }
;(window as any).__presentation = fixture
const check = (value: unknown, message: string) => { if (!value) throw Error(message) }
const input = async (control: HTMLInputElement | HTMLSelectElement, value: string) => act(async () => {
  Object.getOwnPropertyDescriptor(control.tagName === 'SELECT' ? HTMLSelectElement.prototype : HTMLInputElement.prototype, 'value')!.set!.call(control, value)
  control.dispatchEvent(new Event(control.tagName === 'SELECT' ? 'change' : 'input', { bubbles: true }))
})
const click = async (label: string, scope: ParentNode = document) => {
  const button = Array.from(scope.querySelectorAll('button')).find(button => button.textContent === label)
  check(button && !button.disabled, 'enabled button missing: ' + label)
  await act(async () => button!.click())
}
async function mount(element: React.ReactNode) {
  if (root) await act(async () => root!.unmount())
  root = createRoot(document.getElementById('root')!)
  await act(async () => root!.render(<MemoryRouter>{element}</MemoryRouter>))
}
const nextPaint = () => new Promise<void>(resolve => requestAnimationFrame(() => resolve()))
const revoke = URL.revokeObjectURL.bind(URL)
URL.revokeObjectURL = url => { fixture.revoked.push(url); revoke(url) }
fixture.image = (url: string) => new Promise<Blob>(resolve => fixture.images.push({ url, resolve }))
const png = () => new Blob([Uint8Array.from(atob('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aX1sAAAAASUVORK5CYII='), c => c.charCodeAt(0))], { type: 'image/png' })
async function finishImage(index: number) {
  const loaded = new Promise<void>((resolve, reject) => {
    const observer = new MutationObserver(() => {
      const image = document.querySelector<HTMLImageElement>('.product-thumbnail img')
      if (image) { observer.disconnect(); image.onload = () => resolve(); image.onerror = () => reject(Error('image rejected by CSP or decoding')) }
    })
    observer.observe(document.getElementById('root')!, { subtree: true, childList: true, attributes: true })
  })
  await act(async () => fixture.images[index].resolve(png()))
  await loaded
  const image = document.querySelector<HTMLImageElement>('.product-thumbnail img')!
  check(image.complete && image.naturalWidth === 1, 'persisted PNG did not render')
  return image.src
}
const shell = <div className="app-layout"><aside className="sidebar">HAL ERP · Menü</aside><div className="workspace"><header className="topbar">Şube bağlamı</header><main className="content-area"><ConsignmentReceiptFormPage /></main></div></div>
const scenarios: Array<[string, () => Promise<void>]> = [
  ['persisted product PNG loads and replacement renders under the exact application CSP', async () => {
    await mount(<ProductThumbnail imageUrl="/image/A" name="Synthetic" />)
    const first = await finishImage(0)
    await act(async () => root!.render(<ProductThumbnail imageUrl="/image/B" name="Synthetic" />))
    const replacement = await finishImage(1)
    check(first !== replacement && fixture.revoked.includes(first), 'replacement did not release old media ownership')
    await act(async () => root!.render(<ProductThumbnail imageUrl={null} name="Synthetic" />))
    check(!document.querySelector('.product-thumbnail img') && fixture.revoked.includes(replacement), 'remove did not clear/revoke persisted media')
  }],
  ['safe self/data image sources remain usable and img-src grants only self/data/blob', async () => {
    const policy = document.querySelector('meta[http-equiv="Content-Security-Policy"]')!.getAttribute('content')!
    const sources = policy.split(';').find(directive => directive.trim().startsWith('img-src '))!.trim().split(/\s+/).slice(1)
    check(JSON.stringify(sources) === JSON.stringify(["'self'", 'data:', 'blob:']), 'unexpected broad image policy')
    for (const source of ['./synthetic.png', 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aX1sAAAAASUVORK5CYII=']) {
      const image = new Image()
      await new Promise<void>((resolve, reject) => { image.onload = () => resolve(); image.onerror = () => reject(Error('safe image source failed')); image.src = source })
      check(image.naturalWidth === 1, 'safe PNG not decoded')
    }
  }],
  ['1600x1000 consignment form contains wide line scrolling and preserves shell/controls', async () => {
    await mount(shell); await nextPaint()
    check(innerWidth === 1600 && innerHeight === 1000, 'viewport mismatch')
    check(document.documentElement.scrollWidth <= innerWidth, 'whole page has horizontal overflow')
    const sidebar = document.querySelector('.sidebar')!.getBoundingClientRect()
    check(sidebar.left >= 0 && sidebar.right <= innerWidth, 'sidebar escaped viewport')
    const viewport = document.querySelector<HTMLElement>('.table-scroll')!
    check(viewport.scrollWidth > viewport.clientWidth, 'wide line fixture did not exercise internal scrolling')
    check(getComputedStyle(viewport).overflowX === 'auto', 'line table cannot be panned internally')
    check(document.querySelectorAll('thead th').length === 8, 'required columns hidden')
    const visible = (node: Element) => { const rect = node.getBoundingClientRect(); return rect.left >= 0 && rect.right <= innerWidth }
    check(visible(document.querySelector('h1')!), 'heading needs page panning')
    check(Array.from(document.querySelectorAll('.form-grid select,.form-grid input')).every(visible), 'producer/date needs page panning')
    check(visible(document.querySelector('.document-actionbar button')!), 'save button needs page panning')
    viewport.scrollLeft = viewport.scrollWidth
    check(document.documentElement.scrollWidth <= innerWidth && sidebar.left === document.querySelector('.sidebar')!.getBoundingClientRect().left, 'internal scrolling moves shell')
  }],
  ['known consignment rejection stays localized and an unexpected error remains distinguishable', async () => {
    await mount(shell)
    await input(document.querySelector('.form-grid select')!, 'producer')
    await input(document.querySelector('select[aria-label="Ürün"]')!, 'product-0')
    await input(document.querySelector('input[aria-label="Miktar"]')!, '2')
    fixture.error = 'Bu şubede komisyon / emanet işlemleri yapılamaz. Uygun bir şube seçin veya yöneticinizden şubenin çalışma modelini kontrol etmesini isteyin.'
    await click('Taslağı Kaydet')
    check(document.querySelector('[role=alert]')?.textContent === fixture.error, 'known policy response lost')
    check(!document.body.textContent!.includes('COMMISSION_AGENT'), 'enum leaked')
    fixture.error = 'Beklenmeyen sentetik sunucu hatası.'
    await click('Taslağı Kaydet')
    check(document.querySelector('[role=alert]')?.textContent === fixture.error, 'unknown failure incorrectly mapped to policy rejection')
  }],
  ...(['HKS', 'E-belge'] as const).map(module => [module + ' secure-storage failure is actionable in the open account form', async () => {
    await mount(module === 'HKS' ? <HksReadOnlyPage /> : <EInvoiceTestPage />)
    fixture.error = `${module} hesabı kaydedilemedi. Yöneticinizin güvenli kimlik bilgisi saklama yapılandırmasını tamamlaması gerekiyor.`
    await click(module === 'HKS' ? 'Yeni HKS Hesabı' : 'Yeni hesap')
    await click(module === 'HKS' ? 'Güvenli Kaydet' : 'Oluştur', document.querySelector('.confirm-dialog')!)
    check(document.querySelector('.confirm-dialog [role=alert]')?.textContent === fixture.error, 'open form obscures safe configuration failure')
    check(document.querySelector('.confirm-dialog'), 'failed save should retain correctable form')
    check(!document.body.textContent!.includes('encryption is not configured'), 'untranslated implementation message shown')
  }] as [string, () => Promise<void>])
]
;(window as any).runPresentationScenarios = async () => {
  const results = []
  for (const [name, run] of scenarios) { try { await run(); results.push({ name, ok: true }) } catch (error: any) { results.push({ name, ok: false, error: error.stack }) } }
  if (root) await act(async () => root!.unmount())
  return results
}
