[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

if ((Get-ExecutionPolicy -Scope Process) -eq 'Bypass') {
    throw 'Refusing an inherited process-level execution-policy Bypass; use the normal security policy.'
}

$repoRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$backupScript = Join-Path $repoRoot 'scripts\Backup-HalErp.ps1'
$restoreScript = Join-Path $repoRoot 'scripts\Restore-HalErp.ps1'
$runbook = Join-Path $repoRoot 'docs\production\BACKUP_RESTORE.md'
$tempParent = [System.IO.Path]::GetFullPath([System.IO.Path]::GetTempPath()).TrimEnd([System.IO.Path]::DirectorySeparatorChar) + [System.IO.Path]::DirectorySeparatorChar
$testRoot = [System.IO.Path]::GetFullPath((Join-Path $tempParent ("halerp-b02-" + [guid]::NewGuid().ToString('N'))))
if (-not $testRoot.StartsWith($tempParent, [System.StringComparison]::OrdinalIgnoreCase)) {
    throw 'Refusing to create the synthetic test root outside the operating-system temp directory.'
}

$environmentNames = @(
    'PATH', 'DATABASE_HOST', 'DATABASE_PORT', 'DATABASE_NAME', 'DATABASE_USERNAME',
    'DATABASE_PASSWORD', 'BACKUP_DIRECTORY', 'BACKUP_RETENTION_DAYS', 'PGPASSWORD',
    'PGHOST', 'PGPORT', 'PGDATABASE', 'PGUSER', 'DATABASE_URL',
    'SPRING_DATASOURCE_URL', 'SPRING_DATASOURCE_USERNAME', 'SPRING_DATASOURCE_PASSWORD',
    'FAKE_COMMAND_LOG', 'FAKE_TARGET_EXISTS', 'FAKE_SCHEMA_VERSION', 'FAKE_PGDUMP_ACTION',
    'FAKE_SELECTED_ARCHIVE', 'FAKE_RESTORE_FAIL'
)
$originalEnvironment = @{}
foreach ($name in $environmentNames) {
    $originalEnvironment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}

$passed = 0
$failed = 0

function Assert-True([bool]$Condition, [string]$Message) {
    if (-not $Condition) { throw $Message }
}

function Assert-Contains([string]$Text, [string]$Expected, [string]$Message) {
    if (-not $Text.Contains($Expected)) { throw "$Message Expected text: $Expected`nActual: $Text" }
}

function Invoke-Test([string]$Name, [scriptblock]$Body) {
    try {
        & $Body
        $script:passed++
        Write-Output "PASS $Name"
    } catch {
        $script:failed++
        Write-Output "FAIL $Name -- $($_.Exception.Message)"
    }
}

function Write-FakeTool([string]$Name, [string]$Content) {
    $path = Join-Path $script:toolDirectory "$Name.ps1"
    [System.IO.File]::WriteAllText($path, $Content, [System.Text.UTF8Encoding]::new($false))
}

function New-SyntheticArchive([string]$Directory, [string]$Timestamp = '20200101T000000Z') {
    [System.IO.Directory]::CreateDirectory($Directory) | Out-Null
    $archive = Join-Path $Directory "HALERP_source_$Timestamp.dump"
    [System.IO.File]::WriteAllText($archive, "synthetic archive $Timestamp", [System.Text.UTF8Encoding]::new($false))
    $metadata = [ordered]@{
        format = 'PostgreSQL custom archive'
        createdAtUtc = '2020-01-01T00:00:00.0000000Z'
        database = 'source'
        host = 'synthetic.invalid'
        port = 5432
        file = [System.IO.Path]::GetFileName($archive)
        bytes = (Get-Item -LiteralPath $archive).Length
        sha256 = (Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash
        pgDumpVersion = 'pg_dump (PostgreSQL) 17.0 synthetic'
        validation = 'pg_restore --list passed'
    }
    $metadataPath = [System.IO.Path]::ChangeExtension($archive, '.json')
    [System.IO.File]::WriteAllText($metadataPath, ($metadata | ConvertTo-Json), [System.Text.UTF8Encoding]::new($false))
    $old = [DateTime]::UtcNow.AddDays(-100)
    (Get-Item -LiteralPath $archive).LastWriteTimeUtc = $old
    (Get-Item -LiteralPath $metadataPath).LastWriteTimeUtc = $old
    [pscustomobject]@{ Archive = $archive; Metadata = $metadataPath }
}

function Reset-FakeState([string]$CaseDirectory) {
    $script:commandLog = Join-Path $CaseDirectory 'commands.log'
    $env:FAKE_COMMAND_LOG = $script:commandLog
    $env:FAKE_TARGET_EXISTS = '1'
    $env:FAKE_SCHEMA_VERSION = '59'
    $env:FAKE_PGDUMP_ACTION = ''
    $env:FAKE_SELECTED_ARCHIVE = ''
    $env:FAKE_RESTORE_FAIL = ''
    $env:BACKUP_DIRECTORY = $CaseDirectory
    $env:DATABASE_NAME = 'synthetic_target'
}

function Invoke-IsolatedScript([string]$ScriptPath, [string[]]$Arguments) {
    # Windows PowerShell turns redirected native stderr into NativeCommandError records.
    # Capture intentional failure diagnostics instead of throwing before scenario assertions.
    $previousErrorPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        $output = & $script:powerShellExecutable -NoLogo -NoProfile -NonInteractive -File $ScriptPath @Arguments 2>&1 | Out-String
        $scriptExitCode = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $previousErrorPreference
    }
    [pscustomobject]@{ ExitCode = $scriptExitCode; Output = $output }
}

function Read-CommandLog {
    if (-not (Test-Path -LiteralPath $script:commandLog -PathType Leaf)) { return '' }
    Get-Content -LiteralPath $script:commandLog -Raw
}

function Get-CommandCount([string]$Prefix) {
    if (-not (Test-Path -LiteralPath $script:commandLog -PathType Leaf)) { return 0 }
    @((Get-Content -LiteralPath $script:commandLog) | Where-Object { $_.StartsWith($Prefix, [System.StringComparison]::Ordinal) }).Count
}

function Get-FirstCommandIndex([string]$Prefix) {
    if (-not (Test-Path -LiteralPath $script:commandLog -PathType Leaf)) { return -1 }
    $lines = @(Get-Content -LiteralPath $script:commandLog)
    for ($index = 0; $index -lt $lines.Count; $index++) {
        if ($lines[$index].StartsWith($Prefix, [System.StringComparison]::Ordinal)) { return $index }
    }
    -1
}

function New-CaseDirectory([string]$Name) {
    $path = Join-Path $script:testRoot $Name
    [System.IO.Directory]::CreateDirectory($path) | Out-Null
    $path
}

try {
    [System.IO.Directory]::CreateDirectory($testRoot) | Out-Null
    $toolDirectory = Join-Path $testRoot 'tools'
    [System.IO.Directory]::CreateDirectory($toolDirectory) | Out-Null

    Write-FakeTool 'pg_dump' @'
if ($args -contains '--version') { Write-Output 'pg_dump (PostgreSQL) 17.0 synthetic'; exit 0 }
Add-Content -LiteralPath $env:FAKE_COMMAND_LOG -Value ('PG_DUMP ' + ($args -join ' '))
if ($env:FAKE_PGDUMP_ACTION -eq 'fail') { exit 9 }
$fileArgument = $args | Where-Object { $_ -like '--file=*' } | Select-Object -First 1
if (-not $fileArgument) { exit 8 }
$outputPath = $fileArgument.Substring('--file='.Length)
[System.IO.File]::WriteAllText($outputPath, 'synthetic safety backup', [System.Text.UTF8Encoding]::new($false))
if ($env:FAKE_PGDUMP_ACTION -eq 'delete-selected') {
    [System.IO.File]::Delete($env:FAKE_SELECTED_ARCHIVE)
} elseif ($env:FAKE_PGDUMP_ACTION -eq 'change-selected') {
    [System.IO.File]::AppendAllText($env:FAKE_SELECTED_ARCHIVE, 'changed')
}
exit 0
'@
    Write-FakeTool 'pg_restore' @'
$joined = $args -join ' '
if ($args -contains '--list') {
    Add-Content -LiteralPath $env:FAKE_COMMAND_LOG -Value ('PG_RESTORE_LIST ' + $joined)
    $candidate = $args[-1]
    if (-not [System.IO.File]::Exists($candidate)) { exit 4 }
    exit 0
}
Add-Content -LiteralPath $env:FAKE_COMMAND_LOG -Value ('PG_RESTORE_EXECUTE ' + $joined)
if ($env:FAKE_RESTORE_FAIL -eq '1') { exit 7 }
exit 0
'@
    Write-FakeTool 'psql' @'
$joined = $args -join ' '
Add-Content -LiteralPath $env:FAKE_COMMAND_LOG -Value ('PSQL ' + $joined)
if ($joined -like '*flyway_schema_history*') { Write-Output $env:FAKE_SCHEMA_VERSION; exit 0 }
if ($joined -like '*select count(*) from pg_database*') { Write-Output $env:FAKE_TARGET_EXISTS; exit 0 }
Write-Output '1'
exit 0
'@
    Write-FakeTool 'createdb' @'
Add-Content -LiteralPath $env:FAKE_COMMAND_LOG -Value ('CREATEDB ' + ($args -join ' '))
exit 0
'@
    Write-FakeTool 'dropdb' @'
Add-Content -LiteralPath $env:FAKE_COMMAND_LOG -Value ('DROPDB ' + ($args -join ' '))
exit 0
'@

    $powerShellExecutable = (Get-Process -Id $PID).Path
    $env:PATH = $toolDirectory
    $env:DATABASE_HOST = 'synthetic.invalid'
    $env:DATABASE_PORT = '5432'
    $env:DATABASE_NAME = 'synthetic_target'
    $env:DATABASE_USERNAME = 'synthetic_operator'
    $env:DATABASE_PASSWORD = 'synthetic-password-not-a-secret'
    $env:BACKUP_RETENTION_DAYS = '14'
    $env:PGPASSWORD = $null
    $env:PGHOST = $null
    $env:PGPORT = $null
    $env:PGDATABASE = $null
    $env:PGUSER = $null
    $env:DATABASE_URL = $null
    $env:SPRING_DATASOURCE_URL = $null
    $env:SPRING_DATASOURCE_USERNAME = $null
    $env:SPRING_DATASOURCE_PASSWORD = $null

    foreach ($commandName in 'pg_dump','pg_restore','psql','createdb','dropdb') {
        $resolved = [System.IO.Path]::GetFullPath((Get-Command $commandName -ErrorAction Stop).Source)
        $expected = [System.IO.Path]::GetFullPath((Join-Path $toolDirectory "$commandName.ps1"))
        Assert-True ($resolved -eq $expected) "Resolved $commandName outside the isolated fake tool directory: $resolved"
    }
    Write-Output "Synthetic PostgreSQL command resolution verified inside: $toolDirectory"

    Invoke-Test 'nested safety backup preserves expired selected archive, metadata, and other history' {
        $case = New-CaseDirectory 'preserve-selected'
        Reset-FakeState $case
        $selected = New-SyntheticArchive $case
        $other = New-SyntheticArchive $case '20190101T000000Z'
        $result = Invoke-IsolatedScript $restoreScript @(
            '-BackupFile', $selected.Archive, '-TargetDatabase', 'synthetic_target',
            '-Confirmation', 'REPLACE:synthetic_target', '-BackupDirectory', $case,
            '-ExpectedSchemaVersion', '59'
        )
        Assert-True ($result.ExitCode -eq 0) "Synthetic restore contract run failed: $($result.Output)"
        Assert-True (Test-Path -LiteralPath $selected.Archive) 'Selected archive was removed by nested safety backup.'
        Assert-True (Test-Path -LiteralPath $selected.Metadata) 'Selected metadata was removed by nested safety backup.'
        Assert-True (Test-Path -LiteralPath $other.Archive) 'Nested safety backup unexpectedly ran ordinary retention.'
        Assert-Contains (Read-CommandLog) 'PG_RESTORE_EXECUTE' 'The synthetic success path did not reach the fake restore boundary.'
        $safetyBackupIndex = Get-FirstCommandIndex 'PG_DUMP '
        $dropIndex = Get-FirstCommandIndex 'DROPDB '
        $createIndex = Get-FirstCommandIndex 'CREATEDB '
        $restoreIndex = Get-FirstCommandIndex 'PG_RESTORE_EXECUTE '
        Assert-True ($safetyBackupIndex -ge 0) 'The nested synthetic safety backup did not run.'
        Assert-True ($dropIndex -gt $safetyBackupIndex) 'dropdb ran before the nested safety backup.'
        Assert-True ($createIndex -gt $dropIndex) 'createdb did not follow dropdb.'
        Assert-True ($restoreIndex -gt $createIndex) 'pg_restore did not follow target creation.'
    }

    Invoke-Test 'ordinary backup retains normal expiration cleanup' {
        $case = New-CaseDirectory 'ordinary-retention'
        Reset-FakeState $case
        $expired = New-SyntheticArchive $case
        $result = Invoke-IsolatedScript $backupScript @('-BackupDirectory', $case, '-RetentionDays', '14')
        Assert-True ($result.ExitCode -eq 0) "Synthetic ordinary backup failed: $($result.Output)"
        Assert-True (-not (Test-Path -LiteralPath $expired.Archive)) 'Ordinary retention did not delete an expired archive.'
        Assert-True (-not (Test-Path -LiteralPath $expired.Metadata)) 'Ordinary retention did not delete expired metadata.'
    }

    Invoke-Test 'missing expected schema version stops before destructive commands' {
        $case = New-CaseDirectory 'missing-schema'
        Reset-FakeState $case
        $selected = New-SyntheticArchive $case
        $result = Invoke-IsolatedScript $restoreScript @(
            '-BackupFile', $selected.Archive, '-TargetDatabase', 'synthetic_target',
            '-Confirmation', 'REPLACE:synthetic_target', '-BackupDirectory', $case
        )
        Assert-True ($result.ExitCode -ne 0) 'Missing schema expectation was accepted.'
        Assert-Contains $result.Output 'PRE-DESTRUCTIVE VALIDATION FAILED' 'Missing schema expectation was not classified as pre-destructive.'
        Assert-True ([string]::IsNullOrEmpty((Read-CommandLog))) 'A database command ran despite a missing schema expectation.'
    }

    Invoke-Test 'malformed expected schema version stops before destructive commands' {
        $case = New-CaseDirectory 'malformed-schema'
        Reset-FakeState $case
        $selected = New-SyntheticArchive $case
        $result = Invoke-IsolatedScript $restoreScript @(
            '-BackupFile', $selected.Archive, '-TargetDatabase', 'synthetic_target',
            '-Confirmation', 'REPLACE:synthetic_target', '-BackupDirectory', $case,
            '-ExpectedSchemaVersion', 'latest;drop'
        )
        Assert-True ($result.ExitCode -ne 0) 'Malformed schema expectation was accepted.'
        Assert-Contains $result.Output 'PRE-DESTRUCTIVE VALIDATION FAILED' 'Malformed schema expectation was not classified as pre-destructive.'
        Assert-True ([string]::IsNullOrEmpty((Read-CommandLog))) 'A database command ran despite malformed schema expectation.'
    }

    Invoke-Test 'blank expected schema version stops before command resolution' {
        $case = New-CaseDirectory 'blank-schema'
        Reset-FakeState $case
        $selected = New-SyntheticArchive $case
        $result = Invoke-IsolatedScript $restoreScript @(
            '-BackupFile', $selected.Archive, '-TargetDatabase', 'synthetic_target',
            '-Confirmation', 'REPLACE:synthetic_target', '-BackupDirectory', $case,
            '-ExpectedSchemaVersion', ' '
        )
        Assert-True ($result.ExitCode -ne 0) 'Blank schema expectation was accepted.'
        Assert-Contains $result.Output 'PRE-DESTRUCTIVE VALIDATION FAILED' 'Blank schema expectation was not classified as pre-destructive.'
        Assert-True ([string]::IsNullOrEmpty((Read-CommandLog))) 'A database command ran despite a blank schema expectation.'
    }

    Invoke-Test 'explicit older schema expectation is supported' {
        $case = New-CaseDirectory 'older-schema'
        Reset-FakeState $case
        $env:FAKE_SCHEMA_VERSION = '24'
        $selected = New-SyntheticArchive $case
        $result = Invoke-IsolatedScript $restoreScript @(
            '-BackupFile', $selected.Archive, '-TargetDatabase', 'synthetic_target',
            '-Confirmation', 'REPLACE:synthetic_target', '-BackupDirectory', $case,
            '-ExpectedSchemaVersion', '24'
        )
        Assert-True ($result.ExitCode -eq 0) "Intentional older schema expectation failed: $($result.Output)"
        Assert-Contains $result.Output 'Flyway V24 was verified' 'Older explicit expectation was not validated.'
    }

    Invoke-Test 'missing selected archive at destructive boundary fails closed' {
        $case = New-CaseDirectory 'archive-disappears'
        Reset-FakeState $case
        $selected = New-SyntheticArchive $case
        $env:FAKE_SELECTED_ARCHIVE = $selected.Archive
        $env:FAKE_PGDUMP_ACTION = 'delete-selected'
        $result = Invoke-IsolatedScript $restoreScript @(
            '-BackupFile', $selected.Archive, '-TargetDatabase', 'synthetic_target',
            '-Confirmation', 'REPLACE:synthetic_target', '-BackupDirectory', $case,
            '-ExpectedSchemaVersion', '59'
        )
        $log = Read-CommandLog
        Assert-True ($result.ExitCode -ne 0) 'Deleted selected archive did not stop restore.'
        Assert-Contains $result.Output 'PRE-DESTRUCTIVE VALIDATION FAILED' 'Deleted selected archive had the wrong failure phase.'
        Assert-True (-not $log.Contains('DROPDB ')) 'dropdb was reached after selected archive disappeared.'
        Assert-True (-not $log.Contains('CREATEDB ')) 'createdb was reached after selected archive disappeared.'
        Assert-True (-not $log.Contains('PG_RESTORE_EXECUTE')) 'restore execution was reached after selected archive disappeared.'
    }

    Invoke-Test 'changed selected archive at destructive boundary fails closed' {
        $case = New-CaseDirectory 'archive-changes'
        Reset-FakeState $case
        $selected = New-SyntheticArchive $case
        $env:FAKE_SELECTED_ARCHIVE = $selected.Archive
        $env:FAKE_PGDUMP_ACTION = 'change-selected'
        $result = Invoke-IsolatedScript $restoreScript @(
            '-BackupFile', $selected.Archive, '-TargetDatabase', 'synthetic_target',
            '-Confirmation', 'REPLACE:synthetic_target', '-BackupDirectory', $case,
            '-ExpectedSchemaVersion', '59'
        )
        $log = Read-CommandLog
        Assert-True ($result.ExitCode -ne 0) 'Changed selected archive did not stop restore.'
        Assert-Contains $result.Output 'PRE-DESTRUCTIVE VALIDATION FAILED' 'Changed selected archive had the wrong failure phase.'
        Assert-True (-not $log.Contains('DROPDB ')) 'dropdb was reached after selected archive changed.'
        Assert-True (-not $log.Contains('CREATEDB ')) 'createdb was reached after selected archive changed.'
    }

    Invoke-Test 'safety backup failure stops before target replacement' {
        $case = New-CaseDirectory 'safety-backup-fails'
        Reset-FakeState $case
        $selected = New-SyntheticArchive $case
        $env:FAKE_PGDUMP_ACTION = 'fail'
        $result = Invoke-IsolatedScript $restoreScript @(
            '-BackupFile', $selected.Archive, '-TargetDatabase', 'synthetic_target',
            '-Confirmation', 'REPLACE:synthetic_target', '-BackupDirectory', $case,
            '-ExpectedSchemaVersion', '59'
        )
        $log = Read-CommandLog
        Assert-True ($result.ExitCode -ne 0) 'Failed safety backup did not stop restore.'
        Assert-Contains $result.Output 'PRE-DESTRUCTIVE VALIDATION FAILED' 'Safety backup failure had the wrong failure phase.'
        Assert-True (-not $log.Contains('DROPDB ')) 'dropdb was reached after safety backup failure.'
        Assert-True (-not $log.Contains('CREATEDB ')) 'createdb was reached after safety backup failure.'
    }

    Invoke-Test 'restore execution failure reports possible replacement' {
        $case = New-CaseDirectory 'restore-fails'
        Reset-FakeState $case
        $selected = New-SyntheticArchive $case
        $env:FAKE_RESTORE_FAIL = '1'
        $result = Invoke-IsolatedScript $restoreScript @(
            '-BackupFile', $selected.Archive, '-TargetDatabase', 'synthetic_target',
            '-Confirmation', 'REPLACE:synthetic_target', '-BackupDirectory', $case,
            '-ExpectedSchemaVersion', '59'
        )
        Assert-True ($result.ExitCode -ne 0) 'Synthetic pg_restore failure was accepted.'
        Assert-Contains $result.Output 'RESTORE EXECUTION FAILURE' 'Restore execution failure phase was not reported.'
        Assert-Contains $result.Output 'target replacement may have started' 'Restore failure did not warn about target replacement.'
        Assert-True ((Get-CommandCount 'DROPDB ') -eq 1) 'Restore failure triggered an unexpected replacement sequence.'
        Assert-True ((Get-CommandCount 'CREATEDB ') -eq 1) 'Restore failure triggered an unexpected database create sequence.'
        Assert-True ((Get-CommandCount 'PG_RESTORE_EXECUTE ') -eq 1) 'Restore failure retried pg_restore.'
    }

    Invoke-Test 'post-restore schema mismatch is explicit and never retries restore' {
        $case = New-CaseDirectory 'schema-mismatch'
        Reset-FakeState $case
        $env:FAKE_SCHEMA_VERSION = '58'
        $selected = New-SyntheticArchive $case
        $result = Invoke-IsolatedScript $restoreScript @(
            '-BackupFile', $selected.Archive, '-TargetDatabase', 'synthetic_target',
            '-Confirmation', 'REPLACE:synthetic_target', '-BackupDirectory', $case,
            '-ExpectedSchemaVersion', '59'
        )
        $restoreCount = ([regex]::Matches((Read-CommandLog), '(?m)^PG_RESTORE_EXECUTE ')).Count
        Assert-True ($result.ExitCode -ne 0) 'Mismatched schema version was accepted.'
        Assert-Contains $result.Output 'POST-RESTORE VALIDATION FAILURE' 'Schema mismatch had the wrong failure phase.'
        Assert-Contains $result.Output 'already restored/replaced' 'Schema mismatch did not state that restore already occurred.'
        Assert-True ($restoreCount -eq 1) "Schema mismatch retried restore $restoreCount times."
        Assert-True ((Get-CommandCount 'DROPDB ') -eq 1) 'Schema mismatch triggered a second target drop.'
        Assert-True ((Get-CommandCount 'CREATEDB ') -eq 1) 'Schema mismatch triggered a second target create.'
    }

    Invoke-Test 'runbook requires explicit schema expectation and documents protected input' {
        $restoreSource = Get-Content -LiteralPath $restoreScript -Raw
        $runbookSource = Get-Content -LiteralPath $runbook -Raw
        Assert-True ($restoreSource -notmatch 'ExpectedSchemaVersion\s*=\s*[''"]') 'Restore script still has a schema-version default.'
        Assert-Contains $runbookSource '-ExpectedSchemaVersion' 'Runbook restore invocation omits explicit schema expectation.'
        Assert-Contains $runbookSource 'selected restore archive' 'Runbook does not document selected-input protection.'
        Assert-Contains $runbookSource 'POST-RESTORE VALIDATION FAILURE' 'Runbook does not explain post-restore mismatch state.'
    }
} finally {
    foreach ($name in $environmentNames) {
        [Environment]::SetEnvironmentVariable($name, $originalEnvironment[$name], 'Process')
    }
    $resolvedTestRoot = [System.IO.Path]::GetFullPath($testRoot)
    if ($resolvedTestRoot.StartsWith($tempParent, [System.StringComparison]::OrdinalIgnoreCase) -and
        [System.IO.Path]::GetFileName($resolvedTestRoot).StartsWith('halerp-b02-', [System.StringComparison]::OrdinalIgnoreCase) -and
        (Test-Path -LiteralPath $resolvedTestRoot)) {
        Remove-Item -LiteralPath $resolvedTestRoot -Recurse -Force
    }
}

Write-Output "B02 synthetic contract tests: $passed passed, $failed failed."
if ($failed -gt 0) { exit 1 }
