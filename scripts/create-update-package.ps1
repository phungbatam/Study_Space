param(
    [Parameter(Mandatory = $true)][string]$AppImage,
    [Parameter(Mandatory = $true)][string]$Version,
    [Parameter(Mandatory = $true)][string]$OutDir,
    [string]$RepoUrl = 'https://github.com/phungbatam/Study_Space',
    [string]$Notes = 'See the release page for details.'
)

$ErrorActionPreference = 'Stop'
$source = Join-Path $AppImage 'StudySpace'
if (-not (Test-Path -LiteralPath $source)) {
    throw "App image not found: $source"
}

$stage = Join-Path (Split-Path -Parent $OutDir) 'update-stage'
if (Test-Path -LiteralPath $stage) {
    Remove-Item -LiteralPath $stage -Recurse -Force
}
New-Item -ItemType Directory -Path $stage | Out-Null
New-Item -ItemType Directory -Path (Join-Path $stage 'app') | Out-Null

$copy = @(
    @{ From = (Join-Path $source 'StudySpace.exe'); To = (Join-Path $stage 'StudySpace.exe') },
    @{ From = (Join-Path $source 'app\study-manager.jar'); To = (Join-Path $stage 'app\study-manager.jar') },
    @{ From = (Join-Path $source 'app\StudySpace.cfg'); To = (Join-Path $stage 'app\StudySpace.cfg') },
    @{ From = (Join-Path $source 'app\.jpackage.xml'); To = (Join-Path $stage 'app\.jpackage.xml') }
)
foreach ($item in $copy) {
    if (-not (Test-Path -LiteralPath $item.From)) {
        throw "Required update file is missing: $($item.From)"
    }
    Copy-Item -LiteralPath $item.From -Destination $item.To -Force
}

if (-not (Test-Path -LiteralPath $OutDir)) {
    New-Item -ItemType Directory -Path $OutDir | Out-Null
}
$zip = Join-Path $OutDir 'StudySpace-Update.zip'
if (Test-Path -LiteralPath $zip) {
    Remove-Item -LiteralPath $zip -Force
}
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::Open($zip, [System.IO.Compression.ZipArchiveMode]::Create)
try {
    Get-ChildItem -LiteralPath $stage -Recurse -Force -File | ForEach-Object {
        $relative = $_.FullName.Substring($stage.Length + 1).Replace('\', '/')
        $entry = $archive.CreateEntry($relative, [System.IO.Compression.CompressionLevel]::Optimal)
        $entryStream = $entry.Open()
        $inputStream = [System.IO.File]::OpenRead($_.FullName)
        try {
            $inputStream.CopyTo($entryStream)
        } finally {
            $inputStream.Dispose()
            $entryStream.Dispose()
        }
    }
} finally {
    $archive.Dispose()
}

$hash = (Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash.ToLowerInvariant()
$size = (Get-Item -LiteralPath $zip).Length
$tag = "v$Version"
$base = $RepoUrl.TrimEnd('/')
$manifest = [ordered]@{
    version = $Version
    tag = $tag
    notes = $Notes
    publishedAt = (Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ssZ')
    htmlUrl = "$base/releases/tag/$tag"
    prerelease = $Version.Contains('-')
    channel = $(if ($Version.Contains('-')) { 'Beta' } else { 'Stable' })
    assets = @(
        [ordered]@{
            name = 'StudySpace-Update.zip'
            url = "$base/releases/download/$tag/StudySpace-Update.zip"
            size = $size
            sha256 = $hash
        }
    )
}
$json = $manifest | ConvertTo-Json -Depth 6
$manifestPath = Join-Path $OutDir 'latest.json'
[System.IO.File]::WriteAllText($manifestPath, $json, (New-Object System.Text.UTF8Encoding($false)))

$signScript = Join-Path $PSScriptRoot 'sign-release.ps1'
$signingKey = $env:STUDYSPACE_UPDATE_SIGNING_KEY
if (-not $signingKey) { $signingKey = $env:APP_SIGNING_KEY }
if ($signingKey -and (Test-Path -LiteralPath $signScript)) {
    & $signScript -Manifest $manifestPath -RepoRoot (Split-Path -Parent $PSScriptRoot)
    if ($LASTEXITCODE -ne 0) { throw "Update manifest signing failed with exit code $LASTEXITCODE" }
} elseif (-not $signingKey) {
    Write-Warning 'STUDYSPACE_UPDATE_SIGNING_KEY not set; latest.json was generated without a signature.'
}

$checksumLines = @()
foreach ($name in @('StudySpace-Setup.exe', 'StudySpace-Update.zip', 'latest.json')) {
    $path = Join-Path $OutDir $name
    if (Test-Path -LiteralPath $path) {
        $sum = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant()
        $checksumLines += "$sum  $name"
    }
}
if ($checksumLines.Count -gt 0) {
    [System.IO.File]::WriteAllLines((Join-Path $OutDir 'SHA256SUMS.txt'), $checksumLines,
        (New-Object System.Text.UTF8Encoding($false)))
}
Write-Output "UPDATE_ZIP=$zip"
Write-Output "UPDATE_SHA256=$hash"
