param(
    [string]$Manifest = 'dist/latest.json',
    [string]$ZipPath = 'dist/StudySpace-Update.zip',
    [string]$SetupPath = 'dist/StudySpace-Setup.exe',
    [string]$RepoRoot = (Split-Path -Parent $PSScriptRoot),
    [string]$ExpectedKeyId = 'studyspace-release-v1',
    [string]$ExpectedVersion = $env:STUDYSPACE_VERSION
)

$ErrorActionPreference = 'Stop'

function Resolve-RepoPath([string]$Path) {
    if ([System.IO.Path]::IsPathRooted($Path)) {
        return $Path
    }
    return Join-Path $RepoRoot $Path
}

$manifestPath = Resolve-RepoPath $Manifest
$zipFullPath = Resolve-RepoPath $ZipPath
$setupFullPath = Resolve-RepoPath $SetupPath

foreach ($path in @($manifestPath, $zipFullPath, $setupFullPath)) {
    if (-not (Test-Path -LiteralPath $path)) {
        throw "Release file is missing: $path"
    }
}

$raw = [System.IO.File]::ReadAllText($manifestPath, [System.Text.Encoding]::UTF8)
$signatureCount = [regex]::Matches($raw, '(?i)"signature"\s*:').Count
if ($signatureCount -ne 1) {
    throw "Manifest must contain exactly one signature field; found $signatureCount."
}

try {
    $release = $raw | ConvertFrom-Json
} catch {
    throw "Manifest is not valid JSON: $($_.Exception.Message)"
}

foreach ($field in @('version', 'tag', 'notes', 'publishedAt', 'htmlUrl', 'prerelease', 'channel', 'assets')) {
    $value = $release.$field
    if ($null -eq $value -or ($value -is [string] -and [string]::IsNullOrWhiteSpace($value))) {
        throw "Manifest is missing required field: $field"
    }
}

if ($ExpectedVersion -and $release.version -cne $ExpectedVersion) {
    throw "Manifest version is '$($release.version)', expected '$ExpectedVersion'."
}
if ($release.tag -cne "v$($release.version)") {
    throw "Manifest tag '$($release.tag)' does not match version '$($release.version)'."
}
$expectedChannel = if ($release.prerelease) { 'Beta' } else { 'Stable' }
if ($release.channel -cne $expectedChannel) {
    throw "Manifest channel '$($release.channel)' does not match prerelease=$($release.prerelease)."
}
if ($release.htmlUrl -notmatch "/releases/tag/$([regex]::Escape($release.tag))$") {
    throw "Manifest htmlUrl does not point to tag '$($release.tag)'."
}

$assets = @($release.assets)
if ($assets.Count -eq 0) {
    throw 'Manifest assets array is empty.'
}
$zipAssets = @($assets | Where-Object { $_.name -eq 'StudySpace-Update.zip' })
if ($zipAssets.Count -ne 1) {
    throw "Manifest must contain exactly one StudySpace-Update.zip asset; found $($zipAssets.Count)."
}
$zipAsset = $zipAssets[0]
foreach ($field in @('name', 'url', 'size', 'sha256')) {
    $value = $zipAsset.$field
    if ($null -eq $value -or ($value -is [string] -and [string]::IsNullOrWhiteSpace($value))) {
        throw "Manifest update asset is missing required field: $field"
    }
}
if ($zipAsset.url -notmatch "/releases/download/$([regex]::Escape($release.tag))/StudySpace-Update\.zip$") {
    throw 'Manifest update asset URL does not match the release tag.'
}

if ($null -eq $release.signature) {
    throw 'Release manifest signature is missing.'
}
if ($release.signature.algorithm -cne 'Ed25519') {
    throw "Unexpected signature algorithm: $($release.signature.algorithm)"
}
if ($release.signature.keyId -cne $ExpectedKeyId) {
    throw "Unexpected signature keyId: $($release.signature.keyId)"
}
if ([string]::IsNullOrWhiteSpace([string]$release.signature.value)) {
    throw 'Manifest signature value is missing.'
}

$propertiesPath = Join-Path $RepoRoot 'src\main\resources\keys\update-signing.properties'
if (-not (Test-Path -LiteralPath $propertiesPath)) {
    throw "Embedded signing configuration is missing: $propertiesPath"
}
$configuration = @{}
foreach ($line in [System.IO.File]::ReadAllLines($propertiesPath)) {
    if ($line -match '^\s*([^#=]+?)\s*=\s*(.*?)\s*$') {
        $configuration[$matches[1]] = $matches[2]
    }
}
$embeddedKeyId = $configuration['keyId']
$embeddedPublicKey = $configuration['publicKey']
if ($embeddedKeyId -cne $ExpectedKeyId) {
    throw "Embedded keyId '$embeddedKeyId' does not match expected keyId '$ExpectedKeyId'."
}
if ([string]::IsNullOrWhiteSpace($embeddedPublicKey)) {
    throw 'Embedded update public key is missing.'
}

$actualHash = (Get-FileHash -LiteralPath $zipFullPath -Algorithm SHA256).Hash.ToLowerInvariant()
$actualSize = (Get-Item -LiteralPath $zipFullPath).Length
if (-not [string]::Equals([string]$zipAsset.sha256, $actualHash, [System.StringComparison]::OrdinalIgnoreCase)) {
    throw "SHA-256 mismatch: manifest=$($zipAsset.sha256) actual=$actualHash"
}
if ([long]$zipAsset.size -ne [long]$actualSize) {
    throw "Size mismatch: manifest=$($zipAsset.size) actual=$actualSize"
}

$jar = Join-Path $RepoRoot 'target\study-manager.jar'
if (-not (Test-Path -LiteralPath $jar)) {
    throw "Build the application first; missing $jar"
}
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
$publicKeyFile = [System.IO.Path]::GetTempFileName()
try {
    [System.IO.File]::WriteAllText($publicKeyFile, $embeddedPublicKey.Trim(), (New-Object System.Text.UTF8Encoding($false)))
    & $java -cp $jar com.studyworkspace.tools.ReleaseSigner verify $manifestPath $ExpectedKeyId $publicKeyFile
    if ($LASTEXITCODE -ne 0) {
        throw 'ReleaseSigner verification failed.'
    }
} finally {
    Remove-Item -LiteralPath $publicKeyFile -Force -ErrorAction SilentlyContinue
}

Write-Output "RELEASE_VERSION=$($release.version)"
Write-Output "SIGNATURE_KEY_ID=$($release.signature.keyId)"
Write-Output "UPDATE_SHA256=$actualHash"
Write-Output "UPDATE_SIZE=$actualSize"
Write-Output 'RELEASE_VERIFICATION=ok'
