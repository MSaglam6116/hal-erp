[CmdletBinding()]
param(
    [string]$BackupDirectory = $env:BACKUP_DIRECTORY,
    [int]$RetentionDays = $(if ($env:BACKUP_RETENTION_DAYS) { [int]$env:BACKUP_RETENTION_DAYS } else { 14 }),
    [switch]$SkipRetentionCleanup
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Require-Setting([string]$Name, [string]$Value) {
    if ([string]::IsNullOrWhiteSpace($Value)) { throw "Required setting $Name is missing." }
}

Require-Setting 'DATABASE_HOST' $env:DATABASE_HOST
Require-Setting 'DATABASE_NAME' $env:DATABASE_NAME
Require-Setting 'DATABASE_USERNAME' $env:DATABASE_USERNAME
Require-Setting 'DATABASE_PASSWORD' $env:DATABASE_PASSWORD
Require-Setting 'BACKUP_DIRECTORY' $BackupDirectory
if ($env:DATABASE_HOST -notmatch '^[A-Za-z0-9.-]+$') { throw 'DATABASE_HOST contains unsupported characters.' }
if ($env:DATABASE_NAME -notmatch '^[A-Za-z0-9_-]+$') { throw 'DATABASE_NAME contains unsupported characters.' }
$databasePort = if ($env:DATABASE_PORT) { [int]$env:DATABASE_PORT } else { 5432 }
if ($databasePort -lt 1 -or $databasePort -gt 65535) { throw 'DATABASE_PORT is invalid.' }
if ($RetentionDays -lt 1) { throw 'BACKUP_RETENTION_DAYS must be at least 1.' }

$pgDump = (Get-Command 'pg_dump' -ErrorAction Stop).Source
$pgRestore = (Get-Command 'pg_restore' -ErrorAction Stop).Source
$directory = [System.IO.Path]::GetFullPath($BackupDirectory)
[System.IO.Directory]::CreateDirectory($directory) | Out-Null
$timestamp = [DateTime]::UtcNow.ToString('yyyyMMddTHHmmssZ')
$baseName = "HALERP_$($env:DATABASE_NAME)_$timestamp"
$backupPath = Join-Path $directory "$baseName.dump"
$temporaryPath = Join-Path $directory "$baseName.partial"
$metadataPath = Join-Path $directory "$baseName.json"
if ((Test-Path -LiteralPath $backupPath) -or (Test-Path -LiteralPath $temporaryPath) -or (Test-Path -LiteralPath $metadataPath)) {
    throw "Backup target already exists: $baseName"
}

$previousPassword = $env:PGPASSWORD
try {
    $env:PGPASSWORD = $env:DATABASE_PASSWORD
    & $pgDump --host=$env:DATABASE_HOST --port=$databasePort --username=$env:DATABASE_USERNAME --dbname=$env:DATABASE_NAME --format=custom --compress=9 --file=$temporaryPath --no-password
    if ($LASTEXITCODE -ne 0) { throw "pg_dump failed with exit code $LASTEXITCODE." }
    $file = Get-Item -LiteralPath $temporaryPath
    if ($file.Length -le 0) { throw 'pg_dump produced an empty backup.' }
    & $pgRestore --list $temporaryPath | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "pg_restore archive validation failed with exit code $LASTEXITCODE." }
    Move-Item -LiteralPath $temporaryPath -Destination $backupPath
    $hash = (Get-FileHash -LiteralPath $backupPath -Algorithm SHA256).Hash
    $metadata = [ordered]@{
        format = 'PostgreSQL custom archive'
        createdAtUtc = [DateTime]::UtcNow.ToString('o')
        database = $env:DATABASE_NAME
        host = $env:DATABASE_HOST
        port = $databasePort
        file = [System.IO.Path]::GetFileName($backupPath)
        bytes = (Get-Item -LiteralPath $backupPath).Length
        sha256 = $hash
        pgDumpVersion = (& $pgDump --version)
        validation = 'pg_restore --list passed'
    }
    $metadata | ConvertTo-Json | Set-Content -LiteralPath $metadataPath -Encoding UTF8

    if (-not $SkipRetentionCleanup) {
        $cutoff = [DateTime]::UtcNow.AddDays(-$RetentionDays)
        Get-ChildItem -LiteralPath $directory -File | Where-Object {
            $_.Name -match '^HALERP_[A-Za-z0-9_-]+_\d{8}T\d{6}Z\.(dump|json)$' -and $_.LastWriteTimeUtc -lt $cutoff
        } | ForEach-Object { Remove-Item -LiteralPath $_.FullName -Force }
    }
    Write-Output "Backup created and validated: $backupPath"
} catch {
    if (Test-Path -LiteralPath $temporaryPath) { Remove-Item -LiteralPath $temporaryPath -Force }
    throw
} finally {
    $env:PGPASSWORD = $previousPassword
}
