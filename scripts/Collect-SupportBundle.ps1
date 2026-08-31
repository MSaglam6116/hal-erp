[CmdletBinding()]
param(
    [string]$LogDirectory = $(if ($env:SUPPORT_LOG_DIRECTORY) { $env:SUPPORT_LOG_DIRECTORY } else { '.\var\log' }),
    [string]$OutputDirectory = $(if ($env:SUPPORT_BUNDLE_DIRECTORY) { $env:SUPPORT_BUNDLE_DIRECTORY } else { '.\support-bundles' }),
    [string]$HealthUrl = $(if ($env:BACKEND_HEALTH_URL) { $env:BACKEND_HEALTH_URL } else { 'http://localhost:8080/actuator/health/readiness' })
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Protect-SupportText([string]$Text) {
    $sensitiveKey = '[A-Za-z0-9_-]*(?:password|secret|token|authorization|api[_-]?key)[A-Za-z0-9_-]*'
    $jsonPattern = '(?i)("{0}"\s*:\s*")[^"]*(")' -f $sensitiveKey
    $keyValuePattern = '(?i)(({0})\s*[:=]\s*)[^\s,;]+' -f $sensitiveKey
    $redacted = $Text -replace '(?i)Bearer\s+[A-Za-z0-9._~-]+', 'Bearer [REDACTED]'
    $redacted = $redacted -replace $jsonPattern, '$1[REDACTED]$2'
    $redacted = $redacted -replace $keyValuePattern, '$1[REDACTED]'
    $redacted = $redacted -replace '(?i)((?:jdbc:)?postgresql://)[^/@\s:]+:[^/@\s]+@', '$1[REDACTED]@'
    $redacted = $redacted -replace '(?i)(https?://)[^/@\s:]+:[^/@\s]+@', '$1[REDACTED]@'
    $redacted -replace '\beyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\b', '[REDACTED_JWT]'
}

$healthUri = $null
if (-not [Uri]::TryCreate($HealthUrl, [UriKind]::Absolute, [ref]$healthUri) -or
    $healthUri.Scheme -notin 'http','https' -or
    -not [string]::IsNullOrEmpty($healthUri.UserInfo) -or
    -not [string]::IsNullOrEmpty($healthUri.Query) -or
    -not [string]::IsNullOrEmpty($healthUri.Fragment)) {
    throw 'HealthUrl must be an absolute HTTP(S) URL without credentials, query, or fragment.'
}
$output = [System.IO.Path]::GetFullPath($OutputDirectory)
[System.IO.Directory]::CreateDirectory($output) | Out-Null
$timestamp = [DateTime]::UtcNow.ToString('yyyyMMddTHHmmssZ')
$work = Join-Path $output "HALERP-support-$timestamp.partial"
$archive = Join-Path $output "HALERP-support-$timestamp.zip"
if ((Test-Path -LiteralPath $work) -or (Test-Path -LiteralPath $archive)) { throw 'Support bundle target already exists.' }
[System.IO.Directory]::CreateDirectory($work) | Out-Null
try {
    $health = try { Invoke-RestMethod -Uri $healthUri -Method Get -TimeoutSec 10 | ConvertTo-Json -Depth 4 } catch { Protect-SupportText "Unavailable: $($_.Exception.Message)" }
    $presence = [ordered]@{}
    foreach ($name in 'DATABASE_URL','DATABASE_USERNAME','DATABASE_PASSWORD','JWT_SECRET','HALERP_CORS_ALLOWED_ORIGINS','BACKUP_DIRECTORY','SUPPORT_LOG_DIRECTORY') {
        $presence[$name] = -not [string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name))
    }
    [ordered]@{
        collectedAtUtc = [DateTime]::UtcNow.ToString('o')
        operatingSystem = [Environment]::OSVersion.VersionString
        architecture = [System.Runtime.InteropServices.RuntimeInformation]::OSArchitecture.ToString()
        machineName = [Environment]::MachineName
        dotnetRuntime = [Environment]::Version.ToString()
        javaVersion = $(try { (& java -version 2>&1 | Out-String).Trim() } catch { 'Unavailable' })
        healthUrl = $healthUri.AbsoluteUri
        readiness = $health
        configurationPresent = $presence
    } | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $work 'system.json') -Encoding UTF8

    $resolvedLogs = [System.IO.Path]::GetFullPath($LogDirectory)
    if (Test-Path -LiteralPath $resolvedLogs -PathType Container) {
        $logOutput = Join-Path $work 'recent-logs.txt'
        Get-ChildItem -LiteralPath $resolvedLogs -File -Filter 'hal-erp-backend*.log*' | Where-Object { $_.Name -match '\.log$' } |
            Sort-Object LastWriteTimeUtc -Descending | Select-Object -First 5 | ForEach-Object {
                "===== $($_.Name) ====="
                Get-Content -LiteralPath $_.FullName -Tail 2000
            } | ForEach-Object { Protect-SupportText $_ } |
            Set-Content -LiteralPath $logOutput -Encoding UTF8
    }
    Compress-Archive -Path (Join-Path $work '*') -DestinationPath $archive -CompressionLevel Optimal
    Remove-Item -LiteralPath $work -Recurse -Force
    Write-Output "Support bundle created: $archive"
} catch {
    if (Test-Path -LiteralPath $work) { Remove-Item -LiteralPath $work -Recurse -Force }
    Write-Error $_
    exit 1
}
