const test = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const crypto = require('node:crypto')

const repositoryRoot = path.resolve(__dirname, '..', '..')
const backupSource = fs.readFileSync(path.join(repositoryRoot, 'scripts', 'Backup-HalErp.ps1'), 'utf8')
const restoreSource = fs.readFileSync(path.join(repositoryRoot, 'scripts', 'Restore-HalErp.ps1'), 'utf8')
const runbookSource = fs.readFileSync(path.join(repositoryRoot, 'docs', 'production', 'BACKUP_RESTORE.md'), 'utf8')

function indexOfOrFail(source, fragment) {
  const index = source.indexOf(fragment)
  assert.notEqual(index, -1, `Missing source contract: ${fragment}`)
  return index
}

function createSyntheticBackup(directory, timestamp) {
  const archive = path.join(directory, `HALERP_source_${timestamp}.dump`)
  const metadata = path.join(directory, `HALERP_source_${timestamp}.json`)
  const body = Buffer.from(`synthetic archive ${timestamp}`, 'utf8')
  fs.writeFileSync(archive, body)
  fs.writeFileSync(metadata, JSON.stringify({
    file: path.basename(archive),
    bytes: body.length,
    sha256: crypto.createHash('sha256').update(body).digest('hex').toUpperCase()
  }))
  const oldDate = new Date(Date.now() - 100 * 24 * 60 * 60 * 1000)
  fs.utimesSync(archive, oldDate, oldDate)
  fs.utimesSync(metadata, oldDate, oldDate)
  return { archive, metadata }
}

function modeledRetention(directory, retentionDays, skipRetentionCleanup) {
  if (skipRetentionCleanup) return
  const cutoff = Date.now() - retentionDays * 24 * 60 * 60 * 1000
  const pattern = /^HALERP_[A-Za-z0-9_-]+_\d{8}T\d{6}Z\.(dump|json)$/
  for (const name of fs.readdirSync(directory)) {
    const candidate = path.join(directory, name)
    if (pattern.test(name) && fs.statSync(candidate).mtimeMs < cutoff) fs.unlinkSync(candidate)
  }
}

test('nested safety backup explicitly skips retention while ordinary backup retains it', () => {
  assert.match(backupSource, /\[switch\]\$SkipRetentionCleanup/)
  assert.match(backupSource, /if \(-not \$SkipRetentionCleanup\) \{[\s\S]*?Get-ChildItem/)
  assert.match(restoreSource, /Backup-HalErp\.ps1'\) -BackupDirectory \$directory -SkipRetentionCleanup/)
})

test('synthetic expired selected archive and metadata survive skipped nested retention', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'halerp-b02-source-contract-'))
  try {
    const selected = createSyntheticBackup(root, '20200101T000000Z')
    const other = createSyntheticBackup(root, '20190101T000000Z')
    modeledRetention(root, 14, true)
    assert.equal(fs.existsSync(selected.archive), true)
    assert.equal(fs.existsSync(selected.metadata), true)
    assert.equal(fs.existsSync(other.archive), true)
  } finally {
    const resolved = path.resolve(root)
    assert.equal(resolved.startsWith(path.resolve(os.tmpdir()) + path.sep), true)
    assert.equal(path.basename(resolved).startsWith('halerp-b02-source-contract-'), true)
    fs.rmSync(resolved, { recursive: true, force: true })
  }
})

test('synthetic ordinary retention still removes expired matching backups', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'halerp-b02-source-contract-'))
  try {
    const expired = createSyntheticBackup(root, '20200101T000000Z')
    modeledRetention(root, 14, false)
    assert.equal(fs.existsSync(expired.archive), false)
    assert.equal(fs.existsSync(expired.metadata), false)
  } finally {
    const resolved = path.resolve(root)
    assert.equal(resolved.startsWith(path.resolve(os.tmpdir()) + path.sep), true)
    assert.equal(path.basename(resolved).startsWith('halerp-b02-source-contract-'), true)
    fs.rmSync(resolved, { recursive: true, force: true })
  }
})

test('archive and metadata are held read-only and protected for the operation lifetime', () => {
  assert.match(restoreSource, /\$archiveProtection = \[System\.IO\.File\]::Open\([\s\S]*?\[System\.IO\.FileShare\]::Read\)/)
  assert.match(restoreSource, /\$metadataProtection = \[System\.IO\.File\]::Open\([\s\S]*?\[System\.IO\.FileShare\]::Read\)/)
  assert.match(restoreSource, /finally \{[\s\S]*?\$metadataProtection\.Dispose\(\)[\s\S]*?\$archiveProtection\.Dispose\(\)/)
})

test('metadata identity, length, SHA-256, and its own fingerprint are validated', () => {
  assert.match(restoreSource, /\$metadata\.file -cne \$archiveName/)
  assert.match(restoreSource, /\[long\]\$metadata\.bytes -ne \$archiveItem\.Length/)
  assert.match(restoreSource, /Get-FileHash -LiteralPath \$ArchivePath -Algorithm SHA256/)
  assert.match(restoreSource, /Get-FileHash -LiteralPath \$MetadataPath -Algorithm SHA256/)
  assert.match(restoreSource, /Selected backup archive changed after preflight validation/)
  assert.match(restoreSource, /Selected backup metadata changed after preflight validation/)
})

test('second validation occurs after safety backup and before first destructive phase', () => {
  const safetyBackup = indexOfOrFail(restoreSource, "Backup-HalErp.ps1') -BackupDirectory $directory -SkipRetentionCleanup")
  const revalidation = indexOfOrFail(restoreSource, 'Assert-RestoreInput -ArchivePath $archive -MetadataPath $metadataPath -ExpectedArchiveHash')
  const destructivePhase = indexOfOrFail(restoreSource, "$operationPhase = 'RESTORE'")
  const drop = indexOfOrFail(restoreSource, '& $dropdb')
  const create = indexOfOrFail(restoreSource, '& $createdb')
  assert.ok(safetyBackup < revalidation)
  assert.ok(revalidation < destructivePhase)
  assert.ok(destructivePhase < drop)
  assert.ok(destructivePhase < create)
})

test('safety-backup failure remains pre-destructive', () => {
  const safetyBackup = indexOfOrFail(restoreSource, "Backup-HalErp.ps1') -BackupDirectory $directory -SkipRetentionCleanup")
  const safetyFailure = indexOfOrFail(restoreSource, 'Safety backup of the target database failed; restore was cancelled.')
  const destructivePhase = indexOfOrFail(restoreSource, "$operationPhase = 'RESTORE'")
  assert.ok(safetyBackup < safetyFailure)
  assert.ok(safetyFailure < destructivePhase)
})

test('schema expectation has no default and is validated before command resolution', () => {
  assert.match(restoreSource, /\[string\]\$ExpectedSchemaVersion,/) 
  assert.doesNotMatch(restoreSource, /ExpectedSchemaVersion\s*=\s*['"]/)
  const required = indexOfOrFail(restoreSource, 'ExpectedSchemaVersion must be supplied explicitly.')
  const format = indexOfOrFail(restoreSource, 'ExpectedSchemaVersion has an unsupported format.')
  const commandResolution = indexOfOrFail(restoreSource, "$pgRestore = (Get-Command 'pg_restore'")
  assert.ok(required < commandResolution)
  assert.ok(format < commandResolution)
  assert.match(restoreSource, /\^\[0-9\]\+\(\?:\[\._\]\[0-9\]\+\)\*\$/)
})

test('failure phases distinguish precheck, restore execution, and post-validation', () => {
  assert.match(restoreSource, /PRE-DESTRUCTIVE VALIDATION FAILED: target database was not replaced/)
  assert.match(restoreSource, /RESTORE EXECUTION FAILURE: target replacement may have started/)
  assert.match(restoreSource, /POST-RESTORE VALIDATION FAILURE: target database was already restored\/replaced/)
})

test('post-validation mismatch cannot trigger an automatic second restore', () => {
  const restoreExecutions = restoreSource.match(/& \$pgRestore --host=/g) || []
  assert.equal(restoreExecutions.length, 1)
  const catchBlock = restoreSource.slice(indexOfOrFail(restoreSource, '    $detail = $_.Exception.Message'))
  assert.doesNotMatch(catchBlock, /& \$pgRestore --host=/)
  assert.match(restoreSource, /do not retry automatically/)
})

test('runbook supplies explicit expectation and explains input and post-restore states', () => {
  assert.match(runbookSource, /-ExpectedSchemaVersion '<expected-version>'/)
  assert.match(runbookSource, /selected restore archive and metadata are never deleted/)
  assert.match(runbookSource, /POST-RESTORE VALIDATION FAILURE/)
  assert.match(runbookSource, /already been restored\/replaced/)
  assert.match(runbookSource, /do not blindly retry/)
})

test('restore source contains no stale hardcoded schema default', () => {
  assert.doesNotMatch(restoreSource, /ExpectedSchemaVersion\s*=\s*['"]24['"]/)
  assert.doesNotMatch(restoreSource, /ExpectedSchemaVersion\s*=\s*['"]59['"]/)
})
