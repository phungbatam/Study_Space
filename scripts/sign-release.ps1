param(
    [string]$Manifest = 'dist/latest.json',
    [string]$KeyId = $env:STUDYSPACE_UPDATE_KEY_ID,
    [string]$RepoRoot = (Split-Path -Parent $PSScriptRoot)
)

$ErrorActionPreference = 'Stop'

if (-not $KeyId) {
    $KeyId = 'studyspace-release'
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
    throw "No signing key supplied. Set STUDYSPACE_UPDATE_SIGNING_KEY (or APP_SIGNING_KEY)."
}

& $java -cp $jar com.studyworkspace.tools.ReleaseSigner sign $manifestPath $KeyId
if ($LASTEXITCODE -ne 0) {
    throw "Signing failed with exit code $LASTEXITCODE"
}

Write-Output "SIGNED_MANIFEST=$manifestPath"
