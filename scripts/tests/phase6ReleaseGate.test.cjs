const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')

const root = path.resolve(__dirname, '../..')

function read(relative) {
  return fs.readFileSync(path.join(root, relative), 'utf8')
}

function csv(text) {
  const rows = []
  let row = []
  let field = ''
  let quoted = false
  for (let i = 0; i < text.length; i += 1) {
    const ch = text[i]
    if (quoted) {
      if (ch === '"' && text[i + 1] === '"') { field += '"'; i += 1 }
      else if (ch === '"') quoted = false
      else field += ch
    } else if (ch === '"') quoted = true
    else if (ch === ',') { row.push(field); field = '' }
    else if (ch === '\n') { row.push(field.replace(/\r$/, '')); rows.push(row); row = []; field = '' }
    else field += ch
  }
  if (field || row.length) { row.push(field.replace(/\r$/, '')); rows.push(row) }
  const header = rows.shift()
  return rows.filter(values => values.some(Boolean)).map(values => Object.fromEntries(header.map((key, index) => [key, values[index] ?? ''])))
}

const gates = csv(read('docs/release-readiness/PHASE6_RELEASE_GATE.csv'))
assert.equal(gates.length, 21)
assert.deepEqual(gates.map(row => row.gate_id), Array.from({ length: 21 }, (_, index) => `RR-${String(index + 1).padStart(2, '0')}`))

const allowed = new Set([
  'PASS_LOCAL', 'PASS_RUNTIME', 'DEFERRED_RUNTIME', 'DEFERRED_PROVIDER', 'DEFERRED_REGULATORY',
  'DEFERRED_LIVE_DATA', 'BLOCKED_BY_ENVIRONMENT', 'BUSINESS_DECISION_REQUIRED', 'NEW_DEFECT'
])
for (const gate of gates) {
  assert.ok(allowed.has(gate.current_status), `${gate.gate_id} has an unsupported status`)
  if (gate.current_status === 'PASS_RUNTIME') {
    assert.equal(gate.production_blocker, 'false', `${gate.gate_id} passed but remains a production blocker`)
    assert.equal(gate.transport_blocker, 'false', `${gate.gate_id} passed but remains a transport blocker`)
  }
  assert.ok(gate.owner_dependency.trim(), `${gate.gate_id} lacks owner/dependency`)
  assert.ok(gate.required_evidence.trim(), `${gate.gate_id} lacks required evidence`)
  assert.ok(gate.future_action.trim(), `${gate.gate_id} lacks a future action`)
  if (gate.current_status.startsWith('DEFERRED_') || gate.current_status === 'BLOCKED_BY_ENVIRONMENT') {
    assert.notEqual(gate.current_status, 'PASS_LOCAL')
  }
}

const required = new Set(Array.from({ length: 20 }, (_, index) => `RR-${String(index + 1).padStart(2, '0')}`))
assert.ok([...required].every(id => gates.some(row => row.gate_id === id)), 'a mandatory Phase 1-5 gate is missing')

const phase5 = csv(read('docs/release-readiness/PHASE5_CERTIFICATION_MATRIX.csv'))
const unresolvedTransport = phase5.filter(row => row.blocking_for_transport_enablement === 'true' && row.current_status !== 'LOCALLY_VERIFIED')
assert.equal(unresolvedTransport.length, 65)

const uat = read('docs/release-readiness/PHASE6_SYNTHETIC_UAT.md')
for (const area of ['Organization/Auth', 'Receiving', 'Inventory', 'Sale', 'Financial/Current Account', 'Treasury',
  'Settlement', 'Reporting', 'E-Document Local', 'HKS Local', 'Onboarding/Import', 'Audit/Provenance',
  'Desktop Identity', 'Subscription/Reference']) {
  assert.ok(uat.includes(`| ${area} |`), `missing UAT area: ${area}`)
}
assert.ok(uat.includes('| **TOTAL** | **76** | **63** | **13** | **0** |'))
assert.ok(uat.includes('OFFLINE_SYNTHETIC_UAT = PASS'))
const matrixText = uat.slice(uat.indexOf('## Synthetic UAT matrix'), uat.indexOf('## Area totals'))
const matrixRows = matrixText.split(/\r?\n/)
  .filter(line => line.startsWith('| ') && !line.startsWith('| Area ') && !line.startsWith('|---'))
  .map(line => line.split('|').slice(1, -1).map(value => value.trim()))
assert.equal(matrixRows.length, 76)
assert.equal(matrixRows.filter(row => row[3] === 'PASS_LOCAL').length, 63)
assert.equal(matrixRows.filter(row => row[3].startsWith('DEFERRED_') || row[3] === 'BLOCKED_BY_ENVIRONMENT' || row[3] === 'BUSINESS_DECISION_REQUIRED').length, 13)
assert.equal(matrixRows.filter(row => row[3] === 'NEW_DEFECT').length, 0)

const decision = read('docs/release-readiness/PHASE6_FINAL_RELEASE_GATE.md')
assert.ok(decision.includes('PRODUCTION_RELEASE_GATE = NOT_READY'))
assert.ok(!decision.includes('PRODUCTION_RELEASE_GATE = READY'))
assert.ok(decision.includes('65 unresolved transport blockers'))

const combined = `${read('docs/release-readiness/PHASE6_RELEASE_GATE.csv')}\n${uat}\n${decision}`
assert.ok(!/\b(?:CERTIFIED|PRODUCTION_RELEASE_GATE\s*=\s*READY)\b/.test(combined), 'unsupported certification/readiness claim')
assert.ok(!/(?:postgres(?:ql)?:\/\/|jdbc:postgresql:|DATABASE_PASSWORD\s*=|PGPASSWORD\s*=|BEGIN (?:RSA |EC )?PRIVATE KEY)/i.test(combined), 'connection string or secret-like content found')

console.log(`Phase 6 release gate source contract passed: ${gates.length} gates, 76 scenarios, 63 PASS_LOCAL, 13 deferred, ${unresolvedTransport.length} transport blockers.`)
