const assert = require('node:assert/strict')
const { mkdtempSync, readFileSync, rmSync, writeFileSync } = require('node:fs')
const { tmpdir } = require('node:os')
const { basename, dirname, join, resolve } = require('node:path')

// Exercise native disclosure behavior and real React form submission in the
// desktop's existing Chromium runtime, without adding a browser test dependency.
if (!process.versions.electron) {
  const profile = mkdtempSync(join(tmpdir(), 'hal-erp-receipt-weights-'))
  try {
    const result = require('node:child_process').spawnSync(require('electron'), [__filename, profile], {
      stdio: 'inherit', windowsHide: true, timeout: 60000
    })
    if (result.error) throw result.error
    process.exitCode = result.status ?? 1
  } finally {
    assert.equal(dirname(resolve(profile)), resolve(tmpdir()))
    assert.ok(basename(profile).startsWith('hal-erp-receipt-weights-'))
    rmSync(profile, { recursive: true, force: true, maxRetries: 3 })
  }
} else {
  const { app, BrowserWindow } = require('electron')
  app.setPath('userData', process.argv[2])
  app.disableHardwareAcceleration()
  run().then(() => app.exit(0)).catch(error => { console.error(error); app.exit(1) })

  async function run() {
    const desktopRoot = resolve(__dirname, '..')
    const mocks = {
      ProductSelector: 'export const ProductSelector = ({value, disabled, inputRef}) => <input ref={inputRef} value={value} disabled={disabled} readOnly />',
      PartySelector: 'export const PartySelector = ({value, disabled}) => <input value={value} disabled={disabled} readOnly />',
      UnsavedChangesContext: 'export const useUnsavedChanges = () => ({setDirty() {}, guardAction(action) { action() }})',
      KeyboardShortcutsContext: 'export const useShortcutActions = () => {}'
    }
    const bundle = await require('esbuild').build({
      stdin: { resolveDir: desktopRoot, loader: 'tsx', contents: `
        import React from 'react'
        import { createRoot } from 'react-dom/client'
        import { flushSync } from 'react-dom'
        import { MemoryRouter } from 'react-router-dom'
        import { GoodsReceiptForm } from './src/renderer/features/receiving/components/GoodsReceiptForm'
        import { emptyReceiptItem } from './src/renderer/features/receiving/components/ReceiptItemsEditor'
        import { receivingApi } from './src/renderer/features/receiving/api'
        receivingApi.selectableManualRules = async () => []
        receivingApi.previewRules = async (_organization, _date, subtotal) => ({
          matchingRules: [], automaticCommercialAdjustment: '0', manualCommercialAdjustment: '0', calculatedTotal: subtotal
        })
        const root = createRoot(document.getElementById('root'))
        let version = 0
        window.mountReceipt = (weights = {}, mode = 'create', disabled = false) => {
          window.savedPayload = null
          flushSync(() => root.render(<MemoryRouter><GoodsReceiptForm key={++version}
            mode={mode} organizationId="test-organization" branchLabel="Test şubesi"
            initialValues={{producerId: 'producer-a', receiptNumber: '', receiptDate: '2026-09-10', notes: '',
              selectedManualCommercialRuleIds: [], items: [{...emptyReceiptItem(), productId: 'product-a',
                quantity: '2', unit: 'CRATE', unitCost: '3.50', notes: 'Kayıtlı satır notu', ...weights}]}}
            persistedManualRules={[]} loadingLookups={disabled}
            onSubmit={async payload => { window.savedPayload = payload; return {id: 'saved-receipt'} }}
            onSaved={() => {}} /></MemoryRouter>))
        }
        window.rowSnapshot = () => [...document.querySelectorAll('.receipt-line')].map(row => ({
          open: row.querySelector('details').open,
          fields: Object.fromEntries([...row.querySelectorAll('label')].map(label => {
            const input = label.querySelector('input')
            return [label.textContent.trim(), {value: input.value, visible: input.checkVisibility(), disabled: input.disabled}]
          })),
          amount: row.querySelector('.line-amount strong').textContent
        }))
      ` },
      bundle: true, platform: 'browser', format: 'iife', jsx: 'automatic', write: false,
      plugins: [{ name: 'isolate-receipt-form', setup(build) {
        build.onResolve({ filter: /\/(ProductSelector|PartySelector|UnsavedChangesContext|KeyboardShortcutsContext)$/ }, args => ({
          path: args.path.split('/').at(-1), namespace: 'receipt-test-mock'
        }))
        build.onLoad({ filter: /.*/, namespace: 'receipt-test-mock' }, args => ({contents: mocks[args.path], loader: 'tsx', resolveDir: desktopRoot}))
      } }]
    })
    await app.whenReady()
    const win = new BrowserWindow({ show: false, width: 1366, height: 768,
      webPreferences: { nodeIntegration: false, contextIsolation: true, sandbox: true, backgroundThrottling: false } })
    win.webContents.on('console-message', event => {
      if (event.level === 'error') console.error(event.message)
    })
    const fixturePath = join(process.argv[2], 'receipt-test.html')
    writeFileSync(fixturePath, '<!doctype html><html lang="tr"><meta charset="utf-8"><body><div id="root"></div></body></html>')
    await win.loadFile(fixturePath)
    await win.webContents.insertCSS(readFileSync(join(desktopRoot, 'src/renderer/styles/app.css'), 'utf8'))
    await win.webContents.executeJavaScript(bundle.outputFiles[0].text)
    const evaluate = (fn, ...args) => win.webContents.executeJavaScript(`(${fn.toString()})(...${JSON.stringify(args)})`, true)
    const rows = () => evaluate(() => window.rowSnapshot())
    const mount = (...args) => evaluate((...args) => window.mountReceipt(...args), ...args)
    const toggle = index => evaluate(index => document.querySelectorAll('.receipt-line summary')[index].click(), index)
    const click = text => evaluate(text => [...document.querySelectorAll('button')].find(button => button.textContent.trim() === text).click(), text)
    const change = (index, label, value) => evaluate((index, label, value) => {
      const row = document.querySelectorAll('.receipt-line')[index]
      const input = [...row.querySelectorAll('label')].find(field => field.textContent.trim() === label).querySelector('input')
      if (!input.checkVisibility() || input.disabled) throw new Error(`Field is not editable: ${label}`)
      Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(input, value)
      input.dispatchEvent(new Event('input', {bubbles: true}))
    }, index, label, value)
    const save = async () => {
      await evaluate(() => document.querySelector('form').requestSubmit())
      await evaluate(() => new Promise(resolve => requestAnimationFrame(() => resolve())))
      return evaluate(() => window.savedPayload)
    }
    const weightLabels = ['Birim ağırlık (KG)', 'Brüt (KG)', 'Dara (KG)', 'Net (KG)']
    const detailLabels = [...weightLabels, 'Satır notu']
    const savedWeights = {unitWeightKg: '10.125', grossWeightKg: '20.250', tareWeightKg: '0', netWeightKg: '20.250'}

    await mount()
    let [row] = await rows()
    assert.equal(row.open, false)
    for (const label of detailLabels) assert.equal(row.fields[label].visible, false, label)
    for (const label of ['Ürün', 'Miktar', 'Birim', 'Birim maliyet']) assert.equal(row.fields[label].visible, true, label)
    assert.ok(row.amount.includes('7,00'))
    assert.equal(await evaluate(() => document.querySelector('summary').textContent), 'Ek detaylar (Opsiyonel)')
    const blankPayload = await save()
    for (const key of Object.keys(savedWeights)) assert.equal(blankPayload.items[0][key], null)
    assert.equal(blankPayload.items[0].notes, 'Kayıtlı satır notu')
    console.log('PASS: optional weights and notes start collapsed; hidden values are preserved on submission')

    await toggle(0)
    ;[row] = await rows()
    assert.equal(row.open, true)
    for (const label of detailLabels) assert.equal(row.fields[label].visible, true, label)
    await evaluate(() => document.querySelector('summary').focus())
    win.webContents.debugger.attach('1.3')
    await win.webContents.debugger.sendCommand('Emulation.setFocusEmulationEnabled', {enabled: true})
    await win.webContents.debugger.sendCommand('Input.dispatchKeyEvent', {type: 'keyDown', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13, text: '\r'})
    await win.webContents.debugger.sendCommand('Input.dispatchKeyEvent', {type: 'keyUp', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13})
    win.webContents.debugger.detach()
    assert.equal((await rows())[0].open, false, 'keyboard activation collapses the section')
    console.log('PASS: pointer expansion and keyboard collapse use the native accessible disclosure')

    await toggle(0)
    await click('+ Satır Ekle')
    await click('+ Satır Ekle')
    assert.deepEqual((await rows()).map(row => row.open), [true, false, false])
    assert.deepEqual((await rows()).map(row => row.fields['Satır notu'].visible), [true, false, false])
    await toggle(1)
    assert.deepEqual((await rows()).map(row => row.open), [true, true, false])
    await toggle(0)
    await change(1, 'Satır notu', 'İkinci satır')
    assert.deepEqual((await rows()).map(row => row.open), [false, true, false])
    assert.deepEqual((await rows()).map(row => row.fields['Satır notu'].value), ['Kayıtlı satır notu', 'İkinci satır', ''])
    await evaluate(() => document.querySelector('button[aria-label="1. satırı kaldır"]').click())
    assert.deepEqual((await rows()).map(row => row.open), [true, false])
    assert.equal((await rows())[0].fields['Satır notu'].value, 'İkinci satır')
    console.log('PASS: additions, edits and removal preserve independent disclosure state by line identity')

    await mount(savedWeights, 'edit')
    const untouchedPayload = await save()
    for (const [key, value] of Object.entries(savedWeights)) assert.equal(untouchedPayload.items[0][key], value)
    assert.equal(untouchedPayload.items[0].notes, 'Kayıtlı satır notu')
    await toggle(0)
    ;[row] = await rows()
    weightLabels.forEach((label, index) => assert.equal(row.fields[label].value, Object.values(savedWeights)[index]))
    assert.equal(row.fields['Net (KG)'].disabled, true)
    assert.equal(row.fields['Satır notu'].visible, true)
    assert.equal(row.fields['Satır notu'].value, 'Kayıtlı satır notu')
    await change(0, 'Satır notu', 'Güncel not')
    await toggle(0)
    assert.equal((await rows())[0].fields['Satır notu'].visible, false)
    await toggle(0)
    ;[row] = await rows()
    weightLabels.forEach((label, index) => assert.equal(row.fields[label].value, Object.values(savedWeights)[index]))
    assert.equal(row.fields['Satır notu'].value, 'Güncel not')
    await toggle(0)
    const editedPayload = await save()
    for (const [key, value] of Object.entries(savedWeights)) assert.equal(editedPayload.items[0][key], value)
    assert.equal(editedPayload.items[0].notes, 'Güncel not')
    assert.equal(editedPayload.items[0].quantity, '2')
    assert.equal(editedPayload.items[0].unitCost, '3.50')
    console.log('PASS: saved weights and editable notes survive hidden submission and reopening')

    await mount()
    await toggle(0)
    await change(0, 'Birim ağırlık (KG)', '12,500')
    await change(0, 'Brüt (KG)', '25,000')
    await change(0, 'Dara (KG)', '1,250')
    assert.equal((await rows())[0].fields['Net (KG)'].value, '23.750')
    assert.ok((await rows())[0].amount.includes('7,00'))
    await toggle(0)
    const enteredPayload = await save()
    assert.deepEqual(Object.fromEntries(Object.keys(savedWeights).map(key => [key, enteredPayload.items[0][key]])), {
      unitWeightKg: '12.500', grossWeightKg: '25.000', tareWeightKg: '1.250', netWeightKg: '23.750'
    })
    await toggle(0)
    assert.equal((await rows())[0].fields['Net (KG)'].value, '23.750')
    console.log('PASS: entered weights retain normalization, net calculation and persistence without changing line cost')

    await mount(savedWeights, 'edit', true)
    await toggle(0)
    for (const label of detailLabels) assert.equal((await rows())[0].fields[label].disabled, true, label)
    await mount({grossWeightKg: '1', tareWeightKg: '2'}, 'edit')
    assert.equal(await save(), null)
    assert.equal(await evaluate(() => document.querySelector('.line-error').checkVisibility()), true)
    console.log('PASS: disabled fields and visible weight validation errors keep their existing behavior')
    win.destroy()
  }
}
