import assert from 'node:assert/strict'
import test from 'node:test'
import { isRendererNavigation } from '../src/shared/rendererNavigation.ts'

for (const url of ['halerp://app/index.html', 'halerp://app/app/reports/sales?from=2026-10-01#table']) {
  test(`accepts canonical renderer: ${url}`, () => assert.equal(isRendererNavigation(url), true))
}
for (const url of ['halerp://other/index.html', 'file:///synthetic.html', 'data:text/html,halerp://app',
  'javascript:location="halerp://app"', 'http://app/index.html', 'https://app/index.html', 'not a URL',
  'halerp://app.evil/index.html', 'halerp://app@evil/index.html', 'halerp://evil@app/index.html',
  'halerp://app:123/index.html', 'halerp://app%2Fevil/index.html', 'halerp://%61pp/index.html',
  'halerp:halerp://app/index.html', 'data:halerp://app/index.html']) {
  test(`rejects unrelated destination: ${url}`, () => assert.equal(isRendererNavigation(url), false))
}
test('only the explicitly configured HTTP development origin is allowed', () => {
  assert.equal(isRendererNavigation('http://localhost:5173/app', 'http://localhost:5173'), true)
  for (const url of ['http://localhost:5174/app', 'https://localhost:5173/app', 'file:///synthetic', 'data:text/html,test']) {
    assert.equal(isRendererNavigation(url, 'http://localhost:5173'), false)
  }
})
test('opaque origins demonstrate why origin equality cannot enforce renderer identity', () => {
  assert.equal(new URL('halerp://app').origin, 'null')
  assert.equal(new URL('data:text/html,test').origin, 'null')
  assert.equal(isRendererNavigation('data:text/html,test'), false)
})
