[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$BackupFile,
    [Parameter(Mandatory)][string]$TargetDatabase,
    [Parameter(Mandatory)][string]$Confirmation,
    [string]$BackupDirectory = $env:BACKUP_DIRECTORY,
    [string]$ExpectedSchemaVersion,
    [switch]$AllowMissingTarget
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Assert-RestoreInput {
    param(
        [Parameter(Mandatory)][string]$ArchivePath,
        [Parameter(Mandatory)][string]$MetadataPath,
        [string]$ExpectedArchiveHash,
        [string]$ExpectedMetadataHash
    )

    if (-not (Test-Path -LiteralPath $ArchivePath -PathType Leaf)) { throw 'Selected backup archive does not exist.' }
    if (-not (Test-Path -LiteralPath $MetadataPath -PathType Leaf)) { throw 'Selected backup metadata does not exist.' }

    try {
        $metadata = Get-Content -LiteralPath $MetadataPath -Raw | ConvertFrom-Json
    } catch {
        throw 'Selected backup metadata is unreadable or malformed.'
    }
    $archiveName = [System.IO.Path]::GetFileName($ArchivePath)
    if ($metadata.file -cne $archiveName) { throw 'Selected backup metadata names a different archive.' }
    $metadataHash = [string]$metadata.sha256
    if ($metadataHash -notmatch '^[A-Fa-f0-9]{64}$') { throw 'Selected backup metadata has an invalid SHA-256 value.' }

    $archiveItem = Get-Item -LiteralPath $ArchivePath
    if ($null -eq $metadata.bytes -or [long]$metadata.bytes -ne $archiveItem.Length) {
        throw 'Selected backup archive length does not match metadata.'
    }
    $actualArchiveHash = (Get-FileHash -LiteralPath $ArchivePath -Algorithm SHA256).Hash
    if ($actualArchiveHash -cne $metadataHash.ToUpperInvariant()) {
        throw 'Selected backup archive SHA-256 does not match metadata.'
    }
    $actualMetadataHash = (Get-FileHash -LiteralPath $MetadataPath -Algorithm SHA256).Hash
    if ($ExpectedArchiveHash -and $actualArchiveHash -cne $ExpectedArchiveHash) {
        throw 'Selected backup archive changed after preflight validation.'
    }
    if ($ExpectedMetadataHash -and $actualMetadataHash -cne $ExpectedMetadataHash) {
        throw 'Selected backup metadata changed after preflight validation.'
    }

    [pscustomobject]@{
        ArchiveHash = $actualArchiveHash
        MetadataHash = $actualMetadataHash
    }
}

$operationPhase = 'PRECHECK'
$previousPassword = $env:PGPASSWORD
$previousDatabaseName = $env:DATABASE_NAME
$archiveProtection = $null
$metadataProtection = $null
try {
    if ($Confirmation -cne "REPLACE:$TargetDatabase") { throw "Confirmation must exactly equal REPLACE:$TargetDatabase" }
    if ($TargetDatabase -notmatch '^[A-Za-z0-9_-]+$') { throw 'TargetDatabase contains unsupported characters.' }
    if ([string]::IsNullOrWhiteSpace($ExpectedSchemaVersion)) { throw 'ExpectedSchemaVersion must be supplied explicitly.' }
    if ($ExpectedSchemaVersion -notmatch '^[0-9]+(?:[._][0-9]+)*$') { throw 'ExpectedSchemaVersion has an unsupported format.' }
    foreach ($setting in 'DATABASE_HOST','DATABASE_USERNAME','DATABASE_PASSWORD') {
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($setting))) { throw "Required setting $setting is missing." }
    }
    if ([string]::IsNullOrWhiteSpace($BackupDirectory)) { throw 'Required setting BACKUP_DIRECTORY is missing.' }
    $databasePort = if ($env:DATABASE_PORT) { [int]$env:DATABASE_PORT } else { 5432 }
    if ($databasePort -lt 1 -or $databasePort -gt 65535) { throw 'DATABASE_PORT is invalid.' }
    $directory = [System.IO.Path]::GetFullPath($BackupDirectory).TrimEnd([System.IO.Path]::DirectorySeparatorChar)
    $archive = [System.IO.Path]::GetFullPath($BackupFile)
    if ([System.IO.Path]::GetDirectoryName($archive).TrimEnd([System.IO.Path]::DirectorySeparatorChar) -ne $directory) { throw 'BackupFile must be directly inside BACKUP_DIRECTORY.' }
    if ([System.IO.Path]::GetFileName($archive) -notmatch '^HALERP_[A-Za-z0-9_-]+_\d{8}T\d{6}Z\.dump$') { throw 'BackupFile does not match the HAL ERP backup naming pattern.' }
    $metadataPath = [System.IO.Path]::ChangeExtension($archive, '.json')
    if (-not (Test-Path -LiteralPath $archive -PathType Leaf)) { throw 'Selected backup archive does not exist.' }
    if (-not (Test-Path -LiteralPath $metadataPath -PathType Leaf)) { throw 'Selected backup metadata does not exist.' }
    $archiveProtection = [System.IO.File]::Open($archive, [System.IO.FileMode]::Open, [System.IO.FileAccess]::Read, [System.IO.FileShare]::Read)
    $metadataProtection = [System.IO.File]::Open($metadataPath, [System.IO.FileMode]::Open, [System.IO.FileAccess]::Read, [System.IO.FileShare]::Read)
    $validatedInput = Assert-RestoreInput -ArchivePath $archive -MetadataPath $metadataPath

    $pgRestore = (Get-Command 'pg_restore' -ErrorAction Stop).Source
    $psql = (Get-Command 'psql' -ErrorAction Stop).Source
    $createdb = (Get-Command 'createdb' -ErrorAction Stop).Source
    $dropdb = (Get-Command 'dropdb' -ErrorAction Stop).Source
    $env:PGPASSWORD = $env:DATABASE_PASSWORD
    & $pgRestore --list $archive | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Selected backup archive failed pg_restore validation.' }

    & $psql --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --dbname=postgres --no-password --tuples-only --no-align --command="select 1 from pg_database where datname = '$TargetDatabase'" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Could not inspect the target PostgreSQL server.' }
    $targetExists = (& $psql --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --dbname=postgres --no-password --tuples-only --no-align --command="select count(*) from pg_database where datname = '$TargetDatabase'").Trim() -eq '1'
    if ($targetExists) {
        $env:DATABASE_NAME = $TargetDatabase
        try {
            & (Join-Path $PSScriptRoot 'Backup-HalErp.ps1') -BackupDirectory $directory -SkipRetentionCleanup
        } catch {
            throw "Safety backup of the target database failed; restore was cancelled. $($_.Exception.Message)"
        }
    } elseif (-not $AllowMissingTarget) {
        throw 'Target database does not exist. Use -AllowMissingTarget only for an approved disposable database.'
    }

    Assert-RestoreInput -ArchivePath $archive -MetadataPath $metadataPath -ExpectedArchiveHash $validatedInput.ArchiveHash -ExpectedMetadataHash $validatedInput.MetadataHash | Out-Null

    $operationPhase = 'RESTORE'
    if ($targetExists) {
        & $dropdb --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --if-exists --force --no-password $TargetDatabase
        if ($LASTEXITCODE -ne 0) { throw 'Target database could not be dropped.' }
    }
    & $createdb --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --no-password $TargetDatabase
    if ($LASTEXITCODE -ne 0) { throw 'Target database could not be created.' }
    & $pgRestore --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --dbname=$TargetDatabase --no-password --exit-on-error --no-owner --no-privileges $archive
    if ($LASTEXITCODE -ne 0) { throw "pg_restore failed with exit code $LASTEXITCODE." }

    $operationPhase = 'POST_VALIDATION'
    $schemaVersion = (& $psql --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --dbname=$TargetDatabase --no-password --tuples-only --no-align --command='select version from public.flyway_schema_history where success = true order by installed_rank desc limit 1').Trim()
    if ($LASTEXITCODE -ne 0) { throw 'Restored Flyway version could not be queried.' }
    if ($schemaVersion -ne $ExpectedSchemaVersion) { throw "Restored Flyway version '$schemaVersion' does not match expected '$ExpectedSchemaVersion'." }
    Write-Output "Restore completed and Flyway V$schemaVersion was verified in database $TargetDatabase."
} catch {
    $detail = $_.Exception.Message
    if ($operationPhase -eq 'PRECHECK') {
        Write-Error "PRE-DESTRUCTIVE VALIDATION FAILED: target database was not replaced. $detail"
    } elseif ($operationPhase -eq 'RESTORE') {
        Write-Error "RESTORE EXECUTION FAILURE: target replacement may have started; follow the recovery runbook and do not retry automatically. $detail"
    } else {
        Write-Error "POST-RESTORE VALIDATION FAILURE: target database was already restored/replaced, but validation failed; review the restored target and do not retry automatically. $detail"
    }
    exit 1
} finally {
    if ($null -ne $metadataProtection) { $metadataProtection.Dispose() }
    if ($null -ne $archiveProtection) { $archiveProtection.Dispose() }
    $env:PGPASSWORD = $previousPassword
    $env:DATABASE_NAME = $previousDatabaseName
}
