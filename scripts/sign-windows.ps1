param(
    [Parameter(Mandatory = $true)][string[]]$Files,
    [string]$CertificatePath = $env:STUDYSPACE_WINDOWS_CERT_PFX,
    [string]$Password = $env:STUDYSPACE_WINDOWS_CERT_PASSWORD,
    [string]$Thumbprint = $env:STUDYSPACE_WINDOWS_CERT_THUMBPRINT,
    [string]$TimestampUrl = $env:STUDYSPACE_WINDOWS_TIMESTAMP_URL,
    [switch]$Require
)

$ErrorActionPreference = 'Stop'
$required = $Require -or ($env:STUDYSPACE_REQUIRE_WINDOWS_SIGNING -eq '1')

if (-not $TimestampUrl) {
    $TimestampUrl = 'http://timestamp.digicert.com'
}

if (-not $CertificatePath -and -not $Thumbprint) {
    $message = 'Windows code signing is not configured. Set STUDYSPACE_WINDOWS_CERT_PFX and ' +
        'STUDYSPACE_WINDOWS_CERT_PASSWORD, or STUDYSPACE_WINDOWS_CERT_THUMBPRINT.'
    if ($required) {
        throw $message
    }
    Write-Warning $message
    Write-Output 'WINDOWS_SIGNING=skipped'
    exit 0
}

$signTool = $env:STUDYSPACE_SIGNTOOL
if (-not $signTool) {
    $command = Get-Command signtool.exe -ErrorAction SilentlyContinue
    if ($command) {
        $signTool = $command.Source
    }
}
if (-not $signTool) {
    $kitRoots = @(
        (Join-Path ${env:ProgramFiles(x86)} 'Windows Kits\10\bin'),
        (Join-Path $env:ProgramFiles 'Windows Kits\10\bin'),
        (Join-Path ${env:ProgramFiles(x86)} 'Windows Kits\8.1\bin')
    )
    foreach ($root in $kitRoots) {
        if (-not (Test-Path -LiteralPath $root)) {
            continue
        }
        $candidate = Get-ChildItem -LiteralPath $root -Recurse -Filter signtool.exe -File -ErrorAction SilentlyContinue |
            Where-Object { $_.FullName -match '\\x64\\signtool\.exe$' } |
            Sort-Object FullName -Descending |
            Select-Object -First 1
        if ($candidate) {
            $signTool = $candidate.FullName
            break
        }
    }
}
if (-not $signTool) {
    throw 'signtool.exe was not found. Install the Windows SDK or set STUDYSPACE_SIGNTOOL.'
}

if ($CertificatePath) {
    $resolvedCertificate = (Resolve-Path -LiteralPath $CertificatePath).Path
} else {
    $resolvedCertificate = $null
}

$resolvedFiles = @()
foreach ($file in $Files) {
    if (-not (Test-Path -LiteralPath $file)) {
        throw "Cannot sign missing file: $file"
    }
    $resolvedFiles += (Resolve-Path -LiteralPath $file).Path
}

foreach ($file in $resolvedFiles) {
    $arguments = @('sign', '/fd', 'SHA256', '/td', 'SHA256', '/tr', $TimestampUrl)
    if ($resolvedCertificate) {
        $arguments += @('/f', $resolvedCertificate)
        if ($Password) {
            $arguments += @('/p', $Password)
        }
    } else {
        $arguments += @('/sha1', $Thumbprint)
    }
    $arguments += $file

    & $signTool @arguments
    if ($LASTEXITCODE -ne 0) {
        throw "signtool failed for $file with exit code $LASTEXITCODE"
    }

    & $signTool verify /pa /v $file
    if ($LASTEXITCODE -ne 0) {
        throw "Signature verification failed for $file with exit code $LASTEXITCODE"
    }
    Write-Output "SIGNED_FILE=$file"
}

Write-Output 'WINDOWS_SIGNING=ok'
