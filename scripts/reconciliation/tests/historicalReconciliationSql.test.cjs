'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const repositoryRoot = path.resolve(__dirname, '..', '..', '..');
const ledgerPath = path.join(repositoryRoot, 'docs', 'review-stage-12', 'final-findings.csv');
const sqlPath = path.join(repositoryRoot, 'scripts', 'reconciliation', 'HistoricalReconciliationDetection.sql');
const inventoryPath = path.join(repositoryRoot, 'docs', 'release-readiness', 'PHASE3_HISTORICAL_RECONCILIATION.md');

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

  if (quoted) {
    throw new Error('Unterminated quoted field in Stage 12 CSV');
  }
  if (field.length > 0 || row.length > 0) {
    row.push(field);
    rows.push(row);
  }

  const headers = rows.shift();
  return rows
    .filter((values) => values.some((value) => value.length > 0))
    .map((values) => Object.fromEntries(headers.map((header, index) => [header, values[index] ?? ''])));
}

function countOccurrences(source, needle) {
  return source.split(needle).length - 1;
}

function stripSqlCommentsAndStrings(source) {
  return source
    .replace(/\/\*[\s\S]*?\*\//g, ' ')
    .replace(/--[^\r\n]*/g, ' ')
    .replace(/'(?:''|[^'])*'/g, "''");
}

const ledger = parseCsv(fs.readFileSync(ledgerPath, 'utf8'));
const sql = fs.readFileSync(sqlPath, 'utf8');
const inventory = fs.readFileSync(inventoryPath, 'utf8');

const candidates = ledger.filter(({ historical_data_reconciliation: classification }) =>
  classification === 'DEFINITE_IF_AFFECTED_ROWS_EXIST' || classification === 'POTENTIAL');
const definite = candidates.filter(({ historical_data_reconciliation: classification }) =>
  classification === 'DEFINITE_IF_AFFECTED_ROWS_EXIST');
const potential = candidates.filter(({ historical_data_reconciliation: classification }) =>
  classification === 'POTENTIAL');

assert.equal(definite.length, 7, 'Stage 12 definite candidate count changed');
assert.equal(potential.length, 21, 'Stage 12 potential candidate count changed');
assert.equal(candidates.length, 28, 'Stage 12 total candidate count changed');

assert.match(sql, /^-- READ-ONLY DETECTION ONLY\.$/m);
assert.match(sql, /^-- NO REPAIR IS AUTHORIZED\.$/m);
assert.match(sql, /^-- RUN ONLY WITH A DATABASE ROLE THAT CANNOT WRITE\.$/m);

const findingHeaders = [...sql.matchAll(/^-- Finding: (.+)$/gm)].map((match) => match[1].trim());
assert.equal(findingHeaders.length, 28, 'Master SQL must contain exactly 28 finding sections');
assert.equal(new Set(findingHeaders).size, 28, 'Finding sections must be unique');

for (const candidate of candidates) {
  const sectionHeader = `-- Finding: ${candidate.key}`;
  assert.equal(countOccurrences(sql, sectionHeader), 1, `${candidate.key} must have one SQL section`);
  assert.equal(
    countOccurrences(inventory, `| \`${candidate.key}\` |`),
    1,
    `${candidate.key} must have one inventory row`,
  );

  const sectionStart = sql.indexOf(sectionHeader);
  const nextStart = sql.indexOf('\n-- Finding: ', sectionStart + sectionHeader.length);
  const section = sql.slice(sectionStart, nextStart === -1 ? sql.length : nextStart);
  assert.match(
    section,
    new RegExp(`^-- Historical classification: ${candidate.historical_data_reconciliation}$`, 'm'),
    `${candidate.key} SQL classification must match Stage 12`,
  );
  for (const requiredLabel of [
    'Purpose:',
    'Authoritative source:',
    'Affected condition:',
    'Safe bucket:',
    'Ambiguous bucket:',
    'No automatic repair:',
  ]) {
    assert.match(section, new RegExp(`^-- ${requiredLabel}`, 'm'), `${candidate.key} is missing ${requiredLabel}`);
  }
}

const activeSql = stripSqlCommentsAndStrings(sql);
const destructiveToken = /\b(INSERT|UPDATE|DELETE|MERGE|TRUNCATE|ALTER|DROP|CREATE|CALL|COPY)\b/i;
assert.doesNotMatch(activeSql, destructiveToken, 'Active SQL contains a mutating or DDL token');

const statements = activeSql.split(';').map((statement) => statement.trim()).filter(Boolean);
assert.equal(statements.length, 28, 'Each finding must have exactly one read-only SQL statement');
for (const statement of statements) {
  assert.match(statement, /^(SELECT|WITH)\b/i, 'Every active statement must begin with SELECT or WITH');
}

const forbiddenConnectionOrSecret = /(jdbc:|postgres(?:ql)?:\/\/|DATABASE_URL|DATABASE_HOST|PGPASSWORD|credential_ciphertext|credential_nonce|payload_ciphertext|\bpassword\b)/i;
assert.doesNotMatch(sql, forbiddenConnectionOrSecret, 'SQL pack contains connection or secret material');

assert.match(sql, /WITH RECURSIVE candidates AS/);
assert.match(sql, /a\.depth < 64/);
assert.match(sql, /'SAFE_PROVEN'/);
assert.match(sql, /'LEGACY_UNKNOWN'/);
assert.match(sql, /'PROVEN'/);
assert.match(sql, /'INCOHERENT'/);

const categoryRows = inventory
  .split(/\r?\n/)
  .filter((line) => /^\| `Stage/.test(line))
  .map((line) => line.split('|').map((cell) => cell.trim()).filter(Boolean));
assert.equal(categoryRows.length, 28, 'Inventory must contain exactly 28 candidate rows');

const allowedCategories = new Set([
  'READ_ONLY_DETECTABLE',
  'DETECTABLE_WITH_PROVENANCE_TRAVERSAL',
  'AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE',
  'PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED',
  'NO_LONGER_ACTIONABLE',
]);
const categoryCounts = new Map();
for (const row of categoryRows) {
  const category = row[4];
  assert.ok(allowedCategories.has(category), `Unexpected Phase 3 category: ${category}`);
  categoryCounts.set(category, (categoryCounts.get(category) ?? 0) + 1);
}
assert.equal(categoryCounts.get('READ_ONLY_DETECTABLE'), 2);
assert.equal(categoryCounts.get('DETECTABLE_WITH_PROVENANCE_TRAVERSAL'), 1);
assert.equal(categoryCounts.get('AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE'), 11);
assert.equal(categoryCounts.get('PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED'), 13);
assert.equal(categoryCounts.get('NO_LONGER_ACTIONABLE'), 1);

assert.match(inventory, /PREPARED \/ LIVE DATA NOT SCANNED/);
assert.doesNotMatch(inventory, /automatic repair[^\n|]*\bYES\b/i);

console.log(
  'historical reconciliation source contract: 28 candidates '
    + '(7 definite, 21 potential), 28 read-only sections - PASS',
);
