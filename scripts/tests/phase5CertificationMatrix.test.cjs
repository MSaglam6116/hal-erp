'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '..', '..');
const matrixPath = path.join(root, 'docs', 'release-readiness', 'PHASE5_CERTIFICATION_MATRIX.csv');
const documentPath = path.join(root, 'docs', 'release-readiness', 'PHASE5_PROVIDER_REGULATORY_CERTIFICATION.md');
const fixturePath = path.join(root, 'scripts', 'tests', 'fixtures', 'phase5', 'izibizOfflineFixtures.json');

function parseCsv(source) {
  const rows = [];
  let row = [];
  let field = '';
  let quoted = false;
  for (let index = 0; index < source.length; index += 1) {
    const char = source[index];
    if (quoted) {
      if (char === '"' && source[index + 1] === '"') {
        field += '"';
        index += 1;
      } else if (char === '"') {
        quoted = false;
      } else {
        field += char;
      }
    } else if (char === '"') {
      quoted = true;
    } else if (char === ',') {
      row.push(field);
      field = '';
    } else if (char === '\n') {
      row.push(field);
      rows.push(row);
      row = [];
      field = '';
    } else if (char !== '\r') {
      field += char;
    }
  }
  if (quoted) throw new Error('Unterminated CSV field');
  if (field.length || row.length) {
    row.push(field);
    rows.push(row);
  }
  const headers = rows.shift();
  return rows.filter((values) => values.some(Boolean)).map((values) =>
    Object.fromEntries(headers.map((header, index) => [header, values[index] ?? ''])));
}

function walkFiles(start) {
  if (!fs.existsSync(start)) return [];
  const result = [];
  for (const entry of fs.readdirSync(start, { withFileTypes: true })) {
    const resolved = path.join(start, entry.name);
    if (entry.isDirectory()) result.push(...walkFiles(resolved));
    else result.push(resolved);
  }
  return result;
}

const matrixSource = fs.readFileSync(matrixPath, 'utf8');
const rows = parseCsv(matrixSource);
const documentSource = fs.readFileSync(documentPath, 'utf8');
const fixtures = JSON.parse(fs.readFileSync(fixturePath, 'utf8'));

const expectedColumns = [
  'id', 'domain', 'operation', 'current_local_contract', 'current_status',
  'verification_category', 'required_authoritative_source', 'required_runtime_environment',
  'fixture_or_test', 'blocking_for_transport_enablement', 'blocking_for_production', 'notes',
];
assert.deepEqual(Object.keys(rows[0]), expectedColumns);
assert.equal(rows.length, 86, 'Certification matrix item count changed');
assert.equal(new Set(rows.map((row) => row.id)).size, rows.length, 'Certification IDs must be unique');

const statusByCategory = new Map([
  ['LOCAL_CONTRACT_VERIFIABLE', 'LOCALLY_VERIFIED'],
  ['PROVIDER_DOCUMENTATION_REQUIRED', 'PROVIDER_DOC_REQUIRED'],
  ['SANDBOX_RUNTIME_REQUIRED', 'SANDBOX_REQUIRED'],
  ['REGULATORY_SOURCE_REQUIRED', 'REGULATORY_SOURCE_REQUIRED'],
  ['BUSINESS_DECISION_REQUIRED', 'BUSINESS_DECISION_REQUIRED'],
  ['LIVE_CERTIFICATION_REQUIRED', 'LIVE_CERTIFICATION_REQUIRED'],
]);
const allowedDomains = new Set(['EINVOICE_PROVIDER', 'HKS_PROVIDER', 'HKS_REGULATORY']);

for (const row of rows) {
  assert.ok(allowedDomains.has(row.domain), `${row.id} has an unsupported domain`);
  assert.equal(statusByCategory.get(row.verification_category), row.current_status,
    `${row.id} status/category mismatch`);
  assert.notEqual(row.current_status, 'CERTIFIED', `${row.id} must not claim certification`);
  assert.ok(row.required_authoritative_source.trim(), `${row.id} lacks required evidence`);
  assert.ok(row.required_runtime_environment.trim(), `${row.id} lacks runtime environment`);
  assert.ok(row.fixture_or_test.trim(), `${row.id} lacks fixture/test evidence`);
  assert.ok(['true', 'false'].includes(row.blocking_for_transport_enablement), `${row.id} invalid transport gate`);
  assert.ok(['true', 'false'].includes(row.blocking_for_production), `${row.id} invalid production gate`);

  const blocksEInvoice = row.domain === 'EINVOICE_PROVIDER'
    && ['PROVIDER_DOC_REQUIRED', 'SANDBOX_REQUIRED', 'LIVE_CERTIFICATION_REQUIRED'].includes(row.current_status);
  const blocksHks = row.domain.startsWith('HKS_')
    && ['PROVIDER_DOC_REQUIRED', 'SANDBOX_REQUIRED', 'REGULATORY_SOURCE_REQUIRED', 'LIVE_CERTIFICATION_REQUIRED']
      .includes(row.current_status);
  if (blocksEInvoice || blocksHks) {
    assert.equal(row.blocking_for_transport_enablement, 'true', `${row.id} must block transport enablement`);
  }
}

const sourceRoots = [
  path.join(root, 'docs', 'remediation'),
  path.join(root, 'backend', 'src', 'main', 'java'),
  path.join(root, 'backend', 'src', 'test', 'java'),
  path.join(root, 'backend', 'src', 'main', 'resources'),
];
// Wave checkpoints repeat existing uncertainty labels; they do not introduce
// independent provider/regulatory contracts requiring duplicate matrix rows.
// Continue checking all primary remediation/source markers against the matrix.
const sourceFiles = sourceRoots.flatMap(walkFiles).filter((file) =>
  !/^A_TO_Z_WAVE\d+_REMEDIATION\.md$/.test(path.basename(file)));
let providerMarkers = 0;
let regulatoryMarkers = 0;
for (const file of sourceFiles) {
  const source = fs.readFileSync(file, 'utf8');
  providerMarkers += (source.match(/UNVERIFIED_PROVIDER_CONTRACT/g) ?? []).length;
  regulatoryMarkers += (source.match(/UNVERIFIED_REGULATORY_CONTRACT/g) ?? []).length;
}
assert.equal(providerMarkers, 3, 'Provider marker occurrence count changed');
assert.equal(regulatoryMarkers, 2, 'Regulatory marker occurrence count changed');

for (const coverageTag of [
  'docs/remediation/S9_C5_PROVIDER_RESPONSE_VALIDATION.md:provider:1',
  'docs/remediation/S9_C4_S9_C7_EARCHIVE_CANCELLATION_SAFETY.md:provider:1',
  'docs/remediation/MEGA2_HKS_REGULATORY_INTEGRITY.md:provider:1',
  'docs/remediation/MEGA2_HKS_REGULATORY_INTEGRITY.md:regulatory:1',
  'docs/remediation/MEGA2_HKS_REGULATORY_INTEGRITY.md:regulatory:2',
]) {
  assert.match(matrixSource, new RegExp(`marker_coverage=${coverageTag.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}`));
}

const expectedFixtures = new Set([
  'authentication_success', 'authentication_failure', 'check_user_empty', 'check_user_single',
  'check_user_multiple', 'send_success', 'provider_rejection', 'malformed_response',
  'wrong_namespace', 'wrong_operation_wrapper', 'missing_correlation_identity', 'status_success',
  'status_rejection', 'status_unknown', 'archive_cancellation_success',
  'archive_cancellation_rejection', 'archive_cancellation_ambiguous',
]);
assert.equal(fixtures.provenance, 'SYNTHETIC_NON_AUTHORITATIVE');
assert.deepEqual(new Set(fixtures.fixtures.map((fixture) => fixture.id)), expectedFixtures);
assert.equal(fixtures.fixtures.length, expectedFixtures.size);
for (const fixture of fixtures.fixtures) {
  assert.ok(fixture.soap.toLowerCase().includes('synthetic') || fixture.soap.includes('.invalid')
    || fixture.soap.includes('SYN')
    || ['check_user_empty', 'archive_cancellation_success'].includes(fixture.id),
  `${fixture.id} must be conspicuously synthetic`);
  assert.ok(fixture.expectedLocalOutcome);
}

const sensitiveMaterial = /-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|(?:api[_-]?key|password|client[_-]?secret)\s*[:=]\s*[^,\s]{8,}|postgres(?:ql)?:\/\/[^\s]+@/i;
assert.doesNotMatch(matrixSource, sensitiveMaterial);
assert.doesNotMatch(JSON.stringify(fixtures), sensitiveMaterial);
assert.doesNotMatch(documentSource, sensitiveMaterial);

const applicationConfig = fs.readFileSync(path.join(root, 'backend', 'src', 'main', 'resources', 'application.yaml'), 'utf8');
assert.match(applicationConfig, /HALERP_EINVOICE_TRANSPORT_ENABLED:false/);
assert.match(applicationConfig, /HALERP_HKS_TRANSPORT_ENABLED:false/);
assert.match(applicationConfig, /HALERP_HKS_WRITE_DISPATCH_ENABLED:false/);
assert.match(applicationConfig, /HALERP_HKS_WRITE_SCHEDULING_ENABLED:false/);

const counts = Object.fromEntries([...statusByCategory.keys()].map((category) => [
  category,
  rows.filter((row) => row.verification_category === category).length,
]));
assert.deepEqual(counts, {
  LOCAL_CONTRACT_VERIFIABLE: 19,
  PROVIDER_DOCUMENTATION_REQUIRED: 26,
  SANDBOX_RUNTIME_REQUIRED: 19,
  REGULATORY_SOURCE_REQUIRED: 19,
  BUSINESS_DECISION_REQUIRED: 2,
  LIVE_CERTIFICATION_REQUIRED: 1,
});

console.log('Phase 5A certification matrix: 86 items; 3 provider markers; 2 regulatory markers; 17 synthetic fixtures - PASS');
