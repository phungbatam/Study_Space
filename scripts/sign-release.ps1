param(
    [string]$Manifest = 'dist/latest.json',
    [string]$KeyId = $env:STUDYSPACE_UPDATE_KEY_ID,
    [string]$RepoRoot = (Split-Path -Parent $PSScriptRoot)
)

$ErrorActionPreference = 'Stop'

$expectedKeyId = 'studyspace-release-v1'
$requireSigning = $env:REQUIRE_UPDATE_SIGNING -eq '1'

if (-not $KeyId) {
    if ($requireSigning) {
        throw "STUDYSPACE_UPDATE_KEY_ID is required when REQUIRE_UPDATE_SIGNING=1."
    }
    $KeyId = $expectedKeyId
}

$KeyId = $KeyId.Trim()
if (-not $KeyId) {
    throw "A non-empty Key ID is required."
}
if ($requireSigning -and $KeyId -ne $expectedKeyId) {
    throw "Invalid Key ID for production release. Expected '$expectedKeyId'."
}

$manifestPath = if ([System.IO.Path]::IsPathRooted($Manifest)) { $Manifest } else { Join-Path $RepoRoot $Manifest }
if (-not (Test-Path -LiteralPath $manifestPath)) {
    throw "Manifest not found: $manifestPath"
}

$jar = Join-Path $RepoRoot 'target\study-manager.jar'
if (-not (Test-Path -LiteralPath $jar)) {
    throw "Build the application first; missing $jar"
}

$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }

$secret = $env:STUDYSPACE_UPDATE_SIGNING_KEY
if (-not $secret) { $secret = $env:APP_SIGNING_KEY }
if (-not $secret) {
    if ($requireSigning) {
        throw "STUDYSPACE_UPDATE_SIGNING_KEY is required when REQUIRE_UPDATE_SIGNING=1."
    }
    throw "No signing key supplied. Set STUDYSPACE_UPDATE_SIGNING_KEY (or APP_SIGNING_KEY)."
}

& $java -cp $jar com.studyworkspace.tools.ReleaseSigner sign $manifestPath $KeyId
if ($LASTEXITCODE -ne 0) {
    throw "Signing failed with exit code $LASTEXITCODE"
}

Write-Output "SIGNED_MANIFEST=$manifestPath"
