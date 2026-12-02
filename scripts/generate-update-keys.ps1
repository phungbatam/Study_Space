param(
    [string]$KeyId = 'studyspace-release',
    [string]$RepoRoot = (Split-Path -Parent $PSScriptRoot),
    [string]$PrivateKeyOut = (Join-Path $env:USERPROFILE '.studyspace-release\update-signing-private.key')
)

$ErrorActionPreference = 'Stop'

$jar = Join-Path $RepoRoot 'target\study-manager.jar'
if (-not (Test-Path -LiteralPath $jar)) {
    throw "Build the application first; missing $jar"
}

$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
$publicOut = [System.IO.Path]::ChangeExtension($PrivateKeyOut, '.pub')

& $java -cp $jar com.studyworkspace.tools.ReleaseSigner keygen $KeyId $publicOut $PrivateKeyOut
if ($LASTEXITCODE -ne 0) {
    throw "Key generation failed with exit code $LASTEXITCODE"
}

Write-Output ''
Write-Output 'Next steps:'
Write-Output "1. Paste the printed publicKey into src\main\resources\keys\update-signing.properties (keyId=$KeyId)."
Write-Output "2. Store the private key contents as the GitHub Actions secret UPDATE_SIGNING_KEY."
Write-Output "3. Set the repository variable UPDATE_SIGNING_KEY_ID=$KeyId."
Write-Output "4. Keep the private key file outside the repository: $PrivateKeyOut"
