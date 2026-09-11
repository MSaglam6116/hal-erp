import readline from 'node:readline'
import { mkdir, writeFile } from 'node:fs/promises'
import path from 'node:path'

const artifactRoot = path.resolve('artifacts', 'e2e-acceptance', 'screenshots')

const targets = await (await fetch('http://127.0.0.1:9222/json/list')).json()
const target = targets.find(item => item.title === 'HAL ERP')
if (!target) throw new Error('HAL ERP Electron target was not found')
const debuggerUrl = target.webSocketDebuggerUrl || `ws://127.0.0.1:9222/devtools/page/${target.id}`

const socket = new WebSocket(debuggerUrl)
const pending = new Map()
const events = []
let sequence = 0

socket.addEventListener('message', event => {
  const message = JSON.parse(event.data)
  if (message.id) {
    const request = pending.get(message.id)
    if (!request) return
    pending.delete(message.id)
    if (message.error) request.reject(new Error(message.error.message))
    else request.resolve(message.result)
    return
  }
  if (message.method === 'Runtime.exceptionThrown' ||
      message.method === 'Runtime.consoleAPICalled' ||
      message.method === 'Network.loadingFailed' ||
      (message.method === 'Network.responseReceived' && message.params.response.status >= 400)) {
    events.push({ at: new Date().toISOString(), method: message.method, params: message.params })
  }
})

await new Promise((resolve, reject) => {
  socket.addEventListener('open', resolve, { once: true })
  socket.addEventListener('error', reject, { once: true })
})

function send(method, params = {}) {
  return new Promise((resolve, reject) => {
    const id = ++sequence
    pending.set(id, { resolve, reject })
    socket.send(JSON.stringify({ id, method, params }))
  })
}

async function evaluate(expression, awaitPromise = true) {
  const result = await send('Runtime.evaluate', {
    expression,
    awaitPromise,
    returnByValue: true,
    userGesture: true
  })
  if (result.exceptionDetails) throw new Error(result.exceptionDetails.exception?.description || result.exceptionDetails.text)
  return result.result.value
}

const wait = ms => new Promise(resolve => setTimeout(resolve, ms))

async function until(expression, timeout = 20000) {
  const deadline = Date.now() + timeout
  while (Date.now() < deadline) {
    if (await evaluate(expression)) return true
    await wait(150)
  }
  throw new Error(`Timed out waiting for: ${expression}`)
}

async function execute(command) {
  switch (command.op) {
    case 'dump':
      return evaluate(`(() => ({
        url: location.href,
        title: document.title,
        text: document.body.innerText,
        fields: [...document.querySelectorAll('input,select,textarea')].filter(e => e.getClientRects().length).map(e => ({tag:e.tagName,type:e.type,id:e.id,name:e.name,placeholder:e.placeholder,value:e.value,disabled:e.disabled,options:e.tagName==='SELECT'?[...e.options].map(o=>({text:o.text,value:o.value})):undefined,label:e.labels?.[0]?.innerText?.trim()})),
        actions: [...document.querySelectorAll('button,a')].filter(e => e.getClientRects().length).map(e => ({tag:e.tagName,text:e.innerText.trim(),href:e.getAttribute('href'),disabled:e.disabled}))
      }))()`)
    case 'eval':
      return evaluate(command.expression, command.awaitPromise !== false)
    case 'wait':
      return until(command.expression, command.timeout)
    case 'text':
      return until(`document.body.innerText.includes(${JSON.stringify(command.text)})`, command.timeout)
    case 'click':
      return evaluate(`(() => {
        const root = document.querySelector('dialog[open]') || document
        const candidates = [...root.querySelectorAll('button,a,[role=button]')].filter(e => e.getClientRects().length && !e.disabled)
        const element = candidates.find(e => e.innerText.trim() === ${JSON.stringify(command.text)}) || candidates.find(e => e.innerText.trim().includes(${JSON.stringify(command.text)}))
        if (!element) throw new Error('Visible action not found: ' + ${JSON.stringify(command.text)})
        element.focus(); element.click(); return { tag: element.tagName, text: element.innerText.trim(), href: element.getAttribute('href') }
      })()`)
    case 'selector-click':
      return evaluate(`(() => { const e=document.querySelector(${JSON.stringify(command.selector)}); if(!e) throw new Error('Selector not found'); e.focus(); e.click(); return true })()`)
    case 'field':
      return evaluate(`(() => {
        const wanted=${JSON.stringify(command.label)}
        const all=[...document.querySelectorAll('input,select,textarea')].filter(e=>e.getClientRects().length)
        const e=all.find(e=>e.labels&&[...e.labels].some(l=>l.innerText.trim().startsWith(wanted))) || all.find(e=>e.id===wanted||e.name===wanted||e.placeholder===wanted)
        if(!e) throw new Error('Visible field not found: '+wanted)
        const proto=e instanceof HTMLSelectElement?HTMLSelectElement.prototype:e instanceof HTMLTextAreaElement?HTMLTextAreaElement.prototype:HTMLInputElement.prototype
        Object.getOwnPropertyDescriptor(proto,'value').set.call(e,${JSON.stringify(command.value)})
        e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true})); e.blur()
        return {tag:e.tagName,type:e.type,value:e.value,label:e.labels?.[0]?.innerText?.trim()}
      })()`)
    case 'shot': {
      const result = await send('Page.captureScreenshot', { format: 'png', captureBeyondViewport: false, fromSurface: true })
      await mkdir(artifactRoot, { recursive: true })
      const output = path.join(artifactRoot, command.filename)
      await writeFile(output, Buffer.from(result.data, 'base64'), { flag: 'wx' })
      return { filename: output }
    }
    case 'errors':
      return events
    case 'clear-errors':
      events.length = 0
      return true
    default:
      throw new Error(`Unknown operation: ${command.op}`)
  }
}

await send('Runtime.enable')
await send('Network.enable')
await send('Page.enable')
process.stdout.write(JSON.stringify({ ready: true, target: target.id }) + '\n')

const input = readline.createInterface({ input: process.stdin, crlfDelay: Infinity })
for await (const line of input) {
  if (!line.trim()) continue
  try {
    const command = JSON.parse(line)
    const result = await execute(command)
    process.stdout.write(JSON.stringify({ ok: true, result }) + '\n')
  } catch (error) {
    process.stdout.write(JSON.stringify({ ok: false, error: error.stack || error.message }) + '\n')
  }
}
