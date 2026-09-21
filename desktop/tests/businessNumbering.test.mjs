import assert from 'node:assert/strict'
import test from 'node:test'
import { readFileSync, readdirSync } from 'node:fs'
import { dirname, join, relative } from 'node:path'
import { fileURLToPath } from 'node:url'
import { parse as parseTsx } from '@babel/parser'

const root = join(dirname(fileURLToPath(import.meta.url)), '../src/renderer')
const source = path => readFileSync(join(root, path), 'utf8')
const parse = path => parseTsx(source(path), {sourceType:'module', plugins:['typescript','jsx']})
function visit(node, action, ancestors=[]) {
  if(!node||typeof node!=='object')return
  if(node.type)action(node,ancestors)
  for(const [key,value] of Object.entries(node)) {
    if(['loc','comments','tokens'].includes(key))continue
    if(Array.isArray(value))value.forEach(child=>visit(child,action,[node,...ancestors]))
    else if(value&&typeof value==='object')visit(value,action,[node,...ancestors])
  }
}
const generated = /\b(businessNumber|saleNumber|receiptNumber|transferNumber|lotNumber)\b/
function attrs(node) { return new Map(node.attributes.filter(a=>a.type==='JSXAttribute').map(a=>[a.name.name,a.value])) }
function expression(a,name) { return a.get(name)?.expression }
function text(node) { return JSON.stringify(node) }
function files(directory) { return readdirSync(directory, {withFileTypes:true}).flatMap(entry => entry.isDirectory() ? files(join(directory,entry.name)) : [join(directory,entry.name)]) }

test('shared automatic field is read-only, has no edit handler and announces deferred allocation', () => {
  const tree=parse('shared/BusinessNumberField.tsx'); let count=0
  visit(tree,node=>{ if(node.type==='JSXOpeningElement'&&node.name.name==='input') {
    count++; const a=attrs(node); assert.ok(a.has('readOnly')); assert.equal(a.get('readOnly'),null); assert.ok(!a.has('onChange')); assert.match(text(a.get('value')),/Otomatik oluşturulacak/)
  } })
  assert.equal(count,1)
})

test('each affected form renders its automatic field inside a form, never in a callback or outside it', () => {
  const expected = new Map([
    ['features/sales/components/SaleForm.tsx',0], ['features/receiving/components/GoodsReceiptForm.tsx',0],
    ['features/inventory/StockTransferFormPage.tsx',1], ['features/inventory/NewStockAdjustmentPage.tsx',1],
    ['features/treasury/TreasuryTransferPages.tsx',1], ['features/definitions/PartyPages.tsx',2],
    ['features/currentAccounts/components/TransactionDialog.tsx',1]
  ])
  for(const [file,total] of expected) {
    const tree=parse(file); let count=0
    visit(tree,(node,ancestors)=>{ if(node.type==='JSXOpeningElement'&&node.name.name==='BusinessNumberField') {
      count++; let inside=false
      for(const parent of ancestors) {
        assert.notEqual(parent.type,'JSXExpressionContainer', `${file}: field must not be an event-handler expression`)
        if(parent.type==='JSXElement'&&parent.openingElement.name.name==='form'){inside=true;break}
      }
      assert.ok(inside,`${file}: automatic field must belong to its form`)
      assert.ok(!attrs(node).has('onChange'),file)
    } })
    assert.equal(count,total,file)
  }
})

test('renderer has no editable generated-number inputs except list search filters', () => {
  for(const file of files(root).filter(path=>path.endsWith('.tsx'))) {
    const name=relative(root,file).replaceAll('\\','/'); const tree=parse(name)
    visit(tree,node=>{if(node.type==='JSXOpeningElement'&&node.name.name==='input') {
      const a=attrs(node), value=text(expression(a,'value'))??''
      if(generated.test(value)&&a.has('onChange')) {
        assert.ok(['features/sales/SalesListPage.tsx','features/receiving/ReceivingListPage.tsx','features/inventory/StockTransfersPage.tsx'].includes(name),name)
        assert.match(value,/filters|filter/i,name)
      }
    }})
  }
})

test('external collection/payment reference remains editable and automatic values are absent from document payloads', () => {
  let external=0
  visit(parse('features/currentAccounts/components/TransactionDialog.tsx'),node=>{
    if(node.type==='JSXOpeningElement'&&node.name.name==='input') {
      const a=attrs(node); if(expression(a,'value')?.name==='referenceNumber') { external++; assert.ok(a.has('onChange')); assert.ok(!a.has('readOnly')) }
    }
  })
  assert.equal(external,1)
  for(const file of ['features/sales/components/SaleForm.tsx','features/receiving/components/GoodsReceiptForm.tsx','features/inventory/StockTransferFormPage.tsx']) {
    let payloads=0
    visit(parse(file),node=>{if(node.type==='VariableDeclarator'&&node.id.name==='payload'&&node.init?.type==='ObjectExpression') {
      payloads++; for(const property of node.init.properties) assert.ok(!generated.test(property.key?.name??''),file)
    }})
    assert.equal(payloads,1,file)
  }
})

test('printable sale/receiving pages retain business references and statements show batched source labels', () => {
  for(const [file,field] of [['features/sales/SaleDetailPage.tsx','saleNumber'],['features/receiving/GoodsReceiptDetailPage.tsx','receiptNumber']]) {
    assert.match(source(file),/<ExportMenu/); assert.match(source(file),/<PrintLetterhead/); assert.ok(source(file).includes(field))
  }
  for(const file of ['features/currentAccounts/components/FinancialMovementTable.tsx','features/treasury/TreasuryStatementSection.tsx']) assert.match(source(file),/businessReference/)
  assert.match(source('features/inventory/components/InventoryMovementTable.tsx'),/sourceType === 'STOCK_ADJUSTMENT'[^\n]+sourceNumber/)
})
