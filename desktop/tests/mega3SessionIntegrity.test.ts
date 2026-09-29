import assert from 'node:assert/strict'
import test from 'node:test'
import { apiBlob, apiRequest, configureApiBaseUrl, setAccessToken, setUnauthorizedHandler } from '../src/renderer/api/client.ts'
import { SessionGeneration } from '../src/renderer/auth/sessionGeneration.ts'

class Deferred<T> {
  readonly promise: Promise<T>
  private resolvePromise!: (value: T) => void
  constructor() { this.promise = new Promise(resolve => { this.resolvePromise = resolve }) }
  resolve(value: T): void { this.resolvePromise(value) }
}

test('session generation rejects stale success, error and finally work after logout or login', async () => {
  const identity = new SessionGeneration()
  let user = 'A', loading = true, error: string | null = null
  const requestA = identity.capture()
  const responseA = new Deferred<string>()
  const completion = responseA.promise.then(value => {
    if (identity.isCurrent(requestA)) user = value
  }).catch(() => {
    if (identity.isCurrent(requestA)) error = 'A failed'
  }).finally(() => {
    if (identity.isCurrent(requestA)) loading = false
  })
  identity.advance() // logout
  identity.advance() // successful B login
  user = 'B'; loading = true
  responseA.resolve('A')
  await completion
  assert.equal(user, 'B')
  assert.equal(error, null)
  assert.equal(loading, true)
})

test('JSON requests bind unauthorized handling to the initiating token generation', async () => {
  configureApiBaseUrl('http://local.invalid')
  const pending = new Deferred<Response>()
  const originalFetch = globalThis.fetch
  globalThis.fetch = (() => pending.promise) as typeof fetch
  let unauthorized = 0
  setUnauthorizedHandler(() => { unauthorized += 1 })
  try {
    setAccessToken('token-A')
    const stale = apiRequest('/api/example').catch(() => undefined)
    setAccessToken('token-B')
    pending.resolve(new Response('{}', { status: 401 }))
    await stale
    assert.equal(unauthorized, 0)

    globalThis.fetch = (async () => new Response('{}', { status: 401 })) as typeof fetch
    await apiRequest('/api/example').catch(() => undefined)
    assert.equal(unauthorized, 1)
  } finally {
    globalThis.fetch = originalFetch
    setUnauthorizedHandler(null)
    setAccessToken(null)
  }
})

test('blob requests bind unauthorized handling to the initiating token generation', async () => {
  configureApiBaseUrl('http://local.invalid')
  const pending = new Deferred<Response>()
  const originalFetch = globalThis.fetch
  globalThis.fetch = (() => pending.promise) as typeof fetch
  let unauthorized = 0
  setUnauthorizedHandler(() => { unauthorized += 1 })
  try {
    setAccessToken('token-A')
    const stale = apiBlob('/api/export').catch(() => undefined)
    setAccessToken('token-B')
    pending.resolve(new Response('{}', { status: 401 }))
    await stale
    assert.equal(unauthorized, 0)

    globalThis.fetch = (async () => new Response('{}', { status: 401 })) as typeof fetch
    await apiBlob('/api/export').catch(() => undefined)
    assert.equal(unauthorized, 1)
  } finally {
    globalThis.fetch = originalFetch
    setUnauthorizedHandler(null)
    setAccessToken(null)
  }
})
