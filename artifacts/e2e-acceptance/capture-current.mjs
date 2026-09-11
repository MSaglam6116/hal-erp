import { mkdir, writeFile } from 'node:fs/promises'
import path from 'node:path'

const filename = process.argv[2]
if (!filename) throw new Error('Screenshot filename is required')
const targets = await (await fetch('http://127.0.0.1:9222/json/list')).json()
const target = targets.find(item => item.title === 'HAL ERP')
if (!target) throw new Error('HAL ERP target not found')
const socket = new WebSocket(target.webSocketDebuggerUrl)
const pending = new Map()
let id = 0
socket.addEventListener('message', event => {
  const message = JSON.parse(event.data)
  const request = pending.get(message.id)
  if (!request) return
  pending.delete(message.id)
  if (message.error) request.reject(new Error(message.error.message))
  else request.resolve(message.result)
})
await new Promise((resolve, reject) => {
  socket.addEventListener('open', resolve, { once: true })
  socket.addEventListener('error', reject, { once: true })
})
const send = (method, params = {}) => new Promise((resolve, reject) => {
  const requestId = ++id
  pending.set(requestId, { resolve, reject })
  socket.send(JSON.stringify({ id: requestId, method, params }))
})
await send('Page.enable')
const result = await send('Page.captureScreenshot', { format: 'png', captureBeyondViewport: false, fromSurface: true })
const directory = path.resolve('artifacts', 'e2e-acceptance', 'screenshots')
await mkdir(directory, { recursive: true })
await writeFile(path.join(directory, filename), Buffer.from(result.data, 'base64'), { flag: 'wx' })
socket.close()
process.stdout.write(filename + '\n')
