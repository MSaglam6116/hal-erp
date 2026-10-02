'use strict'

const test = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const { execFileSync } = require('node:child_process')
const semver = require('semver')
const root = path.resolve(__dirname, '..')
const pkg = require('../package.json')
const lock = require('../package-lock.json')
const entries = name => Object.entries(lock.packages).filter(([file]) => file.endsWith('/node_modules/' + name) || file === 'node_modules/' + name)
const minimum = { undici: { 6: '6.28.1', 7: '7.29.1' }, 'brace-expansion': { 1: '1.1.21', 2: '2.1.7', 5: '5.0.12' }, 'fast-uri': { 3: '3.1.8' } }

test('every affected lockfile copy is patched, installed consistently and registry-integrity protected', () => {
  for (const [name, versions] of Object.entries(minimum)) {
    assert.ok(entries(name).length > 0)
    for (const [file, entry] of entries(name)) {
      const floor = versions[semver.major(entry.version)]
      assert.ok(floor, 'unexpected major: ' + file)
      assert.ok(semver.gte(entry.version, floor), file + ' remains affected')
      assert.match(entry.resolved, /^https:\/\/registry\.npmjs\.org\//)
      assert.match(entry.integrity, /^sha512-[A-Za-z0-9+/]+={0,2}$/)
      assert.equal(require(path.join(root, file, 'package.json')).version, entry.version)
    }
  }
})

test('effective build Node and embedded Undici meet the selected toolchain contract', () => {
  const selected = fs.readFileSync(path.join(root, '..', '.node-version'), 'utf8').trim()
  assert.ok(semver.satisfies(selected, pkg.engines.node))
  assert.ok(semver.satisfies(process.versions.node, pkg.engines.node))
  assert.ok(semver.gte(process.versions.undici, '7.29.1'))
})

function runtime(executable) {
  // Run only Node's version probe, never the application's main/configuration or a network request.
  return JSON.parse(execFileSync(executable, ['-'], {
    input: 'console.log(JSON.stringify(process.versions))', encoding: 'utf8', windowsHide: true,
    env: { ELECTRON_RUN_AS_NODE: '1' }, timeout: 15000
  }))
}

test('installed Electron stays on major 44 with patched embedded Undici', () => {
  const actual = runtime(require('electron'))
  assert.equal(actual.electron, lock.packages['node_modules/electron'].version)
  assert.equal(semver.major(actual.electron), 44)
  assert.ok(semver.gte(actual.undici, '7.29.1'))
  assert.ok(semver.gte(actual.node, '24.21.0'))
})

test('rebuilt packaged executable carries the patched runtime and ASAR contains exactly the compiled application', () => {
  const actual = runtime(path.join(root, 'release/win-unpacked/HAL ERP.exe'))
  assert.equal(actual.electron, lock.packages['node_modules/electron'].version)
  assert.ok(semver.gte(actual.undici, '7.29.1'))
  assert.ok(semver.gte(actual.node, '24.21.0'))
  const asar = require('@electron/asar'), archive = path.join(root, 'release/win-unpacked/resources/app.asar')
  const listed = asar.listPackage(archive).map(file => file.replace(/^[\\/]+/, '').replaceAll('\\', '/'))
  const expected = ['package.json']
  function walk(relative) {
    for (const entry of fs.readdirSync(path.join(root, relative), { withFileTypes: true })) {
      const file = relative + '/' + entry.name
      if (entry.isDirectory()) walk(file)
      else {
        expected.push(file)
        assert.deepEqual(asar.extractFile(archive, file.split('/').join(path.sep)), fs.readFileSync(path.join(root, file)), file)
      }
    }
  }
  // Test helper directories under out are temporary and must have been removed before packaging.
  walk('out/main'); walk('out/preload'); walk('out/renderer')
  const files = listed.filter(file => !asar.statFile(archive, file.split('/').join(path.sep)).files)
  assert.deepEqual(files.sort(), expected.sort())
  assert.equal(listed.some(file => file.includes('node_modules')), false)
})

for (const major of [1, 2, 5]) {
  test(`brace-expansion ${major}.x preserves ordinary globs and bounds hostile nesting/comma parsing`, () => {
    const [file] = entries('brace-expansion').find(([, entry]) => semver.major(entry.version) === major)
    const module = require(path.join(root, file))
    const expand = typeof module === 'function' ? module : module.expand
    assert.deepEqual(expand('out/{main,preload}/index.js'), ['out/main/index.js', 'out/preload/index.js'])
    assert.doesNotThrow(() => expand('{'.repeat(5000) + 'a,b' + '}'.repeat(5000)))
    assert.doesNotThrow(() => expand('{' + '{a},'.repeat(7000) + 'b}'))
  })
}

test('real builder file matchers retain application inclusion and source/dependency exclusions', () => {
  const { FileMatcher } = require('app-builder-lib/out/fileMatcher')
  const matcher = new FileMatcher(root, root, value => value, pkg.build.files)
  const patterns = []; matcher.computeParsedPatterns(patterns)
  const matches = file => patterns.some(pattern => pattern.match(file))
  for (const file of ['out/main/index.js', 'out/preload/index.js', 'out/renderer/assets/app.js', 'package.json']) assert.equal(matches(file), true, file)
  for (const file of ['src/main/index.ts', 'tests/private.cjs', 'node_modules/undici/index.js', 'package-lock.json']) assert.equal(matches(file), false, file)
})

test('patched fast-uri rejects port injection and preserves ordinary URI roundtrips without network activity', () => {
  const uri = require('fast-uri')
  assert.throws(() => uri.serialize({ scheme: 'http', host: 'trusted.example', port: '@127.0.0.1:8124', path: '/app' }), /port.*malformed/i)
  const value = 'https://trusted.example:443/app?x=1'
  assert.equal(uri.serialize(uri.parse(value)), 'https://trusted.example/app?x=1')
})

test('current NSIS builder configuration passes the real AJV validation boundary', async () => {
  const { validateConfiguration } = require('app-builder-lib/out/util/config/config')
  await validateConfiguration(pkg.build, { isEnabled: false })
})
