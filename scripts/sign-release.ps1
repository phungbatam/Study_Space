param(
    [string]$Manifest = 'dist/latest.json',
    [string]$KeyId = $env:STUDYSPACE_UPDATE_KEY_ID,
    [string]$RepoRoot = (Split-Path -Parent $PSScriptRoot),
    [string]$ExpectedKeyId = 'studyspace-release-v1'
)

$ErrorActionPreference = 'Stop'

$requireSigning = $env:REQUIRE_UPDATE_SIGNING -eq '1'

if (-not $KeyId) {
    if ($requireSigning) {
        throw "STUDYSPACE_UPDATE_KEY_ID is required when REQUIRE_UPDATE_SIGNING=1."
    }
    $KeyId = $ExpectedKeyId
}

$KeyId = $KeyId.Trim()
if (-not $KeyId) {
    throw 'A non-empty Key ID is required.'
}
if ($requireSigning -and $KeyId -cne $ExpectedKeyId) {
    throw "Invalid Key ID for production release. Expected '$ExpectedKeyId'."
}

$manifestPath = if ([System.IO.Path]::IsPathRooted($Manifest)) { $Manifest } else { Join-Path $RepoRoot $Manifest }
if (-not (Test-Path -LiteralPath $manifestPath)) {
    throw "Manifest not found: $manifestPath"
}

$verifyScript = Join-Path $PSScriptRoot 'verify-release.ps1'
if (-not (Test-Path -LiteralPath $verifyScript)) {
    throw "Verification script not found: $verifyScript"
}

$raw = [System.IO.File]::ReadAllText($manifestPath, [System.Text.Encoding]::UTF8)
$hasSignature = [regex]::IsMatch($raw, '(?i)"signature"\s*:')

if ($hasSignature) {
    Write-Output 'MANIFEST_ALREADY_SIGNED=verifying'
    & $verifyScript -Manifest $manifestPath -RepoRoot $RepoRoot -ExpectedKeyId $KeyId
    if ($LASTEXITCODE -ne 0) {
        throw 'Existing manifest signature is not valid; refusing to overwrite it.'
    }
    Write-Output 'MANIFEST_ALREADY_SIGNED=verified'
} else {
    $jar = Join-Path $RepoRoot 'target\study-manager.jar'
    if (-not (Test-Path -LiteralPath $jar)) {
        throw "Build the application first; missing $jar"
    }

    $java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }

    $secret = $env:STUDYSPACE_UPDATE_SIGNING_KEY
    if (-not $secret) { $secret = $env:APP_SIGNING_KEY }
    if (-not $secret) {
        throw 'No signing key supplied. Set STUDYSPACE_UPDATE_SIGNING_KEY (or APP_SIGNING_KEY).'
    }

    & $java -cp $jar com.studyworkspace.tools.ReleaseSigner sign $manifestPath $KeyId
    if ($LASTEXITCODE -ne 0) {
        throw "Signing failed with exit code $LASTEXITCODE"
    }

    & $verifyScript -Manifest $manifestPath -RepoRoot $RepoRoot -ExpectedKeyId $KeyId
    if ($LASTEXITCODE -ne 0) {
        throw 'Signed manifest verification failed.'
    }

    Write-Output "SIGNED_MANIFEST=$manifestPath"
}

$outDir = Split-Path -Parent $manifestPath
$checksumLines = @()
foreach ($name in @('StudySpace-Setup.exe', 'StudySpace-Update.zip', 'latest.json')) {
    $path = Join-Path $outDir $name
    if (Test-Path -LiteralPath $path) {
        $sum = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant()
        $checksumLines += "$sum  $name"
    }
}
if ($checksumLines.Count -gt 0) {
    [System.IO.File]::WriteAllLines((Join-Path $outDir 'SHA256SUMS.txt'), $checksumLines,
        (New-Object System.Text.UTF8Encoding($false)))
    Write-Output "RELEASE_CHECKSUMS=$(Join-Path $outDir 'SHA256SUMS.txt')"
}
