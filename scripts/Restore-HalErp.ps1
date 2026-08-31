[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$BackupFile,
    [Parameter(Mandatory)][string]$TargetDatabase,
    [Parameter(Mandatory)][string]$Confirmation,
    [string]$BackupDirectory = $env:BACKUP_DIRECTORY,
    [string]$ExpectedSchemaVersion = '24',
    [switch]$AllowMissingTarget
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if ($Confirmation -cne "REPLACE:$TargetDatabase") { throw "Confirmation must exactly equal REPLACE:$TargetDatabase" }
if ($TargetDatabase -notmatch '^[A-Za-z0-9_-]+$') { throw 'TargetDatabase contains unsupported characters.' }
foreach ($setting in 'DATABASE_HOST','DATABASE_USERNAME','DATABASE_PASSWORD') {
    if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($setting))) { throw "Required setting $setting is missing." }
}
if ([string]::IsNullOrWhiteSpace($BackupDirectory)) { throw 'Required setting BACKUP_DIRECTORY is missing.' }
$databasePort = if ($env:DATABASE_PORT) { [int]$env:DATABASE_PORT } else { 5432 }
$directory = [System.IO.Path]::GetFullPath($BackupDirectory).TrimEnd([System.IO.Path]::DirectorySeparatorChar)
$archive = [System.IO.Path]::GetFullPath($BackupFile)
if ([System.IO.Path]::GetDirectoryName($archive).TrimEnd([System.IO.Path]::DirectorySeparatorChar) -ne $directory) { throw 'BackupFile must be directly inside BACKUP_DIRECTORY.' }
if ([System.IO.Path]::GetFileName($archive) -notmatch '^HALERP_[A-Za-z0-9_-]+_\d{8}T\d{6}Z\.dump$') { throw 'BackupFile does not match the HAL ERP backup naming pattern.' }
if (-not (Test-Path -LiteralPath $archive -PathType Leaf)) { throw 'BackupFile does not exist.' }

$pgRestore = (Get-Command 'pg_restore' -ErrorAction Stop).Source
$psql = (Get-Command 'psql' -ErrorAction Stop).Source
$createdb = (Get-Command 'createdb' -ErrorAction Stop).Source
$dropdb = (Get-Command 'dropdb' -ErrorAction Stop).Source
$previousPassword = $env:PGPASSWORD
$previousDatabaseName = $env:DATABASE_NAME
try {
    $env:PGPASSWORD = $env:DATABASE_PASSWORD
    & $pgRestore --list $archive | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Backup archive validation failed; restore was not started.' }

    & $psql --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --dbname=postgres --no-password --tuples-only --no-align --command="select 1 from pg_database where datname = '$TargetDatabase'" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Could not inspect the target PostgreSQL server.' }
    $targetExists = (& $psql --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --dbname=postgres --no-password --tuples-only --no-align --command="select count(*) from pg_database where datname = '$TargetDatabase'").Trim() -eq '1'
    if ($targetExists) {
        $env:DATABASE_NAME = $TargetDatabase
        & (Join-Path $PSScriptRoot 'Backup-HalErp.ps1') -BackupDirectory $directory
        if ($LASTEXITCODE -ne 0) { throw 'Safety backup of the target database failed; restore was cancelled.' }
        & $dropdb --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --if-exists --force --no-password $TargetDatabase
        if ($LASTEXITCODE -ne 0) { throw 'Target database could not be dropped.' }
    } elseif (-not $AllowMissingTarget) {
        throw 'Target database does not exist. Use -AllowMissingTarget only for an approved disposable database.'
    }

    & $createdb --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --no-password $TargetDatabase
    if ($LASTEXITCODE -ne 0) { throw 'Target database could not be created.' }
    & $pgRestore --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --dbname=$TargetDatabase --no-password --exit-on-error --no-owner --no-privileges $archive
    if ($LASTEXITCODE -ne 0) { throw "pg_restore failed with exit code $LASTEXITCODE." }
    $schemaVersion = (& $psql --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --dbname=$TargetDatabase --no-password --tuples-only --no-align --command='select version from public.flyway_schema_history where success = true order by installed_rank desc limit 1').Trim()
    if ($LASTEXITCODE -ne 0 -or $schemaVersion -ne $ExpectedSchemaVersion) { throw "Restored Flyway version '$schemaVersion' does not match expected '$ExpectedSchemaVersion'." }
    Write-Output "Restore completed and Flyway V$schemaVersion was verified in database $TargetDatabase."
} catch {
    Write-Error $_
    exit 1
} finally {
    $env:PGPASSWORD = $previousPassword
    $env:DATABASE_NAME = $previousDatabaseName
}
