const targets = await (await fetch('http://127.0.0.1:9222/json/list')).json()
const target = targets.find(item => item.title === 'HAL ERP')
if (!target) throw new Error('HAL ERP target not found')
const version = await (await fetch('http://127.0.0.1:9222/json/version')).json()
const socket = new WebSocket(version.webSocketDebuggerUrl)
const pending = new Map()
let id = 0
socket.addEventListener('message', event => {
  const message = JSON.parse(event.data)
  const request = pending.get(message.id)
  if (!request) return
  pending.delete(message.id)
  message.error ? request.reject(new Error(message.error.message)) : request.resolve(message.result)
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
const { windowId } = await send('Browser.getWindowForTarget', { targetId: target.id })
await send('Browser.setWindowBounds', { windowId, bounds: { windowState: 'normal' } })
await send('Runtime.evaluate', { expression: 'window.focus()' })
socket.close()
process.stdout.write(String(windowId) + '\n')
